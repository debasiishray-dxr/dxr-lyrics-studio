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
import android.os.Build
import androidx.core.content.res.ResourcesCompat
import com.example.model.BackgroundMode
import com.example.model.BackgroundTransitionStyle
import com.example.model.CornerOverlayStyle
import com.example.model.EffectLayerScope
import com.example.model.HighlightRenderMode
import com.example.model.LyricBlock
import com.example.model.LyricFont
import com.example.model.LyricProjectState
import com.example.model.TextAnimationStyle
import com.example.model.TextWeightOption
import com.example.model.containsComplexIndicScript
import com.example.model.resolveAudioFrameMetrics
import com.example.model.resolveBlockBackgroundSlots
import com.example.model.resolveContrastTextArgb
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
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
    private val cache = ConcurrentHashMap<LyricFont, Typeface>()
    private val customFileCache = ConcurrentHashMap<String, Typeface>()
    private val styledCache = ConcurrentHashMap<String, Typeface>()

    fun getTypeface(font: LyricFont): Typeface {
        return cache.getOrPut(font) {
            runCatching {
                if (!font.assetPath.isNullOrBlank()) {
                    Typeface.createFromAsset(context.assets, font.assetPath)
                } else {
                    ResourcesCompat.getFont(context, font.fontResId)
                }
            }.onFailure { err ->
                android.util.Log.e("LyricFontCache", "Failed to load font ${font.name}: ${err.message}")
            }.getOrNull() ?: Typeface.DEFAULT
        }
    }

    fun getStyledTypeface(
        font: LyricFont,
        customFilePath: String?,
        weight: TextWeightOption,
        italic: Boolean
    ): Typeface {
        val base = if (!customFilePath.isNullOrBlank()) {
            customFileCache.getOrPut(customFilePath) {
                runCatching {
                    val f = File(customFilePath)
                    if (f.exists()) Typeface.createFromFile(f) else getTypeface(font)
                }.getOrNull() ?: getTypeface(font)
            }
        } else {
            getTypeface(font)
        }
        // Preserve intrinsic style (Italic, Condensed, Bold) of static font files when no override is selected
        if (customFilePath.isNullOrBlank() && weight == TextWeightOption.REGULAR && !italic) {
            return base
        }
        val key = "${customFilePath ?: font.name}_${weight.weightValue}_$italic"
        return styledCache.getOrPut(key) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    Typeface.create(base, weight.weightValue, italic)
                } else {
                    val style = when {
                        weight.fauxBold && italic -> Typeface.BOLD_ITALIC
                        weight.fauxBold -> Typeface.BOLD
                        italic -> Typeface.ITALIC
                        else -> Typeface.NORMAL
                    }
                    Typeface.create(base, style)
                }
            }.getOrNull() ?: base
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
    private var lyricsBitmap: Bitmap? = null
    private var lyricsCanvas: Canvas? = null
    val fxBuffer = VisualFxBuffer()
    private val matrix = Matrix()
    private val dropletPath = Path()
    private val arcRect = RectF()
    val tmpRect = RectF()
    val spectrumBuf = FloatArray(16)

    // Reusable paints for zero per-frame allocation rendering
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    val scratchPaintA = Paint(Paint.ANTI_ALIAS_FLAG)
    val scratchPaintB = Paint(Paint.ANTI_ALIAS_FLAG)
    val rainRefractPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val rainRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val rainHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val rainDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val rainStreakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val rainShadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val rainShaderMatrix = Matrix()

    // Cached unit rain-droplet & rain-trail shaders (reused via Matrix for all 45 droplets)
    private var cachedTrailIntensity = -1f
    private var cachedTrailShader: LinearGradient? = null
    private var cachedDropIntensity = -1f
    private var cachedDropShader: RadialGradient? = null

    // Cached subtle vignette shader
    private var vigW = -1f
    private var vigH = -1f
    private var vigEdgeCol = 0
    private var vigShader: RadialGradient? = null

    // Cached 5 scalloped corner petal paths
    private var cachedPetalRadius = -1f
    private val petalPaths = Array(5) { Path() }

    // Cached sorted blocks + resolved background slot map
    private var cachedBlocksRef: List<LyricBlock>? = null
    private var cachedVisualRef: com.example.model.VisualStyle? = null
    private var cachedSortedBlocks: List<LyricBlock> = emptyList()
    private var cachedResolvedSlots: Map<String, Int> = emptyMap()

    fun getSortedBlocksAndSlots(
        blocks: List<LyricBlock>,
        visual: com.example.model.VisualStyle
    ): Pair<List<LyricBlock>, Map<String, Int>> {
        if (blocks === cachedBlocksRef && visual === cachedVisualRef) {
            return cachedSortedBlocks to cachedResolvedSlots
        }
        val sorted = blocks.sortedBy { it.startMs }
        val slots = resolveBlockBackgroundSlots(sorted, visual)
        cachedBlocksRef = blocks
        cachedVisualRef = visual
        cachedSortedBlocks = sorted
        cachedResolvedSlots = slots
        return sorted to slots
    }

    fun getVignetteShader(w: Float, h: Float, edgeColor: Int): RadialGradient {
        val existing = vigShader
        if (existing != null && vigW == w && vigH == h && vigEdgeCol == edgeColor) return existing
        val radius = max(w, h) * 0.85f
        val created = RadialGradient(
            w * 0.5f, h * 0.5f, radius,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, edgeColor),
            floatArrayOf(0f, 0.68f, 1f),
            Shader.TileMode.CLAMP
        )
        vigShader = created
        vigW = w
        vigH = h
        vigEdgeCol = edgeColor
        return created
    }

    fun getTrailShader(clampedIntensity: Float): LinearGradient {
        val existing = cachedTrailShader
        if (existing != null && abs(cachedTrailIntensity - clampedIntensity) < 0.005f) return existing
        val created = LinearGradient(
            0f, 0f, 0f, 1f,
            intArrayOf(
                Color.TRANSPARENT,
                Color.argb((0.18f * clampedIntensity * 255).toInt().coerceIn(0, 255), 255, 255, 255),
                Color.argb((0.32f * clampedIntensity * 255).toInt().coerceIn(0, 255), 20, 10, 12)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        cachedTrailShader = created
        cachedTrailIntensity = clampedIntensity
        return created
    }

    fun getDropletShadeShader(clampedIntensity: Float): RadialGradient {
        val existing = cachedDropShader
        if (existing != null && abs(cachedDropIntensity - clampedIntensity) < 0.005f) return existing
        val created = RadialGradient(
            -0.18f, -0.22f, 1.0f,
            intArrayOf(
                Color.argb((0.18f * clampedIntensity * 255).toInt().coerceIn(0, 255), 255, 255, 255),
                Color.TRANSPARENT,
                Color.argb((0.26f * clampedIntensity * 255).toInt().coerceIn(0, 255), 0, 0, 0)
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        cachedDropShader = created
        cachedDropIntensity = clampedIntensity
        return created
    }

    fun getPetalPaths(radius: Float): Array<Path> {
        if (abs(cachedPetalRadius - radius) > 0.5f) {
            for (i in 0 until 5) {
                populateScallopedThreePetalPath(petalPaths[i], radius * PETAL_LAYER_SCALES[i])
            }
            cachedPetalRadius = radius
        }
        return petalPaths
    }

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

    fun obtainLyricsCanvas(width: Int, height: Int): Pair<Bitmap, Canvas> {
        val current = lyricsBitmap
        if (current != null && !current.isRecycled && current.width == width && current.height == height) {
            current.eraseColor(Color.TRANSPARENT)
            return current to lyricsCanvas!!
        }
        current?.recycle()
        val created = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val createdCanvas = Canvas(created)
        lyricsBitmap = created
        lyricsCanvas = createdCanvas
        return created to createdCanvas
    }

    fun matrix(): Matrix = matrix
    fun dropletPath(): Path = dropletPath
    fun arcRect(): RectF = arcRect

    fun release() {
        bitmap?.recycle()
        bitmap = null
        canvas = null
        lyricsBitmap?.recycle()
        lyricsBitmap = null
        lyricsCanvas = null
        fxBuffer.release()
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

internal data class StyledWord(
    val text: String,
    val isHighlighted: Boolean
)

internal data class MeasuredWord(
    val word: StyledWord,
    val width: Float,
    val spaceAfterWidth: Float
)

internal data class MeasuredLine(
    val words: List<MeasuredWord>,
    val totalWidth: Float
)

private data class ActivePalette(
    val bgArgb: Int,
    val textArgb: Int,
    val accentArgb: Int,
    val frameArgb: Int,
    val emergingTintArgb: Int,
    val bgAccentColorArgb: Int? = null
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
private val PETAL_LAYER_SCALES = floatArrayOf(1.00f, 0.79f, 0.65f, 0.47f, 0.31f)
private val SMEAR_OFFSETS = floatArrayOf(-1.0f, -0.68f, -0.36f, 0f, 0.36f, 0.68f, 1.0f)
private val SMEAR_WEIGHTS = floatArrayOf(0.11f, 0.18f, 0.27f, 0.42f, 0.27f, 0.18f, 0.11f)
private val WIPE_GHOST_OFFSETS = floatArrayOf(-1.0f, -0.6f, -0.28f)
private val WIPE_GHOST_ALPHAS = floatArrayOf(0.14f, 0.24f, 0.36f)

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
    val fxState = projectState.effects
    val useRainyGlass = visual.rainyGlassEnabled && visual.rainyGlassIntensity > 0.02f
    val hasEffects = fxState.hasActiveEffects

    // Fast path: preserve exact Phase 2.6 behavior when no Phase 3 effects are active
    val buf = renderBuffer ?: defaultBufferForThread()
    if (!hasEffects) {
        if (useRainyGlass) {
            val (sceneBitmap, sceneCanvas) = buf.obtainCanvas(widthInt, heightInt)
            val activeBgAccentArgb = drawBaseScene(sceneCanvas, timestampMs, projectState, fontResolver, buf)
            canvas.drawBitmap(sceneBitmap, 0f, 0f, null)
            drawRainyGlassOverlay(
                targetCanvas = canvas,
                sceneBitmap = sceneBitmap,
                timestampMs = timestampMs,
                intensity = visual.rainyGlassIntensity,
                buffer = buf,
                bgAccentColorArgb = activeBgAccentArgb
            )
        } else {
            drawBaseScene(canvas, timestampMs, projectState, fontResolver, buf)
        }
        return
    }

    // Layered Phase 3 rendering path (identical in live preview and 60fps MP4 export)
    val audio = resolveAudioFrameMetrics(timestampMs, projectState, buf.spectrumBuf)
    val bgParticles = fxState.activeParticlesAt(timestampMs, EffectLayerScope.BACKGROUND_ONLY)
    val bgVisuals = fxState.activeVisualEffectsAt(timestampMs, EffectLayerScope.BACKGROUND_ONLY)
    val lyricParticles = fxState.activeParticlesAt(timestampMs, EffectLayerScope.LYRICS_ONLY)
    val lyricVisuals = fxState.activeVisualEffectsAt(timestampMs, EffectLayerScope.LYRICS_ONLY)
    val fullParticles = fxState.activeParticlesAt(timestampMs, EffectLayerScope.FULL_FRAME)
    val fullVisuals = fxState.activeVisualEffectsAt(timestampMs, EffectLayerScope.FULL_FRAME)

    val (sceneBitmap, sceneCanvas) = buf.obtainCanvas(widthInt, heightInt)
    val activeBgAccentArgb = drawBaseSceneWithLayers(
        canvas = sceneCanvas,
        sceneBitmap = sceneBitmap,
        timestampMs = timestampMs,
        projectState = projectState,
        fontResolver = fontResolver,
        buf = buf,
        audio = audio,
        bgParticles = bgParticles,
        bgVisuals = bgVisuals,
        lyricParticles = lyricParticles,
        lyricVisuals = lyricVisuals
    )

    if (useRainyGlass) {
        val rainSource = buf.fxBuffer.obtainSnapshot(sceneBitmap) ?: sceneBitmap
        if (rainSource !== sceneBitmap) {
            drawRainyGlassOverlay(
                targetCanvas = sceneCanvas,
                sceneBitmap = rainSource,
                timestampMs = timestampMs,
                intensity = visual.rainyGlassIntensity,
                buffer = buf,
                bgAccentColorArgb = activeBgAccentArgb
            )
        } else {
            canvas.drawBitmap(sceneBitmap, 0f, 0f, null)
            drawRainyGlassOverlay(
                targetCanvas = canvas,
                sceneBitmap = sceneBitmap,
                timestampMs = timestampMs,
                intensity = visual.rainyGlassIntensity,
                buffer = buf,
                bgAccentColorArgb = activeBgAccentArgb
            )
            if (fullParticles.isNotEmpty()) {
                drawParticleEffectsLayer(canvas, timestampMs, fullParticles, audio)
            }
            if (fullVisuals.isNotEmpty()) {
                drawVisualEffectsLayer(canvas, null, timestampMs, fullVisuals, audio, buf.fxBuffer)
            }
            return
        }
    }

    if (fullParticles.isNotEmpty()) {
        drawParticleEffectsLayer(sceneCanvas, timestampMs, fullParticles, audio)
    }

    if (fullVisuals.isNotEmpty()) {
        drawVisualEffectsLayer(sceneCanvas, sceneBitmap, timestampMs, fullVisuals, audio, buf.fxBuffer)
    }

    canvas.drawBitmap(sceneBitmap, 0f, 0f, null)
}

private fun drawBaseScene(
    canvas: Canvas,
    timestampMs: Long,
    projectState: LyricProjectState,
    fontResolver: (LyricFont) -> Typeface,
    buf: LyricRenderBuffer
): Int? {
    val w = canvas.width.toFloat()
    val h = canvas.height.toFloat()
    val minDim = min(w, h)
    val (sortedBlocks, resolvedSlots) = buf.getSortedBlocksAndSlots(projectState.blocks, projectState.visual)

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
    val currentBlock = sortedBlocks.getOrNull(paletteIndex)
    val currentSlot = currentBlock?.let { resolvedSlots[it.id] } ?: 0
    val palette = resolvePaletteForSlot(projectState, currentSlot)

    val visual = projectState.visual
    val prevBlock = if (paletteIndex > 0) sortedBlocks[paletteIndex - 1] else null
    val prevSlot = prevBlock?.let { resolvedSlots[it.id] } ?: currentSlot
    val transitionDurationMs = visual.bgTransitionDurationMs.coerceIn(100L, 1200L)
    val elapsedSinceBlockStart = if (currentBlock != null) timestampMs - currentBlock.startMs else -1L
    val isTransitioningBg = visual.bgTransitionEnabled &&
        prevBlock != null &&
        prevSlot != currentSlot &&
        elapsedSinceBlockStart in 0L until transitionDurationMs

    val effectiveFrameColor: Int
    val effectiveBgAccentArgb: Int?
    if (isTransitioningBg) {
        val fromPalette = resolvePaletteForSlot(projectState, prevSlot)
        val rawT = (elapsedSinceBlockStart.toFloat() / transitionDurationMs.toFloat()).coerceIn(0f, 1f)
        val easedT = easeOutCubic(rawT)
        if (fromPalette.bgArgb != palette.bgArgb) {
            drawBackgroundWithTransition(
                canvas = canvas,
                w = w,
                h = h,
                fromBgArgb = fromPalette.bgArgb,
                toBgArgb = palette.bgArgb,
                style = visual.bgTransitionStyle,
                rawT = rawT,
                easedT = easedT,
                seedIndex = paletteIndex,
                buf = buf
            )
        } else {
            drawBackground(canvas, w, h, palette.bgArgb, buf)
        }
        effectiveFrameColor = blendColors(fromPalette.frameArgb, palette.frameArgb, easedT)
        effectiveBgAccentArgb = when {
            fromPalette.bgAccentColorArgb != null && palette.bgAccentColorArgb != null ->
                blendColors(fromPalette.bgAccentColorArgb, palette.bgAccentColorArgb, easedT)
            palette.bgAccentColorArgb != null ->
                adjustAlpha(palette.bgAccentColorArgb, easedT)
            fromPalette.bgAccentColorArgb != null ->
                adjustAlpha(fromPalette.bgAccentColorArgb, 1f - easedT)
            else -> null
        }
    } else {
        // 1. Clean rich solid / multi-slot background with ultra-subtle depth
        drawBackground(canvas, w, h, palette.bgArgb, buf)
        effectiveFrameColor = palette.frameArgb
        effectiveBgAccentArgb = palette.bgAccentColorArgb
    }

    // 1b. Optional subtle ambient background accent glow & delicate particles when enabled for this slot
    if (effectiveBgAccentArgb != null && Color.alpha(effectiveBgAccentArgb) > 4) {
        drawBackgroundAccentElements(
            canvas = canvas,
            w = w,
            h = h,
            minDim = minDim,
            timestampMs = timestampMs,
            accentColorArgb = effectiveBgAccentArgb,
            buf = buf
        )
    }

    // 2. Corner Moving Flower Petals (Top-Right & Bottom-Left ONLY) or Double Border
    drawCornerOverlay(
        canvas = canvas,
        w = w,
        h = h,
        minDim = minDim,
        timestampMs = timestampMs,
        style = projectState.visual.cornerOverlay,
        bgColorArgb = palette.bgArgb,
        frameColorArgb = effectiveFrameColor,
        accentColorArgb = palette.accentArgb,
        bgAccentColorArgb = effectiveBgAccentArgb,
        buf = buf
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
    return effectiveBgAccentArgb
}

private fun drawBaseSceneWithLayers(
    canvas: Canvas,
    sceneBitmap: Bitmap,
    timestampMs: Long,
    projectState: LyricProjectState,
    fontResolver: (LyricFont) -> Typeface,
    buf: LyricRenderBuffer,
    audio: com.example.model.AudioFrameMetrics,
    bgParticles: List<com.example.model.ParticleEffectInstance>,
    bgVisuals: List<com.example.model.VisualEffectInstance>,
    lyricParticles: List<com.example.model.ParticleEffectInstance>,
    lyricVisuals: List<com.example.model.VisualEffectInstance>
): Int? {
    val w = canvas.width.toFloat()
    val h = canvas.height.toFloat()
    val minDim = min(w, h)
    val (sortedBlocks, resolvedSlots) = buf.getSortedBlocksAndSlots(projectState.blocks, projectState.visual)

    var activeIndex = -1
    var activeBlock: LyricBlock? = null
    var lastPassedIndex = 0
    for (i in sortedBlocks.indices) {
        val block = sortedBlocks[i]
        if (timestampMs >= block.startMs) lastPassedIndex = i
        if (timestampMs in block.startMs..block.endMs) {
            activeIndex = i
            activeBlock = block
            break
        }
    }

    val paletteIndex = if (activeIndex >= 0) activeIndex else lastPassedIndex
    val currentBlock = sortedBlocks.getOrNull(paletteIndex)
    val currentSlot = currentBlock?.let { resolvedSlots[it.id] } ?: 0
    val palette = resolvePaletteForSlot(projectState, currentSlot)

    val visual = projectState.visual
    val prevBlock = if (paletteIndex > 0) sortedBlocks[paletteIndex - 1] else null
    val prevSlot = prevBlock?.let { resolvedSlots[it.id] } ?: currentSlot
    val transitionDurationMs = visual.bgTransitionDurationMs.coerceIn(100L, 1200L)
    val elapsedSinceBlockStart = if (currentBlock != null) timestampMs - currentBlock.startMs else -1L
    val isTransitioningBg = visual.bgTransitionEnabled &&
        prevBlock != null &&
        prevSlot != currentSlot &&
        elapsedSinceBlockStart in 0L until transitionDurationMs

    val effectiveFrameColor: Int
    val effectiveBgAccentArgb: Int?
    if (isTransitioningBg) {
        val fromPalette = resolvePaletteForSlot(projectState, prevSlot)
        val rawT = (elapsedSinceBlockStart.toFloat() / transitionDurationMs.toFloat()).coerceIn(0f, 1f)
        val easedT = easeOutCubic(rawT)
        if (fromPalette.bgArgb != palette.bgArgb) {
            drawBackgroundWithTransition(canvas, w, h, fromPalette.bgArgb, palette.bgArgb, visual.bgTransitionStyle, rawT, easedT, paletteIndex, buf)
        } else {
            drawBackground(canvas, w, h, palette.bgArgb, buf)
        }
        effectiveFrameColor = blendColors(fromPalette.frameArgb, palette.frameArgb, easedT)
        effectiveBgAccentArgb = when {
            fromPalette.bgAccentColorArgb != null && palette.bgAccentColorArgb != null ->
                blendColors(fromPalette.bgAccentColorArgb, palette.bgAccentColorArgb, easedT)
            palette.bgAccentColorArgb != null -> adjustAlpha(palette.bgAccentColorArgb, easedT)
            fromPalette.bgAccentColorArgb != null -> adjustAlpha(fromPalette.bgAccentColorArgb, 1f - easedT)
            else -> null
        }
    } else {
        drawBackground(canvas, w, h, palette.bgArgb, buf)
        effectiveFrameColor = palette.frameArgb
        effectiveBgAccentArgb = palette.bgAccentColorArgb
    }

    if (effectiveBgAccentArgb != null && Color.alpha(effectiveBgAccentArgb) > 4) {
        drawBackgroundAccentElements(canvas, w, h, minDim, timestampMs, effectiveBgAccentArgb, buf)
    }

    // Background-only Phase 3 particles & visual FX (behind corner overlays and lyrics)
    if (bgParticles.isNotEmpty()) {
        drawParticleEffectsLayer(canvas, timestampMs, bgParticles, audio)
    }
    if (bgVisuals.isNotEmpty()) {
        drawVisualEffectsLayer(canvas, sceneBitmap, timestampMs, bgVisuals, audio, buf.fxBuffer)
    }

    drawCornerOverlay(canvas, w, h, minDim, timestampMs, visual.cornerOverlay, palette.bgArgb, effectiveFrameColor, palette.accentArgb, effectiveBgAccentArgb, buf)

    if (activeBlock != null && activeBlock.text.isNotBlank()) {
        val blockDuration = activeBlock.durationMs.toFloat().coerceAtLeast(100f)
        val rawProgress = ((timestampMs - activeBlock.startMs).toFloat() / blockDuration).coerceIn(0f, 1f)
        val remainingMs = (activeBlock.endMs - timestampMs).coerceAtLeast(0L)

        if (lyricParticles.isNotEmpty() || lyricVisuals.isNotEmpty()) {
            val (lyricsBmp, lyricsCanvas) = buf.obtainLyricsCanvas(canvas.width, canvas.height)
            drawAnimatedLyricBlock(
                canvas = lyricsCanvas,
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
            if (lyricParticles.isNotEmpty()) {
                drawParticleEffectsLayer(lyricsCanvas, timestampMs, lyricParticles, audio)
            }
            if (lyricVisuals.isNotEmpty()) {
                drawVisualEffectsLayer(lyricsCanvas, lyricsBmp, timestampMs, lyricVisuals, audio, buf.fxBuffer)
            }
            canvas.drawBitmap(lyricsBmp, 0f, 0f, null)
        } else {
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
    return effectiveBgAccentArgb
}

private fun resolvePaletteForSlot(projectState: LyricProjectState, slotIndex: Int): ActivePalette {
    val v = projectState.visual
    val t = projectState.typography
    val safeSlot = slotIndex.coerceIn(0, 3)

    val bg = when (safeSlot) {
        0 -> if (v.backgroundSlots.isNotEmpty()) v.slotColor(0) else v.primaryBgArgb
        1 -> if (v.backgroundSlots.size > 1) v.slotColor(1) else v.secondaryBgArgb
        else -> v.slotColor(safeSlot)
    }

    val smartContrastText = resolveContrastTextArgb(bg)
    val defaultText = when (safeSlot) {
        0 -> if (abs(luminance(bg) - luminance(v.primaryTextArgb)) > 0.25f) {
            v.primaryTextArgb
        } else smartContrastText
        1 -> if (abs(luminance(bg) - luminance(v.secondaryTextArgb)) > 0.25f) {
            v.secondaryTextArgb
        } else smartContrastText
        else -> smartContrastText
    }
    val defaultAccent = when (safeSlot) {
        0 -> if (abs(luminance(bg) - luminance(v.primaryAccentArgb)) > 0.20f) {
            v.primaryAccentArgb
        } else smartContrastText
        1 -> if (abs(luminance(bg) - luminance(v.secondaryAccentArgb)) > 0.20f) {
            v.secondaryAccentArgb
        } else smartContrastText
        else -> smartContrastText
    }

    val slotAccentEnabled = v.isSlotAccentEnabled(safeSlot)
    val slotAccentArgb = if (slotAccentEnabled) v.slotAccentColor(safeSlot) else null

    val textColor = if (t.useCustomTextColor) t.customTextColorArgb else defaultText
    val accentColor = when {
        t.useCustomHighlightColor -> t.customHighlightColorArgb
        slotAccentArgb != null -> slotAccentArgb
        else -> defaultAccent
    }
    // Corner flower petals default to exact high-contrast contrasting color (#F5EFE6 on #260808, #260808 on #F5EFE6)
    val frameColor = if (v.useCustomFrameColor) v.customFrameColorArgb else defaultText

    // Muted warm burgundy/crimson emerging tint matching reference video's 25% fade-in hue
    val isDarkBg = luminance(bg) < 0.45f
    val emergingTint = when {
        slotAccentArgb != null -> blendColors(bg, slotAccentArgb, 0.36f)
        isDarkBg -> blendColors(bg, 0xFFB84A52.toInt(), 0.42f)
        else -> blendColors(bg, 0xFF9C3A40.toInt(), 0.42f)
    }

    return ActivePalette(
        bgArgb = bg,
        textArgb = textColor,
        accentArgb = accentColor,
        frameArgb = frameColor,
        emergingTintArgb = emergingTint,
        bgAccentColorArgb = slotAccentArgb
    )
}

/**
 * Draws tasteful, optional ambient radial glow and delicate floating accent particles
 * strictly when the active background slot has its independent Accent Colour enabled.
 */
private fun drawBackgroundAccentElements(
    canvas: Canvas,
    w: Float,
    h: Float,
    minDim: Float,
    timestampMs: Long,
    accentColorArgb: Int,
    buf: LyricRenderBuffer
) {
    val tSec = timestampMs / 1000.0
    val strength = (Color.alpha(accentColorArgb) / 255f).coerceIn(0f, 1f)
    if (strength <= 0.02f) return

    // Soft off-center atmospheric accent glow leaving the main solid background color clean
    val glowX = w * (0.5f + 0.14f * sin(tSec * 0.45).toFloat())
    val glowY = h * (0.48f + 0.10f * cos(tSec * 0.35).toFloat())
    val glowPaint = buf.scratchPaintA
    glowPaint.reset()
    glowPaint.isAntiAlias = true
    glowPaint.shader = RadialGradient(
        glowX,
        glowY,
        max(w, h) * 0.62f,
        intArrayOf(
            adjustAlpha(accentColorArgb, 0.16f * strength),
            adjustAlpha(accentColorArgb, 0.05f * strength),
            Color.TRANSPARENT
        ),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, w, h, glowPaint)
    glowPaint.shader = null

    // Delicate floating ambient dust motes tinted with this slot's accent color
    val particlePaint = buf.fillPaint
    particlePaint.shader = null
    for (i in 0 until 14) {
        val seed = (i + 1) * 0.731
        val baseX = ((i * 0.193 + 0.07) % 0.90 + 0.05).toFloat()
        val driftY = (((i * 0.137 + tSec * (0.012 + (i % 4) * 0.004)) % 1.06) - 0.03).toFloat()
        val px = (baseX + 0.025f * sin(tSec * 0.7 + seed * 4.0).toFloat()) * w
        val py = (1f - driftY) * h
        val r = max(1.5f, minDim * (0.0032f + (i % 3) * 0.0018f))
        val twinkle = (0.45f + 0.55f * sin(tSec * 1.9 + seed * 6.0).toFloat()).coerceIn(0f, 1f)
        particlePaint.color = adjustAlpha(accentColorArgb, 0.28f * strength * twinkle)
        canvas.drawCircle(px, py, r, particlePaint)
    }
}

private fun drawBackground(canvas: Canvas, w: Float, h: Float, bgArgb: Int, buf: LyricRenderBuffer) {
    val bgPaint = buf.fillPaint
    bgPaint.shader = null
    bgPaint.color = bgArgb
    canvas.drawRect(0f, 0f, w, h, bgPaint)
    drawSubtleVignette(canvas, w, h, bgArgb, buf)
}

private fun drawBackgroundWithTransition(
    canvas: Canvas,
    w: Float,
    h: Float,
    fromBgArgb: Int,
    toBgArgb: Int,
    style: BackgroundTransitionStyle,
    rawT: Float,
    easedT: Float,
    seedIndex: Int,
    buf: LyricRenderBuffer
) {
    val paint = buf.fillPaint
    paint.shader = null
    when (style) {
        BackgroundTransitionStyle.FADE -> {
            paint.color = fromBgArgb
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.color = adjustAlpha(toBgArgb, easedT)
            canvas.drawRect(0f, 0f, w, h, paint)
        }

        BackgroundTransitionStyle.SLIDE -> {
            val shiftX = easedT * w
            paint.color = fromBgArgb
            canvas.drawRect(-shiftX, 0f, w - shiftX, h, paint)
            paint.color = toBgArgb
            canvas.drawRect(w - shiftX, 0f, w * 2f - shiftX, h, paint)
            // Soft leading seam shadow for depth during slide push
            val seamX = w - shiftX
            val seamWidth = w * 0.08f
            val seamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    seamX - seamWidth,
                    0f,
                    seamX,
                    0f,
                    intArrayOf(Color.TRANSPARENT, Color.argb(46, 0, 0, 0)),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(seamX - seamWidth, 0f, seamX, h, seamPaint)
        }

        BackgroundTransitionStyle.ZOOM -> {
            paint.color = fromBgArgb
            canvas.drawRect(0f, 0f, w, h, paint)
            val scale = 0.28f + 0.72f * easedT
            val halfW = (w * 0.5f) * scale
            val halfH = (h * 0.5f) * scale
            val cx = w * 0.5f
            val cy = h * 0.5f
            val zoomRect = RectF(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
            val cornerRadius = (1f - easedT) * (min(w, h) * 0.14f)
            paint.color = adjustAlpha(toBgArgb, (0.35f + 0.65f * easedT).coerceIn(0f, 1f))
            canvas.drawRoundRect(zoomRect, cornerRadius, cornerRadius, paint)
        }

        BackgroundTransitionStyle.BLUR -> {
            // Pure-Canvas deterministic defocus dissolve (works API 24+ and on MP4 Surface encoders)
            val baseMix = blendColors(fromBgArgb, toBgArgb, easedT)
            paint.color = baseMix
            canvas.drawRect(0f, 0f, w, h, paint)

            val blurBell = sin(rawT * PI).toFloat().coerceIn(0f, 1f)
            val maxR = max(w, h) * (0.48f + 0.34f * (1f - rawT))
            val washPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * (0.30f + 0.40f * rawT),
                    h * (0.35f + 0.30f * (1f - rawT)),
                    maxR,
                    intArrayOf(
                        adjustAlpha(toBgArgb, blurBell * 0.72f),
                        adjustAlpha(fromBgArgb, blurBell * 0.38f),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w, h, washPaint)
            val secondaryWash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * (0.72f - 0.44f * rawT),
                    h * (0.68f - 0.36f * rawT),
                    maxR * 0.85f,
                    intArrayOf(
                        adjustAlpha(blendColors(fromBgArgb, Color.WHITE, 0.18f), blurBell * 0.28f),
                        adjustAlpha(toBgArgb, blurBell * 0.48f),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.46f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w, h, secondaryWash)
        }

        BackgroundTransitionStyle.GLITCH -> {
            // Deterministic horizontal slice bands synced strictly to timestampMs
            val step = (rawT * 14f).toInt()
            paint.color = if (easedT < 0.5f) fromBgArgb else toBgArgb
            canvas.drawRect(0f, 0f, w, h, paint)

            val sliceCount = 12
            val sliceH = h / sliceCount.toFloat()
            val glitchStrength = (1f - abs(rawT - 0.45f) / 0.55f).coerceIn(0f, 1f)
            for (i in 0 until sliceCount) {
                var hash = (step * 2654435761L) xor (i * 1013904223L) xor (seedIndex * 374761393L)
                hash = hash xor (hash ushr 15)
                val roll = ((hash and 0x7FFFL).toFloat() / 32767f)
                val top = i * sliceH
                val bottom = top + sliceH + 1f
                if (roll < easedT + 0.12f * glitchStrength) {
                    paint.color = toBgArgb
                    canvas.drawRect(0f, top, w, bottom, paint)
                } else {
                    paint.color = fromBgArgb
                    canvas.drawRect(0f, top, w, bottom, paint)
                }
                if (glitchStrength > 0.2f && roll > 0.68f) {
                    val shift = ((roll - 0.68f) / 0.32f) * w * 0.06f * glitchStrength
                    val barH = max(2f, sliceH * 0.18f)
                    paint.color = adjustAlpha(0xFFFF2A54.toInt(), 0.42f * glitchStrength)
                    canvas.drawRect(0f, top, w - shift, top + barH, paint)
                    paint.color = adjustAlpha(0xFF00E5FF.toInt(), 0.34f * glitchStrength)
                    canvas.drawRect(shift, bottom - barH, w, bottom, paint)
                }
            }
        }
    }
    drawSubtleVignette(canvas, w, h, blendColors(fromBgArgb, toBgArgb, easedT), buf)
}

private fun drawSubtleVignette(canvas: Canvas, w: Float, h: Float, bgArgb: Int, buf: LyricRenderBuffer) {
    // Ultra-subtle studio edge tone preserving crisp #260808 / #F5EFE6 graphic purity
    val lum = luminance(bgArgb)
    val edgeColor = if (lum > 0.5f) {
        Color.argb(12, 38, 8, 8)
    } else {
        Color.argb(36, 0, 0, 0)
    }
    val vignettePaint = buf.scratchPaintA
    vignettePaint.reset()
    vignettePaint.isAntiAlias = true
    vignettePaint.shader = buf.getVignetteShader(w, h, edgeColor)
    canvas.drawRect(0f, 0f, w, h, vignettePaint)
    vignettePaint.shader = null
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
    accentColorArgb: Int,
    bgAccentColorArgb: Int? = null,
    buf: LyricRenderBuffer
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
                cutoutBgColor = bgColorArgb,
                bgAccentColorArgb = bgAccentColorArgb,
                buf = buf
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
                cutoutBgColor = bgColorArgb,
                bgAccentColorArgb = bgAccentColorArgb,
                buf = buf
            )
            canvas.restore()
        }

        CornerOverlayStyle.DOUBLE_LINE_BORDER -> {
            val outerInset = minDim * 0.044f
            val innerInset = minDim * 0.062f
            val outerStroke = max(1.5f, minDim * 0.0042f)
            val innerStroke = max(1f, minDim * 0.0020f)
            val cornerAccentSize = minDim * 0.032f

            val p = buf.strokePaint
            p.shader = null
            p.color = adjustAlpha(frameColorArgb, 0.85f)
            p.strokeWidth = outerStroke
            canvas.drawRect(outerInset, outerInset, w - outerInset, h - outerInset, p)

            p.color = adjustAlpha(frameColorArgb, 0.45f)
            p.strokeWidth = innerStroke
            canvas.drawRect(innerInset, innerInset, w - innerInset, h - innerInset, p)

            p.color = adjustAlpha(accentColorArgb, 0.90f)
            p.strokeWidth = outerStroke * 0.95f
            canvas.drawRect(outerInset, outerInset, outerInset + cornerAccentSize, outerInset + cornerAccentSize, p)
            canvas.drawRect(w - outerInset - cornerAccentSize, outerInset, w - outerInset, outerInset + cornerAccentSize, p)
            canvas.drawRect(outerInset, h - outerInset - cornerAccentSize, outerInset + cornerAccentSize, h - outerInset, p)
            canvas.drawRect(w - outerInset - cornerAccentSize, h - outerInset - cornerAccentSize, w - outerInset, h - outerInset, p)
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
    cutoutBgColor: Int,
    bgAccentColorArgb: Int? = null,
    buf: LyricRenderBuffer
) {
    val paint = buf.fillPaint
    paint.shader = null
    val paths = buf.getPetalPaths(radius)
    val coreColor = if (bgAccentColorArgb != null) blendColors(petalColor, bgAccentColorArgb, 0.72f) else petalColor

    paint.color = petalColor
    canvas.drawPath(paths[0], paint) // Outer bold scalloped petals
    paint.color = cutoutBgColor
    canvas.drawPath(paths[1], paint) // Crisp inner negative-space ring
    paint.color = petalColor
    canvas.drawPath(paths[2], paint) // Middle petal contour ribbon
    paint.color = cutoutBgColor
    canvas.drawPath(paths[3], paint) // Inner negative-space core cutout
    paint.color = coreColor
    canvas.drawPath(paths[4], paint) // Center petal core (optional accent tint when enabled)
}

/**
 * Populates a bold, lush 3-lobed scalloped flower-heart silhouette extending from the corner origin
 * (slightly overshot past -X/+Y edges so rotation sway never exposes a gap at the canvas corner!).
 */
private fun populateScallopedThreePetalPath(path: Path, r: Float) {
    // Anchor slightly behind the canvas edge so +-5° sway stays seamlessly cropped by the corner
    val bleed = r * 0.14f
    path.reset()
    path.moveTo(-bleed, bleed)
    // Edge-hugging start up the vertical left edge
    path.lineTo(-bleed, -r * 0.94f)

    // Lobe 1: Tall left-side rounded petal curving inward into upper valley
    path.cubicTo(
        r * 0.18f, -r * 1.12f,
        r * 0.56f, -r * 0.96f,
        r * 0.42f, -r * 0.56f
    )

    // Lobe 2: Prominent diagonal scalloped heart-flower center petal
    path.cubicTo(
        r * 0.78f, -r * 0.88f,
        r * 1.14f, -r * 0.56f,
        r * 0.72f, -r * 0.24f
    )

    // Lobe 3: Broad bottom-right rounded petal sweeping down to the horizontal edge
    path.cubicTo(
        r * 1.06f, -r * 0.30f,
        r * 1.04f, r * 0.08f,
        r * 0.86f, bleed
    )

    path.close()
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
    buffer: LyricRenderBuffer,
    bgAccentColorArgb: Int? = null
) {
    val w = targetCanvas.width.toFloat()
    val h = targetCanvas.height.toFloat()
    val minDim = min(w, h)
    val tSec = timestampMs / 1000.0
    val clampedIntensity = intensity.coerceIn(0f, 1f)
    val activeCount = (RAIN_DROPLETS.size * (0.35f + 0.65f * clampedIntensity)).toInt()
        .coerceIn(10, RAIN_DROPLETS.size)

    val refractPaint = buffer.rainRefractPaint
    val rimPaint = buffer.rainRimPaint
    val highlightPaint = buffer.rainHighlightPaint
    val dotPaint = buffer.rainDotPaint
    val streakPaint = buffer.rainStreakPaint
    val internalShadePaint = buffer.rainShadePaint
    val trailShader = buffer.getTrailShader(clampedIntensity)
    val dropShadeShader = buffer.getDropletShadeShader(clampedIntensity)
    val shaderMatrix = buffer.rainShaderMatrix
    streakPaint.shader = trailShader
    internalShadePaint.shader = dropShadeShader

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

        // 1. Fine vertical rain micro-trail trailing above sliding droplets (zero shader allocation!)
        if (spec.hasTrail) {
            val trailLen = spec.trailLengthFrac * h
            val trailTopY = cy - ry - trailLen
            val trailBottomY = cy - ry * 0.85f
            val trailSpan = max(1f, trailBottomY - trailTopY)
            streakPaint.strokeWidth = max(1f, rx * 0.22f)
            shaderMatrix.setScale(1f, trailSpan)
            shaderMatrix.postTranslate(0f, trailTopY)
            trailShader.setLocalMatrix(shaderMatrix)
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

        // Subtle glass internal depth tint inside bottom of droplet (zero shader/Paint allocation!)
        val shadeR = ry * 1.35f
        shaderMatrix.setScale(shadeR, shadeR)
        shaderMatrix.postTranslate(cx, cy)
        dropShadeShader.setLocalMatrix(shaderMatrix)
        targetCanvas.drawPath(dropPath, internalShadePaint)
        targetCanvas.restore()

        // 4. Subtle dark outer rim (alpha = 0.45) framing the droplet against both maroon & cream backgrounds
        rimPaint.strokeWidth = max(1.1f, rx * 0.16f)
        rimPaint.color = Color.argb((0.45f * 255).toInt(), 12, 4, 6)
        targetCanvas.drawPath(dropPath, rimPaint)

        // 5. Crisp bright inner highlight crescent (alpha = 0.75) with subtle deterministic shimmer
        val shimmer = 0.88f + 0.12f * sin(tSec * 3.2 + spec.shimmerPhase).toFloat()
        val crescentAlpha = (0.75f * shimmer * 255f).toInt().coerceIn(0, 255)
        val baseHighlight = if (bgAccentColorArgb != null) {
            blendColors(Color.argb(255, 255, 252, 248), bgAccentColorArgb, 0.28f)
        } else {
            Color.argb(255, 255, 252, 248)
        }
        highlightPaint.color = adjustAlpha(baseHighlight, crescentAlpha / 255f)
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
        highlightPaint.color = adjustAlpha(baseHighlight, (crescentAlpha * 0.65f) / 255f)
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

    val primaryTypeface = resolveStyledTypefaceWithFallback(
        base = fontResolver(typo.primaryFont),
        customPath = typo.customPrimaryFontPath,
        weight = typo.primaryFontWeight,
        italic = typo.primaryItalic
    )

    val highlightTypeface = resolveStyledTypefaceWithFallback(
        base = fontResolver(typo.highlightFont),
        customPath = typo.customHighlightFontPath,
        weight = typo.highlightWeight,
        italic = typo.highlightItalic
    )

    val highlightScaleFactor = when (typo.highlightMode) {
        HighlightRenderMode.OUTLINED_DISPLAY -> typo.highlightScale.coerceIn(1.1f, 2.1f)
        HighlightRenderMode.CURSIVE_SCRIPT -> when (typo.highlightFont) {
            LyricFont.GREAT_VIBES, LyricFont.DANCING_SCRIPT, LyricFont.SACRAMENTO, LyricFont.SATISFY -> max(typo.highlightScale, 1.24f)
            else -> typo.highlightScale.coerceIn(1.0f, 1.8f)
        }
        HighlightRenderMode.ASTERISK_DECORATIVE -> typo.highlightScale.coerceIn(1.0f, 2.1f)
    }

    var fontSizePx = minDim * typo.fontSizePercent * typo.primaryScale.coerceIn(0.5f, 2.0f)
    val lineSpacingMult = typo.primaryLineSpacingMultiplier.coerceIn(0.9f, 2.2f)

    val blockHasIndicScript = words.any { containsComplexIndicScript(it.text) }

    fun createPaints(sizePx: Float): Pair<Paint, Paint> {
        val primary = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = primaryTypeface
            textSize = sizePx
            // Preserve OpenType HarfBuzz conjunct, vowel-sign & matra shaping on Bengali/Devanagari
            letterSpacing = if (blockHasIndicScript) 0f else typo.letterSpacingEm
            color = palette.textArgb
            textAlign = Paint.Align.LEFT
            isFakeBoldText = typo.primaryFontWeight.fauxBold
        }
        val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = highlightTypeface
            textSize = sizePx * highlightScaleFactor
            letterSpacing = if (blockHasIndicScript) 0f else typo.highlightLetterSpacingEm
            color = palette.accentArgb
            textAlign = Paint.Align.LEFT
            isFakeBoldText = typo.highlightWeight.fauxBold
        }
        return primary to highlight
    }

    var (primaryPaint, highlightPaint) = createPaints(fontSizePx)
    var lines = wrapWords(words, primaryPaint, highlightPaint, maxTextWidth)
    var lineHeight = fontSizePx * lineSpacingMult
    var totalHeight = lines.size * lineHeight

    if (totalHeight > maxTextHeight && totalHeight > 0f) {
        val fitScale = (maxTextHeight / totalHeight).coerceIn(0.45f, 1f)
        fontSizePx *= fitScale
        val resized = createPaints(fontSizePx)
        primaryPaint = resized.first
        highlightPaint = resized.second
        lines = wrapWords(words, primaryPaint, highlightPaint, maxTextWidth)
        lineHeight = fontSizePx * lineSpacingMult
        totalHeight = lines.size * lineHeight
    }

    val startTopY = (h - totalHeight) * 0.5f
    val baselineOffset = (lineHeight - (primaryPaint.descent() + primaryPaint.ascent())) * 0.5f
    val blockElapsedMs = (block.durationMs - remainingMs).coerceAtLeast(0L)
    val blockTimestampMs = block.startMs + blockElapsedMs
    val offsetX = typo.primaryOffsetXPercent * w
    val offsetY = typo.primaryOffsetYPercent * h

    // Apply primary position offset, rotation & opacity cleanly across both legacy & kinetic modes
    canvas.save()
    canvas.translate(offsetX, offsetY)
    if (abs(typo.primaryRotationDeg) > 0.05f) {
        canvas.rotate(typo.primaryRotationDeg, w * 0.5f, h * 0.5f)
    }

    // Route to additive Kinetic Typography Engine when enabled by user
    if (typo.kinetic.enabled) {
        drawKineticLyricBlock(
            canvas = canvas,
            w = w,
            padX = effectivePadX,
            lines = lines,
            startTopY = startTopY,
            lineHeight = lineHeight,
            baselineOffset = baselineOffset,
            elapsedMs = blockElapsedMs,
            remainingMs = remainingMs,
            blockDurationMs = block.durationMs,
            timestampMs = blockTimestampMs,
            primaryPaint = primaryPaint,
            highlightPaint = highlightPaint,
            fontSizePx = fontSizePx,
            projectState = projectState,
            paletteAccentArgb = palette.accentArgb,
            primaryAlign = typo.primaryTextAlign,
            bgAccentColorArgb = palette.bgAccentColorArgb
        )
        canvas.restore()
        return
    }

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
                alpha = passAlpha * typo.primaryOpacity,
                primaryPaint = primaryPaint,
                highlightPaint = highlightPaint,
                fontSizePx = fontSizePx,
                projectState = projectState,
                bgAccentColorArgb = palette.bgAccentColorArgb
            )
        }
        canvas.restore()
        return
    }

    val exitAlpha = (if (progress > 0.92f) {
        (1f - (progress - 0.92f) / 0.08f).coerceIn(0f, 1f)
    } else 1f) * typo.primaryOpacity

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
                projectState = projectState,
                bgAccentColorArgb = palette.bgAccentColorArgb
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
                exitAlpha = typo.primaryOpacity,
                primaryPaint = primaryPaint,
                highlightPaint = highlightPaint,
                fontSizePx = fontSizePx,
                projectState = projectState,
                bgAccentColorArgb = palette.bgAccentColorArgb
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
                projectState = projectState,
                bgAccentColorArgb = palette.bgAccentColorArgb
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
                projectState = projectState,
                bgAccentColorArgb = palette.bgAccentColorArgb
            )
        }
    }

    // Draw decorative asterisk motifs for legacy animations too when ASTERISK_DECORATIVE is selected
    if (typo.highlightMode == HighlightRenderMode.ASTERISK_DECORATIVE) {
        for (lineIdx in lines.indices) {
            val line = lines[lineIdx]
            var cursorX = (w - line.totalWidth) * 0.5f
            val baselineY = startTopY + lineIdx * lineHeight + baselineOffset
            for (mw in line.words) {
                if (mw.word.isHighlighted) {
                    drawAsteriskDecorationsForWord(
                        canvas = canvas,
                        wordLeftX = cursorX,
                        wordWidth = mw.width,
                        wordBaselineY = baselineY + typo.highlightOffsetYPercent * fontSizePx * 3f,
                        wordTextSizePx = highlightPaint.textSize,
                        timestampMs = blockTimestampMs,
                        elapsedMs = blockElapsedMs,
                        alphaMultiplier = exitAlpha,
                        accentColorArgb = palette.accentArgb,
                        config = typo.asteriskConfig
                    )
                }
                cursorX += mw.width + mw.spaceAfterWidth
            }
        }
    }
    canvas.restore()
}

private val rendererCustomFontCache = ConcurrentHashMap<String, Typeface>()
private val rendererStyledFontCache = ConcurrentHashMap<String, Typeface>()

private fun resolveStyledTypefaceWithFallback(
    base: Typeface,
    customPath: String?,
    weight: TextWeightOption,
    italic: Boolean
): Typeface {
    val chosenBase = if (!customPath.isNullOrBlank()) {
        rendererCustomFontCache.getOrPut(customPath) {
            runCatching {
                val f = File(customPath)
                if (f.exists()) Typeface.createFromFile(f) else base
            }.getOrNull() ?: base
        }
    } else base

    // Preserve intrinsic style (Italic, Condensed, Bold) of static font files when no override is selected
    if (weight == TextWeightOption.REGULAR && !italic) {
        return chosenBase
    }

    val cacheKey = "${customPath ?: System.identityHashCode(chosenBase)}_${weight.weightValue}_$italic"
    return rendererStyledFontCache.getOrPut(cacheKey) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                Typeface.create(chosenBase, weight.weightValue, italic)
            } else {
                val style = when {
                    weight.fauxBold && italic -> Typeface.BOLD_ITALIC
                    weight.fauxBold -> Typeface.BOLD
                    italic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }
                Typeface.create(chosenBase, style)
            }
        }.getOrNull() ?: chosenBase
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

    val heroHasIndic = containsComplexIndicScript(outlinedText)
    val scriptHasIndic = containsComplexIndicScript(scriptText)

    // Monumental condensed/classic outlined display text ("HOCHE")
    var heroSize = minDim * typo.fontSizePercent * max(typo.highlightScale, 1.85f)
    val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = resolveStyledTypefaceWithFallback(
            base = fontResolver(typo.highlightFont),
            customPath = typo.customHighlightFontPath,
            weight = typo.highlightWeight,
            italic = typo.highlightItalic
        )
        textSize = heroSize
        // Keep natural Indic proportions and OpenType shaping intact for Bengali & Devanagari
        textScaleX = if (heroHasIndic) 1.0f else 0.72f
        letterSpacing = if (heroHasIndic) 0f else max(0.04f, typo.highlightLetterSpacingEm)
        isFakeBoldText = typo.highlightWeight.fauxBold
        textAlign = Paint.Align.CENTER
    }
    val measuredHeroW = heroPaint.measureText(outlinedText)
    if (measuredHeroW > maxHeroWidth && measuredHeroW > 0f) {
        heroSize *= (maxHeroWidth / measuredHeroW)
        heroPaint.textSize = heroSize
    }

    // Flowing cursive overlay script ("Lateee"); preserve user's Indic primary font when rendering Bengali/Hindi
    val scriptFont = when {
        scriptHasIndic -> typo.primaryFont
        typo.primaryFont == LyricFont.GREAT_VIBES || typo.primaryFont == LyricFont.DANCING_SCRIPT -> typo.primaryFont
        else -> LyricFont.GREAT_VIBES
    }
    val scriptPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = resolveStyledTypefaceWithFallback(
            base = fontResolver(scriptFont),
            customPath = typo.customPrimaryFontPath,
            weight = typo.primaryFontWeight,
            italic = typo.primaryItalic
        )
        textSize = heroSize * 0.44f
        color = palette.textArgb
        textAlign = Paint.Align.CENTER
    }

    val heroBaselineY = h * 0.5f - (heroPaint.ascent() + heroPaint.descent()) * 0.5f +
        typo.highlightOffsetYPercent * heroSize
    val scriptBaselineY = h * 0.5f - (scriptPaint.ascent() + scriptPaint.descent()) * 0.42f +
        typo.primaryOffsetYPercent * h

    fun renderComposition(alphaMultiplier: Float) {
        val heroAppear = easeOutCubic((progress / 0.28f).coerceIn(0f, 1f)) * alphaMultiplier
        val scriptAppear = easeOutCubic(((progress - 0.18f) / 0.30f).coerceIn(0f, 1f)) * alphaMultiplier

        // 1. Hollow/translucent tinted fill for monumental display word
        val fillAlpha = (typo.highlightFillAlpha.coerceIn(0f, 1f) * heroAppear)
        if (fillAlpha > 0.005f) {
            val fillP = Paint(heroPaint).apply {
                style = Paint.Style.FILL
                color = adjustAlpha(palette.accentArgb, fillAlpha)
                if (typo.highlightGlowEnabled && typo.highlightGlowIntensity > 0.01f) {
                    setShadowLayer(
                        max(3f, heroSize * 0.18f * typo.highlightGlowIntensity),
                        0f,
                        0f,
                        adjustAlpha(typo.highlightGlowColorArgb, heroAppear * typo.highlightGlowIntensity)
                    )
                } else if (palette.bgAccentColorArgb != null) {
                    setShadowLayer(
                        max(3f, heroSize * 0.14f),
                        0f,
                        0f,
                        adjustAlpha(palette.bgAccentColorArgb, heroAppear * 0.42f)
                    )
                }
            }
            canvas.drawText(outlinedText, w * 0.5f, heroBaselineY, fillP)
        }

        // 2. Crisp bold outline stroke around monumental display word
        val strokePx = max(2f, heroSize * max(typo.highlightStrokeWidthPercent, 0.022f))
        val heroStrokeColor = if (typo.highlightUseCustomStrokeColor) typo.highlightStrokeColorArgb else palette.accentArgb
        val strokeP = Paint(heroPaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = adjustAlpha(heroStrokeColor, 0.72f * heroAppear)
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

                val wordPaint = defaultBufferForThread().scratchPaintA
                wordPaint.set(basePaint)
                wordPaint.color = tintedColor

                drawStyledWord(
                    canvas = canvas,
                    text = mw.word.text,
                    x = cursorX,
                    y = baselineY,
                    basePaint = wordPaint,
                    isHighlighted = mw.word.isHighlighted,
                    alphaMultiplier = wordAlpha,
                    fontSizePx = fontSizePx,
                    projectState = projectState,
                    bgAccentColorArgb = palette.bgAccentColorArgb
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
    for (i in SMEAR_OFFSETS.indices) {
        val passAlpha = SMEAR_WEIGHTS[i] * masterFade * (1f - 0.25f * ease)
        if (passAlpha <= 0.008f) continue
        canvas.save()
        canvas.translate(SMEAR_OFFSETS[i] * maxSpread, 0f)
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

internal fun drawStyledWord(
    canvas: Canvas,
    text: String,
    x: Float,
    y: Float,
    basePaint: Paint,
    isHighlighted: Boolean,
    alphaMultiplier: Float,
    fontSizePx: Float,
    projectState: LyricProjectState,
    bgAccentColorArgb: Int? = null
) {
    val clampedAlpha = alphaMultiplier.coerceIn(0f, 1f)
    if (clampedAlpha <= 0.005f) return

    val typo = projectState.typography
    val isOutlinedHighlight = isHighlighted && typo.highlightMode == HighlightRenderMode.OUTLINED_DISPLAY
    val isAsteriskHighlight = isHighlighted && typo.highlightMode == HighlightRenderMode.ASTERISK_DECORATIVE

    // Optional glow (independent for highlight vs primary; highlighted words subtly adopt bg slot accent when enabled)
    val glowActive = if (isHighlighted) {
        typo.highlightGlowEnabled || bgAccentColorArgb != null
    } else typo.primaryGlowEnabled
    val glowIntensity = if (isHighlighted) {
        if (typo.highlightGlowEnabled) typo.highlightGlowIntensity else 0.38f
    } else typo.primaryGlowIntensity
    val glowColorArgb = if (isHighlighted) {
        if (typo.highlightGlowEnabled) typo.highlightGlowColorArgb else (bgAccentColorArgb ?: typo.highlightGlowColorArgb)
    } else typo.primaryGlowColorArgb

    // Optional shadow (independent for highlight vs primary)
    val shadowActive = if (isHighlighted && typo.highlightShadowEnabled) true else typo.shadowEnabled
    val shadowIntensity = if (isHighlighted && typo.highlightShadowEnabled) typo.highlightShadowIntensity else typo.shadowIntensity
    val shadowColorArgb = if (isHighlighted && typo.highlightShadowEnabled) typo.highlightShadowColorArgb else typo.shadowColorArgb

    if (glowActive && glowIntensity > 0.01f) {
        val glowRadius = max(3f, fontSizePx * 0.24f * glowIntensity)
        basePaint.setShadowLayer(
            glowRadius,
            0f,
            0f,
            adjustAlpha(glowColorArgb, clampedAlpha * glowIntensity)
        )
    } else if (shadowActive && shadowIntensity > 0.01f) {
        val shadowRadius = max(1f, fontSizePx * 0.14f * shadowIntensity)
        val shadowDy = fontSizePx * 0.055f * shadowIntensity
        val shadowAlpha = (Color.alpha(shadowColorArgb) * clampedAlpha * shadowIntensity)
            .toInt().coerceIn(0, 255)
        val shadowColor = Color.argb(
            shadowAlpha,
            Color.red(shadowColorArgb),
            Color.green(shadowColorArgb),
            Color.blue(shadowColorArgb)
        )
        basePaint.setShadowLayer(shadowRadius, 0f, shadowDy, shadowColor)
    } else {
        basePaint.clearShadowLayer()
    }

    val scratch = defaultBufferForThread().scratchPaintB
    if (isOutlinedHighlight) {
        // Outlined Display highlight style: translucent fill + bold customizable outline stroke
        val fillAlphaFactor = typo.highlightFillAlpha.coerceIn(0f, 1f) * clampedAlpha
        if (fillAlphaFactor > 0.005f) {
            scratch.set(basePaint)
            scratch.style = Paint.Style.FILL
            scratch.color = adjustAlpha(basePaint.color, fillAlphaFactor)
            canvas.drawText(text, x, y, scratch)
        }
        val strokePct = max(typo.highlightStrokeWidthPercent, 0.018f)
        val strokeColor = if (typo.highlightUseCustomStrokeColor) typo.highlightStrokeColorArgb else basePaint.color
        scratch.set(basePaint)
        scratch.clearShadowLayer()
        scratch.style = Paint.Style.STROKE
        scratch.strokeWidth = max(1.5f, basePaint.textSize * strokePct * 1.4f)
        scratch.strokeJoin = Paint.Join.ROUND
        scratch.strokeCap = Paint.Cap.ROUND
        scratch.color = adjustAlpha(strokeColor, clampedAlpha)
        canvas.drawText(text, x, y, scratch)
        return
    }

    // Optional outline stroke beneath crisp fill (supports independent highlight stroke color & width)
    val effectiveStrokePct = if (isHighlighted && (isAsteriskHighlight || typo.highlightUseCustomStrokeColor)) {
        max(typo.strokeWidthPercent, typo.highlightStrokeWidthPercent * 0.7f)
    } else {
        typo.strokeWidthPercent
    }
    val effectiveStrokeColor = when {
        isHighlighted && typo.highlightUseCustomStrokeColor -> typo.highlightStrokeColorArgb
        isHighlighted && bgAccentColorArgb != null -> bgAccentColorArgb
        else -> typo.strokeColorArgb
    }

    if (effectiveStrokePct > 0.001f) {
        scratch.set(basePaint)
        scratch.style = Paint.Style.STROKE
        scratch.strokeWidth = max(1f, fontSizePx * effectiveStrokePct * 2f)
        scratch.strokeJoin = Paint.Join.ROUND
        scratch.strokeCap = Paint.Cap.ROUND
        scratch.color = adjustAlpha(effectiveStrokeColor, clampedAlpha)
        canvas.drawText(text, x, y, scratch)
        if (!glowActive) {
            basePaint.clearShadowLayer()
        }
    }

    val fillAlpha = (Color.alpha(basePaint.color) * clampedAlpha).toInt().coerceIn(0, 255)
    scratch.set(basePaint)
    scratch.style = Paint.Style.FILL
    scratch.alpha = fillAlpha
    canvas.drawText(text, x, y, scratch)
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
    projectState: LyricProjectState,
    bgAccentColorArgb: Int? = null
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
                    projectState = projectState,
                    bgAccentColorArgb = bgAccentColorArgb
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
    projectState: LyricProjectState,
    bgAccentColorArgb: Int? = null
) {
    val wipePhase = (progress / 0.44f).coerceIn(0f, 1f)
    val easedWipe = easeOutQuart(wipePhase)
    val velocity = if (wipePhase < 1f) (1f - wipePhase).pow(2.2f) else 0f
    val blurOffsetMax = fontSizePx * 0.55f * velocity

    val maxLineWidth = lines.maxOfOrNull { it.totalWidth } ?: (w * 0.6f)
    val leftEdge = (w - maxLineWidth) * 0.5f - fontSizePx * 0.4f
    val rightEdge = (w + maxLineWidth) * 0.5f + fontSizePx * 0.4f
    val clipRight = leftEdge + (rightEdge - leftEdge) * easedWipe

    val clipRect = defaultBufferForThread().tmpRect
    clipRect.set(0f, 0f, clipRight, h)
    if (velocity > 0.03f) {
        for (g in WIPE_GHOST_OFFSETS.indices) {
            canvas.save()
            canvas.clipRect(clipRect)
            val dx = WIPE_GHOST_OFFSETS[g] * blurOffsetMax
            drawAllLinesStatic(
                canvas = canvas,
                w = w,
                lines = lines,
                startTopY = startTopY,
                lineHeight = lineHeight,
                baselineOffset = baselineOffset,
                dx = dx,
                dy = 0f,
                alpha = WIPE_GHOST_ALPHAS[g] * velocity * exitAlpha,
                primaryPaint = primaryPaint,
                highlightPaint = highlightPaint,
                fontSizePx = fontSizePx,
                projectState = projectState,
                bgAccentColorArgb = bgAccentColorArgb
            )
            canvas.restore()
        }
    }

    canvas.save()
    canvas.clipRect(clipRect)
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
        projectState = projectState,
        bgAccentColorArgb = bgAccentColorArgb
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
    projectState: LyricProjectState,
    bgAccentColorArgb: Int? = null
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
                projectState = projectState,
                bgAccentColorArgb = bgAccentColorArgb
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
    projectState: LyricProjectState,
    bgAccentColorArgb: Int? = null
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
                projectState = projectState,
                bgAccentColorArgb = bgAccentColorArgb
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
    projectState: LyricProjectState,
    bgAccentColorArgb: Int? = null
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
                projectState = projectState,
                bgAccentColorArgb = bgAccentColorArgb
            )
            cursorX += mw.width + mw.spaceAfterWidth
        }
    }
}

internal fun easeOutCubic(t: Float): Float {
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

internal fun adjustAlpha(colorArgb: Int, factor: Float): Int {
    val newAlpha = (Color.alpha(colorArgb) * factor.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
    return Color.argb(newAlpha, Color.red(colorArgb), Color.green(colorArgb), Color.blue(colorArgb))
}
