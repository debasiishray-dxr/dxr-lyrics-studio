package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import com.example.model.KineticAnimationPreset
import com.example.model.KineticPresetCategory
import com.example.model.LyricProjectState
import com.example.model.LyricTextAlign
import kotlin.math.min

private class ThumbnailScratch {
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bgShaderCache = HashMap<Long, LinearGradient>(8)
    private val glowShaderCache = HashMap<Long, RadialGradient>(16)

    fun getBgShader(w: Float, h: Float, top: Int, bot: Int, catOrdinal: Int): LinearGradient {
        val key = (catOrdinal.toLong() shl 32) xor (w.toInt().toLong() shl 16) xor h.toInt().toLong()
        return bgShaderCache.getOrPut(key) {
            if (bgShaderCache.size > 24) bgShaderCache.clear()
            LinearGradient(0f, 0f, w, h, top, bot, Shader.TileMode.CLAMP)
        }
    }

    fun getGlowShader(w: Float, h: Float, glowColor: Int): RadialGradient {
        val key = (glowColor.toLong() shl 20) xor (w.toInt().toLong() shl 10) xor h.toInt().toLong()
        return glowShaderCache.getOrPut(key) {
            if (glowShaderCache.size > 32) glowShaderCache.clear()
            RadialGradient(w * 0.5f, h * 0.5f, w * 0.55f, glowColor, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
    }
}

private val threadLocalThumbnailScratch = ThreadLocal<ThumbnailScratch>()

private fun thumbnailScratch(): ThumbnailScratch {
    var s = threadLocalThumbnailScratch.get()
    if (s == null) {
        s = ThumbnailScratch()
        threadLocalThumbnailScratch.set(s)
    }
    return s
}

private const val THUMBNAIL_LOOP_MS = 2200L

/**
 * Renders a deterministic live thumbnail preview for a prebuilt kinetic preset by delegating
 * directly to the real [drawKineticLyricBlock] engine with zero duplicated animation math.
 */
fun drawKineticPresetThumbnail(
    canvas: Canvas,
    timestampMs: Long,
    preset: KineticAnimationPreset,
    baseProject: LyricProjectState,
    fontCache: LyricFontCache?
) {
    val w = canvas.width.toFloat()
    val h = canvas.height.toFloat()
    if (w <= 4f || h <= 4f) return

    val scratch = thumbnailScratch()

    // Subtle category-keyed studio backdrop so thumbnails stay crisp and legible
    val (bgTop, bgBottom, defaultAccent) = when (preset.category) {
        KineticPresetCategory.IMPACT -> Triple(0xFF22161C.toInt(), 0xFF141115.toInt(), 0xFFFF7A59.toInt())
        KineticPresetCategory.CINEMATIC -> Triple(0xFF181A24.toInt(), 0xFF101118.toInt(), 0xFFB8C7FF.toInt())
        KineticPresetCategory.DYNAMIC -> Triple(0xFF1D1624.toInt(), 0xFF121018.toInt(), 0xFFFF8EC7.toInt())
        KineticPresetCategory.GLITCH -> Triple(0xFF111C1E.toInt(), 0xFF0E1216.toInt(), 0xFF00F0FF.toInt())
        KineticPresetCategory.FLOW -> Triple(0xFF141D22.toInt(), 0xFF101419.toInt(), 0xFF6CE5B1.toInt())
        KineticPresetCategory.MUSIC_NEON -> Triple(0xFF1B1328.toInt(), 0xFF100E16.toInt(), 0xFFE84DFF.toInt())
    }
    val accentArgb = preset.glowColorArgb ?: defaultAccent

    scratch.bgPaint.shader = scratch.getBgShader(w, h, bgTop, bgBottom, preset.category.ordinal)
    canvas.drawRect(0f, 0f, w, h, scratch.bgPaint)
    scratch.bgPaint.shader = null

    val glowAlpha = if (preset.glowColorArgb != null) 0x3D else 0x22
    val glowColor = (glowAlpha shl 24) or (accentArgb and 0x00FFFFFF)
    scratch.glowPaint.shader = scratch.getGlowShader(w, h, glowColor)
    canvas.drawRect(0f, 0f, w, h, scratch.glowPaint)
    scratch.glowPaint.shader = null

    val baseTypo = baseProject.typography
    val previewKinetic = preset.buildPreviewConfig()
    val previewTypo = if (preset.glowColorArgb != null) {
        val gColor = preset.glowColorArgb
        val gIntensity = preset.glowIntensity ?: 0.72f
        baseTypo.copy(
            kinetic = previewKinetic,
            primaryGlowEnabled = true,
            primaryGlowColorArgb = gColor,
            primaryGlowIntensity = gIntensity,
            highlightGlowEnabled = true,
            highlightGlowColorArgb = gColor,
            highlightGlowIntensity = gIntensity
        )
    } else {
        baseTypo.copy(kinetic = previewKinetic)
    }

    val previewProject = baseProject.copy(typography = previewTypo)

    val primaryTypeface = fontCache?.getStyledTypeface(
        font = baseTypo.primaryFont,
        customFilePath = baseTypo.customPrimaryFontPath,
        weight = baseTypo.primaryFontWeight,
        italic = baseTypo.primaryItalic
    ) ?: Typeface.DEFAULT_BOLD

    val highlightTypeface = fontCache?.getStyledTypeface(
        font = baseTypo.highlightFont,
        customFilePath = baseTypo.customHighlightFontPath,
        weight = baseTypo.highlightWeight,
        italic = baseTypo.highlightItalic
    ) ?: primaryTypeface

    val padX = w * 0.08f
    val maxLineWidth = (w - padX * 2f).coerceAtLeast(16f)
    var fontSizePx = (min(w * 0.16f, h * 0.34f)).coerceIn(14f, 48f)

    val primaryPaint = scratch.primaryPaint.apply {
        reset()
        isAntiAlias = true
        typeface = primaryTypeface
        textSize = fontSizePx
        color = 0xFFF7F4F6.toInt()
        letterSpacing = baseTypo.letterSpacingEm.coerceIn(-0.02f, 0.12f)
        textAlign = Paint.Align.LEFT
    }
    val highlightPaint = scratch.highlightPaint.apply {
        reset()
        isAntiAlias = true
        typeface = highlightTypeface
        textSize = fontSizePx * 1.06f
        color = accentArgb
        letterSpacing = baseTypo.highlightLetterSpacingEm.coerceIn(-0.02f, 0.12f)
        textAlign = Paint.Align.LEFT
    }

    val sampleWords = listOf(
        StyledWord("Feel", false),
        StyledWord("The", false),
        StyledWord("Beat", true)
    )

    // Measure and auto-fit cleanly so no preset clips horizontally at resting scale
    fun measureSample(): MeasuredLine {
        val measured = ArrayList<MeasuredWord>(sampleWords.size)
        var total = 0f
        for (i in sampleWords.indices) {
            val sw = sampleWords[i]
            val p = if (sw.isHighlighted) highlightPaint else primaryPaint
            val wordW = p.measureText(sw.text)
            val spaceW = if (i < sampleWords.lastIndex) p.measureText(" ") else 0f
            measured.add(MeasuredWord(sw, wordW, spaceW))
            total += wordW + spaceW
        }
        return MeasuredLine(measured, total)
    }

    var line = measureSample()
    if (line.totalWidth > maxLineWidth && line.totalWidth > 1f) {
        val fitScale = (maxLineWidth / line.totalWidth).coerceIn(0.45f, 1f)
        fontSizePx *= fitScale
        primaryPaint.textSize = fontSizePx
        highlightPaint.textSize = fontSizePx * 1.06f
        line = measureSample()
    }

    val fm = primaryPaint.fontMetrics
    val lineHeight = (fm.descent - fm.ascent) * 1.15f
    val startTopY = (h - lineHeight) * 0.5f
    val baselineOffset = -fm.ascent

    val loopElapsed = (timestampMs % THUMBNAIL_LOOP_MS).coerceAtLeast(0L)
    val loopRemaining = (THUMBNAIL_LOOP_MS - loopElapsed).coerceAtLeast(0L)

    canvas.save()
    canvas.clipRect(0f, 0f, w, h)
    drawKineticLyricBlock(
        canvas = canvas,
        w = w,
        padX = padX,
        lines = listOf(line),
        startTopY = startTopY,
        lineHeight = lineHeight,
        baselineOffset = baselineOffset,
        elapsedMs = loopElapsed,
        remainingMs = loopRemaining,
        blockDurationMs = THUMBNAIL_LOOP_MS,
        timestampMs = timestampMs,
        primaryPaint = primaryPaint,
        highlightPaint = highlightPaint,
        fontSizePx = fontSizePx,
        projectState = previewProject,
        paletteAccentArgb = accentArgb,
        primaryAlign = LyricTextAlign.CENTER,
        bgAccentColorArgb = null
    )
    canvas.restore()
}
