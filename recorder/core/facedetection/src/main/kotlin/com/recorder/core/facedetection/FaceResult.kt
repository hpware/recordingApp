package com.recorder.core.facedetection

import android.graphics.Rect

data class FaceResult(
    val trackingId: Int?,
    val boundingBox: Rect,
    val isVisible: Boolean
)
