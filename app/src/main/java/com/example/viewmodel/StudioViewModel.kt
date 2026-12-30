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
import android.provider.OpenableColumns
import com.example.model.AspectRatioPreset
import com.example.model.AsteriskHighlightConfig
import com.example.model.AudioReactiveSettings
import com.example.model.BackgroundAssignmentMode
import com.example.model.BackgroundMode
import com.example.model.BackgroundTransitionStyle
import com.example.model.ColorSchemePreset
import com.example.model.CornerOverlayStyle
import com.example.model.ExportState
import com.example.model.HighlightRenderMode
import com.example.model.ImportedFontRecord
import com.example.model.InspectorTab
import com.example.model.KineticAnimationPreset
import com.example.model.KineticTextConfig
import com.example.model.LyricBlock
import com.example.model.LyricFont
import com.example.model.LyricProjectState
import com.example.model.ParticleEffectInstance
import com.example.model.ParticleEffectType
import com.example.model.ProjectEffectsState
import com.example.model.TextAnimationStyle
import com.example.model.TypographyStyle
import com.example.model.VisualEffectInstance
import com.example.model.VisualEffectType
import com.example.model.addRecentColor
import com.example.model.createDefaultParticleEffect
import com.example.model.createDefaultVisualEffect
import com.example.model.defaultStarterBlocks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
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
    val snackbarMessage: String? = null,
    // Transient live preset preview state (never persisted until user taps Apply)
    val previewPresetId: String? = null,
    val previewTypographyOverride: TypographyStyle? = null
) {
    val selectedBlock: LyricBlock?
        get() = project.blocks.firstOrNull { it.id == selectedBlockId }

    val previewProject: LyricProjectState
        get() = if (previewTypographyOverride != null) {
            project.copy(typography = previewTypographyOverride)
        } else project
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
    private var saveJob: Job? = null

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
        saveJob?.cancel()
        saveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(180L)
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
                            bassPeaks = metadata.bassPeaks,
                            midPeaks = metadata.midPeaks,
                            treblePeaks = metadata.treblePeaks,
                            beatTimesMs = metadata.beatTimesMs,
                            isExtractingWaveform = false
                        )
                    )
                )
            }
            persistCurrentProject()
            showMessage("Loaded ${metadata.displayName} (${metadata.beatTimesMs.size} beats detected)")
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
                        bassPeaks = emptyList(),
                        midPeaks = emptyList(),
                        treblePeaks = emptyList(),
                        beatTimesMs = emptyList(),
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
        val secondBgSlot = if (state.project.visual.bgAssignmentMode == BackgroundAssignmentMode.MANUAL) {
            target.backgroundSlotIndex
        } else {
            null
        }
        val secondHalf = LyricBlock(
            id = UUID.randomUUID().toString(),
            text = secondText,
            startMs = playhead,
            endMs = target.endMs,
            backgroundSlotIndex = secondBgSlot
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
            s.copy(
                project = s.project.copy(
                    typography = s.project.typography.copy(
                        primaryFont = font,
                        customPrimaryFontPath = null,
                        customPrimaryFontName = null
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun selectHighlightFont(font: LyricFont) {
        _uiState.update { s ->
            s.copy(
                project = s.project.copy(
                    typography = s.project.typography.copy(
                        highlightFont = font,
                        customHighlightFontPath = null,
                        customHighlightFontName = null
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun selectImportedFont(record: ImportedFontRecord, forHighlight: Boolean) {
        _uiState.update { s ->
            val t = s.project.typography
            val updated = if (forHighlight) {
                t.copy(
                    customHighlightFontPath = record.filePath,
                    customHighlightFontName = record.displayName
                )
            } else {
                t.copy(
                    customPrimaryFontPath = record.filePath,
                    customPrimaryFontName = record.displayName
                )
            }
            s.copy(project = s.project.copy(typography = updated))
        }
        persistCurrentProject()
    }

    fun removeImportedFont(record: ImportedFontRecord) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(record.filePath).delete() }
        }
        _uiState.update { s ->
            val t = s.project.typography
            val updatedTypo = t.copy(
                customPrimaryFontPath = if (t.customPrimaryFontPath == record.filePath) null else t.customPrimaryFontPath,
                customPrimaryFontName = if (t.customPrimaryFontPath == record.filePath) null else t.customPrimaryFontName,
                customHighlightFontPath = if (t.customHighlightFontPath == record.filePath) null else t.customHighlightFontPath,
                customHighlightFontName = if (t.customHighlightFontPath == record.filePath) null else t.customHighlightFontName
            )
            s.copy(
                project = s.project.copy(
                    typography = updatedTypo,
                    importedFonts = s.project.importedFonts.filterNot { it.id == record.id }
                )
            )
        }
        persistCurrentProject()
    }

    fun importCustomFont(uri: Uri, applyToHighlight: Boolean = false) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val cr = appContext.contentResolver
                    var rawName = "CustomFont"
                    cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (col >= 0) {
                                rawName = cursor.getString(col) ?: rawName
                            }
                        }
                    }
                    val baseDisplay = rawName.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9 _-]"), "").trim()
                        .ifBlank { "Custom Font" }
                    val fontsDir = File(appContext.filesDir, "custom_fonts").apply { mkdirs() }
                    val id = UUID.randomUUID().toString()
                    val tempFile = File(fontsDir, "font_${id.take(8)}.tmp")
                    cr.openInputStream(uri)?.use { input ->
                        tempFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Unable to open font file")

                    if (tempFile.length() < 12L) {
                        tempFile.delete()
                        error("Invalid or empty font file")
                    }
                    val header = ByteArray(4)
                    tempFile.inputStream().use { it.read(header) }
                    val isOtf = header[0] == 'O'.code.toByte() && header[1] == 'T'.code.toByte() &&
                        header[2] == 'T'.code.toByte() && header[3] == 'O'.code.toByte()
                    val isTtf = (header[0] == 0x00.toByte() && header[1] == 0x01.toByte() &&
                        header[2] == 0x00.toByte() && header[3] == 0x00.toByte()) ||
                        (header[0] == 't'.code.toByte() && header[1] == 'r'.code.toByte() &&
                            header[2] == 'u'.code.toByte() && header[3] == 'e'.code.toByte()) ||
                        (header[0] == 't'.code.toByte() && header[1] == 't'.code.toByte() &&
                            header[2] == 'c'.code.toByte() && header[3] == 'f'.code.toByte())
                    if (!isOtf && !isTtf) {
                        tempFile.delete()
                        error("Unsupported file — please select a valid .ttf or .otf font")
                    }
                    val ext = if (isOtf) "otf" else "ttf"
                    val destFile = File(fontsDir, "font_${id.take(8)}.$ext")
                    if (!tempFile.renameTo(destFile)) {
                        tempFile.copyTo(destFile, overwrite = true)
                        tempFile.delete()
                    }

                    // Validate typeface loads cleanly on Android
                    val parsed = android.graphics.Typeface.createFromFile(destFile)
                    if (parsed == null) {
                        destFile.delete()
                        error("Unsupported font format")
                    }
                    ImportedFontRecord(
                        id = id,
                        displayName = baseDisplay,
                        filePath = destFile.absolutePath
                    )
                }
            }
            result.onSuccess { record ->
                _uiState.update { s ->
                    val t = s.project.typography
                    val updatedTypo = if (applyToHighlight) {
                        t.copy(
                            customHighlightFontPath = record.filePath,
                            customHighlightFontName = record.displayName
                        )
                    } else {
                        t.copy(
                            customPrimaryFontPath = record.filePath,
                            customPrimaryFontName = record.displayName
                        )
                    }
                    s.copy(
                        project = s.project.copy(
                            typography = updatedTypo,
                            importedFonts = s.project.importedFonts + record
                        )
                    )
                }
                persistCurrentProject()
                showMessage("Imported font: ${record.displayName}")
            }.onFailure { err ->
                showMessage("Font import failed: ${err.localizedMessage ?: "Unsupported file"}")
            }
        }
    }

    fun updateTypography(transform: (TypographyStyle) -> TypographyStyle) {
        _uiState.update { s ->
            val v = s.project.visual
            val oldT = s.project.typography
            val newT = transform(oldT)
            var recent = v.recentColors
            if (newT.primaryGlowColorArgb != oldT.primaryGlowColorArgb) {
                recent = addRecentColor(recent, newT.primaryGlowColorArgb)
            }
            if (newT.highlightGlowColorArgb != oldT.highlightGlowColorArgb) {
                recent = addRecentColor(recent, newT.highlightGlowColorArgb)
            }
            if (newT.highlightStrokeColorArgb != oldT.highlightStrokeColorArgb) {
                recent = addRecentColor(recent, newT.highlightStrokeColorArgb)
            }
            if (newT.asteriskConfig.colorArgb != oldT.asteriskConfig.colorArgb) {
                recent = addRecentColor(recent, newT.asteriskConfig.colorArgb)
            }
            s.copy(
                project = s.project.copy(
                    typography = newT,
                    visual = v.copy(recentColors = recent)
                )
            )
        }
        persistCurrentProject()
    }

    fun updateAsteriskConfig(transform: (AsteriskHighlightConfig) -> AsteriskHighlightConfig) {
        updateTypography { it.copy(asteriskConfig = transform(it.asteriskConfig)) }
    }

    fun updateKineticConfig(transform: (KineticTextConfig) -> KineticTextConfig) {
        _uiState.update { s ->
            s.copy(previewPresetId = null, previewTypographyOverride = null)
        }
        updateTypography { it.copy(kinetic = transform(it.kinetic)) }
    }

    fun previewKineticPreset(preset: KineticAnimationPreset) {
        val state = _uiState.value
        val baseTypo = state.project.typography
        val updatedKinetic = preset.applyTo(baseTypo.kinetic)
        val previewTypo = baseTypo.copy(
            kinetic = updatedKinetic,
            primaryGlowEnabled = if (preset.glowColorArgb != null) true else baseTypo.primaryGlowEnabled,
            primaryGlowColorArgb = preset.glowColorArgb ?: baseTypo.primaryGlowColorArgb,
            primaryGlowIntensity = preset.glowIntensity ?: baseTypo.primaryGlowIntensity,
            highlightGlowEnabled = if (preset.glowColorArgb != null) true else baseTypo.highlightGlowEnabled,
            highlightGlowColorArgb = preset.glowColorArgb ?: baseTypo.highlightGlowColorArgb,
            highlightGlowIntensity = preset.glowIntensity ?: baseTypo.highlightGlowIntensity
        )
        _uiState.update {
            it.copy(
                previewPresetId = preset.id,
                previewTypographyOverride = previewTypo
            )
        }
        // Jump to the start of the active/selected block and play so the preset animates live
        val targetBlock = state.selectedBlock ?: state.project.blocks.firstOrNull()
        if (targetBlock != null) {
            seekTo(targetBlock.startMs)
        } else {
            seekTo(0L)
        }
        startPlayback()
    }

    fun clearPresetPreview() {
        _uiState.update {
            it.copy(
                previewPresetId = null,
                previewTypographyOverride = null
            )
        }
    }

    fun applyKineticPreset(preset: KineticAnimationPreset) {
        _uiState.update { s ->
            val oldT = s.project.typography
            val v = s.project.visual
            val newKinetic = preset.applyTo(oldT.kinetic)
            val newT = oldT.copy(
                kinetic = newKinetic,
                primaryGlowEnabled = if (preset.glowColorArgb != null) true else oldT.primaryGlowEnabled,
                primaryGlowColorArgb = preset.glowColorArgb ?: oldT.primaryGlowColorArgb,
                primaryGlowIntensity = preset.glowIntensity ?: oldT.primaryGlowIntensity,
                highlightGlowEnabled = if (preset.glowColorArgb != null) true else oldT.highlightGlowEnabled,
                highlightGlowColorArgb = preset.glowColorArgb ?: oldT.highlightGlowColorArgb,
                highlightGlowIntensity = preset.glowIntensity ?: oldT.highlightGlowIntensity
            )
            val updatedRecent = if (preset.glowColorArgb != null) {
                addRecentColor(v.recentColors, preset.glowColorArgb)
            } else v.recentColors
            s.copy(
                project = s.project.copy(
                    typography = newT,
                    visual = v.copy(recentColors = updatedRecent)
                ),
                previewPresetId = null,
                previewTypographyOverride = null
            )
        }
        persistCurrentProject()
        showMessage("Applied preset: ${preset.name}")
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
                HighlightRenderMode.ASTERISK_DECORATIVE -> t.copy(
                    highlightMode = mode,
                    highlightFillAlpha = 1.0f,
                    highlightScale = maxOf(t.highlightScale, 1.25f)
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
            s.copy(
                previewPresetId = null,
                previewTypographyOverride = null,
                project = s.project.copy(
                    typography = s.project.typography.copy(
                        animationStyle = style,
                        kinetic = s.project.typography.kinetic.copy(
                            enabled = false,
                            activePresetId = null
                        )
                    )
                )
            )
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
            val v = s.project.visual
            val updatedRecent = if (colorArgb != null) addRecentColor(v.recentColors, colorArgb) else v.recentColors
            s.copy(
                project = s.project.copy(
                    typography = s.project.typography.copy(
                        useCustomTextColor = enabled,
                        customTextColorArgb = colorArgb ?: s.project.typography.customTextColorArgb
                    ),
                    visual = v.copy(recentColors = updatedRecent)
                )
            )
        }
        persistCurrentProject()
    }

    fun updateCustomHighlightColor(enabled: Boolean, colorArgb: Int? = null) {
        _uiState.update { s ->
            val v = s.project.visual
            val updatedRecent = if (colorArgb != null) addRecentColor(v.recentColors, colorArgb) else v.recentColors
            s.copy(
                project = s.project.copy(
                    typography = s.project.typography.copy(
                        useCustomHighlightColor = enabled,
                        customHighlightColorArgb = colorArgb ?: s.project.typography.customHighlightColorArgb
                    ),
                    visual = v.copy(recentColors = updatedRecent)
                )
            )
        }
        persistCurrentProject()
    }

    fun updateStroke(widthPercent: Float? = null, colorArgb: Int? = null) {
        _uiState.update { s ->
            val v = s.project.visual
            val updatedRecent = if (colorArgb != null) addRecentColor(v.recentColors, colorArgb) else v.recentColors
            s.copy(
                project = s.project.copy(
                    typography = s.project.typography.copy(
                        strokeWidthPercent = (widthPercent ?: s.project.typography.strokeWidthPercent)
                            .coerceIn(0f, 0.10f),
                        strokeColorArgb = colorArgb ?: s.project.typography.strokeColorArgb
                    ),
                    visual = v.copy(recentColors = updatedRecent)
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

    // 5. Visual Background, Multi-Slot System, Alternating Presets & Corner Frames
    fun applyColorPreset(preset: ColorSchemePreset) {
        _uiState.update { s ->
            val v = s.project.visual
            val updatedSlots = v.normalizedSlots().toMutableList().apply {
                this[0] = preset.primaryBgArgb
                this[1] = preset.secondaryBgArgb
            }
            s.copy(
                project = s.project.copy(
                    visual = v.copy(
                        presetId = preset.id,
                        backgroundMode = preset.mode,
                        primaryBgArgb = preset.primaryBgArgb,
                        secondaryBgArgb = preset.secondaryBgArgb,
                        primaryTextArgb = preset.primaryTextArgb,
                        secondaryTextArgb = preset.secondaryTextArgb,
                        primaryAccentArgb = preset.primaryAccentArgb,
                        secondaryAccentArgb = preset.secondaryAccentArgb,
                        backgroundSlots = updatedSlots,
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

    fun setActiveBackgroundCount(count: Int) {
        val safeCount = count.coerceIn(2, 4)
        _uiState.update { s ->
            val v = s.project.visual
            val nextMode = if (v.backgroundMode == BackgroundMode.SOLID && safeCount > 1) {
                BackgroundMode.ALTERNATING_DUO
            } else {
                v.backgroundMode
            }
            s.copy(
                project = s.project.copy(
                    visual = v.copy(
                        activeBackgroundCount = safeCount,
                        backgroundMode = nextMode,
                        backgroundSlots = v.normalizedSlots()
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun updateBackgroundSlotColor(slotIndex: Int, colorArgb: Int) {
        val safeSlot = slotIndex.coerceIn(0, 3)
        val opaqueColor = (0xFF000000.toInt() or (colorArgb and 0x00FFFFFF))
        _uiState.update { s ->
            val v = s.project.visual
            val updatedSlots = v.normalizedSlots().toMutableList().apply {
                this[safeSlot] = opaqueColor
            }
            val updated = v.copy(
                presetId = "custom",
                primaryBgArgb = if (safeSlot == 0) opaqueColor else v.primaryBgArgb,
                secondaryBgArgb = if (safeSlot == 1) opaqueColor else v.secondaryBgArgb,
                backgroundSlots = updatedSlots,
                recentColors = addRecentColor(v.recentColors, opaqueColor)
            )
            s.copy(project = s.project.copy(visual = updated))
        }
        persistCurrentProject()
    }

    fun updateBackgroundColor(isSecondary: Boolean, colorArgb: Int) {
        updateBackgroundSlotColor(if (isSecondary) 1 else 0, colorArgb)
    }

    fun updateBackgroundSlotAccentEnabled(slotIndex: Int, enabled: Boolean) {
        val safeSlot = slotIndex.coerceIn(0, 3)
        _uiState.update { s ->
            val v = s.project.visual
            val updatedEnabled = v.normalizedAccentEnabled().toMutableList().apply {
                this[safeSlot] = enabled
            }
            s.copy(
                project = s.project.copy(
                    visual = v.copy(
                        backgroundAccentEnabled = updatedEnabled,
                        backgroundAccentColors = v.normalizedAccentColors()
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun updateBackgroundSlotAccentColor(slotIndex: Int, colorArgb: Int) {
        val safeSlot = slotIndex.coerceIn(0, 3)
        val opaqueColor = (0xFF000000.toInt() or (colorArgb and 0x00FFFFFF))
        _uiState.update { s ->
            val v = s.project.visual
            val updatedEnabled = v.normalizedAccentEnabled().toMutableList().apply {
                this[safeSlot] = true
            }
            val updatedAccents = v.normalizedAccentColors().toMutableList().apply {
                this[safeSlot] = opaqueColor
            }
            s.copy(
                project = s.project.copy(
                    visual = v.copy(
                        backgroundAccentEnabled = updatedEnabled,
                        backgroundAccentColors = updatedAccents,
                        recentAccentColors = addRecentColor(v.recentAccentColors, opaqueColor)
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun selectBgAssignmentMode(mode: BackgroundAssignmentMode) {
        _uiState.update { s ->
            s.copy(
                project = s.project.copy(
                    visual = s.project.visual.copy(bgAssignmentMode = mode)
                )
            )
        }
        persistCurrentProject()
    }

    fun setBlockBackgroundOverride(blockId: String, slotIndex: Int?) {
        val normalizedSlot = slotIndex?.coerceIn(0, _uiState.value.project.visual.clampedBackgroundCount - 1)
        _uiState.update { s ->
            val updatedBlocks = s.project.blocks.map { block ->
                if (block.id == blockId) {
                    block.copy(backgroundSlotIndex = normalizedSlot)
                } else {
                    block
                }
            }
            s.copy(project = s.project.copy(blocks = updatedBlocks))
        }
        persistCurrentProject()
    }

    fun updateBgTransition(
        enabled: Boolean? = null,
        style: BackgroundTransitionStyle? = null,
        durationMs: Long? = null
    ) {
        _uiState.update { s ->
            val v = s.project.visual
            s.copy(
                project = s.project.copy(
                    visual = v.copy(
                        bgTransitionEnabled = enabled ?: v.bgTransitionEnabled,
                        bgTransitionStyle = style ?: v.bgTransitionStyle,
                        bgTransitionDurationMs = (durationMs ?: v.bgTransitionDurationMs).coerceIn(100L, 1200L)
                    )
                )
            )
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
            val v = s.project.visual
            val updatedRecent = if (colorArgb != null) addRecentColor(v.recentColors, colorArgb) else v.recentColors
            s.copy(
                project = s.project.copy(
                    visual = v.copy(
                        useCustomFrameColor = enabled,
                        customFrameColorArgb = colorArgb ?: v.customFrameColorArgb,
                        recentColors = updatedRecent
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

    // ==================== Phase 3: Particles & Visual Effects Engine ====================

    fun addParticleEffect(type: ParticleEffectType) {
        _uiState.update { state ->
            val newFx = createDefaultParticleEffect(type, state.project.totalDurationMs)
            state.copy(
                project = state.project.copy(
                    effects = state.project.effects.copy(
                        particleEffects = state.project.effects.particleEffects + newFx
                    )
                )
            )
        }
        persistCurrentProject()
        showMessage("Added ${type.displayName}")
    }

    fun toggleParticleEffect(id: String) {
        updateParticleEffect(id) { it.copy(enabled = !it.enabled) }
    }

    fun updateParticleEffect(id: String, transform: (ParticleEffectInstance) -> ParticleEffectInstance) {
        _uiState.update { state ->
            val updatedList = state.project.effects.particleEffects.map { fx ->
                if (fx.id == id) transform(fx) else fx
            }
            val recentUpdate = updatedList.firstOrNull { it.id == id }?.let {
                addRecentColor(addRecentColor(state.project.visual.recentColors, it.colorArgb), it.accentColorArgb)
            } ?: state.project.visual.recentColors
            state.copy(
                project = state.project.copy(
                    effects = state.project.effects.copy(particleEffects = updatedList),
                    visual = state.project.visual.copy(recentColors = recentUpdate)
                )
            )
        }
        persistCurrentProject()
    }

    fun removeParticleEffect(id: String) {
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    effects = state.project.effects.copy(
                        particleEffects = state.project.effects.particleEffects.filterNot { it.id == id }
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun resetParticleEffect(id: String) {
        _uiState.update { state ->
            val totalDur = state.project.totalDurationMs
            val updatedList = state.project.effects.particleEffects.map { fx ->
                if (fx.id == id) createDefaultParticleEffect(fx.type, totalDur).copy(id = fx.id) else fx
            }
            state.copy(
                project = state.project.copy(
                    effects = state.project.effects.copy(particleEffects = updatedList)
                )
            )
        }
        persistCurrentProject()
    }

    fun snapParticleEffectToSelectedBlock(id: String) {
        val block = _uiState.value.selectedBlock ?: return
        updateParticleEffect(id) {
            it.copy(
                useFullTimeline = false,
                startMs = block.startMs,
                durationMs = block.durationMs.coerceAtLeast(300L)
            )
        }
        showMessage("Synced effect to selected lyric block")
    }

    fun addVisualEffect(type: VisualEffectType) {
        _uiState.update { state ->
            val newFx = createDefaultVisualEffect(type, state.project.totalDurationMs)
            state.copy(
                project = state.project.copy(
                    effects = state.project.effects.copy(
                        visualEffects = state.project.effects.visualEffects + newFx
                    )
                )
            )
        }
        persistCurrentProject()
        showMessage("Added ${type.displayName}")
    }

    fun toggleVisualEffect(id: String) {
        updateVisualEffect(id) { it.copy(enabled = !it.enabled) }
    }

    fun updateVisualEffect(id: String, transform: (VisualEffectInstance) -> VisualEffectInstance) {
        _uiState.update { state ->
            val updatedList = state.project.effects.visualEffects.map { fx ->
                if (fx.id == id) transform(fx) else fx
            }
            val recentUpdate = updatedList.firstOrNull { it.id == id }?.let {
                addRecentColor(addRecentColor(state.project.visual.recentColors, it.colorArgb), it.accentColorArgb)
            } ?: state.project.visual.recentColors
            state.copy(
                project = state.project.copy(
                    effects = state.project.effects.copy(visualEffects = updatedList),
                    visual = state.project.visual.copy(recentColors = recentUpdate)
                )
            )
        }
        persistCurrentProject()
    }

    fun removeVisualEffect(id: String) {
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    effects = state.project.effects.copy(
                        visualEffects = state.project.effects.visualEffects.filterNot { it.id == id }
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun resetVisualEffect(id: String) {
        _uiState.update { state ->
            val totalDur = state.project.totalDurationMs
            val updatedList = state.project.effects.visualEffects.map { fx ->
                if (fx.id == id) createDefaultVisualEffect(fx.type, totalDur).copy(id = fx.id) else fx
            }
            state.copy(
                project = state.project.copy(
                    effects = state.project.effects.copy(visualEffects = updatedList)
                )
            )
        }
        persistCurrentProject()
    }

    fun snapVisualEffectToSelectedBlock(id: String) {
        val block = _uiState.value.selectedBlock ?: return
        updateVisualEffect(id) {
            it.copy(
                useFullTimeline = false,
                startMs = block.startMs,
                durationMs = block.durationMs.coerceAtLeast(300L)
            )
        }
        showMessage("Synced effect to selected lyric block")
    }

    fun updateAudioReactiveSettings(transform: (AudioReactiveSettings) -> AudioReactiveSettings) {
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    effects = state.project.effects.copy(
                        audioReactive = transform(state.project.effects.audioReactive)
                    )
                )
            )
        }
        persistCurrentProject()
    }

    fun triggerManualBeatPulse() {
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    effects = state.project.effects.copy(
                        audioReactive = state.project.effects.audioReactive.copy(
                            manualPulseTimestampMs = state.currentTimeMs
                        )
                    )
                )
            )
        }
    }

    fun disableAllEffects() {
        _uiState.update { state ->
            val fx = state.project.effects
            state.copy(
                project = state.project.copy(
                    effects = fx.copy(
                        particleEffects = fx.particleEffects.map { it.copy(enabled = false) },
                        visualEffects = fx.visualEffects.map { it.copy(enabled = false) }
                    )
                )
            )
        }
        persistCurrentProject()
        showMessage("All effects disabled")
    }

    fun clearAllEffects() {
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    effects = ProjectEffectsState(audioReactive = state.project.effects.audioReactive)
                )
            )
        }
        persistCurrentProject()
        showMessage("Cleared all particle & visual effects")
    }
}
