package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioPlaybackManager
import com.example.audio.WaveformExtractor
import com.example.data.ProjectStorage
import com.example.engine.LyricFontCache
import com.example.export.Mp4VideoExporter
import com.example.model.AspectRatioPreset
import com.example.model.BackgroundMode
import com.example.model.ColorSchemePreset
import com.example.model.CornerOverlayStyle
import com.example.model.ExportState
import com.example.model.HighlightRenderMode
import com.example.model.InspectorTab
import com.example.model.LyricBlock
import com.example.model.LyricFont
import com.example.model.LyricProjectState
import com.example.model.TextAnimationStyle
import com.example.model.defaultStarterBlocks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

data class StudioUiState(
    val project: LyricProjectState = LyricProjectState(),
    val currentTimeMs: Long = 1200L,
    val isPlaying: Boolean = false,
    val selectedBlockId: String? = "block_1",
    val activeTab: InspectorTab = InspectorTab.LYRICS,
    val timelinePxPerSec: Float = 92f,
    val tapSyncActiveBlockId: String? = null,
    val exportState: ExportState = ExportState.Idle,
    val snackbarMessage: String? = null
) {
    val selectedBlock: LyricBlock?
        get() = project.blocks.firstOrNull { it.id == selectedBlockId }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val storage = ProjectStorage(appContext)
    val fontCache = LyricFontCache(appContext)
    private val exporter = Mp4VideoExporter(appContext, fontCache)

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var playbackTickerJob: Job? = null
    private var exportJob: Job? = null
    private var waveformJob: Job? = null

    private val audioManager = AudioPlaybackManager(
        context = appContext,
        onPlaybackEnded = {
            stopPlaybackInternal(resetToStart = false)
        },
        onDurationReady = { durationMs ->
            _uiState.update { state ->
                state.copy(
                    project = state.project.copy(
                        audio = state.project.audio.copy(durationMs = durationMs)
                    )
                )
            }
            persistCurrentProject()
        },
        onError = { msg ->
            stopPlaybackInternal(resetToStart = false)
            showMessage("Audio error: $msg")
        }
    )

    init {
        restoreSavedProject()
    }

    private fun restoreSavedProject() {
        val saved = storage.load()
        if (saved != null) {
            val firstId = saved.blocks.firstOrNull()?.id
            _uiState.update {
                it.copy(
                    project = saved,
                    selectedBlockId = firstId,
                    currentTimeMs = saved.blocks.firstOrNull()?.startMs?.plus(800L)
                        ?.coerceAtMost(saved.totalDurationMs) ?: 0L
                )
            }
            val savedAudioUri = saved.audio.uriString
            if (!savedAudioUri.isNullOrBlank()) {
                runCatching {
                    val uri = Uri.parse(savedAudioUri)
                    audioManager.loadAudio(uri)
                    extractWaveformAsync(uri)
                }
            }
        }
    }

    private fun persistCurrentProject() {
        val snapshot = _uiState.value.project
        viewModelScope.launch {
            storage.save(snapshot)
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun selectTab(tab: InspectorTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun updateProjectTitle(title: String) {
        _uiState.update { it.copy(project = it.project.copy(projectTitle = title)) }
        persistCurrentProject()
    }

    // 1. Aspect Ratio Switcher (zero timing loss)
    fun selectAspectRatio(preset: AspectRatioPreset) {
        _uiState.update { state ->
            state.copy(project = state.project.copy(aspectRatio = preset))
        }
        persistCurrentProject()
    }

    fun updateSafePadding(paddingPercent: Float) {
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    visual = state.project.visual.copy(
                        safePaddingPercent = paddingPercent.coerceIn(0.06f, 0.22f)
                    )
                )
            )
        }
        persistCurrentProject()
    }

    // 2. Audio Import & ExoPlayer Transport
    fun importAudio(uri: Uri) {
        // Persist read permission when granted by SAF
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        stopPlaybackInternal(resetToStart = true)
        audioManager.loadAudio(uri)

        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    audio = state.project.audio.copy(
                        uriString = uri.toString(),
                        displayName = "Loading audio…",
                        isExtractingWaveform = true
                    )
                )
            )
        }
        extractWaveformAsync(uri)
    }

    private fun extractWaveformAsync(uri: Uri) {
        waveformJob?.cancel()
        waveformJob = viewModelScope.launch {
            val metadata = WaveformExtractor.extract(appContext, uri)
            _uiState.update { state ->
                state.copy(
                    project = state.project.copy(
                        audio = state.project.audio.copy(
                            uriString = uri.toString(),
                            displayName = metadata.displayName,
                            durationMs = metadata.durationMs,
                            waveformPeaks = metadata.waveformPeaks,
                            isExtractingWaveform = false
                        )
                    )
                )
            }
            persistCurrentProject()
            showMessage("Loaded ${metadata.displayName}")
        }
    }

    fun removeAudio() {
        stopPlaybackInternal(resetToStart = true)
        audioManager.clearAudio()
        _uiState.update { state ->
            val fallbackDuration = maxOf(
                state.project.blocks.maxOfOrNull { it.endMs } ?: 16_000L,
                16_000L
            )
            state.copy(
                project = state.project.copy(
                    audio = state.project.audio.copy(
                        uriString = null,
                        displayName = null,
                        durationMs = fallbackDuration,
                        waveformPeaks = emptyList(),
                        isExtractingWaveform = false
                    )
                )
            )
        }
        persistCurrentProject()
        showMessage("Audio track removed")
    }

    fun togglePlayPause() {
        if (_uiState.value.isPlaying) {
            pausePlayback()
        } else {
            startPlayback()
        }
    }

    fun startPlayback() {
        val state = _uiState.value
        val totalMs = state.project.totalDurationMs
        val startMs = if (state.currentTimeMs >= totalMs - 100L) 0L else state.currentTimeMs

        if (audioManager.hasLoadedAudio) {
            audioManager.seekTo(startMs)
            audioManager.play(startMs)
        }

        _uiState.update { it.copy(isPlaying = true, currentTimeMs = startMs) }

        playbackTickerJob?.cancel()
        playbackTickerJob = viewModelScope.launch {
            var lastWallMs = SystemClock.elapsedRealtime()
            while (isActive && _uiState.value.isPlaying) {
                val nowWallMs = SystemClock.elapsedRealtime()
                val deltaMs = (nowWallMs - lastWallMs).coerceAtLeast(0L)
                lastWallMs = nowWallMs

                val currentState = _uiState.value
                val duration = currentState.project.totalDurationMs
                val nextTimeMs = if (audioManager.hasLoadedAudio) {
                    audioManager.currentPositionMs().coerceIn(0L, duration)
                } else {
                    (currentState.currentTimeMs + deltaMs).coerceAtMost(duration)
                }

                // Live-expand active tap-sync block while recording sync
                val syncBlockId = currentState.tapSyncActiveBlockId
                if (syncBlockId != null) {
                    _uiState.update { s ->
                        val updatedBlocks = s.project.blocks.map { b ->
                            if (b.id == syncBlockId) {
                                b.copy(endMs = maxOf(b.startMs + 300L, nextTimeMs))
                            } else b
                        }
                        s.copy(
                            currentTimeMs = nextTimeMs,
                            project = s.project.copy(blocks = updatedBlocks)
                        )
                    }
                } else {
                    _uiState.update { it.copy(currentTimeMs = nextTimeMs) }
                }

                if (!audioManager.hasLoadedAudio && nextTimeMs >= duration) {
                    stopPlaybackInternal(resetToStart = false)
                    break
                }
                delay(16L)
            }
        }
    }

    fun pausePlayback() {
        stopPlaybackInternal(resetToStart = false)
    }

    private fun stopPlaybackInternal(resetToStart: Boolean) {
        playbackTickerJob?.cancel()
        playbackTickerJob = null
        audioManager.pause()
        if (resetToStart) {
            audioManager.seekTo(0L)
        }
        _uiState.update {
            it.copy(
                isPlaying = false,
                tapSyncActiveBlockId = null,
                currentTimeMs = if (resetToStart) 0L else it.currentTimeMs
            )
        }
    }

    fun rewindToStart() {
        seekTo(0L)
    }

    fun seekTo(positionMs: Long) {
        val totalMs = _uiState.value.project.totalDurationMs
        val clamped = positionMs.coerceIn(0L, totalMs)
        if (audioManager.hasLoadedAudio) {
            audioManager.seekTo(clamped)
        }
        _uiState.update { it.copy(currentTimeMs = clamped) }
    }

    fun adjustZoom(factor: Float) {
        _uiState.update {
            it.copy(timelinePxPerSec = (it.timelinePxPerSec * factor).coerceIn(40f, 240f))
        }
    }

    // 3. Lyric Blocks CRUD, Timeline Drag/Resize, Split & Tap-to-Sync
    fun selectBlock(blockId: String?, seekToStart: Boolean = false) {
        val block = _uiState.value.project.blocks.firstOrNull { it.id == blockId }
        _uiState.update { it.copy(selectedBlockId = blockId) }
        if (seekToStart && block != null) {
            seekTo(block.startMs + 250L)
        }
    }

    fun addLyricBlock(initialText: String = "Write your *lyric* line") {
        val state = _uiState.value
        val sorted = state.project.blocks.sortedBy { it.startMs }
        val playhead = state.currentTimeMs

        // Place at playhead if empty space, otherwise right after the last block
        val overlapsPlayhead = sorted.any { playhead in it.startMs..it.endMs }
        val startMs = if (!overlapsPlayhead) {
            playhead
        } else {
            (sorted.maxOfOrNull { it.endMs } ?: playhead)
        }
        val endMs = startMs + 3200L

        val newBlock = LyricBlock(
            id = UUID.randomUUID().toString(),
            text = initialText,
            startMs = startMs,
            endMs = endMs
        )
        _uiState.update { s ->
            val updated = (s.project.blocks + newBlock).sortedBy { it.startMs }
            s.copy(
                project = s.project.copy(blocks = updated),
                selectedBlockId = newBlock.id
            )
        }
        seekTo(startMs + 300L)
        persistCurrentProject()
    }

    fun updateLyricText(blockId: String, newText: String) {
        _uiState.update { state ->
            val updated = state.project.blocks.map {
                if (it.id == blockId) it.copy(text = newText) else it
            }
            state.copy(project = state.project.copy(blocks = updated))
        }
        persistCurrentProject()
    }

    fun updateLyricTiming(blockId: String, newStartMs: Long, newEndMs: Long) {
        val safeStart = newStartMs.coerceAtLeast(0L)
        val safeEnd = maxOf(safeStart + 300L, newEndMs)
        _uiState.update { state ->
            val updated = state.project.blocks.map {
                if (it.id == blockId) it.copy(startMs = safeStart, endMs = safeEnd) else it
            }.sortedBy { it.startMs }
            state.copy(project = state.project.copy(blocks = updated))
        }
        persistCurrentProject()
    }

    fun moveLyricBlock(blockId: String, deltaMs: Long) {
        if (deltaMs == 0L) return
        _uiState.update { state ->
            val updated = state.project.blocks.map { b ->
                if (b.id == blockId) {
                    val dur = b.durationMs
                    val newStart = (b.startMs + deltaMs).coerceAtLeast(0L)
                    b.copy(startMs = newStart, endMs = newStart + dur)
                } else b
            }
            state.copy(project = state.project.copy(blocks = updated))
        }
    }

    fun resizeLyricBlockStart(blockId: String, deltaMs: Long) {
        if (deltaMs == 0L) return
        _uiState.update { state ->
            val updated = state.project.blocks.map { b ->
                if (b.id == blockId) {
                    val newStart = (b.startMs + deltaMs).coerceIn(0L, b.endMs - 300L)
                    b.copy(startMs = newStart)
                } else b
            }
            state.copy(project = state.project.copy(blocks = updated))
        }
    }

    fun resizeLyricBlockEnd(blockId: String, deltaMs: Long) {
        if (deltaMs == 0L) return
        _uiState.update { state ->
            val updated = state.project.blocks.map { b ->
                if (b.id == blockId) {
                    val newEnd = (b.endMs + deltaMs).coerceAtLeast(b.startMs + 300L)
                    b.copy(endMs = newEnd)
                } else b
            }
            state.copy(project = state.project.copy(blocks = updated))
        }
    }

    fun commitTimelineDrag() {
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    blocks = state.project.blocks.sortedBy { it.startMs }
                )
            )
        }
        persistCurrentProject()
    }

    fun splitBlockAtPlayhead() {
        val state = _uiState.value
        val playhead = state.currentTimeMs
        val target = state.project.blocks.firstOrNull { playhead in (it.startMs + 250L)..(it.endMs - 250L) }
            ?: state.selectedBlock?.takeIf { playhead in (it.startMs + 250L)..(it.endMs - 250L) }

        if (target == null) {
            showMessage("Move playhead inside a lyric block to split")
            return
        }

        val words = target.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val (firstText, secondText) = if (words.size >= 2) {
            val mid = words.size / 2
            words.take(mid).joinToString(" ") to words.drop(mid).joinToString(" ")
        } else {
            target.text to target.text
        }

        val firstHalf = target.copy(text = firstText, endMs = playhead)
        val secondHalf = LyricBlock(
            id = UUID.randomUUID().toString(),
            text = secondText,
            startMs = playhead,
            endMs = target.endMs
        )

        _uiState.update { s ->
            val updated = s.project.blocks
                .filterNot { it.id == target.id }
                .plus(listOf(firstHalf, secondHalf))
                .sortedBy { it.startMs }
            s.copy(
                project = s.project.copy(blocks = updated),
                selectedBlockId = secondHalf.id
            )
        }
        persistCurrentProject()
        showMessage("Split lyric block at playhead")
    }

    fun deleteLyricBlock(blockId: String) {
        _uiState.update { state ->
            val remaining = state.project.blocks.filterNot { it.id == blockId }
            val nextSelected = if (state.selectedBlockId == blockId) {
                remaining.firstOrNull()?.id
            } else {
                state.selectedBlockId
            }
            state.copy(
                project = state.project.copy(blocks = remaining),
                selectedBlockId = nextSelected,
                tapSyncActiveBlockId = if (state.tapSyncActiveBlockId == blockId) null else state.tapSyncActiveBlockId
            )
        }
        persistCurrentProject()
    }

    fun bulkImportLyrics(rawLines: String) {
        val cleanedLines = rawLines
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (cleanedLines.isEmpty()) return

        val totalMs = _uiState.value.project.totalDurationMs.coerceAtLeast(cleanedLines.size * 2500L)
        val slotMs = (totalMs / cleanedLines.size).coerceAtLeast(1500L)
        val generated = cleanedLines.mapIndexed { idx, line ->
            LyricBlock(
                id = UUID.randomUUID().toString(),
                text = line,
                startMs = idx * slotMs,
                endMs = (idx + 1) * slotMs
            )
        }

        _uiState.update { state ->
            state.copy(
                project = state.project.copy(blocks = generated),
                selectedBlockId = generated.firstOrNull()?.id
            )
        }
        seekTo(0L)
        persistCurrentProject()
        showMessage("Imported ${generated.size} lyric lines")
    }

    fun loadStarterSample() {
        val starter = defaultStarterBlocks()
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(blocks = starter),
                selectedBlockId = starter.firstOrNull()?.id
            )
        }
        seekTo(800L)
        persistCurrentProject()
    }

    /**
     * Real-time "Tap to Sync" engine:
     * - Starts playback automatically if paused.
     * - First tap stamps the start time of the selected (or first) lyric block.
     * - Subsequent taps stamp the end time of the active block AND immediately start the next block!
     */
    fun onTapToSync() {
        val state = _uiState.value
        if (!state.isPlaying) {
            startPlayback()
        }
        val nowMs = _uiState.value.currentTimeMs
        val sorted = _uiState.value.project.blocks.sortedBy { it.startMs }
        val activeSyncId = _uiState.value.tapSyncActiveBlockId

        if (activeSyncId == null) {
            // Begin syncing on selected block, or create one if empty
            if (sorted.isEmpty()) {
                val created = LyricBlock(
                    id = UUID.randomUUID().toString(),
                    text = "Synced *lyric* line",
                    startMs = nowMs,
                    endMs = nowMs + 2500L
                )
                _uiState.update { s ->
                    s.copy(
                        project = s.project.copy(blocks = listOf(created)),
                        selectedBlockId = created.id,
                        tapSyncActiveBlockId = created.id
                    )
                }
            } else {
                val target = sorted.firstOrNull { it.id == state.selectedBlockId } ?: sorted.first()
                _uiState.update { s ->
                    val updated = s.project.blocks.map { b ->
                        if (b.id == target.id) {
                            b.copy(startMs = nowMs, endMs = maxOf(nowMs + 400L, b.endMs))
                        } else b
                    }
                    s.copy(
                        project = s.project.copy(blocks = updated),
                        selectedBlockId = target.id,
                        tapSyncActiveBlockId = target.id
                    )
                }
            }
        } else {
            val currentIdx = sorted.indexOfFirst { it.id == activeSyncId }
            val nextBlock = if (currentIdx in 0 until sorted.lastIndex) sorted[currentIdx + 1] else null

            _uiState.update { s ->
                val updated = s.project.blocks.map { b ->
                    when (b.id) {
                        activeSyncId -> b.copy(endMs = maxOf(b.startMs + 300L, nowMs))
                        nextBlock?.id -> b.copy(
                            startMs = nowMs,
                            endMs = maxOf(nowMs + 1500L, b.endMs)
                        )
                        else -> b
                    }
                }
                s.copy(
                    project = s.project.copy(blocks = updated),
                    selectedBlockId = nextBlock?.id ?: activeSyncId,
                    tapSyncActiveBlockId = nextBlock?.id
                )
            }
            if (nextBlock == null) {
                showMessage("Finished syncing all lyric blocks")
            }
        }
        persistCurrentProject()
    }

    fun finishTapSync() {
        val activeId = _uiState.value.tapSyncActiveBlockId ?: return
        val nowMs = _uiState.value.currentTimeMs
        _uiState.update { s ->
            val updated = s.project.blocks.map { b ->
                if (b.id == activeId) b.copy(endMs = maxOf(b.startMs + 300L, nowMs)) else b
            }
            s.copy(
                project = s.project.copy(blocks = updated),
                tapSyncActiveBlockId = null
            )
        }
        persistCurrentProject()
    }

    // 4. Typography & Kinetic Animation Style Controls
    fun selectPrimaryFont(font: LyricFont) {
        _uiState.update { s ->
            s.copy(project = s.project.copy(typography = s.project.typography.copy(primaryFont = font)))
        }
        persistCurrentProject()
    }

    fun selectHighlightFont(font: LyricFont) {
        _uiState.update { s ->
            s.copy(project = s.project.copy(typography = s.project.typography.copy(highlightFont = font)))
        }
        persistCurrentProject()
    }

    fun selectHighlightMode(mode: HighlightRenderMode) {
        _uiState.update { s ->
            val t = s.project.typography
            val updated = when (mode) {
                HighlightRenderMode.OUTLINED_DISPLAY -> t.copy(
                    highlightMode = mode,
                    highlightFont = if (t.highlightFont == LyricFont.GREAT_VIBES || t.highlightFont == LyricFont.DANCING_SCRIPT) {
                        LyricFont.CINZEL
                    } else t.highlightFont,
                    highlightFillAlpha = 0.22f,
                    highlightStrokeWidthPercent = maxOf(t.highlightStrokeWidthPercent, 0.032f),
                    highlightScale = maxOf(t.highlightScale, 1.45f)
                )
                HighlightRenderMode.CURSIVE_SCRIPT -> t.copy(
                    highlightMode = mode,
                    highlightFont = if (t.highlightFont != LyricFont.GREAT_VIBES && t.highlightFont != LyricFont.DANCING_SCRIPT) {
                        LyricFont.GREAT_VIBES
                    } else t.highlightFont,
                    highlightFillAlpha = 1.0f,
                    highlightScale = 1.32f
                )
            }
            s.copy(project = s.project.copy(typography = updated))
        }
        persistCurrentProject()
    }

    fun updateHighlightTuning(
        fillAlpha: Float? = null,
        strokeWidthPercent: Float? = null,
        scale: Float? = null
    ) {
        _uiState.update { s ->
            val t = s.project.typography
            s.copy(
                project = s.project.copy(
                    typography = t.copy(
                        highlightFillAlpha = (fillAlpha ?: t.highlightFillAlpha).coerceIn(0f, 1f),
                        highlightStrokeWidthPercent = (strokeWidthPercent ?: t.highlightStrokeWidthPercent).coerceIn(0f, 0.10f),
                        highlightScale = (scale ?: t.highlightScale).coerceIn(1.0f, 2.2f)
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun selectAnimationStyle(style: TextAnimationStyle) {
        _uiState.update { s ->
            s.copy(project = s.project.copy(typography = s.project.typography.copy(animationStyle = style)))
        }
        persistCurrentProject()
    }

    fun updateFontSizePercent(percent: Float) {
        _uiState.update { s ->
            s.copy(
                project = s.project.copy(
                    typography = s.project.typography.copy(fontSizePercent = percent.coerceIn(0.045f, 0.145f))
                )
            )
        }
        persistCurrentProject()
    }

    fun updateLetterSpacingEm(em: Float) {
        _uiState.update { s ->
            s.copy(
                project = s.project.copy(
                    typography = s.project.typography.copy(letterSpacingEm = em.coerceIn(-0.04f, 0.24f))
                )
            )
        }
        persistCurrentProject()
    }

    fun updateCustomTextColor(enabled: Boolean, colorArgb: Int? = null) {
        _uiState.update { s ->
            s.copy(
                project = s.project.copy(
                    typography = s.project.typography.copy(
                        useCustomTextColor = enabled,
                        customTextColorArgb = colorArgb ?: s.project.typography.customTextColorArgb
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun updateCustomHighlightColor(enabled: Boolean, colorArgb: Int? = null) {
        _uiState.update { s ->
            s.copy(
                project = s.project.copy(
                    typography = s.project.typography.copy(
                        useCustomHighlightColor = enabled,
                        customHighlightColorArgb = colorArgb ?: s.project.typography.customHighlightColorArgb
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun updateStroke(widthPercent: Float? = null, colorArgb: Int? = null) {
        _uiState.update { s ->
            s.copy(
                project = s.project.copy(
                    typography = s.project.typography.copy(
                        strokeWidthPercent = (widthPercent ?: s.project.typography.strokeWidthPercent)
                            .coerceIn(0f, 0.10f),
                        strokeColorArgb = colorArgb ?: s.project.typography.strokeColorArgb
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun updateShadow(enabled: Boolean? = null, intensity: Float? = null, colorArgb: Int? = null) {
        _uiState.update { s ->
            s.copy(
                project = s.project.copy(
                    typography = s.project.typography.copy(
                        shadowEnabled = enabled ?: s.project.typography.shadowEnabled,
                        shadowIntensity = (intensity ?: s.project.typography.shadowIntensity).coerceIn(0f, 1f),
                        shadowColorArgb = colorArgb ?: s.project.typography.shadowColorArgb
                    )
                )
            )
        }
        persistCurrentProject()
    }

    // 5. Visual Background, Alternating Presets & Corner Frames
    fun applyColorPreset(preset: ColorSchemePreset) {
        _uiState.update { s ->
            s.copy(
                project = s.project.copy(
                    visual = s.project.visual.copy(
                        presetId = preset.id,
                        backgroundMode = preset.mode,
                        primaryBgArgb = preset.primaryBgArgb,
                        secondaryBgArgb = preset.secondaryBgArgb,
                        primaryTextArgb = preset.primaryTextArgb,
                        secondaryTextArgb = preset.secondaryTextArgb,
                        primaryAccentArgb = preset.primaryAccentArgb,
                        secondaryAccentArgb = preset.secondaryAccentArgb,
                        useCustomFrameColor = false
                    ),
                    typography = s.project.typography.copy(
                        useCustomTextColor = false,
                        useCustomHighlightColor = false
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun selectBackgroundMode(mode: BackgroundMode) {
        _uiState.update { s ->
            s.copy(project = s.project.copy(visual = s.project.visual.copy(backgroundMode = mode)))
        }
        persistCurrentProject()
    }

    fun updateBackgroundColor(isSecondary: Boolean, colorArgb: Int) {
        _uiState.update { s ->
            val v = s.project.visual
            val updated = if (isSecondary) {
                v.copy(presetId = "custom", secondaryBgArgb = colorArgb)
            } else {
                v.copy(presetId = "custom", primaryBgArgb = colorArgb)
            }
            s.copy(project = s.project.copy(visual = updated))
        }
        persistCurrentProject()
    }

    fun selectCornerOverlay(style: CornerOverlayStyle) {
        _uiState.update { s ->
            s.copy(project = s.project.copy(visual = s.project.visual.copy(cornerOverlay = style)))
        }
        persistCurrentProject()
    }

    fun updateCustomFrameColor(enabled: Boolean, colorArgb: Int? = null) {
        _uiState.update { s ->
            s.copy(
                project = s.project.copy(
                    visual = s.project.visual.copy(
                        useCustomFrameColor = enabled,
                        customFrameColorArgb = colorArgb ?: s.project.visual.customFrameColorArgb
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun updateRainyGlass(enabled: Boolean? = null, intensity: Float? = null) {
        _uiState.update { s ->
            val v = s.project.visual
            s.copy(
                project = s.project.copy(
                    visual = v.copy(
                        rainyGlassEnabled = enabled ?: v.rainyGlassEnabled,
                        rainyGlassIntensity = (intensity ?: v.rainyGlassIntensity).coerceIn(0.1f, 1f)
                    )
                )
            )
        }
        persistCurrentProject()
    }

    // 6. Multi-Ratio MP4 Video Export
    fun startExport() {
        if (_uiState.value.exportState is ExportState.Exporting) return
        pausePlayback()

        val projectSnapshot = _uiState.value.project
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    exportState = ExportState.Exporting(
                        progress = 0.01f,
                        statusMessage = "Initializing ${projectSnapshot.aspectRatio.resolutionLabel} encoder…"
                    )
                )
            }
            try {
                val result = exporter.exportProject(projectSnapshot) { update ->
                    _uiState.update {
                        it.copy(
                            exportState = ExportState.Exporting(
                                progress = update.progress,
                                statusMessage = update.statusMessage,
                                currentFrame = update.currentFrame,
                                totalFrames = update.totalFrames
                            )
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        exportState = ExportState.Success(
                            contentUriString = result.contentUri.toString(),
                            fileName = result.fileName,
                            resolutionLabel = result.resolutionLabel,
                            durationMs = result.durationMs
                        )
                    )
                }
                showMessage("Saved ${result.fileName} to Movies/DXR_Lyrics")
            } catch (_: CancellationException) {
                _uiState.update { it.copy(exportState = ExportState.Idle) }
                showMessage("Export cancelled")
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        exportState = ExportState.Error(
                            e.localizedMessage ?: "Failed to encode MP4 video"
                        )
                    )
                }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }

    fun resetExportState() {
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }

    override fun onCleared() {
        super.onCleared()
        playbackTickerJob?.cancel()
        exportJob?.cancel()
        waveformJob?.cancel()
        audioManager.release()
    }
}
