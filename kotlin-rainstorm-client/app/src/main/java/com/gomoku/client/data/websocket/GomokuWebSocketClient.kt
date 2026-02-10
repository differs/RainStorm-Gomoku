package com.gomoku.client.data.websocket

import android.util.Log
import com.gomoku.client.data.dto.*
import com.gomoku.client.domain.model.ConnectionState
import com.gomoku.client.domain.model.ConnectionStatus
import com.gomoku.client.util.Logger
import kotlinx.coroutines.Dispatchers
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

    suspend fun connect(url: String): Result<Unit> = suspendCancellableCoroutine { continuation ->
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
                // Set READY immediately on WebSocket open
                // Note: This doesn't mean handshake is complete, just TCP connected
                // Real READY state is set by ConnectionManager after handshake
                _connectionState.value = ConnectionState(status = ConnectionStatus.READY, serverUrl = url)
                continuation.resume(Result.success(Unit))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                Timber.tag("WebSocket").d("🔌📩 RAW WS MESSAGE: $text")
                parseAndEmitMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Timber.tag("WebSocket").d("🔌🔻 WebSocket closing: $code - $reason")
                _connectionState.value = ConnectionState(status = ConnectionStatus.DISCONNECTED, serverUrl = serverUrl)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Timber.tag("WebSocket").d("🔌🔻 WebSocket closed: $code - $reason")
                _connectionState.value = ConnectionState(status = ConnectionStatus.DISCONNECTED, serverUrl = serverUrl)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Timber.tag("WebSocket").e("🔌❌ WebSocket failure: ${t.message}")
                t.printStackTrace()
                _connectionState.value = ConnectionState(
                    status = ConnectionStatus.ERROR,
                    lastError = t.message ?: "Unknown error",
                    serverUrl = serverUrl
                )
                if (!continuation.isCompleted) {
                    continuation.resume(Result.failure(t))
                }
            }
        })

        continuation.invokeOnCancellation {
            disconnect()
        }
    }

    fun sendMessage(message: ClientMessage) {
        val webSocket = this.webSocket ?: run {
            Logger.w(TAG, "Cannot send message: WebSocket not connected")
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

    fun disconnect() {
        webSocket?.close(1000, "Client disconnect")
        webSocket = null
        _connectionState.value = ConnectionState(status = ConnectionStatus.DISCONNECTED, serverUrl = serverUrl)
    }

    fun reconnect(): Result<Unit> {
        if (serverUrl.isEmpty()) {
            return Result.failure(IllegalStateException("No previous URL to reconnect to"))
        }
        return kotlinx.coroutines.runBlocking(Dispatchers.IO) {
            connect(serverUrl)
        }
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
}
