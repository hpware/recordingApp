package com.recorder.feature.recorder

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.recorder.core.model.LensType

@Composable
fun CameraLensSelector(
    availableLenses: List<LensType>,
    selectedLens: LensType,
    onLensSelected: (LensType) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 4.dp),
    ) {
        items(availableLenses, key = { it.name }) { lens ->
            val isSelected = lens == selectedLens
            val containerColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else Color.White.copy(alpha = 0.15f),
                label = "lensChipColor",
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) Color.Black else Color.White,
                label = "lensChipContentColor",
            )

            FilterChip(
                selected = isSelected,
                onClick = { onLensSelected(lens) },
                label = {
                    Text(
                        text = lens.label,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = containerColor,
                    labelColor = contentColor,
                    selectedContainerColor = containerColor,
                    selectedLabelColor = contentColor,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    borderColor = Color.White.copy(alpha = 0.3f),
                    selectedBorderColor = Color.White,
                    enabled = true,
                    selected = isSelected,
                ),
            )
        }
    }
}
