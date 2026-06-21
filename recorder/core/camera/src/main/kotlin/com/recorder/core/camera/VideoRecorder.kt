package com.recorder.core.camera

import android.annotation.SuppressLint
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.util.Log
import android.util.Range
import android.view.Surface
import com.recorder.core.camera.CameraCompatibility
import com.recorder.core.model.VideoSize
import java.io.FileDescriptor
import java.util.concurrent.Executors

class VideoRecorder {

    private var mediaRecorder: MediaRecorder? = null
    private var recordingSurface: Surface? = null
    private var captureSession: CameraCaptureSession? = null
    private var recordRequestBuilder: CaptureRequest.Builder? = null
    private var isRecording = false
    private var isPaused = false

    var sensorOrientation: Int = 0
    var isFrontCamera: Boolean = false
    var audioEnabled: Boolean = true
    var videoBitrate: Int = DEFAULT_BITRATE
    var audioBitrate: Int = DEFAULT_AUDIO_BITRATE
    var audioSampleRate: Int = DEFAULT_AUDIO_SAMPLE_RATE

    fun setupRecorder(
        outputPath: String,
        resolution: VideoSize,
        orientation: Int = sensorOrientation,
        frontCamera: Boolean = isFrontCamera
    ): Surface {
        sensorOrientation = orientation
        isFrontCamera = frontCamera

        releaseRecorder()

        val recorder = createRecorder(outputPath, resolution)
        mediaRecorder = recorder
        recordingSurface = recorder.surface
        return recorder.surface
    }

    fun setupRecorder(
        fileDescriptor: FileDescriptor,
        resolution: VideoSize,
        orientation: Int = sensorOrientation,
        frontCamera: Boolean = isFrontCamera
    ): Surface {
        sensorOrientation = orientation
        isFrontCamera = frontCamera

        releaseRecorder()

        val recorder = createRecorderFromFd(fileDescriptor, resolution)
        mediaRecorder = recorder
        recordingSurface = recorder.surface
        return recorder.surface
    }

    @SuppressLint("MissingPermission")
    fun configureSession(
        cameraDevice: CameraDevice,
        surfaces: List<Surface>,
        previewSurface: Surface?,
        physicalCameraId: String? = null,
        handler: Handler? = null,
        callback: CameraCaptureSession.StateCallback
    ) {
        val outputConfigs = surfaces.map { surface ->
            val config = OutputConfiguration(surface)
            if (physicalCameraId != null && surface == recordingSurface) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    config.setPhysicalCameraId(physicalCameraId)
                }
            }
            config
        }

        val sessionConfig = SessionConfiguration(
            SessionConfiguration.SESSION_REGULAR,
            outputConfigs,
            Executors.newSingleThreadExecutor(),
            object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    captureSession = session
                    previewSurface?.let { preview ->
                        recordRequestBuilder = createRecordRequest(
                            cameraDevice, preview
                        )
                    }
                    callback.onConfigured(session)
                }

                override fun onConfigureFailed(session: CameraCaptureSession) {
                    callback.onConfigureFailed(session)
                }
            }
        )

        cameraDevice.createCaptureSession(sessionConfig)
    }

    fun startRecording(physicalCameraId: String? = null) {
        val session = captureSession ?: run {
            Log.e(TAG, "Cannot start recording: no capture session")
            return
        }
        val builder = recordRequestBuilder ?: run {
            Log.e(TAG, "Cannot start recording: no capture request builder")
            return
        }

        try {
            mediaRecorder?.start()
            session.setRepeatingRequest(builder.build(), null, null)
            isRecording = true
            isPaused = false
            Log.i(TAG, "Recording started")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            throw e
        }
    }

    fun pauseRecording() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            Log.w(TAG, "Pause not supported below API 24")
            return
        }
        if (!isRecording || isPaused) return
        try {
            mediaRecorder?.pause()
            isPaused = true
            Log.i(TAG, "Recording paused")
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Failed to pause recording", e)
        }
    }

    fun resumeRecording() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            Log.w(TAG, "Resume not supported below API 24")
            return
        }
        if (!isRecording || !isPaused) return
        try {
            mediaRecorder?.resume()
            isPaused = false
            Log.i(TAG, "Recording resumed")
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Failed to resume recording", e)
        }
    }

    fun stopRecording() {
        if (!isRecording) return
        try {
            captureSession?.stopRepeating()
        } catch (_: Exception) { }

        try {
            mediaRecorder?.stop()
            Log.i(TAG, "Recording stopped")
        } catch (e: RuntimeException) {
            Log.w(TAG, "MediaRecorder.stop() failed (recording may be too short)", e)
        }

        isRecording = false
        isPaused = false
    }

    fun releaseSession() {
        try {
            captureSession?.close()
        } catch (_: Exception) { }
        captureSession = null
        recordRequestBuilder = null
    }

    fun releaseRecorder() {
        stopRecording()
        try {
            mediaRecorder?.release()
        } catch (_: Exception) { }
        mediaRecorder = null
        recordingSurface = null
    }

    fun release() {
        releaseSession()
        releaseRecorder()
    }

    fun getRecordingSurface(): Surface? = recordingSurface

    fun isActive(): Boolean = isRecording
    fun isPausedState(): Boolean = isPaused

    private fun createRecorder(outputPath: String, resolution: VideoSize): MediaRecorder {
        return MediaRecorder().apply {
            if (audioEnabled) {
                setAudioSource(MediaRecorder.AudioSource.CAMCORDER)
            }
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)

            if (audioEnabled) {
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(audioBitrate)
                setAudioSamplingRate(audioSampleRate)
            }

            val encoder = if (CameraCompatibility.shouldUseH264()) {
                MediaRecorder.VideoEncoder.H264
            } else {
                MediaRecorder.VideoEncoder.HEVC
            }
            setVideoEncoder(encoder)

            val maxFps = CameraCompatibility.getMaxFps(resolution.width, resolution.height)
            val safeFps = minOf(resolution.fps, maxFps)

            setVideoEncodingBitRate(videoBitrate)
            setVideoFrameRate(safeFps)
            setVideoSize(resolution.width, resolution.height)
            setOrientationHint(computeOrientationHint())
            setOutputFile(outputPath)
            try {
                prepare()
            } catch (e: RuntimeException) {
                Log.e(TAG, "MediaRecorder.prepare() failed at ${resolution.width}x${resolution.height}", e)
                release()
                throw e
            }
        }
    }

    private fun createRecorderFromFd(
        fd: FileDescriptor,
        resolution: VideoSize
    ): MediaRecorder {
        return MediaRecorder().apply {
            if (audioEnabled) {
                setAudioSource(MediaRecorder.AudioSource.CAMCORDER)
            }
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)

            if (audioEnabled) {
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(audioBitrate)
                setAudioSamplingRate(audioSampleRate)
            }

            val encoder = if (CameraCompatibility.shouldUseH264()) {
                MediaRecorder.VideoEncoder.H264
            } else {
                MediaRecorder.VideoEncoder.HEVC
            }
            setVideoEncoder(encoder)

            val maxFps = CameraCompatibility.getMaxFps(resolution.width, resolution.height)
            val safeFps = minOf(resolution.fps, maxFps)

            setVideoEncodingBitRate(videoBitrate)
            setVideoFrameRate(safeFps)
            setVideoSize(resolution.width, resolution.height)
            setOrientationHint(computeOrientationHint())
            setOutputFile(fd)
            try {
                prepare()
            } catch (e: RuntimeException) {
                Log.e(TAG, "MediaRecorder.prepare() failed at ${resolution.width}x${resolution.height}", e)
                release()
                throw e
            }
        }
    }

    private fun computeOrientationHint(): Int {
        return if (isFrontCamera) {
            (sensorOrientation + DEVICE_DEFAULT_ORIENTATION) % FULL_ROTATION
        } else {
            (sensorOrientation - DEVICE_DEFAULT_ORIENTATION + FULL_ROTATION) % FULL_ROTATION
        }
    }

    private fun createRecordRequest(
        cameraDevice: CameraDevice,
        previewSurface: Surface
    ): CaptureRequest.Builder {
        val builder = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_RECORD)
        builder.addTarget(previewSurface)
        recordingSurface?.let { builder.addTarget(it) }

        builder.set(
            CaptureRequest.CONTROL_AF_MODE,
            CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
        )
        builder.set(
            CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
            Range(MIN_FPS, MAX_FPS)
        )
        builder.set(
            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
        )

        return builder
    }

    companion object {
        private const val TAG = "VideoRecorder"
        private const val DEFAULT_BITRATE = 20_000_000
        private const val DEFAULT_AUDIO_BITRATE = 128_000
        private const val DEFAULT_AUDIO_SAMPLE_RATE = 44_100
        private const val FULL_ROTATION = 360
        private const val DEVICE_DEFAULT_ORIENTATION = 90
        private const val MIN_FPS = 15
        private const val MAX_FPS = 30
    }
}
