package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.localization.LocalAppStrings
import com.example.streak.FlameLevel
import com.example.streak.FlameStatus
import com.example.streak.FreezeBudget
import com.example.streak.HabitStreakInfo
import com.example.streak.MascotMood
import com.example.streak.MascotState
import com.example.ui.theme.FredokaFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun AnimatedFlameBadge(
    info: HabitStreakInfo,
    onDarkBackground: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (info.status == FlameStatus.NONE || (info.currentStreak <= 0 && !info.isFrozenToday)) return

    val infiniteTransition = rememberInfiniteTransition(label = "flame_pulse")
    val flicker by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (info.status) {
                    FlameStatus.AT_RISK -> 320
                    FlameStatus.FROZEN -> 1400
                    FlameStatus.MELTING -> 650
                    else -> when (info.level) {
                        FlameLevel.LEGENDARY -> 450
                        FlameLevel.BLAZING -> 550
                        else -> 750
                    }
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flame_flicker"
    )

    val pillBg = when (info.status) {
        FlameStatus.FROZEN -> Color(0xFF0288D1).copy(alpha = if (onDarkBackground) 0.35f else 0.16f)
        FlameStatus.MELTING -> Color(0xFF26C6DA).copy(alpha = if (onDarkBackground) 0.35f else 0.18f)
        FlameStatus.AT_RISK -> Color(0xFFFFB300).copy(alpha = if (onDarkBackground) 0.32f else 0.18f)
        FlameStatus.EMBER_RESTART -> Color(0xFFFF7043).copy(alpha = if (onDarkBackground) 0.28f else 0.14f)
        else -> when (info.level) {
            FlameLevel.LEGENDARY -> Color(0xFFFFA000).copy(alpha = if (onDarkBackground) 0.36f else 0.22f)
            FlameLevel.BLAZING -> Color(0xFFFF5722).copy(alpha = if (onDarkBackground) 0.34f else 0.20f)
            else -> Color(0xFFFF6B35).copy(alpha = if (onDarkBackground) 0.28f else 0.15f)
        }
    }

    val textColor = when {
        onDarkBackground -> Color.White
        info.status == FlameStatus.FROZEN -> Color(0xFF0277BD)
        info.status == FlameStatus.MELTING -> Color(0xFF00838F)
        info.status == FlameStatus.AT_RISK -> Color(0xFFE65100)
        info.level == FlameLevel.LEGENDARY -> Color(0xFFE65100)
        else -> Color(0xFFD84315)
    }

    val iconSize = when (info.level) {
        FlameLevel.EMBER -> 16.dp
        FlameLevel.SPARK -> 18.dp
        FlameLevel.NORMAL -> 20.dp
        FlameLevel.BIG -> 22.dp
        FlameLevel.BLAZING -> 24.dp
        FlameLevel.LEGENDARY -> 26.dp
        FlameLevel.NONE -> 16.dp
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = pillBg,
        modifier = modifier.testTag("streak_badge_${info.habitId}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Canvas(modifier = Modifier.size(iconSize)) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f

                when (info.status) {
                    FlameStatus.FROZEN -> {
                        // Crystalline blue ice flame
                        drawCircle(
                            color = Color(0xFF4FC3F7).copy(alpha = 0.28f * flicker),
                            radius = w * 0.48f,
                            center = Offset(cx, h * 0.55f)
                        )
                        val crystal = Path().apply {
                            moveTo(cx, h * 0.08f)
                            lineTo(w * 0.82f, h * 0.58f)
                            quadraticTo(w * 0.78f, h * 0.92f, cx, h * 0.94f)
                            quadraticTo(w * 0.22f, h * 0.92f, w * 0.18f, h * 0.58f)
                            close()
                        }
                        drawPath(
                            crystal,
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFFE1F5FE), Color(0xFF29B6F6), Color(0xFF0288D1))
                            )
                        )
                        // Snowflake glint
                        drawCircle(Color.White.copy(alpha = 0.85f), radius = w * 0.12f, center = Offset(cx, h * 0.58f))
                    }
                    FlameStatus.MELTING -> {
                        // Melting ice shell + warm orange core + tiny melt drop
                        val outer = Path().apply {
                            moveTo(cx, h * (0.12f / flicker))
                            cubicTo(w * 0.90f, h * 0.45f, w * 0.86f, h * 0.92f, cx, h * 0.94f)
                            cubicTo(w * 0.14f, h * 0.92f, w * 0.10f, h * 0.45f, cx, h * (0.12f / flicker))
                            close()
                        }
                        drawPath(
                            outer,
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF4DD0E1), Color(0xFFFF7043))
                            )
                        )
                        val inner = Path().apply {
                            moveTo(cx, h * 0.36f)
                            cubicTo(w * 0.72f, h * 0.58f, w * 0.68f, h * 0.86f, cx, h * 0.88f)
                            cubicTo(w * 0.32f, h * 0.86f, w * 0.28f, h * 0.58f, cx, h * 0.36f)
                            close()
                        }
                        drawPath(inner, color = Color(0xFFFFD54F))
                        // Water droplet
                        drawCircle(Color(0xFF29B6F6), radius = w * 0.09f, center = Offset(w * 0.84f, h * 0.82f))
                    }
                    else -> {
                        // Living flame scaled by FlameLevel
                        val isAtRisk = info.status == FlameStatus.AT_RISK
                        val isLegendary = info.level == FlameLevel.LEGENDARY
                        val isBlazing = info.level == FlameLevel.BLAZING || isLegendary
                        val isEmber = info.level == FlameLevel.EMBER || info.status == FlameStatus.EMBER_RESTART

                        if (isBlazing) {
                            drawCircle(
                                color = (if (isLegendary) Color(0xFFFFD54F) else Color(0xFFFF7043))
                                    .copy(alpha = 0.30f * flicker),
                                radius = w * 0.52f,
                                center = Offset(cx, h * 0.55f)
                            )
                        }

                        val tipY = if (isEmber) h * 0.34f else h * (0.10f / flicker).coerceIn(0.05f, 0.22f)
                        val outerColors = when {
                            isAtRisk -> listOf(Color(0xFFFFCA28), Color(0xFFE65100))
                            isLegendary -> listOf(Color(0xFFFFF176), Color(0xFFFF9800), Color(0xFFD50000))
                            isBlazing -> listOf(Color(0xFFFFD54F), Color(0xFFFF5722), Color(0xFFBF360C))
                            isEmber -> listOf(Color(0xFFFFAB91), Color(0xFFE64A19))
                            else -> listOf(Color(0xFFFFB74D), Color(0xFFFF6B35), Color(0xFFD84315))
                        }

                        val outerFlame = Path().apply {
                            moveTo(cx, tipY)
                            cubicTo(w * 0.90f, h * 0.44f, w * 0.86f, h * 0.92f, cx, h * 0.94f)
                            cubicTo(w * 0.14f, h * 0.92f, w * 0.10f, h * 0.44f, cx, tipY)
                            close()
                        }
                        drawPath(outerFlame, brush = Brush.verticalGradient(outerColors))

                        // Bright inner core
                        val innerFlame = Path().apply {
                            moveTo(cx, tipY + h * 0.28f)
                            cubicTo(w * 0.68f, h * 0.60f, w * 0.66f, h * 0.88f, cx, h * 0.88f)
                            cubicTo(w * 0.34f, h * 0.88f, w * 0.32f, h * 0.60f, cx, tipY + h * 0.28f)
                            close()
                        }
                        drawPath(innerFlame, color = if (isEmber) Color(0xFFFFCC80) else Color(0xFFFFF59D))

                        // Golden sparkle for Legendary (60+ days)
                        if (isLegendary) {
                            drawCircle(Color(0xFFFFF59D), radius = w * 0.08f, center = Offset(w * 0.22f, h * 0.22f))
                            drawCircle(Color(0xFFFFD54F), radius = w * 0.07f, center = Offset(w * 0.80f, h * 0.26f))
                        }
                    }
                }
            }

            Text(
                text = if (info.currentStreak > 0) "${info.currentStreak}" else "❄️",
                fontFamily = FredokaFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
        }
    }
}

@Composable
fun MascotCompanionCard(
    mascotState: MascotState,
    freezeBudget: FreezeBudget,
    atRiskHabitName: String? = null,
    onManualFreeze: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val visible = mascotState.mood != MascotMood.HIDDEN

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)) + expandVertically(tween(260)),
        exit = fadeOut(tween(220)) + shrinkVertically(tween(220)),
        modifier = modifier
    ) {
        val isFrozenLook = mascotState.mood == MascotMood.FROZEN || mascotState.mood == MascotMood.MELTING
        val cardColor = when (mascotState.mood) {
            MascotMood.CELEBRATING -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.68f)
            MascotMood.FROZEN, MascotMood.MELTING -> Color(0xFF0288D1).copy(alpha = 0.14f)
            MascotMood.WORRIED -> Color(0xFFFFB300).copy(alpha = 0.16f)
            MascotMood.SLEEPY -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        }
        val borderColor = when (mascotState.mood) {
            MascotMood.CELEBRATING -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            MascotMood.FROZEN, MascotMood.MELTING -> Color(0xFF29B6F6).copy(alpha = 0.55f)
            MascotMood.WORRIED -> Color(0xFFFFA000).copy(alpha = 0.6f)
            else -> MaterialTheme.colorScheme.outlineVariant
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mascot_companion_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(
                        id = if (isFrozenLook) {
                            R.drawable.img_mascot_frozen_1795172040034
                        } else {
                            R.drawable.img_mascot_happy_1795128094284
                        }
                    ),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = mascotState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (mascotState.highlightMilestone != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.EmojiEvents,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "${mascotState.highlightMilestone} ${strings.streakDaysUnit}",
                                        fontFamily = FredokaFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }

                        // Available freezes chip
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF0288D1).copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AcUnit,
                                    contentDescription = null,
                                    tint = Color(0xFF0288D1),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${freezeBudget.remaining} ${strings.streakFreezesLeft}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0277BD)
                                )
                            }
                        }
                    }

                    // Manual freeze action when a streak is at risk and freezes are available
                    if (atRiskHabitName != null && onManualFreeze != null && freezeBudget.remaining > 0) {
                        FilledTonalButton(
                            onClick = onManualFreeze,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("manual_freeze_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AcUnit,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${strings.streakManualFreezeBtn} ($atRiskHabitName)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class ConfettiParticle(
    val xFraction: Float,
    val startY: Float,
    val speedY: Float,
    val driftX: Float,
    val sizeDp: Float,
    val rotationSpeed: Float,
    val color: Color
)

@Composable
fun ConfettiCelebrationOverlay(
    triggerKey: Int,
    modifier: Modifier = Modifier
) {
    if (triggerKey <= 0) return

    val progress = remember { Animatable(0f) }
    val particles = remember(triggerKey) {
        val palette = listOf(
            Color(0xFFFF6B35),
            Color(0xFFFFCA28),
            Color(0xFF26A69A),
            Color(0xFF42A5F5),
            Color(0xFFEC407A),
            Color(0xFFAB47BC)
        )
        val rnd = Random(triggerKey * 31 + 7)
        List(38) {
            ConfettiParticle(
                xFraction = rnd.nextFloat(),
                startY = -0.05f - rnd.nextFloat() * 0.25f,
                speedY = 0.75f + rnd.nextFloat() * 0.55f,
                driftX = (rnd.nextFloat() - 0.5f) * 0.16f,
                sizeDp = 6f + rnd.nextFloat() * 6f,
                rotationSpeed = (rnd.nextFloat() - 0.5f) * 520f,
                color = palette[it % palette.size]
            )
        }
    }

    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1750, easing = LinearEasing)
        )
    }

    val p = progress.value
    if (p > 0f && p < 1f) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val alpha = if (p > 0.75f) ((1f - p) / 0.25f).coerceIn(0f, 1f) else 1f
            particles.forEach { part ->
                val x = size.width * (part.xFraction + part.driftX * sin(p * PI.toFloat() * 2f))
                val y = size.height * (part.startY + part.speedY * p)
                if (y in -40f..(size.height + 40f)) {
                    val px = part.sizeDp.dp.toPx()
                    rotate(degrees = part.rotationSpeed * p, pivot = Offset(x, y)) {
                        drawRect(
                            color = part.color.copy(alpha = alpha),
                            topLeft = Offset(x - px / 2f, y - px * 0.35f),
                            size = Size(px, px * 0.65f)
                        )
                    }
                }
            }
        }
    }
}
