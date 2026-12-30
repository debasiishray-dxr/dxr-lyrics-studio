package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.example.model.AsteriskAnimationStyle
import com.example.model.AsteriskHighlightConfig
import com.example.model.AsteriskPlacement
import com.example.model.AsteriskSymbolStyle
import com.example.model.ContinuousAnimationStyle
import com.example.model.EntranceAnimationStyle
import com.example.model.ExitAnimationStyle
import com.example.model.HighlightRenderMode
import com.example.model.KineticEasing
import com.example.model.KineticScope
import com.example.model.KineticTextConfig
import com.example.model.LyricProjectState
import com.example.model.LyricTextAlign
import com.example.model.containsComplexIndicScript
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Reusable zero-allocation scratch state for 60fps kinetic text and decorative asterisk rendering.
 */
private class KineticScratch {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val motifPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val motifStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val path = Path()
}

private val threadLocalKineticScratch = ThreadLocal<KineticScratch>()
private val BLUR_GHOST_OFFSETS = floatArrayOf(-1f, -0.5f, 0.5f, 1f)
private val BLUR_GHOST_ALPHAS = floatArrayOf(0.14f, 0.24f, 0.24f, 0.14f)

private fun kineticScratch(): KineticScratch {
    var s = threadLocalKineticScratch.get()
    if (s == null) {
        s = KineticScratch()
        threadLocalKineticScratch.set(s)
    }
    return s
}

private data class KineticTransform(
    var dx: Float = 0f,
    var dy: Float = 0f,
    var scaleX: Float = 1f,
    var scaleY: Float = 1f,
    var rotationDeg: Float = 0f,
    var alpha: Float = 1f,
    var blurSpreadPx: Float = 0f,
    var glitchShiftPx: Float = 0f,
    var flashIntensity: Float = 0f,
    var visible: Boolean = true
)

private val threadLocalTransform = ThreadLocal<KineticTransform>()

private fun reusableTransform(): KineticTransform {
    var t = threadLocalTransform.get()
    if (t == null) {
        t = KineticTransform()
        threadLocalTransform.set(t)
    }
    t.dx = 0f
    t.dy = 0f
    t.scaleX = 1f
    t.scaleY = 1f
    t.rotationDeg = 0f
    t.alpha = 1f
    t.blurSpreadPx = 0f
    t.glitchShiftPx = 0f
    t.flashIntensity = 0f
    t.visible = true
    return t
}

internal fun computeLineStartX(
    w: Float,
    padX: Float,
    lineWidth: Float,
    align: LyricTextAlign
): Float {
    return when (align) {
        LyricTextAlign.LEFT -> padX
        LyricTextAlign.CENTER -> (w - lineWidth) * 0.5f
        LyricTextAlign.RIGHT -> w - padX - lineWidth
    }
}

/**
 * Deterministic Kinetic Typography Engine supporting independent Entrance (12 styles),
 * Continuous (9 styles), and Exit (8 styles) across Line, Word, or Character scope,
 * identically in live Compose preview and 60fps MediaCodec MP4 export.
 */
internal fun drawKineticLyricBlock(
    canvas: Canvas,
    w: Float,
    padX: Float,
    lines: List<MeasuredLine>,
    startTopY: Float,
    lineHeight: Float,
    baselineOffset: Float,
    elapsedMs: Long,
    remainingMs: Long,
    blockDurationMs: Long,
    timestampMs: Long,
    primaryPaint: Paint,
    highlightPaint: Paint,
    fontSizePx: Float,
    projectState: LyricProjectState,
    paletteAccentArgb: Int,
    primaryAlign: LyricTextAlign,
    bgAccentColorArgb: Int? = null
) {
    val typo = projectState.typography
    val k = typo.kinetic
    val totalWords = lines.sumOf { it.words.size }.coerceAtLeast(1)
    val totalChars = lines.sumOf { line -> line.words.sumOf { it.word.text.length } }.coerceAtLeast(1)

    val effectiveScope = when {
        k.entranceStyle == EntranceAnimationStyle.CHAR_REVEAL ||
            k.exitStyle == ExitAnimationStyle.CHAR_DISPERSION ||
            k.continuousStyle == ContinuousAnimationStyle.CHAR_OSCILLATION -> KineticScope.CHARACTER
        k.entranceStyle == EntranceAnimationStyle.WORD_REVEAL ||
            k.exitStyle == ExitAnimationStyle.WORD_DISAPPEAR -> KineticScope.WORD
        else -> k.scope
    }

    val totalUnits = when (effectiveScope) {
        KineticScope.LINE -> lines.size.coerceAtLeast(1)
        KineticScope.WORD -> totalWords
        KineticScope.CHARACTER -> totalChars
    }

    val safeBlockDur = blockDurationMs.coerceAtLeast(250L)
    val entDurMs = k.entranceDurationMs.coerceIn(150L, safeBlockDur)
    val exitDurMs = k.exitDurationMs.coerceIn(120L, safeBlockDur)
    val elapsedSec = elapsedMs / 1000f
    val scratch = kineticScratch()

    var wordCounter = 0
    var charCounter = 0

    for (lineIdx in lines.indices) {
        val line = lines[lineIdx]
        var cursorX = computeLineStartX(w, padX, line.totalWidth, primaryAlign)
        val baselineY = startTopY + lineIdx * lineHeight + baselineOffset

        // Continuous tracking expansion widens spacing smoothly from line center
        val lineTrackingAmp = if (k.continuousStyle == ContinuousAnimationStyle.TRACKING_EXPANSION) {
            val wave = 0.5f + 0.5f * sin(elapsedSec * 2.2f * k.continuousSpeed).toFloat()
            wave * k.continuousIntensity * k.continuousDistance * fontSizePx * 0.45f
        } else 0f

        for (mw in line.words) {
            val paint = if (mw.word.isHighlighted) highlightPaint else primaryPaint
            val wordY = baselineY + if (mw.word.isHighlighted) {
                typo.highlightOffsetYPercent * fontSizePx * 3f
            } else 0f

            val baseUnitIdx = when (effectiveScope) {
                KineticScope.LINE -> lineIdx
                KineticScope.WORD -> wordCounter
                KineticScope.CHARACTER -> charCounter
            }

            if (effectiveScope != KineticScope.CHARACTER) {
                val centerShift = if (lineTrackingAmp > 0.01f && line.words.size > 1) {
                    val normPos = (cursorX + mw.width * 0.5f - (w * 0.5f)) / max(1f, line.totalWidth * 0.5f)
                    normPos * lineTrackingAmp
                } else 0f

                val tr = evaluateKineticTransform(
                    k = k,
                    unitIndex = baseUnitIdx,
                    unitCount = totalUnits,
                    elapsedMs = elapsedMs,
                    remainingMs = remainingMs,
                    blockDurationMs = safeBlockDur,
                    entranceDurationMs = entDurMs,
                    exitDurationMs = exitDurMs,
                    elapsedSec = elapsedSec,
                    fontSizePx = fontSizePx
                )

                if (tr.visible && tr.alpha > 0.005f) {
                    val wordCenterX = cursorX + centerShift + mw.width * 0.5f
                    val drawX = cursorX + centerShift
                    drawUnitWithEffects(
                        canvas = canvas,
                        text = mw.word.text,
                        x = drawX,
                        y = wordY,
                        pivotX = wordCenterX,
                        pivotY = wordY - fontSizePx * 0.28f,
                        basePaint = paint,
                        isHighlighted = mw.word.isHighlighted,
                        transform = tr,
                        fontSizePx = fontSizePx,
                        projectState = projectState,
                        scratch = scratch,
                        bgAccentColorArgb = bgAccentColorArgb
                    )

                    if (mw.word.isHighlighted && typo.highlightMode == HighlightRenderMode.ASTERISK_DECORATIVE) {
                        drawAsteriskDecorationsForWord(
                            canvas = canvas,
                            wordLeftX = drawX + tr.dx,
                            wordWidth = mw.width * tr.scaleX,
                            wordBaselineY = wordY + tr.dy,
                            wordTextSizePx = paint.textSize * tr.scaleY,
                            timestampMs = timestampMs,
                            elapsedMs = elapsedMs,
                            alphaMultiplier = tr.alpha,
                            accentColorArgb = paletteAccentArgb,
                            config = typo.asteriskConfig
                        )
                    }
                }
            } else if (containsComplexIndicScript(mw.word.text)) {
                // Keep Bengali & Devanagari words intact so HarfBuzz shapes conjuncts, vowel signs & matras cleanly
                val tr = evaluateKineticTransform(
                    k = k,
                    unitIndex = charCounter,
                    unitCount = totalUnits,
                    elapsedMs = elapsedMs,
                    remainingMs = remainingMs,
                    blockDurationMs = safeBlockDur,
                    entranceDurationMs = entDurMs,
                    exitDurationMs = exitDurMs,
                    elapsedSec = elapsedSec,
                    fontSizePx = fontSizePx
                )
                if (tr.visible && tr.alpha > 0.005f) {
                    drawUnitWithEffects(
                        canvas = canvas,
                        text = mw.word.text,
                        x = cursorX,
                        y = wordY,
                        pivotX = cursorX + mw.width * 0.5f,
                        pivotY = wordY - fontSizePx * 0.28f,
                        basePaint = paint,
                        isHighlighted = mw.word.isHighlighted,
                        transform = tr,
                        fontSizePx = fontSizePx,
                        projectState = projectState,
                        scratch = scratch,
                        bgAccentColorArgb = bgAccentColorArgb
                    )
                    if (mw.word.isHighlighted && typo.highlightMode == HighlightRenderMode.ASTERISK_DECORATIVE) {
                        drawAsteriskDecorationsForWord(
                            canvas = canvas,
                            wordLeftX = cursorX + tr.dx,
                            wordWidth = mw.width * tr.scaleX,
                            wordBaselineY = wordY + tr.dy,
                            wordTextSizePx = paint.textSize * tr.scaleY,
                            timestampMs = timestampMs,
                            elapsedMs = elapsedMs,
                            alphaMultiplier = tr.alpha,
                            accentColorArgb = paletteAccentArgb,
                            config = typo.asteriskConfig
                        )
                    }
                }
            } else {
                // Character-by-character kinetic rendering preserving exact kerning offsets
                val wordText = mw.word.text
                var charOffsetX = 0f
                for (cIdx in wordText.indices) {
                    val ch = wordText.substring(cIdx, cIdx + 1)
                    val chWidth = paint.measureText(ch)
                    val globalChIdx = charCounter + cIdx

                    val centerShift = if (lineTrackingAmp > 0.01f && line.totalWidth > 1f) {
                        val chCenter = cursorX + charOffsetX + chWidth * 0.5f
                        val normPos = (chCenter - w * 0.5f) / max(1f, line.totalWidth * 0.5f)
                        normPos * lineTrackingAmp
                    } else 0f

                    val tr = evaluateKineticTransform(
                        k = k,
                        unitIndex = globalChIdx,
                        unitCount = totalUnits,
                        elapsedMs = elapsedMs,
                        remainingMs = remainingMs,
                        blockDurationMs = safeBlockDur,
                        entranceDurationMs = entDurMs,
                        exitDurationMs = exitDurMs,
                        elapsedSec = elapsedSec,
                        fontSizePx = fontSizePx
                    )

                    if (tr.visible && tr.alpha > 0.005f) {
                        val drawX = cursorX + charOffsetX + centerShift
                        drawUnitWithEffects(
                            canvas = canvas,
                            text = ch,
                            x = drawX,
                            y = wordY,
                            pivotX = drawX + chWidth * 0.5f,
                            pivotY = wordY - fontSizePx * 0.28f,
                            basePaint = paint,
                            isHighlighted = mw.word.isHighlighted,
                            transform = tr,
                            fontSizePx = fontSizePx,
                            projectState = projectState,
                            scratch = scratch,
                            bgAccentColorArgb = bgAccentColorArgb
                        )
                    }
                    charOffsetX += chWidth
                }

                if (mw.word.isHighlighted && typo.highlightMode == HighlightRenderMode.ASTERISK_DECORATIVE) {
                    val wordTr = evaluateKineticTransform(
                        k = k,
                        unitIndex = charCounter,
                        unitCount = totalUnits,
                        elapsedMs = elapsedMs,
                        remainingMs = remainingMs,
                        blockDurationMs = safeBlockDur,
                        entranceDurationMs = entDurMs,
                        exitDurationMs = exitDurMs,
                        elapsedSec = elapsedSec,
                        fontSizePx = fontSizePx
                    )
                    if (wordTr.visible && wordTr.alpha > 0.01f) {
                        drawAsteriskDecorationsForWord(
                            canvas = canvas,
                            wordLeftX = cursorX + wordTr.dx,
                            wordWidth = mw.width,
                            wordBaselineY = wordY + wordTr.dy,
                            wordTextSizePx = paint.textSize,
                            timestampMs = timestampMs,
                            elapsedMs = elapsedMs,
                            alphaMultiplier = wordTr.alpha,
                            accentColorArgb = paletteAccentArgb,
                            config = typo.asteriskConfig
                        )
                    }
                }
            }

            cursorX += mw.width + mw.spaceAfterWidth
            wordCounter++
            charCounter += mw.word.text.length
        }
    }
}

private fun drawUnitWithEffects(
    canvas: Canvas,
    text: String,
    x: Float,
    y: Float,
    pivotX: Float,
    pivotY: Float,
    basePaint: Paint,
    isHighlighted: Boolean,
    transform: KineticTransform,
    fontSizePx: Float,
    projectState: LyricProjectState,
    scratch: KineticScratch,
    bgAccentColorArgb: Int? = null
) {
    // 1. Optional multi-pass directional blur trail (used by BLUR_REVEAL & BLUR_DISSOLVE)
    if (transform.blurSpreadPx > 1.0f) {
        for (i in BLUR_GHOST_OFFSETS.indices) {
            val ghostAlpha = transform.alpha * BLUR_GHOST_ALPHAS[i]
            if (ghostAlpha <= 0.008f) continue
            canvas.save()
            canvas.translate(transform.dx + BLUR_GHOST_OFFSETS[i] * transform.blurSpreadPx, transform.dy)
            canvas.rotate(transform.rotationDeg, pivotX, pivotY)
            canvas.scale(transform.scaleX, transform.scaleY, pivotX, pivotY)
            scratch.paint.set(basePaint)
            drawStyledWord(
                canvas = canvas,
                text = text,
                x = x,
                y = y,
                basePaint = scratch.paint,
                isHighlighted = isHighlighted,
                alphaMultiplier = ghostAlpha,
                fontSizePx = fontSizePx,
                projectState = projectState,
                bgAccentColorArgb = bgAccentColorArgb
            )
            canvas.restore()
        }
    }

    // 2. Optional deterministic RGB glitch split (used by GLITCH_IN & GLITCH_EXIT)
    if (abs(transform.glitchShiftPx) > 0.8f) {
        val gShift = transform.glitchShiftPx
        canvas.save()
        canvas.translate(transform.dx - gShift, transform.dy)
        canvas.rotate(transform.rotationDeg, pivotX, pivotY)
        canvas.scale(transform.scaleX, transform.scaleY, pivotX, pivotY)
        scratch.paint.set(basePaint)
        scratch.paint.color = Color.argb(
            (Color.alpha(basePaint.color) * 0.55f).toInt(),
            255, 42, 84
        )
        drawStyledWord(canvas, text, x, y, scratch.paint, isHighlighted, transform.alpha * 0.55f, fontSizePx, projectState, bgAccentColorArgb)
        canvas.restore()

        canvas.save()
        canvas.translate(transform.dx + gShift, transform.dy)
        canvas.rotate(transform.rotationDeg, pivotX, pivotY)
        canvas.scale(transform.scaleX, transform.scaleY, pivotX, pivotY)
        scratch.paint.set(basePaint)
        scratch.paint.color = Color.argb(
            (Color.alpha(basePaint.color) * 0.55f).toInt(),
            0, 229, 255
        )
        drawStyledWord(canvas, text, x, y, scratch.paint, isHighlighted, transform.alpha * 0.55f, fontSizePx, projectState, bgAccentColorArgb)
        canvas.restore()
    }

    // 3. Primary crisp glyph pass
    canvas.save()
    canvas.translate(transform.dx, transform.dy)
    canvas.rotate(transform.rotationDeg, pivotX, pivotY)
    canvas.scale(transform.scaleX, transform.scaleY, pivotX, pivotY)
    scratch.paint.set(basePaint)
    drawStyledWord(
        canvas = canvas,
        text = text,
        x = x,
        y = y,
        basePaint = scratch.paint,
        isHighlighted = isHighlighted,
        alphaMultiplier = transform.alpha,
        fontSizePx = fontSizePx,
        projectState = projectState,
        bgAccentColorArgb = bgAccentColorArgb
    )
    // 4. Optional bright exposure flash pass (used by FLASH_IMPACT)
    if (transform.flashIntensity > 0.02f) {
        scratch.paint.set(basePaint)
        scratch.paint.style = Paint.Style.FILL
        scratch.paint.color = Color.argb(
            (transform.flashIntensity.coerceIn(0f, 1f) * 235f).toInt(),
            255, 255, 255
        )
        scratch.paint.setShadowLayer(
            max(4f, fontSizePx * 0.34f * transform.flashIntensity),
            0f,
            0f,
            Color.argb((transform.flashIntensity.coerceIn(0f, 1f) * 210f).toInt(), 255, 255, 255)
        )
        canvas.drawText(text, x, y, scratch.paint)
        scratch.paint.clearShadowLayer()
    }
    canvas.restore()
}

private fun evaluateKineticTransform(
    k: KineticTextConfig,
    unitIndex: Int,
    unitCount: Int,
    elapsedMs: Long,
    remainingMs: Long,
    blockDurationMs: Long,
    entranceDurationMs: Long,
    exitDurationMs: Long,
    elapsedSec: Float,
    fontSizePx: Float
): KineticTransform {
    val tr = reusableTransform()
    val safeCount = unitCount.coerceAtLeast(1)
    val unitRatio = if (safeCount > 1) unitIndex.toFloat() / (safeCount - 1).toFloat() else 0f

    // --- 1. ENTRANCE PHASE ---
    val delayMs = k.entranceDelayMs.coerceAtLeast(0L)
    if (k.entranceStyle != EntranceAnimationStyle.NONE) {
        val staggerSpan = if (safeCount > 1) (entranceDurationMs * k.staggerInterval.coerceIn(0f, 0.90f)) else 0f
        val unitStartMs = delayMs + unitRatio * staggerSpan
        val unitDurMs = max(120f, entranceDurationMs - staggerSpan * 0.55f)
        val rawT = ((elapsedMs - unitStartMs) / unitDurMs).coerceIn(0f, 1f)
        val easedT = evalKineticEasing(rawT, k.entranceEasing)
        val intensity = k.entranceIntensity.coerceIn(0.1f, 1.5f)
        val distPx = fontSizePx * k.entranceDistance * intensity * 1.45f

        when (k.entranceStyle) {
            EntranceAnimationStyle.NONE -> Unit

            EntranceAnimationStyle.FADE_IN -> {
                tr.alpha *= lerp(k.entranceStartOpacity, 1f, easedT)
            }

            EntranceAnimationStyle.SLIDE_IN -> {
                tr.dx += (1f - easedT) * k.entranceDirection.dx * distPx
                tr.dy += (1f - easedT) * k.entranceDirection.dy * distPx
                tr.alpha *= lerp(k.entranceStartOpacity, 1f, easeOutCubic(rawT * 1.35f))
            }

            EntranceAnimationStyle.ZOOM_IN -> {
                val sc = lerp(k.entranceStartScale, 1f, easedT)
                tr.scaleX *= sc
                tr.scaleY *= sc
                tr.alpha *= lerp(k.entranceStartOpacity, 1f, easeOutCubic(rawT * 1.25f))
            }

            EntranceAnimationStyle.POP_BOUNCE -> {
                val bounceT = evalKineticEasing(rawT, KineticEasing.BOUNCE)
                val sc = lerp(minOf(0.2f, k.entranceStartScale), 1f, bounceT)
                tr.scaleX *= sc
                tr.scaleY *= sc
                tr.dy += (1f - bounceT) * distPx * 0.25f
                tr.alpha *= easeOutCubic(rawT * 2.1f)
            }

            EntranceAnimationStyle.ELASTIC -> {
                val elasticT = evalKineticEasing(rawT, KineticEasing.ELASTIC)
                val sc = lerp(k.entranceStartScale, 1f, elasticT)
                tr.scaleX *= sc
                tr.scaleY *= sc
                tr.dy += (1f - elasticT) * k.entranceDirection.dy * distPx * 0.35f
                tr.alpha *= easeOutCubic(rawT * 2.0f)
            }

            EntranceAnimationStyle.CHAR_REVEAL,
            EntranceAnimationStyle.WORD_REVEAL -> {
                tr.dy += (1f - easedT) * k.entranceDirection.dy * distPx * 0.45f
                tr.dx += (1f - easedT) * k.entranceDirection.dx * distPx * 0.35f
                val sc = lerp(0.88f, 1f, easedT)
                tr.scaleX *= sc
                tr.scaleY *= sc
                tr.alpha *= lerp(k.entranceStartOpacity, 1f, easeOutCubic(rawT * 1.3f))
            }

            EntranceAnimationStyle.TYPEWRITER -> {
                if (rawT <= 0.01f) {
                    tr.visible = false
                    return tr
                }
                val snapT = easeOutCubic((rawT * 2.8f).coerceAtMost(1f))
                tr.alpha *= snapT
                val sc = 0.92f + 0.08f * snapT
                tr.scaleX *= sc
                tr.scaleY *= sc
            }

            EntranceAnimationStyle.ROTATE_IN -> {
                tr.rotationDeg += (1f - easedT) * k.entranceRotationDeg * intensity
                tr.dy += (1f - easedT) * k.entranceDirection.dy * distPx * 0.30f
                val sc = lerp(k.entranceStartScale.coerceAtLeast(0.65f), 1f, easedT)
                tr.scaleX *= sc
                tr.scaleY *= sc
                tr.alpha *= lerp(k.entranceStartOpacity, 1f, easeOutCubic(rawT * 1.35f))
            }

            EntranceAnimationStyle.BLUR_REVEAL -> {
                tr.blurSpreadPx = max(tr.blurSpreadPx, (1f - easedT) * fontSizePx * 0.72f * intensity)
                tr.dx += (1f - easedT) * k.entranceDirection.dx * distPx * 0.35f
                tr.alpha *= lerp(k.entranceStartOpacity, 1f, easeOutCubic(rawT * 1.25f))
            }

            EntranceAnimationStyle.GLITCH_IN -> {
                if (rawT <= 0.01f) {
                    tr.visible = false
                    return tr
                }
                val glitchFade = (1f - rawT).coerceIn(0f, 1f)
                val step = (rawT * 16f).toInt()
                val hash = pseudoHash(step * 31 + unitIndex * 17)
                tr.glitchShiftPx = max(tr.glitchShiftPx, hash * fontSizePx * 0.24f * glitchFade * intensity)
                tr.dx += hash * fontSizePx * 0.14f * glitchFade * intensity
                tr.alpha *= lerp(k.entranceStartOpacity, 1f, easeOutCubic(rawT * 1.9f))
            }

            EntranceAnimationStyle.SPLIT_REVEAL -> {
                val sign = if (unitIndex % 2 == 0) 1f else -1f
                val splitDx = if (k.entranceDirection.dx != 0f) k.entranceDirection.dx else 1f
                val splitDy = k.entranceDirection.dy
                tr.dx += (1f - easedT) * splitDx * distPx * sign
                tr.dy += (1f - easedT) * splitDy * distPx * 0.45f * sign
                tr.alpha *= lerp(k.entranceStartOpacity, 1f, easeOutCubic(rawT * 1.35f))
            }

            EntranceAnimationStyle.FLASH_IMPACT -> {
                val sc = lerp(k.entranceStartScale.coerceAtLeast(1.1f), 1f, easedT)
                tr.scaleX *= sc
                tr.scaleY *= sc
                val flashDecay = (1f - rawT).pow(2.4f).coerceIn(0f, 1f)
                tr.flashIntensity = max(tr.flashIntensity, flashDecay * intensity.coerceAtMost(1.2f))
                tr.alpha *= lerp(k.entranceStartOpacity.coerceAtLeast(0.5f), 1f, easeOutCubic(rawT * 2.4f))
            }
        }
    }

    // --- 2. CONTINUOUS (LOOPING) PHASE ---
    if (k.continuousStyle != ContinuousAnimationStyle.NONE) {
        val speed = k.continuousSpeed.coerceIn(0.2f, 3.0f)
        val cInt = k.continuousIntensity.coerceIn(0.05f, 1.5f)
        val cDistPx = fontSizePx * k.continuousDistance * cInt
        val phase = elapsedSec * 2.6f * speed
        val stagger = unitIndex * 0.58f

        when (k.continuousStyle) {
            ContinuousAnimationStyle.NONE -> Unit

            ContinuousAnimationStyle.WAVE -> {
                tr.dy += sin(phase + stagger) * cDistPx * 0.75f
            }

            ContinuousAnimationStyle.FLOATING -> {
                tr.dy += sin(phase * 0.65f + stagger * 0.35f) * cDistPx * 0.55f
                tr.dx += cos(phase * 0.42f + stagger * 0.25f) * cDistPx * 0.22f
            }

            ContinuousAnimationStyle.PULSATING -> {
                val pulse = 1f + sin(phase * 1.15f + stagger * 0.15f) * k.continuousScaleAmp * cInt * 1.4f
                tr.scaleX *= pulse
                tr.scaleY *= pulse
            }

            ContinuousAnimationStyle.SHAKE -> {
                val step = (elapsedSec * 22f * speed).toInt()
                val hx = pseudoHash(step * 13 + unitIndex * 29)
                val hy = pseudoHash(step * 19 + unitIndex * 43)
                tr.dx += hx * cDistPx * 0.35f
                tr.dy += hy * cDistPx * 0.28f
            }

            ContinuousAnimationStyle.SWING -> {
                tr.rotationDeg += sin(phase * 0.85f + stagger * 0.3f) * k.continuousRotationDeg * cInt * 1.4f
            }

            ContinuousAnimationStyle.TRACKING_EXPANSION -> Unit // Handled symmetrically per line

            ContinuousAnimationStyle.CHAR_OSCILLATION -> {
                val sign = if (unitIndex % 2 == 0) 1f else -1f
                tr.dy += sin(phase * 1.35f + stagger) * cDistPx * 0.55f * sign
                tr.rotationDeg += cos(phase * 1.1f + stagger) * k.continuousRotationDeg * 0.7f * cInt * sign
            }

            ContinuousAnimationStyle.SUBTLE_ROTATION -> {
                tr.rotationDeg += sin(phase * 0.55f + stagger * 0.12f) * k.continuousRotationDeg * cInt
            }

            ContinuousAnimationStyle.RIPPLE -> {
                val center = (safeCount - 1) * 0.5f
                val distFromCenter = abs(unitIndex - center)
                tr.dy += sin(phase * 1.2f - distFromCenter * 0.95f) * cDistPx * 0.78f
                val rippleScale = 1f + cos(phase * 1.2f - distFromCenter * 0.95f) * 0.05f * cInt
                tr.scaleX *= rippleScale
                tr.scaleY *= rippleScale
            }

            ContinuousAnimationStyle.CIRCULAR_MOTION -> {
                val orbitPhase = phase * 0.85f + stagger * 0.45f
                tr.dx += cos(orbitPhase) * cDistPx * 0.55f
                tr.dy += sin(orbitPhase) * cDistPx * 0.42f
            }

            ContinuousAnimationStyle.BEAT_BOUNCE -> {
                val beat = abs(sin(phase * 1.25f + stagger * 0.08f)).pow(3.0f)
                tr.dy -= beat * cDistPx * 0.65f
                val sc = 1f + beat * k.continuousScaleAmp * cInt * 1.35f
                tr.scaleX *= sc
                tr.scaleY *= sc
            }
        }
    }

    // --- 3. EXIT PHASE ---
    if (k.exitStyle != ExitAnimationStyle.NONE && blockDurationMs > 200L) {
        val staggerRatio = k.staggerInterval.coerceIn(0f, 0.90f)
        val staggerSpan = if (safeCount > 1 && k.exitStyle == ExitAnimationStyle.WORD_DISAPPEAR) {
            exitDurationMs * (staggerRatio * 0.78f)
        } else if (safeCount > 1 && k.exitStyle == ExitAnimationStyle.CHAR_DISPERSION) {
            exitDurationMs * (staggerRatio * 0.55f)
        } else 0f

        val unitExitStartRemaining = exitDurationMs - (unitRatio * staggerSpan)
        if (remainingMs < unitExitStartRemaining) {
            val unitExitDur = max(100f, exitDurationMs - staggerSpan * 0.55f)
            val rawOut = ((unitExitStartRemaining - remainingMs) / unitExitDur).coerceIn(0f, 1f)
            val easedOut = evalKineticEasing(rawOut, k.exitEasing)
            val exInt = k.exitIntensity.coerceIn(0.1f, 1.5f)
            val exDistPx = fontSizePx * k.exitDistance * exInt * 1.55f

            when (k.exitStyle) {
                ExitAnimationStyle.NONE -> Unit

                ExitAnimationStyle.FADE_OUT -> {
                    tr.alpha *= lerp(1f, k.exitEndOpacity, easedOut)
                }

                ExitAnimationStyle.SLIDE_OUT -> {
                    tr.dx += easedOut * k.exitDirection.dx * exDistPx
                    tr.dy += easedOut * k.exitDirection.dy * exDistPx
                    tr.alpha *= lerp(1f, k.exitEndOpacity, easedOut)
                }

                ExitAnimationStyle.ZOOM_OUT -> {
                    val sc = lerp(1f, k.exitEndScale, easedOut)
                    tr.scaleX *= sc
                    tr.scaleY *= sc
                    tr.alpha *= lerp(1f, k.exitEndOpacity, easedOut)
                }

                ExitAnimationStyle.BLUR_DISSOLVE -> {
                    tr.blurSpreadPx = max(tr.blurSpreadPx, easedOut * fontSizePx * 0.95f * exInt)
                    tr.scaleX *= 1f + easedOut * 0.16f * exInt
                    tr.alpha *= lerp(1f, k.exitEndOpacity, easedOut)
                }

                ExitAnimationStyle.GLITCH_EXIT -> {
                    val step = (rawOut * 16f).toInt()
                    val hash = pseudoHash(step * 47 + unitIndex * 23)
                    tr.glitchShiftPx = max(tr.glitchShiftPx, hash * fontSizePx * 0.30f * easedOut * exInt)
                    tr.dx += hash * fontSizePx * 0.18f * easedOut * exInt
                    tr.alpha *= lerp(1f, k.exitEndOpacity, easedOut)
                }

                ExitAnimationStyle.CHAR_DISPERSION -> {
                    val angle = ((pseudoHash(unitIndex * 71 + 11) + 1f) * PI).toFloat()
                    val rad = (0.55f + 0.85f * abs(pseudoHash(unitIndex * 37 + 5))) * exDistPx * 1.35f * easedOut
                    tr.dx += cos(angle) * rad
                    tr.dy += sin(angle) * rad
                    tr.rotationDeg += pseudoHash(unitIndex * 53 + 7) * k.exitRotationDeg * 2.5f * easedOut
                    val sc = lerp(1f, 0.35f, easedOut)
                    tr.scaleX *= sc
                    tr.scaleY *= sc
                    tr.alpha *= lerp(1f, k.exitEndOpacity, easedOut)
                }

                ExitAnimationStyle.WORD_DISAPPEAR -> {
                    tr.dy -= easedOut * k.exitDirection.dy * exDistPx * 0.35f
                    tr.alpha *= lerp(1f, k.exitEndOpacity, easedOut)
                }
            }
        }
    }

    return tr
}

/**
 * Draws animated decorative asterisk motifs synchronized deterministically with the lyric timeline.
 */
internal fun drawAsteriskDecorationsForWord(
    canvas: Canvas,
    wordLeftX: Float,
    wordWidth: Float,
    wordBaselineY: Float,
    wordTextSizePx: Float,
    timestampMs: Long,
    elapsedMs: Long,
    alphaMultiplier: Float,
    accentColorArgb: Int,
    config: AsteriskHighlightConfig
) {
    val alpha = alphaMultiplier.coerceIn(0f, 1f)
    if (alpha <= 0.01f) return

    val scratch = kineticScratch()
    val tSec = (timestampMs / 1000.0).toFloat()
    val enterPop = easeOutCubic((elapsedMs / 420f).coerceIn(0f, 1f))
    val baseRadius = max(6f, wordTextSizePx * 0.24f * config.sizeScale.coerceIn(0.25f, 1.25f)) * enterPop
    val wordCenterX = wordLeftX + wordWidth * 0.5f
    val wordTopY = wordBaselineY - wordTextSizePx * 0.78f
    val wordMidY = wordBaselineY - wordTextSizePx * 0.34f
    val pad = max(8f, baseRadius * 1.15f)

    val color = if (config.useCustomColor) config.colorArgb else accentColorArgb

    val animRot = when (config.animationStyle) {
        AsteriskAnimationStyle.STATIC -> 0f
        AsteriskAnimationStyle.SPIN -> tSec * 72f
        AsteriskAnimationStyle.PULSE -> 0f
        AsteriskAnimationStyle.SPIN_PULSE -> tSec * 64f
        AsteriskAnimationStyle.ORBIT_FLOAT -> tSec * 48f
    }
    val animScale = when (config.animationStyle) {
        AsteriskAnimationStyle.PULSE,
        AsteriskAnimationStyle.SPIN_PULSE -> 0.86f + 0.22f * sin(tSec * 4.2f)
        AsteriskAnimationStyle.ORBIT_FLOAT -> 0.92f + 0.14f * sin(tSec * 3.1f)
        else -> 1f
    }

    val radius = baseRadius * animScale
    val bobY = if (config.animationStyle == AsteriskAnimationStyle.ORBIT_FLOAT) {
        sin(tSec * 3.2f) * baseRadius * 0.45f
    } else 0f

    fun drawOne(cx: Float, cy: Float, r: Float, rotDeg: Float) {
        drawSingleAsteriskMotif(
            canvas = canvas,
            cx = cx,
            cy = cy,
            radius = r,
            rotDeg = rotDeg,
            colorArgb = color,
            alpha = alpha,
            config = config,
            scratch = scratch
        )
    }

    when (config.placement) {
        AsteriskPlacement.FLANKING -> {
            drawOne(wordLeftX - pad, wordMidY + bobY, radius, animRot)
            drawOne(wordLeftX + wordWidth + pad, wordMidY - bobY, radius, -animRot)
        }
        AsteriskPlacement.TOP_RIGHT -> {
            drawOne(wordLeftX + wordWidth + pad * 0.45f, wordTopY + bobY, radius * 1.12f, animRot)
        }
        AsteriskPlacement.TOP_LEFT -> {
            drawOne(wordLeftX - pad * 0.45f, wordTopY + bobY, radius * 1.12f, -animRot)
        }
        AsteriskPlacement.ABOVE -> {
            drawOne(wordCenterX, wordTopY - radius * 0.9f + bobY, radius * 1.18f, animRot)
        }
        AsteriskPlacement.ORBIT -> {
            val orbitAngle = tSec * 2.1f
            val rx = max(wordWidth * 0.56f, radius * 2.2f)
            val ry = max(wordTextSizePx * 0.44f, radius * 1.6f)
            drawOne(
                wordCenterX + cos(orbitAngle) * rx,
                wordMidY + sin(orbitAngle) * ry,
                radius * 0.96f,
                animRot
            )
            drawOne(
                wordCenterX + cos(orbitAngle + PI.toFloat()) * rx,
                wordMidY + sin(orbitAngle + PI.toFloat()) * ry,
                radius * 0.80f,
                -animRot
            )
        }
    }
}

private fun drawSingleAsteriskMotif(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    radius: Float,
    rotDeg: Float,
    colorArgb: Int,
    alpha: Float,
    config: AsteriskHighlightConfig,
    scratch: KineticScratch
) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(rotDeg)

    val fillPaint = scratch.motifPaint
    fillPaint.reset()
    fillPaint.isAntiAlias = true
    fillPaint.color = adjustAlpha(colorArgb, alpha)

    if (config.glowEnabled) {
        fillPaint.setShadowLayer(max(3f, radius * 0.95f), 0f, 0f, adjustAlpha(colorArgb, alpha * 0.82f))
    } else if (config.shadowEnabled) {
        fillPaint.setShadowLayer(max(2f, radius * 0.45f), 0f, radius * 0.25f, adjustAlpha(Color.BLACK, alpha * 0.65f))
    } else {
        fillPaint.clearShadowLayer()
    }

    when (config.symbolStyle) {
        AsteriskSymbolStyle.GLYPH -> {
            fillPaint.style = Paint.Style.FILL
            fillPaint.textAlign = Paint.Align.CENTER
            fillPaint.textSize = radius * 3.1f
            val yOff = -(fillPaint.ascent() + fillPaint.descent()) * 0.5f
            if (config.outlineEnabled) {
                val st = scratch.motifStrokePaint
                st.set(fillPaint)
                st.clearShadowLayer()
                st.style = Paint.Style.STROKE
                st.strokeWidth = max(1.2f, radius * 0.18f)
                st.color = adjustAlpha(Color.WHITE, alpha * 0.9f)
                canvas.drawText("*", 0f, yOff, st)
            }
            canvas.drawText("*", 0f, yOff, fillPaint)
        }

        AsteriskSymbolStyle.CLASSIC_STAR -> {
            fillPaint.style = Paint.Style.STROKE
            fillPaint.strokeCap = Paint.Cap.ROUND
            fillPaint.strokeWidth = max(2f, radius * 0.30f)
            for (i in 0 until 3) {
                val ang = (i * 60.0) * PI / 180.0
                val dx = (cos(ang) * radius).toFloat()
                val dy = (sin(ang) * radius).toFloat()
                if (config.outlineEnabled) {
                    val st = scratch.motifStrokePaint
                    st.set(fillPaint)
                    st.clearShadowLayer()
                    st.strokeWidth = fillPaint.strokeWidth + max(1.5f, radius * 0.22f)
                    st.color = adjustAlpha(Color.BLACK, alpha * 0.55f)
                    canvas.drawLine(-dx, -dy, dx, dy, st)
                }
                canvas.drawLine(-dx, -dy, dx, dy, fillPaint)
            }
        }

        AsteriskSymbolStyle.BURST_8 -> {
            fillPaint.style = Paint.Style.STROKE
            fillPaint.strokeCap = Paint.Cap.ROUND
            for (i in 0 until 4) {
                val ang = (i * 45.0) * PI / 180.0
                val rayR = if (i % 2 == 0) radius else radius * 0.72f
                fillPaint.strokeWidth = max(1.6f, radius * if (i % 2 == 0) 0.24f else 0.16f)
                val dx = (cos(ang) * rayR).toFloat()
                val dy = (sin(ang) * rayR).toFloat()
                if (config.outlineEnabled) {
                    val st = scratch.motifStrokePaint
                    st.set(fillPaint)
                    st.clearShadowLayer()
                    st.strokeWidth = fillPaint.strokeWidth + max(1.2f, radius * 0.18f)
                    st.color = adjustAlpha(Color.BLACK, alpha * 0.5f)
                    canvas.drawLine(-dx, -dy, dx, dy, st)
                }
                canvas.drawLine(-dx, -dy, dx, dy, fillPaint)
            }
        }

        AsteriskSymbolStyle.SPARKLE_4 -> {
            val path = scratch.path
            path.reset()
            val inner = radius * 0.28f
            path.moveTo(0f, -radius)
            path.quadTo(inner * 0.45f, -inner * 0.45f, radius, 0f)
            path.quadTo(inner * 0.45f, inner * 0.45f, 0f, radius)
            path.quadTo(-inner * 0.45f, inner * 0.45f, -radius, 0f)
            path.quadTo(-inner * 0.45f, -inner * 0.45f, 0f, -radius)
            path.close()
            fillPaint.style = Paint.Style.FILL
            canvas.drawPath(path, fillPaint)
            if (config.outlineEnabled) {
                val st = scratch.motifStrokePaint
                st.reset()
                st.isAntiAlias = true
                st.style = Paint.Style.STROKE
                st.strokeWidth = max(1.2f, radius * 0.16f)
                st.color = adjustAlpha(Color.WHITE, alpha * 0.9f)
                canvas.drawPath(path, st)
            }
        }
    }

    canvas.restore()
}

private fun evalKineticEasing(t: Float, easing: KineticEasing): Float {
    val x = t.coerceIn(0f, 1f)
    return when (easing) {
        KineticEasing.LINEAR -> x
        KineticEasing.EASE_OUT_CUBIC -> {
            val inv = 1f - x
            1f - inv * inv * inv
        }
        KineticEasing.EASE_IN_OUT -> {
            if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f
        }
        KineticEasing.EASE_OUT_BACK -> {
            val c1 = 1.70158f
            val c3 = c1 + 1f
            1f + c3 * (x - 1f).pow(3) + c1 * (x - 1f).pow(2)
        }
        KineticEasing.ELASTIC -> {
            if (x <= 0f || x >= 1f) x
            else 1f - exp(-6.2f * x) * cos(x * 3.0f * PI).toFloat()
        }
        KineticEasing.BOUNCE -> {
            val n1 = 7.5625f
            val d1 = 2.75f
            var v = x
            when {
                v < 1f / d1 -> n1 * v * v
                v < 2f / d1 -> { v -= 1.5f / d1; n1 * v * v + 0.75f }
                v < 2.5f / d1 -> { v -= 2.25f / d1; n1 * v * v + 0.9375f }
                else -> { v -= 2.625f / d1; n1 * v * v + 0.984375f }
            }
        }
    }
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun pseudoHash(seed: Int): Float {
    var x = seed * 374761393 + 668265263
    x = (x xor (x shr 13)) * 1274126177
    x = x xor (x shr 16)
    return ((x and 0xFFFF) / 32767.5f) - 1f
}
