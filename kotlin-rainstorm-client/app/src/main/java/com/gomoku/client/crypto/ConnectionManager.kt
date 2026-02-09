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
        Log.d(TAG, "connect: url=$url, isConnecting=$isConnecting, isReady=$isReady")

        if (isConnecting) {
            Log.w(TAG, "connect: already connecting, returning failure")
            return Result.failure(IllegalStateException("Already connecting"))
        }
        if (isReady) {
            Log.d(TAG, "connect: already ready, returning success")
            return Result.success(Unit)
        }

        isConnecting = true
        serverUrl = url
        Log.d(TAG, "connect: starting connection...")

        // Connect to WebSocket
        val connectResult = repository.connect(url)
        if (connectResult.isFailure) {
            Log.e(TAG, "connect: WebSocket connection failed")
            isConnecting = false
            isReady = false
            return connectResult
        }

        Log.d(TAG, "connect: WebSocket connected, sending handshake...")

        // Send handshake
        val publicKey = cryptoService.getPublicKey()
            ?: run {
                Log.e(TAG, "connect: No key pair available")
                isConnecting = false
                isReady = false
                return Result.failure(IllegalStateException("No key pair available"))
            }

        val timestamp = System.currentTimeMillis()
        repository.sendHandshake(publicKey, timestamp)
        Log.d(TAG, "connect: handshake sent, waiting for response...")

        // Wait for handshake response - poll for playerId instead of using SharedFlow
        try {
            withTimeout(HANDSHAKE_TIMEOUT_MS) {
                var playerId: String? = null
                while (playerId == null && isConnecting) {
                    playerId = repository.getPlayerId()
                    if (playerId == null) {
                        delay(100)
                    }
                }
                playerId
            }
            Log.d(TAG, "connect: handshake successful, setting isReady=true")
            isReady = true
            isConnecting = false
            Log.d(TAG, "connect: emitting ConnectionEvent.Ready")
            _connectionEvents.emit(ConnectionEvent.Ready)
            return Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "connect: handshake timeout")
            isReady = false
            isConnecting = false
            repository.disconnect()
            _connectionEvents.emit(ConnectionEvent.Error("Handshake timeout"))
            return Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "connect: handshake failed - ${e.message}")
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
