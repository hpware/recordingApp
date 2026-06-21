package com.recorder.feature.recorder

import android.media.Image
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recorder.core.bluetooth.BleConnectionManager
import com.recorder.core.bluetooth.CommandCallback
import com.recorder.core.bluetooth.CommandProcessor
import com.recorder.core.camera.CameraEngine
import com.recorder.core.facedetection.FaceDetectorProcessor
import com.recorder.core.facedetection.FaceResult
import com.recorder.core.facedetection.FaceTrackingManager
import com.recorder.core.model.CameraInfo
import com.recorder.core.model.LensType
import com.recorder.core.model.RecorderState
import com.recorder.core.model.RecordingStatus
import com.recorder.core.model.VideoSize
import com.recorder.core.streaming.StreamManager
import com.recorder.core.video.FileManager
import com.recorder.core.video.VideoProcessor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RecorderViewModel @Inject constructor(
    private val cameraEngine: CameraEngine,
    private val faceTrackingManager: FaceTrackingManager,
    private val faceDetectorProcessor: FaceDetectorProcessor,
    private val fileManager: FileManager,
    private val videoProcessor: VideoProcessor,
    private val streamManager: StreamManager,
    private val bleConnectionManager: BleConnectionManager,
) : ViewModel() {

    val recorderState: StateFlow<RecorderState> = cameraEngine.state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RecorderState())

    private val _availableCameras = MutableStateFlow<List<CameraInfo>>(emptyList())
    val availableCameras: StateFlow<List<CameraInfo>> = _availableCameras.asStateFlow()

    val faceDetected: StateFlow<Boolean> = faceTrackingManager.faceCurrentlyDetected
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _processingProgress = MutableStateFlow(0f)
    val processingProgress: StateFlow<Float> = _processingProgress.asStateFlow()

    private val _selectedResolution = MutableStateFlow(VideoSize(1920, 1080, 30))
    val selectedResolution: StateFlow<VideoSize> = _selectedResolution.asStateFlow()

    private val _cameraError = MutableStateFlow<String?>(null)
    val cameraError: StateFlow<String?> = _cameraError.asStateFlow()

    private val _bleError = MutableStateFlow<String?>(null)
    val bleError: StateFlow<String?> = _bleError.asStateFlow()

    private var lastRecordingPath: String? = null

    init {
        setupFrameProcessing()
        setupRemoteCommands()
        enumerateCameras()
        initializeBle()
    }

    fun getCameraEngine(): CameraEngine = cameraEngine

    private fun enumerateCameras() {
        val cameras = cameraEngine.enumerateCameras()
        if (cameras.isEmpty()) {
            _cameraError.value = "No cameras found on this device"
            return
        }
        _availableCameras.value = cameras
        _cameraError.value = null
        cameras.firstOrNull { it.lensType == LensType.WIDE }?.let { wideCamera ->
            cameraEngine.openCamera(wideCamera.id)
        }
    }

    private fun initializeBle() {
        try {
            if (!bleConnectionManager.isBleSupported()) {
                _bleError.value = "BLE not supported - use WebSocket mode"
                return
            }
            _bleError.value = null
        } catch (e: Exception) {
            Log.e(TAG, "BLE initialization failed", e)
            _bleError.value = "BLE initialization failed - use WebSocket mode"
        }
    }

    private fun setupFrameProcessing() {
        cameraEngine.setFrameListener(CameraEngine.FrameListener { image, rotation ->
            processFrame(image, rotation)
        })
    }

    private fun processFrame(image: Image, rotation: Int) {
        faceDetectorProcessor.processFrame(image, rotation) { faces ->
            onFacesDetected(faces)
        }

        val state = cameraEngine.state.value
        if (state.status == RecordingStatus.RECORDING || streamManager.streamState.value.localActive || streamManager.streamState.value.remoteActive) {
            streamManager.pushFrame(image, rotation)
        }
    }

    private fun onFacesDetected(faces: List<FaceResult>) {
        val timestampMs = System.currentTimeMillis()
        faceTrackingManager.onFacesDetected(faces, timestampMs)
        cameraEngine.updateFaceState(
            detected = faces.isNotEmpty(),
            count = faces.size
        )
    }

    private fun setupRemoteCommands() {
        val callback = object : CommandCallback {
            override fun onStartRecord() {
                startRecording()
            }

            override fun onStopRecord() {
                stopRecording()
            }

            override fun onPauseRecord() {
                pauseRecording()
            }

            override fun onResumeRecord() {
                resumeRecording()
            }

            override fun onMarkEvent(label: String) {
                val events = faceTrackingManager.events.value.toMutableList()
                events.add(
                    com.recorder.core.model.FaceEvent(
                        timestampMs = System.currentTimeMillis(),
                        type = com.recorder.core.model.FaceEventType.FACE_ENTER,
                        faceCount = 0
                    )
                )
            }

            override fun onSwitchCamera(lensType: String) {
                try {
                    val lens = LensType.valueOf(lensType)
                    switchLens(lens)
                } catch (_: Exception) {
                    switchLens(LensType.WIDE)
                }
            }

            override fun onSetResolution(resolution: String) {
                when (resolution) {
                    "1080p30" -> selectResolution(VideoSize(1920, 1080, 30))
                    "1080p60" -> selectResolution(VideoSize(1920, 1080, 60))
                    "4K30" -> selectResolution(VideoSize(3840, 2160, 30))
                    "4K60" -> selectResolution(VideoSize(3840, 2160, 60))
                }
            }

            override fun onStatusRequest() {
                val state = cameraEngine.state.value
                val statusJson = buildString {
                    append("{\"type\":\"status\",")
                    append("\"recording\":${state.status == RecordingStatus.RECORDING},")
                    append("\"elapsed\":${state.elapsedMs},")
                    append("\"lens\":\"${state.currentLens.label}\",")
                    append("\"resolution\":\"${_selectedResolution.value.shortLabel}\",")
                    append("\"faceDetected\":${state.faceDetected},")
                    append("\"faceCount\":${state.faceCount}}")
                }
                bleConnectionManager.sendResponse(statusJson)
                streamManager.sendStatus(statusJson)
            }
        }

        bleConnectionManager.setCommandCallback(callback)
    }

    fun startRecording() {
        val fileName = FileManager.generateFileName(prefix = "REC", extension = "mp4")
        val outputPath = fileManager.getManualRecordingPath(fileName)
        lastRecordingPath = outputPath
        cameraEngine.startRecording(outputPath, _selectedResolution.value)
    }

    fun stopRecording() {
        cameraEngine.stopRecording()
        val path = lastRecordingPath ?: return
        val events = faceTrackingManager.events.value

        viewModelScope.launch {
            _isProcessing.value = true
            _processingProgress.value = 0f
            try {
                videoProcessor.processRecording(path, events) { progress ->
                    _processingProgress.value = progress
                }
            } finally {
                _isProcessing.value = false
                _processingProgress.value = 0f
                faceTrackingManager.reset()
                lastRecordingPath = null
            }
        }
    }

    fun pauseRecording() {
        cameraEngine.pauseRecording()
    }

    fun resumeRecording() {
        cameraEngine.resumeRecording()
    }

    fun switchLens(lensType: LensType) {
        val cameras = _availableCameras.value
        val targetCamera = cameras.firstOrNull { it.lensType == lensType }
        if (targetCamera == null) {
            _cameraError.value = "Lens $lensType not available on this device"
            return
        }
        try {
            cameraEngine.openCamera(targetCamera.id)
            _cameraError.value = null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to switch to lens $lensType", e)
            _cameraError.value = "Failed to switch lens: ${e.message}"
        }
    }

    fun toggleSuperSteady() {
        val state = recorderState.value
        if (state.isSuperSteadyEnabled) {
            cameraEngine.disableSuperSteady()
        } else {
            cameraEngine.enableSuperSteady()
        }
    }

    fun selectResolution(size: VideoSize) {
        _selectedResolution.value = size
    }

    fun startLocalStream(port: Int = 8080) {
        streamManager.startLocalStream(port)
    }

    fun stopLocalStream() {
        streamManager.stopLocalStream()
    }

    fun startRemoteStream(serverUrl: String, roomId: String) {
        streamManager.startRemoteStream(serverUrl, roomId)
    }

    fun stopRemoteStream() {
        streamManager.stopRemoteStream()
    }

    override fun onCleared() {
        super.onCleared()
        faceDetectorProcessor.close()
        cameraEngine.release()
        streamManager.release()
    }

    private val VideoSize.shortLabel: String
        get() = when {
            is4K && fps >= 60 -> "4K60"
            is4K -> "4K30"
            is1080p && fps >= 60 -> "1080p60"
            is1080p -> "1080p30"
            else -> "${width}x${height}@${fps}"
        }

    companion object {
        private const val TAG = "RecorderViewModel"
    }
}
