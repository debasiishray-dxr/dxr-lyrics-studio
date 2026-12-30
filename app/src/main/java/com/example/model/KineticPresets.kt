package com.example.model

enum class KineticPresetCategory(val displayName: String) {
    IMPACT("Impact"),
    CINEMATIC("Cinematic"),
    DYNAMIC("Dynamic"),
    GLITCH("Glitch"),
    FLOW("Flow"),
    MUSIC_NEON("Music & Neon")
}

enum class KineticPresetRole(val displayName: String) {
    ENTRANCE("Entrance"),
    CONTINUOUS("Continuous"),
    EXIT("Exit"),
    COMBO("Combo")
}

/**
 * Reusable declarative preset definition backed directly by the real KineticTypographyEngine.
 * Applying a preset only updates its compatible role properties so users can combine an
 * entrance preset, continuous motion, and exit preset without locking out manual tuning.
 */
data class KineticAnimationPreset(
    val id: String,
    val name: String,
    val category: KineticPresetCategory,
    val role: KineticPresetRole,
    val description: String,
    val engineSummary: String,
    val glowColorArgb: Int? = null,
    val glowIntensity: Float? = null,
    private val applyConfig: (KineticTextConfig) -> KineticTextConfig
) {
    /**
     * Merges this preset cleanly into the user's current kinetic settings while preserving
     * unrelated phases (e.g., an Entrance preset preserves Continuous & Exit settings).
     */
    fun applyTo(current: KineticTextConfig): KineticTextConfig {
        return applyConfig(current).copy(
            enabled = true,
            activePresetId = id
        )
    }

    /**
     * Builds a standalone config strictly for rendering the live animated thumbnail preview
     * through the real KineticTypographyEngine.
     */
    fun buildPreviewConfig(): KineticTextConfig {
        val base = KineticTextConfig(
            enabled = true,
            entranceStyle = EntranceAnimationStyle.NONE,
            continuousStyle = ContinuousAnimationStyle.NONE,
            exitStyle = ExitAnimationStyle.NONE
        )
        return applyConfig(base).copy(enabled = true, activePresetId = id)
    }
}

val PREBUILT_KINETIC_PRESETS: List<KineticAnimationPreset> = listOf(
    // ==================== IMPACT (6) ====================
    KineticAnimationPreset(
        id = "impact_bounce_pop",
        name = "Bounce Pop",
        category = KineticPresetCategory.IMPACT,
        role = KineticPresetRole.ENTRANCE,
        description = "Energetic pop-in with bouncy settle on each word",
        engineSummary = "POP_BOUNCE • BOUNCE"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            entranceStyle = EntranceAnimationStyle.POP_BOUNCE,
            entranceDurationMs = 680L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.UP,
            entranceDistance = 0.50f,
            entranceIntensity = 1.05f,
            entranceStartScale = 0.25f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.BOUNCE,
            staggerInterval = 0.52f
        )
    },
    KineticAnimationPreset(
        id = "impact_slam_in",
        name = "Slam In",
        category = KineticPresetCategory.IMPACT,
        role = KineticPresetRole.ENTRANCE,
        description = "Heavy oversized slam dropping sharply onto the frame",
        engineSummary = "ZOOM_IN • EASE_OUT_BACK"
    ) { k ->
        k.copy(
            scope = KineticScope.LINE,
            entranceStyle = EntranceAnimationStyle.ZOOM_IN,
            entranceDurationMs = 420L,
            entranceDelayMs = 0L,
            entranceStartScale = 2.05f,
            entranceStartOpacity = 0.25f,
            entranceIntensity = 1.25f,
            entranceEasing = KineticEasing.EASE_OUT_BACK,
            staggerInterval = 0.30f
        )
    },
    KineticAnimationPreset(
        id = "impact_elastic_impact",
        name = "Elastic Impact",
        category = KineticPresetCategory.IMPACT,
        role = KineticPresetRole.ENTRANCE,
        description = "Springy elastic snap-in with dramatic overshoot",
        engineSummary = "ELASTIC • ELASTIC"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            entranceStyle = EntranceAnimationStyle.ELASTIC,
            entranceDurationMs = 820L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.DOWN,
            entranceDistance = 0.65f,
            entranceIntensity = 1.10f,
            entranceStartScale = 0.35f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.ELASTIC,
            staggerInterval = 0.48f
        )
    },
    KineticAnimationPreset(
        id = "impact_zoom_punch",
        name = "Zoom Punch",
        category = KineticPresetCategory.IMPACT,
        role = KineticPresetRole.COMBO,
        description = "Fast punch-in zoom paired with a crisp zoom-out exit",
        engineSummary = "ZOOM_IN + ZOOM_OUT"
    ) { k ->
        k.copy(
            scope = KineticScope.LINE,
            entranceStyle = EntranceAnimationStyle.ZOOM_IN,
            entranceDurationMs = 380L,
            entranceDelayMs = 0L,
            entranceStartScale = 0.30f,
            entranceStartOpacity = 0.10f,
            entranceIntensity = 1.20f,
            entranceEasing = KineticEasing.EASE_OUT_BACK,
            continuousStyle = ContinuousAnimationStyle.NONE,
            exitStyle = ExitAnimationStyle.ZOOM_OUT,
            exitDurationMs = 320L,
            exitEndScale = 1.55f,
            exitEndOpacity = 0f,
            exitEasing = KineticEasing.EASE_IN_OUT,
            staggerInterval = 0.25f
        )
    },
    KineticAnimationPreset(
        id = "impact_drop_impact",
        name = "Drop Impact",
        category = KineticPresetCategory.IMPACT,
        role = KineticPresetRole.ENTRANCE,
        description = "High vertical drop landing with tight bounce rebound",
        engineSummary = "SLIDE_IN(DOWN) • BOUNCE"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            entranceStyle = EntranceAnimationStyle.SLIDE_IN,
            entranceDurationMs = 620L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.DOWN,
            entranceDistance = 1.35f,
            entranceIntensity = 1.15f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.BOUNCE,
            staggerInterval = 0.46f
        )
    },
    KineticAnimationPreset(
        id = "impact_overshoot_reveal",
        name = "Overshoot Reveal",
        category = KineticPresetCategory.IMPACT,
        role = KineticPresetRole.ENTRANCE,
        description = "Snappy upward word reveal that slightly overshoots home",
        engineSummary = "WORD_REVEAL • EASE_OUT_BACK"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            entranceStyle = EntranceAnimationStyle.WORD_REVEAL,
            entranceDurationMs = 640L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.UP,
            entranceDistance = 0.85f,
            entranceIntensity = 1.10f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.EASE_OUT_BACK,
            staggerInterval = 0.56f
        )
    },

    // ==================== CINEMATIC (6) ====================
    KineticAnimationPreset(
        id = "cinematic_fade",
        name = "Cinematic Fade",
        category = KineticPresetCategory.CINEMATIC,
        role = KineticPresetRole.COMBO,
        description = "Slow filmic fade-in and gentle fade-out across the line",
        engineSummary = "FADE_IN + FADE_OUT"
    ) { k ->
        k.copy(
            scope = KineticScope.LINE,
            entranceStyle = EntranceAnimationStyle.FADE_IN,
            entranceDurationMs = 950L,
            entranceDelayMs = 0L,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.EASE_IN_OUT,
            continuousStyle = ContinuousAnimationStyle.NONE,
            exitStyle = ExitAnimationStyle.FADE_OUT,
            exitDurationMs = 700L,
            exitEndOpacity = 0f,
            exitEasing = KineticEasing.EASE_IN_OUT,
            staggerInterval = 0.35f
        )
    },
    KineticAnimationPreset(
        id = "cinematic_smooth_blur",
        name = "Smooth Blur Reveal",
        category = KineticPresetCategory.CINEMATIC,
        role = KineticPresetRole.ENTRANCE,
        description = "Soft atmospheric motion-blur focus pull into crisp text",
        engineSummary = "BLUR_REVEAL • EASE_OUT_CUBIC"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            entranceStyle = EntranceAnimationStyle.BLUR_REVEAL,
            entranceDurationMs = 900L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.LEFT,
            entranceDistance = 0.45f,
            entranceIntensity = 0.95f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.EASE_OUT_CUBIC,
            staggerInterval = 0.50f
        )
    },
    KineticAnimationPreset(
        id = "cinematic_slow_zoom",
        name = "Slow Zoom Reveal",
        category = KineticPresetCategory.CINEMATIC,
        role = KineticPresetRole.ENTRANCE,
        description = "Graceful theatrical zoom-in emerging out of darkness",
        engineSummary = "ZOOM_IN • EASE_IN_OUT"
    ) { k ->
        k.copy(
            scope = KineticScope.LINE,
            entranceStyle = EntranceAnimationStyle.ZOOM_IN,
            entranceDurationMs = 1150L,
            entranceDelayMs = 0L,
            entranceStartScale = 0.78f,
            entranceStartOpacity = 0f,
            entranceIntensity = 0.80f,
            entranceEasing = KineticEasing.EASE_IN_OUT,
            staggerInterval = 0.28f
        )
    },
    KineticAnimationPreset(
        id = "cinematic_letter_rise",
        name = "Letter Rise",
        category = KineticPresetCategory.CINEMATIC,
        role = KineticPresetRole.ENTRANCE,
        description = "Poetic character rise (stays word-shaped for Bengali/Hindi)",
        engineSummary = "CHAR_REVEAL • EASE_OUT_CUBIC"
    ) { k ->
        k.copy(
            scope = KineticScope.CHARACTER,
            entranceStyle = EntranceAnimationStyle.CHAR_REVEAL,
            entranceDurationMs = 920L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.UP,
            entranceDistance = 0.65f,
            entranceIntensity = 0.75f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.EASE_OUT_CUBIC,
            staggerInterval = 0.66f
        )
    },
    KineticAnimationPreset(
        id = "cinematic_soft_dissolve",
        name = "Soft Dissolve",
        category = KineticPresetCategory.CINEMATIC,
        role = KineticPresetRole.EXIT,
        description = "Dreamy blur-dissolve departure leaving a light mist trail",
        engineSummary = "BLUR_DISSOLVE • EASE_IN_OUT"
    ) { k ->
        k.copy(
            scope = KineticScope.LINE,
            exitStyle = ExitAnimationStyle.BLUR_DISSOLVE,
            exitDurationMs = 680L,
            exitIntensity = 0.85f,
            exitEndOpacity = 0f,
            exitEasing = KineticEasing.EASE_IN_OUT,
            staggerInterval = 0.35f
        )
    },
    KineticAnimationPreset(
        id = "cinematic_elegant_slide",
        name = "Elegant Slide",
        category = KineticPresetCategory.CINEMATIC,
        role = KineticPresetRole.COMBO,
        description = "Refined horizontal glide in and matching whisper slide out",
        engineSummary = "SLIDE_IN + SLIDE_OUT"
    ) { k ->
        k.copy(
            scope = KineticScope.LINE,
            entranceStyle = EntranceAnimationStyle.SLIDE_IN,
            entranceDurationMs = 820L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.RIGHT,
            entranceDistance = 0.65f,
            entranceIntensity = 0.80f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.EASE_OUT_CUBIC,
            continuousStyle = ContinuousAnimationStyle.NONE,
            exitStyle = ExitAnimationStyle.SLIDE_OUT,
            exitDurationMs = 520L,
            exitDirection = MotionDirection.LEFT,
            exitDistance = 0.55f,
            exitIntensity = 0.75f,
            exitEndOpacity = 0f,
            exitEasing = KineticEasing.EASE_IN_OUT,
            staggerInterval = 0.40f
        )
    },

    // ==================== DYNAMIC (6) ====================
    KineticAnimationPreset(
        id = "dynamic_word_stagger",
        name = "Word Stagger",
        category = KineticPresetCategory.DYNAMIC,
        role = KineticPresetRole.COMBO,
        description = "Crisp rhythmic word-by-word cascade in and fade away",
        engineSummary = "WORD_REVEAL + WORD_DISAPPEAR"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            entranceStyle = EntranceAnimationStyle.WORD_REVEAL,
            entranceDurationMs = 760L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.UP,
            entranceDistance = 0.62f,
            entranceIntensity = 0.90f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.EASE_OUT_CUBIC,
            continuousStyle = ContinuousAnimationStyle.NONE,
            exitStyle = ExitAnimationStyle.WORD_DISAPPEAR,
            exitDurationMs = 460L,
            exitDirection = MotionDirection.UP,
            exitDistance = 0.50f,
            exitEndOpacity = 0f,
            exitEasing = KineticEasing.EASE_IN_OUT,
            staggerInterval = 0.68f
        )
    },
    KineticAnimationPreset(
        id = "dynamic_char_cascade",
        name = "Character Cascade",
        category = KineticPresetCategory.DYNAMIC,
        role = KineticPresetRole.COMBO,
        description = "Waterfall glyph entrance & scatter (Indic stays word-shaped)",
        engineSummary = "CHAR_REVEAL + CHAR_DISPERSION"
    ) { k ->
        k.copy(
            scope = KineticScope.CHARACTER,
            entranceStyle = EntranceAnimationStyle.CHAR_REVEAL,
            entranceDurationMs = 840L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.DOWN_RIGHT,
            entranceDistance = 0.72f,
            entranceIntensity = 0.95f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.EASE_OUT_BACK,
            continuousStyle = ContinuousAnimationStyle.NONE,
            exitStyle = ExitAnimationStyle.CHAR_DISPERSION,
            exitDurationMs = 520L,
            exitDistance = 0.75f,
            exitIntensity = 0.95f,
            exitRotationDeg = 26f,
            exitEndOpacity = 0f,
            exitEasing = KineticEasing.EASE_OUT_CUBIC,
            staggerInterval = 0.72f
        )
    },
    KineticAnimationPreset(
        id = "dynamic_spin_slam",
        name = "Spin & Slam",
        category = KineticPresetCategory.DYNAMIC,
        role = KineticPresetRole.ENTRANCE,
        description = "Energetic rotating swing that snaps tightly into place",
        engineSummary = "ROTATE_IN • EASE_OUT_BACK"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            entranceStyle = EntranceAnimationStyle.ROTATE_IN,
            entranceDurationMs = 600L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.DOWN,
            entranceDistance = 0.55f,
            entranceRotationDeg = 42f,
            entranceStartScale = 1.55f,
            entranceIntensity = 1.15f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.EASE_OUT_BACK,
            staggerInterval = 0.45f
        )
    },
    KineticAnimationPreset(
        id = "dynamic_directional_burst",
        name = "Directional Burst",
        category = KineticPresetCategory.DYNAMIC,
        role = KineticPresetRole.ENTRANCE,
        description = "Diagonal high-energy launch across the canvas",
        engineSummary = "SLIDE_IN(UP_RIGHT) • EASE_OUT_BACK"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            entranceStyle = EntranceAnimationStyle.SLIDE_IN,
            entranceDurationMs = 580L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.UP_RIGHT,
            entranceDistance = 1.15f,
            entranceIntensity = 1.15f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.EASE_OUT_BACK,
            staggerInterval = 0.50f
        )
    },
    KineticAnimationPreset(
        id = "dynamic_split_reveal",
        name = "Split Reveal",
        category = KineticPresetCategory.DYNAMIC,
        role = KineticPresetRole.ENTRANCE,
        description = "Alternating words converge sharply from opposite sides",
        engineSummary = "SPLIT_REVEAL • EASE_OUT_CUBIC"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            entranceStyle = EntranceAnimationStyle.SPLIT_REVEAL,
            entranceDurationMs = 680L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.LEFT,
            entranceDistance = 1.10f,
            entranceIntensity = 1.0f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.EASE_OUT_CUBIC,
            staggerInterval = 0.36f
        )
    },
    KineticAnimationPreset(
        id = "dynamic_tracking_expansion",
        name = "Tracking Expansion",
        category = KineticPresetCategory.DYNAMIC,
        role = KineticPresetRole.CONTINUOUS,
        description = "Cinematic outward letter/word spacing breath loop",
        engineSummary = "TRACKING_EXPANSION"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            continuousStyle = ContinuousAnimationStyle.TRACKING_EXPANSION,
            continuousSpeed = 0.90f,
            continuousIntensity = 0.78f,
            continuousDistance = 0.68f
        )
    },

    // ==================== GLITCH (5) ====================
    KineticAnimationPreset(
        id = "glitch_digital",
        name = "Digital Glitch",
        category = KineticPresetCategory.GLITCH,
        role = KineticPresetRole.COMBO,
        description = "Snappy glitch entrance, micro-jitter, and digital exit",
        engineSummary = "GLITCH_IN + SHAKE + GLITCH_EXIT"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            entranceStyle = EntranceAnimationStyle.GLITCH_IN,
            entranceDurationMs = 520L,
            entranceDelayMs = 0L,
            entranceIntensity = 1.10f,
            entranceStartOpacity = 0f,
            continuousStyle = ContinuousAnimationStyle.SHAKE,
            continuousSpeed = 1.45f,
            continuousIntensity = 0.28f,
            continuousDistance = 0.22f,
            exitStyle = ExitAnimationStyle.GLITCH_EXIT,
            exitDurationMs = 420L,
            exitIntensity = 1.10f,
            exitEndOpacity = 0f,
            staggerInterval = 0.42f
        )
    },
    KineticAnimationPreset(
        id = "glitch_rgb_split",
        name = "RGB Split",
        category = KineticPresetCategory.GLITCH,
        role = KineticPresetRole.COMBO,
        description = "Wide red/cyan chromatic split sweeping in and out",
        engineSummary = "GLITCH_IN(HIGH) + GLITCH_EXIT(HIGH)"
    ) { k ->
        k.copy(
            scope = KineticScope.LINE,
            entranceStyle = EntranceAnimationStyle.GLITCH_IN,
            entranceDurationMs = 660L,
            entranceDelayMs = 0L,
            entranceIntensity = 1.45f,
            entranceStartOpacity = 0.1f,
            continuousStyle = ContinuousAnimationStyle.NONE,
            exitStyle = ExitAnimationStyle.GLITCH_EXIT,
            exitDurationMs = 520L,
            exitIntensity = 1.45f,
            exitEndOpacity = 0f,
            staggerInterval = 0.25f
        )
    },
    KineticAnimationPreset(
        id = "glitch_static_distortion",
        name = "Static Distortion",
        category = KineticPresetCategory.GLITCH,
        role = KineticPresetRole.CONTINUOUS,
        description = "Continuous high-frequency jitter mimicking signal interference",
        engineSummary = "SHAKE(HIGH FREQ)"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            continuousStyle = ContinuousAnimationStyle.SHAKE,
            continuousSpeed = 2.65f,
            continuousIntensity = 0.85f,
            continuousDistance = 0.34f
        )
    },
    KineticAnimationPreset(
        id = "glitch_reveal",
        name = "Glitch Reveal",
        category = KineticPresetCategory.GLITCH,
        role = KineticPresetRole.ENTRANCE,
        description = "Sharp chromatic glitch snap-in on entrance only",
        engineSummary = "GLITCH_IN"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            entranceStyle = EntranceAnimationStyle.GLITCH_IN,
            entranceDurationMs = 560L,
            entranceDelayMs = 0L,
            entranceIntensity = 1.15f,
            entranceStartOpacity = 0f,
            staggerInterval = 0.50f
        )
    },
    KineticAnimationPreset(
        id = "glitch_disappear",
        name = "Glitch Disappear",
        category = KineticPresetCategory.GLITCH,
        role = KineticPresetRole.EXIT,
        description = "Digital break-up glitch dissolving the lyric on exit",
        engineSummary = "GLITCH_EXIT"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            exitStyle = ExitAnimationStyle.GLITCH_EXIT,
            exitDurationMs = 460L,
            exitIntensity = 1.25f,
            exitEndOpacity = 0f,
            staggerInterval = 0.48f
        )
    },

    // ==================== FLOW (5) ====================
    KineticAnimationPreset(
        id = "flow_wave",
        name = "Wave Flow",
        category = KineticPresetCategory.FLOW,
        role = KineticPresetRole.CONTINUOUS,
        description = "Smooth rolling ocean wave drifting left to right",
        engineSummary = "WAVE"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            continuousStyle = ContinuousAnimationStyle.WAVE,
            continuousSpeed = 1.15f,
            continuousIntensity = 0.72f,
            continuousDistance = 0.42f
        )
    },
    KineticAnimationPreset(
        id = "flow_floating_words",
        name = "Floating Words",
        category = KineticPresetCategory.FLOW,
        role = KineticPresetRole.CONTINUOUS,
        description = "Weightless ambient bobbing drift for calm ballads",
        engineSummary = "FLOATING"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            continuousStyle = ContinuousAnimationStyle.FLOATING,
            continuousSpeed = 0.85f,
            continuousIntensity = 0.65f,
            continuousDistance = 0.46f
        )
    },
    KineticAnimationPreset(
        id = "flow_ripple_motion",
        name = "Ripple Motion",
        category = KineticPresetCategory.FLOW,
        role = KineticPresetRole.CONTINUOUS,
        description = "Center-out radial ripple wave pulsing across the line",
        engineSummary = "RIPPLE"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            continuousStyle = ContinuousAnimationStyle.RIPPLE,
            continuousSpeed = 1.25f,
            continuousIntensity = 0.80f,
            continuousDistance = 0.46f
        )
    },
    KineticAnimationPreset(
        id = "flow_circular_motion",
        name = "Circular Motion",
        category = KineticPresetCategory.FLOW,
        role = KineticPresetRole.CONTINUOUS,
        description = "Smooth orbital circular drift around each word anchor",
        engineSummary = "CIRCULAR_MOTION"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            continuousStyle = ContinuousAnimationStyle.CIRCULAR_MOTION,
            continuousSpeed = 0.95f,
            continuousIntensity = 0.62f,
            continuousDistance = 0.36f
        )
    },
    KineticAnimationPreset(
        id = "flow_pendulum_swing",
        name = "Pendulum Swing",
        category = KineticPresetCategory.FLOW,
        role = KineticPresetRole.CONTINUOUS,
        description = "Relaxed pendulum rock gently tilting back and forth",
        engineSummary = "SWING"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            continuousStyle = ContinuousAnimationStyle.SWING,
            continuousSpeed = 0.95f,
            continuousIntensity = 0.72f,
            continuousRotationDeg = 8.5f
        )
    },

    // ==================== MUSIC & NEON (5) ====================
    KineticAnimationPreset(
        id = "music_neon_pulse",
        name = "Neon Pulse",
        category = KineticPresetCategory.MUSIC_NEON,
        role = KineticPresetRole.COMBO,
        description = "Luminous electric glow breathing cleanly to the pulse",
        engineSummary = "FADE_IN + PULSATING + GLOW",
        glowColorArgb = 0xFF00E5FF.toInt(),
        glowIntensity = 0.78f
    ) { k ->
        k.copy(
            scope = KineticScope.LINE,
            entranceStyle = EntranceAnimationStyle.FADE_IN,
            entranceDurationMs = 450L,
            entranceEasing = KineticEasing.EASE_OUT_CUBIC,
            continuousStyle = ContinuousAnimationStyle.PULSATING,
            continuousSpeed = 1.40f,
            continuousIntensity = 0.85f,
            continuousScaleAmp = 0.11f,
            exitStyle = ExitAnimationStyle.FADE_OUT,
            exitDurationMs = 360L,
            exitEndOpacity = 0f,
            staggerInterval = 0.35f
        )
    },
    KineticAnimationPreset(
        id = "music_beat_bounce",
        name = "Beat Bounce",
        category = KineticPresetCategory.MUSIC_NEON,
        role = KineticPresetRole.CONTINUOUS,
        description = "Rhythmic downbeat hop & scale punch synced to tempo",
        engineSummary = "BEAT_BOUNCE"
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            continuousStyle = ContinuousAnimationStyle.BEAT_BOUNCE,
            continuousSpeed = 1.65f,
            continuousIntensity = 0.92f,
            continuousDistance = 0.42f,
            continuousScaleAmp = 0.14f
        )
    },
    KineticAnimationPreset(
        id = "music_rhythm_shake",
        name = "Rhythm Shake",
        category = KineticPresetCategory.MUSIC_NEON,
        role = KineticPresetRole.CONTINUOUS,
        description = "High-energy bass tremor driving kinetic intensity",
        engineSummary = "SHAKE(BASS)"
    ) { k ->
        k.copy(
            scope = KineticScope.LINE,
            continuousStyle = ContinuousAnimationStyle.SHAKE,
            continuousSpeed = 1.85f,
            continuousIntensity = 0.72f,
            continuousDistance = 0.32f
        )
    },
    KineticAnimationPreset(
        id = "music_flash_impact",
        name = "Flash Impact",
        category = KineticPresetCategory.MUSIC_NEON,
        role = KineticPresetRole.ENTRANCE,
        description = "Bright exposure flash snap with crisp scale lock",
        engineSummary = "FLASH_IMPACT",
        glowColorArgb = 0xFFFFFFFF.toInt(),
        glowIntensity = 0.65f
    ) { k ->
        k.copy(
            scope = KineticScope.LINE,
            entranceStyle = EntranceAnimationStyle.FLASH_IMPACT,
            entranceDurationMs = 460L,
            entranceDelayMs = 0L,
            entranceStartScale = 1.38f,
            entranceIntensity = 1.25f,
            entranceStartOpacity = 0.65f,
            entranceEasing = KineticEasing.EASE_OUT_CUBIC,
            staggerInterval = 0.25f
        )
    },
    KineticAnimationPreset(
        id = "music_glow_reveal",
        name = "Glow Reveal",
        category = KineticPresetCategory.MUSIC_NEON,
        role = KineticPresetRole.COMBO,
        description = "Soft radiant bloom emerging with warm golden glow",
        engineSummary = "BLUR_REVEAL + FLOATING + GLOW",
        glowColorArgb = 0xFFFFD166.toInt(),
        glowIntensity = 0.74f
    ) { k ->
        k.copy(
            scope = KineticScope.WORD,
            entranceStyle = EntranceAnimationStyle.BLUR_REVEAL,
            entranceDurationMs = 760L,
            entranceDelayMs = 0L,
            entranceDirection = MotionDirection.UP,
            entranceDistance = 0.35f,
            entranceIntensity = 0.85f,
            entranceStartOpacity = 0f,
            entranceEasing = KineticEasing.EASE_OUT_CUBIC,
            continuousStyle = ContinuousAnimationStyle.FLOATING,
            continuousSpeed = 0.80f,
            continuousIntensity = 0.42f,
            continuousDistance = 0.24f,
            exitStyle = ExitAnimationStyle.BLUR_DISSOLVE,
            exitDurationMs = 520L,
            exitIntensity = 0.75f,
            exitEndOpacity = 0f,
            staggerInterval = 0.54f
        )
    }
)

fun findKineticPresetById(id: String?): KineticAnimationPreset? {
    if (id.isNullOrBlank()) return null
    return PREBUILT_KINETIC_PRESETS.firstOrNull { it.id == id }
}
