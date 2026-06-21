package com.recorder.feature.recorder

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.recorder.core.model.ConnectionState
import com.recorder.core.model.LensType
import com.recorder.core.model.RecordingStatus
import com.recorder.core.model.VideoSize

private val ResolutionOptions = listOf(
    VideoSize(1920, 1080, 30),
    VideoSize(1920, 1080, 60),
    VideoSize(3840, 2160, 30),
    VideoSize(3840, 2160, 60),
)

private val AvailableLenses = listOf(
    LensType.ULTRAWIDE,
    LensType.WIDE,
    LensType.TELE_2X,
    LensType.TELE_5X,
)

@Composable
fun RecorderScreen(
    permissionsGranted: Boolean,
    modifier: Modifier = Modifier,
    viewModel: RecorderViewModel = hiltViewModel(),
) {
    val recorderState by viewModel.recorderState.collectAsState()
    val availableCameras by viewModel.availableCameras.collectAsState()
    val faceDetected by viewModel.faceDetected.collectAsState()
    val isProcessing by viewModel.isProcessing.collectAsState()
    val processingProgress by viewModel.processingProgress.collectAsState()
    val selectedResolution by viewModel.selectedResolution.collectAsState()

    val availableLenses = remember(availableCameras) {
        availableCameras.map { it.lensType }.distinct().ifEmpty { AvailableLenses }
    }

    if (!permissionsGranted) {
        PermissionsRequiredScreen(modifier = modifier)
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        CameraPreviewView(
            cameraEngine = viewModel.getCameraEngine(),
            faceDetectorProcessor = null,
            faceTrackingManager = null,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            TopControlsRow(
                availableLenses = availableLenses,
                selectedLens = recorderState.currentLens,
                selectedResolution = selectedResolution,
                isSuperSteadyAvailable = recorderState.isSuperSteadyAvailable,
                isSuperSteadyEnabled = recorderState.isSuperSteadyEnabled,
                connectionState = recorderState.connectionState,
                faceDetected = faceDetected,
                faceCount = recorderState.faceCount,
                onLensSelected = viewModel::switchLens,
                onResolutionSelected = viewModel::selectResolution,
                onSuperSteadyToggle = viewModel::toggleSuperSteady,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.weight(1f))

            if (isProcessing) {
                ProcessingOverlay(
                    progress = processingProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp),
                )
            }

            RecordingControls(
                status = recorderState.status,
                elapsedMs = recorderState.elapsedMs,
                onStart = {
                    if (recorderState.status == RecordingStatus.PAUSED) {
                        viewModel.resumeRecording()
                    } else {
                        viewModel.startRecording()
                    }
                },
                onPause = viewModel::pauseRecording,
                onStop = viewModel::stopRecording,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp),
            )
        }
    }
}

@Composable
private fun TopControlsRow(
    availableLenses: List<LensType>,
    selectedLens: LensType,
    selectedResolution: VideoSize,
    isSuperSteadyAvailable: Boolean,
    isSuperSteadyEnabled: Boolean,
    connectionState: ConnectionState,
    faceDetected: Boolean,
    faceCount: Int,
    onLensSelected: (LensType) -> Unit,
    onResolutionSelected: (VideoSize) -> Unit,
    onSuperSteadyToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(top = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ConnectionIndicator(connectionState = connectionState)
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FaceDetectionIndicator(
                    faceDetected = faceDetected,
                    faceCount = faceCount,
                )
                ResolutionPicker(
                    selectedResolution = selectedResolution,
                    onResolutionSelected = onResolutionSelected,
                )
                if (isSuperSteadyAvailable) {
                    SuperSteadyButton(
                        enabled = isSuperSteadyEnabled,
                        onClick = onSuperSteadyToggle,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        CameraLensSelector(
            availableLenses = availableLenses,
            selectedLens = selectedLens,
            onLensSelected = onLensSelected,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CameraPreviewPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(Color(0xFF0A0A0A)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Videocam,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.1f),
            modifier = Modifier.size(96.dp),
        )
    }
}

@Composable
private fun ConnectionIndicator(
    connectionState: ConnectionState,
    modifier: Modifier = Modifier,
) {
    val color = when (connectionState) {
        ConnectionState.CONNECTED -> Color(0xFF4CAF50)
        ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> Color(0xFFFFC107)
        ConnectionState.DISCONNECTED -> Color(0xFFFF5252)
    }
    val label = when (connectionState) {
        ConnectionState.CONNECTED -> "Connected"
        ConnectionState.CONNECTING -> "Connecting\u2026"
        ConnectionState.RECONNECTING -> "Reconnecting\u2026"
        ConnectionState.DISCONNECTED -> "Disconnected"
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun FaceDetectionIndicator(
    faceDetected: Boolean,
    faceCount: Int,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "facePulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "facePulseAlpha",
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .alpha(if (faceDetected) pulseAlpha else 0.3f)
                .clip(CircleShape)
                .background(Color(0xFF4CAF50))
                .then(
                    if (faceDetected) Modifier.border(1.5.dp, Color(0xFF4CAF50).copy(alpha = 0.5f), CircleShape)
                    else Modifier
                ),
        )
        if (faceDetected && faceCount > 0) {
            Text(
                text = "$faceCount",
                color = Color(0xFF4CAF50),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ResolutionPicker(
    selectedResolution: VideoSize,
    onResolutionSelected: (VideoSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Text(
            text = selectedResolution.shortLabel,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .clickable { expanded = true }
                .background(Color.White.copy(alpha = 0.15f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            ResolutionOptions.forEach { size ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = size.shortLabel,
                            fontWeight = if (size == selectedResolution) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        onResolutionSelected(size)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun SuperSteadyButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = "SS",
        color = if (enabled) Color.Black else Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .background(if (enabled) Color(0xFFFFC107) else Color.White.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun ProcessingOverlay(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Processing\u2026 ${(progress * 100).toInt()}%",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(MaterialTheme.shapes.small),
            color = Color(0xFF4CAF50),
            trackColor = Color.White.copy(alpha = 0.2f),
        )
    }
}

@Composable
private fun PermissionsRequiredScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Videocam,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.4f),
                modifier = Modifier.size(64.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Camera and microphone permissions are required to record video.",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 48.dp),
            )
        }
    }
}

private val VideoSize.shortLabel: String
    get() = when {
        is4K && fps >= 60 -> "4K60"
        is4K -> "4K30"
        is1080p && fps >= 60 -> "1080p60"
        is1080p -> "1080p30"
        else -> "${width}x${height}@${fps}"
    }
