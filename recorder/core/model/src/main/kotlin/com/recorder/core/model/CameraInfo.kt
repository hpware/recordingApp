package com.recorder.core.model

data class CameraInfo(
    val id: String,
    val facing: Int,
    val isMultiCamera: Boolean,
    val physicalCameraIds: Set<String>,
    val focalLengths: FloatArray,
    val sensorOrientation: Int,
    val lensType: LensType,
    val hasFlash: Boolean,
    val videoStabilizationModes: IntArray,
    val supportedSizes: List<VideoSize>
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CameraInfo) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}

enum class LensType(val label: String, val zoomFactor: Float) {
    ULTRAWIDE("0.7x", 0.7f),
    WIDE("1x", 1.0f),
    TELE_2X("2x", 2.0f),
    TELE_3X("3x", 3.0f),
    TELE_5X("5x", 5.0f),
    TELE_10X("10x", 10.0f),
    UNKNOWN("?", 1.0f)
}

data class VideoSize(
    val width: Int,
    val height: Int,
    val fps: Int
) {
    val label: String get() = "${width}x${height}@${fps}fps"
    val is4K: Boolean get() = width >= 3840
    val is1080p: Boolean get() = width == 1920 && height == 1080
}
