package com.recorder.core.streaming

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.media.Image
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FrameEncoder @Inject constructor() {

    private val nv21Buffer = ThreadLocal<ByteArray>()

    fun encodeToJpeg(yuvImage: Image, rotation: Int, quality: Int = 60): ByteArray {
        val nv21 = yuvToNv21(yuvImage)
        val width = yuvImage.width
        val height = yuvImage.height

        val yuv = YuvImage(nv21, ImageFormat.NV21, width, height, null)
        val out = ByteArrayOutputStream()
        yuv.compressToJpeg(Rect(0, 0, width, height), quality, out)
        val jpegBytes = out.toByteArray()

        return if (rotation != 0) {
            rotateJpeg(jpegBytes, rotation)
        } else {
            jpegBytes
        }
    }

    fun encodeBitmapToJpeg(bitmap: Bitmap, quality: Int = 60): ByteArray {
        val scaled = ensureMaxSize(bitmap, STREAM_WIDTH, STREAM_HEIGHT)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        if (scaled !== bitmap) {
            scaled.recycle()
        }
        return out.toByteArray()
    }

    private fun yuvToNv21(image: Image): ByteArray {
        val width = image.width
        val height = image.height
        val ySize = width * height
        val uvSize = width * height / 2
        val totalSize = ySize + uvSize

        var buffer = nv21Buffer.get()
        if (buffer == null || buffer.size < totalSize) {
            buffer = ByteArray(totalSize)
            nv21Buffer.set(buffer)
        }

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuffer = yPlane.buffer
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val uvRowStride = uPlane.rowStride
        val uvPixelStride = uPlane.pixelStride

        // Copy Y plane
        var pos = 0
        for (row in 0 until height) {
            yBuffer.position(row * yRowStride)
            yBuffer.get(buffer, pos, width)
            pos += width
        }

        // Interleave V and U into NV21 format (VU byte order)
        for (row in 0 until height / 2) {
            for (col in 0 until width / 2) {
                val uvIndex = row * uvRowStride + col * uvPixelStride
                buffer[pos++] = vBuffer.get(uvIndex) // V
                buffer[pos++] = uBuffer.get(uvIndex) // U
            }
        }

        return buffer
    }

    private fun rotateJpeg(jpegBytes: ByteArray, rotation: Int): ByteArray {
        val bitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
            ?: return jpegBytes

        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) {
            bitmap.recycle()
        }

        val scaled = ensureMaxSize(rotated, STREAM_WIDTH, STREAM_HEIGHT)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
        if (scaled !== rotated) {
            scaled.recycle()
        }
        rotated.recycle()

        return out.toByteArray()
    }

    private fun ensureMaxSize(bitmap: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxWidth && h <= maxHeight) return bitmap

        val scale = minOf(maxWidth.toFloat() / w, maxHeight.toFloat() / h)
        val newW = (w * scale).toInt()
        val newH = (h * scale).toInt()
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    companion object {
        const val STREAM_WIDTH = 640
        const val STREAM_HEIGHT = 480
    }
}
