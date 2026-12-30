package com.example.model

enum class TextWeightOption(
    val displayName: String,
    val shortLabel: String,
    val weightValue: Int,
    val fauxBold: Boolean
) {
    LIGHT("Light", "300", 300, false),
    REGULAR("Regular", "400", 400, false),
    MEDIUM("Medium", "500", 500, false),
    SEMIBOLD("SemiBold", "600", 600, true),
    BOLD("Bold", "700", 700, true),
    BLACK("Black", "900", 900, true)
}

enum class LyricTextAlign(val displayName: String, val shortLabel: String) {
    LEFT("Left", "L"),
    CENTER("Center", "C"),
    RIGHT("Right", "R")
}

data class ImportedFontRecord(
    val id: String,
    val displayName: String,
    val filePath: String
)

enum class AsteriskSymbolStyle(val displayName: String) {
    CLASSIC_STAR("6-Ray Star"),
    SPARKLE_4("4-Pt Sparkle"),
    BURST_8("8-Ray Burst"),
    GLYPH("Glyph *")
}

enum class AsteriskPlacement(val displayName: String) {
    FLANKING("Flanking"),
    TOP_RIGHT("Top-Right"),
    TOP_LEFT("Top-Left"),
    ABOVE("Above"),
    ORBIT("Orbit")
}

enum class AsteriskAnimationStyle(val displayName: String) {
    STATIC("Static"),
    SPIN("Spin"),
    PULSE("Pulse"),
    SPIN_PULSE("Spin + Pulse"),
    ORBIT_FLOAT("Orbit Float")
}

data class AsteriskHighlightConfig(
    val symbolStyle: AsteriskSymbolStyle = AsteriskSymbolStyle.CLASSIC_STAR,
    val placement: AsteriskPlacement = AsteriskPlacement.FLANKING,
    val sizeScale: Float = 0.54f,
    val useCustomColor: Boolean = false,
    val colorArgb: Int = 0xFFD4AF37.toInt(),
    val animationStyle: AsteriskAnimationStyle = AsteriskAnimationStyle.SPIN_PULSE,
    val glowEnabled: Boolean = true,
    val outlineEnabled: Boolean = false,
    val shadowEnabled: Boolean = false
)

enum class KineticScope(val displayName: String) {
    LINE("Line"),
    WORD("Word"),
    CHARACTER("Char")
}

enum class MotionDirection(
    val displayName: String,
    val dx: Float,
    val dy: Float
) {
    UP("Up", 0f, 1f),
    DOWN("Down", 0f, -1f),
    LEFT("Left", 1f, 0f),
    RIGHT("Right", -1f, 0f),
    UP_LEFT("Up-Left", 0.72f, 0.72f),
    UP_RIGHT("Up-Right", -0.72f, 0.72f),
    DOWN_LEFT("Down-Left", 0.72f, -0.72f),
    DOWN_RIGHT("Down-Right", -0.72f, -0.72f)
}

enum class KineticEasing(val displayName: String) {
    LINEAR("Linear"),
    EASE_OUT_CUBIC("Smooth"),
    EASE_IN_OUT("Ease I/O"),
    EASE_OUT_BACK("Overshoot"),
    ELASTIC("Elastic"),
    BOUNCE("Bounce")
}

enum class EntranceAnimationStyle(val displayName: String) {
    NONE("None"),
    FADE_IN("Fade In"),
    SLIDE_IN("Slide In"),
    ZOOM_IN("Zoom In"),
    POP_BOUNCE("Pop Bounce"),
    ELASTIC("Elastic"),
    CHAR_REVEAL("Char Reveal"),
    WORD_REVEAL("Word Reveal"),
    TYPEWRITER("Typewriter"),
    ROTATE_IN("Rotate In"),
    BLUR_REVEAL("Blur Reveal"),
    GLITCH_IN("Glitch In"),
    // Phase 2.6 additive entrance implementations
    SPLIT_REVEAL("Split Reveal"),
    FLASH_IMPACT("Flash Impact")
}

enum class ContinuousAnimationStyle(val displayName: String) {
    NONE("None"),
    WAVE("Wave"),
    FLOATING("Floating"),
    PULSATING("Pulsating"),
    SHAKE("Shake"),
    SWING("Swing"),
    TRACKING_EXPANSION("Tracking"),
    CHAR_OSCILLATION("Char Osc"),
    SUBTLE_ROTATION("Subtle Spin"),
    // Phase 2.6 additive continuous implementations
    RIPPLE("Ripple"),
    CIRCULAR_MOTION("Circular"),
    BEAT_BOUNCE("Beat Bounce")
}

enum class ExitAnimationStyle(val displayName: String) {
    NONE("None"),
    FADE_OUT("Fade Out"),
    SLIDE_OUT("Slide Out"),
    ZOOM_OUT("Zoom Out"),
    BLUR_DISSOLVE("Blur Out"),
    GLITCH_EXIT("Glitch Exit"),
    CHAR_DISPERSION("Disperse"),
    WORD_DISAPPEAR("Word Fade")
}

data class KineticTextConfig(
    val enabled: Boolean = false,
    val scope: KineticScope = KineticScope.WORD,
    // Entrance
    val entranceStyle: EntranceAnimationStyle = EntranceAnimationStyle.FADE_IN,
    val entranceDurationMs: Long = 650L,
    val entranceDelayMs: Long = 0L,
    val entranceDirection: MotionDirection = MotionDirection.UP,
    val entranceDistance: Float = 0.55f,
    val entranceIntensity: Float = 0.85f,
    val entranceRotationDeg: Float = 18f,
    val entranceStartScale: Float = 0.45f,
    val entranceStartOpacity: Float = 0f,
    val entranceEasing: KineticEasing = KineticEasing.EASE_OUT_CUBIC,
    // Continuous
    val continuousStyle: ContinuousAnimationStyle = ContinuousAnimationStyle.NONE,
    val continuousSpeed: Float = 1.0f,
    val continuousIntensity: Float = 0.55f,
    val continuousDistance: Float = 0.30f,
    val continuousRotationDeg: Float = 6f,
    val continuousScaleAmp: Float = 0.08f,
    // Exit
    val exitStyle: ExitAnimationStyle = ExitAnimationStyle.FADE_OUT,
    val exitDurationMs: Long = 450L,
    val exitDirection: MotionDirection = MotionDirection.UP,
    val exitDistance: Float = 0.65f,
    val exitIntensity: Float = 0.85f,
    val exitRotationDeg: Float = 14f,
    val exitEndScale: Float = 0.65f,
    val exitEndOpacity: Float = 0f,
    val exitEasing: KineticEasing = KineticEasing.EASE_IN_OUT,
    // Phase 2.6: Configurable stagger interval & active preset tracking (backward-compatible defaults)
    val staggerInterval: Float = 0.58f,
    val activePresetId: String? = null
)
