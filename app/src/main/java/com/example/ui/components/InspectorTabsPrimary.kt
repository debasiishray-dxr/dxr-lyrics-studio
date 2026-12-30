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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import com.example.model.AspectRatioPreset
import com.example.model.LyricBlock
import com.example.model.LyricProjectState
import com.example.model.formatTimecode
import com.example.model.resolveBlockBackgroundSlots

@Composable
fun RatioInspectorTab(
    project: LyricProjectState,
    onSelectRatio: (AspectRatioPreset) -> Unit,
    onUpdateSafePadding: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Canvas Aspect Ratio",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Switch ratios anytime without losing lyric timing. Typography, borders, and corner art scale proportionally.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AspectRatioPreset.entries.forEach { preset ->
                val selected = project.aspectRatio == preset
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectRatio(preset) }
                        .testTag("ratio_card_${preset.shortLabel}")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .height(46.dp)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            val iconHeight = when (preset) {
                                AspectRatioPreset.SQUARE_1_1 -> 34.dp
                                AspectRatioPreset.CLASSIC_4_3 -> 30.dp
                                AspectRatioPreset.VERTICAL_9_16 -> 42.dp
                            }
                            Box(
                                modifier = Modifier
                                    .height(iconHeight)
                                    .aspectRatio(preset.aspectRatio)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                    .border(
                                        1.5.dp,
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        RoundedCornerShape(4.dp)
                                    )
                            )
                        }

                        Text(
                            text = "${preset.shortLabel} ${preset.displayName}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = preset.resolutionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = preset.platformHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Safe Margin / Frame Padding Slider
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Canvas Safe Padding", style = MaterialTheme.typography.labelLarge)
                Text(
                    "${(project.visual.safePaddingPercent * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Slider(
                value = project.visual.safePaddingPercent,
                onValueChange = onUpdateSafePadding,
                valueRange = 0.06f..0.22f
            )
        }
    }
}

@Composable
fun AudioInspectorTab(
    project: LyricProjectState,
    onImportAudioClick: () -> Unit,
    onRemoveAudio: () -> Unit
) {
    val audio = project.audio
    val hasAudio = !audio.uriString.isNullOrBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (hasAudio) Icons.Filled.GraphicEq else Icons.Filled.AudioFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = audio.displayName ?: "No Audio Track Loaded",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (hasAudio) {
                                "Duration ${formatTimecode(audio.durationMs)} • ExoPlayer Media3 Ready"
                            } else {
                                "Import local MP3, WAV, or M4A to sync lyrics & mux into MP4"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (audio.isExtractingWaveform) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onImportAudioClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_audio_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (hasAudio) "Replace Audio" else "Import MP3 / WAV / M4A")
                    }
                    if (hasAudio) {
                        OutlinedButton(
                            onClick = onRemoveAudio,
                            modifier = Modifier.testTag("remove_audio_button")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove audio", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Real-Time Sync Tip", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                Text(
                    text = "After importing your track, press \"Tap Sync\" on the timeline while listening. Each tap stamps the current lyric end time and immediately starts the next line.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun LyricsInspectorTab(
    project: LyricProjectState,
    selectedBlock: LyricBlock?,
    onSelectBlock: (String) -> Unit,
    onAddBlock: () -> Unit,
    onUpdateText: (String, String) -> Unit,
    onUpdateTiming: (String, Long, Long) -> Unit,
    onDeleteBlock: (String) -> Unit,
    onBulkImport: (String) -> Unit,
    onSetBlockBackground: (String, Int?) -> Unit
) {
    var showBulkDialog by remember { mutableStateOf(false) }
    val resolvedSlots = remember(project.blocks, project.visual) {
        resolveBlockBackgroundSlots(project.blocks, project.visual)
    }
    val activeBgCount = project.visual.clampedBackgroundCount

    if (showBulkDialog) {
        var bulkText by remember {
            mutableStateOf(project.blocks.joinToString("\n") { it.text })
        }
        AlertDialog(
            onDismissRequest = { showBulkDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Paste Full Lyrics") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "One lyric line per block. Wrap words in *asterisks* for accent font & color.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = bulkText,
                        onValueChange = { bulkText = it },
                        minLines = 6,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onBulkImport(bulkText)
                    showBulkDialog = false
                }) {
                    Text("Import Lines")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Selected Block Editor Card
        if (selectedBlock != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Editing Selected Block",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    // Wrap last word in *asterisks* for instant highlight demo
                                    val words = selectedBlock.text.trim().split(Regex("\\s+")).toMutableList()
                                    if (words.isNotEmpty()) {
                                        val last = words.last()
                                        words[words.lastIndex] = if (last.startsWith("*") && last.endsWith("*")) {
                                            last.trim('*')
                                        } else {
                                            "*$last*"
                                        }
                                        onUpdateText(selectedBlock.id, words.joinToString(" "))
                                    }
                                },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .height(30.dp)
                                    .testTag("wrap_asterisk_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("*Highlight*", style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(
                                onClick = { onDeleteBlock(selectedBlock.id) },
                                modifier = Modifier.testTag("delete_block_button")
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete block",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = selectedBlock.text,
                        onValueChange = { onUpdateText(selectedBlock.id, it) },
                        label = { Text("Lyric text (*word* for accent)") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lyric_text_input")
                    )

                    // Precise start & end millisecond nudgers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TimingNudgePill(
                            label = "Start",
                            timeMs = selectedBlock.startMs,
                            onMinus = {
                                onUpdateTiming(selectedBlock.id, (selectedBlock.startMs - 100L).coerceAtLeast(0L), selectedBlock.endMs)
                            },
                            onPlus = {
                                onUpdateTiming(selectedBlock.id, (selectedBlock.startMs + 100L).coerceAtMost(selectedBlock.endMs - 300L), selectedBlock.endMs)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TimingNudgePill(
                            label = "End",
                            timeMs = selectedBlock.endMs,
                            onMinus = {
                                onUpdateTiming(selectedBlock.id, selectedBlock.startMs, (selectedBlock.endMs - 100L).coerceAtLeast(selectedBlock.startMs + 300L))
                            },
                            onPlus = {
                                onUpdateTiming(selectedBlock.id, selectedBlock.startMs, selectedBlock.endMs + 100L)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Per-block background slot assignment (Auto / BG 1..N)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val effectiveSlot = resolvedSlots[selectedBlock.id] ?: 0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Block Background",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (selectedBlock.backgroundSlotIndex != null) {
                                    "Manual • BG ${effectiveSlot + 1}"
                                } else {
                                    "${project.visual.bgAssignmentMode.displayName} • BG ${effectiveSlot + 1}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val isAuto = selectedBlock.backgroundSlotIndex == null
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isAuto) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .border(
                                        width = if (isAuto) 1.5.dp else 1.dp,
                                        color = if (isAuto) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSetBlockBackground(selectedBlock.id, null) }
                                    .testTag("block_bg_auto")
                            ) {
                                Text(
                                    text = "Auto",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                            for (slot in 0 until activeBgCount) {
                                val slotColor = project.visual.slotColor(slot)
                                val isManualThis = selectedBlock.backgroundSlotIndex == slot
                                val isResolvedThis = isAuto && effectiveSlot == slot
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isManualThis) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .border(
                                            width = if (isManualThis || isResolvedThis) 1.5.dp else 1.dp,
                                            color = when {
                                                isManualThis -> MaterialTheme.colorScheme.primary
                                                isResolvedThis -> MaterialTheme.colorScheme.secondary
                                                else -> MaterialTheme.colorScheme.outline
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { onSetBlockBackground(selectedBlock.id, slot) }
                                        .testTag("block_bg_slot_${slot + 1}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(Color(slotColor))
                                                .border(0.75.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                                        )
                                        Text(
                                            text = "BG ${slot + 1}",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sequence Header + Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Lyric Sequence (${project.blocks.size})",
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { showBulkDialog = true },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("bulk_lyrics_button")
                ) {
                    Icon(Icons.Filled.FormatListBulleted, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Paste All", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onAddBlock,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Line", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Lyric block list
        if (project.blocks.isEmpty()) {
            Text(
                text = "No lyric lines yet. Tap Add Line or Paste All to begin.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                project.blocks.forEachIndexed { idx, block ->
                    val isSel = block.id == selectedBlock?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.surfaceContainer
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectBlock(block.id) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. ${block.text}",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatTimecode(block.startMs)} → ${formatTimecode(block.endMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val slot = resolvedSlots[block.id] ?: 0
                        val slotColor = project.visual.slotColor(slot)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(slotColor))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                            )
                            Text(
                                text = if (block.backgroundSlotIndex != null) "BG ${slot + 1} M" else "BG ${slot + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (block.backgroundSlotIndex != null) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimingNudgePill(
    label: String,
    timeMs: Long,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "−",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onMinus)
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatTimecode(timeMs), style = MaterialTheme.typography.labelSmall)
        }
        Text(
            text = "+",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onPlus)
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
