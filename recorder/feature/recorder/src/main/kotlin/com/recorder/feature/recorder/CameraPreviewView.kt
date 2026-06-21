package com.recorder.feature.recorder

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.util.Size
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.recorder.core.camera.CameraEngine
import com.recorder.core.facedetection.FaceDetectorProcessor
import com.recorder.core.facedetection.FaceTrackingManager
import kotlinx.coroutines.delay

@Composable
fun CameraPreviewView(
    cameraEngine: CameraEngine,
    faceDetectorProcessor: FaceDetectorProcessor?,
    faceTrackingManager: FaceTrackingManager?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val textureView = remember {
        TextureView(context)
    }

    LaunchedEffect(Unit) {
        val cameras = cameraEngine.enumerateCameras()
        val backCamera = cameras.firstOrNull { it.facing == android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK }
        if (backCamera != null) {
            cameraEngine.openCamera(backCamera.id)
        }
    }

    DisposableEffect(Unit) {
        val listener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                val previewSurface = Surface(surface)
                cameraEngine.setPreviewSurface(previewSurface)
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
        }

        textureView.surfaceTextureListener = listener

        onDispose {
            textureView.surfaceTextureListener = null
        }
    }

    AndroidView(
        factory = { textureView },
        modifier = modifier.fillMaxSize(),
    )
}
