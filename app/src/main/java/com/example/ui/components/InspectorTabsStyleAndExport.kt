package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BUILT_IN_COLOR_PRESETS
import com.example.model.BackgroundMode
import com.example.model.ColorSchemePreset
import com.example.model.CornerOverlayStyle
import com.example.model.ExportState
import com.example.model.HighlightRenderMode
import com.example.model.LyricFont
import com.example.model.LyricProjectState
import com.example.model.TextAnimationStyle
import com.example.model.formatTimecode

private enum class ColorTarget {
    TEXT_FILL, HIGHLIGHT_ACCENT, STROKE, BG_PRIMARY, BG_SECONDARY, FRAME
}

@Composable
fun FontsStyleInspectorTab(
    project: LyricProjectState,
    onSelectPrimaryFont: (LyricFont) -> Unit,
    onSelectHighlightFont: (LyricFont) -> Unit,
    onSelectHighlightMode: (HighlightRenderMode) -> Unit,
    onHighlightTuningChange: (Float?, Float?, Float?) -> Unit,
    onSelectAnimation: (TextAnimationStyle) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLetterSpacingChange: (Float) -> Unit,
    onCustomTextColor: (Boolean, Int?) -> Unit,
    onCustomHighlightColor: (Boolean, Int?) -> Unit,
    onStrokeChange: (Float?, Int?) -> Unit,
    onShadowChange: (Boolean?, Float?, Int?) -> Unit
) {
    val typo = project.typography
    var activePicker by remember { mutableStateOf<ColorTarget?>(null) }

    activePicker?.let { target ->
        val (title, initial) = when (target) {
            ColorTarget.TEXT_FILL -> "Text Fill Color" to typo.customTextColorArgb
            ColorTarget.HIGHLIGHT_ACCENT -> "*Accent* Color" to typo.customHighlightColorArgb
            ColorTarget.STROKE -> "Outline / Stroke Color" to typo.strokeColorArgb
            else -> "Color" to 0xFFFFFFFF.toInt()
        }
        ColorPickerDialog(
            title = title,
            initialColorArgb = initial,
            onDismiss = { activePicker = null },
            onColorSelected = { argb ->
                when (target) {
                    ColorTarget.TEXT_FILL -> onCustomTextColor(true, argb)
                    ColorTarget.HIGHLIGHT_ACCENT -> onCustomHighlightColor(true, argb)
                    ColorTarget.STROKE -> onStrokeChange(null, argb)
                    else -> {}
                }
                activePicker = null
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Kinetic Text Animation Style
        Text("Kinetic Text Animation", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextAnimationStyle.entries.forEach { anim ->
                val selected = typo.animationStyle == anim
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectAnimation(anim) }
                        .testTag("anim_${anim.name.lowercase()}")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Text(anim.displayName, style = MaterialTheme.typography.labelLarge)
                        Text(
                            anim.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Primary Bundled Google Font Picker
        FontSelectorRow(
            title = "Primary Lyric Font",
            selectedFont = typo.primaryFont,
            onSelect = onSelectPrimaryFont,
            tagPrefix = "primary_font"
        )

        // Secondary Highlight Font (*asterisk*) Picker + Outlined Display / Cursive Mode
        FontSelectorRow(
            title = "Highlight Font (*asterisk* words)",
            selectedFont = typo.highlightFont,
            onSelect = onSelectHighlightFont,
            tagPrefix = "highlight_font"
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("*Asterisk* Highlight Style", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HighlightRenderMode.entries.forEach { mode ->
                        val selected = typo.highlightMode == mode
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectHighlightMode(mode) }
                                .testTag("highlight_mode_${mode.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(mode.displayName, style = MaterialTheme.typography.labelMedium)
                                Text(
                                    mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                SliderLabelRow("Highlight Scale", String.format("%.2fx", typo.highlightScale))
                Slider(
                    value = typo.highlightScale,
                    onValueChange = { onHighlightTuningChange(null, null, it) },
                    valueRange = 1.05f..2.15f
                )

                if (typo.highlightMode == HighlightRenderMode.OUTLINED_DISPLAY) {
                    SliderLabelRow("Highlight Fill Opacity", "${(typo.highlightFillAlpha * 100).toInt()}%")
                    Slider(
                        value = typo.highlightFillAlpha,
                        onValueChange = { onHighlightTuningChange(it, null, null) },
                        valueRange = 0f..1f
                    )

                    SliderLabelRow("Highlight Outline Stroke", "${(typo.highlightStrokeWidthPercent * 100).toInt()}%")
                    Slider(
                        value = typo.highlightStrokeWidthPercent,
                        onValueChange = { onHighlightTuningChange(null, it, null) },
                        valueRange = 0.01f..0.09f
                    )
                }
            }
        }

        // Relative Font Size & Letter Spacing
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SliderLabelRow("Relative Size", "${(typo.fontSizePercent * 100).toInt()}% of canvas")
                Slider(
                    value = typo.fontSizePercent,
                    onValueChange = onFontSizeChange,
                    valueRange = 0.045f..0.145f
                )

                SliderLabelRow("Letter Spacing", String.format("%.2f em", typo.letterSpacingEm))
                Slider(
                    value = typo.letterSpacingEm,
                    onValueChange = onLetterSpacingChange,
                    valueRange = -0.04f..0.24f
                )
            }
        }

        // Fill Color Override, Accent Color Override, Stroke & Drop Shadow
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ColorOverrideRow(
                    label = "Custom Fill Color",
                    enabled = typo.useCustomTextColor,
                    colorArgb = typo.customTextColorArgb,
                    onToggle = { onCustomTextColor(it, null) },
                    onPickColor = { activePicker = ColorTarget.TEXT_FILL }
                )

                ColorOverrideRow(
                    label = "Custom *Accent* Color",
                    enabled = typo.useCustomHighlightColor,
                    colorArgb = typo.customHighlightColorArgb,
                    onToggle = { onCustomHighlightColor(it, null) },
                    onPickColor = { activePicker = ColorTarget.HIGHLIGHT_ACCENT }
                )

                // Outline / Stroke
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Outline / Stroke", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "${(typo.strokeWidthPercent * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        ColorDotButton(
                            colorArgb = typo.strokeColorArgb,
                            contentDescription = "Pick stroke color",
                            onClick = { activePicker = ColorTarget.STROKE }
                        )
                    }
                }
                Slider(
                    value = typo.strokeWidthPercent,
                    onValueChange = { onStrokeChange(it, null) },
                    valueRange = 0f..0.10f
                )

                // Drop Shadow
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Drop Shadow", style = MaterialTheme.typography.labelLarge)
                    Switch(
                        checked = typo.shadowEnabled,
                        onCheckedChange = { onShadowChange(it, null, null) }
                    )
                }
                if (typo.shadowEnabled) {
                    SliderLabelRow("Shadow Depth", "${(typo.shadowIntensity * 100).toInt()}%")
                    Slider(
                        value = typo.shadowIntensity,
                        onValueChange = { onShadowChange(null, it, null) },
                        valueRange = 0.05f..1f
                    )
                }
            }
        }
    }
}

@Composable
private fun FontSelectorRow(
    title: String,
    selectedFont: LyricFont,
    onSelect: (LyricFont) -> Unit,
    tagPrefix: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LyricFont.entries.forEach { font ->
                val selected = selectedFont == font
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelect(font) }
                        .testTag("${tagPrefix}_${font.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Aa Lyric",
                            style = TextStyle(
                                fontFamily = font.composeFamily,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        Text(
                            text = font.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ColorsFramesInspectorTab(
    project: LyricProjectState,
    onApplyPreset: (ColorSchemePreset) -> Unit,
    onSelectBackgroundMode: (BackgroundMode) -> Unit,
    onUpdateBgColor: (Boolean, Int) -> Unit,
    onSelectCornerOverlay: (CornerOverlayStyle) -> Unit,
    onUpdateFrameColor: (Boolean, Int?) -> Unit,
    onUpdateRainyGlass: (Boolean?, Float?) -> Unit
) {
    val visual = project.visual
    var activePicker by remember { mutableStateOf<ColorTarget?>(null) }

    activePicker?.let { target ->
        val (title, initial) = when (target) {
            ColorTarget.BG_PRIMARY -> "Primary Background (Block A)" to visual.primaryBgArgb
            ColorTarget.BG_SECONDARY -> "Alternating Background (Block B)" to visual.secondaryBgArgb
            ColorTarget.FRAME -> "Frame & Corner Overlay Color" to visual.customFrameColorArgb
            else -> "Color" to 0xFF260808.toInt()
        }
        ColorPickerDialog(
            title = title,
            initialColorArgb = initial,
            onDismiss = { activePicker = null },
            onColorSelected = { argb ->
                when (target) {
                    ColorTarget.BG_PRIMARY -> onUpdateBgColor(false, argb)
                    ColorTarget.BG_SECONDARY -> onUpdateBgColor(true, argb)
                    ColorTarget.FRAME -> onUpdateFrameColor(true, argb)
                    else -> {}
                }
                activePicker = null
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Curated Color & Alternating Presets
        Text("Background Presets", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BUILT_IN_COLOR_PRESETS.forEach { preset ->
                val selected = visual.presetId == preset.id
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onApplyPreset(preset) }
                        .testTag("preset_${preset.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .width(64.dp)
                                .height(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(28.dp)
                                    .background(Color(preset.primaryBgArgb))
                            )
                            if (preset.mode == BackgroundMode.ALTERNATING_DUO) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(28.dp)
                                        .background(Color(preset.secondaryBgArgb))
                                )
                            }
                        }
                        Text(preset.name, style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = if (preset.mode == BackgroundMode.ALTERNATING_DUO) "2-Color Alt" else "Solid",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Background Mode + Custom Color Pickers
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BackgroundMode.entries.forEach { mode ->
                        val selected = visual.backgroundMode == mode
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectBackgroundMode(mode) }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(mode.displayName, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (visual.backgroundMode == BackgroundMode.ALTERNATING_DUO) "Block A Background" else "Canvas Background",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    ColorDotButton(
                        colorArgb = visual.primaryBgArgb,
                        contentDescription = "Pick primary background color",
                        onClick = { activePicker = ColorTarget.BG_PRIMARY }
                    )
                }

                if (visual.backgroundMode == BackgroundMode.ALTERNATING_DUO) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Block B Background (Alternating)", style = MaterialTheme.typography.bodyMedium)
                        ColorDotButton(
                            colorArgb = visual.secondaryBgArgb,
                            contentDescription = "Pick alternating background color",
                            onClick = { activePicker = ColorTarget.BG_SECONDARY }
                        )
                    }
                }
            }
        }

        // Corner Overlays Selector (Auto-anchored to active canvas corners)
        Text("Corner Overlays & Frames", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CornerOverlayStyle.entries.forEach { style ->
                val selected = visual.cornerOverlay == style
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectCornerOverlay(style) }
                        .testTag("overlay_${style.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(style.displayName, style = MaterialTheme.typography.labelLarge)
                        Text(
                            style.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (visual.cornerOverlay != CornerOverlayStyle.CLEAN) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    ColorOverrideRow(
                        label = "Custom Petal / Frame Color",
                        enabled = visual.useCustomFrameColor,
                        colorArgb = visual.customFrameColorArgb,
                        onToggle = { onUpdateFrameColor(it, null) },
                        onPickColor = { activePicker = ColorTarget.FRAME }
                    )
                }
            }
        }

        // Rainy Glass Water Droplets & Refraction Overlay
        Text("Rainy Glass Atmosphere", style = MaterialTheme.typography.titleSmall)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (visual.rainyGlassEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(12.dp)
                )
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Rainy Glass Droplets & Refraction", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "Full-screen refracting water droplets & micro-trails synced across preview and 60fps export",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = visual.rainyGlassEnabled,
                        onCheckedChange = { onUpdateRainyGlass(it, null) },
                        modifier = Modifier.testTag("rainy_glass_switch")
                    )
                }
                if (visual.rainyGlassEnabled) {
                    SliderLabelRow("Droplet Density & Shimmer", "${(visual.rainyGlassIntensity * 100).toInt()}%")
                    Slider(
                        value = visual.rainyGlassIntensity,
                        onValueChange = { onUpdateRainyGlass(null, it) },
                        valueRange = 0.15f..1.0f
                    )
                }
            }
        }
    }
}

@Composable
fun ExportInspectorTab(
    project: LyricProjectState,
    exportState: ExportState,
    onUpdateTitle: (String) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onResetExport: () -> Unit,
    onShareVideo: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = project.projectTitle,
            onValueChange = onUpdateTitle,
            label = { Text("Export Video Title") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("export_title_input")
        )

        // Export Spec Summary Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Render Specification", style = MaterialTheme.typography.titleSmall)
                SpecRow("Aspect Ratio", "${project.aspectRatio.shortLabel} ${project.aspectRatio.displayName}")
                SpecRow("Resolution", "${project.aspectRatio.resolutionLabel} px")
                SpecRow("Frame Rate & Codec", "60 fps • 14 Mbps H.264 MP4 + AAC")
                SpecRow("Duration", formatTimecode(project.totalDurationMs))
                SpecRow("Audio Track", project.audio.displayName ?: "Silent (No audio imported)")
                SpecRow("Output Folder", "Movies/DXR_Lyrics")
            }
        }

        when (exportState) {
            is ExportState.Idle -> {
                Button(
                    onClick = onStartExport,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("export_mp4_button")
                ) {
                    Icon(Icons.Filled.MovieCreation, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export ${project.aspectRatio.shortLabel} 60fps MP4 (${project.aspectRatio.resolutionLabel})")
                }
            }

            is ExportState.Exporting -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = exportState.statusMessage,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(exportState.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { exportState.progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        OutlinedButton(
                            onClick = onCancelExport,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cancel Export")
                        }
                    }
                }
            }

            is ExportState.Success -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF12261F),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Column {
                                Text("Saved to Movies/DXR_Lyrics", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${exportState.fileName} • ${exportState.resolutionLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onShareVideo(exportState.contentUriString) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Video")
                            }
                            OutlinedButton(onClick = onResetExport) {
                                Text("Export Again")
                            }
                        }
                    }
                }
            }

            is ExportState.Error -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(exportState.message, style = MaterialTheme.typography.bodyMedium)
                        }
                        Button(onClick = onStartExport) {
                            Text("Retry Export")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderLabelRow(label: String, valueLabel: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(
            valueLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
private fun ColorOverrideRow(
    label: String,
    enabled: Boolean,
    colorArgb: Int,
    onToggle: (Boolean) -> Unit,
    onPickColor: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (enabled) {
                ColorDotButton(
                    colorArgb = colorArgb,
                    contentDescription = "Choose $label",
                    onClick = onPickColor
                )
            }
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun ColorDotButton(
    colorArgb: Int,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color(colorArgb))
            .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape)
            .clickable(onClick = onClick)
    )
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
