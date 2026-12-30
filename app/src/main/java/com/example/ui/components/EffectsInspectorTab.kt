package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.engine.drawParticleEffectThumbnail
import com.example.engine.drawVisualEffectThumbnail
import com.example.model.AudioReactiveSettings
import com.example.model.AudioSyncMode
import com.example.model.LyricProjectState
import com.example.model.ParticleCategory
import com.example.model.ParticleEffectInstance
import com.example.model.ParticleEffectType
import com.example.model.VisualEffectInstance
import com.example.model.VisualEffectType
import com.example.model.resolveAudioFrameMetrics

@Composable
fun EffectsInspectorTab(
    project: LyricProjectState,
    hasSelectedBlock: Boolean,
    onAddParticle: (ParticleEffectType) -> Unit,
    onToggleParticle: (String) -> Unit,
    onUpdateParticle: (String, (ParticleEffectInstance) -> ParticleEffectInstance) -> Unit,
    onSnapParticleToBlock: (String) -> Unit,
    onResetParticle: (String) -> Unit,
    onRemoveParticle: (String) -> Unit,
    onAddVisualFx: (VisualEffectType) -> Unit,
    onToggleVisualFx: (String) -> Unit,
    onUpdateVisualFx: (String, (VisualEffectInstance) -> VisualEffectInstance) -> Unit,
    onSnapVisualFxToBlock: (String) -> Unit,
    onResetVisualFx: (String) -> Unit,
    onRemoveVisualFx: (String) -> Unit,
    onUpdateAudioSettings: ((AudioReactiveSettings) -> AudioReactiveSettings) -> Unit,
    onTriggerBeatPulse: () -> Unit,
    onDisableAll: () -> Unit,
    onClearAll: () -> Unit,
    isMainPlaying: Boolean = false
) {
    var activeSubTab by remember { mutableIntStateOf(0) } // 0=Particles, 1=Visual FX
    var selectedCategory by remember { mutableStateOf(ParticleCategory.ATMOSPHERIC) }
    val effects = project.effects
    val hasRealAudio = project.audio.hasRealAudioAnalysis
    val ar = effects.audioReactive

    // Shared looping clock (~20fps) driving real animated thumbnails for the currently visible section only;
    // pauses during main-stage playback to avoid competing with 60fps preview rendering.
    var previewTimeMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(activeSubTab, selectedCategory, isMainPlaying) {
        if (isMainPlaying) return@LaunchedEffect
        val startMs = SystemClock.elapsedRealtime() - previewTimeMs
        while (true) {
            previewTimeMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
            delay(48L)
        }
    }

    val previewSpectrum = remember { FloatArray(16) }
    val previewAudio = remember(previewTimeMs, ar, project.audio.uriString) {
        resolveAudioFrameMetrics(
            timestampMs = previewTimeMs % project.totalDurationMs.coerceAtLeast(4000L),
            project = project,
            outSpectrum = previewSpectrum
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sub-tab switcher: Particles (25) | Visual FX (13)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioMiniChip(
                label = "Particles (${ParticleEffectType.entries.size})",
                selected = activeSubTab == 0,
                onClick = { activeSubTab = 0 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("effects_subtab_particles")
            )
            StudioMiniChip(
                label = "Visual FX (${VisualEffectType.entries.size})",
                selected = activeSubTab == 1,
                onClick = { activeSubTab = 1 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("effects_subtab_visual_fx")
            )
        }

        // Honest Audio-Reactivity Status & Manual Beat Fallback Card
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                .testTag("audio_reactivity_card")
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasRealAudio && ar.syncMode == AudioSyncMode.AUTO_AUDIO) {
                                "Real Audio Analysis Active"
                            } else {
                                "Manual Beat Control (Fallback)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (hasRealAudio && ar.syncMode == AudioSyncMode.AUTO_AUDIO) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        Text(
                            text = if (hasRealAudio) {
                                "${project.audio.beatTimesMs.size} beats & 3-band PCM energy extracted"
                            } else {
                                "No audio loaded — using manual BPM pulse clock"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onTriggerBeatPulse,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("manual_beat_pulse_button")
                    ) {
                        Text("Pulse Beat", style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (hasRealAudio) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AudioSyncMode.entries.forEach { mode ->
                            StudioMiniChip(
                                label = mode.displayName,
                                selected = ar.syncMode == mode,
                                onClick = { onUpdateAudioSettings { it.copy(syncMode = mode) } }
                            )
                        }
                    }
                }

                if (!hasRealAudio || ar.syncMode == AudioSyncMode.MANUAL_BPM) {
                    FxSlider(
                        label = "Manual BPM",
                        valueLabel = "${ar.manualBpm.toInt()} BPM",
                        value = ar.manualBpm,
                        range = 60f..200f
                    ) { bpm -> onUpdateAudioSettings { it.copy(manualBpm = bpm) } }
                    FxSlider(
                        label = "Beat Offset",
                        valueLabel = "${ar.manualBeatOffsetMs} ms",
                        value = ar.manualBeatOffsetMs.toFloat(),
                        range = -500f..500f
                    ) { off -> onUpdateAudioSettings { it.copy(manualBeatOffsetMs = off.toLong()) } }
                }

                FxSlider(
                    label = "Global Reactivity",
                    valueLabel = "${(ar.globalSensitivity * 100).toInt()}%",
                    value = ar.globalSensitivity,
                    range = 0.25f..2.0f
                ) { s -> onUpdateAudioSettings { it.copy(globalSensitivity = s) } }
            }
        }

        if (effects.particleEffects.isNotEmpty() || effects.visualEffects.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDisableAll) { Text("Disable All") }
                TextButton(onClick = onClearAll) { Text("Clear All") }
            }
        }

        if (activeSubTab == 0) {
            // PARTICLES LIBRARY
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ParticleCategory.entries.forEach { cat ->
                    StudioMiniChip(
                        label = cat.displayName,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        modifier = Modifier.testTag("particle_cat_${cat.name.lowercase()}")
                    )
                }
            }

            val visibleParticles = remember(selectedCategory) {
                ParticleEffectType.entries.filter { it.category == selectedCategory }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                visibleParticles.forEach { type ->
                    val addedCount = effects.particleEffects.count { it.type == type }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .width(176.dp)
                            .border(
                                width = if (addedCount > 0) 1.5.dp else 1.dp,
                                color = if (addedCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(10.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(66.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            ) {
                                drawIntoCanvas {
                                    drawParticleEffectThumbnail(it.nativeCanvas, previewTimeMs, type, previewAudio)
                                }
                            }
                            Text(type.displayName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                type.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                minLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Button(
                                onClick = { onAddParticle(type) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_particle_${type.name.lowercase()}")
                            ) {
                                Text(if (addedCount > 0) "Add ($addedCount)" else "Add Effect", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            if (effects.particleEffects.isNotEmpty()) {
                Text("Active Particle Stack (${effects.particleEffects.size})", style = MaterialTheme.typography.titleSmall)
                effects.particleEffects.forEach { fx ->
                    ActiveParticleEffectCard(
                        fx = fx,
                        totalDurationMs = project.totalDurationMs,
                        hasSelectedBlock = hasSelectedBlock,
                        recentColors = project.visual.recentColors,
                        onToggle = { onToggleParticle(fx.id) },
                        onUpdate = { fn -> onUpdateParticle(fx.id, fn) },
                        onSnapToBlock = { onSnapParticleToBlock(fx.id) },
                        onReset = { onResetParticle(fx.id) },
                        onRemove = { onRemoveParticle(fx.id) }
                    )
                }
            }
        } else {
            // VISUAL EFFECTS LIBRARY
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VisualEffectType.entries.forEach { type ->
                    val addedCount = effects.visualEffects.count { it.type == type }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .width(176.dp)
                            .border(
                                width = if (addedCount > 0) 1.5.dp else 1.dp,
                                color = if (addedCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(10.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(66.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            ) {
                                drawIntoCanvas {
                                    drawVisualEffectThumbnail(it.nativeCanvas, previewTimeMs, type, previewAudio)
                                }
                            }
                            Text(type.displayName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                type.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                minLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Button(
                                onClick = { onAddVisualFx(type) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_visual_fx_${type.name.lowercase()}")
                            ) {
                                Text(if (addedCount > 0) "Add ($addedCount)" else "Add Effect", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            if (effects.visualEffects.isNotEmpty()) {
                Text("Active Visual FX Stack (${effects.visualEffects.size})", style = MaterialTheme.typography.titleSmall)
                effects.visualEffects.forEach { fx ->
                    ActiveVisualEffectCard(
                        fx = fx,
                        totalDurationMs = project.totalDurationMs,
                        hasSelectedBlock = hasSelectedBlock,
                        recentColors = project.visual.recentColors,
                        onToggle = { onToggleVisualFx(fx.id) },
                        onUpdate = { fn -> onUpdateVisualFx(fx.id, fn) },
                        onSnapToBlock = { onSnapVisualFxToBlock(fx.id) },
                        onReset = { onResetVisualFx(fx.id) },
                        onRemove = { onRemoveVisualFx(fx.id) }
                    )
                }
            }
        }
    }
}
