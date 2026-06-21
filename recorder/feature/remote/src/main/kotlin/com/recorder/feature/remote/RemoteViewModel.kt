package com.recorder.feature.remote

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recorder.core.bluetooth.BleConnectionManager
import com.recorder.core.bluetooth.CommandCallback
import com.recorder.core.bluetooth.CommandProcessor
import com.recorder.core.bluetooth.QrCodeGenerator
import com.recorder.core.bluetooth.WebSocketClient
import com.recorder.core.model.ConnectionState
import com.recorder.core.streaming.StreamManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

enum class ConnectionMode { BLE, WEBSOCKET }

@HiltViewModel
class RemoteViewModel @Inject constructor(
    private val bleConnectionManager: BleConnectionManager,
    private val webSocketClient: WebSocketClient,
    private val streamManager: StreamManager,
) : ViewModel() {

    private val _connectionMode = MutableStateFlow(ConnectionMode.BLE)
    val connectionMode: StateFlow<ConnectionMode> = _connectionMode.asStateFlow()

    val bleState: StateFlow<ConnectionState> = bleConnectionManager.connectionState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ConnectionState.DISCONNECTED)

    val wsState: StateFlow<ConnectionState> = webSocketClient.connectionState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ConnectionState.DISCONNECTED)

    private val _wsServerUrl = MutableStateFlow("ws://localhost:3000")
    val wsServerUrl: StateFlow<String> = _wsServerUrl.asStateFlow()

    private val _wsRoomId = MutableStateFlow(generateRoomId())
    val wsRoomId: StateFlow<String> = _wsRoomId.asStateFlow()

    private val _logMessages = MutableStateFlow<List<String>>(emptyList())
    val logMessages: StateFlow<List<String>> = _logMessages.asStateFlow()

    private val _qrCodeBitmap = MutableStateFlow<Bitmap?>(null)
    val qrCodeBitmap: StateFlow<Bitmap?> = _qrCodeBitmap.asStateFlow()

    private val _qrRoomCode = MutableStateFlow("")
    val qrRoomCode: StateFlow<String> = _qrRoomCode.asStateFlow()

    val localServerInfo = streamManager.localServerInfo
    val isLocalServerRunning = streamManager.isLocalServerRunning

    private val timestampFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private val commandProcessor = CommandProcessor(object : CommandCallback {
        override fun onStartRecord() = appendLog("CMD: START_RECORD")
        override fun onStopRecord() = appendLog("CMD: STOP_RECORD")
        override fun onPauseRecord() = appendLog("CMD: PAUSE_RECORD")
        override fun onResumeRecord() = appendLog("CMD: RESUME_RECORD")
        override fun onMarkEvent(label: String) = appendLog("CMD: MARK_EVENT [$label]")
        override fun onSwitchCamera(lensType: String) = appendLog("CMD: SWITCH_CAMERA [$lensType]")
        override fun onSetResolution(resolution: String) = appendLog("CMD: SET_RESOLUTION [$resolution]")
        override fun onStatusRequest() = appendLog("CMD: STATUS")
    })

    init {
        bleConnectionManager.commands
            .onEach { raw ->
                appendLog("BLE RX: ${raw.trim()}")
                val response = commandProcessor.processCommand(raw)
                bleConnectionManager.sendResponse(response)
            }
            .launchIn(viewModelScope)

        webSocketClient.messages
            .onEach { raw ->
                appendLog("WS RX: ${raw.trim()}")
                val response = commandProcessor.processCommand(raw)
                webSocketClient.send(response)
            }
            .launchIn(viewModelScope)
    }

    fun generateQrCode(serverUrl: String) {
        val info = streamManager.localServerInfo.value
        val actualUrl = if (streamManager.isLocalServerRunning.value && info != null) {
            info.wsUrl
        } else {
            serverUrl
        }
        val publicUrl = if (streamManager.isLocalServerRunning.value && info != null) {
            info.publicWsUrl
        } else {
            null
        }
        val roomCode = if (streamManager.isLocalServerRunning.value && info != null) {
            info.roomCode
        } else {
            generateRoomId()
        }
        val roomSecret = if (streamManager.isLocalServerRunning.value && info != null) {
            info.roomSecret
        } else {
            generateRoomSecret()
        }
        _qrRoomCode.value = roomCode
        _qrCodeBitmap.value = QrCodeGenerator.generate(
            localWsUrl = actualUrl,
            publicWsUrl = publicUrl,
            deviceName = Build.MODEL,
            roomCode = roomCode,
            roomSecret = roomSecret,
        )
        _wsServerUrl.value = actualUrl
        _wsRoomId.value = roomCode
        if (!streamManager.isLocalServerRunning.value) {
            webSocketClient.connect(actualUrl, roomCode)
        }
        appendLog("QR generated: room=$roomCode url=$actualUrl${if (publicUrl != null) " public=$publicUrl" else ""}")
    }

    fun clearQrCode() {
        _qrCodeBitmap.value = null
        _qrRoomCode.value = ""
    }

    fun startBleServer() {
        appendLog("Starting BLE server...")
        bleConnectionManager.startServer()
    }

    fun stopBleServer() {
        appendLog("Stopping BLE server")
        bleConnectionManager.stopServer()
    }

    fun connectWebSocket(url: String, roomId: String) {
        _wsServerUrl.value = url
        _wsRoomId.value = roomId
        appendLog("Connecting to $url (room: $roomId)")
        webSocketClient.connect(url, roomId)
    }

    fun disconnectWebSocket() {
        appendLog("Disconnecting WebSocket")
        webSocketClient.disconnect()
    }

    fun toggleLocalServer() {
        if (streamManager.isLocalServerRunning.value) {
            streamManager.stopLocalServer()
            appendLog("Local server stopped")
        } else {
            streamManager.startLocalServer { raw ->
                appendLog("Local WS RX: ${raw.trim()}")
                val response = commandProcessor.processCommand(raw)
                streamManager.sendLocalStatus(response)
            }
            val info = streamManager.localServerInfo.value
            if (info != null) {
                appendLog("Local server started at ${info.wsUrl} (room=${info.roomCode})")
            }
        }
    }

    fun setConnectionMode(mode: ConnectionMode) {
        _connectionMode.value = mode
    }

    fun clearLog() {
        _logMessages.value = emptyList()
    }

    private fun appendLog(message: String) {
        val timestamp = timestampFormat.format(Date())
        _logMessages.value = _logMessages.value + "$timestamp $message"
    }

    private fun generateRoomId(): String =
        UUID.randomUUID().toString().take(6).uppercase()

    private fun generateRoomSecret(): String {
        val bytes = ByteArray(32)
        java.security.SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    override fun onCleared() {
        super.onCleared()
        bleConnectionManager.stopServer()
        webSocketClient.disconnect()
        streamManager.stopLocalServer()
    }
}
