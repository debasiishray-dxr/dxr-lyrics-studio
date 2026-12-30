package com.example.ui.theme

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import java.util.concurrent.ConcurrentHashMap

val MontserratFamily = FontFamily(Font(R.font.montserrat, FontWeight.Normal))
val PlayfairFamily = FontFamily(Font(R.font.playfair_display, FontWeight.Normal))
val CinzelFamily = FontFamily(Font(R.font.cinzel, FontWeight.Normal))
val GreatVibesFamily = FontFamily(Font(R.font.great_vibes, FontWeight.Normal))
val OswaldFamily = FontFamily(Font(R.font.oswald, FontWeight.Normal))
val BebasNeueFamily = FontFamily(Font(R.font.bebas_neue, FontWeight.Normal))
val DancingScriptFamily = FontFamily(Font(R.font.dancing_script, FontWeight.Normal))
val JetBrainsMonoFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))

// Phase 2 Expanded Typography Collection
val PoppinsFamily = FontFamily(Font(R.font.poppins, FontWeight.Normal))
val SpaceGroteskFamily = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
val OutfitFamily = FontFamily(Font(R.font.outfit, FontWeight.Normal))
val SyneFamily = FontFamily(Font(R.font.syne, FontWeight.Normal))
val CormorantGaramondFamily = FontFamily(Font(R.font.cormorant_garamond, FontWeight.Normal))
val BodoniModaFamily = FontFamily(Font(R.font.bodoni_moda, FontWeight.Normal))
val LibreBaskervilleFamily = FontFamily(Font(R.font.libre_baskerville, FontWeight.Normal))
val InterFamily = FontFamily(Font(R.font.inter, FontWeight.Normal))
val DmSansFamily = FontFamily(Font(R.font.dm_sans, FontWeight.Normal))
val PacificoFamily = FontFamily(Font(R.font.pacifico, FontWeight.Normal))
val SacramentoFamily = FontFamily(Font(R.font.sacramento, FontWeight.Normal))
val CaveatFamily = FontFamily(Font(R.font.caveat, FontWeight.Normal))
val SatisfyFamily = FontFamily(Font(R.font.satisfy, FontWeight.Normal))
val AntonFamily = FontFamily(Font(R.font.anton, FontWeight.Normal))
val ArchivoBlackFamily = FontFamily(Font(R.font.archivo_black, FontWeight.Normal))
val RighteousFamily = FontFamily(Font(R.font.righteous, FontWeight.Normal))
val BarlowCondensedFamily = FontFamily(Font(R.font.barlow_condensed, FontWeight.Normal))
val TekoFamily = FontFamily(Font(R.font.teko, FontWeight.Normal))
val AbrilFatfaceFamily = FontFamily(Font(R.font.abril_fatface, FontWeight.Normal))
val CinzelDecorativeFamily = FontFamily(Font(R.font.cinzel_decorative, FontWeight.Normal))
val LobsterFamily = FontFamily(Font(R.font.lobster, FontWeight.Normal))

private val composeAssetFontCache = ConcurrentHashMap<String, FontFamily>()

/**
 * Loads and caches a Compose FontFamily directly from app assets (e.g. "fonts/bengali/...")
 * so UI font previews render the exact bundled font file with zero per-recomposition reloads.
 */
fun loadAssetComposeFontFamily(
    context: Context,
    assetPath: String,
    weight: FontWeight = FontWeight.Normal,
    style: FontStyle = FontStyle.Normal
): FontFamily {
    val cacheKey = "${assetPath}_${weight.weight}_$style"
    return composeAssetFontCache.getOrPut(cacheKey) {
        FontFamily(
            Font(
                path = assetPath,
                assetManager = context.assets,
                weight = weight,
                style = style
            )
        )
    }
}

// Phase 2.5 Hindi (Devanagari) Font Library (preserved unchanged)
val NotoSansDevanagariFamily = FontFamily(Font(R.font.noto_sans_devanagari, FontWeight.Normal))
val NotoSerifDevanagariFamily = FontFamily(Font(R.font.noto_serif_devanagari, FontWeight.Normal))
val MuktaFamily = FontFamily(Font(R.font.mukta, FontWeight.Normal))
val HindFamily = FontFamily(Font(R.font.hind, FontWeight.Normal))
val TiroDevanagariHindiFamily = FontFamily(Font(R.font.tiro_devanagari_hindi, FontWeight.Normal))

// Quality Upgrade Expanded Hindi (Devanagari) Full-Unicode Font Library (preserved unchanged)
val YatraOneFamily = FontFamily(Font(R.font.yatra_one, FontWeight.Normal))
val RozhaOneFamily = FontFamily(Font(R.font.rozha_one, FontWeight.Normal))
val KhandFamily = FontFamily(Font(R.font.khand, FontWeight.Normal))
val KalamFamily = FontFamily(Font(R.font.kalam, FontWeight.Normal))
val GotuFamily = FontFamily(Font(R.font.gotu, FontWeight.Normal))

// Curated TTF Expansion Pack
val DmSerifDisplayFamily = FontFamily(Font(R.font.dm_serif_display, FontWeight.Normal))
val FrauncesFamily = FontFamily(Font(R.font.fraunces, FontWeight.Normal))
val PlusJakartaSansFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val SoraFamily = FontFamily(Font(R.font.sora, FontWeight.Normal))
val BangersFamily = FontFamily(Font(R.font.bangers, FontWeight.Normal))
val RussoOneFamily = FontFamily(Font(R.font.russo_one, FontWeight.Normal))
val AlexBrushFamily = FontFamily(Font(R.font.alex_brush, FontWeight.Normal))
val AlluraFamily = FontFamily(Font(R.font.allura, FontWeight.Normal))
val OrbitronFamily = FontFamily(Font(R.font.orbitron, FontWeight.Normal))
val AudiowideFamily = FontFamily(Font(R.font.audiowide, FontWeight.Normal))
val MonotonFamily = FontFamily(Font(R.font.monoton, FontWeight.Normal))
val PermanentMarkerFamily = FontFamily(Font(R.font.permanent_marker, FontWeight.Normal))

// Bundled OpenType CFF (.otf) Font Pack
val LeagueSpartanOtfFamily = FontFamily(Font(R.font.league_spartan, FontWeight.Bold))
val JunctionOtfFamily = FontFamily(Font(R.font.junction, FontWeight.Bold))
val OstrichSansOtfFamily = FontFamily(Font(R.font.ostrich_sans, FontWeight.Black))
val SourceSerif4OtfFamily = FontFamily(Font(R.font.source_serif_4, FontWeight.Normal))
val SourceSans3OtfFamily = FontFamily(Font(R.font.source_sans_3, FontWeight.Normal))
val SourceCodeProOtfFamily = FontFamily(Font(R.font.source_code_pro, FontWeight.Normal))

val StudioTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlayfairFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    titleLarge = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.2.sp
    ),
    titleMedium = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp
    ),
    titleSmall = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp
    ),
    labelMedium = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp
    )
)
