package com.recorder.feature.remote

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ConnectionModeSelector(
    selectedMode: ConnectionMode,
    onModeSelected: (ConnectionMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val modes = ConnectionMode.entries
    TabRow(
        selectedTabIndex = modes.indexOf(selectedMode),
        modifier = modifier.fillMaxWidth(),
    ) {
        modes.forEach { mode ->
            Tab(
                selected = mode == selectedMode,
                onClick = { onModeSelected(mode) },
                text = {
                    Text(
                        when (mode) {
                            ConnectionMode.BLE -> "BLE"
                            ConnectionMode.WEBSOCKET -> "WebSocket"
                        }
                    )
                },
            )
        }
    }
}
