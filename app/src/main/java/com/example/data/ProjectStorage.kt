package com.example.data

import android.content.Context
import com.example.model.AspectRatioPreset
import com.example.model.AsteriskAnimationStyle
import com.example.model.AsteriskHighlightConfig
import com.example.model.AsteriskPlacement
import com.example.model.AsteriskSymbolStyle
import com.example.model.AudioReactiveSettings
import com.example.model.AudioReactivityBand
import com.example.model.AudioSyncMode
import com.example.model.AudioTrackInfo
import com.example.model.BackgroundAssignmentMode
import com.example.model.BackgroundMode
import com.example.model.BackgroundTransitionStyle
import com.example.model.ContinuousAnimationStyle
import com.example.model.CornerOverlayStyle
import com.example.model.DEFAULT_BACKGROUND_ACCENTS
import com.example.model.DEFAULT_BACKGROUND_SLOTS
import com.example.model.EffectDirection
import com.example.model.EffectLayerScope
import com.example.model.EntranceAnimationStyle
import com.example.model.ExitAnimationStyle
import com.example.model.HighlightRenderMode
import com.example.model.ImportedFontRecord
import com.example.model.KineticEasing
import com.example.model.KineticScope
import com.example.model.KineticTextConfig
import com.example.model.LyricBlock
import com.example.model.LyricFont
import com.example.model.LyricProjectState
import com.example.model.LyricTextAlign
import com.example.model.MotionDirection
import com.example.model.ParticleEffectInstance
import com.example.model.ParticleEffectType
import com.example.model.ProjectEffectsState
import com.example.model.TextAnimationStyle
import com.example.model.TextWeightOption
import com.example.model.TypographyStyle
import com.example.model.VisualEffectInstance
import com.example.model.VisualEffectType
import com.example.model.VisualStyle
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Lightweight local JSON persistence for the active DXR Lyric Studio project
 * so lyrics, timing, fonts, rainy glass, and color settings survive app restarts.
 */
class ProjectStorage(private val context: Context) {

    // Bump filename version to v2 so upgraded defaults (moving petals, rainy glass, 60fps blur) load cleanly
    private val projectFile: File
        get() = File(context.filesDir, "dxr_lyric_project_v2.json")

    fun save(project: LyricProjectState) {
        runCatching {
            val root = JSONObject().apply {
                put("projectTitle", project.projectTitle)
                put("aspectRatio", project.aspectRatio.name)

                put("audio", JSONObject().apply {
                    put("uriString", project.audio.uriString ?: JSONObject.NULL)
                    put("displayName", project.audio.displayName ?: JSONObject.NULL)
                    put("durationMs", project.audio.durationMs)
                    if (project.audio.waveformPeaks.isNotEmpty()) {
                        put("waveformPeaks", JSONArray().apply { project.audio.waveformPeaks.forEach { put(it.toDouble()) } })
                        put("bassPeaks", JSONArray().apply { project.audio.bassPeaks.forEach { put(it.toDouble()) } })
                        put("midPeaks", JSONArray().apply { project.audio.midPeaks.forEach { put(it.toDouble()) } })
                        put("treblePeaks", JSONArray().apply { project.audio.treblePeaks.forEach { put(it.toDouble()) } })
                        put("beatTimesMs", JSONArray().apply { project.audio.beatTimesMs.forEach { put(it) } })
                    }
                })

                put("blocks", JSONArray().apply {
                    project.blocks.forEach { block ->
                        put(JSONObject().apply {
                            put("id", block.id)
                            put("text", block.text)
                            put("startMs", block.startMs)
                            put("endMs", block.endMs)
                            put("backgroundSlotIndex", block.backgroundSlotIndex ?: JSONObject.NULL)
                        })
                    }
                })

                put("typography", JSONObject().apply {
                    val t = project.typography
                    put("primaryFont", t.primaryFont.name)
                    put("highlightFont", t.highlightFont.name)
                    put("highlightMode", t.highlightMode.name)
                    put("highlightScale", t.highlightScale.toDouble())
                    put("highlightFillAlpha", t.highlightFillAlpha.toDouble())
                    put("highlightStrokeWidthPercent", t.highlightStrokeWidthPercent.toDouble())
                    put("fontSizePercent", t.fontSizePercent.toDouble())
                    put("letterSpacingEm", t.letterSpacingEm.toDouble())
                    put("useCustomTextColor", t.useCustomTextColor)
                    put("customTextColorArgb", t.customTextColorArgb)
                    put("useCustomHighlightColor", t.useCustomHighlightColor)
                    put("customHighlightColorArgb", t.customHighlightColorArgb)
                    put("strokeWidthPercent", t.strokeWidthPercent.toDouble())
                    put("strokeColorArgb", t.strokeColorArgb)
                    put("shadowEnabled", t.shadowEnabled)
                    put("shadowIntensity", t.shadowIntensity.toDouble())
                    put("shadowColorArgb", t.shadowColorArgb)
                    put("animationStyle", t.animationStyle.name)
                    // Phase 2 Primary Pro
                    put("customPrimaryFontPath", t.customPrimaryFontPath ?: JSONObject.NULL)
                    put("customPrimaryFontName", t.customPrimaryFontName ?: JSONObject.NULL)
                    put("primaryFontWeight", t.primaryFontWeight.name)
                    put("primaryItalic", t.primaryItalic)
                    put("primaryLineSpacingMultiplier", t.primaryLineSpacingMultiplier.toDouble())
                    put("primaryTextAlign", t.primaryTextAlign.name)
                    put("primaryOffsetXPercent", t.primaryOffsetXPercent.toDouble())
                    put("primaryOffsetYPercent", t.primaryOffsetYPercent.toDouble())
                    put("primaryOpacity", t.primaryOpacity.toDouble())
                    put("primaryRotationDeg", t.primaryRotationDeg.toDouble())
                    put("primaryScale", t.primaryScale.toDouble())
                    put("primaryGlowEnabled", t.primaryGlowEnabled)
                    put("primaryGlowIntensity", t.primaryGlowIntensity.toDouble())
                    put("primaryGlowColorArgb", t.primaryGlowColorArgb)
                    // Phase 2 Highlight Pro
                    put("customHighlightFontPath", t.customHighlightFontPath ?: JSONObject.NULL)
                    put("customHighlightFontName", t.customHighlightFontName ?: JSONObject.NULL)
                    put("highlightWeight", t.highlightWeight.name)
                    put("highlightItalic", t.highlightItalic)
                    put("highlightLetterSpacingEm", t.highlightLetterSpacingEm.toDouble())
                    put("highlightUseCustomStrokeColor", t.highlightUseCustomStrokeColor)
                    put("highlightStrokeColorArgb", t.highlightStrokeColorArgb)
                    put("highlightShadowEnabled", t.highlightShadowEnabled)
                    put("highlightShadowIntensity", t.highlightShadowIntensity.toDouble())
                    put("highlightShadowColorArgb", t.highlightShadowColorArgb)
                    put("highlightGlowEnabled", t.highlightGlowEnabled)
                    put("highlightGlowIntensity", t.highlightGlowIntensity.toDouble())
                    put("highlightGlowColorArgb", t.highlightGlowColorArgb)
                    put("highlightOffsetYPercent", t.highlightOffsetYPercent.toDouble())
                    put("highlightAlign", t.highlightAlign.name)
                    // Phase 2 Asterisk Motif
                    val a = t.asteriskConfig
                    put("asteriskConfig", JSONObject().apply {
                        put("symbolStyle", a.symbolStyle.name)
                        put("placement", a.placement.name)
                        put("sizeScale", a.sizeScale.toDouble())
                        put("useCustomColor", a.useCustomColor)
                        put("colorArgb", a.colorArgb)
                        put("animationStyle", a.animationStyle.name)
                        put("glowEnabled", a.glowEnabled)
                        put("outlineEnabled", a.outlineEnabled)
                        put("shadowEnabled", a.shadowEnabled)
                    })
                    // Phase 2 Kinetic Engine
                    val k = t.kinetic
                    put("kinetic", JSONObject().apply {
                        put("enabled", k.enabled)
                        put("scope", k.scope.name)
                        put("entranceStyle", k.entranceStyle.name)
                        put("entranceDurationMs", k.entranceDurationMs)
                        put("entranceDelayMs", k.entranceDelayMs)
                        put("entranceDirection", k.entranceDirection.name)
                        put("entranceDistance", k.entranceDistance.toDouble())
                        put("entranceIntensity", k.entranceIntensity.toDouble())
                        put("entranceRotationDeg", k.entranceRotationDeg.toDouble())
                        put("entranceStartScale", k.entranceStartScale.toDouble())
                        put("entranceStartOpacity", k.entranceStartOpacity.toDouble())
                        put("entranceEasing", k.entranceEasing.name)
                        put("continuousStyle", k.continuousStyle.name)
                        put("continuousSpeed", k.continuousSpeed.toDouble())
                        put("continuousIntensity", k.continuousIntensity.toDouble())
                        put("continuousDistance", k.continuousDistance.toDouble())
                        put("continuousRotationDeg", k.continuousRotationDeg.toDouble())
                        put("continuousScaleAmp", k.continuousScaleAmp.toDouble())
                        put("exitStyle", k.exitStyle.name)
                        put("exitDurationMs", k.exitDurationMs)
                        put("exitDirection", k.exitDirection.name)
                        put("exitDistance", k.exitDistance.toDouble())
                        put("exitIntensity", k.exitIntensity.toDouble())
                        put("exitRotationDeg", k.exitRotationDeg.toDouble())
                        put("exitEndScale", k.exitEndScale.toDouble())
                        put("exitEndOpacity", k.exitEndOpacity.toDouble())
                        put("exitEasing", k.exitEasing.name)
                        put("staggerInterval", k.staggerInterval.toDouble())
                        put("activePresetId", k.activePresetId ?: JSONObject.NULL)
                    })
                })

                put("importedFonts", JSONArray().apply {
                    project.importedFonts.forEach { rec ->
                        put(JSONObject().apply {
                            put("id", rec.id)
                            put("displayName", rec.displayName)
                            put("filePath", rec.filePath)
                        })
                    }
                })

                put("visual", JSONObject().apply {
                    val v = project.visual
                    put("presetId", v.presetId)
                    put("backgroundMode", v.backgroundMode.name)
                    put("primaryBgArgb", v.primaryBgArgb)
                    put("secondaryBgArgb", v.secondaryBgArgb)
                    put("primaryTextArgb", v.primaryTextArgb)
                    put("secondaryTextArgb", v.secondaryTextArgb)
                    put("primaryAccentArgb", v.primaryAccentArgb)
                    put("secondaryAccentArgb", v.secondaryAccentArgb)
                    put("cornerOverlay", v.cornerOverlay.name)
                    put("useCustomFrameColor", v.useCustomFrameColor)
                    put("customFrameColorArgb", v.customFrameColorArgb)
                    put("rainyGlassEnabled", v.rainyGlassEnabled)
                    put("rainyGlassIntensity", v.rainyGlassIntensity.toDouble())
                    put("safePaddingPercent", v.safePaddingPercent.toDouble())
                    put("activeBackgroundCount", v.clampedBackgroundCount)
                    put("backgroundSlots", JSONArray().apply {
                        v.normalizedSlots().forEach { put(it) }
                    })
                    put("recentColors", JSONArray().apply {
                        v.recentColors.forEach { put(it) }
                    })
                    put("bgAssignmentMode", v.bgAssignmentMode.name)
                    put("bgTransitionEnabled", v.bgTransitionEnabled)
                    put("bgTransitionStyle", v.bgTransitionStyle.name)
                    put("bgTransitionDurationMs", v.bgTransitionDurationMs.coerceIn(100L, 1200L))
                    // Phase 2.5: Independent Per-Background Accent Colours
                    put("backgroundAccentEnabled", JSONArray().apply {
                        v.normalizedAccentEnabled().forEach { put(it) }
                    })
                    put("backgroundAccentColors", JSONArray().apply {
                        v.normalizedAccentColors().forEach { put(it) }
                    })
                    put("recentAccentColors", JSONArray().apply {
                        v.recentAccentColors.forEach { put(it) }
                    })
                })

                put("effects", serializeEffects(project.effects))
            }
            projectFile.writeText(root.toString())
        }
    }

    fun load(): LyricProjectState? {
        if (!projectFile.exists()) return null
        return runCatching {
            val root = JSONObject(projectFile.readText())
            val aspectRatio = runCatching {
                AspectRatioPreset.valueOf(root.getString("aspectRatio"))
            }.getOrDefault(AspectRatioPreset.SQUARE_1_1)

            val audioObj = root.optJSONObject("audio")
            val uriStr = audioObj?.optString("uriString")?.takeIf { it.isNotBlank() && it != "null" }
            val displayName = audioObj?.optString("displayName")?.takeIf { it.isNotBlank() && it != "null" }
            val audio = AudioTrackInfo(
                uriString = uriStr,
                displayName = displayName,
                durationMs = audioObj?.optLong("durationMs", 16000L) ?: 16000L,
                waveformPeaks = readFloatList(audioObj?.optJSONArray("waveformPeaks")),
                bassPeaks = readFloatList(audioObj?.optJSONArray("bassPeaks")),
                midPeaks = readFloatList(audioObj?.optJSONArray("midPeaks")),
                treblePeaks = readFloatList(audioObj?.optJSONArray("treblePeaks")),
                beatTimesMs = readLongList(audioObj?.optJSONArray("beatTimesMs"))
            )

            val blocksArr = root.optJSONArray("blocks")
            val blocks = mutableListOf<LyricBlock>()
            if (blocksArr != null) {
                for (i in 0 until blocksArr.length()) {
                    val b = blocksArr.getJSONObject(i)
                    val bgOverride = if (!b.has("backgroundSlotIndex") || b.isNull("backgroundSlotIndex")) {
                        null
                    } else {
                        b.optInt("backgroundSlotIndex").takeIf { it in 0..3 }
                    }
                    blocks += LyricBlock(
                        id = b.getString("id"),
                        text = b.getString("text"),
                        startMs = b.getLong("startMs"),
                        endMs = b.getLong("endMs"),
                        backgroundSlotIndex = bgOverride
                    )
                }
            }

            val tObj = root.optJSONObject("typography")
            val typography = if (tObj != null) {
                val aObj = tObj.optJSONObject("asteriskConfig")
                val asteriskCfg = if (aObj != null) {
                    AsteriskHighlightConfig(
                        symbolStyle = runCatching { AsteriskSymbolStyle.valueOf(aObj.optString("symbolStyle", AsteriskSymbolStyle.CLASSIC_STAR.name)) }.getOrDefault(AsteriskSymbolStyle.CLASSIC_STAR),
                        placement = runCatching { AsteriskPlacement.valueOf(aObj.optString("placement", AsteriskPlacement.FLANKING.name)) }.getOrDefault(AsteriskPlacement.FLANKING),
                        sizeScale = aObj.optDouble("sizeScale", 0.54).toFloat().coerceIn(0.25f, 1.2f),
                        useCustomColor = aObj.optBoolean("useCustomColor", false),
                        colorArgb = aObj.optInt("colorArgb", 0xFFD4AF37.toInt()),
                        animationStyle = runCatching { AsteriskAnimationStyle.valueOf(aObj.optString("animationStyle", AsteriskAnimationStyle.SPIN_PULSE.name)) }.getOrDefault(AsteriskAnimationStyle.SPIN_PULSE),
                        glowEnabled = aObj.optBoolean("glowEnabled", true),
                        outlineEnabled = aObj.optBoolean("outlineEnabled", false),
                        shadowEnabled = aObj.optBoolean("shadowEnabled", false)
                    )
                } else AsteriskHighlightConfig()

                val kObj = tObj.optJSONObject("kinetic")
                val kineticCfg = if (kObj != null) {
                    KineticTextConfig(
                        enabled = kObj.optBoolean("enabled", false),
                        scope = runCatching { KineticScope.valueOf(kObj.optString("scope", KineticScope.WORD.name)) }.getOrDefault(KineticScope.WORD),
                        entranceStyle = runCatching { EntranceAnimationStyle.valueOf(kObj.optString("entranceStyle", EntranceAnimationStyle.FADE_IN.name)) }.getOrDefault(EntranceAnimationStyle.FADE_IN),
                        entranceDurationMs = kObj.optLong("entranceDurationMs", 650L).coerceIn(150L, 2500L),
                        entranceDelayMs = kObj.optLong("entranceDelayMs", 0L).coerceIn(0L, 1200L),
                        entranceDirection = runCatching { MotionDirection.valueOf(kObj.optString("entranceDirection", MotionDirection.UP.name)) }.getOrDefault(MotionDirection.UP),
                        entranceDistance = kObj.optDouble("entranceDistance", 0.55).toFloat().coerceIn(0.1f, 2.0f),
                        entranceIntensity = kObj.optDouble("entranceIntensity", 0.85).toFloat().coerceIn(0.1f, 1.5f),
                        entranceRotationDeg = kObj.optDouble("entranceRotationDeg", 18.0).toFloat().coerceIn(-90f, 90f),
                        entranceStartScale = kObj.optDouble("entranceStartScale", 0.45).toFloat().coerceIn(0.1f, 2.5f),
                        entranceStartOpacity = kObj.optDouble("entranceStartOpacity", 0.0).toFloat().coerceIn(0f, 1f),
                        entranceEasing = runCatching { KineticEasing.valueOf(kObj.optString("entranceEasing", KineticEasing.EASE_OUT_CUBIC.name)) }.getOrDefault(KineticEasing.EASE_OUT_CUBIC),
                        continuousStyle = runCatching { ContinuousAnimationStyle.valueOf(kObj.optString("continuousStyle", ContinuousAnimationStyle.NONE.name)) }.getOrDefault(ContinuousAnimationStyle.NONE),
                        continuousSpeed = kObj.optDouble("continuousSpeed", 1.0).toFloat().coerceIn(0.2f, 3.0f),
                        continuousIntensity = kObj.optDouble("continuousIntensity", 0.55).toFloat().coerceIn(0.05f, 1.5f),
                        continuousDistance = kObj.optDouble("continuousDistance", 0.30).toFloat().coerceIn(0.05f, 1.5f),
                        continuousRotationDeg = kObj.optDouble("continuousRotationDeg", 6.0).toFloat().coerceIn(0f, 35f),
                        continuousScaleAmp = kObj.optDouble("continuousScaleAmp", 0.08).toFloat().coerceIn(0f, 0.4f),
                        exitStyle = runCatching { ExitAnimationStyle.valueOf(kObj.optString("exitStyle", ExitAnimationStyle.FADE_OUT.name)) }.getOrDefault(ExitAnimationStyle.FADE_OUT),
                        exitDurationMs = kObj.optLong("exitDurationMs", 450L).coerceIn(120L, 2000L),
                        exitDirection = runCatching { MotionDirection.valueOf(kObj.optString("exitDirection", MotionDirection.UP.name)) }.getOrDefault(MotionDirection.UP),
                        exitDistance = kObj.optDouble("exitDistance", 0.65).toFloat().coerceIn(0.1f, 2.0f),
                        exitIntensity = kObj.optDouble("exitIntensity", 0.85).toFloat().coerceIn(0.1f, 1.5f),
                        exitRotationDeg = kObj.optDouble("exitRotationDeg", 14.0).toFloat().coerceIn(-90f, 90f),
                        exitEndScale = kObj.optDouble("exitEndScale", 0.65).toFloat().coerceIn(0.1f, 2.5f),
                        exitEndOpacity = kObj.optDouble("exitEndOpacity", 0.0).toFloat().coerceIn(0f, 1f),
                        exitEasing = runCatching { KineticEasing.valueOf(kObj.optString("exitEasing", KineticEasing.EASE_IN_OUT.name)) }.getOrDefault(KineticEasing.EASE_IN_OUT),
                        staggerInterval = kObj.optDouble("staggerInterval", 0.58).toFloat().coerceIn(0f, 0.90f),
                        activePresetId = kObj.optString("activePresetId").takeIf { it.isNotBlank() && it != "null" }
                    )
                } else KineticTextConfig()

                TypographyStyle(
                    primaryFont = resolveLyricFontWithLegacyMigration(
                        raw = tObj.optString("primaryFont"),
                        fallback = LyricFont.PLAYFAIR_DISPLAY
                    ),
                    highlightFont = resolveLyricFontWithLegacyMigration(
                        raw = tObj.optString("highlightFont"),
                        fallback = LyricFont.CINZEL
                    ),
                    highlightMode = runCatching { HighlightRenderMode.valueOf(tObj.getString("highlightMode")) }.getOrDefault(HighlightRenderMode.OUTLINED_DISPLAY),
                    highlightScale = tObj.optDouble("highlightScale", 1.48).toFloat(),
                    highlightFillAlpha = tObj.optDouble("highlightFillAlpha", 0.22).toFloat(),
                    highlightStrokeWidthPercent = tObj.optDouble("highlightStrokeWidthPercent", 0.036).toFloat(),
                    fontSizePercent = tObj.optDouble("fontSizePercent", 0.078).toFloat(),
                    letterSpacingEm = tObj.optDouble("letterSpacingEm", 0.015).toFloat(),
                    useCustomTextColor = tObj.optBoolean("useCustomTextColor", false),
                    customTextColorArgb = tObj.optInt("customTextColorArgb", 0xFFF5EFE6.toInt()),
                    useCustomHighlightColor = tObj.optBoolean("useCustomHighlightColor", false),
                    customHighlightColorArgb = tObj.optInt("customHighlightColorArgb", 0xFFF5EFE6.toInt()),
                    strokeWidthPercent = tObj.optDouble("strokeWidthPercent", 0.0).toFloat(),
                    strokeColorArgb = tObj.optInt("strokeColorArgb", 0xFF0A0A0A.toInt()),
                    shadowEnabled = tObj.optBoolean("shadowEnabled", false),
                    shadowIntensity = tObj.optDouble("shadowIntensity", 0.35).toFloat(),
                    shadowColorArgb = tObj.optInt("shadowColorArgb", 0x99000000.toInt()),
                    animationStyle = runCatching { TextAnimationStyle.valueOf(tObj.getString("animationStyle")) }.getOrDefault(TextAnimationStyle.WORD_FADE_SMEAR),
                    customPrimaryFontPath = tObj.optString("customPrimaryFontPath").takeIf { it.isNotBlank() && it != "null" },
                    customPrimaryFontName = tObj.optString("customPrimaryFontName").takeIf { it.isNotBlank() && it != "null" },
                    primaryFontWeight = runCatching { TextWeightOption.valueOf(tObj.optString("primaryFontWeight", TextWeightOption.REGULAR.name)) }.getOrDefault(TextWeightOption.REGULAR),
                    primaryItalic = tObj.optBoolean("primaryItalic", false),
                    primaryLineSpacingMultiplier = tObj.optDouble("primaryLineSpacingMultiplier", 1.32).toFloat().coerceIn(0.9f, 2.2f),
                    primaryTextAlign = runCatching { LyricTextAlign.valueOf(tObj.optString("primaryTextAlign", LyricTextAlign.CENTER.name)) }.getOrDefault(LyricTextAlign.CENTER),
                    primaryOffsetXPercent = tObj.optDouble("primaryOffsetXPercent", 0.0).toFloat().coerceIn(-0.45f, 0.45f),
                    primaryOffsetYPercent = tObj.optDouble("primaryOffsetYPercent", 0.0).toFloat().coerceIn(-0.45f, 0.45f),
                    primaryOpacity = tObj.optDouble("primaryOpacity", 1.0).toFloat().coerceIn(0.05f, 1f),
                    primaryRotationDeg = tObj.optDouble("primaryRotationDeg", 0.0).toFloat().coerceIn(-45f, 45f),
                    primaryScale = tObj.optDouble("primaryScale", 1.0).toFloat().coerceIn(0.5f, 2.0f),
                    primaryGlowEnabled = tObj.optBoolean("primaryGlowEnabled", false),
                    primaryGlowIntensity = tObj.optDouble("primaryGlowIntensity", 0.45).toFloat().coerceIn(0f, 1f),
                    primaryGlowColorArgb = tObj.optInt("primaryGlowColorArgb", 0xFFFFD166.toInt()),
                    customHighlightFontPath = tObj.optString("customHighlightFontPath").takeIf { it.isNotBlank() && it != "null" },
                    customHighlightFontName = tObj.optString("customHighlightFontName").takeIf { it.isNotBlank() && it != "null" },
                    highlightWeight = runCatching { TextWeightOption.valueOf(tObj.optString("highlightWeight", TextWeightOption.BOLD.name)) }.getOrDefault(TextWeightOption.BOLD),
                    highlightItalic = tObj.optBoolean("highlightItalic", false),
                    highlightLetterSpacingEm = tObj.optDouble("highlightLetterSpacingEm", 0.02).toFloat().coerceIn(-0.05f, 0.30f),
                    highlightUseCustomStrokeColor = tObj.optBoolean("highlightUseCustomStrokeColor", false),
                    highlightStrokeColorArgb = tObj.optInt("highlightStrokeColorArgb", 0xFFF5EFE6.toInt()),
                    highlightShadowEnabled = tObj.optBoolean("highlightShadowEnabled", false),
                    highlightShadowIntensity = tObj.optDouble("highlightShadowIntensity", 0.45).toFloat().coerceIn(0f, 1f),
                    highlightShadowColorArgb = tObj.optInt("highlightShadowColorArgb", 0x99000000.toInt()),
                    highlightGlowEnabled = tObj.optBoolean("highlightGlowEnabled", false),
                    highlightGlowIntensity = tObj.optDouble("highlightGlowIntensity", 0.55).toFloat().coerceIn(0f, 1f),
                    highlightGlowColorArgb = tObj.optInt("highlightGlowColorArgb", 0xFFFFD166.toInt()),
                    highlightOffsetYPercent = tObj.optDouble("highlightOffsetYPercent", 0.0).toFloat().coerceIn(-0.12f, 0.12f),
                    highlightAlign = runCatching { LyricTextAlign.valueOf(tObj.optString("highlightAlign", LyricTextAlign.CENTER.name)) }.getOrDefault(LyricTextAlign.CENTER),
                    asteriskConfig = asteriskCfg,
                    kinetic = kineticCfg
                )
            } else TypographyStyle()

            val importedFontsArr = root.optJSONArray("importedFonts")
            val importedFonts = buildList {
                if (importedFontsArr != null) {
                    for (i in 0 until importedFontsArr.length()) {
                        val f = importedFontsArr.optJSONObject(i) ?: continue
                        val path = f.optString("filePath")
                        if (path.isNotBlank() && File(path).exists()) {
                            add(
                                ImportedFontRecord(
                                    id = f.optString("id", path),
                                    displayName = f.optString("displayName", File(path).nameWithoutExtension),
                                    filePath = path
                                )
                            )
                        }
                    }
                }
            }

            val vObj = root.optJSONObject("visual")
            val visual = if (vObj != null) {
                val loadedPrimaryBg = vObj.optInt("primaryBgArgb", 0xFF260808.toInt())
                val loadedSecondaryBg = vObj.optInt("secondaryBgArgb", 0xFFF5EFE6.toInt())
                val slotsArr = vObj.optJSONArray("backgroundSlots")
                val loadedSlots = if (slotsArr != null && slotsArr.length() > 0) {
                    List(4) { idx ->
                        when {
                            idx < slotsArr.length() -> slotsArr.optInt(idx, DEFAULT_BACKGROUND_SLOTS[idx])
                            idx == 0 -> loadedPrimaryBg
                            idx == 1 -> loadedSecondaryBg
                            else -> DEFAULT_BACKGROUND_SLOTS[idx]
                        }
                    }
                } else {
                    // Backward compatibility: preserve original 2-background colors in slots 1 & 2
                    listOf(
                        loadedPrimaryBg,
                        loadedSecondaryBg,
                        DEFAULT_BACKGROUND_SLOTS[2],
                        DEFAULT_BACKGROUND_SLOTS[3]
                    )
                }

                val recentArr = vObj.optJSONArray("recentColors")
                val loadedRecent = buildList {
                    if (recentArr != null) {
                        for (i in 0 until recentArr.length().coerceAtMost(12)) {
                            add(recentArr.optInt(i))
                        }
                    }
                }

                val accentEnabledArr = vObj.optJSONArray("backgroundAccentEnabled")
                val loadedAccentEnabled = List(4) { idx ->
                    if (accentEnabledArr != null && idx < accentEnabledArr.length()) {
                        accentEnabledArr.optBoolean(idx, false)
                    } else false
                }
                val accentColorsArr = vObj.optJSONArray("backgroundAccentColors")
                val loadedAccentColors = List(4) { idx ->
                    if (accentColorsArr != null && idx < accentColorsArr.length()) {
                        accentColorsArr.optInt(idx, DEFAULT_BACKGROUND_ACCENTS[idx])
                    } else DEFAULT_BACKGROUND_ACCENTS[idx]
                }
                val recentAccentsArr = vObj.optJSONArray("recentAccentColors")
                val loadedRecentAccents = buildList {
                    if (recentAccentsArr != null) {
                        for (i in 0 until recentAccentsArr.length().coerceAtMost(12)) {
                            add(recentAccentsArr.optInt(i))
                        }
                    }
                }

                VisualStyle(
                    presetId = vObj.optString("presetId", "velvet_maroon_cream"),
                    backgroundMode = runCatching { BackgroundMode.valueOf(vObj.getString("backgroundMode")) }.getOrDefault(BackgroundMode.ALTERNATING_DUO),
                    primaryBgArgb = loadedPrimaryBg,
                    secondaryBgArgb = loadedSecondaryBg,
                    primaryTextArgb = vObj.optInt("primaryTextArgb", 0xFFF5EFE6.toInt()),
                    secondaryTextArgb = vObj.optInt("secondaryTextArgb", 0xFF260808.toInt()),
                    primaryAccentArgb = vObj.optInt("primaryAccentArgb", 0xFFF5EFE6.toInt()),
                    secondaryAccentArgb = vObj.optInt("secondaryAccentArgb", 0xFF260808.toInt()),
                    cornerOverlay = runCatching { CornerOverlayStyle.valueOf(vObj.getString("cornerOverlay")) }.getOrDefault(CornerOverlayStyle.MOVING_FLOWER_PETALS),
                    useCustomFrameColor = vObj.optBoolean("useCustomFrameColor", false),
                    customFrameColorArgb = vObj.optInt("customFrameColorArgb", 0xFFF5EFE6.toInt()),
                    rainyGlassEnabled = vObj.optBoolean("rainyGlassEnabled", true),
                    rainyGlassIntensity = vObj.optDouble("rainyGlassIntensity", 0.75).toFloat(),
                    safePaddingPercent = vObj.optDouble("safePaddingPercent", 0.11).toFloat(),
                    activeBackgroundCount = vObj.optInt("activeBackgroundCount", 2).coerceIn(2, 4),
                    backgroundSlots = loadedSlots,
                    recentColors = loadedRecent,
                    bgAssignmentMode = runCatching {
                        BackgroundAssignmentMode.valueOf(vObj.optString("bgAssignmentMode", BackgroundAssignmentMode.AUTO_ROTATION.name))
                    }.getOrDefault(BackgroundAssignmentMode.AUTO_ROTATION),
                    bgTransitionEnabled = vObj.optBoolean("bgTransitionEnabled", false),
                    bgTransitionStyle = runCatching {
                        BackgroundTransitionStyle.valueOf(vObj.optString("bgTransitionStyle", BackgroundTransitionStyle.FADE.name))
                    }.getOrDefault(BackgroundTransitionStyle.FADE),
                    bgTransitionDurationMs = vObj.optLong("bgTransitionDurationMs", 350L).coerceIn(100L, 1200L),
                    backgroundAccentEnabled = loadedAccentEnabled,
                    backgroundAccentColors = loadedAccentColors,
                    recentAccentColors = loadedRecentAccents
                )
            } else VisualStyle()

            val effects = parseEffects(root.optJSONObject("effects"))

            LyricProjectState(
                projectTitle = root.optString("projectTitle", "Rainy Velvet"),
                aspectRatio = aspectRatio,
                audio = audio,
                blocks = blocks,
                typography = typography,
                visual = visual,
                importedFonts = importedFonts,
                effects = effects
            )
        }.getOrNull()
    }

    private fun readFloatList(arr: JSONArray?): List<Float> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                add(arr.optDouble(i, 0.0).toFloat().coerceIn(0f, 1f))
            }
        }
    }

    private fun readLongList(arr: JSONArray?): List<Long> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                add(arr.optLong(i, 0L).coerceAtLeast(0L))
            }
        }
    }

    private fun serializeEffects(effects: ProjectEffectsState): JSONObject = JSONObject().apply {
        put("audioReactive", JSONObject().apply {
            val ar = effects.audioReactive
            put("syncMode", ar.syncMode.name)
            put("manualBpm", ar.manualBpm.toDouble())
            put("manualBeatOffsetMs", ar.manualBeatOffsetMs)
            put("globalSensitivity", ar.globalSensitivity.toDouble())
        })
        put("particleEffects", JSONArray().apply {
            effects.particleEffects.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("type", p.type.name)
                    put("enabled", p.enabled)
                    put("intensity", p.intensity.toDouble())
                    put("opacity", p.opacity.toDouble())
                    put("particleCount", p.particleCount)
                    put("density", p.density.toDouble())
                    put("sizeScale", p.sizeScale.toDouble())
                    put("speed", p.speed.toDouble())
                    put("direction", p.direction.name)
                    put("spread", p.spread.toDouble())
                    put("colorArgb", p.colorArgb)
                    put("accentColorArgb", p.accentColorArgb)
                    put("glowStrength", p.glowStrength.toDouble())
                    put("randomness", p.randomness.toDouble())
                    put("seed", p.seed)
                    put("useFullTimeline", p.useFullTimeline)
                    put("startMs", p.startMs)
                    put("durationMs", p.durationMs)
                    put("layer", p.layer.name)
                    put("audioReactive", p.audioReactive)
                    put("audioSensitivity", p.audioSensitivity.toDouble())
                    put("audioBand", p.audioBand.name)
                })
            }
        })
        put("visualEffects", JSONArray().apply {
            effects.visualEffects.forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id)
                    put("type", v.type.name)
                    put("enabled", v.enabled)
                    put("intensity", v.intensity.toDouble())
                    put("opacity", v.opacity.toDouble())
                    put("speed", v.speed.toDouble())
                    put("direction", v.direction.name)
                    put("spread", v.spread.toDouble())
                    put("colorArgb", v.colorArgb)
                    put("accentColorArgb", v.accentColorArgb)
                    put("glowStrength", v.glowStrength.toDouble())
                    put("randomness", v.randomness.toDouble())
                    put("seed", v.seed)
                    put("useFullTimeline", v.useFullTimeline)
                    put("startMs", v.startMs)
                    put("durationMs", v.durationMs)
                    put("layer", v.layer.name)
                    put("audioReactive", v.audioReactive)
                    put("audioSensitivity", v.audioSensitivity.toDouble())
                    put("audioBand", v.audioBand.name)
                })
            }
        })
    }

    private fun parseEffects(obj: JSONObject?): ProjectEffectsState {
        if (obj == null) return ProjectEffectsState()
        val arObj = obj.optJSONObject("audioReactive")
        val audioReactive = if (arObj != null) {
            AudioReactiveSettings(
                syncMode = runCatching { AudioSyncMode.valueOf(arObj.optString("syncMode")) }.getOrDefault(AudioSyncMode.AUTO_AUDIO),
                manualBpm = arObj.optDouble("manualBpm", 120.0).toFloat().coerceIn(40f, 220f),
                manualBeatOffsetMs = arObj.optLong("manualBeatOffsetMs", 0L),
                globalSensitivity = arObj.optDouble("globalSensitivity", 1.0).toFloat().coerceIn(0.2f, 2.0f)
            )
        } else AudioReactiveSettings()

        val pArr = obj.optJSONArray("particleEffects")
        val particles = buildList {
            if (pArr != null) {
                for (i in 0 until pArr.length()) {
                    val o = pArr.optJSONObject(i) ?: continue
                    val type = runCatching { ParticleEffectType.valueOf(o.getString("type")) }.getOrNull() ?: continue
                    add(
                        ParticleEffectInstance(
                            id = o.optString("id", "pfx_$i"),
                            type = type,
                            enabled = o.optBoolean("enabled", true),
                            intensity = o.optDouble("intensity", 0.7).toFloat().coerceIn(0f, 1f),
                            opacity = o.optDouble("opacity", 0.85).toFloat().coerceIn(0f, 1f),
                            particleCount = o.optInt("particleCount", type.defaultCount).coerceIn(4, 200),
                            density = o.optDouble("density", 1.0).toFloat().coerceIn(0.2f, 2.0f),
                            sizeScale = o.optDouble("sizeScale", type.defaultSize.toDouble()).toFloat().coerceIn(0.25f, 3.0f),
                            speed = o.optDouble("speed", type.defaultSpeed.toDouble()).toFloat().coerceIn(0.05f, 3.5f),
                            direction = runCatching { EffectDirection.valueOf(o.optString("direction")) }.getOrDefault(type.defaultDirection),
                            spread = o.optDouble("spread", type.defaultSpread.toDouble()).toFloat().coerceIn(0.1f, 1f),
                            colorArgb = o.optInt("colorArgb", type.defaultColorArgb),
                            accentColorArgb = o.optInt("accentColorArgb", type.defaultAccentArgb),
                            glowStrength = o.optDouble("glowStrength", type.defaultGlow.toDouble()).toFloat().coerceIn(0f, 1f),
                            randomness = o.optDouble("randomness", 0.6).toFloat().coerceIn(0f, 1f),
                            seed = o.optInt("seed", (type.ordinal + 1) * 1013),
                            useFullTimeline = o.optBoolean("useFullTimeline", true),
                            startMs = o.optLong("startMs", 0L).coerceAtLeast(0L),
                            durationMs = o.optLong("durationMs", 16000L).coerceAtLeast(200L),
                            layer = runCatching { EffectLayerScope.valueOf(o.optString("layer")) }.getOrDefault(EffectLayerScope.BACKGROUND_ONLY),
                            audioReactive = o.optBoolean("audioReactive", type.isMusicReactiveByDefault),
                            audioSensitivity = o.optDouble("audioSensitivity", 0.85).toFloat().coerceIn(0.1f, 2.0f),
                            audioBand = runCatching { AudioReactivityBand.valueOf(o.optString("audioBand")) }.getOrDefault(AudioReactivityBand.FULL)
                        )
                    )
                }
            }
        }

        val vArr = obj.optJSONArray("visualEffects")
        val visuals = buildList {
            if (vArr != null) {
                for (i in 0 until vArr.length()) {
                    val o = vArr.optJSONObject(i) ?: continue
                    val type = runCatching { VisualEffectType.valueOf(o.getString("type")) }.getOrNull() ?: continue
                    add(
                        VisualEffectInstance(
                            id = o.optString("id", "vfx_$i"),
                            type = type,
                            enabled = o.optBoolean("enabled", true),
                            intensity = o.optDouble("intensity", type.defaultIntensity.toDouble()).toFloat().coerceIn(0f, 1f),
                            opacity = o.optDouble("opacity", 0.85).toFloat().coerceIn(0f, 1f),
                            speed = o.optDouble("speed", type.defaultSpeed.toDouble()).toFloat().coerceIn(0.05f, 3.5f),
                            direction = runCatching { EffectDirection.valueOf(o.optString("direction")) }.getOrDefault(type.defaultDirection),
                            spread = o.optDouble("spread", 0.7).toFloat().coerceIn(0.1f, 1f),
                            colorArgb = o.optInt("colorArgb", type.defaultColorArgb),
                            accentColorArgb = o.optInt("accentColorArgb", type.defaultAccentArgb),
                            glowStrength = o.optDouble("glowStrength", type.defaultGlow.toDouble()).toFloat().coerceIn(0f, 1f),
                            randomness = o.optDouble("randomness", 0.5).toFloat().coerceIn(0f, 1f),
                            seed = o.optInt("seed", (type.ordinal + 1) * 2027),
                            useFullTimeline = o.optBoolean("useFullTimeline", true),
                            startMs = o.optLong("startMs", 0L).coerceAtLeast(0L),
                            durationMs = o.optLong("durationMs", 16000L).coerceAtLeast(200L),
                            layer = runCatching { EffectLayerScope.valueOf(o.optString("layer")) }.getOrDefault(EffectLayerScope.FULL_FRAME),
                            audioReactive = o.optBoolean("audioReactive", false),
                            audioSensitivity = o.optDouble("audioSensitivity", 0.75).toFloat().coerceIn(0.1f, 2.0f),
                            audioBand = runCatching { AudioReactivityBand.valueOf(o.optString("audioBand")) }.getOrDefault(AudioReactivityBand.BASS)
                        )
                    )
                }
            }
        }

        return ProjectEffectsState(
            particleEffects = particles,
            visualEffects = visuals,
            audioReactive = audioReactive
        )
    }

    private fun resolveLyricFontWithLegacyMigration(raw: String, fallback: LyricFont): LyricFont {
        if (raw.isBlank()) return fallback
        runCatching { LyricFont.valueOf(raw) }.getOrNull()?.let { return it }
        return LEGACY_BENGALI_FONT_MIGRATIONS[raw] ?: fallback
    }

    companion object {
        private val LEGACY_BENGALI_FONT_MIGRATIONS: Map<String, LyricFont> = mapOf(
            "NOTO_SANS_BENGALI" to LyricFont.FN_MAHIN_SAMEYA_REGULAR,
            "NOTO_SERIF_BENGALI" to LyricFont.FN_SABINA_SHOROLIPI_REGULAR,
            "HIND_SILIGURI" to LyricFont.FN_MAHIN_JATIYO_BANGLA_REGULAR,
            "ANEK_BANGLA" to LyricFont.FN_MAHIN_JATIYO_BANGLA_CONDENSED_REGULAR,
            "BALOO_DA_2" to LyricFont.BAN_MAHFUZ_MARUF_REGULAR,
            "ATMA" to LyricFont.FN_ARAFAT_NOAKHALI_REGULAR,
            "GALADA" to LyricFont.FN_AHASAN_NILANJONA_ITALIC,
            "TIRO_BANGLA" to LyricFont.FN_AHASAN_NILANJONA_REGULAR,
            "MINA" to LyricFont.FN_MAHIN_SAMEYA_ITALIC
        )
    }
}

