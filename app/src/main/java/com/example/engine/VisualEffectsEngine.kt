package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.AudioFrameMetrics
import com.example.model.EffectDirection
import com.example.model.VisualEffectInstance
import com.example.model.VisualEffectType
import com.example.model.createDefaultVisualEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Reusable zero-allocation scratch state for fast deterministic post-processing VFX.
 * Offscreen bitmaps are allocated lazily ONLY when pixel-reading effects (Bloom, RGB Split,
 * Chromatic Aberration, Motion Blur, Radial Blur, Glitch, VHS) are actually active.
 */
class VisualFxBuffer {
    private var snapshotBitmap: Bitmap? = null
    private var snapshotCanvas: Canvas? = null
    private var bloomBitmap: Bitmap? = null
    private var bloomCanvas: Canvas? = null
    private var thumbBitmap: Bitmap? = null
    private var thumbCanvas: Canvas? = null

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val filterPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val addPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    }
    val screenPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    }
    val srcRect = Rect()
    val dstRect = RectF()
    private var thumbBgShader: LinearGradient? = null
    private var thumbBgW = -1f
    private var thumbBgH = -1f
    private var vignetteShader: RadialGradient? = null
    private var vigW = -1f
    private var vigH = -1f
    private var vigRad = -1f
    private var vigEdgeCol = 0
    private var vigAccentCol = 0

    fun getThumbBgShader(w: Float, h: Float): LinearGradient {
        val existing = thumbBgShader
        if (existing != null && thumbBgW == w && thumbBgH == h) return existing
        val created = LinearGradient(0f, 0f, w, h, 0xFF331426.toInt(), 0xFF141826.toInt(), Shader.TileMode.CLAMP)
        thumbBgShader = created
        thumbBgW = w
        thumbBgH = h
        return created
    }

    fun getVignetteShader(w: Float, h: Float, rad: Float, accentCol: Int, edgeCol: Int): RadialGradient {
        val existing = vignetteShader
        if (existing != null && vigW == w && vigH == h && vigRad == rad && vigEdgeCol == edgeCol && vigAccentCol == accentCol) {
            return existing
        }
        val created = RadialGradient(
            w * 0.5f, h * 0.5f, rad,
            intArrayOf(Color.TRANSPARENT, accentCol, edgeCol),
            floatArrayOf(0.42f, 0.72f, 1.0f),
            Shader.TileMode.CLAMP
        )
        vignetteShader = created
        vigW = w
        vigH = h
        vigRad = rad
        vigEdgeCol = edgeCol
        vigAccentCol = accentCol
        return created
    }

    val redFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )))
    val greenFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
        0f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )))
    val cyanFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
        0f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )))
    val blueFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
        0f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )))

    fun obtainSnapshot(src: Bitmap): Bitmap? {
        return runCatching {
            val w = src.width
            val h = src.height
            if (w <= 0 || h <= 0) return null
            val current = snapshotBitmap
            val target = if (current != null && !current.isRecycled && current.width == w && current.height == h) {
                current
            } else {
                current?.recycle()
                val created = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                snapshotBitmap = created
                snapshotCanvas = Canvas(created)
                created
            }
            target.eraseColor(Color.TRANSPARENT)
            snapshotCanvas?.drawBitmap(src, 0f, 0f, null)
            target
        }.getOrNull()
    }

    fun obtainBloom(src: Bitmap, divisor: Int = 6): Bitmap? {
        return runCatching {
            val bw = max(24, src.width / divisor)
            val bh = max(24, src.height / divisor)
            val current = bloomBitmap
            val target = if (current != null && !current.isRecycled && current.width == bw && current.height == bh) {
                current
            } else {
                current?.recycle()
                val created = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                bloomBitmap = created
                bloomCanvas = Canvas(created)
                created
            }
            target.eraseColor(Color.TRANSPARENT)
            srcRect.set(0, 0, src.width, src.height)
            dstRect.set(0f, 0f, bw.toFloat(), bh.toFloat())
            bloomCanvas?.drawBitmap(src, srcRect, dstRect, filterPaint)
            target
        }.getOrNull()
    }

    fun obtainThumbCanvas(w: Int, h: Int): Pair<Bitmap, Canvas>? {
        return runCatching {
            if (w <= 0 || h <= 0) return null
            val current = thumbBitmap
            val target = if (current != null && !current.isRecycled && current.width == w && current.height == h) {
                current
            } else {
                current?.recycle()
                val created = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                thumbBitmap = created
                thumbCanvas = Canvas(created)
                created
            }
            target.eraseColor(Color.TRANSPARENT)
            target to thumbCanvas!!
        }.getOrNull()
    }

    fun release() {
        runCatching { snapshotBitmap?.recycle() }
        runCatching { bloomBitmap?.recycle() }
        runCatching { thumbBitmap?.recycle() }
        snapshotBitmap = null
        snapshotCanvas = null
        bloomBitmap = null
        bloomCanvas = null
        thumbBitmap = null
        thumbCanvas = null
    }
}

private val threadLocalFxBuffer = ThreadLocal<VisualFxBuffer>()

private fun fxBufferForThread(): VisualFxBuffer {
    var b = threadLocalFxBuffer.get()
    if (b == null) {
        b = VisualFxBuffer()
        threadLocalFxBuffer.set(b)
    }
    return b
}

private fun fxHash01(seed: Int, idx: Int, ch: Int): Float {
    var h = seed xor (idx * 374761393) xor (ch * 668265263)
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
}

private fun fxWithAlpha(colorArgb: Int, alpha01: Float): Int {
    val a = (alpha01.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
    return (a shl 24) or (colorArgb and 0x00FFFFFF)
}

/**
 * Applies active Visual Effects deterministically onto [targetCanvas].
 * [sourceBitmap] may be null if no offscreen bitmap is available (pixel-reading effects
 * gracefully degrade to lightweight overlay fallbacks instead of crashing).
 */
fun drawVisualEffectsLayer(
    targetCanvas: Canvas,
    sourceBitmap: Bitmap?,
    timestampMs: Long,
    effects: List<VisualEffectInstance>,
    audio: AudioFrameMetrics,
    fxBuffer: VisualFxBuffer? = null
) {
    if (effects.isEmpty()) return
    val w = targetCanvas.width.toFloat()
    val h = targetCanvas.height.toFloat()
    if (w <= 2f || h <= 2f) return
    val minDim = min(w, h)
    val buf = fxBuffer ?: fxBufferForThread()

    for (fx in effects) {
        if (!fx.isActiveAt(timestampMs)) continue
        runCatching {
            renderSingleVisualEffect(targetCanvas, sourceBitmap, w, h, minDim, fx, fx.localElapsedMs(timestampMs), audio, buf)
        }
    }
}

/**
 * Renders a real animated preview thumbnail for any visual effect type over a crisp studio card.
 */
fun drawVisualEffectThumbnail(
    canvas: Canvas,
    timestampMs: Long,
    type: VisualEffectType,
    audio: AudioFrameMetrics
) {
    val w = canvas.width
    val h = canvas.height
    if (w <= 4 || h <= 4) return
    val buf = fxBufferForThread()
    val thumbPair = buf.obtainThumbCanvas(w, h) ?: return
    val (sampleBitmap, sc) = thumbPair
    buf.paint.shader = buf.getThumbBgShader(w.toFloat(), h.toFloat())
    sc.drawRect(0f, 0f, w.toFloat(), h.toFloat(), buf.paint)
    buf.paint.shader = null

    // Sample high-contrast lyric bar + glowing orb so chromatic split / bloom / blur are immediately visible
    buf.paint.color = 0xFFFFD166.toInt()
    sc.drawCircle(w * 0.25f, h * 0.42f, min(w, h) * 0.16f, buf.paint)
    buf.paint.color = 0xFFF7F4F6.toInt()
    buf.paint.textSize = (h * 0.30f).coerceIn(14f, 42f)
    buf.paint.textAlign = Paint.Align.CENTER
    buf.paint.isFakeBoldText = true
    sc.drawText("DXR", w * 0.58f, h * 0.60f, buf.paint)
    buf.paint.isFakeBoldText = false
    buf.paint.textAlign = Paint.Align.LEFT

    canvas.drawBitmap(sampleBitmap, 0f, 0f, null)
    val previewFx = createDefaultVisualEffect(type).copy(
        intensity = max(0.68f, type.defaultIntensity),
        opacity = 0.95f
    )
    renderSingleVisualEffect(canvas, sampleBitmap, w.toFloat(), h.toFloat(), min(w, h).toFloat(), previewFx, timestampMs, audio, buf)
}

private fun renderSingleVisualEffect(
    canvas: Canvas,
    sourceBitmap: Bitmap?,
    w: Float,
    h: Float,
    minDim: Float,
    fx: VisualEffectInstance,
    elapsedMs: Long,
    audio: AudioFrameMetrics,
    buf: VisualFxBuffer
) {
    val tSec = (elapsedMs / 1000f) * fx.speed.coerceIn(0.05f, 3.5f)
    val band = if (fx.audioReactive) audio.valueForBand(fx.audioBand) * fx.audioSensitivity else 0f
    val beat = if (fx.audioReactive) audio.beatPulse * fx.audioSensitivity else 0f
    val strength = (fx.intensity * fx.opacity * (1f + band * 0.55f + beat * 0.6f)).coerceIn(0f, 1.35f)
    if (strength <= 0.01f) return

    buf.paint.shader = null
    buf.paint.colorFilter = null

    when (fx.type) {
        VisualEffectType.FILM_GRAIN -> drawFilmGrain(canvas, w, h, elapsedMs, fx, strength.coerceAtMost(1f), buf)
        VisualEffectType.VIGNETTE -> drawVignette(canvas, w, h, minDim, fx, strength.coerceAtMost(1f), buf)
        VisualEffectType.CHROMATIC_ABERRATION -> drawChromaticSplit(canvas, sourceBitmap, w, h, minDim, fx, tSec, strength, boldTriSplit = false, buf)
        VisualEffectType.RGB_SPLIT -> drawChromaticSplit(canvas, sourceBitmap, w, h, minDim, fx, tSec, strength, boldTriSplit = true, buf)
        VisualEffectType.MOTION_BLUR -> drawMotionBlur(canvas, sourceBitmap, w, h, minDim, fx, strength.coerceAtMost(1f), buf)
        VisualEffectType.GLOW -> drawGlowPass(canvas, sourceBitmap, w, h, minDim, fx, strength.coerceAtMost(1f), buf)
        VisualEffectType.BLOOM -> drawBloomPass(canvas, sourceBitmap, w, h, minDim, fx, strength.coerceAtMost(1f), buf)
        VisualEffectType.LENS_FLARE -> drawLensFlare(canvas, w, h, minDim, fx, tSec, strength.coerceAtMost(1f), buf)
        VisualEffectType.RADIAL_BLUR -> drawRadialBlur(canvas, sourceBitmap, w, h, fx, strength.coerceAtMost(1f), buf)
        VisualEffectType.LIGHT_STREAKS -> drawLightStreaks(canvas, w, h, minDim, fx, tSec, strength.coerceAtMost(1f), buf)
        VisualEffectType.SCANLINES -> drawScanlines(canvas, w, h, fx, tSec, strength.coerceAtMost(1f), buf)
        VisualEffectType.RETRO_VHS -> drawRetroVhs(canvas, sourceBitmap, w, h, minDim, fx, elapsedMs, tSec, strength.coerceAtMost(1f), buf)
        VisualEffectType.GLITCH_DISTORTION -> drawGlitchDistortion(canvas, sourceBitmap, w, h, minDim, fx, elapsedMs, tSec, strength.coerceAtMost(1f), buf)
    }
}

private fun drawFilmGrain(
    canvas: Canvas, w: Float, h: Float, elapsedMs: Long, fx: VisualEffectInstance, strength: Float, buf: VisualFxBuffer
) {
    val frameKey = (elapsedMs / 42L).toInt() + fx.seed
    val count = (140 + (strength * 360f).toInt()).coerceIn(100, 520)
    val grainSize = max(1.2f, min(w, h) * 0.0045f * (0.7f + fx.spread * 0.6f))
    for (i in 0 until count) {
        val x = fxHash01(frameKey, i, 0) * w
        val y = fxHash01(frameKey, i, 1) * h
        val luma = fxHash01(frameKey, i, 2)
        val bright = luma > 0.45f
        val col = if (bright) fx.colorArgb else 0xFF000000.toInt()
        val a = strength * (0.08f + abs(luma - 0.5f) * 0.28f)
        buf.paint.color = fxWithAlpha(col, a)
        canvas.drawRect(x, y, x + grainSize, y + grainSize, buf.paint)
    }
}

private fun drawVignette(
    canvas: Canvas, w: Float, h: Float, minDim: Float, fx: VisualEffectInstance, strength: Float, buf: VisualFxBuffer
) {
    val rad = max(w, h) * (0.72f - fx.spread * 0.16f).coerceIn(0.45f, 0.85f)
    val accentCol = fxWithAlpha(fx.accentColorArgb, strength * 0.16f)
    val edgeCol = fxWithAlpha(fx.colorArgb, (0.35f + strength * 0.62f).coerceIn(0f, 0.96f))
    buf.paint.shader = buf.getVignetteShader(w, h, rad, accentCol, edgeCol)
    canvas.drawRect(0f, 0f, w, h, buf.paint)
    buf.paint.shader = null
}

private fun drawChromaticSplit(
    canvas: Canvas, src: Bitmap?, w: Float, h: Float, minDim: Float,
    fx: VisualEffectInstance, tSec: Float, strength: Float, boldTriSplit: Boolean, buf: VisualFxBuffer,
    directionOverride: EffectDirection = fx.direction
) {
    val pulse = 0.7f + 0.3f * sin(tSec * (if (boldTriSplit) 3.8f else 1.8f))
    val shift = minDim * (if (boldTriSplit) 0.018f else 0.0085f) * strength * pulse * (0.6f + fx.spread * 0.6f)
    val dirX = if (directionOverride == EffectDirection.LEFT) -1f else 1f
    val dirY = when (directionOverride) {
        EffectDirection.UP -> -0.55f
        EffectDirection.DOWN -> 0.55f
        else -> 0.18f
    }

    if (src != null) {
        val snap = buf.obtainSnapshot(src)
        if (snap != null) {
            val alpha = ((if (boldTriSplit) 155f else 115f) * strength.coerceAtMost(1f)).toInt().coerceIn(0, 220)
            buf.addPaint.alpha = alpha
            buf.addPaint.colorFilter = buf.redFilter
            canvas.drawBitmap(snap, shift * dirX, shift * dirY, buf.addPaint)
            buf.addPaint.colorFilter = if (boldTriSplit) buf.blueFilter else buf.cyanFilter
            canvas.drawBitmap(snap, -shift * dirX, -shift * dirY, buf.addPaint)
            if (boldTriSplit) {
                buf.addPaint.colorFilter = buf.greenFilter
                buf.addPaint.alpha = (alpha * 0.55f).toInt()
                canvas.drawBitmap(snap, 0f, shift * 0.45f, buf.addPaint)
            }
            buf.addPaint.colorFilter = null
            buf.addPaint.alpha = 255
            return
        }
    }
    // Graceful edge tint fallback if no source bitmap exists
    buf.paint.shader = LinearGradient(0f, 0f, w, 0f, fxWithAlpha(fx.colorArgb, strength * 0.25f), fxWithAlpha(fx.accentColorArgb, strength * 0.25f), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, buf.paint)
    buf.paint.shader = null
}

private fun drawMotionBlur(
    canvas: Canvas, src: Bitmap?, w: Float, h: Float, minDim: Float,
    fx: VisualEffectInstance, strength: Float, buf: VisualFxBuffer
) {
    if (src == null) return
    val snap = buf.obtainSnapshot(src) ?: return
    val (dx, dy) = when (fx.direction) {
        EffectDirection.LEFT -> -1f to 0f
        EffectDirection.UP -> 0f to -1f
        EffectDirection.DOWN -> 0f to 1f
        else -> 1f to 0f
    }
    val maxDist = minDim * 0.045f * strength * (0.5f + fx.spread * 0.7f)
    val taps = 4
    buf.filterPaint.colorFilter = null
    for (i in 1..taps) {
        val frac = i.toFloat() / taps
        buf.filterPaint.alpha = ((1f - frac * 0.72f) * 85f * strength).toInt().coerceIn(8, 120)
        canvas.drawBitmap(snap, dx * maxDist * frac, dy * maxDist * frac, buf.filterPaint)
        canvas.drawBitmap(snap, -dx * maxDist * frac * 0.45f, -dy * maxDist * frac * 0.45f, buf.filterPaint)
    }
    buf.filterPaint.alpha = 255
}

private fun drawGlowPass(
    canvas: Canvas, src: Bitmap?, w: Float, h: Float, minDim: Float,
    fx: VisualEffectInstance, strength: Float, buf: VisualFxBuffer
) {
    val gStrength = (0.35f + fx.glowStrength * 0.65f) * strength
    if (src != null) {
        val bloom = buf.obtainBloom(src, divisor = 8)
        if (bloom != null) {
            buf.srcRect.set(0, 0, bloom.width, bloom.height)
            buf.dstRect.set(0f, 0f, w, h)
            buf.screenPaint.alpha = (gStrength * 145f).toInt().coerceIn(0, 210)
            canvas.drawBitmap(bloom, buf.srcRect, buf.dstRect, buf.screenPaint)
            buf.screenPaint.alpha = 255
        }
    }
    val rad = max(w, h) * 0.62f
    buf.paint.shader = RadialGradient(w * 0.5f, h * 0.5f, rad, fxWithAlpha(fx.colorArgb, gStrength * 0.34f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, buf.paint)
    buf.paint.shader = null
}

private fun drawBloomPass(
    canvas: Canvas, src: Bitmap?, w: Float, h: Float, minDim: Float,
    fx: VisualEffectInstance, strength: Float, buf: VisualFxBuffer
) {
    val bStrength = (0.4f + fx.glowStrength * 0.6f) * strength
    if (src != null) {
        val bloomA = buf.obtainBloom(src, divisor = 10)
        if (bloomA != null) {
            buf.srcRect.set(0, 0, bloomA.width, bloomA.height)
            val expand = minDim * 0.015f * bStrength
            buf.dstRect.set(-expand, -expand, w + expand, h + expand)
            buf.addPaint.colorFilter = null
            buf.addPaint.alpha = (bStrength * 125f).toInt().coerceIn(0, 190)
            canvas.drawBitmap(bloomA, buf.srcRect, buf.dstRect, buf.addPaint)
            buf.dstRect.set(0f, 0f, w, h)
            buf.addPaint.alpha = (bStrength * 95f).toInt().coerceIn(0, 160)
            canvas.drawBitmap(bloomA, buf.srcRect, buf.dstRect, buf.addPaint)
            buf.addPaint.alpha = 255
            return
        }
    }
    // Fallback luminous haze
    buf.paint.shader = RadialGradient(w * 0.5f, h * 0.5f, max(w, h) * 0.55f, fxWithAlpha(fx.colorArgb, bStrength * 0.30f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, buf.paint)
    buf.paint.shader = null
}

private fun drawLensFlare(
    canvas: Canvas, w: Float, h: Float, minDim: Float,
    fx: VisualEffectInstance, tSec: Float, strength: Float, buf: VisualFxBuffer
) {
    val fxX = w * (0.25f + 0.5f * (0.5f + 0.5f * sin(tSec * 0.45f)))
    val fxY = h * (0.28f + 0.2f * cos(tSec * 0.35f))
    val flareR = minDim * (0.26f + fx.spread * 0.14f)
    val a = strength * (0.55f + fx.glowStrength * 0.45f)

    // Main sun star glow
    buf.paint.shader = RadialGradient(fxX, fxY, flareR, intArrayOf(fxWithAlpha(0xFFFFFFFF.toInt(), a * 0.85f), fxWithAlpha(fx.colorArgb, a * 0.48f), Color.TRANSPARENT), floatArrayOf(0f, 0.28f, 1f), Shader.TileMode.CLAMP)
    canvas.drawCircle(fxX, fxY, flareR, buf.paint)

    // Anamorphic horizontal streak
    val streakH = max(2f, minDim * 0.018f)
    buf.paint.shader = LinearGradient(0f, fxY, w, fxY, intArrayOf(Color.TRANSPARENT, fxWithAlpha(fx.accentColorArgb, a * 0.55f), fxWithAlpha(0xFFFFFFFF.toInt(), a * 0.72f), fxWithAlpha(fx.colorArgb, a * 0.55f), Color.TRANSPARENT), floatArrayOf(0f, 0.32f, 0.5f, 0.68f, 1f), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, fxY - streakH, w, fxY + streakH, buf.paint)
    buf.paint.shader = null

    // Secondary bokeh ghosts along opposite diagonal
    val cx = w * 0.5f; val cy = h * 0.5f
    val vx = cx - fxX; val vy = cy - fxY
    val ghostFracs = floatArrayOf(0.45f, 0.9f, 1.35f)
    for ((idx, g) in ghostFracs.withIndex()) {
        val gx = cx + vx * g
        val gy = cy + vy * g
        val gr = minDim * (0.045f + idx * 0.025f)
        buf.paint.color = fxWithAlpha(if (idx % 2 == 0) fx.accentColorArgb else fx.colorArgb, a * (0.28f - idx * 0.06f))
        canvas.drawCircle(gx, gy, gr, buf.paint)
    }
}

private fun drawRadialBlur(
    canvas: Canvas, src: Bitmap?, w: Float, h: Float,
    fx: VisualEffectInstance, strength: Float, buf: VisualFxBuffer
) {
    if (src == null) return
    val snap = buf.obtainSnapshot(src) ?: return
    val cx = w * 0.5f; val cy = h * 0.5f
    buf.srcRect.set(0, 0, snap.width, snap.height)
    buf.filterPaint.colorFilter = null
    val steps = 4
    for (i in 1..steps) {
        val zoom = 1f + i * 0.024f * strength * (0.6f + fx.spread * 0.6f)
        val nw = w * zoom; val nh = h * zoom
        buf.dstRect.set(cx - nw * 0.5f, cy - nh * 0.5f, cx + nw * 0.5f, cy + nh * 0.5f)
        buf.filterPaint.alpha = ((1f - i / (steps + 1f)) * 75f * strength).toInt().coerceIn(8, 110)
        canvas.drawBitmap(snap, buf.srcRect, buf.dstRect, buf.filterPaint)
    }
    buf.filterPaint.alpha = 255
}

private fun drawLightStreaks(
    canvas: Canvas, w: Float, h: Float, minDim: Float,
    fx: VisualEffectInstance, tSec: Float, strength: Float, buf: VisualFxBuffer
) {
    val count = 4
    canvas.save()
    canvas.translate(w * 0.5f, h * 0.5f)
    canvas.rotate(-22f)
    val span = max(w, h) * 1.4f
    for (i in 0 until count) {
        val r0 = fxHash01(fx.seed, i, 0)
        val yNorm = ((tSec * (0.24f + r0 * 0.22f) + r0) % 1f) * 2f - 1f
        val cy = yNorm * span * 0.5f
        val bandH = minDim * (0.045f + r0 * 0.055f) * (0.5f + fx.spread * 0.6f)
        val col = if (i % 2 == 0) fx.colorArgb else fx.accentColorArgb
        buf.paint.shader = LinearGradient(0f, cy - bandH, 0f, cy + bandH, intArrayOf(Color.TRANSPARENT, fxWithAlpha(col, strength * 0.42f * (0.6f + fx.glowStrength * 0.4f)), Color.TRANSPARENT), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(-span * 0.6f, cy - bandH, span * 0.6f, cy + bandH, buf.paint)
    }
    buf.paint.shader = null
    canvas.restore()
}

private fun drawScanlines(
    canvas: Canvas, w: Float, h: Float, fx: VisualEffectInstance, tSec: Float, strength: Float, buf: VisualFxBuffer,
    lineBaseColor: Int = fx.colorArgb,
    accentBaseColor: Int = fx.accentColorArgb
) {
    val step = max(3f, h / 120f)
    val lineCol = fxWithAlpha(lineBaseColor, (0.14f + strength * 0.36f).coerceIn(0f, 0.55f))
    buf.paint.color = lineCol
    var y = 0f
    while (y < h) {
        canvas.drawRect(0f, y, w, y + step * 0.45f, buf.paint)
        y += step
    }
    // Subtle rolling sync highlight bar
    val rollY = ((tSec * 0.25f) % 1f) * h
    val barH = h * 0.06f
    buf.paint.shader = LinearGradient(0f, rollY - barH, 0f, rollY + barH, intArrayOf(Color.TRANSPARENT, fxWithAlpha(accentBaseColor, strength * 0.16f), Color.TRANSPARENT), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, rollY - barH, w, rollY + barH, buf.paint)
    buf.paint.shader = null
}

private fun drawRetroVhs(
    canvas: Canvas, src: Bitmap?, w: Float, h: Float, minDim: Float,
    fx: VisualEffectInstance, elapsedMs: Long, tSec: Float, strength: Float, buf: VisualFxBuffer
) {
    // 1. Subtle warm color bleed + RGB shift (zero fx.copy() allocation)
    drawChromaticSplit(canvas, src, w, h, minDim, fx, tSec, strength * 0.62f, boldTriSplit = false, buf, directionOverride = EffectDirection.RIGHT)
    // 2. Scanlines (zero fx.copy() allocation)
    drawScanlines(canvas, w, h, fx, tSec, strength * 0.55f, buf, lineBaseColor = 0xFF000000.toInt(), accentBaseColor = 0xFFFFFFFF.toInt())
    // 3. VHS tracking tear bands near bottom / drifting bar
    val tick = (elapsedMs / 95L).toInt() + fx.seed
    val tearCount = 3
    if (src != null) {
        val snap = buf.obtainSnapshot(src)
        if (snap != null) {
            for (i in 0 until tearCount) {
                val bandY = (fxHash01(tick, i, 0) * h).toInt().coerceIn(0, max(0, src.height - 6))
                val bandH = (minDim * (0.015f + fxHash01(tick, i, 1) * 0.03f)).toInt().coerceIn(4, src.height - bandY)
                val shiftX = (fxHash01(tick, i, 2) - 0.5f) * w * 0.06f * strength
                buf.srcRect.set(0, bandY, src.width, bandY + bandH)
                buf.dstRect.set(shiftX, bandY.toFloat(), w + shiftX, (bandY + bandH).toFloat())
                canvas.drawBitmap(snap, buf.srcRect, buf.dstRect, buf.filterPaint)
            }
        }
    }
    // 4. Head-switch noise strip along bottom edge
    val bottomH = max(4f, h * 0.025f)
    buf.paint.color = fxWithAlpha(0xFFFFFFFF.toInt(), strength * 0.2f)
    for (i in 0 until 18) {
        val sx = fxHash01(tick, i, 5) * w
        val sw = w * (0.03f + fxHash01(tick, i, 6) * 0.08f)
        canvas.drawRect(sx, h - bottomH, sx + sw, h, buf.paint)
    }
}

private fun drawGlitchDistortion(
    canvas: Canvas, src: Bitmap?, w: Float, h: Float, minDim: Float,
    fx: VisualEffectInstance, elapsedMs: Long, tSec: Float, strength: Float, buf: VisualFxBuffer
) {
    val tick = (elapsedMs / 75L).toInt() + fx.seed
    val activeBurst = fxHash01(tick / 3, 9, 1) > (0.52f - strength * 0.35f)
    if (!activeBurst) return

    val slices = (3 + (strength * 5f).toInt()).coerceIn(2, 9)
    if (src != null) {
        val snap = buf.obtainSnapshot(src)
        if (snap != null) {
            for (i in 0 until slices) {
                val bandY = (fxHash01(tick, i, 0) * h).toInt().coerceIn(0, max(0, src.height - 6))
                val bandH = (minDim * (0.02f + fxHash01(tick, i, 1) * 0.06f)).toInt().coerceIn(4, src.height - bandY)
                val shiftX = (fxHash01(tick, i, 2) - 0.5f) * w * 0.14f * strength * (0.5f + fx.randomness * 0.7f)
                buf.srcRect.set(0, bandY, src.width, bandY + bandH)
                buf.dstRect.set(shiftX, bandY.toFloat(), w + shiftX, (bandY + bandH).toFloat())
                canvas.drawBitmap(snap, buf.srcRect, buf.dstRect, buf.filterPaint)
            }
        }
    }
    // High-contrast RGB accent glitch bars
    for (i in 0 until 4) {
        val y = fxHash01(tick, i, 4) * h
        val barH = max(2f, minDim * 0.009f * (1f + fxHash01(tick, i, 5)))
        val x = fxHash01(tick, i, 6) * w * 0.6f
        val barW = w * (0.15f + fxHash01(tick, i, 7) * 0.45f)
        buf.paint.color = fxWithAlpha(if (i % 2 == 0) fx.colorArgb else fx.accentColorArgb, strength * 0.52f)
        canvas.drawRect(x, y, x + barW, y + barH, buf.paint)
    }
}
