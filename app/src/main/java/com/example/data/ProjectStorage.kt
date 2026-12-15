package com.example.data

import android.content.Context
import com.example.model.AspectRatioPreset
import com.example.model.AudioTrackInfo
import com.example.model.BackgroundMode
import com.example.model.CornerOverlayStyle
import com.example.model.HighlightRenderMode
import com.example.model.LyricBlock
import com.example.model.LyricFont
import com.example.model.LyricProjectState
import com.example.model.TextAnimationStyle
import com.example.model.TypographyStyle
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
                })

                put("blocks", JSONArray().apply {
                    project.blocks.forEach { block ->
                        put(JSONObject().apply {
                            put("id", block.id)
                            put("text", block.text)
                            put("startMs", block.startMs)
                            put("endMs", block.endMs)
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
                })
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
                durationMs = audioObj?.optLong("durationMs", 16000L) ?: 16000L
            )

            val blocksArr = root.optJSONArray("blocks")
            val blocks = mutableListOf<LyricBlock>()
            if (blocksArr != null) {
                for (i in 0 until blocksArr.length()) {
                    val b = blocksArr.getJSONObject(i)
                    blocks += LyricBlock(
                        id = b.getString("id"),
                        text = b.getString("text"),
                        startMs = b.getLong("startMs"),
                        endMs = b.getLong("endMs")
                    )
                }
            }

            val tObj = root.optJSONObject("typography")
            val typography = if (tObj != null) {
                TypographyStyle(
                    primaryFont = runCatching { LyricFont.valueOf(tObj.getString("primaryFont")) }.getOrDefault(LyricFont.PLAYFAIR_DISPLAY),
                    highlightFont = runCatching { LyricFont.valueOf(tObj.getString("highlightFont")) }.getOrDefault(LyricFont.CINZEL),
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
                    animationStyle = runCatching { TextAnimationStyle.valueOf(tObj.getString("animationStyle")) }.getOrDefault(TextAnimationStyle.WORD_FADE_SMEAR)
                )
            } else TypographyStyle()

            val vObj = root.optJSONObject("visual")
            val visual = if (vObj != null) {
                VisualStyle(
                    presetId = vObj.optString("presetId", "velvet_maroon_cream"),
                    backgroundMode = runCatching { BackgroundMode.valueOf(vObj.getString("backgroundMode")) }.getOrDefault(BackgroundMode.ALTERNATING_DUO),
                    primaryBgArgb = vObj.optInt("primaryBgArgb", 0xFF260808.toInt()),
                    secondaryBgArgb = vObj.optInt("secondaryBgArgb", 0xFFF5EFE6.toInt()),
                    primaryTextArgb = vObj.optInt("primaryTextArgb", 0xFFF5EFE6.toInt()),
                    secondaryTextArgb = vObj.optInt("secondaryTextArgb", 0xFF260808.toInt()),
                    primaryAccentArgb = vObj.optInt("primaryAccentArgb", 0xFFF5EFE6.toInt()),
                    secondaryAccentArgb = vObj.optInt("secondaryAccentArgb", 0xFF260808.toInt()),
                    cornerOverlay = runCatching { CornerOverlayStyle.valueOf(vObj.getString("cornerOverlay")) }.getOrDefault(CornerOverlayStyle.MOVING_FLOWER_PETALS),
                    useCustomFrameColor = vObj.optBoolean("useCustomFrameColor", false),
                    customFrameColorArgb = vObj.optInt("customFrameColorArgb", 0xFFF5EFE6.toInt()),
                    rainyGlassEnabled = vObj.optBoolean("rainyGlassEnabled", true),
                    rainyGlassIntensity = vObj.optDouble("rainyGlassIntensity", 0.75).toFloat(),
                    safePaddingPercent = vObj.optDouble("safePaddingPercent", 0.11).toFloat()
                )
            } else VisualStyle()

            LyricProjectState(
                projectTitle = root.optString("projectTitle", "Rainy Velvet"),
                aspectRatio = aspectRatio,
                audio = audio,
                blocks = blocks,
                typography = typography,
                visual = visual
            )
        }.getOrNull()
    }
}
