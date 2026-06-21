package com.recorder.core.camera

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.util.Log
import com.recorder.core.camera.CameraCompatibility

class SuperSteadyManager(private val cameraManager: CameraManager) {

    private val superSteadyCache = mutableMapOf<String, Boolean>()

    fun isSuperSteadyAvailable(cameraId: String): Boolean {
        superSteadyCache[cameraId]?.let { return it }

        val available = detectSuperSteadySupport(cameraId)
        superSteadyCache[cameraId] = available
        return available
    }

    fun enableSuperSteady(builder: CaptureRequest.Builder) {
        builder.set(
            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
        )
        Log.d(TAG, "Super Steady enabled via video stabilization mode")
    }

    fun disableSuperSteady(builder: CaptureRequest.Builder) {
        builder.set(
            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF
        )
    }

    fun isSuperSteadyActive(result: TotalCaptureResult): Boolean {
        val stabilizationMode = result.get(CaptureResult.CONTROL_VIDEO_STABILIZATION_MODE)
        return stabilizationMode == CaptureResult.CONTROL_VIDEO_STABILIZATION_MODE_ON
    }

    fun getSuperSteadyConstraints(): SuperSteadyConstraints {
        return SuperSteadyConstraints(
            forcesUltrawide = true,
            maxResolution = MAX_SUPER_STEADY_RESOLUTION,
            maxFps = MAX_SUPER_STEADY_FPS
        )
    }

    private fun detectSuperSteadySupport(cameraId: String): Boolean {
        return try {
            val chars = cameraManager.getCameraCharacteristics(cameraId)
            val videoStabModes = chars.get(
                CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES
            ) ?: intArrayOf()

            val hasVideoStabilization = videoStabModes.contains(
                CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
            )

            if (hasVideoStabilization) {
                Log.d(TAG, "Video stabilization available for camera $cameraId")
            }

            if (!CameraCompatibility.isSamsung) {
                return hasVideoStabilization
            }

            val vendorPrefixes = CameraCompatibility.getVendorTagPrefixes()
            val keys = chars.keys
            for (key in keys) {
                val name = key.name ?: continue
                if (vendorPrefixes.any { name.startsWith(it) } && name.contains("steady", ignoreCase = true)) {
                    Log.d(TAG, "Found Samsung Super Steady vendor tag: $name")
                    return true
                }
            }

            hasVideoStabilization
        } catch (e: Exception) {
            Log.w(TAG, "Error detecting Super Steady for camera $cameraId", e)
            false
        }
    }

    data class SuperSteadyConstraints(
        val forcesUltrawide: Boolean,
        val maxResolution: Pair<Int, Int>,
        val maxFps: Int
    )

    companion object {
        private const val TAG = "SuperSteadyManager"
        private val MAX_SUPER_STEADY_RESOLUTION = 1920 to 1080
        private const val MAX_SUPER_STEADY_FPS = 30
    }
}
