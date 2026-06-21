package com.recorder.core.facedetection

import com.recorder.core.model.FaceEvent
import com.recorder.core.model.FaceEventType
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AutoSliceMarker @Inject constructor() {

    private val events = mutableListOf<FaceEvent>()

    fun addEvent(event: FaceEvent) {
        events.add(event)
    }

    fun getMarkers(): List<SliceMarker> {
        val markers = mutableListOf<SliceMarker>()
        var index = 0
        var enterTimestamp: Long? = null
        var lastTrackingId: Int? = null

        for (event in events.sortedBy { it.timestampMs }) {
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
                            SliceMarker(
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
                FaceEventType.FACE_COUNT_CHANGE -> {
                    // Handled implicitly by enter/leave events
                }
            }
        }

        if (enterTimestamp != null) {
            val lastTimestamp = events.maxByOrNull { it.timestampMs }?.timestampMs ?: enterTimestamp
            markers.add(
                SliceMarker(
                    index = index,
                    startTimeMs = enterTimestamp,
                    endTimeMs = lastTimestamp,
                    label = "face_${lastTrackingId ?: index}"
                )
            )
        }

        return markers
    }

    fun exportToJson(): String {
        val markers = getMarkers()
        val jsonArray = JSONArray()

        for (marker in markers) {
            val obj = JSONObject().apply {
                put("index", marker.index)
                put("startTimeMs", marker.startTimeMs)
                put("endTimeMs", marker.endTimeMs)
                put("label", marker.label)
                put("durationMs", marker.endTimeMs - marker.startTimeMs)
            }
            jsonArray.put(obj)
        }

        val root = JSONObject().apply {
            put("markers", jsonArray)
            put("totalMarkers", markers.size)
            put("totalEvents", events.size)
        }

        return root.toString()
    }

    fun reset() {
        events.clear()
    }

    data class SliceMarker(
        val index: Int,
        val startTimeMs: Long,
        val endTimeMs: Long,
        val label: String
    )
}
