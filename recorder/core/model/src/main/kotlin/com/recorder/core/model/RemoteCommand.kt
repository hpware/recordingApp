package com.recorder.core.model

enum class RemoteCommand(val command: String) {
    START_RECORD("START_RECORD"),
    STOP_RECORD("STOP_RECORD"),
    PAUSE_RECORD("PAUSE_RECORD"),
    RESUME_RECORD("RESUME_RECORD"),
    MARK_EVENT("MARK_EVENT"),
    SWITCH_CAMERA("SWITCH_CAMERA"),
    SET_RESOLUTION("SET_RESOLUTION"),
    STATUS("STATUS"),
    PING("PING"),
    PONG("PONG");

    fun encode(label: String? = null): String {
        return if (label != null) "CMD:$command:$label\n"
        else "CMD:$command\n"
    }

    companion object {
        fun decode(raw: String): DecodedCommand? {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("CMD:")) return null
            val parts = trimmed.removePrefix("CMD:").split(":")
            val cmd = parts.getOrNull(0) ?: return null
            val params = parts.drop(1)
            return DecodedCommand(cmd, params)
        }
    }
}

data class DecodedCommand(
    val command: String,
    val params: List<String>
) {
    val label: String? get() = params.firstOrNull()
}

enum class RecordingStatus {
    IDLE,
    RECORDING,
    PAUSED,
    ERROR
}

data class RecorderState(
    val status: RecordingStatus = RecordingStatus.IDLE,
    val elapsedMs: Long = 0,
    val currentLens: LensType = LensType.WIDE,
    val currentResolution: VideoSize = VideoSize(1920, 1080, 30),
    val isSuperSteadyAvailable: Boolean = false,
    val isSuperSteadyEnabled: Boolean = false,
    val faceDetected: Boolean = false,
    val faceCount: Int = 0,
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val cameraError: String? = null
)

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING
}
