package com.recorder.core.video

import android.os.Environment
import com.recorder.core.model.RecordingType
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FileManager @Inject constructor() {

    private val baseDir: File
        get() = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
            "RecordingApp"
        )

    private val manualDir: File get() = File(baseDir, RecordingType.MANUAL.folderName)
    private val autoCutDir: File get() = File(baseDir, RecordingType.AUTO_CUT.folderName)
    private val metadataDir: File get() = File(baseDir, "Metadata")

    fun ensureDirectories() {
        baseDir.mkdirs()
        manualDir.mkdirs()
        autoCutDir.mkdirs()
        metadataDir.mkdirs()
    }

    fun sanitizeFileName(name: String): String {
        return name
            .replace("..", "")
            .replace("/", "")
            .replace("\\", "")
            .replace("\u0000", "")
            .replace(Regex("[^a-zA-Z0-9._-]"), "")
            .take(200)
    }

    fun getManualRecordingPath(fileName: String): String {
        ensureDirectories()
        return File(manualDir, sanitizeFileName(fileName)).absolutePath
    }

    fun getAutoCutPath(baseName: String, index: Int): String {
        ensureDirectories()
        val sanitized = sanitizeFileName(baseName)
        val name = "${sanitized}_face_%03d.mp4".format(index)
        return File(autoCutDir, name).absolutePath
    }

    fun getMetadataPath(fileName: String): String {
        ensureDirectories()
        val sanitized = sanitizeFileName(fileName)
        val jsonName = sanitized.substringBeforeLast(".") + ".json"
        return File(metadataDir, jsonName).absolutePath
    }

    fun getManualRecordings(): List<File> {
        return manualDir.listFiles()
            ?.filter { it.isFile && it.extension == "mp4" }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun getAutoCutRecordings(): List<File> {
        return autoCutDir.listFiles()
            ?.filter { it.isFile && it.extension == "mp4" }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun isStorageAvailable(): Boolean {
        val state = Environment.getExternalStorageState()
        return state == Environment.MEDIA_MOUNTED
    }

    fun isStorageWritable(): Boolean {
        return Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED &&
                baseDir.let { it.exists() || it.mkdirs() }
    }

    fun deleteFile(filePath: String): Boolean {
        val file = File(filePath)
        val canonicalBase = baseDir.canonicalPath
        val canonicalPath = file.canonicalPath
        if (!canonicalPath.startsWith(canonicalBase)) return false
        return if (file.exists()) file.delete() else false
    }

    fun getFileSize(filePath: String): Long {
        val file = File(filePath)
        val canonicalBase = baseDir.canonicalPath
        val canonicalPath = file.canonicalPath
        if (!canonicalPath.startsWith(canonicalBase)) return 0L
        return if (file.exists()) file.length() else 0L
    }

    companion object {
        private const val DATE_FORMAT = "yyyy-MM-dd_HH-mm-ss"

        fun generateFileName(prefix: String = "", extension: String = "mp4"): String {
            val timestamp = SimpleDateFormat(DATE_FORMAT, Locale.US).format(Date())
            return if (prefix.isNotEmpty()) "${prefix}_${timestamp}.$extension"
            else "${timestamp}.$extension"
        }
    }
}
