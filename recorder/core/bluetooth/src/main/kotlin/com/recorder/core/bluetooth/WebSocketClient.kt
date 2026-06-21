package com.recorder.core.bluetooth

import android.util.Log
import com.recorder.core.bluetooth.BuildConfig
import com.recorder.core.model.ConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WebSocketClient @Inject constructor() {

    companion object {
        private const val TAG = "WebSocketClient"
        private const val MAX_RECONNECT_ATTEMPTS = 5
        private const val INITIAL_RECONNECT_DELAY_MS = 2000L
        private const val MAX_RECONNECT_DELAY_MS = 16000L
        private const val PING_INTERVAL_SECONDS = 15L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val client = OkHttpClient.Builder()
        .pingInterval(PING_INTERVAL_SECONDS, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var currentServerUrl: String? = null
    private var currentRoomId: String? = null
    private var currentRoomSecret: String? = null
    private var reconnectAttempts = 0
    private var shouldReconnect = false

    private val webSocketListener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (BuildConfig.DEBUG) Log.d(TAG, "WebSocket connected")
            reconnectAttempts = 0
            _connectionState.value = ConnectionState.CONNECTED

            val roomId = currentRoomId ?: return
            val secret = currentRoomSecret
            val joinMsg = if (secret != null) {
                """{"type":"join_room","room":"$roomId","role":"recorder","secret":"$secret"}"""
            } else {
                """{"type":"join_room","room":"$roomId","role":"recorder"}"""
            }
            webSocket.send(joinMsg)
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (BuildConfig.DEBUG) Log.d(TAG, "Received WebSocket message")
            scope.launch { _messages.emit(text) }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            if (BuildConfig.DEBUG) Log.d(TAG, "WebSocket closing: $code")
            webSocket.close(1000, null)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (BuildConfig.DEBUG) Log.d(TAG, "WebSocket closed: $code")
            handleDisconnection()
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.e(TAG, "WebSocket failure")
            handleDisconnection()
        }
    }

    fun connect(serverUrl: String, roomId: String, roomSecret: String? = null) {
        disconnect()

        currentServerUrl = serverUrl
        currentRoomId = roomId
        currentRoomSecret = roomSecret
        shouldReconnect = true
        reconnectAttempts = 0

        _connectionState.value = ConnectionState.CONNECTING

        doConnect()
    }

    fun disconnect() {
        shouldReconnect = false
        webSocket?.close(1000, "Client disconnecting")
        webSocket = null
        currentRoomSecret = null
        _connectionState.value = ConnectionState.DISCONNECTED
    }

    fun send(message: String) {
        val ws = webSocket
        if (ws == null || _connectionState.value != ConnectionState.CONNECTED) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Cannot send: WebSocket not connected")
            return
        }
        ws.send(message)
    }

    private fun doConnect() {
        val url = currentServerUrl ?: return

        val request = Request.Builder()
            .url(url)
            .build()

        webSocket = client.newWebSocket(request, webSocketListener)
    }

    private fun handleDisconnection() {
        webSocket = null

        if (!shouldReconnect || reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
            _connectionState.value = ConnectionState.DISCONNECTED
            return
        }

        _connectionState.value = ConnectionState.RECONNECTING
        reconnectAttempts++

        val delayMs = (INITIAL_RECONNECT_DELAY_MS * (1 shl (reconnectAttempts - 1)))
            .coerceAtMost(MAX_RECONNECT_DELAY_MS)

        if (BuildConfig.DEBUG) Log.d(TAG, "Reconnecting (attempt $reconnectAttempts)")

        scope.launch {
            delay(delayMs)
            if (shouldReconnect) {
                doConnect()
            }
        }
    }
}
