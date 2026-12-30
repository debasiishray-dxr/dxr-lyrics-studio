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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.loadAssetComposeFontFamily
import com.example.engine.LyricFontCache
import com.example.model.AsteriskHighlightConfig
import com.example.model.BUILT_IN_COLOR_PRESETS
import com.example.model.BackgroundAssignmentMode
import com.example.model.BackgroundMode
import com.example.model.BackgroundTransitionStyle
import com.example.model.ColorSchemePreset
import com.example.model.CornerOverlayStyle
import com.example.model.ExportState
import com.example.model.HighlightRenderMode
import com.example.model.ImportedFontRecord
import com.example.model.KineticAnimationPreset
import com.example.model.KineticTextConfig
import com.example.model.LyricFont
import com.example.model.LyricProjectState
import com.example.model.TextAnimationStyle
import com.example.model.TypographyStyle
import com.example.model.formatActiveRotationCycle
import com.example.model.formatHexColor
import com.example.model.formatTimecode

private enum class ColorTarget {
    TEXT_FILL, HIGHLIGHT_ACCENT, STROKE,
    BG_SLOT_1, BG_SLOT_2, BG_SLOT_3, BG_SLOT_4,
    BG_ACCENT_1, BG_ACCENT_2, BG_ACCENT_3, BG_ACCENT_4,
    FRAME
}

@Composable
fun FontsStyleInspectorTab(
    project: LyricProjectState,
    onSelectPrimaryFont: (LyricFont) -> Unit,
    onSelectHighlightFont: (LyricFont) -> Unit,
    onImportFontClick: (forHighlight: Boolean) -> Unit,
    onSelectImportedFont: (ImportedFontRecord, forHighlight: Boolean) -> Unit,
    onRemoveImportedFont: (ImportedFontRecord) -> Unit,
    onUpdateTypography: ((TypographyStyle) -> TypographyStyle) -> Unit,
    onUpdateAsteriskConfig: ((AsteriskHighlightConfig) -> AsteriskHighlightConfig) -> Unit,
    onUpdateKineticConfig: ((KineticTextConfig) -> KineticTextConfig) -> Unit,
    onSelectHighlightMode: (HighlightRenderMode) -> Unit,
    onHighlightTuningChange: (Float?, Float?, Float?) -> Unit,
    onSelectAnimation: (TextAnimationStyle) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLetterSpacingChange: (Float) -> Unit,
    onCustomTextColor: (Boolean, Int?) -> Unit,
    onCustomHighlightColor: (Boolean, Int?) -> Unit,
    onStrokeChange: (Float?, Int?) -> Unit,
    onShadowChange: (Boolean?, Float?, Int?) -> Unit,
    fontCache: LyricFontCache? = null,
    activePreviewPresetId: String? = null,
    onPreviewKineticPreset: (KineticAnimationPreset) -> Unit = {},
    onApplyKineticPreset: (KineticAnimationPreset) -> Unit = {},
    onClearPresetPreview: () -> Unit = {},
    isMainPlaying: Boolean = false
) {
    val typo = project.typography
    var activePicker by remember { mutableStateOf<ColorTarget?>(null) }
    var extraPicker by remember { mutableStateOf<ExtraTypographyColorTarget?>(null) }
    var customExpandTrigger by remember { mutableIntStateOf(0) }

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
            recentColors = project.visual.recentColors,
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

    extraPicker?.let { target ->
        val (title, initial) = when (target) {
            ExtraTypographyColorTarget.PRIMARY_GLOW -> "Primary Glow Color" to typo.primaryGlowColorArgb
            ExtraTypographyColorTarget.HIGHLIGHT_STROKE -> "Highlight Stroke Color" to typo.highlightStrokeColorArgb
            ExtraTypographyColorTarget.HIGHLIGHT_GLOW -> "Highlight Glow Color" to typo.highlightGlowColorArgb
            ExtraTypographyColorTarget.ASTERISK_COLOR -> "Asterisk Motif Color" to typo.asteriskConfig.colorArgb
        }
        ColorPickerDialog(
            title = title,
            initialColorArgb = initial,
            recentColors = project.visual.recentColors,
            onDismiss = { extraPicker = null },
            onColorSelected = { argb ->
                when (target) {
                    ExtraTypographyColorTarget.PRIMARY_GLOW -> onUpdateTypography { it.copy(primaryGlowEnabled = true, primaryGlowColorArgb = argb) }
                    ExtraTypographyColorTarget.HIGHLIGHT_STROKE -> onUpdateTypography { it.copy(highlightUseCustomStrokeColor = true, highlightStrokeColorArgb = argb) }
                    ExtraTypographyColorTarget.HIGHLIGHT_GLOW -> onUpdateTypography { it.copy(highlightGlowEnabled = true, highlightGlowColorArgb = argb) }
                    ExtraTypographyColorTarget.ASTERISK_COLOR -> onUpdateAsteriskConfig { it.copy(useCustomColor = true, colorArgb = argb) }
                }
                extraPicker = null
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

        // Prebuilt Kinetic Animation Preset Library (33 presets across 6 categories)
        PrebuiltKineticPresetsSection(
            kinetic = typo.kinetic,
            activePreviewPresetId = activePreviewPresetId,
            project = project,
            fontCache = fontCache,
            onPreviewPreset = onPreviewKineticPreset,
            onApplyPreset = onApplyKineticPreset,
            onClearPreview = onClearPresetPreview,
            onOpenCustomControls = { customExpandTrigger += 1 },
            isMainPlaying = isMainPlaying
        )

        // Kinetic Typography Engine (Additive Entrance / Continuous / Exit across Line / Word / Char)
        KineticTypographyEngineCard(
            kinetic = typo.kinetic,
            onUpdateKinetic = onUpdateKineticConfig,
            externalExpandTrigger = customExpandTrigger
        )

        // Primary Bundled Font Picker (70 fonts: 62 TTF + 8 OTF + categories + custom .ttf/.otf import)
        FontSelectorRow(
            title = "Primary Lyric Font",
            selectedFont = typo.primaryFont,
            activeCustomFontPath = typo.customPrimaryFontPath,
            importedFonts = project.importedFonts,
            onSelect = onSelectPrimaryFont,
            onImportClick = { onImportFontClick(false) },
            onSelectImported = { onSelectImportedFont(it, false) },
            onRemoveImported = onRemoveImportedFont,
            tagPrefix = "primary_font"
        )

        PrimaryTypographyProCard(
            typo = typo,
            onUpdateTypography = onUpdateTypography,
            onPickColor = { extraPicker = it }
        )

        // Secondary Highlight Font (*asterisk*) Picker + Outlined Display / Cursive / Asterisk Accent Mode
        FontSelectorRow(
            title = "Highlight Font (*asterisk* words)",
            selectedFont = typo.highlightFont,
            activeCustomFontPath = typo.customHighlightFontPath,
            importedFonts = project.importedFonts,
            onSelect = onSelectHighlightFont,
            onImportClick = { onImportFontClick(true) },
            onSelectImported = { onSelectImportedFont(it, true) },
            onRemoveImported = onRemoveImportedFont,
            tagPrefix = "highlight_font"
        )

        HighlightTypographyProCard(
            typo = typo,
            onUpdateTypography = onUpdateTypography,
            onPickColor = { extraPicker = it }
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("*Asterisk* Highlight Style", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HighlightRenderMode.entries.forEach { mode ->
                        val selected = typo.highlightMode == mode
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .width(152.dp)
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

        if (typo.highlightMode == HighlightRenderMode.ASTERISK_DECORATIVE) {
            AsteriskMotifConfigCard(
                config = typo.asteriskConfig,
                onUpdateAsterisk = onUpdateAsteriskConfig,
                onPickAsteriskColor = { extraPicker = ExtraTypographyColorTarget.ASTERISK_COLOR }
            )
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
    activeCustomFontPath: String?,
    importedFonts: List<ImportedFontRecord>,
    onSelect: (LyricFont) -> Unit,
    onImportClick: () -> Unit,
    onSelectImported: (ImportedFontRecord) -> Unit,
    onRemoveImported: (ImportedFontRecord) -> Unit,
    tagPrefix: String
) {
    val context = LocalContext.current
    val categories = remember {
        listOf("All") + LyricFont.entries.map { it.category }.distinct()
    }
    var selectedCategory by remember { mutableStateOf("All") }
    val filteredFonts = remember(selectedCategory) {
        if (selectedCategory == "All") LyricFont.entries
        else LyricFont.entries.filter { it.category == selectedCategory }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            OutlinedButton(
                onClick = onImportClick,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                modifier = Modifier.testTag("${tagPrefix}_import_button")
            ) {
                Text("Import .ttf/.otf", style = MaterialTheme.typography.labelSmall)
            }
        }

        // Category filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { cat ->
                StudioMiniChip(
                    label = cat,
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat }
                )
            }
        }

        // Custom imported fonts strip (when user has imported fonts)
        if (importedFonts.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                importedFonts.forEach { rec ->
                    val selected = activeCustomFontPath == rec.filePath
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectImported(rec) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                        ) {
                            Column {
                                val extBadge = if (rec.filePath.endsWith(".otf", ignoreCase = true)) "OTF" else "TTF"
                                Text(rec.displayName, style = MaterialTheme.typography.labelMedium)
                                Text("Custom $extBadge", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove ${rec.displayName}",
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(16.dp)
                                    .clickable { onRemoveImported(rec) },
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = filteredFonts,
                key = { it.name }
            ) { font ->
                val selected = activeCustomFontPath == null && selectedFont == font
                val isIndic = font.category == "Bengali" || font.category == "Hindi"
                val previewFamily = remember(font) {
                    val path = font.assetPath
                    if (!path.isNullOrBlank()) {
                        loadAssetComposeFontFamily(
                            context = context,
                            assetPath = path,
                            style = if (font.isItalicVariant) FontStyle.Italic else FontStyle.Normal
                        )
                    } else {
                        font.composeFamily
                    }
                }
                val metaText = remember(font) {
                    if (font.styleHint.isNotBlank()) "${font.styleHint} • ${font.formatLabel}"
                    else "${font.category} • ${font.formatLabel}"
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .widthIn(min = if (isIndic) 172.dp else 112.dp, max = 240.dp)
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = font.sampleText,
                            style = TextStyle(
                                fontFamily = previewFamily,
                                fontSize = if (isIndic) 17.sp else 18.sp,
                                lineHeight = if (isIndic) 26.sp else 22.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Selected font",
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = font.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = metaText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f),
                            maxLines = 1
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
    onSetActiveBackgroundCount: (Int) -> Unit,
    onUpdateBgSlotColor: (Int, Int) -> Unit,
    onUpdateBgSlotAccentEnabled: (Int, Boolean) -> Unit,
    onUpdateBgSlotAccentColor: (Int, Int) -> Unit,
    onSelectBgAssignmentMode: (BackgroundAssignmentMode) -> Unit,
    onUpdateBgTransition: (Boolean?, BackgroundTransitionStyle?, Long?) -> Unit,
    onSelectCornerOverlay: (CornerOverlayStyle) -> Unit,
    onUpdateFrameColor: (Boolean, Int?) -> Unit,
    onUpdateRainyGlass: (Boolean?, Float?) -> Unit
) {
    val visual = project.visual
    val activeCount = visual.clampedBackgroundCount
    var selectedSlotIndex by remember { mutableIntStateOf(0) }
    val safeSelectedSlot = selectedSlotIndex.coerceIn(0, activeCount - 1)
    var activePicker by remember { mutableStateOf<ColorTarget?>(null) }

    activePicker?.let { target ->
        val isAccentTarget = target == ColorTarget.BG_ACCENT_1 ||
            target == ColorTarget.BG_ACCENT_2 ||
            target == ColorTarget.BG_ACCENT_3 ||
            target == ColorTarget.BG_ACCENT_4
        val (title, initial) = when (target) {
            ColorTarget.BG_SLOT_1 -> "Background 1 Color (Block A)" to visual.slotColor(0)
            ColorTarget.BG_SLOT_2 -> "Background 2 Color (Block B)" to visual.slotColor(1)
            ColorTarget.BG_SLOT_3 -> "Background 3 Color" to visual.slotColor(2)
            ColorTarget.BG_SLOT_4 -> "Background 4 Color" to visual.slotColor(3)
            ColorTarget.BG_ACCENT_1 -> "Background 1 Accent Color" to visual.slotAccentColor(0)
            ColorTarget.BG_ACCENT_2 -> "Background 2 Accent Color" to visual.slotAccentColor(1)
            ColorTarget.BG_ACCENT_3 -> "Background 3 Accent Color" to visual.slotAccentColor(2)
            ColorTarget.BG_ACCENT_4 -> "Background 4 Accent Color" to visual.slotAccentColor(3)
            ColorTarget.FRAME -> "Frame & Corner Overlay Color" to visual.customFrameColorArgb
            else -> "Color" to 0xFF260808.toInt()
        }
        ColorPickerDialog(
            title = title,
            initialColorArgb = initial,
            recentColors = if (isAccentTarget) visual.recentAccentColors else visual.recentColors,
            onDismiss = { activePicker = null },
            onColorSelected = { argb ->
                when (target) {
                    ColorTarget.BG_SLOT_1 -> onUpdateBgSlotColor(0, argb)
                    ColorTarget.BG_SLOT_2 -> onUpdateBgSlotColor(1, argb)
                    ColorTarget.BG_SLOT_3 -> onUpdateBgSlotColor(2, argb)
                    ColorTarget.BG_SLOT_4 -> onUpdateBgSlotColor(3, argb)
                    ColorTarget.BG_ACCENT_1 -> onUpdateBgSlotAccentColor(0, argb)
                    ColorTarget.BG_ACCENT_2 -> onUpdateBgSlotAccentColor(1, argb)
                    ColorTarget.BG_ACCENT_3 -> onUpdateBgSlotAccentColor(2, argb)
                    ColorTarget.BG_ACCENT_4 -> onUpdateBgSlotAccentColor(3, argb)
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
                                val modeLabel = if (mode == BackgroundMode.ALTERNATING_DUO && activeCount > 2) {
                                    "$activeCount-Color Multi"
                                } else {
                                    mode.displayName
                                }
                                Text(modeLabel, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Active Background Slots selector (2, 3, or 4)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Active Background Slots", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "$activeCount active",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(2, 3, 4).forEach { count ->
                        val selected = activeCount == count
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    onSetActiveBackgroundCount(count)
                                    if (selectedSlotIndex >= count) {
                                        selectedSlotIndex = count - 1
                                    }
                                }
                                .testTag("bg_slot_count_$count")
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("$count Backgrounds", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Multi-Background Slot Selector (BG 1..N)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (slotIdx in 0 until activeCount) {
                        val isSel = safeSelectedSlot == slotIdx
                        val slotArgb = visual.slotColor(slotIdx)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedSlotIndex = slotIdx }
                                .testTag("select_bg_slot_${slotIdx + 1}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color(slotArgb))
                                        .border(0.75.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(5.dp))
                                ) {
                                    if (visual.isSlotAccentEnabled(slotIdx)) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(3.dp)
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(Color(visual.slotAccentColor(slotIdx)))
                                                .border(0.75.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                                        )
                                    }
                                }
                                Text("BG ${slotIdx + 1}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Selected Slot Color Preview & Editor (with HEX & Picker button)
                val selectedSlotArgb = visual.slotColor(safeSelectedSlot)
                val selectedTarget = when (safeSelectedSlot) {
                    0 -> ColorTarget.BG_SLOT_1
                    1 -> ColorTarget.BG_SLOT_2
                    2 -> ColorTarget.BG_SLOT_3
                    else -> ColorTarget.BG_SLOT_4
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(selectedSlotArgb))
                                .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .clickable { activePicker = selectedTarget }
                        )
                        Column {
                            Text(
                                text = "Background ${safeSelectedSlot + 1}",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = formatHexColor(selectedSlotArgb),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { activePicker = selectedTarget },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("edit_selected_bg_color_button")
                    ) {
                        Text("Edit / HEX", style = MaterialTheme.typography.labelMedium)
                    }
                }

                // Selected Slot Independent Accent Colour (Enable/Disable + Preview + HEX + Recent Accents)
                val selectedAccentEnabled = visual.isSlotAccentEnabled(safeSelectedSlot)
                val selectedAccentArgb = visual.slotAccentColor(safeSelectedSlot)
                val selectedAccentTarget = when (safeSelectedSlot) {
                    0 -> ColorTarget.BG_ACCENT_1
                    1 -> ColorTarget.BG_ACCENT_2
                    2 -> ColorTarget.BG_ACCENT_3
                    else -> ColorTarget.BG_ACCENT_4
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(
                            width = if (selectedAccentEnabled) 1.dp else 0.5.dp,
                            color = if (selectedAccentEnabled) Color(selectedAccentArgb).copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BG ${safeSelectedSlot + 1} Accent Color",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = if (selectedAccentEnabled) {
                                    "Active • Highlights, glow, frame & ambient tint"
                                } else {
                                    "Optional • Disabled keeps solid background look"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = selectedAccentEnabled,
                            onCheckedChange = { onUpdateBgSlotAccentEnabled(safeSelectedSlot, it) },
                            modifier = Modifier.testTag("bg_accent_switch_${safeSelectedSlot + 1}")
                        )
                    }

                    if (selectedAccentEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color(selectedAccentArgb))
                                        .border(1.25.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                                        .clickable { activePicker = selectedAccentTarget }
                                )
                                Column {
                                    Text(
                                        text = "Accent Preview",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        text = formatHexColor(selectedAccentArgb),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { activePicker = selectedAccentTarget },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("edit_selected_bg_accent_button")
                            ) {
                                Text("Edit / HEX", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        if (visual.recentAccentColors.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = "Recent Accent Colors (tap for BG ${safeSelectedSlot + 1})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    visual.recentAccentColors.forEach { recentArgb ->
                                        val isMatch = (recentArgb and 0xFFFFFF) == (selectedAccentArgb and 0xFFFFFF)
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(Color(recentArgb))
                                                .border(
                                                    width = if (isMatch) 2.dp else 1.dp,
                                                    color = if (isMatch) MaterialTheme.colorScheme.secondary
                                                    else Color.White.copy(alpha = 0.35f),
                                                    shape = CircleShape
                                                )
                                                .clickable { onUpdateBgSlotAccentColor(safeSelectedSlot, recentArgb) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick-apply recent colors to selected slot
                if (visual.recentColors.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "Recent Colors (tap to apply to BG ${safeSelectedSlot + 1})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            visual.recentColors.forEach { recentArgb ->
                                val isMatch = (recentArgb and 0xFFFFFF) == (selectedSlotArgb and 0xFFFFFF)
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(recentArgb))
                                        .border(
                                            width = if (isMatch) 2.dp else 1.dp,
                                            color = if (isMatch) MaterialTheme.colorScheme.secondary
                                            else Color.White.copy(alpha = 0.35f),
                                            shape = CircleShape
                                        )
                                        .clickable { onUpdateBgSlotColor(safeSelectedSlot, recentArgb) }
                                )
                            }
                        }
                    }
                }

                // Preserved original quick Block A / Block B controls (synced with BG 1 / BG 2)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (visual.backgroundMode == BackgroundMode.ALTERNATING_DUO) "Block A Background (BG 1)" else "Canvas Background",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    ColorDotButton(
                        colorArgb = visual.slotColor(0),
                        contentDescription = "Pick primary background color",
                        onClick = { activePicker = ColorTarget.BG_SLOT_1 }
                    )
                }

                if (visual.backgroundMode == BackgroundMode.ALTERNATING_DUO) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Block B Background (BG 2)", style = MaterialTheme.typography.bodyMedium)
                        ColorDotButton(
                            colorArgb = visual.slotColor(1),
                            contentDescription = "Pick alternating background color",
                            onClick = { activePicker = ColorTarget.BG_SLOT_2 }
                        )
                    }
                }
            }
        }

        // Background Assignment Mode (Inherit Previous / Auto Rotate / Manual)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lyric-Block Assignment Mode", style = MaterialTheme.typography.labelLarge)
                    if (visual.bgAssignmentMode == BackgroundAssignmentMode.AUTO_ROTATION) {
                        Text(
                            text = formatActiveRotationCycle(activeCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BackgroundAssignmentMode.entries.forEach { mode ->
                        val selected = visual.bgAssignmentMode == mode
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectBgAssignmentMode(mode) }
                                .testTag("bg_assign_${mode.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(mode.displayName, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                Text(
                    text = visual.bgAssignmentMode.description + ". Manual per-block overrides always take priority.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Optional Background Transitions (Fade / Slide / Zoom / Blur / Glitch)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (visual.bgTransitionEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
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
                        Text("Background Transitions", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "Optional transition when background changes at a lyric block timestamp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = visual.bgTransitionEnabled,
                        onCheckedChange = { onUpdateBgTransition(it, null, null) },
                        modifier = Modifier.testTag("bg_transition_switch")
                    )
                }

                if (visual.bgTransitionEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BackgroundTransitionStyle.entries.forEach { style ->
                            val selected = visual.bgTransitionStyle == style
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onUpdateBgTransition(null, style, null) }
                                    .testTag("bg_transition_${style.name.lowercase()}")
                            ) {
                                Text(
                                    text = style.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = visual.bgTransitionStyle.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SliderLabelRow("Transition Duration", "${visual.bgTransitionDurationMs} ms")
                    Slider(
                        value = visual.bgTransitionDurationMs.toFloat(),
                        onValueChange = { onUpdateBgTransition(null, null, it.toLong()) },
                        valueRange = 100f..1200f
                    )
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
