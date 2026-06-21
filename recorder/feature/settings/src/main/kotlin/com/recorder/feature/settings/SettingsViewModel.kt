package com.recorder.feature.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("recorder_settings", Context.MODE_PRIVATE)

    private val _defaultResolution = MutableStateFlow(
        prefs.getString(KEY_DEFAULT_RESOLUTION, "1080p30") ?: "1080p30"
    )
    val defaultResolution: StateFlow<String> = _defaultResolution.asStateFlow()

    private val _defaultLens = MutableStateFlow(
        prefs.getString(KEY_DEFAULT_LENS, "WIDE") ?: "WIDE"
    )
    val defaultLens: StateFlow<String> = _defaultLens.asStateFlow()

    private val _superSteadyDefault = MutableStateFlow(
        prefs.getBoolean(KEY_SUPER_STEADY_DEFAULT, false)
    )
    val superSteadyDefault: StateFlow<Boolean> = _superSteadyDefault.asStateFlow()

    private val _autoSliceEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_AUTO_SLICE_ENABLED, true)
    )
    val autoSliceEnabled: StateFlow<Boolean> = _autoSliceEnabled.asStateFlow()

    private val _streamingPort = MutableStateFlow(
        prefs.getInt(KEY_STREAMING_PORT, 8080)
    )
    val streamingPort: StateFlow<Int> = _streamingPort.asStateFlow()

    private val _wsServerUrl = MutableStateFlow(
        prefs.getString(KEY_WS_SERVER_URL, "") ?: ""
    )
    val wsServerUrl: StateFlow<String> = _wsServerUrl.asStateFlow()

    private val _wsRoomId = MutableStateFlow(
        prefs.getString(KEY_WS_ROOM_ID, "") ?: ""
    )
    val wsRoomId: StateFlow<String> = _wsRoomId.asStateFlow()

    private val _faceDetectionSensitivity = MutableStateFlow(
        prefs.getFloat(KEY_FACE_DETECTION_SENSITIVITY, 0.15f)
    )
    val faceDetectionSensitivity: StateFlow<Float> = _faceDetectionSensitivity.asStateFlow()

    fun setDefaultResolution(value: String) {
        _defaultResolution.value = value
        prefs.edit().putString(KEY_DEFAULT_RESOLUTION, value).apply()
    }

    fun setDefaultLens(value: String) {
        _defaultLens.value = value
        prefs.edit().putString(KEY_DEFAULT_LENS, value).apply()
    }

    fun setSuperSteadyDefault(value: Boolean) {
        _superSteadyDefault.value = value
        prefs.edit().putBoolean(KEY_SUPER_STEADY_DEFAULT, value).apply()
    }

    fun setAutoSliceEnabled(value: Boolean) {
        _autoSliceEnabled.value = value
        prefs.edit().putBoolean(KEY_AUTO_SLICE_ENABLED, value).apply()
    }

    fun setStreamingPort(value: Int) {
        _streamingPort.value = value
        prefs.edit().putInt(KEY_STREAMING_PORT, value).apply()
    }

    fun setWsServerUrl(value: String) {
        _wsServerUrl.value = value
        prefs.edit().putString(KEY_WS_SERVER_URL, value).apply()
    }

    fun setWsRoomId(value: String) {
        _wsRoomId.value = value
        prefs.edit().putString(KEY_WS_ROOM_ID, value).apply()
    }

    fun setFaceDetectionSensitivity(value: Float) {
        _faceDetectionSensitivity.value = value
        prefs.edit().putFloat(KEY_FACE_DETECTION_SENSITIVITY, value).apply()
    }

    companion object {
        private const val KEY_DEFAULT_RESOLUTION = "default_resolution"
        private const val KEY_DEFAULT_LENS = "default_lens"
        private const val KEY_SUPER_STEADY_DEFAULT = "super_steady_default"
        private const val KEY_AUTO_SLICE_ENABLED = "auto_slice_enabled"
        private const val KEY_STREAMING_PORT = "streaming_port"
        private const val KEY_WS_SERVER_URL = "ws_server_url"
        private const val KEY_WS_ROOM_ID = "ws_room_id"
        private const val KEY_FACE_DETECTION_SENSITIVITY = "face_detection_sensitivity"
    }
}
