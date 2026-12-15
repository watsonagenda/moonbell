package io.github.watsonagenda.moonbell.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.sp
import io.github.watsonagenda.moonbell.R

/**
 * Instrument Serif carries the "evening edition" mood — used for big numerals and
 * display headings. Manrope does the quiet UI work.
 */
val SerifFamily = FontFamily(
    Font(R.font.instrument_serif, weight = FontWeight.Normal, style = FontStyle.Normal),
    Font(R.font.instrument_serif_italic, weight = FontWeight.Normal, style = FontStyle.Italic),
)

/**
 * Chinese display serif: a GB2312 level-1 subset (3755 common characters plus the
 * ASCII and CJK punctuation the copy uses) of Noto Serif SC, OFL licensed. Android
 * ships no CJK serif, so without bundling one the Chinese headlines fall back to
 * the platform's sans CJK face and the serif hierarchy only exists in English.
 * The subset costs ~1.5 MB; `docs/DESIGN.md` records how to regenerate it.
 */
val CjkSerifFamily = FontFamily(
    Font(R.font.noto_serif_sc, weight = FontWeight.Normal, style = FontStyle.Normal),
)

private fun manrope(weight: Int) = Font(
    resId = R.font.manrope,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val SansFamily = FontFamily(
    manrope(400),
    manrope(500),
    manrope(600),
    manrope(700),
    manrope(800),
)

val MoonbellTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = SerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 84.sp,
        lineHeight = 88.sp,
        letterSpacing = (-2).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = SerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 58.sp,
        lineHeight = 62.sp,
        letterSpacing = (-1).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = SerifFamily,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = SerifFamily,
        fontSize = 34.sp,
        lineHeight = 40.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = SerifFamily,
        fontSize = 27.sp,
        lineHeight = 33.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = SansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = SansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = SansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = SansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = SansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = SansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = SansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = SansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.3.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = SansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.5.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = SansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp,
    ),
)

/** The five display roles re-pointed at the bundled CJK serif. */
private val MoonbellTypographyZh = MoonbellTypography.copy(
    displayLarge = MoonbellTypography.displayLarge.copy(fontFamily = CjkSerifFamily),
    displayMedium = MoonbellTypography.displayMedium.copy(fontFamily = CjkSerifFamily),
    displaySmall = MoonbellTypography.displaySmall.copy(fontFamily = CjkSerifFamily),
    headlineLarge = MoonbellTypography.headlineLarge.copy(fontFamily = CjkSerifFamily),
    headlineMedium = MoonbellTypography.headlineMedium.copy(fontFamily = CjkSerifFamily),
)

/**
 * Display serif follows the script: Chinese needs the bundled CJK subset, every
 * other language keeps Instrument Serif. Pure mapping so a JVM test can hold it.
 */
fun displaySerifFamily(language: String): FontFamily =
    if (language == "zh") CjkSerifFamily else SerifFamily

/**
 * Locale-aware typography. Body and label styles stay on Manrope either way; only
 * the display roles switch to the script's serif.
 */
@Composable
fun moonbellTypography(): Typography =
    if (Locale.current.language == "zh") MoonbellTypographyZh else MoonbellTypography
