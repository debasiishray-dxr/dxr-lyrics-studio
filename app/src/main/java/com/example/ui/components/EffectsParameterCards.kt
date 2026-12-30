package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AudioReactivityBand
import com.example.model.EffectDirection
import com.example.model.EffectLayerScope
import com.example.model.ParticleEffectInstance
import com.example.model.VisualEffectInstance
import com.example.model.formatTimecode

@Composable
internal fun ActiveParticleEffectCard(
    fx: ParticleEffectInstance,
    totalDurationMs: Long,
    hasSelectedBlock: Boolean,
    recentColors: List<Int>,
    onToggle: () -> Unit,
    onUpdate: ((ParticleEffectInstance) -> ParticleEffectInstance) -> Unit,
    onSnapToBlock: () -> Unit,
    onReset: () -> Unit,
    onRemove: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var colorPickerTarget by remember { mutableStateOf<String?>(null) }

    colorPickerTarget?.let { target ->
        val isAccent = target == "accent"
        ColorPickerDialog(
            title = "${fx.type.displayName} ${if (isAccent) "Accent" else "Color"}",
            initialColorArgb = if (isAccent) fx.accentColorArgb else fx.colorArgb,
            recentColors = recentColors,
            onDismiss = { colorPickerTarget = null },
            onColorSelected = { argb ->
                onUpdate { if (isAccent) it.copy(accentColorArgb = argb) else it.copy(colorArgb = argb) }
                colorPickerTarget = null
            }
        )
    }

    val spanLabel = if (fx.useFullTimeline) "Full" else "${formatTimecode(fx.startMs)}–${formatTimecode(fx.endMs)}"

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (fx.enabled) 1.2.dp else 1.dp,
                color = if (fx.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(10.dp)
            )
            .testTag("active_particle_card_${fx.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(fx.colorArgb))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = fx.type.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${fx.layer.shortLabel} • $spanLabel${if (fx.audioReactive) " • Audio" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = fx.enabled, onCheckedChange = { onToggle() })
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (expanded) {
                LayerScopeSelector(selected = fx.layer) { layer -> onUpdate { it.copy(layer = layer) } }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Colors", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        FxColorSwatch("Main", fx.colorArgb) { colorPickerTarget = "main" }
                        FxColorSwatch("Accent", fx.accentColorArgb) { colorPickerTarget = "accent" }
                    }
                }

                FxSlider("Intensity", "${(fx.intensity * 100).toInt()}%", fx.intensity, 0f..1f) { v -> onUpdate { it.copy(intensity = v) } }
                FxSlider("Opacity", "${(fx.opacity * 100).toInt()}%", fx.opacity, 0f..1f) { v -> onUpdate { it.copy(opacity = v) } }
                FxSlider("Particle Count", "${fx.particleCount}", fx.particleCount.toFloat(), 6f..180f) { v -> onUpdate { it.copy(particleCount = v.toInt()) } }
                FxSlider("Density", String.format("%.2fx", fx.density), fx.density, 0.25f..2.0f) { v -> onUpdate { it.copy(density = v) } }
                FxSlider("Size", String.format("%.2fx", fx.sizeScale), fx.sizeScale, 0.3f..2.5f) { v -> onUpdate { it.copy(sizeScale = v) } }
                FxSlider("Speed", String.format("%.2fx", fx.speed), fx.speed, 0.1f..3.0f) { v -> onUpdate { it.copy(speed = v) } }
                FxSlider("Spread", "${(fx.spread * 100).toInt()}%", fx.spread, 0.15f..1f) { v -> onUpdate { it.copy(spread = v) } }
                FxSlider("Glow Strength", "${(fx.glowStrength * 100).toInt()}%", fx.glowStrength, 0f..1f) { v -> onUpdate { it.copy(glowStrength = v) } }
                FxSlider("Randomness", "${(fx.randomness * 100).toInt()}%", fx.randomness, 0f..1f) { v -> onUpdate { it.copy(randomness = v) } }

                DirectionChips(selected = fx.direction) { dir -> onUpdate { it.copy(direction = dir) } }

                TimelineSectionControls(
                    useFullTimeline = fx.useFullTimeline,
                    startMs = fx.startMs,
                    durationMs = fx.durationMs,
                    totalDurationMs = totalDurationMs,
                    hasSelectedBlock = hasSelectedBlock,
                    onToggleFull = { full -> onUpdate { it.copy(useFullTimeline = full) } },
                    onStartChange = { s -> onUpdate { it.copy(useFullTimeline = false, startMs = s) } },
                    onDurationChange = { d -> onUpdate { it.copy(useFullTimeline = false, durationMs = d) } },
                    onSnapToBlock = onSnapToBlock
                )

                AudioReactivityControls(
                    enabled = fx.audioReactive,
                    band = fx.audioBand,
                    sensitivity = fx.audioSensitivity,
                    onToggle = { on -> onUpdate { it.copy(audioReactive = on) } },
                    onBand = { b -> onUpdate { it.copy(audioBand = b) } },
                    onSensitivity = { s -> onUpdate { it.copy(audioSensitivity = s) } }
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onReset) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Reset", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove effect", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ActiveVisualEffectCard(
    fx: VisualEffectInstance,
    totalDurationMs: Long,
    hasSelectedBlock: Boolean,
    recentColors: List<Int>,
    onToggle: () -> Unit,
    onUpdate: ((VisualEffectInstance) -> VisualEffectInstance) -> Unit,
    onSnapToBlock: () -> Unit,
    onReset: () -> Unit,
    onRemove: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var colorPickerTarget by remember { mutableStateOf<String?>(null) }

    colorPickerTarget?.let { target ->
        val isAccent = target == "accent"
        ColorPickerDialog(
            title = "${fx.type.displayName} ${if (isAccent) "Accent" else "Color"}",
            initialColorArgb = if (isAccent) fx.accentColorArgb else fx.colorArgb,
            recentColors = recentColors,
            onDismiss = { colorPickerTarget = null },
            onColorSelected = { argb ->
                onUpdate { if (isAccent) it.copy(accentColorArgb = argb) else it.copy(colorArgb = argb) }
                colorPickerTarget = null
            }
        )
    }

    val spanLabel = if (fx.useFullTimeline) "Full" else "${formatTimecode(fx.startMs)}–${formatTimecode(fx.endMs)}"

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (fx.enabled) 1.2.dp else 1.dp,
                color = if (fx.enabled) MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(10.dp)
            )
            .testTag("active_visual_fx_card_${fx.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(fx.colorArgb))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = fx.type.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${fx.layer.shortLabel} • $spanLabel${if (fx.audioReactive) " • Audio" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = fx.enabled, onCheckedChange = { onToggle() })
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (expanded) {
                LayerScopeSelector(selected = fx.layer) { layer -> onUpdate { it.copy(layer = layer) } }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Colors", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        FxColorSwatch("Main", fx.colorArgb) { colorPickerTarget = "main" }
                        FxColorSwatch("Accent", fx.accentColorArgb) { colorPickerTarget = "accent" }
                    }
                }

                FxSlider("Intensity", "${(fx.intensity * 100).toInt()}%", fx.intensity, 0f..1f) { v -> onUpdate { it.copy(intensity = v) } }
                FxSlider("Opacity", "${(fx.opacity * 100).toInt()}%", fx.opacity, 0f..1f) { v -> onUpdate { it.copy(opacity = v) } }
                FxSlider("Speed", String.format("%.2fx", fx.speed), fx.speed, 0.1f..3.0f) { v -> onUpdate { it.copy(speed = v) } }
                FxSlider("Spread", "${(fx.spread * 100).toInt()}%", fx.spread, 0.15f..1f) { v -> onUpdate { it.copy(spread = v) } }
                FxSlider("Glow Strength", "${(fx.glowStrength * 100).toInt()}%", fx.glowStrength, 0f..1f) { v -> onUpdate { it.copy(glowStrength = v) } }
                FxSlider("Randomness", "${(fx.randomness * 100).toInt()}%", fx.randomness, 0f..1f) { v -> onUpdate { it.copy(randomness = v) } }

                DirectionChips(selected = fx.direction) { dir -> onUpdate { it.copy(direction = dir) } }

                TimelineSectionControls(
                    useFullTimeline = fx.useFullTimeline,
                    startMs = fx.startMs,
                    durationMs = fx.durationMs,
                    totalDurationMs = totalDurationMs,
                    hasSelectedBlock = hasSelectedBlock,
                    onToggleFull = { full -> onUpdate { it.copy(useFullTimeline = full) } },
                    onStartChange = { s -> onUpdate { it.copy(useFullTimeline = false, startMs = s) } },
                    onDurationChange = { d -> onUpdate { it.copy(useFullTimeline = false, durationMs = d) } },
                    onSnapToBlock = onSnapToBlock
                )

                AudioReactivityControls(
                    enabled = fx.audioReactive,
                    band = fx.audioBand,
                    sensitivity = fx.audioSensitivity,
                    onToggle = { on -> onUpdate { it.copy(audioReactive = on) } },
                    onBand = { b -> onUpdate { it.copy(audioBand = b) } },
                    onSensitivity = { s -> onUpdate { it.copy(audioSensitivity = s) } }
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onReset) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Reset", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove effect", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun LayerScopeSelector(selected: EffectLayerScope, onSelect: (EffectLayerScope) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Apply Layer", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EffectLayerScope.entries.forEach { scope ->
                StudioMiniChip(label = scope.shortLabel, selected = selected == scope, onClick = { onSelect(scope) })
            }
        }
    }
}

@Composable
private fun DirectionChips(selected: EffectDirection, onSelect: (EffectDirection) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Direction", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EffectDirection.entries.forEach { dir ->
                StudioMiniChip(label = dir.displayName, selected = selected == dir, onClick = { onSelect(dir) })
            }
        }
    }
}

@Composable
private fun TimelineSectionControls(
    useFullTimeline: Boolean,
    startMs: Long,
    durationMs: Long,
    totalDurationMs: Long,
    hasSelectedBlock: Boolean,
    onToggleFull: (Boolean) -> Unit,
    onStartChange: (Long) -> Unit,
    onDurationChange: (Long) -> Unit,
    onSnapToBlock: () -> Unit
) {
    val safeTotal = totalDurationMs.coerceAtLeast(1000L)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Full Timeline", style = MaterialTheme.typography.labelMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hasSelectedBlock) {
                    OutlinedButton(
                        onClick = onSnapToBlock,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Snap Block", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Switch(checked = useFullTimeline, onCheckedChange = onToggleFull)
            }
        }
        if (!useFullTimeline) {
            FxSlider("Start", formatTimecode(startMs), startMs.toFloat(), 0f..safeTotal.toFloat()) { v -> onStartChange(v.toLong()) }
            FxSlider("Duration", formatTimecode(durationMs), durationMs.toFloat(), 300f..safeTotal.toFloat()) { v -> onDurationChange(v.toLong()) }
        }
    }
}

@Composable
private fun AudioReactivityControls(
    enabled: Boolean,
    band: AudioReactivityBand,
    sensitivity: Float,
    onToggle: (Boolean) -> Unit,
    onBand: (AudioReactivityBand) -> Unit,
    onSensitivity: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Beat / Audio Reactive", style = MaterialTheme.typography.labelMedium)
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        if (enabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AudioReactivityBand.entries.forEach { b ->
                    StudioMiniChip(label = b.displayName, selected = band == b, onClick = { onBand(b) })
                }
            }
            FxSlider("Sensitivity", "${(sensitivity * 100).toInt()}%", sensitivity, 0.2f..2.0f, onSensitivity)
        }
    }
}

@Composable
internal fun FxSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@Composable
private fun FxColorSwatch(label: String, colorArgb: Int, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color(colorArgb))
                .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape)
        )
    }
}
