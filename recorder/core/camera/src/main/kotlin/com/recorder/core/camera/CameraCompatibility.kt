package com.recorder.core.camera

import android.os.Build
import android.util.Log

object CameraCompatibility {
    private const val TAG = "CameraCompat"

    val manufacturer: String get() = Build.MANUFACTURER.lowercase()
    val model: String get() = Build.MODEL

    val isSony: Boolean get() = manufacturer.contains("sony")
    val isSamsung: Boolean get() = manufacturer.contains("samsung")
    val isPixel: Boolean get() = manufacturer.contains("google")
    val isOlderSamsung: Boolean get() = isSamsung && Build.VERSION.SDK_INT < Build.VERSION_CODES.S

    fun shouldUseLogicalCameraOnly(): Boolean {
        return isSony && !model.contains("Xperia 1") && !model.contains("Xperia 5")
    }

    fun shouldFallbackToDigitalZoom(): Boolean {
        return isOlderSamsung
    }

    fun supportsPhysicalCameraSwitch(): Boolean {
        if (isPixel) {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        }
        if (isSamsung) {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        }
        if (isSony) {
            return model.contains("Xperia 1") || model.contains("Xperia 5")
        }
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    }

    fun getMaxFps(width: Int, height: Int): Int {
        return when {
            width >= 3840 -> 30
            isOlderSamsung -> 30
            else -> 60
        }
    }

    fun getCameraReopenDelayMs(): Long {
        return when {
            isSony -> 500L
            isOlderSamsung -> 300L
            else -> 100L
        }
    }

    fun getVendorTagPrefixes(): List<String> {
        return when {
            isSamsung -> listOf(
                "samsung.android.control",
                "samsung.android.statistics",
                "sec.android"
            )
            isSony -> listOf(
                "sony.net.visualcommunication",
                "com.sonyericsson"
            )
            isPixel -> listOf(
                "com.google",
                "google"
            )
            else -> emptyList()
        }
    }

    fun shouldUseH264(): Boolean {
        return isOlderSamsung || Build.VERSION.SDK_INT < Build.VERSION_CODES.N
    }

    fun logDeviceInfo() {
        Log.i(TAG, "Device: $manufacturer $model (API ${Build.VERSION.SDK_INT})")
        Log.i(TAG, "Physical camera support: ${supportsPhysicalCameraSwitch()}")
        Log.i(TAG, "Logical camera only: ${shouldUseLogicalCameraOnly()}")
        Log.i(TAG, "Digital zoom fallback: ${shouldFallbackToDigitalZoom()}")
    }
}
