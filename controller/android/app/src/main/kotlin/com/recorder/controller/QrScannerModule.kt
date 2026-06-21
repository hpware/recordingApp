package com.recorder.controller

import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod

class QrScannerModule(private val reactContext: ReactApplicationContext) :
    ReactContextBaseJavaModule(reactContext) {

    override fun getName(): String = "QrScanner"

    @ReactMethod
    fun parseQrData(jsonString: String, promise: Promise) {
        try {
            val json = org.json.JSONObject(jsonString)
            val result = Arguments.createMap()
            result.putString("ws", json.optString("ws", ""))
            result.putString("room", json.optString("room", ""))
            result.putString("secret", json.optString("secret", ""))
            result.putString("ble", json.optString("ble", ""))
            result.putString("type", json.optString("type", ""))
            promise.resolve(result)
        } catch (e: Exception) {
            promise.reject("PARSE_ERROR", "Invalid QR data: ${e.message}")
        }
    }
}
