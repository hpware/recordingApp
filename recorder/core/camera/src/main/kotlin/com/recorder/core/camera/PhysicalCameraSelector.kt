package com.recorder.core.camera

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.params.StreamConfigurationMap
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import com.recorder.core.model.CameraInfo
import com.recorder.core.model.LensType
import com.recorder.core.model.VideoSize

class PhysicalCameraSelector(context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private var hasLoggedDeviceInfo = false

    fun enumerateCameras(): List<CameraInfo> {
        if (!hasLoggedDeviceInfo) {
            CameraCompatibility.logDeviceInfo()
            hasLoggedDeviceInfo = true
        }

        val cameras = mutableListOf<CameraInfo>()
        for (cameraId in cameraManager.cameraIdList) {
            try {
                val chars = cameraManager.getCameraCharacteristics(cameraId)
                val cameraInfo = buildCameraInfo(cameraId, chars)
                cameras.add(cameraInfo)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to enumerate camera $cameraId", e)
            }
        }

        if (CameraCompatibility.shouldUseLogicalCameraOnly()) {
            Log.i(TAG, "Sony device: using logical camera only, filtering physical cameras")
            val mainBack = cameras.firstOrNull {
                it.facing == CameraCharacteristics.LENS_FACING_BACK
            }
            return if (mainBack != null) listOf(mainBack) else cameras.take(1)
        }

        if (!CameraCompatibility.supportsPhysicalCameraSwitch()) {
            Log.i(TAG, "Device does not support physical camera switch, returning logical cameras only")
            return cameras.filter { !it.isMultiCamera || it.physicalCameraIds.isEmpty() }
        }

        return cameras
    }

    fun getPhysicalCameraIds(cameraId: String): Set<String> {
        return try {
            val chars = cameraManager.getCameraCharacteristics(cameraId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                chars.physicalCameraIds
            } else {
                emptySet()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get physical camera IDs for $cameraId", e)
            emptySet()
        }
    }

    fun getSupportedVideoSizes(cameraId: String): List<VideoSize> {
        return try {
            val chars = cameraManager.getCameraCharacteristics(cameraId)
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?: return emptyList()
            queryVideoSizes(map)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get video sizes for $cameraId", e)
            emptyList()
        }
    }

    fun classifyLens(focalLengths: FloatArray): LensType {
        if (focalLengths.isEmpty()) return LensType.UNKNOWN
        val primaryFocalLength = focalLengths[0]
        val equiv35mm = primaryFocalLength * CROP_FACTOR
        return classifyByEquivFocalLength(equiv35mm)
    }

    fun findCameraByLensType(lensType: LensType): CameraInfo? {
        return enumerateCameras().find { it.lensType == lensType }
    }

    private fun buildCameraInfo(cameraId: String, chars: CameraCharacteristics): CameraInfo {
        val facing = chars.get(CameraCharacteristics.LENS_FACING)
            ?: CameraCharacteristics.LENS_FACING_EXTERNAL
        val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?: floatArrayOf()
        val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) ?: false
        val sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        val videoStabilizationModes = chars.get(
            CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES
        ) ?: intArrayOf()

        val physicalCameraIds: Set<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            chars.physicalCameraIds
        } else {
            emptySet()
        }
        val isMultiCamera = physicalCameraIds.size > 1

        val lensType = classifyLens(focalLengths)
        val supportedSizes = queryVideoSizes(
            chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        )

        return CameraInfo(
            id = cameraId,
            facing = facing,
            isMultiCamera = isMultiCamera,
            physicalCameraIds = physicalCameraIds,
            focalLengths = focalLengths,
            sensorOrientation = sensorOrientation,
            lensType = lensType,
            hasFlash = hasFlash,
            videoStabilizationModes = videoStabilizationModes,
            supportedSizes = supportedSizes
        )
    }

    private fun queryVideoSizes(map: StreamConfigurationMap?): List<VideoSize> {
        if (map == null) return emptyList()
        val sizes = map.getOutputSizes(MediaRecorder::class.java) ?: return emptyList()

        val videoSizes = mutableListOf<VideoSize>()
        for (size in sizes) {
            for (fps in TARGET_FPS_OPTIONS) {
                videoSizes.add(VideoSize(size.width, size.height, fps))
            }
        }

        return videoSizes.sortedWith(compareByDescending<VideoSize> { it.width }.thenByDescending { it.fps })
    }

    private fun classifyByEquivFocalLength(equiv35mm: Float): LensType {
        return when {
            equiv35mm < ULTRAWIDE_THRESHOLD -> LensType.ULTRAWIDE
            equiv35mm < WIDE_THRESHOLD -> LensType.WIDE
            equiv35mm < TELE_2X_THRESHOLD -> LensType.TELE_2X
            equiv35mm < TELE_3X_THRESHOLD -> LensType.TELE_3X
            equiv35mm < TELE_5X_THRESHOLD -> LensType.TELE_5X
            else -> LensType.TELE_10X
        }
    }

    companion object {
        private const val TAG = "PhysicalCameraSelector"
        private const val CROP_FACTOR = 6.0f
        private const val ULTRAWIDE_THRESHOLD = 20f
        private const val WIDE_THRESHOLD = 35f
        private const val TELE_2X_THRESHOLD = 65f
        private const val TELE_3X_THRESHOLD = 95f
        private const val TELE_5X_THRESHOLD = 160f
        private val TARGET_FPS_OPTIONS = intArrayOf(30, 60)
    }
}
