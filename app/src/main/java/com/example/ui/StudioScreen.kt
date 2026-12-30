package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AspectRatioPreset
import com.example.model.InspectorTab
import com.example.ui.components.AudioInspectorTab
import com.example.ui.components.ColorsFramesInspectorTab
import com.example.ui.components.EffectsInspectorTab
import com.example.ui.components.ExportInspectorTab
import com.example.ui.components.FontsStyleInspectorTab
import com.example.ui.components.LyricsInspectorTab
import com.example.ui.components.PreviewStage
import com.example.ui.components.RatioInspectorTab
import com.example.ui.components.TimelineEditor
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioViewModel

@Composable
fun StudioScreen(
    viewModel: StudioViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importAudio(uri)
        }
    }

    var pendingFontForHighlight by remember { mutableStateOf(false) }
    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importCustomFont(uri, applyToHighlight = pendingFontForHighlight)
        }
    }

    val launchFontPicker: (Boolean) -> Unit = { forHighlight ->
        pendingFontForHighlight = forHighlight
        fontPickerLauncher.launch(
            arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-opentype", "application/octet-stream")
        )
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val launchAudioPicker: () -> Unit = {
        audioPickerLauncher.launch(
            arrayOf("audio/mpeg", "audio/wav", "audio/x-wav", "audio/mp4", "audio/m4a", "audio/*")
        )
    }

    val shareExportedVideo: (String) -> Unit = { uriString ->
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, Uri.parse(uriString))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share DXR Lyric Video"))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            StudioTopToolbar(
                activeRatio = uiState.project.aspectRatio,
                onSelectRatio = viewModel::selectAspectRatio,
                onOpenExportTab = { viewModel.selectTab(InspectorTab.EXPORT) }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            val isWideLayout = maxWidth >= 720.dp

            if (isWideLayout) {
                // Canonical two-pane studio layout on tablets / foldables
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight()
                    ) {
                        PreviewStage(
                            project = uiState.previewProject,
                            currentTimeMs = uiState.currentTimeMs,
                            isPlaying = uiState.isPlaying,
                            fontCache = viewModel.fontCache,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            modifier = Modifier.weight(1f)
                        )
                        TimelineEditor(
                            project = uiState.project,
                            currentTimeMs = uiState.currentTimeMs,
                            isPlaying = uiState.isPlaying,
                            selectedBlockId = uiState.selectedBlockId,
                            pxPerSec = uiState.timelinePxPerSec,
                            tapSyncActiveBlockId = uiState.tapSyncActiveBlockId,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onRewind = viewModel::rewindToStart,
                            onSeekTo = viewModel::seekTo,
                            onTapToSync = viewModel::onTapToSync,
                            onFinishTapSync = viewModel::finishTapSync,
                            onAddBlock = { viewModel.addLyricBlock() },
                            onSplitBlock = viewModel::splitBlockAtPlayhead,
                            onSelectBlock = { viewModel.selectBlock(it, seekToStart = true) },
                            onMoveBlock = viewModel::moveLyricBlock,
                            onResizeBlockStart = viewModel::resizeLyricBlockStart,
                            onResizeBlockEnd = viewModel::resizeLyricBlockEnd,
                            onCommitDrag = viewModel::commitTimelineDrag,
                            onZoomChange = viewModel::adjustZoom
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outline)
                    )

                    StudioInspectorPane(
                        uiState = uiState,
                        viewModel = viewModel,
                        onLaunchAudioPicker = launchAudioPicker,
                        onLaunchFontPicker = launchFontPicker,
                        onShareVideo = shareExportedVideo,
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // Mobile portrait studio layout: Preview (top) -> Timeline (middle) -> Tabbed Inspector (bottom)
                Column(modifier = Modifier.fillMaxSize()) {
                    PreviewStage(
                        project = uiState.previewProject,
                        currentTimeMs = uiState.currentTimeMs,
                        isPlaying = uiState.isPlaying,
                        fontCache = viewModel.fontCache,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        modifier = Modifier.weight(0.42f)
                    )

                    TimelineEditor(
                        project = uiState.project,
                        currentTimeMs = uiState.currentTimeMs,
                        isPlaying = uiState.isPlaying,
                        selectedBlockId = uiState.selectedBlockId,
                        pxPerSec = uiState.timelinePxPerSec,
                        tapSyncActiveBlockId = uiState.tapSyncActiveBlockId,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onRewind = viewModel::rewindToStart,
                        onSeekTo = viewModel::seekTo,
                        onTapToSync = viewModel::onTapToSync,
                        onFinishTapSync = viewModel::finishTapSync,
                        onAddBlock = { viewModel.addLyricBlock() },
                        onSplitBlock = viewModel::splitBlockAtPlayhead,
                        onSelectBlock = { viewModel.selectBlock(it, seekToStart = true) },
                        onMoveBlock = viewModel::moveLyricBlock,
                        onResizeBlockStart = viewModel::resizeLyricBlockStart,
                        onResizeBlockEnd = viewModel::resizeLyricBlockEnd,
                        onCommitDrag = viewModel::commitTimelineDrag,
                        onZoomChange = viewModel::adjustZoom
                    )

                    StudioInspectorPane(
                        uiState = uiState,
                        viewModel = viewModel,
                        onLaunchAudioPicker = launchAudioPicker,
                        onLaunchFontPicker = launchFontPicker,
                        onShareVideo = shareExportedVideo,
                        modifier = Modifier.weight(0.58f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioTopToolbar(
    activeRatio: AspectRatioPreset,
    onSelectRatio: (AspectRatioPreset) -> Unit,
    onOpenExportTab: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Brand Mark
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "DXR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Column {
                        Text(
                            text = "Lyric Studio",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Top Aspect Ratio Switcher Pill (1:1 | 4:3 | 9:16)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(999.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    AspectRatioPreset.entries.forEach { preset ->
                        val selected = preset == activeRatio
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else Color.Transparent
                                )
                                .clickable { onSelectRatio(preset) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("toolbar_ratio_${preset.shortLabel}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Quick Export Shortcut
                IconButton(
                    onClick = onOpenExportTab,
                    modifier = Modifier.testTag("toolbar_export_shortcut")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MovieCreation,
                        contentDescription = "Open Export tab",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun StudioInspectorPane(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onLaunchAudioPicker: () -> Unit,
    onLaunchFontPicker: (Boolean) -> Unit,
    onShareVideo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = InspectorTab.entries
    val selectedIndex = tabs.indexOf(uiState.activeTab).coerceAtLeast(0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScrollableTabRow(
            selectedTabIndex = selectedIndex,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 8.dp,
            divider = {
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
            }
        ) {
            tabs.forEach { tab ->
                val selected = tab == uiState.activeTab
                Tab(
                    selected = selected,
                    onClick = { viewModel.selectTab(tab) },
                    modifier = Modifier.testTag("inspector_tab_${tab.name.lowercase()}"),
                    text = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when (uiState.activeTab) {
                InspectorTab.RATIO -> RatioInspectorTab(
                    project = uiState.project,
                    onSelectRatio = viewModel::selectAspectRatio,
                    onUpdateSafePadding = viewModel::updateSafePadding
                )

                InspectorTab.AUDIO -> AudioInspectorTab(
                    project = uiState.project,
                    onImportAudioClick = onLaunchAudioPicker,
                    onRemoveAudio = viewModel::removeAudio
                )

                InspectorTab.LYRICS -> LyricsInspectorTab(
                    project = uiState.project,
                    selectedBlock = uiState.selectedBlock,
                    onSelectBlock = { viewModel.selectBlock(it, seekToStart = true) },
                    onAddBlock = { viewModel.addLyricBlock() },
                    onUpdateText = viewModel::updateLyricText,
                    onUpdateTiming = viewModel::updateLyricTiming,
                    onDeleteBlock = viewModel::deleteLyricBlock,
                    onBulkImport = viewModel::bulkImportLyrics,
                    onSetBlockBackground = viewModel::setBlockBackgroundOverride
                )

                InspectorTab.FONTS_STYLE -> FontsStyleInspectorTab(
                    project = uiState.project,
                    onSelectPrimaryFont = viewModel::selectPrimaryFont,
                    onSelectHighlightFont = viewModel::selectHighlightFont,
                    onImportFontClick = onLaunchFontPicker,
                    onSelectImportedFont = viewModel::selectImportedFont,
                    onRemoveImportedFont = viewModel::removeImportedFont,
                    onUpdateTypography = viewModel::updateTypography,
                    onUpdateAsteriskConfig = viewModel::updateAsteriskConfig,
                    onUpdateKineticConfig = viewModel::updateKineticConfig,
                    onSelectHighlightMode = viewModel::selectHighlightMode,
                    onHighlightTuningChange = viewModel::updateHighlightTuning,
                    onSelectAnimation = viewModel::selectAnimationStyle,
                    onFontSizeChange = viewModel::updateFontSizePercent,
                    onLetterSpacingChange = viewModel::updateLetterSpacingEm,
                    onCustomTextColor = viewModel::updateCustomTextColor,
                    onCustomHighlightColor = viewModel::updateCustomHighlightColor,
                    onStrokeChange = viewModel::updateStroke,
                    onShadowChange = viewModel::updateShadow,
                    fontCache = viewModel.fontCache,
                    activePreviewPresetId = uiState.previewPresetId,
                    onPreviewKineticPreset = viewModel::previewKineticPreset,
                    onApplyKineticPreset = viewModel::applyKineticPreset,
                    onClearPresetPreview = viewModel::clearPresetPreview,
                    isMainPlaying = uiState.isPlaying
                )

                InspectorTab.COLORS_FRAMES -> ColorsFramesInspectorTab(
                    project = uiState.project,
                    onApplyPreset = viewModel::applyColorPreset,
                    onSelectBackgroundMode = viewModel::selectBackgroundMode,
                    onUpdateBgColor = viewModel::updateBackgroundColor,
                    onSetActiveBackgroundCount = viewModel::setActiveBackgroundCount,
                    onUpdateBgSlotColor = viewModel::updateBackgroundSlotColor,
                    onUpdateBgSlotAccentEnabled = viewModel::updateBackgroundSlotAccentEnabled,
                    onUpdateBgSlotAccentColor = viewModel::updateBackgroundSlotAccentColor,
                    onSelectBgAssignmentMode = viewModel::selectBgAssignmentMode,
                    onUpdateBgTransition = viewModel::updateBgTransition,
                    onSelectCornerOverlay = viewModel::selectCornerOverlay,
                    onUpdateFrameColor = viewModel::updateCustomFrameColor,
                    onUpdateRainyGlass = viewModel::updateRainyGlass
                )

                InspectorTab.EFFECTS -> EffectsInspectorTab(
                    project = uiState.project,
                    hasSelectedBlock = uiState.selectedBlock != null,
                    onAddParticle = viewModel::addParticleEffect,
                    onToggleParticle = viewModel::toggleParticleEffect,
                    onUpdateParticle = viewModel::updateParticleEffect,
                    onSnapParticleToBlock = viewModel::snapParticleEffectToSelectedBlock,
                    onResetParticle = viewModel::resetParticleEffect,
                    onRemoveParticle = viewModel::removeParticleEffect,
                    onAddVisualFx = viewModel::addVisualEffect,
                    onToggleVisualFx = viewModel::toggleVisualEffect,
                    onUpdateVisualFx = viewModel::updateVisualEffect,
                    onSnapVisualFxToBlock = viewModel::snapVisualEffectToSelectedBlock,
                    onResetVisualFx = viewModel::resetVisualEffect,
                    onRemoveVisualFx = viewModel::removeVisualEffect,
                    onUpdateAudioSettings = viewModel::updateAudioReactiveSettings,
                    onTriggerBeatPulse = viewModel::triggerManualBeatPulse,
                    onDisableAll = viewModel::disableAllEffects,
                    onClearAll = viewModel::clearAllEffects,
                    isMainPlaying = uiState.isPlaying
                )

                InspectorTab.EXPORT -> ExportInspectorTab(
                    project = uiState.project,
                    exportState = uiState.exportState,
                    onUpdateTitle = viewModel::updateProjectTitle,
                    onStartExport = viewModel::startExport,
                    onCancelExport = viewModel::cancelExport,
                    onResetExport = viewModel::resetExportState,
                    onShareVideo = onShareVideo
                )
            }
        }
    }
}
