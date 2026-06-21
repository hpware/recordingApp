package com.recorder.core.streaming

import android.media.Image
import android.util.Base64
import android.util.Log
import com.recorder.core.model.ConnectionState
import com.recorder.core.streaming.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StreamManager @Inject constructor(
    private val mjpegServer: MjpegServer,
    private val frameEncoder: FrameEncoder,
    private val localServerManager: LocalServerManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val webSocketClient = WebSocketClient()

    private val _streamState = MutableStateFlow(StreamState())
    val streamState: StateFlow<StreamState> = _streamState.asStateFlow()

    val localServerInfo: StateFlow<LocalServerManager.ServerInfo?> = localServerManager.serverInfo
    val isLocalServerRunning: StateFlow<Boolean> = localServerManager.isRunning

    private var remoteStateJob: Job? = null
    private val frameCounter = AtomicInteger(0)
    private var lastFrameTimeMs = 0L

    fun startLocalStream(port: Int = 8080) {
        try {
            mjpegServer.startServer(port)
            _streamState.update {
                it.copy(
                    localActive = true,
                    localUrl = "http://localhost:$port"
                )
            }
            if (BuildConfig.DEBUG) Log.i(TAG, "Local stream started on port $port")
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Failed to start local stream", e)
            _streamState.update {
                it.copy(localActive = false, localUrl = null)
            }
        }
    }

    fun stopLocalStream() {
        mjpegServer.stopServer()
        _streamState.update {
            it.copy(localActive = false, localUrl = null)
        }
        if (BuildConfig.DEBUG) Log.i(TAG, "Local stream stopped")
    }

    fun startRemoteStream(serverUrl: String, roomId: String) {
        webSocketClient.connect(serverUrl, roomId)

        remoteStateJob?.cancel()
        remoteStateJob = scope.launch {
            webSocketClient.connectionState.collect { state ->
                _streamState.update { it.copy(remoteConnected = state) }
            }
        }

        _streamState.update { it.copy(remoteActive = true) }
        if (BuildConfig.DEBUG) Log.i(TAG, "Remote stream connecting")
    }

    fun stopRemoteStream() {
        remoteStateJob?.cancel()
        remoteStateJob = null
        webSocketClient.disconnect()
        _streamState.update {
            it.copy(remoteActive = false, remoteConnected = ConnectionState.DISCONNECTED)
        }
        if (BuildConfig.DEBUG) Log.i(TAG, "Remote stream stopped")
    }

    fun startLocalServer(port: Int = 3001, onCommand: (String) -> Unit) {
        localServerManager.start(port, onCommand)
        if (BuildConfig.DEBUG) Log.i(TAG, "Local WS server started on port $port")
    }

    fun stopLocalServer() {
        localServerManager.stop()
        if (BuildConfig.DEBUG) Log.i(TAG, "Local WS server stopped")
    }

    fun sendLocalStatus(json: String) {
        localServerManager.sendStatus(json)
    }

    fun pushFrame(image: Image, rotation: Int) {
        val now = System.currentTimeMillis()
        val elapsed = now - lastFrameTimeMs

        if (elapsed < MIN_FRAME_INTERVAL_MS) {
            frameCounter.incrementAndGet()
            return
        }

        lastFrameTimeMs = now
        val skipped = frameCounter.getAndSet(0)

        val jpegData = try {
            frameEncoder.encodeToJpeg(image, rotation, JPEG_QUALITY)
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Frame encoding failed", e)
            return
        }

        if (_streamState.value.localActive) {
            mjpegServer.pushFrame(jpegData)
        }

        if (_streamState.value.remoteActive &&
            _streamState.value.remoteConnected == ConnectionState.CONNECTED
        ) {
            val base64 = Base64.encodeToString(jpegData, Base64.NO_WRAP)
            webSocketClient.sendFrame(base64)
        }

        if (localServerManager.isRunning.value) {
            val base64 = Base64.encodeToString(jpegData, Base64.NO_WRAP)
            localServerManager.sendFrame(base64)
        }
    }

    fun sendStatus(json: String) {
        webSocketClient.sendStatus(json)
    }

    fun release() {
        stopLocalStream()
        stopRemoteStream()
        stopLocalServer()
        scope.launch { /* cancel scope children */ }
    }

    data class StreamState(
        val localActive: Boolean = false,
        val localUrl: String? = null,
        val remoteActive: Boolean = false,
        val remoteConnected: ConnectionState = ConnectionState.DISCONNECTED,
    )

    companion object {
        private const val TAG = "StreamManager"
        private const val TARGET_FPS = 15
        private const val MIN_FRAME_INTERVAL_MS = 1000L / TARGET_FPS
        private const val JPEG_QUALITY = 60
    }
}
