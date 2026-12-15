package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

private val STUDIO_COLOR_SWATCHES = listOf(
    0xFF260808.toInt(), // Deep Maroon
    0xFFF5EFE6.toInt(), // Warm Cream
    0xFF0A0A0A.toInt(), // Pure Black
    0xFFD90429.toInt(), // Crimson
    0xFF9B111E.toInt(), // Ruby
    0xFFE63946.toInt(), // Coral Red
    0xFF0D1117.toInt(), // Obsidian
    0xFFD4AF37.toInt(), // Champagne Gold
    0xFFF2E8CF.toInt(), // Ivory
    0xFF1E1310.toInt(), // Espresso
    0xFFF6E2DD.toInt(), // Soft Blush
    0xFF1B263B.toInt(), // Midnight Navy
    0xFF2D6A4F.toInt(), // Emerald Velvet
    0xFFFFFFFF.toInt()  // Pure White
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerDialog(
    title: String,
    initialColorArgb: Int,
    onDismiss: () -> Unit,
    onColorSelected: (Int) -> Unit
) {
    val initialHsv = remember(initialColorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColorArgb, it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }

    val activeArgb = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
    val activeComposeColor = Color(activeArgb)
    val hexCode = String.format("#%06X", 0xFFFFFF and activeArgb)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = hexCode,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Live color swatch preview banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(activeComposeColor)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                )

                // Quick studio swatches
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    STUDIO_COLOR_SWATCHES.forEach { swatchArgb ->
                        val isMatch = (swatchArgb and 0xFFFFFF) == (activeArgb and 0xFFFFFF)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(swatchArgb))
                                .border(
                                    width = if (isMatch) 2.5.dp else 1.dp,
                                    color = if (isMatch) MaterialTheme.colorScheme.secondary
                                    else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                                .clickable {
                                    val hsv = FloatArray(3)
                                    AndroidColor.colorToHSV(swatchArgb, hsv)
                                    hue = hsv[0]
                                    sat = hsv[1]
                                    value = hsv[2]
                                }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Hue Slider
                ColorChannelSlider(
                    label = "Hue",
                    value = hue,
                    range = 0f..360f,
                    thumbColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f))),
                    onValueChange = { hue = it }
                )

                // Saturation Slider
                ColorChannelSlider(
                    label = "Saturation",
                    value = sat,
                    range = 0f..1f,
                    thumbColor = activeComposeColor,
                    onValueChange = { sat = it }
                )

                // Brightness Slider
                ColorChannelSlider(
                    label = "Brightness",
                    value = value,
                    range = 0f..1f,
                    thumbColor = activeComposeColor,
                    onValueChange = { value = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onColorSelected(activeComposeColor.toArgb()) },
                modifier = Modifier.testTag("color_picker_apply_button")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ColorChannelSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    thumbColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = if (range.endInclusive > 1f) "${value.toInt()}°" else "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = thumbColor,
                activeTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}
