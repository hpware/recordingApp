package com.recorder.core.video

import com.recorder.core.model.FaceEvent
import com.recorder.core.model.FaceEventType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VideoProcessor @Inject constructor(
    private val fileManager: FileManager,
    private val ffmpegSlicer: FFmpegSlicer,
    private val metadataWriter: MetadataWriter
) {

    suspend fun processRecording(
        recordingPath: String,
        events: List<FaceEvent>,
        onProgress: (Float) -> Unit = {}
    ): ProcessingResult = withContext(Dispatchers.IO) {
        val recordingFile = File(recordingPath)
        if (!recordingFile.exists()) {
            return@withContext ProcessingResult(
                originalPath = recordingPath,
                autoCutPaths = emptyList(),
                metadataPath = "",
                success = false
            )
        }

        val baseName = recordingFile.nameWithoutExtension
        val markers = buildSliceMarkers(events)
        val autoCutPaths = mutableListOf<String>()

        onProgress(0.1f)

        if (markers.isNotEmpty()) {
            val outputDir = File(fileManager.getAutoCutPath(baseName, 0)).parentFile
                ?: return@withContext ProcessingResult(
                    originalPath = recordingPath,
                    autoCutPaths = emptyList(),
                    metadataPath = "",
                    success = false
                )

            val totalSteps = markers.size + 1
            var completedSteps = 0

            for (marker in markers) {
                val outputPath = outputDir.resolve("${baseName}_face_%03d.mp4".format(marker.index))
                val result = ffmpegSlicer.sliceVideo(
                    sourcePath = recordingPath,
                    startTimeMs = marker.startTimeMs,
                    endTimeMs = marker.endTimeMs,
                    outputPath = outputPath.absolutePath
                )

                if (result.success && result.outputPath != null) {
                    autoCutPaths.add(result.outputPath)
                }

                completedSteps++
                onProgress(0.1f + (0.7f * completedSteps / totalSteps))
            }
        }

        onProgress(0.85f)

        val metadataPath = fileManager.getMetadataPath(recordingFile.name)
        metadataWriter.saveMetadata(
            filePath = metadataPath,
            fileName = recordingFile.name,
            events = events,
            markers = markers
        )

        onProgress(1.0f)

        ProcessingResult(
            originalPath = recordingPath,
            autoCutPaths = autoCutPaths,
            metadataPath = metadataPath,
            success = true
        )
    }

    internal fun buildSliceMarkers(events: List<FaceEvent>): List<FFmpegSlicer.SliceMarker> {
        val sorted = events.filter {
            it.type == FaceEventType.FACE_ENTER || it.type == FaceEventType.FACE_LEAVE
        }.sortedBy { it.timestampMs }

        val markers = mutableListOf<FFmpegSlicer.SliceMarker>()
        var index = 0
        var enterTimestamp: Long? = null
        var lastTrackingId: Int? = null

        for (event in sorted) {
            when (event.type) {
                FaceEventType.FACE_ENTER -> {
                    if (enterTimestamp == null) {
                        enterTimestamp = event.timestampMs
                        lastTrackingId = event.trackingId
                    }
                }
                FaceEventType.FACE_LEAVE -> {
                    if (enterTimestamp != null) {
                        markers.add(
                            FFmpegSlicer.SliceMarker(
                                index = index++,
                                startTimeMs = enterTimestamp,
                                endTimeMs = event.timestampMs,
                                label = "face_${lastTrackingId ?: index}"
                            )
                        )
                        enterTimestamp = null
                        lastTrackingId = null
                    }
                }
                else -> {}
            }
        }

        if (enterTimestamp != null) {
            val lastTimestamp = events.maxByOrNull { it.timestampMs }?.timestampMs ?: enterTimestamp
            markers.add(
                FFmpegSlicer.SliceMarker(
                    index = index,
                    startTimeMs = enterTimestamp,
                    endTimeMs = lastTimestamp,
                    label = "face_${lastTrackingId ?: index}"
                )
            )
        }

        return markers
    }

    data class ProcessingResult(
        val originalPath: String,
        val autoCutPaths: List<String>,
        val metadataPath: String,
        val success: Boolean
    )
}
