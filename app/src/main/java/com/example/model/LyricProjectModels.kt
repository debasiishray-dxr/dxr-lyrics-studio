package com.example.model

import androidx.annotation.FontRes
import androidx.compose.ui.text.font.FontFamily
import com.example.R
import com.example.ui.theme.BebasNeueFamily
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.DancingScriptFamily
import com.example.ui.theme.GreatVibesFamily
import com.example.ui.theme.MontserratFamily
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PlayfairFamily
import java.util.UUID

enum class AspectRatioPreset(
    val shortLabel: String,
    val displayName: String,
    val exportWidth: Int,
    val exportHeight: Int,
    val aspectRatio: Float,
    val platformHint: String
) {
    SQUARE_1_1(
        shortLabel = "1:1",
        displayName = "Square",
        exportWidth = 1080,
        exportHeight = 1080,
        aspectRatio = 1f,
        platformHint = "Instagram Feed & Covers"
    ),
    CLASSIC_4_3(
        shortLabel = "4:3",
        displayName = "Classic",
        exportWidth = 1440,
        exportHeight = 1080,
        aspectRatio = 4f / 3f,
        platformHint = "Retro Cinema & Wide Cards"
    ),
    VERTICAL_9_16(
        shortLabel = "9:16",
        displayName = "Vertical",
        exportWidth = 1080,
        exportHeight = 1920,
        aspectRatio = 9f / 16f,
        platformHint = "Reels, Shorts & TikTok"
    );

    val resolutionLabel: String get() = "${exportWidth}×${exportHeight}"
}

enum class LyricFont(
    val displayName: String,
    @FontRes val fontResId: Int,
    val category: String,
    val composeFamily: FontFamily
) {
    PLAYFAIR_DISPLAY("Playfair Display", R.font.playfair_display, "Editorial Serif", PlayfairFamily),
    CINZEL("Cinzel", R.font.cinzel, "Roman Classic", CinzelFamily),
    GREAT_VIBES("Great Vibes", R.font.great_vibes, "Calligraphy", GreatVibesFamily),
    MONTSERRAT("Montserrat", R.font.montserrat, "Modern Sans", MontserratFamily),
    OSWALD("Oswald", R.font.oswald, "Condensed", OswaldFamily),
    BEBAS_NEUE("Bebas Neue", R.font.bebas_neue, "Bold Display", BebasNeueFamily),
    DANCING_SCRIPT("Dancing Script", R.font.dancing_script, "Brush Script", DancingScriptFamily)
}

enum class TextAnimationStyle(
    val displayName: String,
    val description: String
) {
    WORD_FADE_SMEAR("Tint Fade + Blur", "25% tint fade-in & 120ms blur smear exit"),
    TYPEWRITER("Typewriter", "Word-by-word kinetic reveal"),
    MOTION_BLUR_WIPE("Motion Wipe", "Horizontal motion-blur sweep"),
    SCALE_POP("Scale Pop", "Spring overshoot pop entrance"),
    FADE_SLIDE("Fade Slide", "Smooth editorial slide & fade")
}

enum class CornerOverlayStyle(
    val displayName: String,
    val description: String
) {
    MOVING_FLOWER_PETALS("Moving Petals", "Animated Top-Right & Bottom-Left flower cutouts"),
    DOUBLE_LINE_BORDER("Double Border", "Luxury twin-line inset frame"),
    CLEAN("Clean", "Minimal borderless typography")
}

enum class HighlightRenderMode(
    val displayName: String,
    val description: String
) {
    OUTLINED_DISPLAY("Outlined Display", "Large bold hollow/tinted outline like HOCHE"),
    CURSIVE_SCRIPT("Cursive Script", "Flowing calligraphy accent like Lateee")
}

enum class BackgroundMode(val displayName: String) {
    SOLID("Solid Color"),
    ALTERNATING_DUO("2-Color Alternating")
}

data class ColorSchemePreset(
    val id: String,
    val name: String,
    val mode: BackgroundMode,
    val primaryBgArgb: Int,
    val secondaryBgArgb: Int,
    val primaryTextArgb: Int,
    val secondaryTextArgb: Int,
    val primaryAccentArgb: Int,
    val secondaryAccentArgb: Int
)

val BUILT_IN_COLOR_PRESETS = listOf(
    ColorSchemePreset(
        id = "velvet_maroon_cream",
        name = "Maroon & Cream",
        mode = BackgroundMode.ALTERNATING_DUO,
        primaryBgArgb = 0xFF260808.toInt(),
        secondaryBgArgb = 0xFFF5EFE6.toInt(),
        primaryTextArgb = 0xFFF5EFE6.toInt(),
        secondaryTextArgb = 0xFF260808.toInt(),
        primaryAccentArgb = 0xFFF5EFE6.toInt(),
        secondaryAccentArgb = 0xFF260808.toInt()
    ),
    ColorSchemePreset(
        id = "noir_crimson",
        name = "Black & Crimson",
        mode = BackgroundMode.ALTERNATING_DUO,
        primaryBgArgb = 0xFF0A0A0A.toInt(),
        secondaryBgArgb = 0xFFD90429.toInt(),
        primaryTextArgb = 0xFFF8F9FA.toInt(),
        secondaryTextArgb = 0xFF0A0A0A.toInt(),
        primaryAccentArgb = 0xFFD90429.toInt(),
        secondaryAccentArgb = 0xFFFFF5F5.toInt()
    ),
    ColorSchemePreset(
        id = "obsidian_champagne",
        name = "Obsidian & Gold",
        mode = BackgroundMode.ALTERNATING_DUO,
        primaryBgArgb = 0xFF0D1117.toInt(),
        secondaryBgArgb = 0xFFF2E8CF.toInt(),
        primaryTextArgb = 0xFFF4E4C1.toInt(),
        secondaryTextArgb = 0xFF121216.toInt(),
        primaryAccentArgb = 0xFFD4AF37.toInt(),
        secondaryAccentArgb = 0xFF8C6200.toInt()
    ),
    ColorSchemePreset(
        id = "espresso_blush",
        name = "Espresso & Blush",
        mode = BackgroundMode.ALTERNATING_DUO,
        primaryBgArgb = 0xFF1E1310.toInt(),
        secondaryBgArgb = 0xFFF6E2DD.toInt(),
        primaryTextArgb = 0xFFF7E3DF.toInt(),
        secondaryTextArgb = 0xFF2B1814.toInt(),
        primaryAccentArgb = 0xFFE07A5F.toInt(),
        secondaryAccentArgb = 0xFF9E2A2B.toInt()
    ),
    ColorSchemePreset(
        id = "solid_maroon",
        name = "Solid Maroon",
        mode = BackgroundMode.SOLID,
        primaryBgArgb = 0xFF260808.toInt(),
        secondaryBgArgb = 0xFF260808.toInt(),
        primaryTextArgb = 0xFFF5EFE6.toInt(),
        secondaryTextArgb = 0xFFF5EFE6.toInt(),
        primaryAccentArgb = 0xFFF5EFE6.toInt(),
        secondaryAccentArgb = 0xFFF5EFE6.toInt()
    ),
    ColorSchemePreset(
        id = "solid_noir",
        name = "Solid Black",
        mode = BackgroundMode.SOLID,
        primaryBgArgb = 0xFF0A0A0A.toInt(),
        secondaryBgArgb = 0xFF0A0A0A.toInt(),
        primaryTextArgb = 0xFFFFFFFF.toInt(),
        secondaryTextArgb = 0xFFFFFFFF.toInt(),
        primaryAccentArgb = 0xFFD90429.toInt(),
        secondaryAccentArgb = 0xFFD90429.toInt()
    ),
    ColorSchemePreset(
        id = "solid_cream",
        name = "Solid Cream",
        mode = BackgroundMode.SOLID,
        primaryBgArgb = 0xFFF5EFE6.toInt(),
        secondaryBgArgb = 0xFFF5EFE6.toInt(),
        primaryTextArgb = 0xFF260808.toInt(),
        secondaryTextArgb = 0xFF260808.toInt(),
        primaryAccentArgb = 0xFF260808.toInt(),
        secondaryAccentArgb = 0xFF260808.toInt()
    )
)

data class LyricBlock(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startMs: Long,
    val endMs: Long
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(100L)
}

data class TypographyStyle(
    val primaryFont: LyricFont = LyricFont.PLAYFAIR_DISPLAY,
    val highlightFont: LyricFont = LyricFont.CINZEL,
    val highlightMode: HighlightRenderMode = HighlightRenderMode.OUTLINED_DISPLAY,
    val highlightScale: Float = 1.48f,           // Multiplier for *asterisk* words
    val highlightFillAlpha: Float = 0.22f,       // Low alpha for hollow outlined look, 1.0 for solid script
    val highlightStrokeWidthPercent: Float = 0.036f, // Crisp outline thickness on *asterisk* words
    val fontSizePercent: Float = 0.078f,         // Relative to min(width, height)
    val letterSpacingEm: Float = 0.015f,         // -0.05..0.25 em
    val useCustomTextColor: Boolean = false,
    val customTextColorArgb: Int = 0xFFF5EFE6.toInt(),
    val useCustomHighlightColor: Boolean = false,
    val customHighlightColorArgb: Int = 0xFFF5EFE6.toInt(),
    val strokeWidthPercent: Float = 0.0f,        // Global text stroke relative to fontSizePx (0..0.12)
    val strokeColorArgb: Int = 0xFF0A0A0A.toInt(),
    val shadowEnabled: Boolean = false,
    val shadowIntensity: Float = 0.35f,          // 0..1
    val shadowColorArgb: Int = 0x99000000.toInt(),
    val animationStyle: TextAnimationStyle = TextAnimationStyle.WORD_FADE_SMEAR
)

data class VisualStyle(
    val presetId: String = "velvet_maroon_cream",
    val backgroundMode: BackgroundMode = BackgroundMode.ALTERNATING_DUO,
    val primaryBgArgb: Int = 0xFF260808.toInt(),
    val secondaryBgArgb: Int = 0xFFF5EFE6.toInt(),
    val primaryTextArgb: Int = 0xFFF5EFE6.toInt(),
    val secondaryTextArgb: Int = 0xFF260808.toInt(),
    val primaryAccentArgb: Int = 0xFFF5EFE6.toInt(),
    val secondaryAccentArgb: Int = 0xFF260808.toInt(),
    val cornerOverlay: CornerOverlayStyle = CornerOverlayStyle.MOVING_FLOWER_PETALS,
    val useCustomFrameColor: Boolean = false,
    val customFrameColorArgb: Int = 0xFFF5EFE6.toInt(),
    val rainyGlassEnabled: Boolean = true,
    val rainyGlassIntensity: Float = 0.75f,      // Controls droplet density & refraction visibility
    val safePaddingPercent: Float = 0.11f
)

data class AudioTrackInfo(
    val uriString: String? = null,
    val displayName: String? = null,
    val durationMs: Long = 16000L,
    val waveformPeaks: List<Float> = emptyList(),
    val isExtractingWaveform: Boolean = false
)

data class LyricProjectState(
    val projectTitle: String = "Rainy Velvet",
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.SQUARE_1_1,
    val audio: AudioTrackInfo = AudioTrackInfo(),
    val blocks: List<LyricBlock> = defaultStarterBlocks(),
    val typography: TypographyStyle = TypographyStyle(),
    val visual: VisualStyle = VisualStyle()
) {
    val totalDurationMs: Long
        get() {
            val maxBlockEnd = blocks.maxOfOrNull { it.endMs } ?: 0L
            return maxOf(audio.durationMs, maxBlockEnd, 4000L)
        }
}

enum class InspectorTab(val label: String) {
    RATIO("Ratio"),
    AUDIO("Audio"),
    LYRICS("Lyrics"),
    FONTS_STYLE("Fonts & Style"),
    COLORS_FRAMES("Colors & Frames"),
    EXPORT("Export")
}

sealed class ExportState {
    data object Idle : ExportState()
    data class Exporting(
        val progress: Float,
        val statusMessage: String,
        val currentFrame: Int = 0,
        val totalFrames: Int = 0
    ) : ExportState()

    data class Success(
        val contentUriString: String,
        val fileName: String,
        val resolutionLabel: String,
        val durationMs: Long
    ) : ExportState()

    data class Error(val message: String) : ExportState()
}

fun defaultStarterBlocks(): List<LyricBlock> = listOf(
    LyricBlock(
        id = "block_1",
        text = "Beneath the velvet midnight sky",
        startMs = 0L,
        endMs = 3800L
    ),
    LyricBlock(
        id = "block_2",
        text = "Every raindrop softly glows",
        startMs = 3800L,
        endMs = 7600L
    ),
    LyricBlock(
        id = "block_3",
        text = "*HOCHE* Lateee",
        startMs = 7600L,
        endMs = 11400L
    ),
    LyricBlock(
        id = "block_4",
        text = "Hold the rhythm in your heart",
        startMs = 11400L,
        endMs = 15600L
    )
)

fun formatTimecode(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = (safeMs % 1000L) / 100L
    return String.format("%02d:%02d.%d", minutes, seconds, tenths)
}
