package com.recorder.core.camera

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.TotalCaptureResult
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.util.Range
import android.view.Surface
import com.recorder.core.model.CameraInfo
import com.recorder.core.model.ConnectionState
import com.recorder.core.model.LensType
import com.recorder.core.model.RecorderState
import com.recorder.core.model.RecordingStatus
import com.recorder.core.model.VideoSize
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CameraEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val cameraSelector = PhysicalCameraSelector(context)
    private val superSteadyManager = SuperSteadyManager(cameraManager)
    private val videoRecorder = VideoRecorder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var cameraThread: HandlerThread? = null
    private var cameraHandler: Handler? = null

    private var cameraDevice: CameraDevice? = null
    private var currentCameraInfo: CameraInfo? = null
    private var previewSurface: Surface? = null
    private var availableCameras: List<CameraInfo> = emptyList()
    private var currentPhysicalCameraId: String? = null

    private var imageReader: ImageReader? = null
    private var frameListener: FrameListener? = null

    private var recordingStartTimeMs: Long = 0L
    private var timerJob: Job? = null

    private val _state = MutableStateFlow(RecorderState())
    val state: StateFlow<RecorderState> = _state.asStateFlow()

    fun interface FrameListener {
        fun onFrame(image: android.media.Image, rotation: Int)
    }

    init {
        startCameraThread()
    }

    fun enumerateCameras(): List<CameraInfo> {
        availableCameras = cameraSelector.enumerateCameras()
        return availableCameras
    }

    fun setFrameListener(listener: FrameListener?) {
        frameListener = listener
    }

    fun setPreviewSurface(surface: Surface) {
        previewSurface = surface
        cameraDevice?.let { startPreviewSession(it) }
    }

    @SuppressLint("MissingPermission")
    fun openCamera(cameraId: String) {
        val handler = cameraHandler ?: run {
            Log.e(TAG, "Camera thread not started")
            return
        }

        val previousCameraId = cameraDevice?.id
        closeCamera()
        _state.update { it.copy(connectionState = ConnectionState.CONNECTING) }

        val delayMs = if (previousCameraId != null && previousCameraId != cameraId) {
            CameraCompatibility.getCameraReopenDelayMs()
        } else {
            0L
        }

        scope.launch {
            if (delayMs > 0) {
                delay(delayMs)
            }
            try {
                setupImageReader(cameraId)
                cameraManager.openCamera(cameraId, cameraStateCallback, handler)
            } catch (e: SecurityException) {
                Log.e(TAG, "Camera permission not granted", e)
                _state.update { it.copy(connectionState = ConnectionState.DISCONNECTED) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to open camera $cameraId", e)
                _state.update {
                    it.copy(
                        connectionState = ConnectionState.DISCONNECTED,
                        cameraError = "Failed to open camera: ${e.message}"
                    )
                }
                tryFallbackCamera(cameraId)
            }
        }
    }

    private fun tryFallbackCamera(failedCameraId: String) {
        val fallback = availableCameras.firstOrNull { it.id != failedCameraId }
        if (fallback != null) {
            Log.i(TAG, "Trying fallback camera ${fallback.id} (${fallback.lensType})")
            scope.launch {
                delay(200)
                try {
                    setupImageReader(fallback.id)
                    cameraManager.openCamera(fallback.id, cameraStateCallback, cameraHandler!!)
                } catch (e: Exception) {
                    Log.e(TAG, "Fallback camera also failed", e)
                    _state.update { it.copy(cameraError = "All cameras failed to open") }
                }
            }
        }
    }

    fun switchToPhysicalCamera(lensType: LensType) {
        val cameraInfo = currentCameraInfo ?: run {
            Log.e(TAG, "No camera is currently open")
            return
        }

        if (cameraInfo.lensType == lensType) return

        if (CameraCompatibility.shouldFallbackToDigitalZoom()) {
            Log.i(TAG, "Older Samsung: using digital zoom instead of physical camera switch")
            _state.update {
                it.copy(
                    currentLens = lensType,
                    cameraError = "Using digital zoom for this lens"
                )
            }
            return
        }

        if (!CameraCompatibility.supportsPhysicalCameraSwitch()) {
            Log.w(TAG, "Device does not support physical camera switching")
            _state.update { it.copy(cameraError = "Lens switching not supported on this device") }
            return
        }

        val physicalId = findPhysicalCameraId(cameraInfo, lensType)
        if (physicalId == null) {
            Log.w(TAG, "Physical camera for $lensType not found in ${cameraInfo.id}")
            _state.update { it.copy(cameraError = "Lens not available") }
            return
        }

        currentPhysicalCameraId = physicalId
        _state.update { it.copy(currentLens = lensType, cameraError = null) }

        if (_state.value.status == RecordingStatus.RECORDING) {
            reconfigureSessionWithPhysicalCamera(physicalId)
        }
    }

    fun startRecording(outputPath: String, resolution: VideoSize) {
        val device = cameraDevice ?: run {
            Log.e(TAG, "No camera device available")
            _state.update { it.copy(status = RecordingStatus.ERROR) }
            return
        }
        val surface = previewSurface ?: run {
            Log.e(TAG, "No preview surface available")
            _state.update { it.copy(status = RecordingStatus.ERROR) }
            return
        }

        try {
            val cameraInfo = currentCameraInfo
            videoRecorder.sensorOrientation = cameraInfo?.sensorOrientation ?: 0
            videoRecorder.isFrontCamera =
                cameraInfo?.facing == CameraCharacteristics.LENS_FACING_FRONT

            if (_state.value.isSuperSteadyEnabled) {
                val constraints = superSteadyManager.getSuperSteadyConstraints()
                val adjustedResolution = adjustResolutionForSuperSteady(resolution, constraints)
                videoRecorder.setupRecorder(outputPath, adjustedResolution)
                _state.update { it.copy(currentResolution = adjustedResolution) }
            } else {
                videoRecorder.setupRecorder(outputPath, resolution)
                _state.update { it.copy(currentResolution = resolution) }
            }

            val recorderSurface = videoRecorder.getRecordingSurface()
                ?: throw IllegalStateException("Recording surface is null")

            val surfaces = listOfNotNull(surface, recorderSurface)
            val physicalId = currentPhysicalCameraId

            videoRecorder.configureSession(
                cameraDevice = device,
                surfaces = surfaces,
                previewSurface = surface,
                physicalCameraId = physicalId,
                handler = cameraHandler,
                callback = object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        applySuperSteadySettings(session)
                        videoRecorder.startRecording(physicalId)
                        _state.update {
                            it.copy(status = RecordingStatus.RECORDING)
                        }
                        startElapsedTimer()
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Log.e(TAG, "Recording session configuration failed")
                        _state.update { it.copy(status = RecordingStatus.ERROR) }
                    }
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            _state.update { it.copy(status = RecordingStatus.ERROR) }
        }
    }

    fun stopRecording() {
        stopElapsedTimer()
        videoRecorder.stopRecording()
        _state.update {
            it.copy(status = RecordingStatus.IDLE, elapsedMs = 0)
        }
        cameraDevice?.let { startPreviewSession(it) }
    }

    fun pauseRecording() {
        videoRecorder.pauseRecording()
        if (videoRecorder.isPausedState()) {
            stopElapsedTimer()
            _state.update { it.copy(status = RecordingStatus.PAUSED) }
        }
    }

    fun resumeRecording() {
        videoRecorder.resumeRecording()
        if (!videoRecorder.isPausedState()) {
            startElapsedTimer()
            _state.update { it.copy(status = RecordingStatus.RECORDING) }
        }
    }

    fun enableSuperSteady() {
        if (!superSteadyManager.isSuperSteadyAvailable(currentCameraInfo?.id ?: "")) {
            Log.w(TAG, "Super Steady not available for current camera")
            return
        }

        _state.update { it.copy(isSuperSteadyEnabled = true) }

        val constraints = superSteadyManager.getSuperSteadyConstraints()
        if (constraints.forcesUltrawide) {
            switchToPhysicalCamera(LensType.ULTRAWIDE)
        }
    }

    fun disableSuperSteady() {
        _state.update { it.copy(isSuperSteadyEnabled = false) }
    }

    fun updateFaceState(detected: Boolean, count: Int) {
        _state.update { it.copy(faceDetected = detected, faceCount = count) }
    }

    fun release() {
        stopElapsedTimer()
        videoRecorder.release()
        closeCamera()
        imageReader?.close()
        imageReader = null
        stopCameraThread()
        _state.update {
            RecorderState(connectionState = ConnectionState.DISCONNECTED)
        }
    }

    private fun setupImageReader(cameraId: String) {
        imageReader?.close()
        imageReader = ImageReader.newInstance(
            ANALYSIS_WIDTH, ANALYSIS_HEIGHT,
            android.graphics.ImageFormat.YUV_420_888, 2
        ).apply {
            setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val chars = cameraManager.getCameraCharacteristics(cameraId)
                    val orientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
                    frameListener?.onFrame(image, orientation)
                } catch (e: Exception) {
                    Log.w(TAG, "Frame processing error", e)
                } finally {
                    image.close()
                }
            }, cameraHandler)
        }
    }

    private val cameraStateCallback = object : CameraDevice.StateCallback() {
        override fun onOpened(camera: CameraDevice) {
            cameraDevice = camera
            val cameraId = camera.id
            val cameraInfo = availableCameras.find { it.id == cameraId }
            currentCameraInfo = cameraInfo

            val superSteadyAvailable = superSteadyManager.isSuperSteadyAvailable(cameraId)

            _state.update {
                it.copy(
                    connectionState = ConnectionState.CONNECTED,
                    currentLens = cameraInfo?.lensType ?: LensType.WIDE,
                    isSuperSteadyAvailable = superSteadyAvailable
                )
            }
            Log.i(TAG, "Camera $cameraId opened (${cameraInfo?.lensType})")

            startPreviewSession(camera)
        }

        override fun onDisconnected(camera: CameraDevice) {
            Log.w(TAG, "Camera ${camera.id} disconnected")
            cameraDevice = null
            _state.update { it.copy(connectionState = ConnectionState.DISCONNECTED) }
            camera.close()
        }

        override fun onError(camera: CameraDevice, error: Int) {
            Log.e(TAG, "Camera ${camera.id} error: $error")
            cameraDevice = null
            _state.update {
                it.copy(
                    connectionState = ConnectionState.DISCONNECTED,
                    status = RecordingStatus.ERROR
                )
            }
            camera.close()
        }
    }

    private fun startPreviewSession(camera: CameraDevice) {
        val surface = previewSurface ?: run {
            Log.w(TAG, "No preview surface available, skipping preview session")
            return
        }

        try {
            val surfaces = mutableListOf(surface)
            imageReader?.surface?.let { surfaces.add(it) }

            val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
            request.addTarget(surface)
            imageReader?.surface?.let { request.addTarget(it) }
            request.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)

            val maxFps = CameraCompatibility.getMaxFps(1920, 1080)
            val fpsRange = Range(15, minOf(maxFps, 30))
            request.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, fpsRange)

            camera.createCaptureSession(
                surfaces,
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        try {
                            session.setRepeatingRequest(request.build(), null, cameraHandler)
                            Log.i(TAG, "Preview session started with ${surfaces.size} surfaces")
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to start preview repeating request", e)
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Log.e(TAG, "Preview session configuration failed")
                    }
                },
                cameraHandler
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create preview session", e)
        }
    }

    private fun findPhysicalCameraId(cameraInfo: CameraInfo, lensType: LensType): String? {
        for (physicalId in cameraInfo.physicalCameraIds) {
            try {
                val chars = cameraManager.getCameraCharacteristics(physicalId)
                val focalLengths = chars.get(
                    CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS
                ) ?: continue
                if (focalLengths.isEmpty()) continue
                val equiv = focalLengths[0] * FOCAL_LENGTH_CROP_FACTOR
                val classified = classifyFocalLength(equiv)
                if (classified == lensType) return physicalId
            } catch (e: Exception) {
                Log.w(TAG, "Failed to check physical camera $physicalId", e)
            }
        }

        if (lensType == LensType.WIDE) return cameraInfo.id
        return null
    }

    private fun classifyFocalLength(equiv35mm: Float): LensType {
        return when {
            equiv35mm < 20f -> LensType.ULTRAWIDE
            equiv35mm < 35f -> LensType.WIDE
            equiv35mm < 65f -> LensType.TELE_2X
            equiv35mm < 95f -> LensType.TELE_3X
            equiv35mm < 160f -> LensType.TELE_5X
            else -> LensType.TELE_10X
        }
    }

    private fun reconfigureSessionWithPhysicalCamera(physicalCameraId: String) {
        val device = cameraDevice ?: return
        val surface = previewSurface ?: return
        val recorderSurface = videoRecorder.getRecordingSurface() ?: return

        val surfaces = listOfNotNull(surface, recorderSurface)

        videoRecorder.configureSession(
            cameraDevice = device,
            surfaces = surfaces,
            previewSurface = surface,
            physicalCameraId = physicalCameraId,
            handler = cameraHandler,
            callback = object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    if (_state.value.status == RecordingStatus.RECORDING) {
                        videoRecorder.startRecording(physicalCameraId)
                    }
                    Log.i(TAG, "Session reconfigured for physical camera $physicalCameraId")
                }

                override fun onConfigureFailed(session: CameraCaptureSession) {
                    Log.e(TAG, "Failed to reconfigure session for physical camera")
                }
            }
        )
    }

    private fun applySuperSteadySettings(session: CameraCaptureSession) {
        val device = cameraDevice ?: return
        val surface = previewSurface ?: return

        val builder = device.createCaptureRequest(CameraDevice.TEMPLATE_RECORD)
        builder.addTarget(surface)
        videoRecorder.getRecordingSurface()?.let { builder.addTarget(it) }

        if (_state.value.isSuperSteadyEnabled) {
            superSteadyManager.enableSuperSteady(builder)
        } else {
            superSteadyManager.disableSuperSteady(builder)
        }

        builder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)

        try {
            session.setRepeatingRequest(builder.build(), captureCallback, cameraHandler)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply Super Steady settings", e)
        }
    }

    private val captureCallback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            session: CameraCaptureSession,
            request: CaptureRequest,
            result: TotalCaptureResult
        ) {
            if (_state.value.isSuperSteadyEnabled) {
                val active = superSteadyManager.isSuperSteadyActive(result)
                if (!active) {
                    Log.w(TAG, "Super Steady not active despite being enabled")
                }
            }
        }
    }

    private fun adjustResolutionForSuperSteady(
        requested: VideoSize,
        constraints: SuperSteadyManager.SuperSteadyConstraints
    ): VideoSize {
        val maxWidth = constraints.maxResolution.first
        val maxHeight = constraints.maxResolution.second
        val maxFps = constraints.maxFps

        val adjustedWidth = minOf(requested.width, maxWidth)
        val adjustedHeight = minOf(requested.height, maxHeight)
        val adjustedFps = minOf(requested.fps, maxFps)

        return VideoSize(adjustedWidth, adjustedHeight, adjustedFps)
    }

    private fun startElapsedTimer() {
        stopElapsedTimer()
        recordingStartTimeMs = System.currentTimeMillis()
        timerJob = scope.launch {
            while (true) {
                delay(TIMER_INTERVAL_MS)
                val elapsed = System.currentTimeMillis() - recordingStartTimeMs
                _state.update { it.copy(elapsedMs = elapsed) }
            }
        }
    }

    private fun stopElapsedTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun closeCamera() {
        try {
            cameraDevice?.close()
        } catch (_: Exception) { }
        cameraDevice = null
        currentCameraInfo = null
        currentPhysicalCameraId = null
    }

    private fun startCameraThread() {
        cameraThread = HandlerThread("CameraThread").also { it.start() }
        cameraHandler = cameraThread?.let { Handler(it.looper) }
    }

    private fun stopCameraThread() {
        cameraThread?.quitSafely()
        try {
            cameraThread?.join()
        } catch (_: InterruptedException) { }
        cameraThread = null
        cameraHandler = null
    }

    companion object {
        private const val TAG = "CameraEngine"
        private const val TIMER_INTERVAL_MS = 100L
        private const val FOCAL_LENGTH_CROP_FACTOR = 6.0f
        private const val ANALYSIS_WIDTH = 640
        private const val ANALYSIS_HEIGHT = 480
    }
}
