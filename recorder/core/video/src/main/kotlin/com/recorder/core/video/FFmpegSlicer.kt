package com.recorder.core.video

import android.os.Environment
import com.arthenica.mobileffmpeg.FFmpeg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FFmpegSlicer @Inject constructor() {

    private val allowedBaseDir: String
        get() = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
            "RecordingApp"
        ).canonicalPath

    private fun isPathSafe(path: String): Boolean {
        return try {
            val canonical = File(path).canonicalPath
            canonical.startsWith(allowedBaseDir)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun sliceVideo(
        sourcePath: String,
        startTimeMs: Long,
        endTimeMs: Long,
        outputPath: String
    ): FFmpegResult = withContext(Dispatchers.IO) {
        if (!isPathSafe(sourcePath) || !isPathSafe(outputPath)) {
            return@withContext FFmpegResult(
                success = false,
                outputPath = null,
                errorMessage = "Invalid path: must be within recording directory"
            )
        }

        val startSec = startTimeMs / 1000.0
        val durationSec = (endTimeMs - startTimeMs) / 1000.0

        if (durationSec <= 0) {
            return@withContext FFmpegResult(
                success = false,
                outputPath = null,
                errorMessage = "Invalid duration: start=${startTimeMs}ms end=${endTimeMs}ms"
            )
        }

        val startFormatted = formatTimestamp(startTimeMs)
        val durationFormatted = formatTimestamp(endTimeMs - startTimeMs)

        val command = arrayOf(
            "-ss", startFormatted,
            "-i", sourcePath,
            "-t", durationFormatted,
            "-c", "copy",
            outputPath
        )

        try {
            val rc = FFmpeg.execute(command)
            if (rc == 0) {
                FFmpegResult(success = true, outputPath = outputPath, errorMessage = null)
            } else {
                FFmpegResult(
                    success = false,
                    outputPath = null,
                    errorMessage = "FFmpeg exited with code $rc"
                )
            }
        } catch (e: Exception) {
            FFmpegResult(
                success = false,
                outputPath = null,
                errorMessage = e.message ?: "Unknown FFmpeg error"
            )
        }
    }

    suspend fun sliceVideoWithEvents(
        sourcePath: String,
        markers: List<SliceMarker>,
        outputDir: String,
        baseName: String
    ): List<FFmpegResult> = withContext(Dispatchers.IO) {
        markers.map { marker ->
            val outputName = "${baseName}_face_%03d.mp4".format(marker.index)
            val outputPath = "$outputDir/$outputName"

            sliceVideo(
                sourcePath = sourcePath,
                startTimeMs = marker.startTimeMs,
                endTimeMs = marker.endTimeMs,
                outputPath = outputPath
            )
        }
    }

    private fun formatTimestamp(ms: Long): String {
        val totalSeconds = ms / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        val millis = ms % 1000
        return "%02d:%02d:%02d.%03d".format(hours, minutes, seconds, millis)
    }

    data class SliceMarker(
        val index: Int,
        val startTimeMs: Long,
        val endTimeMs: Long,
        val label: String
    )

    data class FFmpegResult(
        val success: Boolean,
        val outputPath: String?,
        val errorMessage: String?
    )
}
