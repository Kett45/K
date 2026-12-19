package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.theme.DisplayFontFamily
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight, zero-overhead streak badge designed for smooth 60/120fps scrolling on mobile.
 * Eliminates per-row infinite animations and per-frame Path allocations.
 */
@Composable
fun AnimatedFlameBadge(
    info: HabitStreakInfo,
    onDarkBackground: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (info.status == FlameStatus.NONE || (info.currentStreak <= 0 && !info.isFrozenToday)) return

    val pillBg = when (info.status) {
        FlameStatus.FROZEN -> Color(0xFF0288D1).copy(alpha = if (onDarkBackground) 0.34f else 0.14f)
        FlameStatus.MELTING -> Color(0xFF0891B2).copy(alpha = if (onDarkBackground) 0.34f else 0.14f)
        FlameStatus.AT_RISK -> Color(0xFFF59E0B).copy(alpha = if (onDarkBackground) 0.32f else 0.16f)
        FlameStatus.EMBER_RESTART -> Color(0xFFEA580C).copy(alpha = if (onDarkBackground) 0.28f else 0.13f)
        else -> when (info.level) {
            FlameLevel.LEGENDARY -> Color(0xFFF59E0B).copy(alpha = if (onDarkBackground) 0.36f else 0.18f)
            FlameLevel.BLAZING -> Color(0xFFEA580C).copy(alpha = if (onDarkBackground) 0.32f else 0.16f)
            else -> Color(0xFFEA580C).copy(alpha = if (onDarkBackground) 0.28f else 0.13f)
        }
    }

    val iconTint = when {
        info.status == FlameStatus.FROZEN -> Color(0xFF38BDF8)
        info.status == FlameStatus.MELTING -> Color(0xFF22D3EE)
        info.status == FlameStatus.AT_RISK -> Color(0xFFFBBF24)
        info.level == FlameLevel.LEGENDARY -> Color(0xFFF59E0B)
        else -> Color(0xFFF97316)
    }

    val textColor = when {
        onDarkBackground -> Color.White
        info.status == FlameStatus.FROZEN -> Color(0xFF0369A1)
        info.status == FlameStatus.MELTING -> Color(0xFF0E7490)
        info.status == FlameStatus.AT_RISK -> Color(0xFFB45309)
        info.level == FlameLevel.LEGENDARY -> Color(0xFFB45309)
        else -> Color(0xFFC2410C)
    }

    val iconVector = when {
        info.status == FlameStatus.FROZEN -> Icons.Filled.AcUnit
        info.level == FlameLevel.LEGENDARY || info.level == FlameLevel.BLAZING -> Icons.Filled.Whatshot
        else -> Icons.Filled.LocalFireDepartment
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = pillBg,
        modifier = modifier.testTag("streak_badge_${info.habitId}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = iconVector,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(13.dp)
            )
            if (info.currentStreak > 0) {
                Text(
                    text = "${info.currentStreak}",
                    fontFamily = DisplayFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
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
        enter = fadeIn(tween(85)) + expandVertically(tween(85)),
        exit = fadeOut(tween(70)) + shrinkVertically(tween(70)),
        modifier = modifier
    ) {
        val isFrozenLook = mascotState.mood == MascotMood.FROZEN || mascotState.mood == MascotMood.MELTING
        val cardColor = when (mascotState.mood) {
            MascotMood.CELEBRATING -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            MascotMood.FROZEN, MascotMood.MELTING -> Color(0xFF0288D1).copy(alpha = 0.13f)
            MascotMood.WORRIED -> Color(0xFFF59E0B).copy(alpha = 0.14f)
            MascotMood.SLEEPY -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        }
        val borderColor = when (mascotState.mood) {
            MascotMood.CELEBRATING -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            MascotMood.FROZEN, MascotMood.MELTING -> Color(0xFF29B6F6).copy(alpha = 0.45f)
            MascotMood.WORRIED -> Color(0xFFF59E0B).copy(alpha = 0.50f)
            else -> MaterialTheme.colorScheme.outlineVariant
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = cardColor,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mascot_companion_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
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
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = mascotState.message,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (mascotState.highlightMilestone != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.EmojiEvents,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "${mascotState.highlightMilestone} ${strings.streakDaysUnit}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF0288D1).copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AcUnit,
                                    contentDescription = null,
                                    tint = Color(0xFF0288D1),
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${freezeBudget.remaining} ${strings.streakFreezesLeft}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0369A1),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (atRiskHabitName != null && onManualFreeze != null && freezeBudget.remaining > 0) {
                        FilledTonalButton(
                            onClick = onManualFreeze,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(30.dp)
                                .testTag("manual_freeze_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AcUnit,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${strings.streakManualFreezeBtn} ($atRiskHabitName)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Immutable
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
            Color(0xFF10B981),
            Color(0xFF3B82F6),
            Color(0xFFF59E0B),
            Color(0xFF34D399),
            Color(0xFF60A5FA),
            Color(0xFFFBBF24)
        )
        val rnd = Random(triggerKey * 31 + 7)
        List(30) {
            ConfettiParticle(
                xFraction = rnd.nextFloat(),
                startY = -0.05f - rnd.nextFloat() * 0.25f,
                speedY = 0.75f + rnd.nextFloat() * 0.55f,
                driftX = (rnd.nextFloat() - 0.5f) * 0.16f,
                sizeDp = 5f + rnd.nextFloat() * 5f,
                rotationSpeed = (rnd.nextFloat() - 0.5f) * 480f,
                color = palette[it % palette.size]
            )
        }
    }

    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1500, easing = LinearEasing)
        )
    }

    val isAnimating by remember {
        derivedStateOf { progress.value > 0f && progress.value < 1f }
    }
    if (isAnimating) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val p = progress.value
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
