package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.model.BackgroundMode
import com.example.model.CornerOverlayStyle
import com.example.model.HighlightRenderMode
import com.example.model.LyricBlock
import com.example.model.LyricFont
import com.example.model.LyricProjectState
import com.example.model.TextAnimationStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Caches Typeface instances from bundled res/font TTF files so both the 60fps Compose
 * preview canvas and the 60fps MediaCodec Surface exporter draw with zero allocation overhead.
 */
class LyricFontCache(private val context: Context) {
    private val cache = mutableMapOf<LyricFont, Typeface>()

    fun getTypeface(font: LyricFont): Typeface {
        return cache.getOrPut(font) {
            runCatching {
                ResourcesCompat.getFont(context, font.fontResId)
            }.getOrNull() ?: Typeface.DEFAULT
        }
    }
}

/**
 * Thread-local reusable offscreen scene buffer enabling authentic zero-allocation
 * rainy glass droplet refraction identically in live preview and 60fps MP4 export.
 */
class LyricRenderBuffer {
    private var bitmap: Bitmap? = null
    private var canvas: Canvas? = null
    private val matrix = Matrix()
    private val dropletPath = Path()
    private val arcRect = RectF()

    fun obtainCanvas(width: Int, height: Int): Pair<Bitmap, Canvas> {
        val current = bitmap
        if (current != null && !current.isRecycled && current.width == width && current.height == height) {
            current.eraseColor(Color.TRANSPARENT)
            return current to canvas!!
        }
        current?.recycle()
        val created = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val createdCanvas = Canvas(created)
        bitmap = created
        canvas = createdCanvas
        return created to createdCanvas
    }

    fun matrix(): Matrix = matrix
    fun dropletPath(): Path = dropletPath
    fun arcRect(): RectF = arcRect

    fun release() {
        bitmap?.recycle()
        bitmap = null
        canvas = null
    }
}

private val threadLocalRenderBuffer = ThreadLocal<LyricRenderBuffer>()

private fun defaultBufferForThread(): LyricRenderBuffer {
    var buf = threadLocalRenderBuffer.get()
    if (buf == null) {
        buf = LyricRenderBuffer()
        threadLocalRenderBuffer.set(buf)
    }
    return buf
}

private data class StyledWord(
    val text: String,
    val isHighlighted: Boolean
)

private data class MeasuredWord(
    val word: StyledWord,
    val width: Float,
    val spaceAfterWidth: Float
)

private data class MeasuredLine(
    val words: List<MeasuredWord>,
    val totalWidth: Float
)

private data class ActivePalette(
    val bgArgb: Int,
    val textArgb: Int,
    val accentArgb: Int,
    val frameArgb: Int,
    val emergingTintArgb: Int
)

private data class RainDropletSpec(
    val normX: Float,
    val baseNormY: Float,
    val radiusFrac: Float,
    val elongation: Float,
    val fallSpeedPerSec: Float,
    val refractDxFrac: Float,
    val refractDyFrac: Float,
    val shimmerPhase: Float,
    val hasTrail: Boolean,
    val trailLengthFrac: Float
)

// Deterministic curated set of mixed-size glass water droplets & micro-trails
// weighted around text center and corner petals to match the reference video atmosphere.
private val RAIN_DROPLETS: List<RainDropletSpec> = buildList {
    var seed = 0x5A3F19C1L
    fun nextFloat(): Float {
        seed = (seed * 6364136223846793005L + 1442695040888963407L)
        val bits = ((seed ushr 33) and 0x7FFFFFFFL).toFloat()
        return bits / 0x7FFFFFFFL.toFloat()
    }

    // 1. Focal droplets crossing the central lyric zone & corner petals (for authentic letter breakup)
    val focalAnchors = listOf(
        Pair(0.24f, 0.44f), Pair(0.36f, 0.51f), Pair(0.49f, 0.47f),
        Pair(0.61f, 0.53f), Pair(0.73f, 0.46f), Pair(0.43f, 0.58f),
        Pair(0.56f, 0.42f), Pair(0.29f, 0.55f), Pair(0.67f, 0.49f),
        Pair(0.84f, 0.14f), Pair(0.89f, 0.21f), Pair(0.14f, 0.84f),
        Pair(0.20f, 0.89f), Pair(0.78f, 0.08f), Pair(0.09f, 0.77f)
    )
    focalAnchors.forEachIndexed { idx, (fx, fy) ->
        val isLarge = idx % 4 == 0
        val radius = if (isLarge) 0.015f + nextFloat() * 0.010f else 0.0065f + nextFloat() * 0.0075f
        add(
            RainDropletSpec(
                normX = fx,
                baseNormY = fy,
                radiusFrac = radius,
                elongation = 1.08f + nextFloat() * 0.42f,
                fallSpeedPerSec = if (idx % 3 == 0) 0.008f + nextFloat() * 0.012f else 0.0015f + nextFloat() * 0.003f,
                refractDxFrac = (nextFloat() - 0.5f) * 0.9f,
                refractDyFrac = -0.35f - nextFloat() * 0.45f,
                shimmerPhase = nextFloat() * (2f * PI.toFloat()),
                hasTrail = idx % 3 == 0,
                trailLengthFrac = 0.045f + nextFloat() * 0.085f
            )
        )
    }

    // 2. Ambient mixed-size glass beads & fine rain streaks across the full windowpane
    repeat(30) { i ->
        val nx = 0.04f + nextFloat() * 0.92f
        val ny = 0.03f + nextFloat() * 0.94f
        val sizeRoll = nextFloat()
        val radius = when {
            sizeRoll > 0.84f -> 0.014f + nextFloat() * 0.009f
            sizeRoll > 0.40f -> 0.007f + nextFloat() * 0.006f
            else -> 0.0038f + nextFloat() * 0.0035f
        }
        val sliding = i % 4 == 0
        add(
            RainDropletSpec(
                normX = nx,
                baseNormY = ny,
                radiusFrac = radius,
                elongation = if (sliding) 1.30f + nextFloat() * 0.45f else 1.02f + nextFloat() * 0.25f,
                fallSpeedPerSec = if (sliding) 0.014f + nextFloat() * 0.018f else 0.001f + nextFloat() * 0.0025f,
                refractDxFrac = (nextFloat() - 0.5f) * 0.85f,
                refractDyFrac = -0.30f - nextFloat() * 0.50f,
                shimmerPhase = nextFloat() * (2f * PI.toFloat()),
                hasTrail = sliding,
                trailLengthFrac = 0.055f + nextFloat() * 0.11f
            )
        )
    }
}

private const val SMEAR_EXIT_DURATION_MS = 120L

/**
 * Shared deterministic frame renderer used identically by:
 * 1) Jetpack Compose live preview stage (`drawIntoCanvas { drawLyricFrame(it.nativeCanvas, ...) }`)
 * 2) Multi-ratio 60fps MP4 MediaCodec Surface exporter (`surface.lockCanvas(null)` -> `drawLyricFrame(...)`)
 *
 * Scales typography, moving Top-Right & Bottom-Left flower petals, rainy glass water droplets,
 * padding, and motion-blur smears proportionally across 1:1 (1080x1080), 4:3 (1440x1080), and 9:16 (1080x1920).
 */
fun drawLyricFrame(
    canvas: Canvas,
    timestampMs: Long,
    projectState: LyricProjectState,
    fontResolver: (LyricFont) -> Typeface,
    renderBuffer: LyricRenderBuffer? = null
) {
    val widthInt = canvas.width
    val heightInt = canvas.height
    if (widthInt <= 0 || heightInt <= 0) return

    val visual = projectState.visual
    if (visual.rainyGlassEnabled && visual.rainyGlassIntensity > 0.02f) {
        val buf = renderBuffer ?: defaultBufferForThread()
        val (sceneBitmap, sceneCanvas) = buf.obtainCanvas(widthInt, heightInt)
        drawBaseScene(sceneCanvas, timestampMs, projectState, fontResolver)
        canvas.drawBitmap(sceneBitmap, 0f, 0f, null)
        drawRainyGlassOverlay(
            targetCanvas = canvas,
            sceneBitmap = sceneBitmap,
            timestampMs = timestampMs,
            intensity = visual.rainyGlassIntensity,
            buffer = buf
        )
    } else {
        drawBaseScene(canvas, timestampMs, projectState, fontResolver)
    }
}

private fun drawBaseScene(
    canvas: Canvas,
    timestampMs: Long,
    projectState: LyricProjectState,
    fontResolver: (LyricFont) -> Typeface
) {
    val w = canvas.width.toFloat()
    val h = canvas.height.toFloat()
    val minDim = min(w, h)
    val sortedBlocks = projectState.blocks.sortedBy { it.startMs }

    var activeIndex = -1
    var activeBlock: LyricBlock? = null
    var lastPassedIndex = 0

    for (i in sortedBlocks.indices) {
        val block = sortedBlocks[i]
        if (timestampMs >= block.startMs) {
            lastPassedIndex = i
        }
        if (timestampMs in block.startMs..block.endMs) {
            activeIndex = i
            activeBlock = block
            break
        }
    }

    val paletteIndex = if (activeIndex >= 0) activeIndex else lastPassedIndex
    val palette = resolvePalette(projectState, paletteIndex)

    // 1. Clean rich alternating solid background with ultra-subtle depth
    drawBackground(canvas, w, h, palette.bgArgb)

    // 2. Corner Moving Flower Petals (Top-Right & Bottom-Left ONLY) or Double Border
    drawCornerOverlay(
        canvas = canvas,
        w = w,
        h = h,
        minDim = minDim,
        timestampMs = timestampMs,
        style = projectState.visual.cornerOverlay,
        bgColorArgb = palette.bgArgb,
        frameColorArgb = palette.frameArgb,
        accentColorArgb = palette.accentArgb
    )

    // 3. Active lyric block with kinetic animation + 120ms smear exit
    if (activeBlock != null && activeBlock.text.isNotBlank()) {
        val blockDuration = activeBlock.durationMs.toFloat().coerceAtLeast(100f)
        val rawProgress = ((timestampMs - activeBlock.startMs).toFloat() / blockDuration).coerceIn(0f, 1f)
        val remainingMs = (activeBlock.endMs - timestampMs).coerceAtLeast(0L)
        drawAnimatedLyricBlock(
            canvas = canvas,
            w = w,
            h = h,
            minDim = minDim,
            block = activeBlock,
            progress = rawProgress,
            remainingMs = remainingMs,
            projectState = projectState,
            palette = palette,
            fontResolver = fontResolver
        )
    }
}

private fun resolvePalette(projectState: LyricProjectState, blockIndex: Int): ActivePalette {
    val v = projectState.visual
    val t = projectState.typography
    val useSecondary = v.backgroundMode == BackgroundMode.ALTERNATING_DUO && (blockIndex % 2 != 0)

    val bg = if (useSecondary) v.secondaryBgArgb else v.primaryBgArgb
    val defaultText = if (useSecondary) v.secondaryTextArgb else v.primaryTextArgb
    val defaultAccent = if (useSecondary) v.secondaryAccentArgb else v.primaryAccentArgb

    val textColor = if (t.useCustomTextColor) t.customTextColorArgb else defaultText
    val accentColor = if (t.useCustomHighlightColor) t.customHighlightColorArgb else defaultAccent
    // Corner flower petals default to exact high-contrast contrasting color (#F5EFE6 on #260808, #260808 on #F5EFE6)
    val frameColor = if (v.useCustomFrameColor) v.customFrameColorArgb else defaultText

    // Muted warm burgundy/crimson emerging tint matching reference video's 25% fade-in hue
    val isDarkBg = luminance(bg) < 0.45f
    val emergingTint = if (isDarkBg) {
        blendColors(bg, 0xFFB84A52.toInt(), 0.42f)
    } else {
        blendColors(bg, 0xFF9C3A40.toInt(), 0.42f)
    }

    return ActivePalette(
        bgArgb = bg,
        textArgb = textColor,
        accentArgb = accentColor,
        frameArgb = frameColor,
        emergingTintArgb = emergingTint
    )
}

private fun drawBackground(canvas: Canvas, w: Float, h: Float, bgArgb: Int) {
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bgArgb
        style = Paint.Style.FILL
    }
    canvas.drawRect(0f, 0f, w, h, bgPaint)

    // Ultra-subtle studio edge tone preserving crisp #260808 / #F5EFE6 graphic purity
    val lum = luminance(bgArgb)
    val edgeColor = if (lum > 0.5f) {
        Color.argb(12, 38, 8, 8)
    } else {
        Color.argb(36, 0, 0, 0)
    }
    val radius = max(w, h) * 0.85f
    val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            w * 0.5f,
            h * 0.5f,
            radius,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, edgeColor),
            floatArrayOf(0f, 0.68f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, w, h, vignettePaint)
}

/**
 * Draws the exact bold concentric scalloped 3-petal flower motifs anchored STRICTLY to:
 * - Top-Right corner (w, 0)
 * - Bottom-Left corner (0, h)
 * with smooth breathing scale pulse (0.93f..1.07f) and rotational sway (-5°..+5°) driven by timestampMs.
 */
private fun drawCornerOverlay(
    canvas: Canvas,
    w: Float,
    h: Float,
    minDim: Float,
    timestampMs: Long,
    style: CornerOverlayStyle,
    bgColorArgb: Int,
    frameColorArgb: Int,
    accentColorArgb: Int
) {
    when (style) {
        CornerOverlayStyle.CLEAN -> return

        CornerOverlayStyle.MOVING_FLOWER_PETALS -> {
            val tSec = timestampMs / 1000.0
            val baseRadius = minDim * 0.295f

            // Rhythmic breathing scale (0.93f .. 1.07f) and gentle sway (-5° .. +5°)
            val scaleBottomLeft = 1.0f + 0.07f * sin(tSec * 2.30).toFloat()
            val swayBottomLeft = 5.0f * sin(tSec * 1.65).toFloat()

            val scaleTopRight = 1.0f + 0.07f * sin(tSec * 2.30 + 0.45).toFloat()
            val swayTopRight = -5.0f * sin(tSec * 1.65 + 0.30).toFloat()

            // 1. Bottom-Left corner anchored strictly at (0, h)
            canvas.save()
            canvas.translate(0f, h)
            canvas.rotate(swayBottomLeft)
            canvas.scale(scaleBottomLeft, scaleBottomLeft)
            drawConcentricScallopedCornerFlower(
                canvas = canvas,
                radius = baseRadius,
                petalColor = frameColorArgb,
                cutoutBgColor = bgColorArgb
            )
            canvas.restore()

            // 2. Top-Right corner anchored strictly at (w, 0), diagonally mirrored 180°
            canvas.save()
            canvas.translate(w, 0f)
            canvas.rotate(180f + swayTopRight)
            canvas.scale(scaleTopRight, scaleTopRight)
            drawConcentricScallopedCornerFlower(
                canvas = canvas,
                radius = baseRadius,
                petalColor = frameColorArgb,
                cutoutBgColor = bgColorArgb
            )
            canvas.restore()
        }

        CornerOverlayStyle.DOUBLE_LINE_BORDER -> {
            val outerInset = minDim * 0.044f
            val innerInset = minDim * 0.062f
            val outerStroke = max(1.5f, minDim * 0.0042f)
            val innerStroke = max(1f, minDim * 0.0020f)
            val cornerAccentSize = minDim * 0.032f

            val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = adjustAlpha(frameColorArgb, 0.85f)
                this.style = Paint.Style.STROKE
                strokeWidth = outerStroke
            }
            val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = adjustAlpha(frameColorArgb, 0.45f)
                this.style = Paint.Style.STROKE
                strokeWidth = innerStroke
            }

            canvas.drawRect(outerInset, outerInset, w - outerInset, h - outerInset, outerPaint)
            canvas.drawRect(innerInset, innerInset, w - innerInset, h - innerInset, innerPaint)

            val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = adjustAlpha(accentColorArgb, 0.90f)
                this.style = Paint.Style.STROKE
                strokeWidth = outerStroke * 0.95f
            }
            val corners = listOf(
                Pair(outerInset, outerInset),
                Pair(w - outerInset - cornerAccentSize, outerInset),
                Pair(outerInset, h - outerInset - cornerAccentSize),
                Pair(w - outerInset - cornerAccentSize, h - outerInset - cornerAccentSize)
            )
            for ((cx, cy) in corners) {
                canvas.drawRect(cx, cy, cx + cornerAccentSize, cy + cornerAccentSize, cornerPaint)
            }
        }
    }
}

/**
 * Draws the iconic layered 3-petal scalloped cutout motif originating from (0, 0) into the
 * (+X, -Y) quadrant (Bottom-Left local space; rotated 180° for Top-Right).
 * Concentric cutout bands: Outer Bold Petal -> Crisp Negative-Space Ring -> Mid Petal -> Inner Cutout -> Core Petal.
 */
private fun drawConcentricScallopedCornerFlower(
    canvas: Canvas,
    radius: Float,
    petalColor: Int,
    cutoutBgColor: Int
) {
    val petalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = petalColor
        style = Paint.Style.FILL
    }
    val cutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cutoutBgColor
        style = Paint.Style.FILL
    }

    // Concentric stencil layers matching the reference video's graphic cutout look
    val layers = listOf(
        1.00f to petalPaint,     // Outer bold scalloped petals
        0.79f to cutoutPaint,    // Crisp inner negative-space ring
        0.65f to petalPaint,     // Middle petal contour ribbon
        0.47f to cutoutPaint,    // Inner negative-space core cutout
        0.31f to petalPaint      // Center petal core
    )

    for ((layerScale, paint) in layers) {
        val path = buildScallopedThreePetalPath(radius * layerScale)
        canvas.drawPath(path, paint)
    }
}

/**
 * Builds a bold, lush 3-lobed scalloped flower-heart silhouette extending from the corner origin
 * (slightly overshot past -X/+Y edges so rotation sway never exposes a gap at the canvas corner!).
 */
private fun buildScallopedThreePetalPath(r: Float): Path {
    // Anchor slightly behind the canvas edge so +-5° sway stays seamlessly cropped by the corner
    val bleed = r * 0.14f
    return Path().apply {
        moveTo(-bleed, bleed)
        // Edge-hugging start up the vertical left edge
        lineTo(-bleed, -r * 0.94f)

        // Lobe 1: Tall left-side rounded petal curving inward into upper valley
        cubicTo(
            r * 0.18f, -r * 1.12f,
            r * 0.56f, -r * 0.96f,
            r * 0.42f, -r * 0.56f
        )

        // Lobe 2: Prominent diagonal scalloped heart-flower center petal
        cubicTo(
            r * 0.78f, -r * 0.88f,
            r * 1.14f, -r * 0.56f,
            r * 0.72f, -r * 0.24f
        )

        // Lobe 3: Broad bottom-right rounded petal sweeping down to the horizontal edge
        cubicTo(
            r * 1.06f, -r * 0.30f,
            r * 1.04f, r * 0.08f,
            r * 0.86f, bleed
        )

        close()
    }
}

/**
 * Full-screen Rainy Glass Water Droplets & Refraction Overlay layered on top of background,
 * corner petals, and lyrics. Deterministically driven by timestampMs for identical preview & 60fps export.
 */
private fun drawRainyGlassOverlay(
    targetCanvas: Canvas,
    sceneBitmap: Bitmap,
    timestampMs: Long,
    intensity: Float,
    buffer: LyricRenderBuffer
) {
    val w = targetCanvas.width.toFloat()
    val h = targetCanvas.height.toFloat()
    val minDim = min(w, h)
    val tSec = timestampMs / 1000.0
    val clampedIntensity = intensity.coerceIn(0f, 1f)
    val activeCount = (RAIN_DROPLETS.size * (0.35f + 0.65f * clampedIntensity)).toInt()
        .coerceIn(10, RAIN_DROPLETS.size)

    val refractPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    val matrix = buffer.matrix()
    val dropPath = buffer.dropletPath()
    val arcRect = buffer.arcRect()

    for (i in 0 until activeCount) {
        val spec = RAIN_DROPLETS[i]
        // Deterministic continuous slow downward drift with seamless wrap
        val driftY = ((spec.baseNormY + (tSec * spec.fallSpeedPerSec).toFloat()) % 1.08f) - 0.04f
        // Micro horizontal glass wobble as droplet glides down glass
        val wobbleX = if (spec.hasTrail) {
            sin(tSec * 1.2 + spec.shimmerPhase).toFloat() * 0.0025f
        } else 0f

        val cx = (spec.normX + wobbleX) * w
        val cy = driftY * h
        val rx = max(2.2f, spec.radiusFrac * minDim * (0.85f + 0.30f * clampedIntensity))
        val ry = rx * spec.elongation

        // 1. Fine vertical rain micro-trail trailing above sliding droplets
        if (spec.hasTrail) {
            val trailLen = spec.trailLengthFrac * h
            val trailTopY = cy - ry - trailLen
            val trailBottomY = cy - ry * 0.85f
            streakPaint.strokeWidth = max(1f, rx * 0.22f)
            streakPaint.shader = LinearGradient(
                cx, trailTopY, cx, trailBottomY,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb((0.18f * clampedIntensity * 255).toInt().coerceIn(0, 255), 255, 255, 255),
                    Color.argb((0.32f * clampedIntensity * 255).toInt().coerceIn(0, 255), 20, 10, 12)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            targetCanvas.drawLine(cx, trailTopY, cx, trailBottomY, streakPaint)
        }

        // 2. Organic teardrop / water bead boundary path
        buildWaterDropletPath(dropPath, cx, cy, rx, ry)

        // 3. Authentic glass refraction: clip to droplet and sample magnified/displaced underlying scene
        targetCanvas.save()
        targetCanvas.clipPath(dropPath)
        matrix.reset()
        val lensZoom = 1.26f
        val refractDx = spec.refractDxFrac * rx * 1.35f
        val refractDy = spec.refractDyFrac * ry * 1.15f
        matrix.postTranslate(-cx, -cy)
        matrix.postScale(lensZoom, lensZoom)
        matrix.postTranslate(cx + refractDx, cy + refractDy)
        targetCanvas.drawBitmap(sceneBitmap, matrix, refractPaint)

        // Subtle glass internal depth tint inside bottom of droplet
        val internalShadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - rx * 0.25f,
                cy - ry * 0.30f,
                ry * 1.35f,
                intArrayOf(
                    Color.argb((0.18f * clampedIntensity * 255).toInt(), 255, 255, 255),
                    Color.TRANSPARENT,
                    Color.argb((0.26f * clampedIntensity * 255).toInt(), 0, 0, 0)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        targetCanvas.drawPath(dropPath, internalShadePaint)
        targetCanvas.restore()

        // 4. Subtle dark outer rim (alpha = 0.45) framing the droplet against both maroon & cream backgrounds
        rimPaint.strokeWidth = max(1.1f, rx * 0.16f)
        rimPaint.color = Color.argb((0.45f * 255).toInt(), 12, 4, 6)
        targetCanvas.drawPath(dropPath, rimPaint)

        // 5. Crisp bright inner highlight crescent (alpha = 0.75) with subtle deterministic shimmer
        val shimmer = 0.88f + 0.12f * sin(tSec * 3.2 + spec.shimmerPhase).toFloat()
        val crescentAlpha = (0.75f * shimmer * 255f).toInt().coerceIn(0, 255)
        highlightPaint.color = Color.argb(crescentAlpha, 255, 252, 248)
        highlightPaint.strokeWidth = max(1.0f, rx * 0.17f)

        // Upper-left crescent arc
        arcRect.set(
            cx - rx * 0.68f,
            cy - ry * 0.68f,
            cx + rx * 0.68f,
            cy + ry * 0.68f
        )
        targetCanvas.drawArc(arcRect, 200f, 68f, false, highlightPaint)

        // Secondary lower-right caustic rim glint (characteristic of real glass droplets)
        highlightPaint.color = Color.argb((crescentAlpha * 0.65f).toInt(), 255, 250, 245)
        highlightPaint.strokeWidth = max(0.8f, rx * 0.12f)
        targetCanvas.drawArc(arcRect, 35f, 52f, false, highlightPaint)

        // Crisp specular pinpoint dot
        dotPaint.color = Color.argb(crescentAlpha, 255, 255, 255)
        targetCanvas.drawCircle(cx - rx * 0.30f, cy - ry * 0.28f, max(0.9f, rx * 0.17f), dotPaint)
    }
}

private fun buildWaterDropletPath(outPath: Path, cx: Float, cy: Float, rx: Float, ry: Float) {
    outPath.reset()
    // Slightly fuller bottom curve like real gravity-pulled water droplets on vertical glass
    outPath.moveTo(cx, cy - ry)
    outPath.cubicTo(
        cx + rx * 0.72f, cy - ry * 0.82f,
        cx + rx * 1.08f, cy + ry * 0.15f,
        cx + rx * 0.75f, cy + ry * 0.76f
    )
    outPath.cubicTo(
        cx + rx * 0.42f, cy + ry * 1.08f,
        cx - rx * 0.42f, cy + ry * 1.08f,
        cx - rx * 0.75f, cy + ry * 0.76f
    )
    outPath.cubicTo(
        cx - rx * 1.08f, cy + ry * 0.15f,
        cx - rx * 0.72f, cy - ry * 0.82f,
        cx, cy - ry
    )
    outPath.close()
}

/**
 * Parses inline `*asterisk*` highlights into styled word tokens.
 */
private fun parseStyledWords(rawText: String): List<StyledWord> {
    val result = mutableListOf<StyledWord>()
    var inHighlight = false
    val currentToken = StringBuilder()

    fun flushWord() {
        val cleaned = currentToken.toString().trim()
        if (cleaned.isNotEmpty()) {
            result += StyledWord(text = cleaned, isHighlighted = inHighlight)
        }
        currentToken.clear()
    }

    for (ch in rawText) {
        when (ch) {
            '*' -> {
                flushWord()
                inHighlight = !inHighlight
            }
            ' ', '\n', '\t' -> flushWord()
            else -> currentToken.append(ch)
        }
    }
    flushWord()
    return result
}

private fun drawAnimatedLyricBlock(
    canvas: Canvas,
    w: Float,
    h: Float,
    minDim: Float,
    block: LyricBlock,
    progress: Float,
    remainingMs: Long,
    projectState: LyricProjectState,
    palette: ActivePalette,
    fontResolver: (LyricFont) -> Typeface
) {
    val words = parseStyledWords(block.text)
    if (words.isEmpty()) return

    val typo = projectState.typography
    val visual = projectState.visual

    // Check for the signature 0:12 "HOCHE Lateee" layered mixed-typography hero layout:
    // 1–2 outlined *HERO* words paired with a short companion script word in OUTLINED_DISPLAY mode!
    val highlightedWords = words.filter { it.isHighlighted }
    val regularWords = words.filterNot { it.isHighlighted }
    val isLayeredHeroMix = typo.highlightMode == HighlightRenderMode.OUTLINED_DISPLAY &&
        highlightedWords.isNotEmpty() &&
        regularWords.isNotEmpty() &&
        highlightedWords.size <= 2 &&
        regularWords.size <= 2

    if (isLayeredHeroMix) {
        drawLayeredHeroHighlightBlock(
            canvas = canvas,
            w = w,
            h = h,
            minDim = minDim,
            outlinedText = highlightedWords.joinToString(" ") { it.text },
            scriptText = regularWords.joinToString(" ") { it.text },
            progress = progress,
            remainingMs = remainingMs,
            projectState = projectState,
            palette = palette,
            fontResolver = fontResolver
        )
        return
    }

    val overlayExtraPad = when (visual.cornerOverlay) {
        CornerOverlayStyle.CLEAN -> 0f
        CornerOverlayStyle.DOUBLE_LINE_BORDER -> 0.045f
        CornerOverlayStyle.MOVING_FLOWER_PETALS -> 0.035f
    }
    val effectivePadX = w * (visual.safePaddingPercent + overlayExtraPad).coerceAtMost(0.24f)
    val effectivePadY = h * (visual.safePaddingPercent + overlayExtraPad).coerceAtMost(0.24f)
    val maxTextWidth = (w - effectivePadX * 2f).coerceAtLeast(minDim * 0.35f)
    val maxTextHeight = (h - effectivePadY * 2f).coerceAtLeast(minDim * 0.35f)

    val primaryTypeface = fontResolver(typo.primaryFont)
    val highlightTypeface = fontResolver(typo.highlightFont)
    val highlightScaleFactor = when (typo.highlightMode) {
        HighlightRenderMode.OUTLINED_DISPLAY -> typo.highlightScale.coerceIn(1.1f, 2.1f)
        HighlightRenderMode.CURSIVE_SCRIPT -> when (typo.highlightFont) {
            LyricFont.GREAT_VIBES, LyricFont.DANCING_SCRIPT -> max(typo.highlightScale, 1.24f)
            else -> typo.highlightScale.coerceIn(1.0f, 1.8f)
        }
    }

    var fontSizePx = minDim * typo.fontSizePercent

    fun createPaints(sizePx: Float): Pair<Paint, Paint> {
        val primary = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = primaryTypeface
            textSize = sizePx
            letterSpacing = typo.letterSpacingEm
            color = palette.textArgb
            textAlign = Paint.Align.LEFT
        }
        val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = highlightTypeface
            textSize = sizePx * highlightScaleFactor
            letterSpacing = typo.letterSpacingEm * 0.6f
            color = palette.accentArgb
            textAlign = Paint.Align.LEFT
        }
        return primary to highlight
    }

    var (primaryPaint, highlightPaint) = createPaints(fontSizePx)
    var lines = wrapWords(words, primaryPaint, highlightPaint, maxTextWidth)
    var lineHeight = fontSizePx * 1.32f
    var totalHeight = lines.size * lineHeight

    if (totalHeight > maxTextHeight && totalHeight > 0f) {
        val fitScale = (maxTextHeight / totalHeight).coerceIn(0.45f, 1f)
        fontSizePx *= fitScale
        val resized = createPaints(fontSizePx)
        primaryPaint = resized.first
        highlightPaint = resized.second
        lines = wrapWords(words, primaryPaint, highlightPaint, maxTextWidth)
        lineHeight = fontSizePx * 1.32f
        totalHeight = lines.size * lineHeight
    }

    val startTopY = (h - totalHeight) * 0.5f
    val baselineOffset = (lineHeight - (primaryPaint.descent() + primaryPaint.ascent())) * 0.5f

    // Final 120ms horizontal motion-blur smear exit matching reference video frames 0:09 & 0:11
    val smearProgress = if (remainingMs < SMEAR_EXIT_DURATION_MS) {
        (1f - remainingMs.toFloat() / SMEAR_EXIT_DURATION_MS.toFloat()).coerceIn(0f, 1f)
    } else 0f

    if (smearProgress > 0.01f &&
        (typo.animationStyle == TextAnimationStyle.WORD_FADE_SMEAR ||
            typo.animationStyle == TextAnimationStyle.MOTION_BLUR_WIPE)
    ) {
        drawHorizontalSmearExit(
            canvas = canvas,
            w = w,
            centerY = h * 0.5f,
            smearT = smearProgress,
            fontSizePx = fontSizePx
        ) { passAlpha ->
            drawAllLinesStatic(
                canvas = canvas,
                w = w,
                lines = lines,
                startTopY = startTopY,
                lineHeight = lineHeight,
                baselineOffset = baselineOffset,
                dx = 0f,
                dy = 0f,
                alpha = passAlpha,
                primaryPaint = primaryPaint,
                highlightPaint = highlightPaint,
                fontSizePx = fontSizePx,
                projectState = projectState
            )
        }
        return
    }

    val exitAlpha = if (progress > 0.92f) {
        (1f - (progress - 0.92f) / 0.08f).coerceIn(0f, 1f)
    } else 1f

    when (typo.animationStyle) {
        TextAnimationStyle.WORD_FADE_SMEAR -> {
            drawReferenceTintFadeWords(
                canvas = canvas,
                w = w,
                lines = lines,
                startTopY = startTopY,
                lineHeight = lineHeight,
                baselineOffset = baselineOffset,
                progress = progress,
                primaryPaint = primaryPaint,
                highlightPaint = highlightPaint,
                palette = palette,
                fontSizePx = fontSizePx,
                projectState = projectState
            )
        }

        TextAnimationStyle.TYPEWRITER -> {
            drawTypewriterAnimation(
                canvas = canvas,
                w = w,
                lines = lines,
                startTopY = startTopY,
                lineHeight = lineHeight,
                baselineOffset = baselineOffset,
                progress = progress,
                exitAlpha = exitAlpha,
                primaryPaint = primaryPaint,
                highlightPaint = highlightPaint,
                fontSizePx = fontSizePx,
                projectState = projectState
            )
        }

        TextAnimationStyle.MOTION_BLUR_WIPE -> {
            drawMotionBlurWipeAnimation(
                canvas = canvas,
                w = w,
                h = h,
                lines = lines,
                startTopY = startTopY,
                lineHeight = lineHeight,
                baselineOffset = baselineOffset,
                progress = progress,
                exitAlpha = 1f,
                primaryPaint = primaryPaint,
                highlightPaint = highlightPaint,
                fontSizePx = fontSizePx,
                projectState = projectState
            )
        }

        TextAnimationStyle.SCALE_POP -> {
            drawScalePopAnimation(
                canvas = canvas,
                w = w,
                lines = lines,
                startTopY = startTopY,
                lineHeight = lineHeight,
                baselineOffset = baselineOffset,
                progress = progress,
                exitAlpha = exitAlpha,
                primaryPaint = primaryPaint,
                highlightPaint = highlightPaint,
                fontSizePx = fontSizePx,
                projectState = projectState
            )
        }

        TextAnimationStyle.FADE_SLIDE -> {
            drawFadeSlideAnimation(
                canvas = canvas,
                w = w,
                lines = lines,
                startTopY = startTopY,
                lineHeight = lineHeight,
                baselineOffset = baselineOffset,
                progress = progress,
                exitAlpha = exitAlpha,
                primaryPaint = primaryPaint,
                highlightPaint = highlightPaint,
                fontSizePx = fontSizePx,
                projectState = projectState
            )
        }
    }
}

/**
 * Reproduces the signature 0:12 "HOCHE Lateee" mixed-typography centerpiece:
 * Monumental hollow/tinted outlined display lettering behind flowing cursive script,
 * complete with smooth reveal and final 120ms horizontal motion-blur smear exit.
 */
private fun drawLayeredHeroHighlightBlock(
    canvas: Canvas,
    w: Float,
    h: Float,
    minDim: Float,
    outlinedText: String,
    scriptText: String,
    progress: Float,
    remainingMs: Long,
    projectState: LyricProjectState,
    palette: ActivePalette,
    fontResolver: (LyricFont) -> Typeface
) {
    val typo = projectState.typography
    val maxHeroWidth = w * (1f - projectState.visual.safePaddingPercent * 1.7f)

    // Monumental condensed/classic outlined display text ("HOCHE")
    var heroSize = minDim * typo.fontSizePercent * max(typo.highlightScale, 1.85f)
    val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fontResolver(typo.highlightFont)
        textSize = heroSize
        textScaleX = 0.72f // Tall monumental poster proportions like 0:12 "HOCHE"
        letterSpacing = 0.04f
        textAlign = Paint.Align.CENTER
    }
    val measuredHeroW = heroPaint.measureText(outlinedText)
    if (measuredHeroW > maxHeroWidth && measuredHeroW > 0f) {
        heroSize *= (maxHeroWidth / measuredHeroW)
        heroPaint.textSize = heroSize
    }

    // Flowing cursive overlay script ("Lateee")
    val scriptFont = if (typo.primaryFont == LyricFont.GREAT_VIBES || typo.primaryFont == LyricFont.DANCING_SCRIPT) {
        typo.primaryFont
    } else {
        LyricFont.GREAT_VIBES
    }
    val scriptPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fontResolver(scriptFont)
        textSize = heroSize * 0.44f
        color = palette.textArgb
        textAlign = Paint.Align.CENTER
    }

    val heroBaselineY = h * 0.5f - (heroPaint.ascent() + heroPaint.descent()) * 0.5f
    val scriptBaselineY = h * 0.5f - (scriptPaint.ascent() + scriptPaint.descent()) * 0.42f

    fun renderComposition(alphaMultiplier: Float) {
        val heroAppear = easeOutCubic((progress / 0.28f).coerceIn(0f, 1f)) * alphaMultiplier
        val scriptAppear = easeOutCubic(((progress - 0.18f) / 0.30f).coerceIn(0f, 1f)) * alphaMultiplier

        // 1. Hollow/translucent tinted fill for monumental display word
        val fillAlpha = (typo.highlightFillAlpha.coerceIn(0f, 1f) * heroAppear)
        if (fillAlpha > 0.005f) {
            val fillP = Paint(heroPaint).apply {
                style = Paint.Style.FILL
                color = adjustAlpha(palette.accentArgb, fillAlpha)
            }
            canvas.drawText(outlinedText, w * 0.5f, heroBaselineY, fillP)
        }

        // 2. Crisp bold outline stroke around monumental display word
        val strokePx = max(2f, heroSize * max(typo.highlightStrokeWidthPercent, 0.022f))
        val strokeP = Paint(heroPaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = adjustAlpha(palette.accentArgb, 0.72f * heroAppear)
        }
        canvas.drawText(outlinedText, w * 0.5f, heroBaselineY, strokeP)

        // 3. Crisp flowing cursive script layered directly across the center
        if (scriptAppear > 0.005f) {
            val scP = Paint(scriptPaint).apply {
                style = Paint.Style.FILL
                color = adjustAlpha(palette.textArgb, scriptAppear)
                setShadowLayer(
                    max(2f, heroSize * 0.05f),
                    0f,
                    heroSize * 0.015f,
                    adjustAlpha(palette.bgArgb, 0.75f * scriptAppear)
                )
            }
            canvas.drawText(scriptText, w * 0.5f, scriptBaselineY, scP)
        }
    }

    val smearProgress = if (remainingMs < SMEAR_EXIT_DURATION_MS) {
        (1f - remainingMs.toFloat() / SMEAR_EXIT_DURATION_MS.toFloat()).coerceIn(0f, 1f)
    } else 0f

    if (smearProgress > 0.01f) {
        drawHorizontalSmearExit(
            canvas = canvas,
            w = w,
            centerY = h * 0.5f,
            smearT = smearProgress,
            fontSizePx = heroSize * 0.65f,
            drawPass = ::renderComposition
        )
    } else {
        // Subtle editorial breathing pop-in
        val settleScale = 0.94f + 0.06f * easeOutCubic((progress / 0.35f).coerceIn(0f, 1f))
        canvas.save()
        canvas.scale(settleScale, settleScale, w * 0.5f, h * 0.5f)
        renderComposition(1f)
        canvas.restore()
    }
}

/**
 * Reference-video signature word-by-word reveal:
 * Each word starts at a soft 25% muted crimson-rose tint and smoothly rises to 100% crisp contrast.
 */
private fun drawReferenceTintFadeWords(
    canvas: Canvas,
    w: Float,
    lines: List<MeasuredLine>,
    startTopY: Float,
    lineHeight: Float,
    baselineOffset: Float,
    progress: Float,
    primaryPaint: Paint,
    highlightPaint: Paint,
    palette: ActivePalette,
    fontSizePx: Float,
    projectState: LyricProjectState
) {
    val totalWords = lines.sumOf { it.words.size }.coerceAtLeast(1)
    // Reveal words evenly across the first 68% of the block duration so all lines read crisply before smear exit
    val revealWindow = 0.68f
    val slotDuration = revealWindow / totalWords.toFloat()

    var globalWordIndex = 0
    for (lineIdx in lines.indices) {
        val line = lines[lineIdx]
        var cursorX = (w - line.totalWidth) * 0.5f
        val baselineY = startTopY + lineIdx * lineHeight + baselineOffset

        for (mw in line.words) {
            val wordStart = globalWordIndex * slotDuration
            // Begin fading slightly before the slot completes so the active incoming word shows the soft 25% muted tint
            val fadeSpan = max(slotDuration * 1.15f, 0.14f)
            val rawWordT = (progress - wordStart) / fadeSpan

            if (rawWordT >= 0f) {
                val t = rawWordT.coerceIn(0f, 1f)
                val eased = easeOutCubic(t)
                // Opacity climbs smoothly from soft 25% -> 100% crisp contrast
                val wordAlpha = 0.25f + 0.75f * eased
                val basePaint = if (mw.word.isHighlighted) highlightPaint else primaryPaint
                val targetColor = if (mw.word.isHighlighted) palette.accentArgb else palette.textArgb
                // Blend from warm muted tint -> crisp target color
                val tintedColor = blendColors(palette.emergingTintArgb, targetColor, eased)

                val wordPaint = Paint(basePaint).apply {
                    color = tintedColor
                }

                drawStyledWord(
                    canvas = canvas,
                    text = mw.word.text,
                    x = cursorX,
                    y = baselineY,
                    basePaint = wordPaint,
                    isHighlighted = mw.word.isHighlighted,
                    alphaMultiplier = wordAlpha,
                    fontSizePx = fontSizePx,
                    projectState = projectState
                )
            }

            cursorX += mw.width + mw.spaceAfterWidth
            globalWordIndex++
        }
    }
}

/**
 * Fast horizontal motion-blur smear/wipe during the final 120ms of a lyric block:
 * Applies horizontal scaleX stretch + multi-pass directional alpha blur trail matching 0:09 & 0:11.
 */
private fun drawHorizontalSmearExit(
    canvas: Canvas,
    w: Float,
    centerY: Float,
    smearT: Float,
    fontSizePx: Float,
    drawPass: (alpha: Float) -> Unit
) {
    val ease = smearT * smearT
    val scaleX = 1.0f + ease * 1.15f
    val maxSpread = fontSizePx * 1.45f * ease
    val masterFade = (1f - (smearT - 0.65f).coerceAtLeast(0f) / 0.35f).coerceIn(0f, 1f)

    // 7 horizontal motion-blur smear samples fanning symmetrically left & right
    val offsets = floatArrayOf(-1.0f, -0.68f, -0.36f, 0f, 0.36f, 0.68f, 1.0f)
    val weights = floatArrayOf(0.11f, 0.18f, 0.27f, 0.42f, 0.27f, 0.18f, 0.11f)

    for (i in offsets.indices) {
        val passAlpha = weights[i] * masterFade * (1f - 0.25f * ease)
        if (passAlpha <= 0.008f) continue
        canvas.save()
        canvas.translate(offsets[i] * maxSpread, 0f)
        canvas.scale(scaleX, 1f - 0.06f * ease, w * 0.5f, centerY)
        drawPass(passAlpha)
        canvas.restore()
    }
}

private fun wrapWords(
    words: List<StyledWord>,
    primaryPaint: Paint,
    highlightPaint: Paint,
    maxWidth: Float
): List<MeasuredLine> {
    val spaceWidth = primaryPaint.measureText(" ")
    val lines = mutableListOf<MeasuredLine>()
    var currentLine = mutableListOf<MeasuredWord>()
    var currentWidth = 0f

    for (word in words) {
        val paint = if (word.isHighlighted) highlightPaint else primaryPaint
        val wordWidth = paint.measureText(word.text)
        val projectedWidth = if (currentLine.isEmpty()) wordWidth else currentWidth + spaceWidth + wordWidth

        if (currentLine.isNotEmpty() && projectedWidth > maxWidth) {
            lines += finalizeLine(currentLine)
            currentLine = mutableListOf()
            currentWidth = 0f
        }

        if (currentLine.isNotEmpty()) {
            val prev = currentLine.removeAt(currentLine.lastIndex)
            currentLine.add(prev.copy(spaceAfterWidth = spaceWidth))
            currentWidth += spaceWidth
        }
        currentLine.add(MeasuredWord(word = word, width = wordWidth, spaceAfterWidth = 0f))
        currentWidth += wordWidth
    }

    if (currentLine.isNotEmpty()) {
        lines += finalizeLine(currentLine)
    }
    return lines
}

private fun finalizeLine(words: List<MeasuredWord>): MeasuredLine {
    var total = 0f
    for (w in words) {
        total += w.width + w.spaceAfterWidth
    }
    return MeasuredLine(words = words, totalWidth = total)
}

private fun drawStyledWord(
    canvas: Canvas,
    text: String,
    x: Float,
    y: Float,
    basePaint: Paint,
    isHighlighted: Boolean,
    alphaMultiplier: Float,
    fontSizePx: Float,
    projectState: LyricProjectState
) {
    val clampedAlpha = alphaMultiplier.coerceIn(0f, 1f)
    if (clampedAlpha <= 0.005f) return

    val typo = projectState.typography
    val isOutlinedHighlight = isHighlighted && typo.highlightMode == HighlightRenderMode.OUTLINED_DISPLAY

    // Shadow layer if enabled
    if (typo.shadowEnabled && typo.shadowIntensity > 0.01f) {
        val shadowRadius = max(1f, fontSizePx * 0.14f * typo.shadowIntensity)
        val shadowDy = fontSizePx * 0.055f * typo.shadowIntensity
        val shadowAlpha = (Color.alpha(typo.shadowColorArgb) * clampedAlpha * typo.shadowIntensity)
            .toInt().coerceIn(0, 255)
        val shadowColor = Color.argb(
            shadowAlpha,
            Color.red(typo.shadowColorArgb),
            Color.green(typo.shadowColorArgb),
            Color.blue(typo.shadowColorArgb)
        )
        basePaint.setShadowLayer(shadowRadius, 0f, shadowDy, shadowColor)
    } else {
        basePaint.clearShadowLayer()
    }

    if (isOutlinedHighlight) {
        // Outlined Display highlight style: translucent fill + bold customizable outline stroke
        val fillAlphaFactor = typo.highlightFillAlpha.coerceIn(0f, 1f) * clampedAlpha
        if (fillAlphaFactor > 0.005f) {
            val fillPaint = Paint(basePaint).apply {
                style = Paint.Style.FILL
                color = adjustAlpha(basePaint.color, fillAlphaFactor)
            }
            canvas.drawText(text, x, y, fillPaint)
        }
        val strokePct = max(typo.highlightStrokeWidthPercent, 0.018f)
        val strokePaint = Paint(basePaint).apply {
            clearShadowLayer()
            style = Paint.Style.STROKE
            strokeWidth = max(1.5f, basePaint.textSize * strokePct * 1.4f)
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = adjustAlpha(basePaint.color, clampedAlpha)
        }
        canvas.drawText(text, x, y, strokePaint)
        return
    }

    // Standard optional global outline stroke beneath crisp fill
    if (typo.strokeWidthPercent > 0.001f) {
        val strokePaint = Paint(basePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, fontSizePx * typo.strokeWidthPercent * 2f)
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = adjustAlpha(typo.strokeColorArgb, clampedAlpha)
        }
        canvas.drawText(text, x, y, strokePaint)
        basePaint.clearShadowLayer()
    }

    val fillAlpha = (Color.alpha(basePaint.color) * clampedAlpha).toInt().coerceIn(0, 255)
    val fillPaint = Paint(basePaint).apply {
        style = Paint.Style.FILL
        alpha = fillAlpha
    }
    canvas.drawText(text, x, y, fillPaint)
}

private fun drawTypewriterAnimation(
    canvas: Canvas,
    w: Float,
    lines: List<MeasuredLine>,
    startTopY: Float,
    lineHeight: Float,
    baselineOffset: Float,
    progress: Float,
    exitAlpha: Float,
    primaryPaint: Paint,
    highlightPaint: Paint,
    fontSizePx: Float,
    projectState: LyricProjectState
) {
    val totalWords = lines.sumOf { it.words.size }.coerceAtLeast(1)
    val revealWindow = 0.74f
    val slotDuration = revealWindow / totalWords.toFloat()

    var globalWordIndex = 0
    for (lineIdx in lines.indices) {
        val line = lines[lineIdx]
        var cursorX = (w - line.totalWidth) * 0.5f
        val baselineY = startTopY + lineIdx * lineHeight + baselineOffset

        for (mw in line.words) {
            val wordStart = globalWordIndex * slotDuration
            val wordRevealSpan = max(slotDuration * 0.85f, 0.08f)
            val wordProgress = ((progress - wordStart) / wordRevealSpan).coerceIn(0f, 1f)

            if (wordProgress > 0f) {
                val eased = easeOutCubic(wordProgress)
                val riseY = (1f - eased) * (fontSizePx * 0.16f)
                val wordAlpha = eased * exitAlpha
                val paint = if (mw.word.isHighlighted) highlightPaint else primaryPaint

                canvas.save()
                val scale = 0.94f + 0.06f * eased
                val pivotX = cursorX + mw.width * 0.5f
                canvas.scale(scale, scale, pivotX, baselineY)
                drawStyledWord(
                    canvas = canvas,
                    text = mw.word.text,
                    x = cursorX,
                    y = baselineY + riseY,
                    basePaint = paint,
                    isHighlighted = mw.word.isHighlighted,
                    alphaMultiplier = wordAlpha,
                    fontSizePx = fontSizePx,
                    projectState = projectState
                )
                canvas.restore()
            }

            cursorX += mw.width + mw.spaceAfterWidth
            globalWordIndex++
        }
    }
}

private fun drawMotionBlurWipeAnimation(
    canvas: Canvas,
    w: Float,
    h: Float,
    lines: List<MeasuredLine>,
    startTopY: Float,
    lineHeight: Float,
    baselineOffset: Float,
    progress: Float,
    exitAlpha: Float,
    primaryPaint: Paint,
    highlightPaint: Paint,
    fontSizePx: Float,
    projectState: LyricProjectState
) {
    val wipePhase = (progress / 0.44f).coerceIn(0f, 1f)
    val easedWipe = easeOutQuart(wipePhase)
    val velocity = if (wipePhase < 1f) (1f - wipePhase).pow(2.2f) else 0f
    val blurOffsetMax = fontSizePx * 0.55f * velocity

    val maxLineWidth = lines.maxOfOrNull { it.totalWidth } ?: (w * 0.6f)
    val leftEdge = (w - maxLineWidth) * 0.5f - fontSizePx * 0.4f
    val rightEdge = (w + maxLineWidth) * 0.5f + fontSizePx * 0.4f
    val clipRight = leftEdge + (rightEdge - leftEdge) * easedWipe

    if (velocity > 0.03f) {
        val ghostOffsets = listOf(-1.0f, -0.6f, -0.28f)
        val ghostAlphas = listOf(0.14f, 0.24f, 0.36f)
        for (g in ghostOffsets.indices) {
            canvas.save()
            canvas.clipRect(RectF(0f, 0f, clipRight, h))
            val dx = ghostOffsets[g] * blurOffsetMax
            drawAllLinesStatic(
                canvas = canvas,
                w = w,
                lines = lines,
                startTopY = startTopY,
                lineHeight = lineHeight,
                baselineOffset = baselineOffset,
                dx = dx,
                dy = 0f,
                alpha = ghostAlphas[g] * velocity * exitAlpha,
                primaryPaint = primaryPaint,
                highlightPaint = highlightPaint,
                fontSizePx = fontSizePx,
                projectState = projectState
            )
            canvas.restore()
        }
    }

    canvas.save()
    canvas.clipRect(RectF(0f, 0f, clipRight, h))
    val settleDx = -(1f - easedWipe) * (fontSizePx * 0.32f)
    drawAllLinesStatic(
        canvas = canvas,
        w = w,
        lines = lines,
        startTopY = startTopY,
        lineHeight = lineHeight,
        baselineOffset = baselineOffset,
        dx = settleDx,
        dy = 0f,
        alpha = exitAlpha,
        primaryPaint = primaryPaint,
        highlightPaint = highlightPaint,
        fontSizePx = fontSizePx,
        projectState = projectState
    )
    canvas.restore()
}

private fun drawScalePopAnimation(
    canvas: Canvas,
    w: Float,
    lines: List<MeasuredLine>,
    startTopY: Float,
    lineHeight: Float,
    baselineOffset: Float,
    progress: Float,
    exitAlpha: Float,
    primaryPaint: Paint,
    highlightPaint: Paint,
    fontSizePx: Float,
    projectState: LyricProjectState
) {
    val lineCount = lines.size.coerceAtLeast(1)
    for (lineIdx in lines.indices) {
        val line = lines[lineIdx]
        val staggerStart = (lineIdx.toFloat() / lineCount.toFloat()) * 0.14f
        val localT = ((progress - staggerStart) / 0.32f).coerceIn(0f, 1f)
        if (localT <= 0f) continue

        val springScale = if (localT < 1f) {
            1f - 0.45f * exp(-5.5f * localT) * cos(localT * 2.15f * PI).toFloat()
        } else {
            1f + 0.018f * sin(((progress - 0.32f).coerceAtLeast(0f)) * PI).toFloat()
        }

        val exitScale = if (progress > 0.90f) {
            1f - 0.08f * ((progress - 0.90f) / 0.10f)
        } else 1f

        val finalScale = springScale * exitScale
        val alpha = easeOutCubic((localT * 1.8f).coerceAtMost(1f)) * exitAlpha

        val baselineY = startTopY + lineIdx * lineHeight + baselineOffset
        val lineCenterY = startTopY + lineIdx * lineHeight + lineHeight * 0.5f

        canvas.save()
        canvas.scale(finalScale, finalScale, w * 0.5f, lineCenterY)
        var cursorX = (w - line.totalWidth) * 0.5f
        for (mw in line.words) {
            val paint = if (mw.word.isHighlighted) highlightPaint else primaryPaint
            drawStyledWord(
                canvas = canvas,
                text = mw.word.text,
                x = cursorX,
                y = baselineY,
                basePaint = paint,
                isHighlighted = mw.word.isHighlighted,
                alphaMultiplier = alpha,
                fontSizePx = fontSizePx,
                projectState = projectState
            )
            cursorX += mw.width + mw.spaceAfterWidth
        }
        canvas.restore()
    }
}

private fun drawFadeSlideAnimation(
    canvas: Canvas,
    w: Float,
    lines: List<MeasuredLine>,
    startTopY: Float,
    lineHeight: Float,
    baselineOffset: Float,
    progress: Float,
    exitAlpha: Float,
    primaryPaint: Paint,
    highlightPaint: Paint,
    fontSizePx: Float,
    projectState: LyricProjectState
) {
    val lineCount = lines.size.coerceAtLeast(1)
    for (lineIdx in lines.indices) {
        val line = lines[lineIdx]
        val stagger = (lineIdx.toFloat() / lineCount.toFloat()) * 0.12f
        val enterT = ((progress - stagger) / 0.30f).coerceIn(0f, 1f)
        val easedEnter = easeOutCubic(enterT)

        val exitShift = if (progress > 0.88f) {
            -((progress - 0.88f) / 0.12f) * (fontSizePx * 0.28f)
        } else 0f

        val dy = (1f - easedEnter) * (fontSizePx * 0.48f) + exitShift
        val alpha = easedEnter * exitAlpha

        val baselineY = startTopY + lineIdx * lineHeight + baselineOffset + dy
        var cursorX = (w - line.totalWidth) * 0.5f
        for (mw in line.words) {
            val paint = if (mw.word.isHighlighted) highlightPaint else primaryPaint
            drawStyledWord(
                canvas = canvas,
                text = mw.word.text,
                x = cursorX,
                y = baselineY,
                basePaint = paint,
                isHighlighted = mw.word.isHighlighted,
                alphaMultiplier = alpha,
                fontSizePx = fontSizePx,
                projectState = projectState
            )
            cursorX += mw.width + mw.spaceAfterWidth
        }
    }
}

private fun drawAllLinesStatic(
    canvas: Canvas,
    w: Float,
    lines: List<MeasuredLine>,
    startTopY: Float,
    lineHeight: Float,
    baselineOffset: Float,
    dx: Float,
    dy: Float,
    alpha: Float,
    primaryPaint: Paint,
    highlightPaint: Paint,
    fontSizePx: Float,
    projectState: LyricProjectState
) {
    for (lineIdx in lines.indices) {
        val line = lines[lineIdx]
        var cursorX = (w - line.totalWidth) * 0.5f + dx
        val baselineY = startTopY + lineIdx * lineHeight + baselineOffset + dy
        for (mw in line.words) {
            val paint = if (mw.word.isHighlighted) highlightPaint else primaryPaint
            drawStyledWord(
                canvas = canvas,
                text = mw.word.text,
                x = cursorX,
                y = baselineY,
                basePaint = paint,
                isHighlighted = mw.word.isHighlighted,
                alphaMultiplier = alpha,
                fontSizePx = fontSizePx,
                projectState = projectState
            )
            cursorX += mw.width + mw.spaceAfterWidth
        }
    }
}

private fun easeOutCubic(t: Float): Float {
    val inv = 1f - t.coerceIn(0f, 1f)
    return 1f - inv * inv * inv
}

private fun easeOutQuart(t: Float): Float {
    val inv = 1f - t.coerceIn(0f, 1f)
    return 1f - inv * inv * inv * inv
}

private fun luminance(colorArgb: Int): Float {
    return (0.299f * Color.red(colorArgb) + 0.587f * Color.green(colorArgb) + 0.114f * Color.blue(colorArgb)) / 255f
}

private fun blendColors(fromArgb: Int, toArgb: Int, t: Float): Int {
    val f = t.coerceIn(0f, 1f)
    val inv = 1f - f
    val a = (Color.alpha(fromArgb) * inv + Color.alpha(toArgb) * f).toInt().coerceIn(0, 255)
    val r = (Color.red(fromArgb) * inv + Color.red(toArgb) * f).toInt().coerceIn(0, 255)
    val g = (Color.green(fromArgb) * inv + Color.green(toArgb) * f).toInt().coerceIn(0, 255)
    val b = (Color.blue(fromArgb) * inv + Color.blue(toArgb) * f).toInt().coerceIn(0, 255)
    return Color.argb(a, r, g, b)
}

private fun adjustAlpha(colorArgb: Int, factor: Float): Int {
    val newAlpha = (Color.alpha(colorArgb) * factor.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
    return Color.argb(newAlpha, Color.red(colorArgb), Color.green(colorArgb), Color.blue(colorArgb))
}
