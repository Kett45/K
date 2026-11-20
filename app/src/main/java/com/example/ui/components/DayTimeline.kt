package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.AppSettings
import com.example.data.SlotEntity
import com.example.data.ThemeMode
import com.example.localization.LocalAppStrings
import com.example.ui.theme.FredokaFontFamily
import com.example.util.DateKey
import com.example.util.formatTimeMinutes
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Returns current minute of day (0..1439) updating ONLY while visible on screen and on resume.
 * Zero background work or battery drain.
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
        // Normal schedule e.g. wake 06:30 (390), sleep 23:00 (1380): sleep is [0..390) and [1380..1440)
        minute < wakeMin || minute >= sleepMin
    } else if (sleepMin < wakeMin) {
        // Night-shift schedule e.g. sleep 02:00 (120), wake 10:00 (600): sleep is [120..600)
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
 * Compact header bar for MonthScreen: today's date + live clock + slim day timeline bar with arrow.
 */
@Composable
fun CompactDayTimelineHeader(
    settings: AppSettings,
    slots: List<SlotEntity>,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val today = remember { DateKey.today() }
    val nowMinutes = rememberCurrentMinuteOfDay()
    val metrics = remember(nowMinutes, today, settings) {
        computeTimelineMetrics(nowMinutes, today, settings)
    }
    val isDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("compact_day_timeline")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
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
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${strings.weekdayFull(today.isoDayOfWeek())}، ${today.day} ${strings.monthName(today.month)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${metrics.percentFinished}%",
                        fontFamily = FredokaFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = formatTimeMinutes(nowMinutes),
                            fontFamily = FredokaFontFamily,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            TimelineTrackCanvas(
                nowMinutes = nowMinutes,
                wakeMinutes = metrics.wakeMinutes,
                sleepMinutes = metrics.sleepMinutes,
                slots = slots,
                showArrow = true,
                isDark = isDark,
                barHeightDp = 12f
            )
        }
    }
}

/**
 * Full Day Timeline card shown on DayScreen:
 * - Live clock + today's date
 * - 24h bar: sleep hours dark/black, passed waking hours light grey, remaining waking hours bright & clear
 * - Current-time arrow + % of day finished + time left
 * - Configured Day Slots sitting on the timeline at their times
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
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("day_timeline_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top bar: Title + Live Clock + % Finished + Time Left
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
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.timelineTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = formatTimeMinutes(nowMinutes),
                            fontFamily = FredokaFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${strings.timelinePassedLabel}: ${metrics.percentFinished}%",
                        style = MaterialTheme.typography.labelMedium,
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

            // Visual 24-hour shaded timeline + current time arrow + slot dots
            TimelineTrackCanvas(
                nowMinutes = effectiveMinute,
                wakeMinutes = metrics.wakeMinutes,
                sleepMinutes = metrics.sleepMinutes,
                slots = slots,
                showArrow = isToday,
                isDark = isDark,
                barHeightDp = 18f
            )

            // Hour ticks (00:00, 06:00, 12:00, 18:00, 24:00)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { tick ->
                    Text(
                        text = tick,
                        fontFamily = FredokaFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Slots & Sleep/Wake Legend Row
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
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = formatTimeMinutes(metrics.wakeMinutes),
                            fontFamily = FredokaFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = formatTimeMinutes(metrics.sleepMinutes),
                            fontFamily = FredokaFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Compact Slot Badges
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    slots.take(3).forEach { slot ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = formatTimeMinutes(slot.timeMinutes),
                                fontFamily = FredokaFontFamily,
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

@Composable
private fun TimelineTrackCanvas(
    nowMinutes: Int,
    wakeMinutes: Int,
    sleepMinutes: Int,
    slots: List<SlotEntity>,
    showArrow: Boolean,
    isDark: Boolean,
    barHeightDp: Float
) {
    val sleepColor = if (isDark) Color(0xFF050608) else Color(0xFF181A20)
    val passedColor = if (isDark) Color(0xFF474E5E) else Color(0xFFD1D5DB)
    val awakeBrightColor = if (isDark) Color(0xFF3A4D3E) else Color(0xFFFFF4D6)
    val arrowColor = MaterialTheme.colorScheme.primary
    val slotDotColor = MaterialTheme.colorScheme.secondary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant

    val totalHeight = (barHeightDp + 14f).dp

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeight)
    ) {
        val barTop = 10.dp.toPx()
        val barHeight = barHeightDp.dp.toPx()
        val totalWidth = size.width
        val corner = CornerRadius(barHeight / 2f, barHeight / 2f)

        // Base bright waking layer
        drawRoundRect(
            color = awakeBrightColor,
            topLeft = Offset(0f, barTop),
            size = Size(totalWidth, barHeight),
            cornerRadius = corner
        )

        // Shade passed waking minutes (light grey) and sleep hours (dark/black) in 96 x 15-min slices
        // so both normal and midnight-crossing sleep schedules render smoothly and accurately
        val slices = 144 // 10-minute resolution
        val sliceW = totalWidth / slices.toFloat()
        for (i in 0 until slices) {
            val midMin = i * 10 + 5
            val inSleep = isMinuteInSleep(midMin, wakeMinutes, sleepMinutes)
            val color = when {
                inSleep -> sleepColor
                midMin < nowMinutes -> passedColor
                else -> null
            }
            if (color != null) {
                drawRect(
                    color = color,
                    topLeft = Offset(i * sliceW, barTop),
                    size = Size(sliceW + 0.6f, barHeight)
                )
            }
        }

        // Subtle outer border
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(0f, barTop),
            size = Size(totalWidth, barHeight),
            cornerRadius = corner,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
        )

        // Slot markers on the timeline
        slots.forEach { slot ->
            val x = (slot.timeMinutes.coerceIn(0, 1440) / 1440f) * totalWidth
            drawCircle(
                color = Color.White,
                radius = 4.2.dp.toPx(),
                center = Offset(x, barTop + barHeight / 2f)
            )
            drawCircle(
                color = slotDotColor,
                radius = 3.dp.toPx(),
                center = Offset(x, barTop + barHeight / 2f)
            )
        }

        // Current-time Arrow indicator
        if (showArrow) {
            val arrowX = (nowMinutes.coerceIn(0, 1440) / 1440f) * totalWidth
            val triHalf = 5.5.dp.toPx()
            val triPath = Path().apply {
                moveTo(arrowX, barTop + 1.dp.toPx())
                lineTo(arrowX - triHalf, 1.dp.toPx())
                lineTo(arrowX + triHalf, 1.dp.toPx())
                close()
            }
            drawPath(path = triPath, color = arrowColor)
            drawLine(
                color = arrowColor,
                start = Offset(arrowX, barTop),
                end = Offset(arrowX, barTop + barHeight + 3.dp.toPx()),
                strokeWidth = 2.5.dp.toPx()
            )
        }
    }
}
