package com.recorder.core.streaming

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalServerManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var server: LocalWebSocketServer? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _serverInfo = MutableStateFlow<ServerInfo?>(null)
    val serverInfo: StateFlow<ServerInfo?> = _serverInfo.asStateFlow()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    fun start(port: Int = 3001, onCommand: (String) -> Unit) {
        if (server != null) return

        val wsServer = LocalWebSocketServer(
            port = port,
            onCommand = onCommand,
            onClientConnected = { },
            onClientDisconnected = { }
        )

        wsServer.isReuseAddr = true
        wsServer.start()

        val ipAddress = getDeviceIpAddress()
        val roomCode = wsServer.code
        val roomSecret = wsServer.authSecret

        server = wsServer
        _isRunning.value = true
        _serverInfo.value = ServerInfo(
            ipAddress = ipAddress,
            port = port,
            roomCode = roomCode,
            roomSecret = roomSecret,
            wsUrl = "ws://$ipAddress:$port",
            publicIp = null,
            publicWsUrl = null
        )

        Log.i(TAG, "Local server started at ws://$ipAddress:$port (room=$roomCode)")

        scope.launch {
            val publicIp = getPublicIp()
            if (publicIp != null) {
                val current = _serverInfo.value
                if (current != null) {
                    _serverInfo.value = current.copy(
                        publicIp = publicIp,
                        publicWsUrl = "ws://$publicIp:$port"
                    )
                    Log.i(TAG, "Public IP detected: $publicIp")
                }
            } else {
                Log.w(TAG, "Could not detect public IP")
            }
        }
    }

    suspend fun getPublicIp(): String? {
        return try {
            val request = Request.Builder()
                .url("https://api.ipify.org")
                .build()
            val response = httpClient.newCall(request).execute()
            val ip = response.body?.string()?.trim()
            response.close()
            if (ip.isNullOrEmpty() || !ip.matches(Regex("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$"))) {
                null
            } else {
                ip
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get public IP", e)
            null
        }
    }

    fun stop() {
        server?.stop(1000)
        server = null
        _isRunning.value = false
        _serverInfo.value = null
        Log.i(TAG, "Local server stopped")
    }

    fun sendStatus(statusJson: String) {
        server?.sendStatus(statusJson)
    }

    fun sendFrame(base64Data: String) {
        server?.sendFrame(base64Data)
    }

    fun getDeviceIpAddress(): String {
        try {
            val wifiManager =
                context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val wifiInfo = wifiManager.connectionInfo
            val wifiIp = wifiInfo.ipAddress
            if (wifiIp != 0) {
                return String.format(
                    "%d.%d.%d.%d",
                    wifiIp and 0xff,
                    wifiIp shr 8 and 0xff,
                    wifiIp shr 16 and 0xff,
                    wifiIp shr 24 and 0xff
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get WiFi IP", e)
        }

        try {
            for (intf in NetworkInterface.getNetworkInterfaces()) {
                for (addr in intf.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        return addr.hostAddress ?: "0.0.0.0"
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get network IP", e)
        }

        return "0.0.0.0"
    }

    data class ServerInfo(
        val ipAddress: String,
        val port: Int,
        val roomCode: String,
        val roomSecret: String,
        val wsUrl: String,
        val publicIp: String? = null,
        val publicWsUrl: String? = null
    )

    companion object {
        private const val TAG = "LocalServerManager"
    }
}
