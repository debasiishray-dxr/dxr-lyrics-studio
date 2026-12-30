package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LyricBlock
import com.example.model.LyricProjectState
import com.example.model.formatTimecode
import com.example.model.resolveBlockBackgroundSlots
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudioChampagne
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioPanelElevated
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Middle studio deck: Transport + Tap-to-Sync controls paired with a scrubbed millisecond ruler,
 * real audio waveform strip, and draggable/resizable lyric blocks track.
 */
@Composable
fun TimelineEditor(
    project: LyricProjectState,
    currentTimeMs: Long,
    isPlaying: Boolean,
    selectedBlockId: String?,
    pxPerSec: Float,
    tapSyncActiveBlockId: String?,
    onTogglePlayPause: () -> Unit,
    onRewind: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onTapToSync: () -> Unit,
    onFinishTapSync: () -> Unit,
    onAddBlock: () -> Unit,
    onSplitBlock: () -> Unit,
    onSelectBlock: (String) -> Unit,
    onMoveBlock: (String, Long) -> Unit,
    onResizeBlockStart: (String, Long) -> Unit,
    onResizeBlockEnd: (String, Long) -> Unit,
    onCommitDrag: () -> Unit,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalDurationMs = project.totalDurationMs
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val textMeasurer = rememberTextMeasurer()

    val dpPerSec = pxPerSec.dp
    val pxPerSecFloat = with(density) { dpPerSec.toPx() }
    val pxPerMs = pxPerSecFloat / 1000f
    val totalSeconds = ceil(totalDurationMs / 1000.0).toInt().coerceAtLeast(6)
    val trackWidthDp = (totalSeconds * pxPerSec + 96f).dp

    // Auto-scroll timeline to keep playhead visible during playback
    LaunchedEffect(currentTimeMs, isPlaying) {
        if (isPlaying) {
            val playheadPx = (currentTimeMs * pxPerMs).roundToInt()
            val viewportEnd = scrollState.value + scrollState.viewportSize
            if (playheadPx > viewportEnd - 120 || playheadPx < scrollState.value) {
                scrollState.scrollTo((playheadPx - 120).coerceAtLeast(0))
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .border(width = 0.5.dp, color = MaterialTheme.colorScheme.outline)
    ) {
        // Transport + Tap-to-Sync Action Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRewind,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("rewind_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.FastRewind,
                        contentDescription = "Rewind to start",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column {
                    Text(
                        text = formatTimecode(currentTimeMs),
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    Text(
                        text = "/ ${formatTimecode(totalDurationMs)}",
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }

            // Tap to Sync + Quick Timeline Tools
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val isSyncing = tapSyncActiveBlockId != null
                Button(
                    onClick = onTapToSync,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSyncing) StudioChampagne else StudioCrimson,
                        contentColor = if (isSyncing) Color.Black else Color.White
                    ),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("tap_to_sync_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.TouchApp,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isSyncing) "Tap Next" else "Tap Sync",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                if (isSyncing) {
                    IconButton(
                        onClick = onFinishTapSync,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .testTag("finish_sync_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Finish sync",
                            tint = StudioChampagne,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onAddBlock,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("add_lyric_block_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add lyric block",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onSplitBlock,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("split_lyric_block_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCut,
                        contentDescription = "Split lyric block at playhead",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = { onZoomChange(0.8f) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ZoomOut,
                        contentDescription = "Zoom out timeline",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = { onZoomChange(1.25f) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ZoomIn,
                        contentDescription = "Zoom in timeline",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        // Scrollable Ruler + Waveform + Lyric Block Lanes
        val latestOnSeek by rememberUpdatedState(onSeekTo)
        val latestPxPerMs by rememberUpdatedState(pxPerMs)
        val latestTotalMs by rememberUpdatedState(totalDurationMs)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp)
                .background(Color(0xFF0E0E13))
                .horizontalScroll(scrollState)
                .testTag("timeline_track_container")
        ) {
            Box(
                modifier = Modifier
                    .width(trackWidthDp)
                    .fillMaxHeight()
            ) {
                // 1. Millisecond Ruler + Audio Waveform Track (tappable & scrubbable)
                val rulerLabelStyle = remember {
                    TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        color = Color(0xFF8C8A99)
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .pointerInput(totalDurationMs, pxPerMs) {
                            detectTapGestures { offset ->
                                val targetMs = (offset.x / latestPxPerMs).toLong()
                                    .coerceIn(0L, latestTotalMs)
                                latestOnSeek(targetMs)
                            }
                        }
                        .pointerInput(totalDurationMs, pxPerMs) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val targetMs = (change.position.x / latestPxPerMs).toLong()
                                    .coerceIn(0L, latestTotalMs)
                                latestOnSeek(targetMs)
                            }
                        }
                ) {
                    val rulerHeight = 22.dp.toPx()
                    val waveTop = rulerHeight + 4.dp.toPx()
                    val waveHeight = size.height - waveTop - 4.dp.toPx()

                    // Ruler background
                    drawRect(
                        color = Color(0xFF14141B),
                        size = Size(size.width, rulerHeight)
                    )

                    // Second & sub-second tick marks
                    val stepSec = if (pxPerSec < 60f) 2 else 1

                    for (sec in 0..totalSeconds) {
                        val x = sec * pxPerSecFloat
                        if (x > size.width) break
                        val isMajor = sec % stepSec == 0
                        drawLine(
                            color = if (isMajor) Color(0xFF504E60) else Color(0xFF2D2C38),
                            start = Offset(x, if (isMajor) 2.dp.toPx() else 10.dp.toPx()),
                            end = Offset(x, rulerHeight),
                            strokeWidth = if (isMajor) 1.2.dp.toPx() else 0.8.dp.toPx()
                        )
                        if (isMajor) {
                            val label = formatTimecode(sec * 1000L)
                            val measured = textMeasurer.measure(label, style = rulerLabelStyle)
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(x + 3.dp.toPx(), 4.dp.toPx())
                            )
                        }
                        // Half-second sub-tick
                        val halfX = x + pxPerSecFloat * 0.5f
                        if (halfX < size.width) {
                            drawLine(
                                color = Color(0xFF262632),
                                start = Offset(halfX, 14.dp.toPx()),
                                end = Offset(halfX, rulerHeight),
                                strokeWidth = 0.8.dp.toPx()
                            )
                        }
                    }

                    // Waveform background lane
                    drawRect(
                        color = Color(0xFF111117),
                        topLeft = Offset(0f, rulerHeight),
                        size = Size(size.width, size.height - rulerHeight)
                    )

                    val peaks = project.audio.waveformPeaks
                    val audioWidthPx = project.audio.durationMs * pxPerMs
                    if (peaks.isNotEmpty() && audioWidthPx > 1f) {
                        val barStride = audioWidthPx / peaks.size
                        val barWidth = (barStride * 0.62f).coerceIn(1.5.dp.toPx(), 4.dp.toPx())
                        val centerY = waveTop + waveHeight * 0.5f

                        for (i in peaks.indices) {
                            val bx = i * barStride
                            val barH = (peaks[i] * waveHeight).coerceAtLeast(3.dp.toPx())
                            val played = (bx / pxPerMs) <= currentTimeMs
                            drawRoundRect(
                                color = if (played) StudioCrimson.copy(alpha = 0.85f)
                                else Color(0xFF47455A),
                                topLeft = Offset(bx, centerY - barH * 0.5f),
                                size = Size(barWidth, barH),
                                cornerRadius = CornerRadius(2f, 2f)
                            )
                        }
                    } else {
                        // Subtle studio beat pulses when no audio imported yet
                        val centerY = waveTop + waveHeight * 0.5f
                        drawLine(
                            color = Color(0xFF242431),
                            start = Offset(0f, centerY),
                            end = Offset(totalDurationMs * pxPerMs, centerY),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }

                // 2. Interactive Draggable & Resizable Lyric Blocks Lane
                val resolvedSlots = remember(project.blocks, project.visual) {
                    resolveBlockBackgroundSlots(project.blocks, project.visual)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 60.dp, bottom = 6.dp)
                        .height(48.dp)
                ) {
                    project.blocks.forEachIndexed { index, block ->
                        val slotIdx = resolvedSlots[block.id] ?: 0
                        TimelineLyricBlockChip(
                            block = block,
                            blockIndex = index,
                            slotColorArgb = project.visual.slotColor(slotIdx),
                            pxPerMs = pxPerMs,
                            isSelected = block.id == selectedBlockId,
                            isSyncRecording = block.id == tapSyncActiveBlockId,
                            onSelect = { onSelectBlock(block.id) },
                            onMoveDeltaMs = { delta -> onMoveBlock(block.id, delta) },
                            onResizeStartDeltaMs = { delta -> onResizeBlockStart(block.id, delta) },
                            onResizeEndDeltaMs = { delta -> onResizeBlockEnd(block.id, delta) },
                            onDragFinished = onCommitDrag
                        )
                    }
                }

                // 2b. Subtle active FX timeline span strip (additive — shows overlapping particle/visual FX spans)
                if (project.effects.hasActiveEffects) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 109.dp)
                            .height(6.dp)
                    ) {
                        val activeParticles = project.effects.particleEffects.filter { it.enabled }
                        val activeVisuals = project.effects.visualEffects.filter { it.enabled }
                        activeParticles.forEach { p ->
                            val sx = if (p.useFullTimeline) 0f else p.startMs * pxPerMs
                            val ex = if (p.useFullTimeline) totalDurationMs * pxPerMs else p.endMs * pxPerMs
                            drawRoundRect(
                                color = Color(p.colorArgb).copy(alpha = 0.72f),
                                topLeft = Offset(sx, 0f),
                                size = Size((ex - sx).coerceAtLeast(4f), 2.5.dp.toPx()),
                                cornerRadius = CornerRadius(2.dp.toPx())
                            )
                        }
                        activeVisuals.forEach { v ->
                            val sx = if (v.useFullTimeline) 0f else v.startMs * pxPerMs
                            val ex = if (v.useFullTimeline) totalDurationMs * pxPerMs else v.endMs * pxPerMs
                            drawRoundRect(
                                color = Color(v.accentColorArgb).copy(alpha = 0.78f),
                                topLeft = Offset(sx, 3.dp.toPx()),
                                size = Size((ex - sx).coerceAtLeast(4f), 2.5.dp.toPx()),
                                cornerRadius = CornerRadius(2.dp.toPx())
                            )
                        }
                    }
                }

                // 3. Playhead Scrubber Needle across entire timeline height
                val playheadX = (currentTimeMs * pxPerMs).roundToInt()
                val capPath = remember { Path() }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                ) {
                    val x = currentTimeMs * pxPerMs
                    drawLine(
                        color = StudioChampagne,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                    // Playhead top diamond cap
                    val capSize = 6.dp.toPx()
                    capPath.reset()
                    capPath.moveTo(x, capSize * 1.5f)
                    capPath.lineTo(x - capSize, 0f)
                    capPath.lineTo(x + capSize, 0f)
                    capPath.close()
                    drawPath(capPath, color = StudioChampagne)
                }

                // Invisible touch handle around playhead top for effortless scrubbing
                Box(
                    modifier = Modifier
                        .offset { IntOffset((playheadX - 18).coerceAtLeast(0), 0) }
                        .size(width = 36.dp, height = 24.dp)
                        .pointerInput(pxPerMs, totalDurationMs) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                change.consume()
                                val deltaMs = (dragAmount / latestPxPerMs).toLong()
                                latestOnSeek((currentTimeMs + deltaMs).coerceIn(0L, latestTotalMs))
                            }
                        }
                )
            }
        }
    }
}

@Composable
private fun TimelineLyricBlockChip(
    block: LyricBlock,
    blockIndex: Int,
    slotColorArgb: Int,
    pxPerMs: Float,
    isSelected: Boolean,
    isSyncRecording: Boolean,
    onSelect: () -> Unit,
    onMoveDeltaMs: (Long) -> Unit,
    onResizeStartDeltaMs: (Long) -> Unit,
    onResizeEndDeltaMs: (Long) -> Unit,
    onDragFinished: () -> Unit
) {
    val density = LocalDensity.current
    val leftPx = (block.startMs * pxPerMs).roundToInt()
    val widthDp = with(density) { (block.durationMs * pxPerMs).coerceAtLeast(42f).toDp() }

    val latestPxPerMs by rememberUpdatedState(pxPerMs)
    val latestOnMove by rememberUpdatedState(onMoveDeltaMs)
    val latestOnResizeStart by rememberUpdatedState(onResizeStartDeltaMs)
    val latestOnResizeEnd by rememberUpdatedState(onResizeEndDeltaMs)
    val latestOnCommit by rememberUpdatedState(onDragFinished)

    val chipBg = when {
        isSyncRecording -> StudioChampagne.copy(alpha = 0.25f)
        isSelected -> StudioCrimson.copy(alpha = 0.30f)
        blockIndex % 2 == 0 -> StudioPanelElevated
        else -> StudioPanel
    }
    val chipBorder = when {
        isSyncRecording -> StudioChampagne
        isSelected -> StudioCrimson
        else -> Color(0xFF39384A)
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(leftPx, 0) }
            .width(widthDp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .background(chipBg)
            .border(width = if (isSelected || isSyncRecording) 1.5.dp else 1.dp, color = chipBorder, shape = RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect)
            .testTag("timeline_block_$blockIndex")
    ) {
        // Top background-slot color indicator bar synced to preview & export
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(3.dp)
                .background(Color(slotColorArgb))
        )

        // Middle draggable body (moves start+end preserving duration)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp)
                .pointerInput(block.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = { latestOnCommit() },
                        onDragCancel = { latestOnCommit() }
                    ) { change, dragAmount ->
                        change.consume()
                        val deltaMs = (dragAmount / latestPxPerMs).toLong()
                        latestOnMove(deltaMs)
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Column {
                Text(
                    text = block.text.replace("*", ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatTimecode(block.startMs)}–${formatTimecode(block.endMs)}",
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 8.5.sp,
                        color = Color(0xFFB5B2C2)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }

        // Left Resize Handle
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(12.dp)
                .fillMaxHeight()
                .background(
                    if (isSelected) chipBorder.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f)
                )
                .pointerInput(block.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = { latestOnCommit() },
                        onDragCancel = { latestOnCommit() }
                    ) { change, dragAmount ->
                        change.consume()
                        val deltaMs = (dragAmount / latestPxPerMs).toLong()
                        latestOnResizeStart(deltaMs)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.7f))
            )
        }

        // Right Resize Handle
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(12.dp)
                .fillMaxHeight()
                .background(
                    if (isSelected) chipBorder.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f)
                )
                .pointerInput(block.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = { latestOnCommit() },
                        onDragCancel = { latestOnCommit() }
                    ) { change, dragAmount ->
                        change.consume()
                        val deltaMs = (dragAmount / latestPxPerMs).toLong()
                        latestOnResizeEnd(deltaMs)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.7f))
            )
        }
    }
}
