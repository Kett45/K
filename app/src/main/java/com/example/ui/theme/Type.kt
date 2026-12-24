package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppFontStyle

// Classic bundled font families (Cairo + Plus Jakarta Sans)
val CairoFontFamily = FontFamily(
    Font(R.font.cairo, FontWeight.Normal),
    Font(R.font.cairo, FontWeight.Medium),
    Font(R.font.cairo, FontWeight.SemiBold),
    Font(R.font.cairo, FontWeight.Bold)
)

val ClassicDisplayFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

// Artistic bundled font families inspired by Cool Jazz & MT Bustani (Baloo Bhaijaan 2 + Patrick Hand)
val BalooBhaijaanFontFamily = FontFamily(
    Font(R.font.baloo_bhaijaan_2, FontWeight.Normal),
    Font(R.font.baloo_bhaijaan_2, FontWeight.Medium),
    Font(R.font.baloo_bhaijaan_2, FontWeight.SemiBold),
    Font(R.font.baloo_bhaijaan_2, FontWeight.Bold)
)

val PatrickHandFontFamily = FontFamily(
    Font(R.font.patrick_hand, FontWeight.Normal),
    Font(R.font.patrick_hand, FontWeight.Medium),
    Font(R.font.patrick_hand, FontWeight.SemiBold),
    Font(R.font.patrick_hand, FontWeight.Bold)
)

val LocalDisplayFontFamily = staticCompositionLocalOf<FontFamily> { PatrickHandFontFamily }

// Reactive numeric/clock/badge font family that updates automatically when user switches AppFontStyle.
val DisplayFontFamily: FontFamily
    @Composable get() = LocalDisplayFontFamily.current

// Backwards-compatible alias for pure numeric badges across screens
val FredokaFontFamily: FontFamily
    @Composable get() = LocalDisplayFontFamily.current

private val NoFontPadding = PlatformTextStyle(includeFontPadding = false)

private fun buildAdatyTypography(bodyFont: FontFamily): Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = bodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.2).sp,
        platformStyle = NoFontPadding
    ),
    headlineMedium = TextStyle(
        fontFamily = bodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.1).sp,
        platformStyle = NoFontPadding
    ),
    headlineSmall = TextStyle(
        fontFamily = bodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.5.sp,
        lineHeight = 25.sp,
        platformStyle = NoFontPadding
    ),
    titleLarge = TextStyle(
        fontFamily = bodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.5.sp,
        lineHeight = 24.sp,
        platformStyle = NoFontPadding
    ),
    titleMedium = TextStyle(
        fontFamily = bodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        platformStyle = NoFontPadding
    ),
    titleSmall = TextStyle(
        fontFamily = bodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
        platformStyle = NoFontPadding
    ),
    bodyLarge = TextStyle(
        fontFamily = bodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 22.sp,
        platformStyle = NoFontPadding
    ),
    bodyMedium = TextStyle(
        fontFamily = bodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
        platformStyle = NoFontPadding
    ),
    bodySmall = TextStyle(
        fontFamily = bodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        platformStyle = NoFontPadding
    ),
    labelLarge = TextStyle(
        fontFamily = bodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
        platformStyle = NoFontPadding
    ),
    labelMedium = TextStyle(
        fontFamily = bodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        platformStyle = NoFontPadding
    ),
    labelSmall = TextStyle(
        fontFamily = bodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        platformStyle = NoFontPadding
    )
)

val ArtisticTypography: Typography = buildAdatyTypography(BalooBhaijaanFontFamily)
val ClassicTypography: Typography = buildAdatyTypography(CairoFontFamily)

fun typographyFor(fontStyle: AppFontStyle): Typography = when (fontStyle) {
    AppFontStyle.ARTISTIC -> ArtisticTypography
    AppFontStyle.CLASSIC -> ClassicTypography
}

fun displayFontFor(fontStyle: AppFontStyle): FontFamily = when (fontStyle) {
    AppFontStyle.ARTISTIC -> PatrickHandFontFamily
    AppFontStyle.CLASSIC -> ClassicDisplayFontFamily
}
