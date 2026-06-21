package com.recorder.feature.recordings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recorder.core.model.Recording
import com.recorder.core.model.RecordingType
import com.recorder.core.video.FileManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import javax.inject.Inject

@HiltViewModel
class RecordingsViewModel @Inject constructor(
    private val fileManager: FileManager,
) : ViewModel() {

    private val _manualRecordings = MutableStateFlow<List<Recording>>(emptyList())
    val manualRecordings: StateFlow<List<Recording>> = _manualRecordings.asStateFlow()

    private val _autoCutRecordings = MutableStateFlow<List<Recording>>(emptyList())
    val autoCutRecordings: StateFlow<List<Recording>> = _autoCutRecordings.asStateFlow()

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        loadRecordings()
    }

    fun loadRecordings() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val manual = withContext(Dispatchers.IO) {
                    fileManager.getManualRecordings().map { it.toRecording(RecordingType.MANUAL) }
                }
                val autoCuts = withContext(Dispatchers.IO) {
                    fileManager.getAutoCutRecordings().map { it.toRecording(RecordingType.AUTO_CUT) }
                }
                _manualRecordings.value = manual
                _autoCutRecordings.value = autoCuts
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index
    }

    fun deleteRecording(recording: Recording) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                fileManager.deleteFile(recording.filePath)
                val metadataPath = fileManager.getMetadataPath(recording.fileName)
                fileManager.deleteFile(metadataPath)
            }
            loadRecordings()
        }
    }

    fun refreshRecordings() {
        loadRecordings()
    }

    private fun File.toRecording(type: RecordingType): Recording {
        val metadata = readMetadata(this)
        val durationMs = metadata?.optLong("durationMs") ?: estimateDurationFromSize(length())
        val resolution = metadata?.optString("resolution")?.takeIf { it.isNotBlank() } ?: ""
        val lensUsed = metadata?.optString("lensUsed")?.takeIf { it.isNotBlank() } ?: ""
        val faceEventCount = metadata?.optInt("faceEventCount") ?: if (type == RecordingType.AUTO_CUT) {
            nameWithoutExtension.substringAfterLast("_face_").toIntOrNull() ?: 0
        } else 0

        return Recording(
            id = absolutePath.hashCode().toString(),
            filePath = absolutePath,
            fileName = name,
            duration = durationMs,
            timestamp = lastModified(),
            type = type,
            resolution = resolution,
            lensUsed = lensUsed,
            faceEventCount = faceEventCount,
        )
    }

    private fun readMetadata(file: File): JSONObject? {
        return try {
            val metadataDir = File(file.parentFile?.parentFile, "Metadata")
            val jsonFile = File(metadataDir, file.nameWithoutExtension + ".json")
            if (jsonFile.exists()) JSONObject(jsonFile.readText()) else null
        } catch (_: Exception) {
            null
        }
    }

    private fun estimateDurationFromSize(bytes: Long): Long {
        val bitrateBps = 8_000_000L
        return (bytes * 8 * 1000) / bitrateBps
    }
}
