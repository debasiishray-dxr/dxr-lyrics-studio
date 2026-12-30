package com.example.model

import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

enum class ParticleCategory(val displayName: String) {
    ATMOSPHERIC("Atmospheric"),
    NATURE("Nature"),
    ENERGY("Energy"),
    MUSIC_RHYTHM("Music & Rhythm"),
    CINEMATIC("Cinematic")
}

enum class ParticleEffectType(
    val displayName: String,
    val category: ParticleCategory,
    val description: String,
    val defaultColorArgb: Int,
    val defaultAccentArgb: Int,
    val defaultCount: Int,
    val defaultSize: Float,
    val defaultSpeed: Float,
    val defaultDirection: EffectDirection,
    val defaultSpread: Float,
    val defaultGlow: Float,
    val isMusicReactiveByDefault: Boolean = false
) {
    // Atmospheric (5)
    FLOATING_DUST("Floating Dust", ParticleCategory.ATMOSPHERIC, "Soft drifting dust motes caught in light", 0xFFF5EFE6.toInt(), 0xFFD4AF37.toInt(), 60, 0.8f, 0.55f, EffectDirection.UP, 1f, 0.35f),
    SOFT_BOKEH("Soft Bokeh", ParticleCategory.ATMOSPHERIC, "Large translucent out-of-focus bokeh circles", 0xFFFFE6C2.toInt(), 0xFFFF9EBB.toInt(), 22, 1.85f, 0.4f, EffectDirection.OMNIDIRECTIONAL, 1f, 0.65f),
    AMBIENT_GLOW("Ambient Glow", ParticleCategory.ATMOSPHERIC, "Breathing luminous color clouds across the scene", 0xFF8B5CF6.toInt(), 0xFFEC4899.toInt(), 8, 2.2f, 0.35f, EffectDirection.SWIRL, 0.9f, 0.9f),
    LIGHT_LEAKS("Light Leaks", ParticleCategory.ATMOSPHERIC, "Warm cinematic edge light leak sweeps", 0xFFFF8C42.toInt(), 0xFFFFD166.toInt(), 6, 2.1f, 0.45f, EffectDirection.RIGHT, 0.8f, 0.85f),
    FLOATING_ORBS("Floating Orbs", ParticleCategory.ATMOSPHERIC, "Slow glowing energy orbs with bright cores", 0xFF67E8F9.toInt(), 0xFFA78BFA.toInt(), 18, 1.45f, 0.5f, EffectDirection.UP, 0.95f, 0.85f),

    // Nature (5)
    RAIN("Rain", ParticleCategory.NATURE, "Slanted crisp rainfall streaks with depth layers", 0xFFD6ECFF.toInt(), 0xFF7CC4FA.toInt(), 95, 0.95f, 2.1f, EffectDirection.DOWN, 1f, 0.25f),
    SNOWFALL("Snowfall", ParticleCategory.NATURE, "Gentle layered snowflakes swaying downward", 0xFFFFFFFF.toInt(), 0xFFDBEAFE.toInt(), 75, 1.0f, 0.7f, EffectDirection.DOWN, 1f, 0.3f),
    FALLING_LEAVES("Falling Leaves", ParticleCategory.NATURE, "Tumbling autumn leaves drifting on wind", 0xFFE07A3A.toInt(), 0xFFF2C14E.toInt(), 28, 1.35f, 0.8f, EffectDirection.DOWN, 1f, 0.15f),
    FIREFLIES("Fireflies", ParticleCategory.NATURE, "Pulsing golden fireflies wandering organically", 0xFFFFE066.toInt(), 0xFF9EF01A.toInt(), 30, 0.9f, 0.65f, EffectDirection.SWIRL, 0.95f, 0.95f),
    PETALS("Petals", ParticleCategory.NATURE, "Floating blush flower petals with curved sway", 0xFFFFB7C5.toInt(), 0xFFFF758F.toInt(), 34, 1.25f, 0.75f, EffectDirection.DOWN, 1f, 0.2f),

    // Energy (5)
    SPARKS("Sparks", ParticleCategory.ENERGY, "High-velocity incandescent ember sparks", 0xFFFFB703.toInt(), 0xFFFF5400.toInt(), 70, 0.85f, 1.8f, EffectDirection.UP, 0.85f, 0.85f),
    ELECTRIC_PARTICLES("Electric Particles", ParticleCategory.ENERGY, "Crackling charged nodes and micro-arc filaments", 0xFF00F0FF.toInt(), 0xFF7B61FF.toInt(), 42, 0.95f, 1.5f, EffectDirection.OMNIDIRECTIONAL, 0.95f, 0.95f),
    ENERGY_BURST("Energy Burst", ParticleCategory.ENERGY, "Periodic radial shockwave & particle flare bursts", 0xFFFF6B6B.toInt(), 0xFFFFE66D.toInt(), 56, 1.05f, 1.6f, EffectDirection.RADIAL_OUT, 0.85f, 0.9f),
    GLOWING_TRAILS("Glowing Trails", ParticleCategory.ENERGY, "Curved luminous comet streaks gliding in ribbons", 0xFF38BDF8.toInt(), 0xFFF472B6.toInt(), 18, 1.2f, 1.35f, EffectDirection.RIGHT, 0.9f, 0.95f),
    MAGIC_DUST("Magic Dust", ParticleCategory.ENERGY, "Twinkling four-point star sparkles and shimmer", 0xFFFDE68A.toInt(), 0xFFE879F9.toInt(), 54, 1.05f, 0.8f, EffectDirection.SWIRL, 0.95f, 0.9f),

    // Music & Rhythm (5)
    AUDIO_REACTIVE_PARTICLES("Audio-Reactive Particles", ParticleCategory.MUSIC_RHYTHM, "Particles that accelerate and brighten with track energy", 0xFF00E5FF.toInt(), 0xFFFF3CAC.toInt(), 64, 1.05f, 1.15f, EffectDirection.RADIAL_OUT, 0.95f, 0.85f, true),
    BEAT_PULSE("Beat Pulse", ParticleCategory.MUSIC_RHYTHM, "Expanding luminous rings synced to detected or BPM beats", 0xFFFF2E63.toInt(), 0xFFFFB703.toInt(), 10, 1.35f, 1.1f, EffectDirection.RADIAL_OUT, 0.8f, 0.9f, true),
    RHYTHM_WAVES("Rhythm Waves", ParticleCategory.MUSIC_RHYTHM, "Undulating waveform ribbons reacting to track rhythm", 0xFF08D9D6.toInt(), 0xFF8B5CF6.toInt(), 14, 1.1f, 1.2f, EffectDirection.RIGHT, 0.9f, 0.8f, true),
    SPECTRUM_PARTICLES("Spectrum Particles", ParticleCategory.MUSIC_RHYTHM, "Vertical frequency-band columns of glowing particles", 0xFF38BDF8.toInt(), 0xFFF43F5E.toInt(), 48, 1.0f, 1.0f, EffectDirection.UP, 0.9f, 0.75f, true),
    BASS_IMPACT("Bass Impact", ParticleCategory.MUSIC_RHYTHM, "Low-end shock rings & heavy outward ember burst on kicks", 0xFFFF4D6D.toInt(), 0xFFFFD166.toInt(), 42, 1.25f, 1.5f, EffectDirection.RADIAL_OUT, 0.85f, 0.95f, true),

    // Cinematic (5)
    SMOKE("Smoke", ParticleCategory.CINEMATIC, "Soft rising billowing smoke puffs across edges", 0xFFD1D5DB.toInt(), 0xFF6B7280.toInt(), 20, 2.1f, 0.45f, EffectDirection.UP, 1f, 0.2f),
    FOG("Fog", ParticleCategory.CINEMATIC, "Drifting atmospheric low-lying mist layers", 0xFFE5E7EB.toInt(), 0xFF94A3B8.toInt(), 14, 2.35f, 0.35f, EffectDirection.RIGHT, 1f, 0.15f),
    STARFIELD("Starfield", ParticleCategory.CINEMATIC, "Twinkling deep-space stars with gentle parallax drift", 0xFFFFFFFF.toInt(), 0xFF93C5FD.toInt(), 90, 0.8f, 0.65f, EffectDirection.RADIAL_OUT, 1f, 0.7f),
    LIGHT_RAYS("Light Rays", ParticleCategory.CINEMATIC, "Diagonal volumetric god-ray beams sweeping softly", 0xFFFFF3C4.toInt(), 0xFFF59E0B.toInt(), 8, 1.8f, 0.4f, EffectDirection.DOWN, 0.9f, 0.85f),
    CINEMATIC_EMBERS("Cinematic Embers", ParticleCategory.CINEMATIC, "Warm drifting film embers with trailing glow", 0xFFFF6D00.toInt(), 0xFFFFD60A.toInt(), 48, 1.0f, 1.0f, EffectDirection.UP, 0.95f, 0.9f)
}

enum class VisualEffectType(
    val displayName: String,
    val description: String,
    val defaultIntensity: Float,
    val defaultColorArgb: Int,
    val defaultAccentArgb: Int,
    val defaultGlow: Float,
    val defaultSpeed: Float = 1.0f,
    val defaultDirection: EffectDirection = EffectDirection.RIGHT,
    val supportsPixelDistortion: Boolean = false
) {
    FILM_GRAIN("Film Grain", "Organic 35mm monochrome grain texture", 0.38f, 0xFFFFFFFF.toInt(), 0xFF9CA3AF.toInt(), 0f, 1.0f, EffectDirection.OMNIDIRECTIONAL, false),
    VIGNETTE("Vignette", "Smooth radial darkened border framing", 0.55f, 0xFF000000.toInt(), 0xFF1F1624.toInt(), 0f, 0.3f, EffectDirection.RADIAL_IN, false),
    CHROMATIC_ABERRATION("Chromatic Aberration", "Optical red/cyan edge channel separation", 0.45f, 0xFFFF2E63.toInt(), 0xFF00E5FF.toInt(), 0.25f, 1.0f, EffectDirection.RIGHT, true),
    RGB_SPLIT("RGB Split", "Bold tri-channel red/green/blue horizontal split", 0.50f, 0xFFFF0040.toInt(), 0xFF00F0FF.toInt(), 0.35f, 1.25f, EffectDirection.RIGHT, true),
    MOTION_BLUR("Motion Blur", "Directional multi-tap velocity ghost smear", 0.45f, 0xFFFFFFFF.toInt(), 0xFF93C5FD.toInt(), 0.1f, 1.2f, EffectDirection.RIGHT, true),
    GLOW("Glow", "Soft ambient colored luminous halo pass", 0.50f, 0xFFE879F9.toInt(), 0xFF38BDF8.toInt(), 0.85f, 0.6f, EffectDirection.OMNIDIRECTIONAL, true),
    BLOOM("Bloom", "Downsampled highlight bloom radiance overlay", 0.52f, 0xFFFFF3C4.toInt(), 0xFFFF9F1C.toInt(), 0.9f, 0.5f, EffectDirection.OMNIDIRECTIONAL, true),
    LENS_FLARE("Lens Flare", "Anamorphic flare star & soft bokeh ghost reflections", 0.55f, 0xFFFFE6A7.toInt(), 0xFF60A5FA.toInt(), 0.9f, 0.7f, EffectDirection.RIGHT, false),
    RADIAL_BLUR("Radial Blur", "Centered zoom-burst echo radiating outward", 0.45f, 0xFFFFFFFF.toInt(), 0xFFD8B4FE.toInt(), 0.2f, 1.0f, EffectDirection.RADIAL_OUT, true),
    LIGHT_STREAKS("Light Streaks", "Diagonal sweeping cinematic lens light ribbons", 0.50f, 0xFFBAE6FD.toInt(), 0xFFF9A8D4.toInt(), 0.8f, 0.85f, EffectDirection.RIGHT, false),
    SCANLINES("Scanlines", "Retro CRT horizontal scanline bars with roll wave", 0.42f, 0xFF000000.toInt(), 0xFF00F0FF.toInt(), 0.15f, 0.9f, EffectDirection.DOWN, false),
    RETRO_VHS("Retro VHS", "Tape tracking noise, warm bleed & scanline wobble", 0.55f, 0xFFFF6B6B.toInt(), 0xFF4ECDC4.toInt(), 0.25f, 1.0f, EffectDirection.RIGHT, true),
    GLITCH_DISTORTION("Glitch Distortion", "Sliced digital displacement & RGB bar flashes", 0.55f, 0xFF00F0FF.toInt(), 0xFFFF006E.toInt(), 0.4f, 1.35f, EffectDirection.RIGHT, true)
}

enum class EffectDirection(val displayName: String) {
    UP("Up"),
    DOWN("Down"),
    LEFT("Left"),
    RIGHT("Right"),
    RADIAL_OUT("Outward"),
    RADIAL_IN("Inward"),
    SWIRL("Swirl"),
    OMNIDIRECTIONAL("Free")
}

enum class EffectLayerScope(val displayName: String, val shortLabel: String) {
    BACKGROUND_ONLY("Background Only", "BG"),
    LYRICS_ONLY("Lyrics Only", "Lyrics"),
    FULL_FRAME("Full Frame", "Full")
}

enum class AudioReactivityBand(val displayName: String) {
    FULL("Full Mix"),
    BASS("Bass"),
    MID("Mid"),
    TREBLE("Treble")
}

enum class AudioSyncMode(val displayName: String) {
    AUTO_AUDIO("Auto Audio"),
    MANUAL_BPM("Manual BPM")
}

data class ParticleEffectInstance(
    val id: String = UUID.randomUUID().toString().take(8),
    val type: ParticleEffectType,
    val enabled: Boolean = true,
    val intensity: Float = 0.7f,
    val opacity: Float = 0.85f,
    val particleCount: Int = type.defaultCount,
    val density: Float = 1.0f,
    val sizeScale: Float = type.defaultSize,
    val speed: Float = type.defaultSpeed,
    val direction: EffectDirection = type.defaultDirection,
    val spread: Float = type.defaultSpread,
    val colorArgb: Int = type.defaultColorArgb,
    val accentColorArgb: Int = type.defaultAccentArgb,
    val glowStrength: Float = type.defaultGlow,
    val randomness: Float = 0.6f,
    val seed: Int = (type.ordinal + 1) * 1013,
    val useFullTimeline: Boolean = true,
    val startMs: Long = 0L,
    val durationMs: Long = 16000L,
    val layer: EffectLayerScope = EffectLayerScope.BACKGROUND_ONLY,
    val audioReactive: Boolean = type.isMusicReactiveByDefault,
    val audioSensitivity: Float = 0.85f,
    val audioBand: AudioReactivityBand = if (type == ParticleEffectType.BASS_IMPACT) AudioReactivityBand.BASS else AudioReactivityBand.FULL
) {
    val endMs: Long get() = startMs + durationMs.coerceAtLeast(100L)

    fun isActiveAt(timestampMs: Long): Boolean {
        if (!enabled) return false
        return if (useFullTimeline) true else timestampMs in startMs..endMs
    }

    fun localElapsedMs(timestampMs: Long): Long {
        return if (useFullTimeline) timestampMs else (timestampMs - startMs).coerceAtLeast(0L)
    }
}

data class VisualEffectInstance(
    val id: String = UUID.randomUUID().toString().take(8),
    val type: VisualEffectType,
    val enabled: Boolean = true,
    val intensity: Float = type.defaultIntensity,
    val opacity: Float = 0.85f,
    val speed: Float = type.defaultSpeed,
    val direction: EffectDirection = type.defaultDirection,
    val spread: Float = 0.7f,
    val colorArgb: Int = type.defaultColorArgb,
    val accentColorArgb: Int = type.defaultAccentArgb,
    val glowStrength: Float = type.defaultGlow,
    val randomness: Float = 0.5f,
    val seed: Int = (type.ordinal + 1) * 2027,
    val useFullTimeline: Boolean = true,
    val startMs: Long = 0L,
    val durationMs: Long = 16000L,
    val layer: EffectLayerScope = EffectLayerScope.FULL_FRAME,
    val audioReactive: Boolean = false,
    val audioSensitivity: Float = 0.75f,
    val audioBand: AudioReactivityBand = AudioReactivityBand.BASS
) {
    val endMs: Long get() = startMs + durationMs.coerceAtLeast(100L)

    fun isActiveAt(timestampMs: Long): Boolean {
        if (!enabled) return false
        return if (useFullTimeline) true else timestampMs in startMs..endMs
    }

    fun localElapsedMs(timestampMs: Long): Long {
        return if (useFullTimeline) timestampMs else (timestampMs - startMs).coerceAtLeast(0L)
    }
}

data class AudioReactiveSettings(
    val syncMode: AudioSyncMode = AudioSyncMode.AUTO_AUDIO,
    val manualBpm: Float = 120f,
    val manualBeatOffsetMs: Long = 0L,
    val manualPulseTimestampMs: Long = -10_000L,
    val globalSensitivity: Float = 1.0f
)

data class ProjectEffectsState(
    val particleEffects: List<ParticleEffectInstance> = emptyList(),
    val visualEffects: List<VisualEffectInstance> = emptyList(),
    val audioReactive: AudioReactiveSettings = AudioReactiveSettings()
) {
    val hasActiveEffects: Boolean
        get() = particleEffects.any { it.enabled } || visualEffects.any { it.enabled }

    fun activeParticlesAt(timestampMs: Long, layer: EffectLayerScope): List<ParticleEffectInstance> {
        return particleEffects.filter { it.layer == layer && it.isActiveAt(timestampMs) }
    }

    fun activeVisualEffectsAt(timestampMs: Long, layer: EffectLayerScope): List<VisualEffectInstance> {
        return visualEffects.filter { it.layer == layer && it.isActiveAt(timestampMs) }
    }

    fun hasLyricsOnlyEffectsAt(timestampMs: Long): Boolean {
        return particleEffects.any { it.layer == EffectLayerScope.LYRICS_ONLY && it.isActiveAt(timestampMs) } ||
            visualEffects.any { it.layer == EffectLayerScope.LYRICS_ONLY && it.isActiveAt(timestampMs) }
    }
}

/**
 * Deterministic audio-reactivity snapshot at a specific timeline timestamp.
 * Explicitly reports [isRealAudio] so UI and rendering never falsely claim audio sync.
 */
data class AudioFrameMetrics(
    val level: Float,
    val bass: Float,
    val mid: Float,
    val treble: Float,
    val beatPulse: Float,
    val isRealAudio: Boolean,
    val spectrum: FloatArray
) {
    fun valueForBand(band: AudioReactivityBand): Float = when (band) {
        AudioReactivityBand.FULL -> level
        AudioReactivityBand.BASS -> bass
        AudioReactivityBand.MID -> mid
        AudioReactivityBand.TREBLE -> treble
    }
}

private fun sampleInterpolatedCurve(curve: List<Float>, normPos: Float): Float {
    if (curve.isEmpty()) return 0f
    if (curve.size == 1) return curve[0].coerceIn(0f, 1f)
    val scaled = normPos.coerceIn(0f, 1f) * (curve.size - 1)
    val lo = scaled.toInt().coerceIn(0, curve.size - 1)
    val hi = (lo + 1).coerceIn(0, curve.size - 1)
    val frac = scaled - lo
    return (curve[lo] * (1f - frac) + curve[hi] * frac).coerceIn(0f, 1f)
}

fun resolveAudioFrameMetrics(
    timestampMs: Long,
    project: LyricProjectState,
    outSpectrum: FloatArray? = null
): AudioFrameMetrics {
    val audio = project.audio
    val settings = project.effects.audioReactive
    val sens = settings.globalSensitivity.coerceIn(0.2f, 2.0f)
    val useRealAudio = settings.syncMode == AudioSyncMode.AUTO_AUDIO && audio.hasRealAudioAnalysis
    val spectrum = if (outSpectrum != null && outSpectrum.size >= 16) outSpectrum else FloatArray(16)

    if (useRealAudio) {
        val duration = project.totalDurationMs.coerceAtLeast(1000L).toFloat()
        val norm = (timestampMs.toFloat() / duration).coerceIn(0f, 1f)
        val rawLevel = sampleInterpolatedCurve(audio.waveformPeaks, norm)
        val rawBass = if (audio.bassPeaks.isNotEmpty()) sampleInterpolatedCurve(audio.bassPeaks, norm) else rawLevel
        val rawMid = if (audio.midPeaks.isNotEmpty()) sampleInterpolatedCurve(audio.midPeaks, norm) else rawLevel * 0.85f
        val rawTreble = if (audio.treblePeaks.isNotEmpty()) sampleInterpolatedCurve(audio.treblePeaks, norm) else rawLevel * 0.7f

        var beatPulse = 0f
        val beats = audio.beatTimesMs
        if (beats.isNotEmpty()) {
            for (bt in beats) {
                val delta = timestampMs - bt
                if (delta in 0L..260L) {
                    val decay = exp(-delta / 78.0).toFloat()
                    if (decay > beatPulse) beatPulse = decay
                }
            }
        } else {
            // Fallback onset accent directly from real bass envelope delta
            val prevNorm = ((timestampMs - 90L).coerceAtLeast(0L).toFloat() / duration).coerceIn(0f, 1f)
            val prevBass = if (audio.bassPeaks.isNotEmpty()) sampleInterpolatedCurve(audio.bassPeaks, prevNorm) else sampleInterpolatedCurve(audio.waveformPeaks, prevNorm)
            beatPulse = ((rawBass - prevBass) * 3.2f).coerceIn(0f, 1f)
        }

        // Manual tap overlay adds on top if recently tapped
        val tapDelta = timestampMs - settings.manualPulseTimestampMs
        if (tapDelta in 0L..320L) {
            beatPulse = max(beatPulse, exp(-tapDelta / 85.0).toFloat())
        }

        // Synthesize 16 deterministic frequency bins smoothly from real bass/mid/treble envelopes
        val tSec = timestampMs / 1000f
        for (i in 0 until 16) {
            val f = i / 15f
            val baseEnv = when {
                f < 0.35f -> rawBass * (1f - f * 0.25f) + rawMid * (f * 0.25f)
                f < 0.70f -> rawMid * 0.85f + rawBass * 0.1f + rawTreble * 0.15f
                else -> rawTreble * 0.9f + rawMid * 0.15f
            }
            val ripple = 0.82f + 0.18f * abs(sin(tSec * (3.5f + i * 0.45f) + i * 0.7f)).toFloat()
            spectrum[i] = (baseEnv * ripple * sens).coerceIn(0.05f, 1f)
        }

        return AudioFrameMetrics(
            level = (rawLevel * sens).coerceIn(0f, 1f),
            bass = (rawBass * sens).coerceIn(0f, 1f),
            mid = (rawMid * sens).coerceIn(0f, 1f),
            treble = (rawTreble * sens).coerceIn(0f, 1f),
            beatPulse = (beatPulse * sens).coerceIn(0f, 1f),
            isRealAudio = true,
            spectrum = spectrum
        )
    }

    // Clearly labeled Manual BPM fallback (NOT pretending to read audio)
    val bpm = settings.manualBpm.coerceIn(40f, 220f)
    val beatPeriodMs = 60_000f / bpm
    val phaseMs = ((timestampMs - settings.manualBeatOffsetMs) % beatPeriodMs + beatPeriodMs) % beatPeriodMs
    var beatPulse = exp(-phaseMs / (beatPeriodMs * 0.20f).coerceAtLeast(45f)).toFloat()
    val tapDelta = timestampMs - settings.manualPulseTimestampMs
    if (tapDelta in 0L..320L) {
        beatPulse = max(beatPulse, exp(-tapDelta / 85.0).toFloat())
    }

    val phaseRad = (phaseMs / beatPeriodMs) * (2.0 * PI).toFloat()
    val bass = (0.35f + 0.65f * beatPulse).coerceIn(0f, 1f)
    val mid = (0.30f + 0.45f * (0.5f + 0.5f * sin(phaseRad * 0.5f)).toFloat()).coerceIn(0f, 1f)
    val treble = (0.25f + 0.40f * abs(sin(phaseRad))).toFloat().coerceIn(0f, 1f)
    val level = (0.45f * bass + 0.35f * mid + 0.20f * treble).coerceIn(0f, 1f)

    for (i in 0 until 16) {
        val f = i / 15f
        val env = bass * (1f - f) + treble * f
        val wave = 0.72f + 0.28f * abs(sin(phaseRad * 0.5f + i * 0.55f)).toFloat()
        spectrum[i] = (env * wave * sens).coerceIn(0.08f, 1f)
    }

    return AudioFrameMetrics(
        level = (level * sens).coerceIn(0f, 1f),
        bass = (bass * sens).coerceIn(0f, 1f),
        mid = (mid * sens).coerceIn(0f, 1f),
        treble = (treble * sens).coerceIn(0f, 1f),
        beatPulse = (beatPulse * sens).coerceIn(0f, 1f),
        isRealAudio = false,
        spectrum = spectrum
    )
}

fun createDefaultParticleEffect(
    type: ParticleEffectType,
    totalDurationMs: Long = 16000L
): ParticleEffectInstance = ParticleEffectInstance(
    type = type,
    enabled = true,
    durationMs = totalDurationMs.coerceAtLeast(1000L),
    useFullTimeline = true
)

fun createDefaultVisualEffect(
    type: VisualEffectType,
    totalDurationMs: Long = 16000L
): VisualEffectInstance = VisualEffectInstance(
    type = type,
    enabled = true,
    durationMs = totalDurationMs.coerceAtLeast(1000L),
    useFullTimeline = true
)
