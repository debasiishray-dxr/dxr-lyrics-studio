package com.example.model

import androidx.annotation.FontRes
import androidx.compose.ui.text.font.FontFamily
import com.example.R
import com.example.ui.theme.AbrilFatfaceFamily
import com.example.ui.theme.AlexBrushFamily
import com.example.ui.theme.AlluraFamily
import com.example.ui.theme.AntonFamily
import com.example.ui.theme.ArchivoBlackFamily
import com.example.ui.theme.AudiowideFamily
import com.example.ui.theme.BangersFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.BebasNeueFamily
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.CaveatFamily
import com.example.ui.theme.CinzelDecorativeFamily
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.CormorantGaramondFamily
import com.example.ui.theme.DancingScriptFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.DmSerifDisplayFamily
import com.example.ui.theme.FrauncesFamily
import com.example.ui.theme.GotuFamily
import com.example.ui.theme.GreatVibesFamily
import com.example.ui.theme.HindFamily
import com.example.ui.theme.InterFamily
import com.example.ui.theme.JunctionOtfFamily
import com.example.ui.theme.KalamFamily
import com.example.ui.theme.KhandFamily
import com.example.ui.theme.LeagueSpartanOtfFamily
import com.example.ui.theme.LibreBaskervilleFamily
import com.example.ui.theme.LobsterFamily
import com.example.ui.theme.MontserratFamily
import com.example.ui.theme.MonotonFamily
import com.example.ui.theme.MuktaFamily
import com.example.ui.theme.NotoSansDevanagariFamily
import com.example.ui.theme.NotoSerifDevanagariFamily
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.OstrichSansOtfFamily
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.PacificoFamily
import com.example.ui.theme.PermanentMarkerFamily
import com.example.ui.theme.PlayfairFamily
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.PoppinsFamily
import com.example.ui.theme.RighteousFamily
import com.example.ui.theme.RozhaOneFamily
import com.example.ui.theme.RussoOneFamily
import com.example.ui.theme.SacramentoFamily
import com.example.ui.theme.SatisfyFamily
import com.example.ui.theme.SoraFamily
import com.example.ui.theme.SourceCodeProOtfFamily
import com.example.ui.theme.SourceSans3OtfFamily
import com.example.ui.theme.SourceSerif4OtfFamily
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.SyneFamily
import com.example.ui.theme.TekoFamily
import com.example.ui.theme.TiroDevanagariHindiFamily
import com.example.ui.theme.YatraOneFamily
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
    val composeFamily: FontFamily,
    val sampleText: String = "Aa Lyric",
    val weightLabel: String = "Regular",
    val styleHint: String = "",
    val formatLabel: String = "TTF",
    val assetPath: String? = null,
    val isItalicVariant: Boolean = false
) {
    PLAYFAIR_DISPLAY("Playfair Display", R.font.playfair_display, "Editorial Serif", PlayfairFamily),
    CINZEL("Cinzel", R.font.cinzel, "Roman Classic", CinzelFamily),
    GREAT_VIBES("Great Vibes", R.font.great_vibes, "Calligraphy", GreatVibesFamily),
    MONTSERRAT("Montserrat", R.font.montserrat, "Modern Sans", MontserratFamily),
    OSWALD("Oswald", R.font.oswald, "Condensed", OswaldFamily),
    BEBAS_NEUE("Bebas Neue", R.font.bebas_neue, "Bold", BebasNeueFamily),
    DANCING_SCRIPT("Dancing Script", R.font.dancing_script, "Handwritten", DancingScriptFamily),
    // Phase 2 Expanded Google Fonts Collection (additive — preserves all original IDs)
    POPPINS("Poppins", R.font.poppins, "Modern", PoppinsFamily),
    SPACE_GROTESK("Space Grotesk", R.font.space_grotesk, "Modern", SpaceGroteskFamily),
    OUTFIT("Outfit", R.font.outfit, "Modern", OutfitFamily),
    SYNE("Syne", R.font.syne, "Modern", SyneFamily),
    CORMORANT_GARAMOND("Cormorant Garamond", R.font.cormorant_garamond, "Cinematic", CormorantGaramondFamily),
    BODONI_MODA("Bodoni Moda", R.font.bodoni_moda, "Cinematic", BodoniModaFamily),
    LIBRE_BASKERVILLE("Libre Baskerville", R.font.libre_baskerville, "Cinematic", LibreBaskervilleFamily),
    INTER("Inter", R.font.inter, "Minimal", InterFamily),
    DM_SANS("DM Sans", R.font.dm_sans, "Minimal", DmSansFamily),
    PACIFICO("Pacifico", R.font.pacifico, "Handwritten", PacificoFamily),
    SACRAMENTO("Sacramento", R.font.sacramento, "Handwritten", SacramentoFamily),
    CAVEAT("Caveat", R.font.caveat, "Handwritten", CaveatFamily),
    SATISFY("Satisfy", R.font.satisfy, "Handwritten", SatisfyFamily),
    ANTON("Anton", R.font.anton, "Bold", AntonFamily),
    ARCHIVO_BLACK("Archivo Black", R.font.archivo_black, "Bold", ArchivoBlackFamily),
    RIGHTEOUS("Righteous", R.font.righteous, "Bold", RighteousFamily),
    BARLOW_CONDENSED("Barlow Condensed", R.font.barlow_condensed, "Condensed", BarlowCondensedFamily),
    TEKO("Teko", R.font.teko, "Condensed", TekoFamily),
    ABRIL_FATFACE("Abril Fatface", R.font.abril_fatface, "Decorative", AbrilFatfaceFamily),
    CINZEL_DECORATIVE("Cinzel Decorative", R.font.cinzel_decorative, "Decorative", CinzelDecorativeFamily),
    LOBSTER("Lobster", R.font.lobster, "Decorative", LobsterFamily),
    // Bengali Font Library — 14 Uploaded Repository Fonts (app/src/main/assets/fonts/bengali/, proprietary licenses — see FONT_LICENSES.txt)
    FN_AHASAN_NILANJONA_REGULAR(
        displayName = "FN Ahasan Nilanjona Unicode",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "Regular",
        styleHint = "Regular",
        formatLabel = "OTF",
        assetPath = "fonts/bengali/FN Ahasan Nilanjona Unicode.otf",
        isItalicVariant = false
    ),
    FN_AHASAN_NILANJONA_ITALIC(
        displayName = "FN Ahasan Nilanjona Unicode",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "Regular",
        styleHint = "Italic",
        formatLabel = "OTF",
        assetPath = "fonts/bengali/FN Ahasan Nilanjona Unicode Italic.otf",
        isItalicVariant = true
    ),
    BAN_MAHFUZ_MARUF_REGULAR(
        displayName = "BAN Mahfuz Maruf",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "Regular",
        styleHint = "Regular",
        formatLabel = "TTF",
        assetPath = "fonts/bengali/FN Mahfuz Maruf.ttf",
        isItalicVariant = false
    ),
    BAN_MAHFUZ_MARUF_ITALIC(
        displayName = "BAN Mahfuz Maruf",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "Regular",
        styleHint = "Italic",
        formatLabel = "TTF",
        assetPath = "fonts/bengali/FN Mahfuz Maruf Italic.ttf",
        isItalicVariant = true
    ),
    FN_MAHIN_JATIYO_BANGLA_REGULAR(
        displayName = "FN Mahin Jatiyo Bangla",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "SemiBold",
        styleHint = "Regular",
        formatLabel = "TTF",
        assetPath = "fonts/bengali/FN Mahin Jatiyo Bangla Regular.ttf",
        isItalicVariant = false
    ),
    FN_MAHIN_JATIYO_BANGLA_ITALIC(
        displayName = "FN Mahin Jatiyo Bangla",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "SemiBold",
        styleHint = "Italic",
        formatLabel = "TTF",
        assetPath = "fonts/bengali/FN Mahin Jatiyo Bangla Italic.ttf",
        isItalicVariant = true
    ),
    FN_MAHIN_JATIYO_BANGLA_CONDENSED_REGULAR(
        displayName = "FN Mahin Jatiyo Bangla",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "Medium",
        styleHint = "Condensed Regular",
        formatLabel = "TTF",
        assetPath = "fonts/bengali/FN Mahin Jatiyo Bangla Condensed Regular.ttf",
        isItalicVariant = false
    ),
    FN_MAHIN_JATIYO_BANGLA_CONDENSED_ITALIC(
        displayName = "FN Mahin Jatiyo Bangla",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "Medium",
        styleHint = "Condensed Italic",
        formatLabel = "TTF",
        assetPath = "fonts/bengali/FN Mahin Jatiyo Bangla Condensed Italic.ttf",
        isItalicVariant = true
    ),
    FN_MAHIN_SAMEYA_REGULAR(
        displayName = "FN Mahin Sameya Unicode",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "Regular",
        styleHint = "Regular",
        formatLabel = "TTF",
        assetPath = "fonts/bengali/FN Mahin Sameya Unicode.ttf",
        isItalicVariant = false
    ),
    FN_MAHIN_SAMEYA_ITALIC(
        displayName = "FN Mahin Sameya Unicode",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "Regular",
        styleHint = "Italic",
        formatLabel = "TTF",
        assetPath = "fonts/bengali/FN Mahin Sameya Unicode Italic.ttf",
        isItalicVariant = true
    ),
    FN_ARAFAT_NOAKHALI_REGULAR(
        displayName = "FN Arafat Noakhali",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "Regular",
        styleHint = "Regular",
        formatLabel = "TTF",
        assetPath = "fonts/bengali/FNArafatNoakhali-Regular.ttf",
        isItalicVariant = false
    ),
    FN_ARAFAT_NOAKHALI_ITALIC(
        displayName = "FN Arafat Noakhali",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "Regular",
        styleHint = "Italic",
        formatLabel = "TTF",
        assetPath = "fonts/bengali/FNArafatNoakhali-Italic.ttf",
        isItalicVariant = true
    ),
    FN_SABINA_SHOROLIPI_REGULAR(
        displayName = "FN Sabina Shorolipi Bangla Unicode",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "Regular",
        styleHint = "Regular",
        formatLabel = "TTF",
        assetPath = "fonts/bengali/FN_ Sabina Shorolipi Bangla Unicode Regular.ttf",
        isItalicVariant = false
    ),
    FN_SABINA_SHOROLIPI_ITALIC(
        displayName = "FN Sabina Shorolipi Bangla Unicode",
        fontResId = 0,
        category = "Bengali",
        composeFamily = FontFamily.Default,
        sampleText = "আমি বাংলায় গান গাই",
        weightLabel = "Regular",
        styleHint = "Italic",
        formatLabel = "TTF",
        assetPath = "fonts/bengali/FN_ Sabina Shorolipi Bangla Unicode Italic.ttf",
        isItalicVariant = true
    ),
    // Hindi / Devanagari Font Library — Full Unicode GSUB/GPOS (SIL OFL-1.1)
    NOTO_SANS_DEVANAGARI("Noto Sans Devanagari", R.font.noto_sans_devanagari, "Hindi", NotoSansDevanagariFamily, "अ आ हिंदी संगीत मात्रा", "Regular", "Clean Sans"),
    NOTO_SERIF_DEVANAGARI("Noto Serif Devanagari", R.font.noto_serif_devanagari, "Hindi", NotoSerifDevanagariFamily, "अ आ हिंदी संगीत मात्रा", "Regular", "Editorial Serif"),
    MUKTA("Mukta", R.font.mukta, "Hindi", MuktaFamily, "अ आ हिंदी संगीत मात्रा", "Regular", "Balanced Sans"),
    HIND("Hind", R.font.hind, "Hindi", HindFamily, "अ आ हिंदी संगीत मात्रा", "Regular", "Modern UI"),
    TIRO_DEVANAGARI_HINDI("Tiro Devanagari Hindi", R.font.tiro_devanagari_hindi, "Hindi", TiroDevanagariHindiFamily, "अ आ हिंदी संगीत मात्रा", "Regular", "Classic Serif"),
    YATRA_ONE("Yatra One", R.font.yatra_one, "Hindi", YatraOneFamily, "अ आ हिंदी संगीत मात्रा", "Regular", "Bold Display"),
    ROZHA_ONE("Rozha One", R.font.rozha_one, "Hindi", RozhaOneFamily, "अ आ हिंदी संगीत मात्रा", "Regular", "Contrast Serif"),
    KHAND("Khand", R.font.khand, "Hindi", KhandFamily, "अ आ हिंदी संगीत मात्रा", "Regular", "Condensed"),
    KALAM("Kalam", R.font.kalam, "Hindi", KalamFamily, "अ आ हिंदी संगीत मात्रा", "Regular", "Handwritten"),
    GOTU("Gotu", R.font.gotu, "Hindi", GotuFamily, "अ आ हिंदी संगीत मात्रा", "Regular", "Warm Display"),
    // Curated TTF Expansion Pack (SIL OFL-1.1)
    DM_SERIF_DISPLAY("DM Serif Display", R.font.dm_serif_display, "Cinematic", DmSerifDisplayFamily, "Aa Lyric", "Regular", "Editorial Serif", "TTF"),
    FRAUNCES("Fraunces", R.font.fraunces, "Cinematic", FrauncesFamily, "Aa Lyric", "Regular", "Soft Serif", "TTF"),
    PLUS_JAKARTA_SANS("Plus Jakarta Sans", R.font.plus_jakarta_sans, "Modern", PlusJakartaSansFamily, "Aa Lyric", "Regular", "Clean Geometric", "TTF"),
    SORA("Sora", R.font.sora, "Modern", SoraFamily, "Aa Lyric", "Regular", "Tech Sans", "TTF"),
    BANGERS("Bangers", R.font.bangers, "Bold", BangersFamily, "Aa Lyric", "Regular", "Comic Impact", "TTF"),
    RUSSO_ONE("Russo One", R.font.russo_one, "Bold", RussoOneFamily, "Aa Lyric", "Regular", "Heavy Display", "TTF"),
    ALEX_BRUSH("Alex Brush", R.font.alex_brush, "Handwritten", AlexBrushFamily, "Aa Lyric", "Regular", "Brush Script", "TTF"),
    ALLURA("Allura", R.font.allura, "Handwritten", AlluraFamily, "Aa Lyric", "Regular", "Elegant Script", "TTF"),
    ORBITRON("Orbitron", R.font.orbitron, "Decorative", OrbitronFamily, "Aa Lyric", "Regular", "Sci-Fi", "TTF"),
    AUDIOWIDE("Audiowide", R.font.audiowide, "Decorative", AudiowideFamily, "Aa Lyric", "Regular", "Synthwave", "TTF"),
    MONOTON("Monoton", R.font.monoton, "Decorative", MonotonFamily, "Aa Lyric", "Regular", "Neon Retro", "TTF"),
    PERMANENT_MARKER("Permanent Marker", R.font.permanent_marker, "Handwritten", PermanentMarkerFamily, "Aa Lyric", "Regular", "Marker Brush", "TTF"),
    // Bundled OpenType CFF (.otf) Font Pack (SIL OFL-1.1)
    LEAGUE_SPARTAN("League Spartan", R.font.league_spartan, "OpenType OTF", LeagueSpartanOtfFamily, "Aa Lyric", "Bold", "Geometric Display", "OTF"),
    JUNCTION("Junction", R.font.junction, "OpenType OTF", JunctionOtfFamily, "Aa Lyric", "Bold", "Humanist Sans", "OTF"),
    OSTRICH_SANS("Ostrich Sans", R.font.ostrich_sans, "OpenType OTF", OstrichSansOtfFamily, "Aa Lyric", "Heavy", "Ultra Condensed", "OTF"),
    SOURCE_SERIF_4("Source Serif 4", R.font.source_serif_4, "OpenType OTF", SourceSerif4OtfFamily, "Aa Lyric", "Regular", "Editorial Serif", "OTF"),
    SOURCE_SANS_3("Source Sans 3", R.font.source_sans_3, "OpenType OTF", SourceSans3OtfFamily, "Aa Lyric", "Regular", "Studio Sans", "OTF"),
    SOURCE_CODE_PRO("Source Code Pro", R.font.source_code_pro, "OpenType OTF", SourceCodeProOtfFamily, "Aa Lyric", "Regular", "Monospace", "OTF")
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
    CURSIVE_SCRIPT("Cursive Script", "Flowing calligraphy accent like Lateee"),
    ASTERISK_DECORATIVE("Asterisk Accent", "Animated decorative asterisk motif & glow on *words*")
}

enum class BackgroundMode(val displayName: String) {
    SOLID("Solid Color"),
    ALTERNATING_DUO("2-Color Alternating")
}

enum class BackgroundAssignmentMode(
    val displayName: String,
    val description: String
) {
    INHERIT_PREVIOUS("Inherit Previous", "New blocks keep the previous block's background"),
    AUTO_ROTATION("Auto Rotate", "Cycle active slots automatically on each block"),
    MANUAL("Manual", "Assign backgrounds per block manually")
}

enum class BackgroundTransitionStyle(
    val displayName: String,
    val description: String
) {
    FADE("Fade", "Smooth opacity cross-dissolve"),
    SLIDE("Slide", "Directional horizontal push"),
    ZOOM("Zoom", "Centered scale & reveal transition"),
    BLUR("Blur", "Soft atmospheric defocus dissolve"),
    GLITCH("Glitch", "Digital horizontal slice flash")
}

val DEFAULT_BACKGROUND_SLOTS: List<Int> = listOf(
    0xFF260808.toInt(), // Slot 1: Deep Velvet Maroon
    0xFFF5EFE6.toInt(), // Slot 2: Warm Cream
    0xFF0A0A0A.toInt(), // Slot 3: Pure Noir Black
    0xFF1B263B.toInt()  // Slot 4: Midnight Navy
)

val DEFAULT_BACKGROUND_ACCENTS: List<Int> = listOf(
    0xFFD4AF37.toInt(), // Slot 1 Accent: Champagne Gold
    0xFF9E2A2B.toInt(), // Slot 2 Accent: Deep Velvet Crimson
    0xFF00E5FF.toInt(), // Slot 3 Accent: Electric Cyan
    0xFFFF9F1C.toInt()  // Slot 4 Accent: Warm Amber
)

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
    val endMs: Long,
    val backgroundSlotIndex: Int? = null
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
    val animationStyle: TextAnimationStyle = TextAnimationStyle.WORD_FADE_SMEAR,
    // Phase 2: Primary Lyric Typography Pro Controls
    val customPrimaryFontPath: String? = null,
    val customPrimaryFontName: String? = null,
    val primaryFontWeight: TextWeightOption = TextWeightOption.REGULAR,
    val primaryItalic: Boolean = false,
    val primaryLineSpacingMultiplier: Float = 1.32f,
    val primaryTextAlign: LyricTextAlign = LyricTextAlign.CENTER,
    val primaryOffsetXPercent: Float = 0f,
    val primaryOffsetYPercent: Float = 0f,
    val primaryOpacity: Float = 1f,
    val primaryRotationDeg: Float = 0f,
    val primaryScale: Float = 1f,
    val primaryGlowEnabled: Boolean = false,
    val primaryGlowIntensity: Float = 0.45f,
    val primaryGlowColorArgb: Int = 0xFFFFD166.toInt(),
    // Phase 2: Independent Highlight Typography Controls
    val customHighlightFontPath: String? = null,
    val customHighlightFontName: String? = null,
    val highlightWeight: TextWeightOption = TextWeightOption.BOLD,
    val highlightItalic: Boolean = false,
    val highlightLetterSpacingEm: Float = 0.02f,
    val highlightUseCustomStrokeColor: Boolean = false,
    val highlightStrokeColorArgb: Int = 0xFFF5EFE6.toInt(),
    val highlightShadowEnabled: Boolean = false,
    val highlightShadowIntensity: Float = 0.45f,
    val highlightShadowColorArgb: Int = 0x99000000.toInt(),
    val highlightGlowEnabled: Boolean = false,
    val highlightGlowIntensity: Float = 0.55f,
    val highlightGlowColorArgb: Int = 0xFFFFD166.toInt(),
    val highlightOffsetYPercent: Float = 0f,
    val highlightAlign: LyricTextAlign = LyricTextAlign.CENTER,
    // Phase 2: Additional Asterisk Highlight Motif Config
    val asteriskConfig: AsteriskHighlightConfig = AsteriskHighlightConfig(),
    // Phase 2: Kinetic Typography Engine Config (Entrance / Continuous / Exit)
    val kinetic: KineticTextConfig = KineticTextConfig()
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
    val safePaddingPercent: Float = 0.11f,
    // Phase 1: Advanced Multi-Background System (backward-compatible defaults)
    val activeBackgroundCount: Int = 2,
    val backgroundSlots: List<Int> = DEFAULT_BACKGROUND_SLOTS,
    val recentColors: List<Int> = emptyList(),
    val bgAssignmentMode: BackgroundAssignmentMode = BackgroundAssignmentMode.AUTO_ROTATION,
    val bgTransitionEnabled: Boolean = false,
    val bgTransitionStyle: BackgroundTransitionStyle = BackgroundTransitionStyle.FADE,
    val bgTransitionDurationMs: Long = 350L,
    // Phase 2.5: Optional Independent Per-Background Accent Colours (backward-compatible defaults)
    val backgroundAccentEnabled: List<Boolean> = listOf(false, false, false, false),
    val backgroundAccentColors: List<Int> = DEFAULT_BACKGROUND_ACCENTS,
    val recentAccentColors: List<Int> = emptyList()
) {
    val clampedBackgroundCount: Int
        get() = activeBackgroundCount.coerceIn(2, 4)

    fun normalizedSlots(): List<Int> {
        return List(4) { idx ->
            when {
                idx < backgroundSlots.size -> backgroundSlots[idx]
                idx == 0 -> primaryBgArgb
                idx == 1 -> secondaryBgArgb
                else -> DEFAULT_BACKGROUND_SLOTS[idx]
            }
        }
    }

    fun slotColor(index: Int): Int {
        val safeIdx = index.coerceIn(0, 3)
        return when {
            safeIdx < backgroundSlots.size -> backgroundSlots[safeIdx]
            safeIdx == 0 -> primaryBgArgb
            safeIdx == 1 -> secondaryBgArgb
            else -> DEFAULT_BACKGROUND_SLOTS[safeIdx]
        }
    }

    fun isSlotAccentEnabled(index: Int): Boolean {
        val safeIdx = index.coerceIn(0, 3)
        return backgroundAccentEnabled.getOrElse(safeIdx) { false }
    }

    fun slotAccentColor(index: Int): Int {
        val safeIdx = index.coerceIn(0, 3)
        return backgroundAccentColors.getOrElse(safeIdx) { DEFAULT_BACKGROUND_ACCENTS[safeIdx] }
    }

    fun normalizedAccentEnabled(): List<Boolean> = List(4) { isSlotAccentEnabled(it) }

    fun normalizedAccentColors(): List<Int> = List(4) { slotAccentColor(it) }
}

data class AudioTrackInfo(
    val uriString: String? = null,
    val displayName: String? = null,
    val durationMs: Long = 16000L,
    val waveformPeaks: List<Float> = emptyList(),
    val isExtractingWaveform: Boolean = false,
    // Phase 3 real PCM band analysis & beat timestamps (empty when no audio is loaded)
    val bassPeaks: List<Float> = emptyList(),
    val midPeaks: List<Float> = emptyList(),
    val treblePeaks: List<Float> = emptyList(),
    val beatTimesMs: List<Long> = emptyList()
) {
    val hasRealAudioAnalysis: Boolean
        get() = !uriString.isNullOrBlank() && waveformPeaks.isNotEmpty()
}

data class LyricProjectState(
    val projectTitle: String = "Rainy Velvet",
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.SQUARE_1_1,
    val audio: AudioTrackInfo = AudioTrackInfo(),
    val blocks: List<LyricBlock> = defaultStarterBlocks(),
    val typography: TypographyStyle = TypographyStyle(),
    val visual: VisualStyle = VisualStyle(),
    val importedFonts: List<ImportedFontRecord> = emptyList(),
    // Phase 3 additive particle & visual effects state (safe empty default for older projects)
    val effects: ProjectEffectsState = ProjectEffectsState()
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
    EFFECTS("Effects"),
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

/**
 * Deterministically resolves the effective active background slot index (0..activeCount-1)
 * for every lyric block, sorted chronologically by startMs.
 *
 * Manual overrides (block.backgroundSlotIndex != null) ALWAYS win regardless of assignment mode.
 */
fun resolveBlockBackgroundSlots(
    blocks: List<LyricBlock>,
    visual: VisualStyle
): Map<String, Int> {
    if (blocks.isEmpty()) return emptyMap()
    val sorted = blocks.sortedBy { it.startMs }
    val activeCount = visual.clampedBackgroundCount
    val result = HashMap<String, Int>(sorted.size)

    if (visual.backgroundMode == BackgroundMode.SOLID) {
        sorted.forEach { block ->
            val explicit = block.backgroundSlotIndex?.coerceIn(0, activeCount - 1)
            result[block.id] = explicit ?: 0
        }
        return result
    }

    var previousSlot = 0
    sorted.forEachIndexed { index, block ->
        val manual = block.backgroundSlotIndex
        val resolved = when {
            manual != null -> manual.coerceIn(0, activeCount - 1)
            visual.bgAssignmentMode == BackgroundAssignmentMode.AUTO_ROTATION -> index % activeCount
            visual.bgAssignmentMode == BackgroundAssignmentMode.INHERIT_PREVIOUS -> previousSlot
            else -> previousSlot // MANUAL mode leaves unassigned blocks on previous slot
        }
        result[block.id] = resolved
        previousSlot = resolved
    }
    return result
}

fun formatHexColor(argb: Int): String = String.format("#%06X", 0xFFFFFF and argb)

fun parseHexColor(input: String): Int? {
    val cleaned = input.trim().removePrefix("#").uppercase()
    if (cleaned.length != 6) return null
    val rgb = cleaned.toLongOrNull(16) ?: return null
    return (0xFF000000L or rgb).toInt()
}

fun addRecentColor(existing: List<Int>, colorArgb: Int, maxEntries: Int = 12): List<Int> {
    val opaque = (0xFF000000.toInt() or (colorArgb and 0x00FFFFFF))
    return (listOf(opaque) + existing.filterNot { (it and 0x00FFFFFF) == (opaque and 0x00FFFFFF) })
        .take(maxEntries)
}

fun colorLuminance(colorArgb: Int): Float {
    val r = (colorArgb shr 16) and 0xFF
    val g = (colorArgb shr 8) and 0xFF
    val b = colorArgb and 0xFF
    return (0.299f * r + 0.587f * g + 0.114f * b) / 255f
}

fun resolveContrastTextArgb(bgArgb: Int): Int {
    return if (colorLuminance(bgArgb) > 0.52f) 0xFF1A1012.toInt() else 0xFFF5EFE6.toInt()
}

fun formatActiveRotationCycle(activeCount: Int): String {
    val count = activeCount.coerceIn(2, 4)
    return (1..count).joinToString(" → ") + " → 1"
}

/**
 * Returns true if the text contains complex Indic script code points (Bengali or Devanagari/Hindi)
 * that require intact word-level HarfBuzz shaping for conjuncts, vowel signs, and matras.
 */
fun containsComplexIndicScript(text: String): Boolean {
    for (ch in text) {
        val code = ch.code
        if (code in 0x0900..0x097F || // Devanagari (Hindi)
            code in 0x0980..0x09FF || // Bengali
            code in 0x1CD0..0x1CFF || // Vedic Extensions
            code in 0xA8E0..0xA8FF || // Devanagari Extended
            code == 0x200C ||         // ZWNJ
            code == 0x200D            // ZWJ
        ) {
            return true
        }
    }
    return false
}
