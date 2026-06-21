package com.recorder.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val defaultResolution by viewModel.defaultResolution.collectAsStateWithLifecycle()
    val defaultLens by viewModel.defaultLens.collectAsStateWithLifecycle()
    val superSteadyDefault by viewModel.superSteadyDefault.collectAsStateWithLifecycle()
    val autoSliceEnabled by viewModel.autoSliceEnabled.collectAsStateWithLifecycle()
    val faceDetectionSensitivity by viewModel.faceDetectionSensitivity.collectAsStateWithLifecycle()
    val streamingPort by viewModel.streamingPort.collectAsStateWithLifecycle()
    val wsServerUrl by viewModel.wsServerUrl.collectAsStateWithLifecycle()
    val wsRoomId by viewModel.wsRoomId.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Settings") },
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsSection(title = "Recording") {
                ResolutionDropdown(
                    selected = defaultResolution,
                    onSelect = viewModel::setDefaultResolution,
                )
                LensSelector(
                    selected = defaultLens,
                    onSelect = viewModel::setDefaultLens,
                )
                SettingsItem(title = "Super Steady Default") {
                    Switch(
                        checked = superSteadyDefault,
                        onCheckedChange = viewModel::setSuperSteadyDefault,
                    )
                }
            }

            SettingsSection(title = "Face Detection") {
                SettingsItem(title = "Auto-Slice Enabled") {
                    Switch(
                        checked = autoSliceEnabled,
                        onCheckedChange = viewModel::setAutoSliceEnabled,
                    )
                }
                SensitivitySlider(
                    value = faceDetectionSensitivity,
                    onValueChange = viewModel::setFaceDetectionSensitivity,
                )
            }

            SettingsSection(title = "Streaming") {
                PortInput(
                    value = streamingPort,
                    onValueChange = viewModel::setStreamingPort,
                )
                SettingsItem(title = "WebSocket Server URL") {
                    TextInputField(
                        value = wsServerUrl,
                        onValueChange = viewModel::setWsServerUrl,
                        placeholder = "ws://example.com",
                    )
                }
                SettingsItem(title = "WebSocket Room ID") {
                    TextInputField(
                        value = wsRoomId,
                        onValueChange = viewModel::setWsRoomId,
                        placeholder = "room-123",
                    )
                }
            }

            SettingsSection(title = "About") {
                SettingsItem(
                    title = "App Version",
                    subtitle = "1.0.0",
                ) {}
                SettingsItem(
                    title = "Storage Location",
                    subtitle = "/storage/emulated/0/Movies/Recorder",
                ) {}
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResolutionDropdown(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf("1080p30", "1080p60", "4K30", "4K60")
    var expanded by remember { mutableStateOf(false) }

    SettingsItem(title = "Default Resolution", modifier = modifier) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
        ) {
            TextField(
                value = selected,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth(0.5f),
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                    )
                }
            }
        }
    }
}

@Composable
private fun LensSelector(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf("0.7x" to "ULTRA_WIDE", "1x" to "WIDE", "2x" to "TELE_2X", "5x" to "TELE_5X")

    SettingsItem(title = "Default Lens", modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { (label, value) ->
                val isSelected = selected == value
                androidx.compose.material3.FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(value) },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                )
            }
        }
    }
}

@Composable
private fun SensitivitySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsItem(
        title = "Sensitivity",
        subtitle = String.format("%.2f", value),
        modifier = modifier,
    ) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0.1f..0.5f,
            steps = 7,
            modifier = Modifier.fillMaxWidth(0.55f),
        )
    }
}

@Composable
private fun PortInput(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var textValue by remember(value) { mutableStateOf(value.toString()) }

    SettingsItem(title = "Streaming Port", modifier = modifier) {
        TextField(
            value = textValue,
            onValueChange = { input ->
                textValue = input
                input.toIntOrNull()?.let(onValueChange)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(0.4f),
        )
    }
}

@Composable
private fun TextInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = { Text(placeholder) },
        )
    }
}
