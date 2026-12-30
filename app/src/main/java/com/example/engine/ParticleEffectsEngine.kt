package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.AudioFrameMetrics
import com.example.model.EffectDirection
import com.example.model.ParticleCategory
import com.example.model.ParticleEffectInstance
import com.example.model.ParticleEffectType
import com.example.model.createDefaultParticleEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private class ParticleScratch {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    val path = Path()
    val rect = RectF()
    val glowMatrix = Matrix()
    val unitGlowShader = RadialGradient(0f, 0f, 1f, Color.WHITE, Color.TRANSPARENT, Shader.TileMode.CLAMP)
    private val colorFilterCache = HashMap<Int, PorterDuffColorFilter>(64)
    val electricX = FloatArray(28)
    val electricY = FloatArray(28)
    var thumbBgShader: LinearGradient? = null
    var thumbW = -1f
    var thumbH = -1f
    var thumbTop = 0
    var thumbBot = 0

    fun getTintFilter(colorArgb: Int): PorterDuffColorFilter {
        // Quantize RGB slightly when cache grows large to bound memory deterministically
        val existing = colorFilterCache[colorArgb]
        if (existing != null) return existing
        if (colorFilterCache.size >= 192) {
            colorFilterCache.clear()
        }
        val created = PorterDuffColorFilter(colorArgb, PorterDuff.Mode.SRC_IN)
        colorFilterCache[colorArgb] = created
        return created
    }

    fun getThumbShader(w: Float, h: Float, topCol: Int, botCol: Int): LinearGradient {
        val existing = thumbBgShader
        if (existing != null && thumbW == w && thumbH == h && thumbTop == topCol && thumbBot == botCol) {
            return existing
        }
        val created = LinearGradient(0f, 0f, w, h, topCol, botCol, Shader.TileMode.CLAMP)
        thumbBgShader = created
        thumbW = w
        thumbH = h
        thumbTop = topCol
        thumbBot = botCol
        return created
    }

    fun drawRadialGlow(canvas: Canvas, x: Float, y: Float, radius: Float, colorRgb: Int, alpha01: Float) {
        val a = (alpha01.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        if (a <= 0 || radius <= 0.5f) return
        val rgb = 0xFF000000.toInt() or (colorRgb and 0x00FFFFFF)
        glowMatrix.setScale(radius, radius)
        glowMatrix.postTranslate(x, y)
        unitGlowShader.setLocalMatrix(glowMatrix)
        glowPaint.shader = unitGlowShader
        glowPaint.colorFilter = getTintFilter(rgb)
        glowPaint.alpha = a
        canvas.drawCircle(x, y, radius, glowPaint)
    }
}

private val threadLocalParticleScratch = ThreadLocal<ParticleScratch>()

private fun particleScratch(): ParticleScratch {
    var s = threadLocalParticleScratch.get()
    if (s == null) {
        s = ParticleScratch()
        threadLocalParticleScratch.set(s)
    }
    return s
}

/** Deterministic integer hash -> [0f, 1f] with zero heap allocations. */
private fun hash01(seed: Int, idx: Int, channel: Int): Float {
    var h = seed xor (idx * 374761393) xor (channel * 668265263)
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
}

private fun withAlpha(colorArgb: Int, alpha01: Float): Int {
    val a = (alpha01.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
    return (a shl 24) or (colorArgb and 0x00FFFFFF)
}

private fun mixColor(a: Int, b: Int, t: Float): Int {
    val f = t.coerceIn(0f, 1f)
    val ar = (a shr 16) and 0xFF
    val ag = (a shr 8) and 0xFF
    val ab = a and 0xFF
    val br = (b shr 16) and 0xFF
    val bg = (b shr 8) and 0xFF
    val bb = b and 0xFF
    return Color.rgb(
        (ar + (br - ar) * f).toInt().coerceIn(0, 255),
        (ag + (bg - ag) * f).toInt().coerceIn(0, 255),
        (ab + (bb - ab) * f).toInt().coerceIn(0, 255)
    )
}

private fun wrap01(v: Float): Float {
    val m = v % 1f
    return if (m < 0f) m + 1f else m
}

private fun dirX(dir: EffectDirection, hAngle: Float): Float = when (dir) {
    EffectDirection.UP, EffectDirection.DOWN -> 0f
    EffectDirection.LEFT -> -1f
    EffectDirection.RIGHT -> 1f
    EffectDirection.RADIAL_OUT, EffectDirection.SWIRL, EffectDirection.OMNIDIRECTIONAL -> cos(hAngle)
    EffectDirection.RADIAL_IN -> -cos(hAngle)
}

private fun dirY(dir: EffectDirection, hAngle: Float): Float = when (dir) {
    EffectDirection.UP -> -1f
    EffectDirection.DOWN -> 1f
    EffectDirection.LEFT, EffectDirection.RIGHT -> 0f
    EffectDirection.RADIAL_OUT, EffectDirection.SWIRL, EffectDirection.OMNIDIRECTIONAL -> sin(hAngle)
    EffectDirection.RADIAL_IN -> -sin(hAngle)
}

/**
 * Renders all active particle effects for the requested layer using deterministic
 * timeline math so Compose preview and 60fps MediaCodec MP4 export match frame-for-frame.
 */
fun drawParticleEffectsLayer(
    canvas: Canvas,
    timestampMs: Long,
    effects: List<ParticleEffectInstance>,
    audio: AudioFrameMetrics
) {
    if (effects.isEmpty()) return
    val w = canvas.width.toFloat()
    val h = canvas.height.toFloat()
    if (w <= 2f || h <= 2f) return
    val minDim = min(w, h)
    val scratch = particleScratch()

    for (effect in effects) {
        if (!effect.isActiveAt(timestampMs)) continue
        runCatching {
            renderSingleParticleEffect(canvas, w, h, minDim, effect, effect.localElapsedMs(timestampMs), audio, scratch)
        }
    }
}

/**
 * Draws a real live preview thumbnail for any particle effect type using the actual engine.
 */
fun drawParticleEffectThumbnail(
    canvas: Canvas,
    timestampMs: Long,
    type: ParticleEffectType,
    audio: AudioFrameMetrics
) {
    val w = canvas.width.toFloat()
    val h = canvas.height.toFloat()
    if (w <= 2f || h <= 2f) return
    val s = particleScratch()
    val (topCol, botCol) = when (type.category) {
        ParticleCategory.ATMOSPHERIC -> 0xFF1F1724.toInt() to 0xFF0E0D12.toInt()
        ParticleCategory.NATURE -> 0xFF121C22.toInt() to 0xFF0C1116.toInt()
        ParticleCategory.ENERGY -> 0xFF1E131D.toInt() to 0xFF0C0D12.toInt()
        ParticleCategory.MUSIC_RHYTHM -> 0xFF19122B.toInt() to 0xFF0D0B14.toInt()
        ParticleCategory.CINEMATIC -> 0xFF19171A.toInt() to 0xFF0B0B0F.toInt()
    }
    s.paint.shader = s.getThumbShader(w, h, topCol, botCol)
    canvas.drawRect(0f, 0f, w, h, s.paint)
    s.paint.shader = null

    val previewEffect = createDefaultParticleEffect(type).copy(
        particleCount = min(type.defaultCount, 34),
        intensity = 0.9f,
        opacity = 0.95f
    )
    canvas.save()
    canvas.clipRect(0f, 0f, w, h)
    renderSingleParticleEffect(canvas, w, h, min(w, h), previewEffect, timestampMs, audio, s)
    canvas.restore()
}

private fun renderSingleParticleEffect(
    canvas: Canvas,
    w: Float,
    h: Float,
    minDim: Float,
    fx: ParticleEffectInstance,
    elapsedMs: Long,
    audio: AudioFrameMetrics,
    s: ParticleScratch
) {
    val tSec = (elapsedMs / 1000f) * fx.speed.coerceIn(0.05f, 3.5f)
    val bandValue = if (fx.audioReactive) audio.valueForBand(fx.audioBand) * fx.audioSensitivity else 0f
    val beatBoost = if (fx.audioReactive) audio.beatPulse * fx.audioSensitivity else 0f
    val reactiveScale = 1f + bandValue * 0.45f + beatBoost * 0.4f
    val masterAlpha = (fx.opacity * fx.intensity * (1f + beatBoost * 0.3f)).coerceIn(0f, 1f)
    if (masterAlpha <= 0.01f) return

    val count = (fx.particleCount * fx.density).toInt().coerceIn(2, 220)
    val spread = fx.spread.coerceIn(0.1f, 1f)
    val randAmt = fx.randomness.coerceIn(0f, 1f)
    val sizeUnit = (minDim / 100f) * fx.sizeScale.coerceIn(0.25f, 3.0f)
    val cx = w * 0.5f
    val cy = h * 0.5f

    s.paint.shader = null
    s.glowPaint.shader = null
    s.strokePaint.shader = null

    when (fx.type) {
        ParticleEffectType.FLOATING_DUST -> drawFloatingDust(canvas, w, h, count, tSec, sizeUnit, fx, spread, randAmt, masterAlpha, reactiveScale, s)
        ParticleEffectType.SOFT_BOKEH -> drawBokehOrOrbs(canvas, w, h, count, tSec, sizeUnit * 3.8f, fx, spread, randAmt, masterAlpha * 0.58f, reactiveScale, brightCore = false, s)
        ParticleEffectType.AMBIENT_GLOW -> drawAmbientGlow(canvas, w, h, minDim, count.coerceAtMost(10), tSec, fx, spread, masterAlpha * 0.55f, reactiveScale, s)
        ParticleEffectType.LIGHT_LEAKS -> drawLightLeaks(canvas, w, h, minDim, count.coerceAtMost(8), tSec, fx, masterAlpha * 0.6f, reactiveScale, s)
        ParticleEffectType.FLOATING_ORBS -> drawBokehOrOrbs(canvas, w, h, count.coerceAtMost(48), tSec, sizeUnit * 2.2f, fx, spread, randAmt, masterAlpha * 0.85f, reactiveScale, brightCore = true, s)

        ParticleEffectType.RAIN -> drawRain(canvas, w, h, count, tSec, sizeUnit, fx, spread, randAmt, masterAlpha, reactiveScale, s)
        ParticleEffectType.SNOWFALL -> drawSnowfall(canvas, w, h, count, tSec, sizeUnit, fx, spread, randAmt, masterAlpha, reactiveScale, s)
        ParticleEffectType.FALLING_LEAVES -> drawFallingOrganic(canvas, w, h, count.coerceAtMost(60), tSec, sizeUnit * 1.9f, fx, spread, randAmt, masterAlpha, isLeaf = true, s)
        ParticleEffectType.FIREFLIES -> drawFireflies(canvas, w, h, count.coerceAtMost(80), tSec, sizeUnit, fx, spread, randAmt, masterAlpha, reactiveScale, s)
        ParticleEffectType.PETALS -> drawFallingOrganic(canvas, w, h, count.coerceAtMost(70), tSec, sizeUnit * 1.75f, fx, spread, randAmt, masterAlpha, isLeaf = false, s)

        ParticleEffectType.SPARKS -> drawSparks(canvas, w, h, count, tSec, sizeUnit, fx, spread, randAmt, masterAlpha, reactiveScale, s)
        ParticleEffectType.ELECTRIC_PARTICLES -> drawElectricParticles(canvas, w, h, count.coerceAtMost(72), tSec, sizeUnit, fx, spread, randAmt, masterAlpha, reactiveScale, s)
        ParticleEffectType.ENERGY_BURST -> drawEnergyBurst(canvas, cx, cy, minDim, count, tSec, sizeUnit, fx, spread, randAmt, masterAlpha, beatBoost, s)
        ParticleEffectType.GLOWING_TRAILS -> drawGlowingTrails(canvas, w, h, count.coerceAtMost(32), tSec, sizeUnit, fx, spread, randAmt, masterAlpha, reactiveScale, s)
        ParticleEffectType.MAGIC_DUST -> drawMagicDust(canvas, w, h, count.coerceAtMost(96), tSec, sizeUnit, fx, spread, randAmt, masterAlpha, reactiveScale, s)

        ParticleEffectType.AUDIO_REACTIVE_PARTICLES -> drawAudioReactiveParticles(canvas, w, h, cx, cy, count, tSec, sizeUnit, fx, spread, randAmt, masterAlpha, audio, s)
        ParticleEffectType.BEAT_PULSE -> drawBeatPulseRings(canvas, cx, cy, minDim, count.coerceAtMost(12), tSec, fx, masterAlpha, audio, s)
        ParticleEffectType.RHYTHM_WAVES -> drawRhythmWaves(canvas, w, h, count.coerceAtMost(10), tSec, sizeUnit, fx, masterAlpha, audio, s)
        ParticleEffectType.SPECTRUM_PARTICLES -> drawSpectrumParticles(canvas, w, h, count, tSec, sizeUnit, fx, spread, masterAlpha, audio, s)
        ParticleEffectType.BASS_IMPACT -> drawBassImpact(canvas, cx, cy, minDim, count.coerceAtMost(72), tSec, sizeUnit, fx, spread, masterAlpha, audio, s)

        ParticleEffectType.SMOKE -> drawSmokeOrFog(canvas, w, h, count.coerceAtMost(28), tSec, sizeUnit * 8.5f, fx, spread, randAmt, masterAlpha * 0.42f, isFog = false, s)
        ParticleEffectType.FOG -> drawSmokeOrFog(canvas, w, h, count.coerceAtMost(18), tSec, sizeUnit * 11f, fx, spread, randAmt, masterAlpha * 0.36f, isFog = true, s)
        ParticleEffectType.STARFIELD -> drawStarfield(canvas, w, h, cx, cy, count, tSec, sizeUnit, fx, randAmt, masterAlpha, reactiveScale, s)
        ParticleEffectType.LIGHT_RAYS -> drawLightRays(canvas, w, h, minDim, count.coerceAtMost(12), tSec, fx, masterAlpha * 0.48f, reactiveScale, s)
        ParticleEffectType.CINEMATIC_EMBERS -> drawCinematicEmbers(canvas, w, h, count, tSec, sizeUnit, fx, spread, randAmt, masterAlpha, reactiveScale, s)
    }
}

private fun drawGlowCircle(canvas: Canvas, x: Float, y: Float, r: Float, color: Int, alpha: Float, glowStrength: Float, s: ParticleScratch) {
    if (glowStrength > 0.05f && r > 0.5f) {
        val gr = r * (2.2f + glowStrength * 2.8f)
        s.drawRadialGlow(canvas, x, y, gr, color, alpha * glowStrength * 0.55f)
    }
    s.paint.color = withAlpha(color, alpha)
    canvas.drawCircle(x, y, r.coerceAtLeast(0.6f), s.paint)
}

private fun drawFloatingDust(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    val cx = w * 0.5f; val cy = h * 0.5f
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1); val r2 = hash01(fx.seed, i, 2)
        val angle = r2 * 2f * PI.toFloat()
        val dx = dirX(fx.direction, angle)
        val dy = dirY(fx.direction, angle)
        val vel = 0.04f + r2 * 0.07f * (0.4f + randAmt * 0.8f)
        val px = wrap01(r0 + dx * tSec * vel + sin(tSec * (0.5f + r1) + i) * 0.025f * randAmt)
        val py = wrap01(r1 + dy * tSec * vel + cos(tSec * (0.4f + r0) + i) * 0.02f * randAmt)
        val x = cx + (px - 0.5f) * w * spread
        val y = cy + (py - 0.5f) * h * spread
        val twinkle = 0.55f + 0.45f * sin(tSec * (1.2f + r2 * 2f) + i * 1.7f).toFloat()
        val rad = sizeUnit * (0.35f + r2 * 0.85f) * reactiveScale
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, r1)
        drawGlowCircle(canvas, x, y, rad, col, alpha * twinkle * 0.8f, fx.glowStrength * 0.7f, s)
    }
}

private fun drawBokehOrOrbs(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, baseR: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, reactiveScale: Float, brightCore: Boolean, s: ParticleScratch
) {
    val cx = w * 0.5f; val cy = h * 0.5f
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1); val r2 = hash01(fx.seed, i, 2)
        val angle = r2 * 2f * PI.toFloat()
        val dx = dirX(fx.direction, angle)
        val dy = dirY(fx.direction, angle)
        val vel = 0.025f + r2 * 0.045f
        val x = cx + (wrap01(r0 + dx * tSec * vel + sin(tSec * 0.4f + i) * 0.03f * randAmt) - 0.5f) * w * spread
        val y = cy + (wrap01(r1 + dy * tSec * vel + cos(tSec * 0.35f + i) * 0.03f * randAmt) - 0.5f) * h * spread
        val pulse = 0.72f + 0.28f * sin(tSec * (0.9f + r1) + i).toFloat()
        val r = (baseR * (0.55f + r2 * 0.9f) * pulse * reactiveScale).coerceAtLeast(2f)
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, r0)
        if (brightCore) {
            s.drawRadialGlow(canvas, x, y, r * 2.1f, col, alpha * (0.5f + fx.glowStrength * 0.5f))
            s.paint.color = withAlpha(0xFFFFFFFF.toInt(), alpha * 0.9f)
            canvas.drawCircle(x, y, r * 0.32f, s.paint)
        } else {
            s.paint.color = withAlpha(col, alpha * (0.28f + 0.25f * pulse))
            canvas.drawCircle(x, y, r, s.paint)
            s.strokePaint.color = withAlpha(col, alpha * 0.42f)
            s.strokePaint.strokeWidth = max(1f, r * 0.08f)
            canvas.drawCircle(x, y, r, s.strokePaint)
        }
    }
}

private fun drawAmbientGlow(
    canvas: Canvas, w: Float, h: Float, minDim: Float, count: Int, tSec: Float,
    fx: ParticleEffectInstance, spread: Float, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1)
        val phase = tSec * (0.28f + r0 * 0.22f) + i * 1.9f
        val x = w * (0.5f + cos(phase) * 0.38f * spread)
        val y = h * (0.5f + sin(phase * 0.8f + r1 * 2f) * 0.36f * spread)
        val rad = minDim * (0.34f + r1 * 0.28f) * fx.sizeScale.coerceIn(0.4f, 1.8f) * reactiveScale
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, (i % 3) / 2f)
        s.drawRadialGlow(canvas, x, y, rad, col, alpha * (0.45f + fx.glowStrength * 0.45f))
    }
}

private fun drawLightLeaks(
    canvas: Canvas, w: Float, h: Float, minDim: Float, count: Int, tSec: Float,
    fx: ParticleEffectInstance, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0)
        val sweep = sin(tSec * (0.42f + r0 * 0.3f) + i * 2.1f).toFloat()
        val x = if (i % 2 == 0) w * (0.12f + sweep * 0.22f) else w * (0.88f + sweep * 0.22f)
        val y = h * (0.2f + r0 * 0.6f + cos(tSec * 0.3f + i) * 0.14f)
        val rad = minDim * (0.48f + r0 * 0.32f) * fx.sizeScale.coerceIn(0.5f, 1.8f) * reactiveScale
        val col = if (i % 2 == 0) fx.colorArgb else fx.accentColorArgb
        s.drawRadialGlow(canvas, x, y, rad, col, alpha * 0.65f)
    }
}

private fun drawRain(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    val slant = when (fx.direction) {
        EffectDirection.LEFT -> -0.35f
        EffectDirection.RIGHT -> 0.35f
        else -> 0.16f
    }
    s.strokePaint.strokeCap = Paint.Cap.ROUND
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1); val r2 = hash01(fx.seed, i, 2)
        val depth = 0.55f + r2 * 0.9f
        val fallSpeed = (0.75f + r2 * 0.7f) * (0.7f + randAmt * 0.6f)
        val yNorm = wrap01(r1 + tSec * fallSpeed)
        val xNorm = wrap01(r0 + yNorm * slant * 0.45f)
        val x = w * 0.5f + (xNorm - 0.5f) * w * (1f + spread * 0.25f)
        val y = yNorm * (h + 80f) - 40f
        val len = sizeUnit * (6f + depth * 9f) * reactiveScale
        s.strokePaint.strokeWidth = max(0.8f, sizeUnit * 0.32f * depth)
        s.strokePaint.color = withAlpha(mixColor(fx.colorArgb, fx.accentColorArgb, r2), alpha * (0.35f + 0.5f * depth / 1.45f))
        canvas.drawLine(x, y, x - slant * len, y - len, s.strokePaint)
    }
}

private fun drawSnowfall(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    val cx = w * 0.5f
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1); val r2 = hash01(fx.seed, i, 2)
        val depth = 0.45f + r2 * 1.1f
        val fallY = wrap01(r1 + tSec * (0.14f + r2 * 0.16f))
        val sway = sin(tSec * (1.1f + r0 * 1.2f) + i * 2.1f).toFloat() * 0.045f * (0.5f + randAmt)
        val x = cx + (wrap01(r0 + sway) - 0.5f) * w * spread
        val y = fallY * (h + 40f) - 20f
        val r = sizeUnit * (0.45f + depth * 0.65f) * reactiveScale
        drawGlowCircle(canvas, x, y, r, mixColor(fx.colorArgb, fx.accentColorArgb, r2 * 0.5f), alpha * (0.45f + 0.5f * (depth / 1.55f)), fx.glowStrength * 0.6f, s)
    }
}

private fun drawFallingOrganic(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, isLeaf: Boolean, s: ParticleScratch
) {
    val cx = w * 0.5f
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1); val r2 = hash01(fx.seed, i, 2)
        val yNorm = wrap01(r1 + tSec * (0.16f + r2 * 0.14f))
        val sway = sin(tSec * (1.3f + r0) + i * 1.7f).toFloat() * 0.06f * (0.5f + randAmt)
        val x = cx + (wrap01(r0 + sway) - 0.5f) * w * spread
        val y = yNorm * (h + 60f) - 30f
        val rot = (tSec * (55f + r2 * 70f) * if (i % 2 == 0) 1f else -1f) + r0 * 360f
        val sz = sizeUnit * (0.65f + r2 * 0.7f)
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(rot)
        canvas.scale(1f, 0.55f + 0.45f * abs(cos(tSec * 2f + i)))
        s.path.reset()
        if (isLeaf) {
            s.path.moveTo(0f, -sz)
            s.path.quadTo(sz * 0.85f, 0f, 0f, sz)
            s.path.quadTo(-sz * 0.85f, 0f, 0f, -sz)
        } else {
            s.path.moveTo(0f, sz * 0.7f)
            s.path.cubicTo(sz * 0.9f, sz * 0.2f, sz * 0.7f, -sz * 0.9f, 0f, -sz * 0.5f)
            s.path.cubicTo(-sz * 0.7f, -sz * 0.9f, -sz * 0.9f, sz * 0.2f, 0f, sz * 0.7f)
        }
        s.path.close()
        s.paint.color = withAlpha(mixColor(fx.colorArgb, fx.accentColorArgb, r2), alpha * 0.9f)
        canvas.drawPath(s.path, s.paint)
        canvas.restore()
    }
}

private fun drawFireflies(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    val cx = w * 0.5f; val cy = h * 0.5f
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1); val r2 = hash01(fx.seed, i, 2)
        val wanderX = sin(tSec * (0.65f + r0 * 0.7f) + i * 2.3f).toFloat() * 0.14f * (0.5f + randAmt)
        val wanderY = cos(tSec * (0.55f + r1 * 0.65f) + i * 1.9f).toFloat() * 0.12f * (0.5f + randAmt)
        val x = cx + ((r0 - 0.5f) * spread + wanderX) * w
        val y = cy + ((r1 - 0.5f) * spread + wanderY) * h
        val blink = 0.2f + 0.8f * max(0f, sin(tSec * (1.8f + r2 * 2.6f) + i * 3.1f).toFloat())
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, r2 * 0.45f)
        drawGlowCircle(canvas, x, y, sizeUnit * (0.55f + r2 * 0.55f) * reactiveScale, col, alpha * blink, max(0.5f, fx.glowStrength), s)
    }
}

private fun drawSparks(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    val cx = w * 0.5f; val cy = h * 0.5f
    s.strokePaint.strokeCap = Paint.Cap.ROUND
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1); val r2 = hash01(fx.seed, i, 2)
        val angle = r2 * 2f * PI.toFloat()
        val dx = dirX(fx.direction, angle)
        val dy = dirY(fx.direction, angle)
        val life = wrap01(r1 + tSec * (0.55f + r2 * 0.65f))
        val fade = sin(life * PI.toFloat())
        val px = wrap01(r0 + dx * life * 0.8f + sin(life * 8f + i) * 0.03f * randAmt)
        val py = wrap01(0.95f + dy * life * 0.9f)
        val x = cx + (px - 0.5f) * w * spread
        val y = cy + (py - 0.5f) * h * spread
        val trailLen = sizeUnit * (3.2f + r2 * 4.5f) * reactiveScale
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, life)
        s.strokePaint.strokeWidth = max(1f, sizeUnit * 0.45f)
        s.strokePaint.color = withAlpha(col, alpha * fade)
        canvas.drawLine(x, y, x - dx * trailLen, y - dy * trailLen, s.strokePaint)
        drawGlowCircle(canvas, x, y, sizeUnit * 0.42f * reactiveScale, col, alpha * fade, fx.glowStrength, s)
    }
}

private fun drawElectricParticles(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    val cx = w * 0.5f; val cy = h * 0.5f
    val stepKey = (tSec * 14f).toInt()
    s.strokePaint.strokeCap = Paint.Cap.ROUND
    val nodes = min(count, 28)
    val ptsX = s.electricX
    val ptsY = s.electricY
    for (i in 0 until nodes) {
        val r0 = hash01(fx.seed + stepKey / 2, i, 0); val r1 = hash01(fx.seed + stepKey / 2, i, 1)
        ptsX[i] = cx + (r0 - 0.5f) * w * spread * 0.9f
        ptsY[i] = cy + (r1 - 0.5f) * h * spread * 0.9f
        drawGlowCircle(canvas, ptsX[i], ptsY[i], sizeUnit * 0.55f * reactiveScale, fx.colorArgb, alpha, fx.glowStrength, s)
    }
    for (i in 0 until nodes - 1) {
        val dx = ptsX[i + 1] - ptsX[i]; val dy = ptsY[i + 1] - ptsY[i]
        val dist = sqrt(dx * dx + dy * dy)
        if (dist < min(w, h) * (0.28f + randAmt * 0.16f)) {
            val midX = (ptsX[i] + ptsX[i + 1]) * 0.5f + (hash01(fx.seed + stepKey, i, 3) - 0.5f) * sizeUnit * 6f
            val midY = (ptsY[i] + ptsY[i + 1]) * 0.5f + (hash01(fx.seed + stepKey, i, 4) - 0.5f) * sizeUnit * 6f
            s.path.reset()
            s.path.moveTo(ptsX[i], ptsY[i])
            s.path.lineTo(midX, midY)
            s.path.lineTo(ptsX[i + 1], ptsY[i + 1])
            s.strokePaint.strokeWidth = max(1f, sizeUnit * 0.35f)
            s.strokePaint.color = withAlpha(mixColor(fx.colorArgb, fx.accentColorArgb, (i % 2).toFloat()), alpha * 0.8f)
            canvas.drawPath(s.path, s.strokePaint)
        }
    }
}

private fun drawEnergyBurst(
    canvas: Canvas, cx: Float, cy: Float, minDim: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, beatBoost: Float, s: ParticleScratch
) {
    val cycle = wrap01(tSec * 0.55f)
    val fade = (1f - cycle).coerceIn(0f, 1f)
    val maxRad = minDim * 0.58f * spread
    val ringRad = maxRad * cycle * (1f + beatBoost * 0.25f)
    s.strokePaint.strokeWidth = max(1.5f, sizeUnit * 1.1f * fade)
    s.strokePaint.color = withAlpha(fx.accentColorArgb, alpha * fade * 0.7f)
    canvas.drawCircle(cx, cy, ringRad.coerceAtLeast(1f), s.strokePaint)
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1)
        val angle = (i.toFloat() / count) * 2f * PI.toFloat() + (r0 - 0.5f) * randAmt * 0.7f
        val d = maxRad * wrap01(cycle + r1 * 0.25f) * (0.45f + r1 * 0.65f)
        val x = cx + cos(angle) * d
        val y = cy + sin(angle) * d
        drawGlowCircle(canvas, x, y, sizeUnit * (0.5f + r0 * 0.65f) * (0.5f + fade), mixColor(fx.colorArgb, fx.accentColorArgb, r1), alpha * fade, fx.glowStrength, s)
    }
}

private fun drawGlowingTrails(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    s.strokePaint.strokeCap = Paint.Cap.ROUND
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1)
        val headT = wrap01(r0 + tSec * (0.28f + r1 * 0.26f))
        s.path.reset()
        val segs = 12
        for (k in 0..segs) {
            val u = headT - k * 0.018f * reactiveScale
            val x = u * w
            val y = h * (0.5f + (r1 - 0.5f) * spread * 0.85f + sin(u * 9f + i * 1.4f) * 0.09f * (0.5f + randAmt))
            if (k == 0) s.path.moveTo(x, y) else s.path.lineTo(x, y)
        }
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, r1)
        s.strokePaint.strokeWidth = max(1.5f, sizeUnit * 0.9f)
        s.strokePaint.color = withAlpha(col, alpha * 0.72f)
        canvas.drawPath(s.path, s.strokePaint)
        val hx = headT * w
        val hy = h * (0.5f + (r1 - 0.5f) * spread * 0.85f + sin(headT * 9f + i * 1.4f) * 0.09f * (0.5f + randAmt))
        drawGlowCircle(canvas, hx, hy, sizeUnit * 0.75f * reactiveScale, col, alpha, max(0.5f, fx.glowStrength), s)
    }
}

private fun drawMagicDust(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    val cx = w * 0.5f; val cy = h * 0.5f
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1); val r2 = hash01(fx.seed, i, 2)
        val angle = tSec * (0.28f + r2 * 0.35f) * (if (i % 2 == 0) 1f else -1f) + r0 * 2f * PI.toFloat()
        val orbit = (0.1f + r1 * 0.44f) * spread
        val x = cx + cos(angle) * w * orbit
        val y = cy + sin(angle) * h * orbit + sin(tSec * 1.5f + i) * sizeUnit * 2f * randAmt
        val twinkle = 0.25f + 0.75f * max(0f, sin(tSec * (2.6f + r2 * 3f) + i * 2.1f).toFloat())
        val r = sizeUnit * (0.75f + r2 * 0.9f) * twinkle * reactiveScale
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, r0)
        // Four-point star sparkle
        s.path.reset()
        s.path.moveTo(x, y - r * 1.8f); s.path.lineTo(x + r * 0.35f, y - r * 0.35f)
        s.path.lineTo(x + r * 1.8f, y); s.path.lineTo(x + r * 0.35f, y + r * 0.35f)
        s.path.lineTo(x, y + r * 1.8f); s.path.lineTo(x - r * 0.35f, y + r * 0.35f)
        s.path.lineTo(x - r * 1.8f, y); s.path.lineTo(x - r * 0.35f, y - r * 0.35f)
        s.path.close()
        s.paint.color = withAlpha(col, alpha * twinkle)
        canvas.drawPath(s.path, s.paint)
        if (fx.glowStrength > 0.1f) {
            drawGlowCircle(canvas, x, y, r * 0.45f, col, alpha * twinkle * 0.7f, fx.glowStrength, s)
        }
    }
}

private fun drawAudioReactiveParticles(
    canvas: Canvas, w: Float, h: Float, cx: Float, cy: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, audio: AudioFrameMetrics, s: ParticleScratch
) {
    val energy = audio.valueForBand(fx.audioBand) * fx.audioSensitivity
    val boost = 1f + energy * 1.15f + audio.beatPulse * fx.audioSensitivity * 0.55f
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1); val r2 = hash01(fx.seed, i, 2)
        val angle = (i.toFloat() / count) * 2f * PI.toFloat() + tSec * (0.25f + r2 * 0.25f)
        val dist = min(w, h) * spread * (0.14f + 0.32f * wrap01(r1 + tSec * 0.18f * boost))
        val x = cx + cos(angle) * dist + (r0 - 0.5f) * sizeUnit * 3f * randAmt
        val y = cy + sin(angle) * dist
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, energy.coerceIn(0f, 1f))
        drawGlowCircle(canvas, x, y, sizeUnit * (0.5f + r2 * 0.7f) * boost, col, alpha * (0.4f + energy * 0.6f), fx.glowStrength, s)
    }
}

private fun drawBeatPulseRings(
    canvas: Canvas, cx: Float, cy: Float, minDim: Float, count: Int, tSec: Float,
    fx: ParticleEffectInstance, alpha: Float, audio: AudioFrameMetrics, s: ParticleScratch
) {
    val rings = count.coerceIn(2, 6)
    val pulse = audio.beatPulse * fx.audioSensitivity
    for (i in 0 until rings) {
        val phase = wrap01(tSec * 0.55f + i.toFloat() / rings)
        val radius = minDim * (0.1f + phase * 0.52f) * (1f + pulse * 0.25f)
        val fade = (1f - phase) * (0.45f + pulse * 0.55f)
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, i.toFloat() / rings)
        s.strokePaint.strokeWidth = max(2f, minDim * 0.012f * fx.sizeScale * (1f + pulse * 0.8f))
        s.strokePaint.color = withAlpha(col, alpha * fade)
        canvas.drawCircle(cx, cy, radius, s.strokePaint)
    }
}

private fun drawRhythmWaves(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, alpha: Float, audio: AudioFrameMetrics, s: ParticleScratch
) {
    val waves = count.coerceIn(2, 6)
    val amp = h * 0.08f * fx.sizeScale * (0.4f + audio.valueForBand(fx.audioBand) * fx.audioSensitivity * 1.15f)
    s.strokePaint.strokeCap = Paint.Cap.ROUND
    for (k in 0 until waves) {
        s.path.reset()
        val baseY = h * (0.5f + (k - (waves - 1) * 0.5f) * 0.09f)
        val steps = 40
        for (i in 0..steps) {
            val u = i.toFloat() / steps
            val spec = audio.spectrum[(u * 15f).toInt().coerceIn(0, 15)]
            val y = baseY + sin(u * 10f + tSec * (2.6f + k * 0.4f) + k) * amp * (0.5f + spec * 0.9f)
            if (i == 0) s.path.moveTo(u * w, y) else s.path.lineTo(u * w, y)
        }
        s.strokePaint.strokeWidth = max(1.5f, sizeUnit * 0.85f)
        s.strokePaint.color = withAlpha(mixColor(fx.colorArgb, fx.accentColorArgb, k.toFloat() / waves), alpha * (0.85f - k * 0.1f))
        canvas.drawPath(s.path, s.strokePaint)
    }
}

private fun drawSpectrumParticles(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, alpha: Float, audio: AudioFrameMetrics, s: ParticleScratch
) {
    val cols = 16
    val perCol = (count / cols).coerceIn(1, 8)
    val usableW = w * spread * 0.86f
    val startX = (w - usableW) * 0.5f
    val stepX = usableW / (cols - 1).coerceAtLeast(1)
    for (c in 0 until cols) {
        val x = startX + c * stepX
        val mag = audio.spectrum[c] * fx.audioSensitivity
        val maxH = h * 0.36f * mag.coerceIn(0.08f, 1.35f)
        for (r in 0 until perCol) {
            val frac = (r + 1).toFloat() / perCol
            val y = h * 0.88f - frac * maxH + sin(tSec * 4f + c + r) * sizeUnit * 0.3f
            val col = mixColor(fx.colorArgb, fx.accentColorArgb, frac)
            drawGlowCircle(canvas, x, y, sizeUnit * (0.65f + (1f - frac) * 0.35f), col, alpha * (0.45f + mag * 0.55f), fx.glowStrength * 0.8f, s)
        }
    }
}

private fun drawBassImpact(
    canvas: Canvas, cx: Float, cy: Float, minDim: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, alpha: Float, audio: AudioFrameMetrics, s: ParticleScratch
) {
    val bass = (audio.bass * 0.55f + audio.beatPulse * 0.85f) * fx.audioSensitivity
    val shockR = minDim * (0.14f + bass * 0.42f) * spread
    s.drawRadialGlow(canvas, cx, cy, shockR * 1.4f, fx.colorArgb, alpha * bass.coerceIn(0f, 0.85f) * 0.5f)
    s.strokePaint.strokeWidth = max(2f, sizeUnit * (0.9f + bass * 1.2f))
    s.strokePaint.color = withAlpha(fx.accentColorArgb, alpha * bass.coerceIn(0.15f, 1f))
    canvas.drawCircle(cx, cy, shockR, s.strokePaint)
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1)
        val angle = (i.toFloat() / count) * 2f * PI.toFloat() + sin(tSec * 0.4f) * 0.2f
        val d = shockR * (0.6f + r0 * 0.75f + r1 * 0.2f)
        drawGlowCircle(canvas, cx + cos(angle) * d, cy + sin(angle) * d, sizeUnit * (0.55f + bass * 0.6f), mixColor(fx.colorArgb, fx.accentColorArgb, r0), alpha * (0.3f + bass * 0.7f), fx.glowStrength, s)
    }
}

private fun drawSmokeOrFog(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, baseR: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, isFog: Boolean, s: ParticleScratch
) {
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1); val r2 = hash01(fx.seed, i, 2)
        val xNorm = if (isFog) wrap01(r0 + tSec * (0.04f + r2 * 0.04f)) else wrap01(r0 + sin(tSec * 0.4f + i) * 0.08f * (0.5f + randAmt))
        val yNorm = if (isFog) 0.58f + r1 * 0.40f else wrap01(1.05f - (r1 + tSec * (0.08f + r2 * 0.06f)))
        val x = w * 0.5f + (xNorm - 0.5f) * w * (spread + 0.35f)
        val y = yNorm * h
        val r = (baseR * (0.65f + r2 * 0.9f)).coerceAtLeast(12f)
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, r2 * 0.6f)
        s.drawRadialGlow(canvas, x, y, r, col, alpha * 0.55f)
    }
}

private fun drawStarfield(
    canvas: Canvas, w: Float, h: Float, cx: Float, cy: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, randAmt: Float, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1); val r2 = hash01(fx.seed, i, 2)
        val z = wrap01(r2 - tSec * (0.12f + r0 * 0.14f)).coerceAtLeast(0.05f)
        val sx = (r0 - 0.5f) / z * w * 0.42f + cx
        val sy = (r1 - 0.5f) / z * h * 0.42f + cy
        if (sx < -20f || sx > w + 20f || sy < -20f || sy > h + 20f) continue
        val twinkle = 0.65f + 0.35f * sin(tSec * (2.5f + r1 * 3f) * (0.5f + randAmt) + i).toFloat()
        val r = sizeUnit * ((1f - z) * 1.15f + 0.25f) * reactiveScale
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, r1 * 0.45f)
        drawGlowCircle(canvas, sx, sy, r, col, alpha * (1f - z * 0.7f) * twinkle, fx.glowStrength * 0.7f, s)
    }
}

private fun drawLightRays(
    canvas: Canvas, w: Float, h: Float, minDim: Float, count: Int, tSec: Float,
    fx: ParticleEffectInstance, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    val originX = w * 0.22f
    val originY = -h * 0.18f
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0)
        val sway = sin(tSec * (0.35f + r0 * 0.25f) + i * 1.4f).toFloat() * 0.08f
        val baseAngle = (0.32f + (i.toFloat() / count.coerceAtLeast(1)) * 0.95f + sway)
        val spreadAngle = (0.045f + r0 * 0.055f) * fx.sizeScale.coerceIn(0.4f, 1.8f) * reactiveScale
        val rayLen = max(w, h) * 1.6f
        s.path.reset()
        s.path.moveTo(originX, originY)
        s.path.lineTo(originX + cos(baseAngle - spreadAngle) * rayLen, originY + sin(baseAngle - spreadAngle) * rayLen)
        s.path.lineTo(originX + cos(baseAngle + spreadAngle) * rayLen, originY + sin(baseAngle + spreadAngle) * rayLen)
        s.path.close()
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, r0)
        s.glowPaint.shader = LinearGradient(originX, originY, originX + cos(baseAngle) * minDim * 1.3f, originY + sin(baseAngle) * minDim * 1.3f, withAlpha(col, alpha * 0.75f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawPath(s.path, s.glowPaint)
        s.glowPaint.shader = null
    }
}

private fun drawCinematicEmbers(
    canvas: Canvas, w: Float, h: Float, count: Int, tSec: Float, sizeUnit: Float,
    fx: ParticleEffectInstance, spread: Float, randAmt: Float, alpha: Float, reactiveScale: Float, s: ParticleScratch
) {
    val cx = w * 0.5f
    for (i in 0 until count) {
        val r0 = hash01(fx.seed, i, 0); val r1 = hash01(fx.seed, i, 1); val r2 = hash01(fx.seed, i, 2)
        val life = wrap01(r1 + tSec * (0.14f + r2 * 0.22f))
        val y = (1.06f - life * 1.15f) * h
        val x = cx + ((r0 - 0.5f) * spread + sin(tSec * (1.2f + r0) + i * 2.7f) * 0.055f * (0.5f + randAmt)) * w
        val flicker = 0.55f + 0.45f * sin(tSec * (6f + r2 * 5f) + i).toFloat()
        val fade = sin(life * PI.toFloat())
        val col = mixColor(fx.colorArgb, fx.accentColorArgb, flicker * 0.7f)
        drawGlowCircle(canvas, x, y, sizeUnit * (0.45f + r2 * 0.75f) * reactiveScale, col, alpha * fade * flicker, max(0.55f, fx.glowStrength), s)
    }
}
