package com.example.ui.wellbeing

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LocalAdatyColors

/**
 * Calm, focus-inducing blue palette grounded in color psychology.
 * Desaturated slate-leaning blues reduce eye glare and support sustained focus
 * while keeping WCAG AA/AAA text contrast in both Light and Dark modes.
 */
@Immutable
data class WellbeingPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val borderAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val bluePrimary: Color,
    val onBluePrimary: Color,
    val blueMid: Color,
    val blueContainer: Color,
    val onBlueContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroText: Color,
    val heroTextMuted: Color,
    val heroChipBg: Color,
    val tealAccent: Color,
    val onTealAccent: Color,
    val slateNeutral: Color,
    val distractingMuted: Color,
    val onDistractingMuted: Color,
    val warningBg: Color,
    val warningFg: Color,
    val positiveBg: Color,
    val positiveFg: Color,
    val chartSeries: List<Color>,
    val heatmapBase: Color,
    val heatmapEmpty: Color
)

private val LightWellbeingPalette = WellbeingPalette(
    isDark = false,
    background = Color(0xFFF4F7F9),
    surface = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFEDF3F7),
    border = Color(0xFFCBD5E1),
    borderAccent = Color(0xFF7DD3FC),
    textPrimary = Color(0xFF1E293B),
    textSecondary = Color(0xFF475569),
    bluePrimary = Color(0xFF0369A1),
    onBluePrimary = Color(0xFFFFFFFF),
    blueMid = Color(0xFF0284C7),
    blueContainer = Color(0xFFE0F2FE),
    onBlueContainer = Color(0xFF0C4A6E),
    heroStart = Color(0xFF0C4A6E),
    heroEnd = Color(0xFF0369A1),
    heroText = Color(0xFFFFFFFF),
    heroTextMuted = Color(0xFFDBEAFE),
    heroChipBg = Color(0x24FFFFFF),
    tealAccent = Color(0xFF0D9488),
    onTealAccent = Color(0xFFFFFFFF),
    slateNeutral = Color(0xFF64748B),
    distractingMuted = Color(0xFFBE123C),
    onDistractingMuted = Color(0xFFFFFFFF),
    warningBg = Color(0xFFFEF3C7),
    warningFg = Color(0xFF92400E),
    positiveBg = Color(0xFFCCFBF1),
    positiveFg = Color(0xFF0F766E),
    chartSeries = listOf(
        Color(0xFF0369A1), // Deep horizon blue
        Color(0xFF0284C7), // Serene cerulean
        Color(0xFF0D9488), // Calm balanced teal
        Color(0xFF38BDF8), // Soft sky blue
        Color(0xFF64748B), // Muted steel
        Color(0xFF94A3B8)  // Cool slate (other)
    ),
    heatmapBase = Color(0xFF0284C7),
    heatmapEmpty = Color(0xFFE6EEF4)
)

private val DarkWellbeingPalette = WellbeingPalette(
    isDark = true,
    background = Color(0xFF0F172A),
    surface = Color(0xFF162033),
    surfaceSubtle = Color(0xFF1E2C44),
    border = Color(0xFF24344D),
    borderAccent = Color(0xFF1E4D7B),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF94A3B8),
    bluePrimary = Color(0xFF38BDF8),
    onBluePrimary = Color(0xFF0F172A),
    blueMid = Color(0xFF0EA5E9),
    blueContainer = Color(0xFF1B2D45),
    onBlueContainer = Color(0xFFBAE6FD),
    heroStart = Color(0xFF0C2340),
    heroEnd = Color(0xFF123458),
    heroText = Color(0xFFF1F5F9),
    heroTextMuted = Color(0xFFCBD5E1),
    heroChipBg = Color(0x1AFFFFFF),
    tealAccent = Color(0xFF2DD4BF),
    onTealAccent = Color(0xFF0F172A),
    slateNeutral = Color(0xFF64748B),
    distractingMuted = Color(0xFFFB7185),
    onDistractingMuted = Color(0xFF0F172A),
    warningBg = Color(0xFF33250A),
    warningFg = Color(0xFFFCD34D),
    positiveBg = Color(0xFF0F2F2E),
    positiveFg = Color(0xFF5EEAD4),
    chartSeries = listOf(
        Color(0xFF38BDF8), // Soft sky blue
        Color(0xFF0284C7), // Serene cerulean
        Color(0xFF2DD4BF), // Calm soft teal
        Color(0xFF7DD3FC), // Pale ice blue
        Color(0xFF64748B), // Muted steel
        Color(0xFF475569)  // Deep slate (other)
    ),
    heatmapBase = Color(0xFF38BDF8),
    heatmapEmpty = Color(0xFF1E2C44)
)

val LocalWellbeingPalette = staticCompositionLocalOf { DarkWellbeingPalette }

/**
 * Provides both [LocalWellbeingPalette] and a scoped calm focus-blue [MaterialTheme]
 * so every stock Material 3 control inside the Analytics Hub matches cleanly in Light & Dark modes.
 */
@Composable
fun ProvideWellbeingPalette(content: @Composable () -> Unit) {
    val isDark = LocalAdatyColors.current.isDark
    val palette = if (isDark) DarkWellbeingPalette else LightWellbeingPalette
    val baseScheme = MaterialTheme.colorScheme
    val scopedScheme = remember(baseScheme, palette) {
        baseScheme.copy(
            primary = palette.bluePrimary,
            onPrimary = palette.onBluePrimary,
            primaryContainer = palette.blueContainer,
            onPrimaryContainer = palette.onBlueContainer,
            secondary = palette.tealAccent,
            onSecondary = palette.onTealAccent,
            secondaryContainer = palette.positiveBg,
            onSecondaryContainer = palette.positiveFg,
            tertiary = palette.blueMid,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceSubtle,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            outlineVariant = palette.border.copy(alpha = if (palette.isDark) 0.7f else 0.6f),
            error = palette.distractingMuted,
            onError = palette.onDistractingMuted
        )
    }

    CompositionLocalProvider(LocalWellbeingPalette provides palette) {
        MaterialTheme(
            colorScheme = scopedScheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            content = content
        )
    }
}
