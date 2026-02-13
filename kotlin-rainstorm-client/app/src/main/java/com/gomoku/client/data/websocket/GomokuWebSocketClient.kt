package com.gomoku.client.data.websocket

import android.util.Log
import com.gomoku.client.data.dto.*
import com.gomoku.client.domain.model.ConnectionState
import com.gomoku.client.domain.model.ConnectionStatus
import com.gomoku.client.util.Logger
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import timber.log.Timber

@Singleton
class GomokuWebSocketClient @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    private var webSocket: WebSocket? = null
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val _serverMessages = MutableSharedFlow<ServerMessage>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val serverMessages: Flow<ServerMessage> = _serverMessages.asSharedFlow()

    private val _connectionState = MutableStateFlow(ConnectionState())
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private var serverUrl: String = ""
    
    // 握手完成标志，只有握手完成后才能发送消息
    private var isHandshakeComplete: Boolean = false

    // Auto-reconnect state
    private var reconnectJob: Job? = null
    private var reconnectAttemptCount = 0
    private val maxReconnectAttempts = 5
    private val baseReconnectDelayMs = 3000L

    // Use Flow instead of callbacks to avoid memory leaks
    private val _reconnectEvents = MutableSharedFlow<ReconnectEvent>()
    val reconnectEvents: SharedFlow<ReconnectEvent> = _reconnectEvents.asSharedFlow()

    suspend fun connect(url: String): Result<Unit> = suspendCancellableCoroutine { continuation ->
        // Cancel any pending reconnect
        reconnectJob?.cancel()
        reconnectAttemptCount = 0

        serverUrl = url
        Timber.tag("WebSocket").d("🔌🌐 connect() called, url=$url")

        // Don't set intermediate state - only set DISCONNECTED initially
        _connectionState.value = ConnectionState(status = ConnectionStatus.DISCONNECTED, serverUrl = url)

        val request = Request.Builder()
            .url(url)
            .build()

        Timber.tag("WebSocket").d("🔌🌐 Creating WebSocket connection to $url...")

        webSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Timber.tag("WebSocket").d("🔌✅ WebSocket connected!")
                // Reset reconnect counter on successful connection
                reconnectAttemptCount = 0
                // Set READY immediately on WebSocket open
                // Note: This doesn't mean handshake is complete, just TCP connected
                // Real READY state is set by ConnectionManager after handshake
                _connectionState.value = ConnectionState(status = ConnectionStatus.READY, serverUrl = url)
                _reconnectEvents.tryEmit(ReconnectEvent.Success)
                continuation.resume(Result.success(Unit))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                Timber.tag("WebSocket").d("🔌📩 RAW WS MESSAGE: $text")
                // 特别记录 game_state 消息的详细信息
                if (text.contains("\"type\":\"game_state\"")) {
                    Timber.tag("WebSocket").d("🔌📩 GAME_STATE RAW: $text")
                }
                parseAndEmitMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Timber.tag("WebSocket").d("🔌🔻 WebSocket closing: $code - $reason")
                _connectionState.value = ConnectionState(status = ConnectionStatus.DISCONNECTED, serverUrl = serverUrl)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Timber.tag("WebSocket").d("🔌🔻 WebSocket closed: $code - $reason")
                _connectionState.value = ConnectionState(status = ConnectionStatus.DISCONNECTED, serverUrl = serverUrl)
                // Trigger auto-reconnect
                scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Timber.tag("WebSocket").e("🔌❌ WebSocket failure: ${t.message}")
                t.printStackTrace()
                _connectionState.value = ConnectionState(
                    status = ConnectionStatus.ERROR,
                    lastError = t.message ?: "Unknown error",
                    serverUrl = serverUrl
                )
                // Trigger auto-reconnect
                scheduleReconnect()
                if (!continuation.isCompleted) {
                    continuation.resume(Result.failure(t))
                }
            }

            // 注意：OkHttp 4.x 的 WebSocketListener 没有 onPing/onPong 回调
            // pingInterval 会在底层自动发送 PING 帧，但无法通过回调验证
            // 如果需要验证，可以使用 OkHttp 的日志拦截器或手动发送应用层 Ping
        })

        continuation.invokeOnCancellation {
            disconnect()
        }
    }

    /**
     * Schedule auto-reconnect with exponential backoff
     */
    private fun scheduleReconnect() {
        if (reconnectJob?.isActive == true) {
            Timber.tag("WebSocket").d("🔄 Reconnect already in progress, skipping")
            return
        }

        if (reconnectAttemptCount >= maxReconnectAttempts) {
            Timber.tag("WebSocket").e("🔄 Max reconnect attempts ($maxReconnectAttempts) reached, giving up")
            _reconnectEvents.tryEmit(ReconnectEvent.Failed)
            return
        }

        reconnectAttemptCount++
        val delayMs = baseReconnectDelayMs * (1 shl (reconnectAttemptCount - 1)) // Exponential backoff: 1s, 2s, 4s, 8s...
        Timber.tag("WebSocket").d("🔄 Scheduling reconnect attempt $reconnectAttemptCount/$maxReconnectAttempts in ${delayMs}ms")

        reconnectJob = CoroutineScope(Dispatchers.IO).launch {
            delay(delayMs)
            if (isActive) {
                Timber.tag("WebSocket").d("🔄 Attempting reconnect ($reconnectAttemptCount/$maxReconnectAttempts)...")
                val result = reconnect()
                if (result.isFailure) {
                    Timber.tag("WebSocket").e("🔄 Reconnect attempt $reconnectAttemptCount failed: ${result.exceptionOrNull()?.message}")
                }
            }
        }
    }

    /**
     * Reset reconnect state (called when user manually disconnects)
     */
    fun resetReconnectState() {
        reconnectJob?.cancel()
        reconnectJob = null
        reconnectAttemptCount = 0
        Timber.tag("WebSocket").d("🔄 Reconnect state reset")
    }

    fun sendMessage(message: ClientMessage) {
        val webSocket = this.webSocket ?: run {
            Logger.w(TAG, "Cannot send message: WebSocket not connected")
            return
        }

        // 检查是否是握手消息，只有握手消息可以在握手完成前发送
        val isHandshakeMessage = message is ClientMessage.Handshake
        
        // 在握手完成之前，除了握手消息外，其他消息都不能发送
        if (!isHandshakeComplete && !isHandshakeMessage) {
            Timber.tag(TAG).w("Cannot send message before handshake complete: ${message::class.simpleName}")
            return
        }

        try {
            val json = kotlinx.serialization.json.Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            }.encodeToString(ClientMessage.serializer(), message)
            Logger.d(TAG, "Sending message: $json")
            webSocket.send(json)
        } catch (e: Exception) {
            Logger.e(TAG, "Failed to send message", e)
        }
    }
    
    /**
     * 设置握手完成状态，供外部调用（如 GameNetworkRepository）
     */
    fun setHandshakeComplete(complete: Boolean) {
        isHandshakeComplete = complete
        Timber.tag(TAG).d("Handshake complete set to: $complete")
    }

    fun disconnect() {
        // User-initiated disconnect, reset reconnect state
        resetReconnectState()
        webSocket?.close(1000, "Client disconnect")
        webSocket = null
        _connectionState.value = ConnectionState(status = ConnectionStatus.DISCONNECTED, serverUrl = serverUrl)
    }

    /**
     * Reconnect to server (suspend function to avoid blocking)
     */
    suspend fun reconnect(): Result<Unit> {
        if (serverUrl.isEmpty()) {
            return Result.failure(IllegalStateException("No previous URL to reconnect to"))
        }
        return connect(serverUrl)
    }

    /**
     * Force reconnect immediately (bypass backoff)
     */
    fun forceReconnect() {
        reconnectAttemptCount = 0
        scheduleReconnect()
    }

    private fun parseAndEmitMessage(text: String) {
        try {
            Log.d(TAG, "RAW WS MESSAGE: $text")
            val json = kotlinx.serialization.json.Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            }
            val message = json.decodeFromString<ServerMessage>(text)
            Log.d(TAG, "Parsed message type: ${message.type}")
            _serverMessages.tryEmit(message)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse message: $text", e)
        }
    }

    companion object {
        private const val TAG = "GomokuWebSocket"
    }

    /**
     * Reconnect events to avoid memory leaks from callback references
     */
    sealed class ReconnectEvent {
        data object Success : ReconnectEvent()
        data object Failed : ReconnectEvent()
    }
}
