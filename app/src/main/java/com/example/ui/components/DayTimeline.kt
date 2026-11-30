package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.AppSettings
import com.example.data.SlotEntity
import com.example.data.ThemeMode
import com.example.localization.LocalAppStrings
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateKey
import com.example.util.formatTimeMinutes
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Returns current minute of day (0..1439) updating ONLY while visible on screen and on resume.
 * Single shared timer in the pinned top bar = zero duplicate timers and zero background battery drain.
 */
@Composable
fun rememberCurrentMinuteOfDay(): Int {
    fun readNow(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    var nowMinutes by remember { mutableIntStateOf(readNow()) }

    LifecycleResumeEffect(Unit) {
        nowMinutes = readNow()
        onPauseOrDispose { }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val cal = Calendar.getInstance()
            nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val secRemaining = (60 - cal.get(Calendar.SECOND)).coerceIn(1, 60)
            delay(secRemaining * 1000L + 100L)
        }
    }
    return nowMinutes
}

private data class DayTimelineMetrics(
    val wakeMinutes: Int,
    val sleepMinutes: Int,
    val percentFinished: Int,
    val remainingMinutes: Int,
    val isInSleepHours: Boolean
)

private fun isMinuteInSleep(minute: Int, wakeMin: Int, sleepMin: Int): Boolean {
    return if (sleepMin > wakeMin) {
        minute < wakeMin || minute >= sleepMin
    } else if (sleepMin < wakeMin) {
        minute in sleepMin until wakeMin
    } else {
        false
    }
}

private fun computeTimelineMetrics(
    nowMinutes: Int,
    dateKey: DateKey,
    settings: AppSettings
): DayTimelineMetrics {
    val isoDay = dateKey.isoDayOfWeek()
    val sched = if (settings.differentSleepPerDay) {
        settings.perDaySleep[isoDay]
    } else null
    val wakeMin = sched?.wakeMinutes ?: settings.defaultWakeMinutes
    val sleepMin = sched?.sleepMinutes ?: settings.defaultSleepMinutes

    val totalAwake = if (sleepMin > wakeMin) {
        sleepMin - wakeMin
    } else {
        (1440 - wakeMin) + sleepMin
    }.coerceAtLeast(60)

    val inSleep = isMinuteInSleep(nowMinutes, wakeMin, sleepMin)
    val passedAwake = when {
        sleepMin > wakeMin -> when {
            nowMinutes <= wakeMin -> 0
            nowMinutes >= sleepMin -> totalAwake
            else -> nowMinutes - wakeMin
        }
        else -> {
            if (inSleep) totalAwake
            else if (nowMinutes >= wakeMin) nowMinutes - wakeMin
            else (1440 - wakeMin) + nowMinutes
        }
    }.coerceIn(0, totalAwake)

    val pct = ((passedAwake.toFloat() / totalAwake.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    val remaining = (totalAwake - passedAwake).coerceAtLeast(0)
    return DayTimelineMetrics(
        wakeMinutes = wakeMin,
        sleepMinutes = sleepMin,
        percentFinished = pct,
        remainingMinutes = remaining,
        isInSleepHours = inSleep
    )
}

@Composable
private fun formatRemainingText(remainingMinutes: Int, isInSleep: Boolean): String {
    val strings = LocalAppStrings.current
    if (isInSleep || remainingMinutes <= 0) return strings.timelineDoneForToday
    val h = remainingMinutes / 60
    val m = remainingMinutes % 60
    return if (h > 0) "$h${strings.timelineHoursShort} $m${strings.timelineMinutesShort}"
    else "$m${strings.timelineMinutesShort}"
}

/**
 * Floating Smart-Notification Pill 24-Hour Day Timeline Bar (Dynamic Notification style).
 * Shown on the Home screen and gracefully animates in/out with scroll movements.
 * Tap the time badge to open the Timer/Alarms hub, or tap the pill body to toggle compact/full detail.
 */
@Composable
fun PinnedDayTimelineBar(
    settings: AppSettings,
    slots: List<SlotEntity>,
    onOpenClock: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val today = remember { DateKey.today() }
    val nowMinutes = rememberCurrentMinuteOfDay()
    val metrics = remember(nowMinutes, today, settings) {
        computeTimelineMetrics(nowMinutes, today, settings)
    }
    var compactPill by remember { mutableStateOf(false) }

    val pillBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(if (compactPill) 999.dp else 22.dp),
            color = pillBg,
            shadowElevation = 3.dp,
            border = BorderStroke(0.75.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(if (compactPill) 999.dp else 22.dp))
                .clickable { compactPill = !compactPill }
                .testTag("pinned_day_timeline_bar")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = if (compactPill) 7.dp else 9.dp),
                verticalArrangement = Arrangement.spacedBy(if (compactPill) 0.dp else 6.dp)
            ) {
                // Single calm smart-notification row: Live Clock + Short Date + Remaining + %
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onOpenClock() }
                                .testTag("top_clock_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccessTime,
                                    contentDescription = strings.clockHubTitle,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = formatTimeMinutes(nowMinutes),
                                    fontFamily = DisplayFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Text(
                            text = "${strings.weekdayShort(today.isoDayOfWeek())}، ${today.day} ${strings.monthName(today.month)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = formatRemainingText(metrics.remainingMinutes, metrics.isInSleepHours),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = adatyColors.emeraldSoft
                        ) {
                            Text(
                                text = "${metrics.percentFinished}%",
                                fontFamily = DisplayFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = adatyColors.emeraldAccent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Soft clipped 24h timeline track (collapses cleanly when user taps pill to compact)
                if (!compactPill) {
                    TimelineTrackCanvas(
                        nowMinutes = nowMinutes,
                        wakeMinutes = metrics.wakeMinutes,
                        sleepMinutes = metrics.sleepMinutes,
                        slots = slots,
                        showArrow = true,
                        darkHeaderStyle = adatyColors.isDark,
                        barHeightDp = 7f
                    )
                }
            }
        }
    }
}

/**
 * Legacy helper kept for optional standalone reuse.
 */
@Composable
fun CompactDayTimelineHeader(
    settings: AppSettings,
    slots: List<SlotEntity>,
    modifier: Modifier = Modifier
) {
    PinnedDayTimelineBar(
        settings = settings,
        slots = slots,
        modifier = modifier
    )
}

/**
 * Full Day Timeline card (kept available for detail views if needed).
 */
@Composable
fun DayTimelineCard(
    dateKey: DateKey,
    settings: AppSettings,
    slots: List<SlotEntity>,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val today = remember { DateKey.today() }
    val nowMinutes = rememberCurrentMinuteOfDay()
    val isToday = dateKey == today
    val isPastDay = dateKey < today
    val effectiveMinute = when {
        isToday -> nowMinutes
        isPastDay -> 1440
        else -> 0
    }
    val metrics = remember(effectiveMinute, dateKey, settings) {
        computeTimelineMetrics(effectiveMinute, dateKey, settings)
    }
    val isDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.5.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("day_timeline_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AccessTime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = strings.timelineTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = formatTimeMinutes(nowMinutes),
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${strings.timelinePassedLabel}: ${metrics.percentFinished}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${strings.timelineRemainingLabel}: ${
                            formatRemainingText(metrics.remainingMinutes, metrics.isInSleepHours && isToday)
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            TimelineTrackCanvas(
                nowMinutes = effectiveMinute,
                wakeMinutes = metrics.wakeMinutes,
                sleepMinutes = metrics.sleepMinutes,
                slots = slots,
                showArrow = isToday,
                darkHeaderStyle = isDark,
                barHeightDp = 14f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.WbSunny,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = formatTimeMinutes(metrics.wakeMinutes),
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = formatTimeMinutes(metrics.sleepMinutes),
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    slots.take(3).forEach { slot ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = formatTimeMinutes(slot.timeMinutes),
                                fontFamily = DisplayFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * High-performance O(1) 24-hour bar with exact rounded-capsule clipping (zero square corners bleeding out!).
 * Draws at most 4 analytic segments instead of 144 loop iterations.
 */
@Composable
private fun TimelineTrackCanvas(
    nowMinutes: Int,
    wakeMinutes: Int,
    sleepMinutes: Int,
    slots: List<SlotEntity>,
    showArrow: Boolean,
    darkHeaderStyle: Boolean,
    barHeightDp: Float
) {
    val sleepColor = if (darkHeaderStyle) Color(0xFF1A1714) else Color(0xFFE0D9CC)
    val passedColor = if (darkHeaderStyle) Color(0xFF3E3933) else Color(0xFFCFC7B8)
    val awakeRemainingColor = if (darkHeaderStyle) Color(0xFF344C40) else Color(0xFFD5E6DC)
    val arrowColor = MaterialTheme.colorScheme.primary
    val slotDotColor = MaterialTheme.colorScheme.tertiary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)

    val totalHeight = (barHeightDp + 10f).dp

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeight)
    ) {
        val barTop = 7.dp.toPx()
        val barHeight = barHeightDp.dp.toPx()
        val totalWidth = size.width
        val radius = barHeight / 2f
        val corner = CornerRadius(radius, radius)

        fun xOf(minute: Int): Float = (minute.coerceIn(0, 1440) / 1440f) * totalWidth

        val capsulePath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(0f, barTop, totalWidth, barTop + barHeight),
                    cornerRadius = corner
                )
            )
        }

        clipPath(capsulePath) {
            // 1. Base bright remaining waking hours layer
            drawRect(
                color = awakeRemainingColor,
                topLeft = Offset(0f, barTop),
                size = Size(totalWidth, barHeight)
            )

            // 2. Passed portion up to nowMinutes
            val nowX = xOf(nowMinutes)
            if (nowX > 0f) {
                drawRect(
                    color = passedColor,
                    topLeft = Offset(0f, barTop),
                    size = Size(nowX, barHeight)
                )
            }

            // 3. Sleep intervals (always darker than waking hours)
            if (sleepMinutes > wakeMinutes) {
                // Normal schedule: [0..wakeMinutes) and [sleepMinutes..1440]
                val wakeX = xOf(wakeMinutes)
                val sleepX = xOf(sleepMinutes)
                if (wakeX > 0f) {
                    drawRect(
                        color = sleepColor,
                        topLeft = Offset(0f, barTop),
                        size = Size(wakeX, barHeight)
                    )
                }
                if (sleepX < totalWidth) {
                    drawRect(
                        color = sleepColor,
                        topLeft = Offset(sleepX, barTop),
                        size = Size(totalWidth - sleepX, barHeight)
                    )
                }
            } else if (sleepMinutes < wakeMinutes) {
                // Night-shift schedule: [sleepMinutes..wakeMinutes)
                val sleepX = xOf(sleepMinutes)
                val wakeX = xOf(wakeMinutes)
                if (wakeX > sleepX) {
                    drawRect(
                        color = sleepColor,
                        topLeft = Offset(sleepX, barTop),
                        size = Size(wakeX - sleepX, barHeight)
                    )
                }
            }
        }

        // Crisp subtle border around capsule
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(0f, barTop),
            size = Size(totalWidth, barHeight),
            cornerRadius = corner,
            style = Stroke(width = 1.dp.toPx())
        )

        // Subtle slot dots on the timeline
        val dotRadius = (barHeight * 0.28f).coerceIn(2.dp.toPx(), 3.dp.toPx())
        slots.forEach { slot ->
            val x = xOf(slot.timeMinutes).coerceIn(radius, (totalWidth - radius).coerceAtLeast(radius))
            drawCircle(
                color = slotDotColor,
                radius = dotRadius,
                center = Offset(x, barTop + barHeight / 2f)
            )
        }

        // Crisp current-time arrow indicator
        if (showArrow) {
            val arrowX = xOf(nowMinutes).coerceIn(4.dp.toPx(), (totalWidth - 4.dp.toPx()).coerceAtLeast(4.dp.toPx()))
            val triHalf = 4.dp.toPx()
            val triPath = Path().apply {
                moveTo(arrowX, barTop + 0.5.dp.toPx())
                lineTo(arrowX - triHalf, 1.dp.toPx())
                lineTo(arrowX + triHalf, 1.dp.toPx())
                close()
            }
            drawPath(path = triPath, color = arrowColor)
            drawLine(
                color = arrowColor,
                start = Offset(arrowX, barTop),
                end = Offset(arrowX, barTop + barHeight + 2.dp.toPx()),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}
