package com.recorder.core.streaming

import android.util.Log
import org.java_websocket.WebSocket
import org.java_websocket.handshake.ClientHandshake
import org.java_websocket.server.WebSocketServer
import org.json.JSONObject
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

class LocalWebSocketServer(
    port: Int = 3001,
    private val onCommand: (String) -> Unit,
    private val onClientConnected: () -> Unit,
    private val onClientDisconnected: () -> Unit
) : WebSocketServer(InetSocketAddress(port)) {

    private val authenticatedClients = ConcurrentHashMap.newKeySet<WebSocket>()
    private val roomCode = generateRoomCode()
    private val roomSecret = generateRoomSecret()

    val authSecret: String get() = roomSecret
    val code: String get() = roomCode

    override fun onOpen(conn: WebSocket, handshake: ClientHandshake) {
        Log.i(TAG, "Client connected: ${conn.remoteSocketAddress}")
    }

    override fun onClose(conn: WebSocket, code: Int, reason: String, remote: Boolean) {
        authenticatedClients.remove(conn)
        Log.i(TAG, "Client disconnected")
        if (authenticatedClients.isEmpty()) {
            onClientDisconnected()
        }
    }

    override fun onMessage(conn: WebSocket, message: String) {
        if (message.contains("\"join_room\"")) {
            handleJoinRoom(conn, message)
            return
        }

        if (conn !in authenticatedClients) {
            conn.send("{\"type\":\"error\",\"message\":\"Not authenticated\"}")
            return
        }

        onCommand(message)
    }

    override fun onError(conn: WebSocket?, ex: Exception) {
        Log.e(TAG, "WebSocket error", ex)
    }

    override fun onStart() {
        Log.i(TAG, "Local WebSocket server started on port ${port}")
    }

    private fun handleJoinRoom(conn: WebSocket, message: String) {
        try {
            val json = JSONObject(message)
            val room = json.optString("room", "")
            val secret = json.optString("secret", "")
            val role = json.optString("role", "controller")

            if (room != roomCode) {
                conn.send("{\"type\":\"error\",\"message\":\"Invalid room code\"}")
                return
            }

            if (role == "controller" && secret != roomSecret) {
                conn.send("{\"type\":\"error\",\"message\":\"Invalid room secret\"}")
                conn.close()
                return
            }

            authenticatedClients.add(conn)
            conn.send(
                """{"type":"room_joined","room":"$roomCode","role":"$role","peers":${authenticatedClients.size}}"""
            )
            onClientConnected()
            Log.i(TAG, "Client authenticated and joined room")
        } catch (e: Exception) {
            conn.send("{\"type\":\"error\",\"message\":\"Invalid message format\"}")
        }
    }

    fun sendToAll(message: String) {
        for (client in authenticatedClients) {
            try {
                client.send(message)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to send to client", e)
            }
        }
    }

    fun sendStatus(statusJson: String) {
        sendToAll(statusJson)
    }

    fun sendFrame(base64Data: String) {
        sendToAll("""{"type":"preview_frame","data":"$base64Data"}""")
    }

    companion object {
        private const val TAG = "LocalWSServer"

        private fun generateRoomCode(): String {
            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            return (1..6).map { chars[SecureRandom().nextInt(chars.length)] }.joinToString("")
        }

        private fun generateRoomSecret(): String {
            val bytes = ByteArray(32)
            SecureRandom().nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
