package com.recorder.core.facedetection

import android.graphics.Rect
import com.recorder.core.model.FaceBoundingBox
import com.recorder.core.model.FaceEvent
import com.recorder.core.model.FaceEventType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FaceTrackingManager @Inject constructor() {

    private val visibleFaceIds = ConcurrentHashMap.newKeySet<Int>()

    private val _events = MutableStateFlow<List<FaceEvent>>(emptyList())
    val events: StateFlow<List<FaceEvent>> = _events.asStateFlow()

    private val _faceCurrentlyDetected = MutableStateFlow(false)
    val faceCurrentlyDetected: StateFlow<Boolean> = _faceCurrentlyDetected.asStateFlow()

    fun onFacesDetected(faces: List<FaceResult>, timestampMs: Long) {
        val currentIds = faces.mapNotNull { it.trackingId }.toSet()
        val previousIds = visibleFaceIds.toSet()

        val newEvents = mutableListOf<FaceEvent>()

        val enteredIds = currentIds - previousIds
        for (id in enteredIds) {
            val face = faces.first { it.trackingId == id }
            newEvents.add(
                FaceEvent(
                    timestampMs = timestampMs,
                    type = FaceEventType.FACE_ENTER,
                    faceCount = currentIds.size,
                    trackingId = id,
                    boundingBox = face.boundingBox.toFaceBoundingBox()
                )
            )
        }

        val leftIds = previousIds - currentIds
        for (id in leftIds) {
            newEvents.add(
                FaceEvent(
                    timestampMs = timestampMs,
                    type = FaceEventType.FACE_LEAVE,
                    faceCount = currentIds.size,
                    trackingId = id
                )
            )
        }

        if (previousIds.size != currentIds.size && newEvents.none { it.type == FaceEventType.FACE_ENTER || it.type == FaceEventType.FACE_LEAVE }) {
            newEvents.add(
                FaceEvent(
                    timestampMs = timestampMs,
                    type = FaceEventType.FACE_COUNT_CHANGE,
                    faceCount = currentIds.size
                )
            )
        }

        visibleFaceIds.clear()
        visibleFaceIds.addAll(currentIds)

        if (newEvents.isNotEmpty()) {
            _events.value = _events.value + newEvents
        }

        _faceCurrentlyDetected.value = currentIds.isNotEmpty()
    }

    fun reset() {
        visibleFaceIds.clear()
        _events.value = emptyList()
        _faceCurrentlyDetected.value = false
    }

    private fun Rect.toFaceBoundingBox() = FaceBoundingBox(
        left = left,
        top = top,
        right = right,
        bottom = bottom
    )
}
