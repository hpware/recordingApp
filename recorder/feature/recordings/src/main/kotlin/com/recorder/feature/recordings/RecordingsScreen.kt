package com.recorder.feature.recordings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recorder.core.model.Recording
import com.recorder.core.model.RecordingType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordingsScreen(
    viewModel: RecordingsViewModel = hiltViewModel(),
) {
    val manualRecordings by viewModel.manualRecordings.collectAsStateWithLifecycle()
    val autoCutRecordings by viewModel.autoCutRecordings.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    var recordingToDelete by remember { mutableStateOf<Recording?>(null) }
    var recordingToShowDetails by remember { mutableStateOf<Recording?>(null) }

    val context = LocalContext.current

    fun playRecording(recording: Recording) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            recording.file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Recordings",
                        fontWeight = FontWeight.Bold,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            RecordingTabSelector(
                selectedTab = selectedTab,
                manualCount = manualRecordings.size,
                autoCutCount = autoCutRecordings.size,
                onTabSelected = viewModel::selectTab,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            val recordings = if (selectedTab == 0) manualRecordings else autoCutRecordings

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else if (recordings.isEmpty()) {
                EmptyState(
                    type = if (selectedTab == 0) RecordingType.MANUAL else RecordingType.AUTO_CUT,
                )
            } else {
                androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                    isRefreshing = false,
                    onRefresh = viewModel::refreshRecordings,
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = recordings,
                            key = { it.id },
                        ) { recording ->
                            RecordingCard(
                                recording = recording,
                                onClick = { playRecording(recording) },
                                onLongClick = { recordingToShowDetails = recording },
                            )
                        }
                    }
                }
            }
        }
    }

    recordingToDelete?.let { recording ->
        DeleteConfirmationDialog(
            fileName = recording.fileName,
            onConfirm = {
                viewModel.deleteRecording(recording)
                recordingToDelete = null
            },
            onDismiss = { recordingToDelete = null },
        )
    }

    recordingToShowDetails?.let { recording ->
        RecordingDetailsSheet(
            recording = recording,
            onDelete = {
                recordingToShowDetails = null
                recordingToDelete = recording
            },
            onDismiss = { recordingToShowDetails = null },
        )
    }
}

@Composable
private fun EmptyState(type: RecordingType) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.VideoLibrary,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = when (type) {
                    RecordingType.MANUAL -> "No manual recordings yet"
                    RecordingType.AUTO_CUT -> "No auto cuts yet"
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when (type) {
                    RecordingType.MANUAL -> "Record a video to see it here"
                    RecordingType.AUTO_CUT -> "Face-detected clips will appear here"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DeleteConfirmationDialog(
    fileName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Recording") },
        text = { Text("Are you sure you want to delete \"$fileName\"? This cannot be undone.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordingDetailsSheet(
    recording: Recording,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                text = recording.fileName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(16.dp))

            DetailRow(label = "Type", value = if (recording.type == RecordingType.MANUAL) "Manual" else "Auto Cut")
            DetailRow(label = "Duration", value = recording.durationFormatted)
            DetailRow(label = "File size", value = formatFileSize(recording.file.length()))
            DetailRow(label = "Recorded", value = formatTimestamp(recording.timestamp))
            if (recording.resolution.isNotBlank()) {
                DetailRow(label = "Resolution", value = recording.resolution)
            }
            if (recording.lensUsed.isNotBlank()) {
                DetailRow(label = "Lens", value = recording.lensUsed)
            }
            if (recording.type == RecordingType.AUTO_CUT) {
                DetailRow(label = "Face events", value = recording.faceEventCount.toString())
            }
            DetailRow(label = "Path", value = recording.filePath)

            Spacer(modifier = Modifier.height(24.dp))

            TextButton(
                onClick = onDelete,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Delete Recording",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

internal fun formatTimestamp(ms: Long): String {
    val sdf = java.text.SimpleDateFormat("MMM dd, yyyy HH:mm", java.util.Locale.getDefault())
    return sdf.format(java.util.Date(ms))
}
