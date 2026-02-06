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
    private var timeoutJob: Job? = null

    private val _connectionEvents = MutableSharedFlow<ConnectionEvent>(extraBufferCapacity = 4)
    val connectionEvents: SharedFlow<ConnectionEvent> = _connectionEvents.asSharedFlow()

    sealed class ConnectionEvent {
        data object Connecting : ConnectionEvent()
        data object Connected : ConnectionEvent()
        data object Disconnected : ConnectionEvent()
        data object Reconnecting : ConnectionEvent()
        data object WaitingForHandshake : ConnectionEvent()
        data object HandshakeComplete : ConnectionEvent()
        data class Error(val message: String) : ConnectionEvent()
    }

    suspend fun connect(url: String = DEFAULT_SERVER_URL): Result<Unit> {
        if (isConnecting) {
            Log.w(TAG, "Already connecting, skipping duplicate request")
            return Result.failure(IllegalStateException("Already connecting"))
        }

        isConnecting = true
        serverUrl = url

        Log.d(TAG, "Connecting to $url")
        _connectionEvents.emit(ConnectionEvent.Connecting)

        // Connect to WebSocket
        val connectResult = repository.connect(url)
        if (connectResult.isFailure) {
            Log.e(TAG, "WebSocket connection failed: ${connectResult.exceptionOrNull()?.message}")
            isConnecting = false
            _connectionEvents.emit(ConnectionEvent.Error("Connection failed: ${connectResult.exceptionOrNull()?.message}"))
            return connectResult
        }

        Log.d(TAG, "WebSocket connected, performing handshake...")

        // Send handshake
        val publicKey = cryptoService.getPublicKey()
            ?: return Result.failure(IllegalStateException("No key pair available"))

        val timestamp = System.currentTimeMillis()
        _connectionEvents.emit(ConnectionEvent.WaitingForHandshake)

        repository.sendHandshake(publicKey, timestamp)

        var result: Result<Unit>? = null

        // Set up timeout
        withContext(Dispatchers.Main) {
            timeoutJob = CoroutineScope(Dispatchers.Main).launch {
                delay(HANDSHAKE_TIMEOUT_MS)
                if (result == null) {
                    Log.e(TAG, "Handshake timeout")
                    _connectionEvents.emit(ConnectionEvent.Error("Handshake timeout"))
                    result = Result.failure(java.util.concurrent.TimeoutException("Handshake timeout"))
                }
            }
        }

        try {
            Log.d(TAG, "Waiting for handshake response...")
            repository.waitForHandshakeResponse()
                .first { response ->
                    Log.d(TAG, "Received handshake response: playerId=${response.yourId.take(32)}...")
                    Log.d(TAG, "  yourElo: ${response.yourElo}")

                    // Rainstorm server returns simple handshake_ok with player info
                    _connectionEvents.emit(ConnectionEvent.HandshakeComplete)
                    result = Result.success(Unit)
                    true
                }
        } catch (e: Exception) {
            Log.e(TAG, "Handshake error: ${e.message}", e)
            result = Result.failure(e)
        }

        cancelTimeout()
        isConnecting = false

        return result ?: Result.failure(IllegalStateException("Handshake cancelled"))
    }

    private fun cancelTimeout() {
        timeoutJob?.cancel()
        timeoutJob = null
    }

    fun disconnect() {
        Log.d(TAG, "Disconnecting")
        cancelTimeout()
        isConnecting = false
        repository.disconnect()
        CoroutineScope(Dispatchers.Main).launch {
            _connectionEvents.emit(ConnectionEvent.Disconnected)
        }
    }

    suspend fun reconnect(): Result<Unit> {
        Log.d(TAG, "Reconnecting to $serverUrl")
        if (serverUrl.isBlank()) {
            return Result.failure(IllegalStateException("No previous server URL"))
        }
        _connectionEvents.emit(ConnectionEvent.Reconnecting)
        return connect(serverUrl)
    }

    suspend fun ensureConnected(): Result<Unit> {
        val currentStatus = getConnectionStatus()
        Log.d(TAG, "ensureConnected: currentStatus=$currentStatus")

        return when (currentStatus) {
            ConnectionStatus.CONNECTED -> {
                Log.d(TAG, "Already connected")
                Result.success(Unit)
            }
            ConnectionStatus.CONNECTING, ConnectionStatus.RECONNECTING -> {
                Log.d(TAG, "Already connecting, waiting for connection...")
                waitForConnection()
            }
            ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR -> {
                Log.d(TAG, "Not connected, connecting...")
                val urlToConnect = serverUrl.ifBlank { DEFAULT_SERVER_URL }
                Log.d(TAG, "Using URL: $urlToConnect")
                connect(urlToConnect)
            }
        }
    }

    private suspend fun waitForConnection(): Result<Unit> {
        var result: Result<Unit>? = null

        try {
            connectionEvents
                .filter { event ->
                    event is ConnectionEvent.HandshakeComplete ||
                    event is ConnectionEvent.Error ||
                    event is ConnectionEvent.Disconnected
                }
                .first()
                .let { event ->
                    when (event) {
                        is ConnectionEvent.HandshakeComplete -> {
                            result = Result.success(Unit)
                        }
                        is ConnectionEvent.Error -> {
                            result = Result.failure(IllegalStateException(event.message))
                        }
                        is ConnectionEvent.Disconnected -> {
                            result = Result.failure(IllegalStateException("Disconnected during connection"))
                        }
                        else -> {}
                    }
                }
        } catch (e: Exception) {
            result = Result.failure(e)
        }

        return result ?: Result.failure(IllegalStateException("Connection wait cancelled"))
    }

    fun getConnectionStatus(): ConnectionStatus {
        return when {
            isConnecting -> ConnectionStatus.CONNECTING
            repository.connectionState.value.status == com.gomoku.client.domain.model.ConnectionStatus.CONNECTED -> ConnectionStatus.CONNECTED
            else -> ConnectionStatus.DISCONNECTED
        }
    }

    fun isConnected(): Boolean {
        return repository.connectionState.value.status == com.gomoku.client.domain.model.ConnectionStatus.CONNECTED
    }

    fun isConnecting(): Boolean = isConnecting

    fun getServerUrl(): String = serverUrl
}
