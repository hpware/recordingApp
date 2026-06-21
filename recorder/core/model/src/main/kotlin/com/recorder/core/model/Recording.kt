package com.recorder.core.model

import java.io.File

data class Recording(
    val id: String,
    val filePath: String,
    val fileName: String,
    val duration: Long,
    val timestamp: Long,
    val type: RecordingType,
    val resolution: String,
    val lensUsed: String,
    val faceEventCount: Int = 0
) {
    val file: File get() = File(filePath)
    val durationFormatted: String
        get() {
            val seconds = duration / 1000
            val minutes = seconds / 60
            val hours = minutes / 60
            return if (hours > 0) String.format("%d:%02d:%02d", hours, minutes % 60, seconds % 60)
            else String.format("%02d:%02d", minutes, seconds % 60)
        }
}

enum class RecordingType(val folderName: String) {
    MANUAL("Manual"),
    AUTO_CUT("AutoCuts")
}
