package com.recorder.core.streaming

import android.util.Log
import com.recorder.core.model.ConnectionState
import com.recorder.core.streaming.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WebSocketClient @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(0, TimeUnit.MILLISECONDS) // we handle pings manually
        .build()

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _commands = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val commands: SharedFlow<String> = _commands.asSharedFlow()

    private var webSocket: WebSocket? = null
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private val manuallyDisconnected = AtomicBoolean(false)

    private var currentServerUrl: String? = null
    private var currentRoomId: String? = null
    private var reconnectAttempt = 0

    fun connect(serverUrl: String, roomId: String) {
        if (_connectionState.value == ConnectionState.CONNECTED ||
            _connectionState.value == ConnectionState.CONNECTING
        ) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Already connected or connecting")
            return
        }

        currentServerUrl = serverUrl
        currentRoomId = roomId
        manuallyDisconnected.set(false)
        reconnectAttempt = 0
        doConnect(serverUrl, roomId)
    }

    private fun doConnect(serverUrl: String, roomId: String) {
        _connectionState.value = ConnectionState.CONNECTING

        val wsUrl = buildWsUrl(serverUrl)
        val request = Request.Builder()
            .url(wsUrl)
            .build()

        if (BuildConfig.DEBUG) Log.i(TAG, "Connecting to WebSocket")

        webSocket = client.newWebSocket(request, object : WebSocketListener() {

            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (BuildConfig.DEBUG) Log.i(TAG, "WebSocket connected")
                _connectionState.value = ConnectionState.CONNECTED
                reconnectAttempt = 0
                sendJoinRoom(webSocket, roomId)
                startHeartbeat()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                if (BuildConfig.DEBUG) Log.i(TAG, "WebSocket closing: $code")
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (BuildConfig.DEBUG) Log.i(TAG, "WebSocket closed: $code")
                cleanup()
                if (!manuallyDisconnected.get()) {
                    scheduleReconnect()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e(TAG, "WebSocket failure")
                cleanup()
                if (!manuallyDisconnected.get()) {
                    scheduleReconnect()
                }
            }
        })
    }

    fun disconnect() {
        manuallyDisconnected.set(true)
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        webSocket?.close(1000, "Client disconnect")
        webSocket = null
        _connectionState.value = ConnectionState.DISCONNECTED
        if (BuildConfig.DEBUG) Log.i(TAG, "Disconnected")
    }

    fun sendStatus(json: String) {
        sendIfConnected(json)
    }

    fun sendFrame(jpegBase64: String) {
        val message = JSONObject().apply {
            put("type", "preview_frame")
            put("data", jpegBase64)
        }.toString()
        sendIfConnected(message)
    }

    private fun sendJoinRoom(ws: WebSocket, roomId: String) {
        val message = JSONObject().apply {
            put("type", "join_room")
            put("room", roomId)
            put("role", "recorder")
        }.toString()
        ws.send(message)
        if (BuildConfig.DEBUG) Log.i(TAG, "Sent join_room")
    }

    private fun handleMessage(text: String) {
        try {
            val json = JSONObject(text)
            val type = json.optString("type", "")
            when (type) {
                "command" -> {
                    if (BuildConfig.DEBUG) Log.d(TAG, "Received command")
                    _commands.tryEmit(text)
                }
                "pong", "heartbeat_ack" -> {
                    if (BuildConfig.DEBUG) Log.v(TAG, "Heartbeat acknowledged")
                }
                else -> {
                    if (BuildConfig.DEBUG) Log.d(TAG, "Unknown message type")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse message")
        }
    }

    private fun sendIfConnected(message: String) {
        val ws = webSocket
        if (_connectionState.value != ConnectionState.CONNECTED || ws == null) {
            if (BuildConfig.DEBUG) Log.v(TAG, "Not connected, dropping message")
            return
        }
        ws.send(message)
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && _connectionState.value == ConnectionState.CONNECTED) {
                delay(HEARTBEAT_INTERVAL_MS)
                try {
                    val ping = JSONObject().apply {
                        put("type", "ping")
                        put("timestamp", System.currentTimeMillis())
                    }.toString()
                    webSocket?.send(ping)
                } catch (e: Exception) {
                    if (BuildConfig.DEBUG) Log.w(TAG, "Heartbeat failed")
                }
            }
        }
    }

    private fun scheduleReconnect() {
        if (manuallyDisconnected.get()) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            _connectionState.value = ConnectionState.RECONNECTING
            reconnectAttempt++
            val delayMs = calculateBackoff(reconnectAttempt)
            if (BuildConfig.DEBUG) Log.i(TAG, "Reconnecting (attempt $reconnectAttempt)")
            delay(delayMs)

            val url = currentServerUrl
            val room = currentRoomId
            if (url != null && room != null && !manuallyDisconnected.get()) {
                doConnect(url, room)
            }
        }
    }

    private fun calculateBackoff(attempt: Int): Long {
        val base = INITIAL_RECONNECT_MS * (1L shl (attempt - 1).coerceAtMost(MAX_BACKOFF_SHIFT))
        return base.coerceAtMost(MAX_RECONNECT_MS)
    }

    private fun cleanup() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        webSocket = null
        if (!manuallyDisconnected.get()) {
            // State will be set by reconnect logic
        }
    }

    private fun buildWsUrl(serverUrl: String): String {
        val base = serverUrl.trimEnd('/')
        return if (base.startsWith("ws://") || base.startsWith("wss://")) {
            base
        } else if (base.startsWith("https://")) {
            base.replaceFirst("https://", "wss://")
        } else if (base.startsWith("http://")) {
            base.replaceFirst("http://", "ws://")
        } else {
            "wss://$base"
        }
    }

    companion object {
        private const val TAG = "WebSocketClient"
        private const val HEARTBEAT_INTERVAL_MS = 15_000L
        private const val INITIAL_RECONNECT_MS = 1_000L
        private const val MAX_RECONNECT_MS = 30_000L
        private const val MAX_BACKOFF_SHIFT = 4 // 2^4 = 16x max multiplier
    }
}
