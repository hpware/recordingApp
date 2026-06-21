package com.recorder.core.video

import com.recorder.core.model.FaceBoundingBox
import com.recorder.core.model.FaceEvent
import com.recorder.core.model.FaceEventType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MetadataWriter @Inject constructor() {

    fun writeEventsJson(
        fileName: String,
        events: List<FaceEvent>,
        markers: List<FFmpegSlicer.SliceMarker>
    ): String {
        val root = JSONObject().apply {
            put("recording", fileName)
            put("events", eventsToJson(events))
            put("markers", markersToJson(markers))
            put("generatedAt", System.currentTimeMillis())
        }

        return root.toString(2)
    }

    fun saveMetadata(filePath: String, fileName: String, events: List<FaceEvent>, markers: List<FFmpegSlicer.SliceMarker>) {
        val json = writeEventsJson(fileName, events, markers)
        File(filePath).apply {
            parentFile?.mkdirs()
            writeText(json)
        }
    }

    fun readEventsJson(filePath: String): List<FaceEvent> {
        val file = File(filePath)
        if (!file.exists()) return emptyList()

        return try {
            val root = JSONObject(file.readText())
            val eventsArray = root.optJSONArray("events") ?: return emptyList()
            jsonToEvents(eventsArray)
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun readMarkersJson(filePath: String): List<FFmpegSlicer.SliceMarker> {
        val file = File(filePath)
        if (!file.exists()) return emptyList()

        return try {
            val root = JSONObject(file.readText())
            val markersArray = root.optJSONArray("markers") ?: return emptyList()
            jsonToMarkers(markersArray)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun eventsToJson(events: List<FaceEvent>): JSONArray {
        return JSONArray().apply {
            events.forEach { event ->
                put(JSONObject().apply {
                    put("timestampMs", event.timestampMs)
                    put("type", event.type.name)
                    put("faceCount", event.faceCount)
                    event.trackingId?.let { put("trackingId", it) }
                    event.boundingBox?.let { bb ->
                        put("boundingBox", JSONObject().apply {
                            put("left", bb.left)
                            put("top", bb.top)
                            put("right", bb.right)
                            put("bottom", bb.bottom)
                        })
                    }
                })
            }
        }
    }

    private fun markersToJson(markers: List<FFmpegSlicer.SliceMarker>): JSONArray {
        return JSONArray().apply {
            markers.forEach { marker ->
                put(JSONObject().apply {
                    put("index", marker.index)
                    put("startTimeMs", marker.startTimeMs)
                    put("endTimeMs", marker.endTimeMs)
                    put("label", marker.label)
                    put("durationMs", marker.endTimeMs - marker.startTimeMs)
                })
            }
        }
    }

    private fun jsonToEvents(array: JSONArray): List<FaceEvent> {
        return (0 until array.length()).mapNotNull { i ->
            try {
                val obj = array.getJSONObject(i)
                val typeStr = obj.getString("type")
                val type = FaceEventType.valueOf(typeStr)
                val bb = obj.optJSONObject("boundingBox")?.let {
                    FaceBoundingBox(
                        left = it.getInt("left"),
                        top = it.getInt("top"),
                        right = it.getInt("right"),
                        bottom = it.getInt("bottom")
                    )
                }
                FaceEvent(
                    timestampMs = obj.getLong("timestampMs"),
                    type = type,
                    faceCount = obj.getInt("faceCount"),
                    trackingId = obj.optInt("trackingId").takeIf { !obj.isNull("trackingId") },
                    boundingBox = bb
                )
            } catch (e: Exception) {
                null
            }
        }
    }

    private fun jsonToMarkers(array: JSONArray): List<FFmpegSlicer.SliceMarker> {
        return (0 until array.length()).mapNotNull { i ->
            try {
                val obj = array.getJSONObject(i)
                FFmpegSlicer.SliceMarker(
                    index = obj.getInt("index"),
                    startTimeMs = obj.getLong("startTimeMs"),
                    endTimeMs = obj.getLong("endTimeMs"),
                    label = obj.getString("label")
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}
