package com.recorder.core.model

data class FaceEvent(
    val timestampMs: Long,
    val type: FaceEventType,
    val faceCount: Int,
    val trackingId: Int? = null,
    val boundingBox: FaceBoundingBox? = null
)

enum class FaceEventType {
    FACE_ENTER,
    FACE_LEAVE,
    FACE_COUNT_CHANGE
}

data class FaceBoundingBox(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)
