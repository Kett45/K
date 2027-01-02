package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.AppFontStyle
import com.example.data.ThemeMode

data class AdatyExtendedColors(
    val isDark: Boolean,
    val fridayBg: Color,
    val fridayBorder: Color,
    val fridayText: Color,
    val goodDayBg: Color,
    val goodDayFg: Color,
    val mixedDayBg: Color,
    val mixedDayFg: Color,
    val badDayBg: Color,
    val badDayFg: Color,
    val checkedCellBg: Color,
    val checkedCellFg: Color,
    val subtleCard: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroGlow: Color,
    val emeraldAccent: Color,
    val emeraldSoft: Color
)

private val LightExtendedColors = AdatyExtendedColors(
    isDark = false,
    fridayBg = FridayGoldLight,
    fridayBorder = FridayGoldBorderLight,
    fridayText = FridayGoldTextLight,
    goodDayBg = MintSuccessSoft,
    goodDayFg = MintSuccess,
    mixedDayBg = AmberMixedSoft,
    mixedDayFg = Color(0xFFB26A00),
    badDayBg = CoralBadSoft,
    badDayFg = CoralBad,
    checkedCellBg = CheckedCellBgLight,
    checkedCellFg = CheckedCellFgLight,
    subtleCard = PorcelainSubtle,
    heroStart = HeroNavyStartLight,
    heroEnd = HeroNavyEndLight,
    heroGlow = HeroEmeraldGlowLight,
    emeraldAccent = EmeraldAccentLight,
    emeraldSoft = EmeraldSoftLight
)

private val DarkExtendedColors = AdatyExtendedColors(
    isDark = true,
    fridayBg = FridayGoldDark,
    fridayBorder = FridayGoldBorderDark,
    fridayText = FridayGoldTextDark,
    goodDayBg = MintSuccessDark,
    goodDayFg = EmeraldAccentDark,
    mixedDayBg = AmberMixedDark,
    mixedDayFg = Color(0xFFFFD740),
    badDayBg = CoralBadDark,
    badDayFg = Color(0xFFFF5252),
    checkedCellBg = CheckedCellBgDark,
    checkedCellFg = CheckedCellFgDark,
    subtleCard = ObsidianElevated,
    heroStart = HeroNavyStartDark,
    heroEnd = HeroNavyEndDark,
    heroGlow = HeroEmeraldGlowDark,
    emeraldAccent = EmeraldAccentDark,
    emeraldSoft = EmeraldContainerDark
)

val LocalAdatyColors = staticCompositionLocalOf { DarkExtendedColors }

private val AdatyLightColorScheme = lightColorScheme(
    primary = NavyPrimaryLight,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = NavyContainerLight,
    onPrimaryContainer = NavyOnContainerLight,
    secondary = EmeraldAccentLight,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = EmeraldSoftLight,
    onSecondaryContainer = EmeraldOnContainerLight,
    tertiary = NeonPurpleLight,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = NeonPurpleContainerLight,
    onTertiaryContainer = NeonPurpleOnContainerLight,
    background = PorcelainBg,
    onBackground = SlateInk,
    surface = PorcelainSurface,
    onSurface = SlateInk,
    surfaceVariant = PorcelainSubtle,
    onSurfaceVariant = SlateMuted,
    outline = PorcelainOutline,
    outlineVariant = PorcelainOutlineSubtle,
    error = CoralBad,
    onError = Color(0xFFFFFFFF),
    errorContainer = CoralBadSoft,
    onErrorContainer = Color(0xFF7F0019)
)

private val AdatyDarkColorScheme = darkColorScheme(
    primary = SapphirePrimaryDark,
    onPrimary = SapphireOnPrimaryDark,
    primaryContainer = SapphireContainerDark,
    onPrimaryContainer = SapphireOnContainerDark,
    secondary = EmeraldAccentDark,
    onSecondary = EmeraldOnSecondaryDark,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = EmeraldOnContainerDark,
    tertiary = NeonPurpleDark,
    onTertiary = NeonPurpleOnDark,
    tertiaryContainer = NeonPurpleContainerDark,
    onTertiaryContainer = NeonPurpleOnContainerDark,
    background = ObsidianBg,
    onBackground = FrostLight,
    surface = ObsidianSurface,
    onSurface = FrostLight,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = FrostMuted,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = Color(0xFFFF5252),
    onError = Color(0xFF330009),
    errorContainer = CoralBadDark,
    onErrorContainer = Color(0xFFFFDADE)
)

private val AdatyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun AdatyTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    fontStyle: AppFontStyle = AppFontStyle.ARTISTIC,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowInsetsControllerCompat(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val colorScheme = if (isDark) AdatyDarkColorScheme else AdatyLightColorScheme
    val extendedColors = if (isDark) DarkExtendedColors else LightExtendedColors
    val displayFont = displayFontFor(fontStyle)
    val typography = typographyFor(fontStyle)

    CompositionLocalProvider(
        LocalAdatyColors provides extendedColors,
        LocalDisplayFontFamily provides displayFont
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AdatyShapes,
            content = content
        )
    }
}
