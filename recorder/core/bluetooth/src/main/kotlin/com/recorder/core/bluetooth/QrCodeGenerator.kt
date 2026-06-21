package com.recorder.core.bluetooth

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONObject

object QrCodeGenerator {
    fun generate(
        localWsUrl: String,
        publicWsUrl: String? = null,
        deviceName: String = "Recorder",
        roomCode: String,
        roomSecret: String,
        bleServiceUuid: String = "fa87c0d0-afac-11de-8a39-0800200c9a66"
    ): Bitmap {
        val json = JSONObject().apply {
            put("type", "recorder_pair")
            put("ws", localWsUrl)
            if (publicWsUrl != null) {
                put("wsPublic", publicWsUrl)
            }
            put("room", roomCode)
            put("secret", roomSecret)
            put("ble", bleServiceUuid)
            put("name", deviceName)
        }.toString()

        val writer = QRCodeWriter()
        val bitMatrix = writer.encode(json, BarcodeFormat.QR_CODE, 400, 400)
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.RGB_565)

        for (x in 0 until 400) {
            for (y in 0 until 400) {
                bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
            }
        }
        return bitmap
    }
}
