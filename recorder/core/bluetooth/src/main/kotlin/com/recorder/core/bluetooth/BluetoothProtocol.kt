package com.recorder.core.bluetooth

import com.recorder.core.model.DecodedCommand
import com.recorder.core.model.RecorderState
import com.recorder.core.model.RecordingStatus
import com.recorder.core.model.RemoteCommand

sealed class BluetoothMessage {
    data class Command(val remoteCommand: RemoteCommand, val params: List<String> = emptyList()) : BluetoothMessage()
    data class Response(val command: RemoteCommand, val status: ResponseStatus, val data: String? = null) : BluetoothMessage()
    data class StatusUpdate(val state: RecorderState) : BluetoothMessage()
    data class PreviewData(val frameData: ByteArray) : BluetoothMessage() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is PreviewData) return false
            return frameData.contentEquals(other.frameData)
        }
        override fun hashCode(): Int = frameData.contentHashCode()
    }
}

enum class ResponseStatus(val code: String) {
    OK("OK"),
    ERROR("ERR"),
    UNSUPPORTED("UNSUPPORTED");

    companion object {
        fun fromCode(code: String): ResponseStatus = when (code) {
            "OK" -> OK
            "ERR" -> ERROR
            "UNSUPPORTED" -> UNSUPPORTED
            else -> ERROR
        }
    }
}

object BluetoothProtocol {

    fun encodeCommand(command: RemoteCommand, params: List<String> = emptyList()): String {
        val parts = buildList {
            add("CMD")
            add(command.command)
            addAll(params)
        }
        return parts.joinToString(":") + "\n"
    }

    fun encodeResponse(command: RemoteCommand, status: ResponseStatus, data: String? = null): String {
        return buildString {
            append("RSP:")
            append(command.command)
            append(':')
            append(status.code)
            if (data != null) {
                append(':')
                append(data)
            }
            append('\n')
        }
    }

    fun encodeStatus(state: RecorderState): String {
        val statusStr = when (state.status) {
            RecordingStatus.IDLE -> "idle"
            RecordingStatus.RECORDING -> "recording"
            RecordingStatus.PAUSED -> "paused"
            RecordingStatus.ERROR -> "error"
        }
        val lensStr = state.currentLens.label
        val resStr = "${state.currentResolution.width}x${state.currentResolution.height}"
        return "STATUS:$statusStr:${state.elapsedMs}:$lensStr:$resStr\n"
    }

    fun encodePreview(data: ByteArray): String {
        return "PREVIEW:${data.size}\n"
    }

    fun decode(raw: String): BluetoothMessage? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        return try {
            when {
                trimmed.startsWith("CMD:") -> decodeCommand(trimmed)
                trimmed.startsWith("RSP:") -> decodeResponse(trimmed)
                trimmed.startsWith("STATUS:") -> decodeStatus(trimmed)
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeCommand(raw: String): BluetoothMessage.Command? {
        val decoded = RemoteCommand.decode(raw) ?: return null
        val remoteCommand = RemoteCommand.entries.find { it.command == decoded.command } ?: return null
        return BluetoothMessage.Command(remoteCommand, decoded.params)
    }

    private fun decodeResponse(raw: String): BluetoothMessage.Response? {
        val parts = raw.removePrefix("RSP:").split(":")
        if (parts.size < 2) return null
        val commandName = parts[0]
        val statusCode = parts[1]
        val data = parts.getOrNull(2)
        val remoteCommand = RemoteCommand.entries.find { it.command == commandName } ?: return null
        val status = ResponseStatus.fromCode(statusCode)
        return BluetoothMessage.Response(remoteCommand, status, data)
    }

    private fun decodeStatus(raw: String): BluetoothMessage.StatusUpdate? {
        val parts = raw.removePrefix("STATUS:").split(":")
        if (parts.size < 4) return null
        val statusStr = parts[0]
        val elapsedMs = parts[1].toLongOrNull() ?: return null
        val lensStr = parts[2]
        val resStr = parts[3]

        val recordingStatus = when (statusStr) {
            "idle" -> RecordingStatus.IDLE
            "recording" -> RecordingStatus.RECORDING
            "paused" -> RecordingStatus.PAUSED
            "error" -> RecordingStatus.ERROR
            else -> return null
        }

        val resParts = resStr.split("x")
        val width = resParts.getOrNull(0)?.toIntOrNull() ?: 1920
        val height = resParts.getOrNull(1)?.toIntOrNull() ?: 1080

        val lensType = com.recorder.core.model.LensType.entries.find { it.label == lensStr }
            ?: com.recorder.core.model.LensType.WIDE

        return BluetoothMessage.StatusUpdate(
            RecorderState(
                status = recordingStatus,
                elapsedMs = elapsedMs,
                currentLens = lensType,
                currentResolution = com.recorder.core.model.VideoSize(width, height, 30)
            )
        )
    }

    fun isValidMessage(raw: String): Boolean = decode(raw) != null
}
