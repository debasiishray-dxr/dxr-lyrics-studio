package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AsteriskAnimationStyle
import com.example.model.AsteriskHighlightConfig
import com.example.model.AsteriskPlacement
import com.example.model.AsteriskSymbolStyle
import com.example.model.ContinuousAnimationStyle
import com.example.model.EntranceAnimationStyle
import com.example.model.ExitAnimationStyle
import com.example.model.KineticEasing
import com.example.model.KineticScope
import com.example.model.KineticTextConfig
import com.example.model.LyricTextAlign
import com.example.model.MotionDirection
import com.example.model.TextWeightOption
import com.example.model.TypographyStyle
import com.example.model.findKineticPresetById

enum class ExtraTypographyColorTarget {
    PRIMARY_GLOW,
    HIGHLIGHT_STROKE,
    HIGHLIGHT_GLOW,
    ASTERISK_COLOR
}

@Composable
internal fun PrimaryTypographyProCard(
    typo: TypographyStyle,
    onUpdateTypography: ((TypographyStyle) -> TypographyStyle) -> Unit,
    onPickColor: (ExtraTypographyColorTarget) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    CollapsibleStudioSection(
        title = "Primary Typography Pro",
        subtitle = "Weight, italic, alignment, line spacing, transform & glow",
        expanded = expanded,
        onToggle = { expanded = !expanded },
        testTag = "primary_typo_pro_card"
    ) {
        // Weight chips
        Text("Font Weight", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TextWeightOption.entries.forEach { w ->
                StudioMiniChip(
                    label = "${w.displayName} ${w.shortLabel}",
                    selected = typo.primaryFontWeight == w,
                    onClick = { onUpdateTypography { it.copy(primaryFontWeight = w) } }
                )
            }
        }

        // Italic + Text Alignment
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Italic Style", style = MaterialTheme.typography.labelLarge)
                Switch(
                    checked = typo.primaryItalic,
                    onCheckedChange = { checked -> onUpdateTypography { it.copy(primaryItalic = checked) } }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                LyricTextAlign.entries.forEach { align ->
                    StudioMiniChip(
                        label = align.shortLabel,
                        selected = typo.primaryTextAlign == align,
                        onClick = { onUpdateTypography { it.copy(primaryTextAlign = align) } }
                    )
                }
            }
        }

        CompactSlider("Line Spacing", String.format("%.2fx", typo.primaryLineSpacingMultiplier), typo.primaryLineSpacingMultiplier, 0.9f..2.2f) {
            onUpdateTypography { t -> t.copy(primaryLineSpacingMultiplier = it) }
        }
        CompactSlider("Primary Scale", String.format("%.2fx", typo.primaryScale), typo.primaryScale, 0.5f..2.0f) {
            onUpdateTypography { t -> t.copy(primaryScale = it) }
        }
        CompactSlider("Opacity", "${(typo.primaryOpacity * 100).toInt()}%", typo.primaryOpacity, 0.05f..1f) {
            onUpdateTypography { t -> t.copy(primaryOpacity = it) }
        }
        CompactSlider("Rotation", "${typo.primaryRotationDeg.toInt()}°", typo.primaryRotationDeg, -45f..45f) {
            onUpdateTypography { t -> t.copy(primaryRotationDeg = it) }
        }
        CompactSlider("Position X", "${(typo.primaryOffsetXPercent * 100).toInt()}%", typo.primaryOffsetXPercent, -0.45f..0.45f) {
            onUpdateTypography { t -> t.copy(primaryOffsetXPercent = it) }
        }
        CompactSlider("Position Y", "${(typo.primaryOffsetYPercent * 100).toInt()}%", typo.primaryOffsetYPercent, -0.45f..0.45f) {
            onUpdateTypography { t -> t.copy(primaryOffsetYPercent = it) }
        }

        if (typo.primaryOffsetXPercent != 0f || typo.primaryOffsetYPercent != 0f || typo.primaryRotationDeg != 0f || typo.primaryScale != 1f) {
            TextButton(
                onClick = {
                    onUpdateTypography {
                        it.copy(
                            primaryOffsetXPercent = 0f,
                            primaryOffsetYPercent = 0f,
                            primaryRotationDeg = 0f,
                            primaryScale = 1f
                        )
                    }
                },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Reset Transform")
            }
        }

        // Glow toggle + color
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Primary Glow", style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (typo.primaryGlowEnabled) {
                    InlineColorDot(typo.primaryGlowColorArgb) { onPickColor(ExtraTypographyColorTarget.PRIMARY_GLOW) }
                }
                Switch(
                    checked = typo.primaryGlowEnabled,
                    onCheckedChange = { checked -> onUpdateTypography { it.copy(primaryGlowEnabled = checked) } }
                )
            }
        }
        if (typo.primaryGlowEnabled) {
            CompactSlider("Glow Intensity", "${(typo.primaryGlowIntensity * 100).toInt()}%", typo.primaryGlowIntensity, 0.05f..1f) {
                onUpdateTypography { t -> t.copy(primaryGlowIntensity = it) }
            }
        }
    }
}

@Composable
internal fun HighlightTypographyProCard(
    typo: TypographyStyle,
    onUpdateTypography: ((TypographyStyle) -> TypographyStyle) -> Unit,
    onPickColor: (ExtraTypographyColorTarget) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    CollapsibleStudioSection(
        title = "Highlight Typography Pro",
        subtitle = "Independent weight, italic, tracking, stroke, shadow & glow",
        expanded = expanded,
        onToggle = { expanded = !expanded },
        testTag = "highlight_typo_pro_card"
    ) {
        Text("Highlight Weight", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TextWeightOption.entries.forEach { w ->
                StudioMiniChip(
                    label = "${w.displayName} ${w.shortLabel}",
                    selected = typo.highlightWeight == w,
                    onClick = { onUpdateTypography { it.copy(highlightWeight = w) } }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Highlight Italic", style = MaterialTheme.typography.labelLarge)
                Switch(
                    checked = typo.highlightItalic,
                    onCheckedChange = { checked -> onUpdateTypography { it.copy(highlightItalic = checked) } }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                LyricTextAlign.entries.forEach { align ->
                    StudioMiniChip(
                        label = align.shortLabel,
                        selected = typo.highlightAlign == align,
                        onClick = { onUpdateTypography { it.copy(highlightAlign = align) } }
                    )
                }
            }
        }

        CompactSlider("Highlight Tracking", String.format("%.2f em", typo.highlightLetterSpacingEm), typo.highlightLetterSpacingEm, -0.05f..0.30f) {
            onUpdateTypography { t -> t.copy(highlightLetterSpacingEm = it) }
        }
        CompactSlider("Vertical Shift", "${(typo.highlightOffsetYPercent * 100).toInt()}%", typo.highlightOffsetYPercent, -0.12f..0.12f) {
            onUpdateTypography { t -> t.copy(highlightOffsetYPercent = it) }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Custom Highlight Stroke Color", style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (typo.highlightUseCustomStrokeColor) {
                    InlineColorDot(typo.highlightStrokeColorArgb) { onPickColor(ExtraTypographyColorTarget.HIGHLIGHT_STROKE) }
                }
                Switch(
                    checked = typo.highlightUseCustomStrokeColor,
                    onCheckedChange = { checked -> onUpdateTypography { it.copy(highlightUseCustomStrokeColor = checked) } }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Highlight Shadow", style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = typo.highlightShadowEnabled,
                onCheckedChange = { checked -> onUpdateTypography { it.copy(highlightShadowEnabled = checked) } }
            )
        }
        if (typo.highlightShadowEnabled) {
            CompactSlider("Shadow Depth", "${(typo.highlightShadowIntensity * 100).toInt()}%", typo.highlightShadowIntensity, 0.05f..1f) {
                onUpdateTypography { t -> t.copy(highlightShadowIntensity = it) }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Highlight Glow", style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (typo.highlightGlowEnabled) {
                    InlineColorDot(typo.highlightGlowColorArgb) { onPickColor(ExtraTypographyColorTarget.HIGHLIGHT_GLOW) }
                }
                Switch(
                    checked = typo.highlightGlowEnabled,
                    onCheckedChange = { checked -> onUpdateTypography { it.copy(highlightGlowEnabled = checked) } }
                )
            }
        }
        if (typo.highlightGlowEnabled) {
            CompactSlider("Glow Intensity", "${(typo.highlightGlowIntensity * 100).toInt()}%", typo.highlightGlowIntensity, 0.05f..1f) {
                onUpdateTypography { t -> t.copy(highlightGlowIntensity = it) }
            }
        }
    }
}

@Composable
internal fun AsteriskMotifConfigCard(
    config: AsteriskHighlightConfig,
    onUpdateAsterisk: ((AsteriskHighlightConfig) -> AsteriskHighlightConfig) -> Unit,
    onPickAsteriskColor: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .testTag("asterisk_motif_config_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Asterisk Accent Motif", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)

            Text("Symbol Style", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AsteriskSymbolStyle.entries.forEach { style ->
                    StudioMiniChip(
                        label = style.displayName,
                        selected = config.symbolStyle == style,
                        onClick = { onUpdateAsterisk { it.copy(symbolStyle = style) } }
                    )
                }
            }

            Text("Placement", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AsteriskPlacement.entries.forEach { place ->
                    StudioMiniChip(
                        label = place.displayName,
                        selected = config.placement == place,
                        onClick = { onUpdateAsterisk { it.copy(placement = place) } }
                    )
                }
            }

            Text("Motif Animation", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AsteriskAnimationStyle.entries.forEach { anim ->
                    StudioMiniChip(
                        label = anim.displayName,
                        selected = config.animationStyle == anim,
                        onClick = { onUpdateAsterisk { it.copy(animationStyle = anim) } }
                    )
                }
            }

            CompactSlider("Motif Size", "${(config.sizeScale * 100).toInt()}%", config.sizeScale, 0.25f..1.20f) {
                onUpdateAsterisk { c -> c.copy(sizeScale = it) }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Custom Motif Color", style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (config.useCustomColor) {
                        InlineColorDot(config.colorArgb, onPickAsteriskColor)
                    }
                    Switch(
                        checked = config.useCustomColor,
                        onCheckedChange = { checked -> onUpdateAsterisk { it.copy(useCustomColor = checked) } }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudioMiniChip(
                    label = "Glow",
                    selected = config.glowEnabled,
                    onClick = { onUpdateAsterisk { it.copy(glowEnabled = !it.glowEnabled) } },
                    modifier = Modifier.weight(1f)
                )
                StudioMiniChip(
                    label = "Outline",
                    selected = config.outlineEnabled,
                    onClick = { onUpdateAsterisk { it.copy(outlineEnabled = !it.outlineEnabled) } },
                    modifier = Modifier.weight(1f)
                )
                StudioMiniChip(
                    label = "Shadow",
                    selected = config.shadowEnabled,
                    onClick = { onUpdateAsterisk { it.copy(shadowEnabled = !it.shadowEnabled) } },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun KineticTypographyEngineCard(
    kinetic: KineticTextConfig,
    onUpdateKinetic: ((KineticTextConfig) -> KineticTextConfig) -> Unit,
    externalExpandTrigger: Int = 0
) {
    var expanded by remember { mutableStateOf(kinetic.enabled) }
    var activeSubTab by remember { mutableIntStateOf(0) } // 0=Entrance, 1=Continuous, 2=Exit
    val activePreset = remember(kinetic.activePresetId) {
        findKineticPresetById(kinetic.activePresetId)
    }

    LaunchedEffect(externalExpandTrigger) {
        if (externalExpandTrigger > 0) {
            expanded = true
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (kinetic.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(12.dp)
            )
            .testTag("kinetic_engine_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Kinetic Typography Engine", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (kinetic.enabled) {
                            val prefix = activePreset?.let { "Preset: ${it.name} • " } ?: ""
                            "$prefix${kinetic.scope.displayName} • ${kinetic.entranceStyle.displayName} / ${kinetic.continuousStyle.displayName} / ${kinetic.exitStyle.displayName}"
                        } else {
                            "Custom Entrance, Continuous & Exit motion (Line / Word / Char)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = kinetic.enabled,
                        onCheckedChange = { checked ->
                            onUpdateKinetic { it.copy(enabled = checked) }
                            if (checked) expanded = true
                        },
                        modifier = Modifier.testTag("kinetic_engine_switch")
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (expanded) {
                if (activePreset != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Fine-tuning: ${activePreset.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = { onUpdateKinetic { it.copy(activePresetId = null) } },
                            modifier = Modifier.testTag("clear_preset_tag_button")
                        ) {
                            Text("Clear Preset Tag")
                        }
                    }
                }

                // Scope selector: Line / Word / Char
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Target Scope", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        KineticScope.entries.forEach { scope ->
                            StudioMiniChip(
                                label = scope.displayName,
                                selected = kinetic.scope == scope,
                                onClick = { onUpdateKinetic { it.copy(enabled = true, scope = scope) } }
                            )
                        }
                    }
                }

                // Entrance | Continuous | Exit sub-tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Entrance", "Continuous", "Exit").forEachIndexed { idx, label ->
                        StudioMiniChip(
                            label = label,
                            selected = activeSubTab == idx,
                            onClick = { activeSubTab = idx },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                when (activeSubTab) {
                    0 -> {
                        // ENTRANCE
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EntranceAnimationStyle.entries.forEach { style ->
                                StudioMiniChip(
                                    label = style.displayName,
                                    selected = kinetic.entranceStyle == style,
                                    onClick = { onUpdateKinetic { it.copy(enabled = true, entranceStyle = style) } }
                                )
                            }
                        }
                        CompactSlider("Duration", "${kinetic.entranceDurationMs} ms", kinetic.entranceDurationMs.toFloat(), 150f..2500f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, entranceDurationMs = it.toLong()) }
                        }
                        CompactSlider("Delay", "${kinetic.entranceDelayMs} ms", kinetic.entranceDelayMs.toFloat(), 0f..1200f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, entranceDelayMs = it.toLong()) }
                        }
                        CompactSlider("Stagger Interval", "${(kinetic.staggerInterval * 100).toInt()}%", kinetic.staggerInterval, 0f..0.90f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, staggerInterval = it) }
                        }
                        Text("Direction", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MotionDirection.entries.forEach { dir ->
                                StudioMiniChip(
                                    label = dir.displayName,
                                    selected = kinetic.entranceDirection == dir,
                                    onClick = { onUpdateKinetic { it.copy(enabled = true, entranceDirection = dir) } }
                                )
                            }
                        }
                        CompactSlider("Distance", String.format("%.2fx", kinetic.entranceDistance), kinetic.entranceDistance, 0.1f..2.0f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, entranceDistance = it) }
                        }
                        CompactSlider("Intensity", "${(kinetic.entranceIntensity * 100).toInt()}%", kinetic.entranceIntensity, 0.1f..1.5f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, entranceIntensity = it) }
                        }
                        CompactSlider("Rotation", "${kinetic.entranceRotationDeg.toInt()}°", kinetic.entranceRotationDeg, -90f..90f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, entranceRotationDeg = it) }
                        }
                        CompactSlider("Start Scale", String.format("%.2fx", kinetic.entranceStartScale), kinetic.entranceStartScale, 0.1f..2.2f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, entranceStartScale = it) }
                        }
                        CompactSlider("Start Opacity", "${(kinetic.entranceStartOpacity * 100).toInt()}%", kinetic.entranceStartOpacity, 0f..1f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, entranceStartOpacity = it) }
                        }
                        Text("Easing", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            KineticEasing.entries.forEach { ease ->
                                StudioMiniChip(
                                    label = ease.displayName,
                                    selected = kinetic.entranceEasing == ease,
                                    onClick = { onUpdateKinetic { it.copy(enabled = true, entranceEasing = ease) } }
                                )
                            }
                        }
                    }

                    1 -> {
                        // CONTINUOUS
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ContinuousAnimationStyle.entries.forEach { style ->
                                StudioMiniChip(
                                    label = style.displayName,
                                    selected = kinetic.continuousStyle == style,
                                    onClick = { onUpdateKinetic { it.copy(enabled = true, continuousStyle = style) } }
                                )
                            }
                        }
                        CompactSlider("Speed", String.format("%.2fx", kinetic.continuousSpeed), kinetic.continuousSpeed, 0.2f..3.0f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, continuousSpeed = it) }
                        }
                        CompactSlider("Intensity", "${(kinetic.continuousIntensity * 100).toInt()}%", kinetic.continuousIntensity, 0.05f..1.5f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, continuousIntensity = it) }
                        }
                        CompactSlider("Movement Distance", String.format("%.2fx", kinetic.continuousDistance), kinetic.continuousDistance, 0.05f..1.5f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, continuousDistance = it) }
                        }
                        CompactSlider("Rotation Swing", "${kinetic.continuousRotationDeg.toInt()}°", kinetic.continuousRotationDeg, 0f..35f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, continuousRotationDeg = it) }
                        }
                        CompactSlider("Pulse Scale", "${(kinetic.continuousScaleAmp * 100).toInt()}%", kinetic.continuousScaleAmp, 0f..0.4f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, continuousScaleAmp = it) }
                        }
                    }

                    2 -> {
                        // EXIT
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ExitAnimationStyle.entries.forEach { style ->
                                StudioMiniChip(
                                    label = style.displayName,
                                    selected = kinetic.exitStyle == style,
                                    onClick = { onUpdateKinetic { it.copy(enabled = true, exitStyle = style) } }
                                )
                            }
                        }
                        CompactSlider("Duration", "${kinetic.exitDurationMs} ms", kinetic.exitDurationMs.toFloat(), 120f..2000f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, exitDurationMs = it.toLong()) }
                        }
                        Text("Direction", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MotionDirection.entries.forEach { dir ->
                                StudioMiniChip(
                                    label = dir.displayName,
                                    selected = kinetic.exitDirection == dir,
                                    onClick = { onUpdateKinetic { it.copy(enabled = true, exitDirection = dir) } }
                                )
                            }
                        }
                        CompactSlider("Distance", String.format("%.2fx", kinetic.exitDistance), kinetic.exitDistance, 0.1f..2.0f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, exitDistance = it) }
                        }
                        CompactSlider("Intensity", "${(kinetic.exitIntensity * 100).toInt()}%", kinetic.exitIntensity, 0.1f..1.5f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, exitIntensity = it) }
                        }
                        CompactSlider("Rotation", "${kinetic.exitRotationDeg.toInt()}°", kinetic.exitRotationDeg, -90f..90f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, exitRotationDeg = it) }
                        }
                        CompactSlider("End Scale", String.format("%.2fx", kinetic.exitEndScale), kinetic.exitEndScale, 0.1f..2.2f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, exitEndScale = it) }
                        }
                        CompactSlider("End Opacity", "${(kinetic.exitEndOpacity * 100).toInt()}%", kinetic.exitEndOpacity, 0f..1f) {
                            onUpdateKinetic { k -> k.copy(enabled = true, exitEndOpacity = it) }
                        }
                        Text("Easing", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            KineticEasing.entries.forEach { ease ->
                                StudioMiniChip(
                                    label = ease.displayName,
                                    selected = kinetic.exitEasing == ease,
                                    onClick = { onUpdateKinetic { it.copy(enabled = true, exitEasing = ease) } }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsibleStudioSection(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.labelLarge)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (expanded) {
                content()
            }
        }
    }
}

@Composable
internal fun StudioMiniChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CompactSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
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
private fun InlineColorDot(
    colorArgb: Int,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color(colorArgb))
            .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape)
            .clickable(onClick = onClick)
    )
}
