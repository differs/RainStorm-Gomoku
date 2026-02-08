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
        Log.d(TAG, "Handshake sent, publicKey=${publicKey.take(16)}...")

        var result: Result<Unit>? = null
        val scope = CoroutineScope(Dispatchers.IO)

        // Wait for handshake response in a coroutine FIRST
        val handshakeDeferred = scope.async {
            Log.d(TAG, "Starting async handshake wait...")
            try {
                repository.waitForHandshakeResponse()
                    .first { response ->
                        Log.d(TAG, "=== ASYNC received HandshakeOk: playerId=${response.yourId.take(16)}..., elo=${response.yourElo} ===")
                        result = Result.success(Unit)
                        _connectionEvents.emit(ConnectionEvent.HandshakeComplete)
                        Log.d(TAG, "=== HandshakeComplete event emitted ===")
                        true
                    }
            } catch (e: Exception) {
                Log.e(TAG, "=== waitForHandshakeResponse ASYNC error: ${e.message} ===")
                result = Result.failure(e)
                _connectionEvents.emit(ConnectionEvent.Error(e.message ?: "Handshake failed"))
            }
        }

        // Set up timeout (runs on Main)
        withContext(Dispatchers.Main) {
            timeoutJob = CoroutineScope(Dispatchers.Main).launch {
                delay(HANDSHAKE_TIMEOUT_MS)
                if (result == null) {
                    Log.e(TAG, "Handshake TIMEOUT! cancelling...")
                    handshakeDeferred.cancel()
                    result = Result.failure(java.util.concurrent.TimeoutException("Handshake timeout"))
                    _connectionEvents.emit(ConnectionEvent.Error("Handshake timeout"))
                } else {
                    Log.d(TAG, "Handshake completed before timeout")
                }
            }
        }

        // Wait for async result (this is the blocking part)
        kotlinx.coroutines.runBlocking {
            Log.d(TAG, "runBlocking: waiting for handshakeDeferred...")
            try {
                handshakeDeferred.await()
                Log.d(TAG, "runBlocking: handshakeDeferred completed, result=$result")
            } catch (e: Exception) {
                Log.e(TAG, "runBlocking: handshakeDeferred failed: ${e.message}")
                if (result == null) {
                    result = Result.failure(e)
                    _connectionEvents.emit(ConnectionEvent.Error(e.message ?: "Handshake failed"))
                }
            }
        }

        scope.cancel()
        cancelTimeout()
        isConnecting = false

        // Set isReady based on result
        val finalResult = result ?: Result.failure(IllegalStateException("Handshake cancelled"))
        if (finalResult.isSuccess) {
            isReady = true
        } else {
            isReady = false
        }

        Log.d(TAG, "connect() returning: $finalResult, isReady=$isReady")
        return finalResult
    }

    private fun cancelTimeout() {
        timeoutJob?.cancel()
        timeoutJob = null
    }

    fun disconnect() {
        Log.d(TAG, "Disconnecting")
        cancelTimeout()
        isConnecting = false
        isReady = false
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

    suspend fun ensureReady(): Result<Unit> {
        val currentStatus = getConnectionStatus()
        Log.d(TAG, "ensureReady: currentStatus=$currentStatus")

        return when (currentStatus) {
            ConnectionStatus.READY -> {
                Log.d(TAG, "Already ready")
                Result.success(Unit)
            }
            else -> {
                Log.d(TAG, "Not ready, connecting...")
                val urlToConnect = serverUrl.ifBlank { DEFAULT_SERVER_URL }
                Log.d(TAG, "Using URL: $urlToConnect")
                connect(urlToConnect)
            }
        }
    }

    suspend fun ensureConnected(): Result<Unit> = ensureReady()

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
            this.isReady() -> ConnectionStatus.READY
            else -> ConnectionStatus.DISCONNECTED
        }
    }

    fun isReady(): Boolean = isReady

    fun isConnecting(): Boolean = isConnecting

    fun getServerUrl(): String = serverUrl
}
