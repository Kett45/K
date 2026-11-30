package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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
    mixedDayFg = Color(0xFF966224),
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
    mixedDayFg = Color(0xFFE0B472),
    badDayBg = CoralBadDark,
    badDayFg = Color(0xFFDC887E),
    checkedCellBg = CheckedCellBgDark,
    checkedCellFg = CheckedCellFgDark,
    subtleCard = ObsidianElevated,
    heroStart = HeroNavyStartDark,
    heroEnd = HeroNavyEndDark,
    heroGlow = HeroEmeraldGlowDark,
    emeraldAccent = EmeraldAccentDark,
    emeraldSoft = EmeraldContainerDark
)

val LocalAdatyColors = staticCompositionLocalOf { LightExtendedColors }

private val AdatyLightColorScheme = lightColorScheme(
    primary = NavyPrimaryLight,
    onPrimary = Color(0xFFFCFBF8),
    primaryContainer = NavyContainerLight,
    onPrimaryContainer = NavyOnContainerLight,
    secondary = EmeraldAccentLight,
    onSecondary = Color(0xFFFCFBF8),
    secondaryContainer = EmeraldSoftLight,
    onSecondaryContainer = EmeraldOnContainerLight,
    tertiary = Color(0xFF8C6D53),
    onTertiary = Color(0xFFFCFBF8),
    tertiaryContainer = Color(0xFFF0E6DA),
    onTertiaryContainer = Color(0xFF523D2B),
    background = PorcelainBg,
    onBackground = SlateInk,
    surface = PorcelainSurface,
    onSurface = SlateInk,
    surfaceVariant = PorcelainSubtle,
    onSurfaceVariant = SlateMuted,
    outline = PorcelainOutline,
    outlineVariant = PorcelainOutlineSubtle,
    error = CoralBad,
    onError = Color(0xFFFCFBF8),
    errorContainer = CoralBadSoft,
    onErrorContainer = Color(0xFF7A342D)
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
    tertiary = Color(0xFFC8A88A),
    onTertiary = Color(0xFF2E2218),
    tertiaryContainer = Color(0xFF3E3024),
    onTertiaryContainer = Color(0xFFF0E2D2),
    background = ObsidianBg,
    onBackground = FrostLight,
    surface = ObsidianSurface,
    onSurface = FrostLight,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = FrostMuted,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = Color(0xFFDC887E),
    onError = Color(0xFF3B1916),
    errorContainer = CoralBadDark,
    onErrorContainer = Color(0xFFF5CFCB)
)

private val AdatyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AdatyTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) AdatyDarkColorScheme else AdatyLightColorScheme
    val extendedColors = if (isDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalAdatyColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AdatyTypography,
            shapes = AdatyShapes,
            content = content
        )
    }
}
