package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.LyricFontCache
import com.example.engine.LyricRenderBuffer
import com.example.engine.drawLyricFrame
import com.example.model.LyricProjectState
import com.example.model.formatTimecode

/**
 * Centered dynamic-ratio preview stage rendering the exact `drawLyricFrame` function
 * used by the MediaCodec MP4 exporter, smoothly animating between 1:1, 4:3, and 9:16.
 */
@Composable
fun PreviewStage(
    project: LyricProjectState,
    currentTimeMs: Long,
    isPlaying: Boolean,
    fontCache: LyricFontCache,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewRenderBuffer = remember { LyricRenderBuffer() }
    DisposableEffect(Unit) {
        onDispose { previewRenderBuffer.release() }
    }

    val animatedRatio by animateFloatAsState(
        targetValue = project.aspectRatio.aspectRatio,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "canvas_aspect_ratio"
    )

    val stageBgBrush = remember {
        Brush.radialGradient(
            colors = listOf(
                Color(0xFF1A1822),
                Color(0xFF0D0D12)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(stageBgBrush)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        // Subtle studio dot-grid backdrop (cached draw command — avoids per-frame loop allocations)
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val step = 20.dp.toPx()
                    val dotRadius = 1.dp.toPx()
                    val dotColor = Color.White.copy(alpha = 0.04f)
                    onDrawBehind {
                        var x = step * 0.5f
                        while (x < size.width) {
                            var y = step * 0.5f
                            while (y < size.height) {
                                drawCircle(
                                    color = dotColor,
                                    radius = dotRadius,
                                    center = Offset(x, y)
                                )
                                y += step
                            }
                            x += step
                        }
                    }
                }
        )

        // Dynamic aspect-ratio viewport constrained gracefully inside available stage bounds
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val stageRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 1f
            val fitByHeight = stageRatio > animatedRatio
            val viewportModifier = if (fitByHeight) {
                Modifier
                    .fillMaxHeight()
                    .aspectRatio(animatedRatio)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(animatedRatio)
            }

            Box(
                modifier = viewportModifier
                    .shadow(16.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable(onClick = onTogglePlayPause)
                    .testTag("lyric_preview_canvas")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawIntoCanvas { composeCanvas ->
                        drawLyricFrame(
                            canvas = composeCanvas.nativeCanvas,
                            timestampMs = currentTimeMs,
                            projectState = project,
                            fontResolver = fontCache::getTypeface,
                            renderBuffer = previewRenderBuffer
                        )
                    }
                }
            }
        }

        // Floating top-left resolution pill
        Surface(
            color = Color(0xCC0D0D12),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
        ) {
            Text(
                text = "${project.aspectRatio.shortLabel} • ${project.aspectRatio.resolutionLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Floating top-right live timecode pill
        Surface(
            color = Color(0xCC0D0D12),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (isPlaying) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                )
                Text(
                    text = formatTimecode(currentTimeMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Subtle play/pause corner badge
        Surface(
            color = Color(0xB80D0D12),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .minimumInteractiveComponentSize()
                .size(34.dp)
                .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .clickable(onClick = onTogglePlayPause)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
