package com.recorder.core.streaming

import android.util.Log
import com.recorder.core.streaming.BuildConfig
import fi.iki.elonen.NanoHTTPD
import org.json.JSONObject
import java.io.InputStream
import java.security.SecureRandom
import java.util.concurrent.BlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MjpegServer @Inject constructor() : NanoHTTPD(DEFAULT_PORT) {

    private val serverRunning = AtomicBoolean(false)
    private val connectedClients = ConcurrentHashMap<String, ClientStream>()
    private val clientCounter = AtomicInteger(0)

    private val authToken: String = generateToken()

    private fun generateToken(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun getAuthToken(): String = authToken

    override fun serve(session: IHTTPSession): Response {
        val token = session.parms["token"]
        if (token != authToken) {
            return newFixedLengthResponse(
                Response.Status.UNAUTHORIZED,
                MIME_PLAINTEXT,
                "Unauthorized"
            )
        }

        return when (session.uri) {
            "/" -> serveTestPage()
            "/stream" -> serveMjpegStream(session)
            "/status" -> serveStatus()
            else -> newFixedLengthResponse(
                Response.Status.NOT_FOUND,
                MIME_PLAINTEXT,
                "Not Found"
            )
        }
    }

    private fun serveTestPage(): Response {
        val html = buildString {
            appendLine("<!DOCTYPE html>")
            appendLine("<html><head><title>Camera Stream</title>")
            appendLine("<style>")
            appendLine("body{margin:0;background:#111;display:flex;flex-direction:column;align-items:center;}")
            appendLine("h1{color:#eee;font-family:system-ui;margin:16px 0;}")
            appendLine("img{max-width:100vw;max-height:90vh;object-fit:contain;}")
            appendLine("</style></head><body>")
            appendLine("<h1>Live Preview</h1>")
            appendLine("<img src=\"/stream?token=$authToken\" />")
            appendLine("</body></html>")
        }
        return newFixedLengthResponse(Response.Status.OK, "text/html", html)
    }

    private fun serveMjpegStream(session: IHTTPSession): Response {
        if (connectedClients.size >= MAX_CONCURRENT_CLIENTS) {
            return newFixedLengthResponse(
                Response.Status.SERVICE_UNAVAILABLE,
                MIME_PLAINTEXT,
                "Max connections reached"
            )
        }

        val clientId = "client-${clientCounter.incrementAndGet()}"
        val stream = MjpegStream(clientId)
        connectedClients[clientId] = ClientStream(stream)

        val response = newFixedLengthResponse(
            Response.Status.OK,
            "multipart/x-mixed-replace; boundary=$BOUNDARY",
            stream,
            -1
        )
        response.addHeader("Cache-Control", "no-cache, no-store, must-revalidate")
        response.addHeader("Pragma", "no-cache")
        response.addHeader("Connection", "close")
        return response
    }

    private fun serveStatus(): Response {
        val json = JSONObject().apply {
            put("server_running", serverRunning.get())
            put("connected_clients", connectedClients.size)
        }
        return newFixedLengthResponse(
            Response.Status.OK,
            "application/json",
            json.toString()
        )
    }

    fun pushFrame(jpegData: ByteArray) {
        val deadClients = mutableListOf<String>()
        for ((id, client) in connectedClients) {
            if (!client.stream.offerFrame(jpegData)) {
                deadClients.add(id)
            }
        }
        for (id in deadClients) {
            connectedClients.remove(id)
        }
    }

    fun startServer(port: Int = 8080) {
        if (serverRunning.getAndSet(true)) {
            return
        }
        try {
            setPort(port)
            start(SOCKET_READ_TIMEOUT, false)
            if (BuildConfig.DEBUG) Log.i(TAG, "MJPEG server started on port $port")
        } catch (e: Exception) {
            serverRunning.set(false)
            Log.e(TAG, "Failed to start MJPEG server", e)
            throw e
        }
    }

    fun stopServer() {
        if (!serverRunning.getAndSet(false)) return
        try {
            super.stop()
            for ((_, client) in connectedClients) {
                client.stream.close()
            }
            connectedClients.clear()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping MJPEG server", e)
        }
    }

    private fun setPort(port: Int) {
        try {
            val field = NanoHTTPD::class.java.getDeclaredField("myPort")
            field.isAccessible = true
            field.setInt(this, port)
        } catch (e: NoSuchFieldException) {
            try {
                val field = NanoHTTPD::class.java.getDeclaredField("listenPort")
                field.isAccessible = true
                field.setInt(this, port)
            } catch (e2: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Could not set port via reflection", e2)
            }
        }
    }

    val isRunning: Boolean get() = serverRunning.get()
    val clientCount: Int get() = connectedClients.size

    private class MjpegStream(private val clientId: String) : InputStream() {

        private val frameQueue: BlockingQueue<ByteArray> = LinkedBlockingQueue(MAX_QUEUED_FRAMES)
        private val closed = AtomicBoolean(false)
        private var currentFrame: ByteArray? = null
        private var currentOffset = 0
        private var headerBytes: ByteArray? = null
        private var headerOffset = 0

        fun offerFrame(jpegData: ByteArray): Boolean {
            if (closed.get()) return false
            if (frameQueue.remainingCapacity() == 0) {
                frameQueue.poll()
            }
            return frameQueue.offer(jpegData)
        }

        override fun close() {
            closed.set(true)
            frameQueue.clear()
            super.close()
        }

        override fun read(): Int {
            if (closed.get()) return -1

            val hdr = headerBytes
            if (hdr != null) {
                if (headerOffset < hdr.size) {
                    return hdr[headerOffset++].toInt() and 0xFF
                }
                headerBytes = null
                headerOffset = 0
            }

            val frame = currentFrame
            if (frame != null && currentOffset < frame.size) {
                return frame[currentOffset++].toInt() and 0xFF
            }

            val nextFrame = pollNextFrame() ?: return -1
            val boundary = buildBoundaryHeader(nextFrame.size)
            headerBytes = boundary
            headerOffset = 0
            currentFrame = nextFrame
            currentOffset = 0

            return read()
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (closed.get()) return -1
            if (len == 0) return 0

            var bytesWritten = 0
            while (bytesWritten < len) {
                val hdr = headerBytes
                if (hdr != null) {
                    val remaining = hdr.size - headerOffset
                    val toCopy = minOf(remaining, len - bytesWritten)
                    System.arraycopy(hdr, headerOffset, b, off + bytesWritten, toCopy)
                    headerOffset += toCopy
                    bytesWritten += toCopy
                    if (headerOffset >= hdr.size) {
                        headerBytes = null
                        headerOffset = 0
                    }
                    continue
                }

                val frame = currentFrame
                if (frame != null && currentOffset < frame.size) {
                    val remaining = frame.size - currentOffset
                    val toCopy = minOf(remaining, len - bytesWritten)
                    System.arraycopy(frame, currentOffset, b, off + bytesWritten, toCopy)
                    currentOffset += toCopy
                    bytesWritten += toCopy
                    continue
                }

                val nextFrame = pollNextFrame() ?: break
                headerBytes = buildBoundaryHeader(nextFrame.size)
                headerOffset = 0
                currentFrame = nextFrame
                currentOffset = 0
            }

            return if (bytesWritten == 0 && closed.get()) -1 else bytesWritten
        }

        private fun pollNextFrame(): ByteArray? {
            while (!closed.get()) {
                try {
                    val frame = frameQueue.poll(1000, TimeUnit.MILLISECONDS)
                    if (frame != null) return frame
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return null
                }
            }
            return null
        }

        private fun buildBoundaryHeader(contentLength: Int): ByteArray {
            return ("$CRLF--$BOUNDARY$CRLF" +
                "Content-Type: image/jpeg$CRLF" +
                "Content-Length: $contentLength$CRLF" +
                CRLF).toByteArray()
        }

        override fun available(): Int {
            val frame = currentFrame
            val frameRemaining = if (frame != null && currentOffset < frame.size) {
                frame.size - currentOffset
            } else 0
            val hdr = headerBytes
            val hdrRemaining = if (hdr != null && headerOffset < hdr.size) {
                hdr.size - headerOffset
            } else 0
            return frameRemaining + hdrRemaining
        }
    }

    private class ClientStream(val stream: MjpegStream)

    companion object {
        private const val TAG = "MjpegServer"
        private const val DEFAULT_PORT = 8080
        private const val BOUNDARY = "frame"
        private const val CRLF = "\r\n"
        private const val MAX_QUEUED_FRAMES = 3
        private const val MAX_CONCURRENT_CLIENTS = 5
    }
}
