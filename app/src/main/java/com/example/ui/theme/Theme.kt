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
    fridayBg = FridayGoldLight,
    fridayBorder = FridayGoldBorderLight,
    fridayText = FridayGoldTextLight,
    goodDayBg = MintSuccessSoft,
    goodDayFg = MintSuccess,
    mixedDayBg = AmberMixedSoft,
    mixedDayFg = Color(0xFFB45309),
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
    fridayBg = FridayGoldDark,
    fridayBorder = FridayGoldBorderDark,
    fridayText = FridayGoldTextDark,
    goodDayBg = MintSuccessDark,
    goodDayFg = EmeraldAccentDark,
    mixedDayBg = AmberMixedDark,
    mixedDayFg = Color(0xFFFBBF24),
    badDayBg = CoralBadDark,
    badDayFg = Color(0xFFF87171),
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
    onPrimary = Color.White,
    primaryContainer = NavyContainerLight,
    onPrimaryContainer = NavyOnContainerLight,
    secondary = EmeraldAccentLight,
    onSecondary = Color.White,
    secondaryContainer = EmeraldSoftLight,
    onSecondaryContainer = EmeraldOnContainerLight,
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF075985),
    background = PorcelainBg,
    onBackground = SlateInk,
    surface = PorcelainSurface,
    onSurface = SlateInk,
    surfaceVariant = PorcelainSubtle,
    onSurfaceVariant = SlateMuted,
    outline = PorcelainOutline,
    outlineVariant = PorcelainOutlineSubtle,
    error = CoralBad,
    onError = Color.White,
    errorContainer = CoralBadSoft,
    onErrorContainer = Color(0xFF991B1B)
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
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF082F49),
    tertiaryContainer = Color(0xFF0C4A6E),
    onTertiaryContainer = Color(0xFFE0F2FE),
    background = ObsidianBg,
    onBackground = FrostLight,
    surface = ObsidianSurface,
    onSurface = FrostLight,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = FrostMuted,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = CoralBadDark,
    onErrorContainer = Color(0xFFFECACA)
)

private val AdatyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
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
