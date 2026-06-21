package com.recorder.feature.remote

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.recorder.core.model.ConnectionState

@Composable
fun RemoteScreen(
    modifier: Modifier = Modifier,
    viewModel: RemoteViewModel = hiltViewModel(),
) {
    val connectionMode by viewModel.connectionMode.collectAsStateWithLifecycle()
    val bleState by viewModel.bleState.collectAsStateWithLifecycle()
    val wsState by viewModel.wsState.collectAsStateWithLifecycle()
    val wsServerUrl by viewModel.wsServerUrl.collectAsStateWithLifecycle()
    val wsRoomId by viewModel.wsRoomId.collectAsStateWithLifecycle()
    val logMessages by viewModel.logMessages.collectAsStateWithLifecycle()
    val qrCodeBitmap by viewModel.qrCodeBitmap.collectAsStateWithLifecycle()
    val qrRoomCode by viewModel.qrRoomCode.collectAsStateWithLifecycle()
    val localServerInfo by viewModel.localServerInfo.collectAsStateWithLifecycle()
    val isLocalServerRunning by viewModel.isLocalServerRunning.collectAsStateWithLifecycle()

    val activeState = when (connectionMode) {
        ConnectionMode.BLE -> bleState
        ConnectionMode.WEBSOCKET -> wsState
    }

    if (qrCodeBitmap != null) {
        QrCodeDialog(
            bitmap = qrCodeBitmap!!,
            roomCode = qrRoomCode,
            connectionState = wsState,
            onDismiss = {
                viewModel.clearQrCode()
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ConnectionStatusBar(activeState)

        DirectConnectionSection(
            isRunning = isLocalServerRunning,
            serverInfo = localServerInfo,
            onToggle = viewModel::toggleLocalServer,
            onShowQr = { viewModel.generateQrCode("") },
        )

        ConnectionModeSelector(
            selectedMode = connectionMode,
            onModeSelected = viewModel::setConnectionMode,
        )

        when (connectionMode) {
            ConnectionMode.BLE -> BleSection(
                bleState = bleState,
                onStartServer = viewModel::startBleServer,
                onStopServer = viewModel::stopBleServer,
            )
            ConnectionMode.WEBSOCKET -> WebSocketSection(
                wsState = wsState,
                initialServerUrl = wsServerUrl,
                initialRoomId = wsRoomId,
                onConnect = viewModel::connectWebSocket,
                onDisconnect = viewModel::disconnectWebSocket,
                onShowQr = { url -> viewModel.generateQrCode(url) },
            )
        }

        CommandLog(
            messages = logMessages,
            onClear = viewModel::clearLog,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun QrCodeDialog(
    bitmap: android.graphics.Bitmap,
    roomCode: String,
    connectionState: ConnectionState,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(connectionState) {
        if (connectionState == ConnectionState.CONNECTED) {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Pair Controller",
                    style = MaterialTheme.typography.headlineSmall,
                )

                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "QR Code",
                    modifier = Modifier.size(300.dp),
                    contentScale = ContentScale.Fit,
                )

                Text(
                    text = "Room: $roomCode",
                    style = MaterialTheme.typography.titleMedium,
                )

                Text(
                    text = "Scan this code with the controller app",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                OutlinedButton(onClick = onDismiss) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun ConnectionStatusBar(
    connectionState: ConnectionState,
    modifier: Modifier = Modifier,
) {
    val color by animateColorAsState(
        targetValue = when (connectionState) {
            ConnectionState.CONNECTED -> Color(0xFF4CAF50)
            ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> Color(0xFFFFC107)
            ConnectionState.DISCONNECTED -> Color(0xFFE53935)
        },
        label = "statusColor",
    )

    val label = when (connectionState) {
        ConnectionState.DISCONNECTED -> "Disconnected"
        ConnectionState.CONNECTING -> "Connecting..."
        ConnectionState.CONNECTED -> "Connected"
        ConnectionState.RECONNECTING -> "Reconnecting..."
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
        )
    }
}

@Composable
private fun DirectConnectionSection(
    isRunning: Boolean,
    serverInfo: com.recorder.core.streaming.LocalServerManager.ServerInfo?,
    onToggle: () -> Unit,
    onShowQr: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Direct Connection",
                style = MaterialTheme.typography.titleMedium,
            )

            Text(
                text = "Host a WebSocket server on this phone. Controllers connect directly without a relay server.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Host on this phone",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Switch(
                    checked = isRunning,
                    onCheckedChange = { onToggle() },
                )
            }

            if (isRunning && serverInfo != null) {
                Text(
                    text = "Local IP: ${serverInfo.ipAddress}:${serverInfo.port}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (serverInfo.publicIp != null) {
                        "Public IP: ${serverInfo.publicIp}:${serverInfo.port}"
                    } else if (serverInfo.publicWsUrl == null && serverInfo.publicIp == null) {
                        "Public IP: detecting..."
                    } else {
                        "Public IP: not available"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (serverInfo.publicIp != null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Room: ${serverInfo.roomCode}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "URL: ${serverInfo.wsUrl}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (serverInfo.publicWsUrl != null) {
                    Text(
                        text = "Public URL: ${serverInfo.publicWsUrl}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = onShowQr) {
                    Text("Show QR Code")
                }
            }
        }
    }
}

@Composable
private fun BleSection(
    bleState: ConnectionState,
    onStartServer: () -> Unit,
    onStopServer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "BLE Server",
                style = MaterialTheme.typography.titleMedium,
            )

            val isRunning = bleState != ConnectionState.DISCONNECTED

            Button(
                onClick = if (isRunning) onStopServer else onStartServer,
                colors = if (isRunning) ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                ) else ButtonDefaults.buttonColors(),
            ) {
                Text(if (isRunning) "Stop BLE Server" else "Start BLE Server")
            }

            when (bleState) {
                ConnectionState.DISCONNECTED -> {
                    Text(
                        text = "BLE server is not running",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ConnectionState.CONNECTING -> {
                    Text(
                        text = "Advertising... waiting for controller to connect",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ConnectionState.CONNECTED -> {
                    Text(
                        text = "Controller connected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                ConnectionState.RECONNECTING -> {
                    Text(
                        text = "Connection lost, waiting for reconnect...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Text(
                text = "Pair from the controller app to connect",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WebSocketSection(
    wsState: ConnectionState,
    initialServerUrl: String,
    initialRoomId: String,
    onConnect: (url: String, roomId: String) -> Unit,
    onDisconnect: () -> Unit,
    onShowQr: (url: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var serverUrl by rememberSaveable { mutableStateOf(initialServerUrl) }
    var roomId by rememberSaveable { mutableStateOf(initialRoomId) }
    val isConnected = wsState == ConnectionState.CONNECTED || wsState == ConnectionState.CONNECTING

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "WebSocket",
                style = MaterialTheme.typography.titleMedium,
            )

            OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                label = { Text("Server URL") },
                placeholder = { Text("ws://localhost:3000") },
                singleLine = true,
                enabled = !isConnected,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = roomId,
                onValueChange = { roomId = it.uppercase() },
                label = { Text("Room ID") },
                placeholder = { Text("ABC123") },
                singleLine = true,
                enabled = !isConnected,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    if (isConnected) {
                        onDisconnect()
                    } else {
                        onConnect(serverUrl.trim(), roomId.trim())
                    }
                },
                colors = if (isConnected) ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                ) else ButtonDefaults.buttonColors(),
            ) {
                Text(if (isConnected) "Disconnect" else "Connect")
            }

            if (!isConnected) {
                OutlinedButton(onClick = { onShowQr(serverUrl.trim()) }) {
                    Text("Show QR Code")
                }
            }

            when (wsState) {
                ConnectionState.DISCONNECTED -> {
                    Text(
                        text = "Not connected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ConnectionState.CONNECTING -> {
                    Text(
                        text = "Connecting to $serverUrl...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ConnectionState.CONNECTED -> {
                    Text(
                        text = "Connected to room $roomId",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                ConnectionState.RECONNECTING -> {
                    Text(
                        text = "Reconnecting...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
