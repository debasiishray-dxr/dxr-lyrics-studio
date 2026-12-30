package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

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

// Phase 2.5 Bengali & Hindi (Devanagari) Font Libraries
val NotoSansBengaliFamily = FontFamily(Font(R.font.noto_sans_bengali, FontWeight.Normal))
val NotoSerifBengaliFamily = FontFamily(Font(R.font.noto_serif_bengali, FontWeight.Normal))
val HindSiliguriFamily = FontFamily(Font(R.font.hind_siliguri, FontWeight.Normal))
val AnekBanglaFamily = FontFamily(Font(R.font.anek_bangla, FontWeight.Normal))
val BalooDa2Family = FontFamily(Font(R.font.baloo_da_2, FontWeight.Normal))
val NotoSansDevanagariFamily = FontFamily(Font(R.font.noto_sans_devanagari, FontWeight.Normal))
val NotoSerifDevanagariFamily = FontFamily(Font(R.font.noto_serif_devanagari, FontWeight.Normal))
val MuktaFamily = FontFamily(Font(R.font.mukta, FontWeight.Normal))
val HindFamily = FontFamily(Font(R.font.hind, FontWeight.Normal))
val TiroDevanagariHindiFamily = FontFamily(Font(R.font.tiro_devanagari_hindi, FontWeight.Normal))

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
