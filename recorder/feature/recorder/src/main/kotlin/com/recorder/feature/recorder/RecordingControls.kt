package com.recorder.feature.recorder

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recorder.core.model.RecordingStatus

@Composable
fun RecordingControls(
    status: RecordingStatus,
    elapsedMs: Long,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = status == RecordingStatus.RECORDING || status == RecordingStatus.PAUSED,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            ControlButton(
                onClick = onStop,
                backgroundColor = Color.White,
                size = 48.dp,
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Stop recording",
                    tint = Color.Black,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        RecordButton(
            status = status,
            onClick = {
                when (status) {
                    RecordingStatus.IDLE, RecordingStatus.ERROR -> onStart()
                    RecordingStatus.RECORDING -> onPause()
                    RecordingStatus.PAUSED -> onStart()
                }
            },
        )

        AnimatedVisibility(
            visible = status == RecordingStatus.RECORDING || status == RecordingStatus.PAUSED,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            ControlButton(
                onClick = {
                    if (status == RecordingStatus.RECORDING) onPause() else onStart()
                },
                backgroundColor = Color.White.copy(alpha = 0.3f),
                size = 48.dp,
            ) {
                Icon(
                    imageVector = if (status == RecordingStatus.PAUSED) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = if (status == RecordingStatus.PAUSED) "Resume" else "Pause",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        TimerDisplay(elapsedMs = elapsedMs, isRecording = status != RecordingStatus.IDLE)
    }
}

@Composable
private fun RecordButton(
    status: RecordingStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRecording = status == RecordingStatus.RECORDING
    val isPaused = status == RecordingStatus.PAUSED

    Box(
        modifier = modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(Color.Transparent)
            .border(4.dp, Color.White, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(if (isRecording || isPaused) 32.dp else 56.dp)
                .clip(if (isRecording) RoundedSquareShape else CircleShape)
                .background(Color.Red),
        )
    }
}

private val RoundedSquareShape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)

@Composable
private fun ControlButton(
    onClick: () -> Unit,
    backgroundColor: Color,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(backgroundColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun TimerDisplay(
    elapsedMs: Long,
    isRecording: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!isRecording) return

    val totalSeconds = elapsedMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    val timeText = if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }

    Text(
        text = timeText,
        modifier = modifier,
        color = Color.White,
        fontSize = 18.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = FontFamily.Monospace,
    )
}
