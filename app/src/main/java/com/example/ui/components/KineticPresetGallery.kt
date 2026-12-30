package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.LyricFontCache
import com.example.engine.drawKineticPresetThumbnail
import com.example.model.KineticAnimationPreset
import com.example.model.KineticPresetCategory
import com.example.model.KineticTextConfig
import com.example.model.LyricProjectState
import com.example.model.PREBUILT_KINETIC_PRESETS
import com.example.model.findKineticPresetById

@Composable
internal fun PrebuiltKineticPresetsSection(
    kinetic: KineticTextConfig,
    activePreviewPresetId: String?,
    project: LyricProjectState,
    fontCache: LyricFontCache?,
    onPreviewPreset: (KineticAnimationPreset) -> Unit,
    onApplyPreset: (KineticAnimationPreset) -> Unit,
    onClearPreview: () -> Unit,
    onOpenCustomControls: () -> Unit,
    isMainPlaying: Boolean = false
) {
    val activeAppliedPreset = remember(kinetic.activePresetId) {
        findKineticPresetById(kinetic.activePresetId)
    }
    val activePreviewPreset = remember(activePreviewPresetId) {
        findKineticPresetById(activePreviewPresetId)
    }

    var selectedCategory by remember {
        mutableStateOf(activeAppliedPreset?.category ?: KineticPresetCategory.IMPACT)
    }

    val categoryCounts = remember {
        KineticPresetCategory.entries.associateWith { cat ->
            PREBUILT_KINETIC_PRESETS.count { it.category == cat }
        }
    }

    val visiblePresets = remember(selectedCategory) {
        PREBUILT_KINETIC_PRESETS.filter { it.category == selectedCategory }
    }

    // Shared looping clock (~20fps) driving real KineticTypographyEngine thumbnails for only the visible category;
    // pauses during main-stage playback to avoid competing with 60fps preview rendering.
    var previewTimeMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(selectedCategory, isMainPlaying) {
        if (isMainPlaying) return@LaunchedEffect
        val startMs = SystemClock.elapsedRealtime() - previewTimeMs
        while (true) {
            previewTimeMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
            delay(48L)
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .testTag("prebuilt_kinetic_presets_section")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Prebuilt Animations", style = MaterialTheme.typography.titleSmall)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "${PREBUILT_KINETIC_PRESETS.size} presets",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = activeAppliedPreset?.let {
                            "Active: ${it.name} (${it.role.displayName}) • customizable below"
                        } ?: "Tap Preview to test on stage, or Apply and fine-tune parameters",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                TextButton(
                    onClick = onOpenCustomControls,
                    modifier = Modifier.testTag("open_custom_controls_button")
                ) {
                    Text("Custom Controls")
                }
            }

            // Live stage preview banner (non-destructive until Apply)
            if (activePreviewPreset != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.secondary,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .testTag("preset_preview_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Previewing: ${activePreviewPreset.name}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Live on stage • not saved yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TextButton(
                                onClick = onClearPreview,
                                modifier = Modifier.testTag("preset_preview_cancel_button")
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = { onApplyPreset(activePreviewPreset) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("preset_preview_banner_apply_button")
                            ) {
                                Text("Apply")
                            }
                        }
                    }
                }
            }

            // Category chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KineticPresetCategory.entries.forEach { category ->
                    val count = categoryCounts[category] ?: 0
                    StudioMiniChip(
                        label = "${category.displayName} ($count)",
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        modifier = Modifier.testTag("preset_category_${category.name.lowercase()}")
                    )
                }
            }

            // Preset cards row with real animated KineticTypographyEngine thumbnails
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                visiblePresets.forEach { preset ->
                    val isApplied = kinetic.activePresetId == preset.id
                    val isPreviewing = activePreviewPresetId == preset.id

                    KineticPresetCard(
                        preset = preset,
                        isApplied = isApplied,
                        isPreviewing = isPreviewing,
                        previewTimeMs = previewTimeMs,
                        project = project,
                        fontCache = fontCache,
                        onPreview = {
                            if (isPreviewing) onClearPreview() else onPreviewPreset(preset)
                        },
                        onApply = { onApplyPreset(preset) }
                    )
                }
            }
        }
    }
}

@Composable
private fun KineticPresetCard(
    preset: KineticAnimationPreset,
    isApplied: Boolean,
    isPreviewing: Boolean,
    previewTimeMs: Long,
    project: LyricProjectState,
    fontCache: LyricFontCache?,
    onPreview: () -> Unit,
    onApply: () -> Unit
) {
    val borderColor = when {
        isApplied -> MaterialTheme.colorScheme.primary
        isPreviewing -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outline
    }
    val borderWidth = if (isApplied || isPreviewing) 1.5.dp else 1.dp

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .width(208.dp)
            .border(borderWidth, borderColor, RoundedCornerShape(10.dp))
            .testTag("preset_card_${preset.id}")
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Live animated canvas thumbnail powered by the real KineticTypographyEngine
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                        width = 0.5.dp,
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp)
                    )
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                ) {
                    drawIntoCanvas { canvas ->
                        drawKineticPresetThumbnail(
                            canvas = canvas.nativeCanvas,
                            timestampMs = previewTimeMs,
                            preset = preset,
                            baseProject = project,
                            fontCache = fontCache
                        )
                    }
                }

                // Role badge in top-right corner
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.Black.copy(alpha = 0.58f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    Text(
                        text = preset.role.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }

                if (isApplied) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = "Applied",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            // Preset info
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preset.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preset.engineSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Actions (Preview & Apply)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Transparent),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onPreview,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preset_preview_${preset.id}")
                ) {
                    Text(
                        text = if (isPreviewing) "Stop" else "Preview",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = onApply,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preset_apply_${preset.id}")
                ) {
                    Text(
                        text = "Apply",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
