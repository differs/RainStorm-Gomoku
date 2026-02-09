package com.gomoku.client.crypto

import android.util.Log
import com.gomoku.client.data.dto.HandshakeOk
import com.gomoku.client.data.repository.GameRepository
import com.gomoku.client.domain.model.ConnectionState
import com.gomoku.client.domain.model.ConnectionStatus
import com.gomoku.client.util.Logger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

private const val TAG = "ConnectionManager"
private const val DEFAULT_SERVER_URL = "ws://192.168.1.188:8765/ws"
private const val HANDSHAKE_TIMEOUT_MS = 10000L

class ConnectionManager(
    private val repository: GameRepository,
    private val cryptoService: CryptoService
) {
    private var serverUrl: String = ""
    private var isConnecting = false
    private var isReady = false
    private var timeoutJob: Job? = null

    private val _connectionEvents = MutableSharedFlow<ConnectionEvent>(extraBufferCapacity = 4)
    val connectionEvents: SharedFlow<ConnectionEvent> = _connectionEvents.asSharedFlow()

    sealed class ConnectionEvent {
        data object Ready : ConnectionEvent()
        data object Disconnected : ConnectionEvent()
        data class Error(val message: String) : ConnectionEvent()
    }

    suspend fun connect(url: String = DEFAULT_SERVER_URL): Result<Unit> {
        if (isConnecting) {
            return Result.failure(IllegalStateException("Already connecting"))
        }
        if (isReady) {
            return Result.success(Unit)
        }

        isConnecting = true
        serverUrl = url

        // Connect to WebSocket
        val connectResult = repository.connect(url)
        if (connectResult.isFailure) {
            isConnecting = false
            isReady = false
            return connectResult
        }

        // Send handshake
        val publicKey = cryptoService.getPublicKey()
            ?: run {
                isConnecting = false
                isReady = false
                return Result.failure(IllegalStateException("No key pair available"))
            }

        val timestamp = System.currentTimeMillis()
        repository.sendHandshake(publicKey, timestamp)

        // Wait for handshake response
        try {
            val response = withTimeout(HANDSHAKE_TIMEOUT_MS) {
                repository.waitForHandshakeResponse().first()
            }
            isReady = true
            isConnecting = false
            _connectionEvents.emit(ConnectionEvent.Ready)
            return Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            isReady = false
            isConnecting = false
            repository.disconnect()
            _connectionEvents.emit(ConnectionEvent.Error("Handshake timeout"))
            return Result.failure(e)
        } catch (e: Exception) {
            isReady = false
            isConnecting = false
            repository.disconnect()
            _connectionEvents.emit(ConnectionEvent.Error(e.message ?: "Handshake failed"))
            return Result.failure(e)
        }
    }

    fun disconnect() {
        isReady = false
        isConnecting = false
        repository.disconnect()
        _connectionEvents.tryEmit(ConnectionEvent.Disconnected)
    }

    suspend fun ensureReady(): Result<Unit> {
        return if (isReady) {
            Result.success(Unit)
        } else {
            connect(serverUrl.ifBlank { DEFAULT_SERVER_URL })
        }
    }

    fun getConnectionStatus(): ConnectionStatus {
        return when {
            isReady -> ConnectionStatus.READY
            isConnecting -> ConnectionStatus.CONNECTING
            else -> ConnectionStatus.DISCONNECTED
        }
    }

    fun isReady(): Boolean = isReady
    fun isConnecting(): Boolean = isConnecting
    fun getServerUrl(): String = serverUrl
}
