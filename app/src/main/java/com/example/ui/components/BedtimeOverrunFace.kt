package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DisplayFontFamily
import kotlin.math.PI
import kotlin.math.sin

enum class OverrunSeverity {
    NONE,
    MILD,      // 1..29 min past bedtime
    MODERATE,  // 30..89 min past bedtime
    SEVERE     // >= 90 min past bedtime
}

/**
 * Pure bedtime overrun calculator supporting normal schedules (e.g. wake 06:30, sleep 23:00),
 * midnight rollover (e.g. 01:15 past 23:00), and shifted late schedules (e.g. sleep 01:00, wake 09:00).
 */
object BedtimeOverrunPolicy {

    fun computeOverrunMinutes(nowMinutes: Int, wakeMinutes: Int, sleepMinutes: Int): Int {
        val now = ((nowMinutes % 1440) + 1440) % 1440
        val wake = ((wakeMinutes % 1440) + 1440) % 1440
        val sleep = ((sleepMinutes % 1440) + 1440) % 1440
        if (sleep == wake) return 0

        return if (sleep > wake) {
            when {
                now >= sleep -> now - sleep
                now < wake -> (1440 - sleep) + now
                else -> 0
            }
        } else {
            if (now in sleep until wake) now - sleep else 0
        }
    }

    fun resolveSeverity(overrunMinutes: Int): OverrunSeverity = when {
        overrunMinutes <= 0 -> OverrunSeverity.NONE
        overrunMinutes < 30 -> OverrunSeverity.MILD
        overrunMinutes < 90 -> OverrunSeverity.MODERATE
        else -> OverrunSeverity.SEVERE
    }

    fun formatNegativeElapsed(overrunMinutes: Int): String {
        val safe = overrunMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return "-$hours:${mins.toString().padStart(2, '0')}"
    }
}

private data class OverrunPalette(
    val faceLight: Color,
    val faceDark: Color,
    val featureColor: Color,
    val containerBg: Color,
    val accentColor: Color
)

private fun paletteForSeverity(severity: OverrunSeverity, isDark: Boolean): OverrunPalette {
    return when (severity) {
        OverrunSeverity.MILD, OverrunSeverity.NONE -> OverrunPalette(
            faceLight = Color(0xFFFFD54F),
            faceDark = Color(0xFFF57C00),
            featureColor = Color(0xFF4E2A00),
            containerBg = if (isDark) Color(0xFF3E2708) else Color(0xFFFFF3E0),
            accentColor = if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
        )
        OverrunSeverity.MODERATE -> OverrunPalette(
            faceLight = Color(0xFFFFAB91),
            faceDark = Color(0xFFE64A19),
            featureColor = Color(0xFF3E1004),
            containerBg = if (isDark) Color(0xFF43160C) else Color(0xFFFBE9E7),
            accentColor = if (isDark) Color(0xFFFF8A65) else Color(0xFFD84315)
        )
        OverrunSeverity.SEVERE -> OverrunPalette(
            faceLight = Color(0xFFFF8A80),
            faceDark = Color(0xFFC62828),
            featureColor = Color(0xFF3A0000),
            containerBg = if (isDark) Color(0xFF4A0D14) else Color(0xFFFFEBEE),
            accentColor = if (isDark) Color(0xFFFF5252) else Color(0xFFC62828)
        )
    }
}

fun bedtimeOverrunAccentColor(severity: OverrunSeverity, isDark: Boolean): Color {
    return paletteForSeverity(severity, isDark).accentColor
}

/**
 * Compact pill showing the animated Canvas sad/angry face alongside a blinking
 * LTR-isolated negative elapsed counter (e.g. -0:45 or -2:15).
 */
@Composable
fun BedtimeOverrunBadge(
    overrunMinutes: Int,
    severity: OverrunSeverity,
    isDark: Boolean,
    accessibilityText: String,
    modifier: Modifier = Modifier
) {
    val visualSeverity = if (severity == OverrunSeverity.NONE) OverrunSeverity.MILD else severity
    val palette = remember(visualSeverity, isDark) { paletteForSeverity(visualSeverity, isDark) }
    val negativeText = remember(overrunMinutes) { BedtimeOverrunPolicy.formatNegativeElapsed(overrunMinutes) }

    val blinkDurationMs = when (visualSeverity) {
        OverrunSeverity.SEVERE -> 520
        OverrunSeverity.MODERATE -> 760
        else -> 980
    }
    val transition = rememberInfiniteTransition(label = "bedtime_overrun_badge")
    val blinkAlpha by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 0.36f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = blinkDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bedtime_blink_alpha"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(palette.containerBg)
            .padding(start = 4.dp, end = 7.dp, top = 2.dp, bottom = 2.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityText
            }
            .testTag("bedtime_overrun_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BedtimeOverrunFaceCanvas(
            severity = visualSeverity,
            isDark = isDark,
            faceSize = 18.dp
        )
        Text(
            text = negativeText,
            fontFamily = DisplayFontFamily,
            style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr),
            fontWeight = FontWeight.ExtraBold,
            color = palette.accentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .graphicsLayer { alpha = blinkAlpha }
                .testTag("bedtime_overrun_timer")
        )
    }
}

/**
 * Lightweight GPU-rendered Compose Canvas sad/angry face whose brows, frown,
 * pulse, blink, tear, and micro-shake escalate smoothly with [severity].
 */
@Composable
fun BedtimeOverrunFaceCanvas(
    severity: OverrunSeverity,
    isDark: Boolean,
    faceSize: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val visualSeverity = if (severity == OverrunSeverity.NONE) OverrunSeverity.MILD else severity
    val palette = remember(visualSeverity, isDark) { paletteForSeverity(visualSeverity, isDark) }
    val showTear = visualSeverity == OverrunSeverity.MODERATE || visualSeverity == OverrunSeverity.SEVERE
    val shakeEnabled = visualSeverity == OverrunSeverity.SEVERE

    val transition = rememberInfiniteTransition(label = "bedtime_overrun_face")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (shakeEnabled) 900 else 1400,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "face_pulse"
    )
    val blinkCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "face_blink"
    )
    val tearProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "face_tear"
    )
    val shakePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "face_shake"
    )

    val mouthPath = remember { Path() }

    Canvas(
        modifier = modifier
            .size(faceSize)
            .graphicsLayer {
                if (shakeEnabled && shakePhase > 0.78f) {
                    val burst = (shakePhase - 0.78f) / 0.22f
                    translationX = (sin(burst * 4f * PI) * 1.4.dp.toPx()).toFloat()
                } else {
                    translationX = 0f
                }
                val s = 0.96f + pulse * 0.08f
                scaleX = s
                scaleY = s
            }
            .testTag("bedtime_overrun_face")
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val faceRadius = minOf(w, h) * 0.44f

        // 1. Subtle animated outer glow halo
        drawCircle(
            color = palette.accentColor.copy(alpha = 0.16f + pulse * 0.22f),
            radius = faceRadius * (1.08f + pulse * 0.14f),
            center = Offset(cx, cy)
        )

        // 2. Face circle with warm shading
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.faceLight, palette.faceDark),
                center = Offset(cx - faceRadius * 0.22f, cy - faceRadius * 0.28f),
                radius = faceRadius * 1.35f
            ),
            radius = faceRadius,
            center = Offset(cx, cy)
        )

        // Thin rim outline for crisp contrast on light and dark headers
        drawCircle(
            color = palette.featureColor.copy(alpha = 0.28f),
            radius = faceRadius,
            center = Offset(cx, cy),
            style = Stroke(width = (w * 0.04f).coerceAtLeast(0.75f))
        )

        val eyeY = cy - faceRadius * 0.12f
        val eyeOffsetX = faceRadius * 0.36f
        val eyeRadius = faceRadius * 0.135f
        val isBlinking = blinkCycle in 0.90f..0.97f
        val eyeScaleY = if (isBlinking) 0.22f else 1.0f

        // 3. Blinking eyes
        listOf(cx - eyeOffsetX, cx + eyeOffsetX).forEach { ex ->
            drawOval(
                color = palette.featureColor,
                topLeft = Offset(ex - eyeRadius, eyeY - eyeRadius * eyeScaleY),
                size = Size(eyeRadius * 2f, (eyeRadius * 2f * eyeScaleY).coerceAtLeast(1f))
            )
        }

        // 4. Furrowed eyebrows (angle deepens with severity)
        val browTilt = when (visualSeverity) {
            OverrunSeverity.MILD, OverrunSeverity.NONE -> faceRadius * 0.14f
            OverrunSeverity.MODERATE -> faceRadius * 0.24f
            OverrunSeverity.SEVERE -> faceRadius * 0.34f
        }
        val browYBase = eyeY - faceRadius * 0.30f + pulse * (faceRadius * 0.06f)
        val browStroke = (w * 0.085f).coerceAtLeast(1.2f)
        // Left brow
        drawLine(
            color = palette.featureColor,
            start = Offset(cx - eyeOffsetX - faceRadius * 0.16f, browYBase - browTilt * 0.35f),
            end = Offset(cx - eyeOffsetX + faceRadius * 0.22f, browYBase + browTilt * 0.65f),
            strokeWidth = browStroke,
            cap = StrokeCap.Round
        )
        // Right brow
        drawLine(
            color = palette.featureColor,
            start = Offset(cx + eyeOffsetX + faceRadius * 0.16f, browYBase - browTilt * 0.35f),
            end = Offset(cx + eyeOffsetX - faceRadius * 0.22f, browYBase + browTilt * 0.65f),
            strokeWidth = browStroke,
            cap = StrokeCap.Round
        )

        // 5. Frowning mouth
        val mouthWidth = faceRadius * 0.72f
        val mouthY = cy + faceRadius * 0.44f
        val frownDepth = when (visualSeverity) {
            OverrunSeverity.MILD, OverrunSeverity.NONE -> faceRadius * 0.24f
            OverrunSeverity.MODERATE -> faceRadius * 0.36f
            OverrunSeverity.SEVERE -> faceRadius * 0.46f
        }
        mouthPath.reset()
        mouthPath.moveTo(cx - mouthWidth / 2f, mouthY)
        mouthPath.quadraticBezierTo(
            cx, mouthY - frownDepth,
            cx + mouthWidth / 2f, mouthY
        )
        drawPath(
            path = mouthPath,
            color = palette.featureColor,
            style = Stroke(width = browStroke, cap = StrokeCap.Round)
        )

        // 6. Animated falling tear on moderate/severe overrun
        if (showTear) {
            val tearAlpha = if (tearProgress < 0.75f) 0.92f else ((1f - tearProgress) / 0.25f).coerceIn(0f, 1f)
            val tearX = cx + eyeOffsetX + faceRadius * 0.04f
            val tearY = eyeY + faceRadius * (0.18f + tearProgress * 0.54f)
            drawCircle(
                color = Color(0xFF4FC3F7).copy(alpha = tearAlpha),
                radius = faceRadius * 0.11f,
                center = Offset(tearX, tearY)
            )
        }
    }
}
