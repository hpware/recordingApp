package com.recorder.core.facedetection

import android.graphics.Rect
import android.media.Image
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FaceDetectorProcessor @Inject constructor() {

    private val options = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
        .enableTracking()
        .setMinFaceSize(MIN_FACE_SIZE)
        .build()

    private val detector: FaceDetector = FaceDetection.getClient(options)

    private val isProcessing = AtomicBoolean(false)

    fun processFrame(
        image: Image,
        rotation: Int,
        onResult: (List<FaceResult>) -> Unit
    ) {
        if (!isProcessing.compareAndSet(false, true)) {
            return
        }

        val inputImage = InputImage.fromMediaImage(image, rotation)

        detector.process(inputImage)
            .addOnSuccessListener { faces ->
                val results = faces.map { face ->
                    FaceResult(
                        trackingId = face.trackingId,
                        boundingBox = face.boundingBox,
                        isVisible = true
                    )
                }
                onResult(results)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
            .addOnCompleteListener {
                isProcessing.set(false)
            }
    }

    fun close() {
        detector.close()
    }

    companion object {
        private const val MIN_FACE_SIZE = 0.15f
    }
}
