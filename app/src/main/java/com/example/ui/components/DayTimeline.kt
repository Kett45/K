package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.SleepSchedule
import com.example.data.SleepWindowHelper
import com.example.data.SlotEntity
import com.example.localization.LocalAppStrings
import com.example.ui.TimelineConfig
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey
import com.example.util.formatTimeMinutes
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

private val PillShape = RoundedCornerShape(999.dp)

/**
 * Returns current minute of day (0..1439) updating ONLY while visible on screen and on resume.
 */
@Composable
fun rememberCurrentMinuteOfDay(): Int {
    val cal = remember { Calendar.getInstance() }
    fun readNow(): Int {
        cal.timeInMillis = System.currentTimeMillis()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    var nowMinutes by remember { mutableIntStateOf(readNow()) }

    LifecycleResumeEffect(Unit) {
        nowMinutes = readNow()
        onPauseOrDispose { }
    }

    LaunchedEffect(Unit) {
        while (true) {
            cal.timeInMillis = System.currentTimeMillis()
            nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val secRemaining = (60 - cal.get(Calendar.SECOND)).coerceIn(1, 60)
            delay(secRemaining * 1000L + 100L)
        }
    }
    return nowMinutes
}

@Immutable
private data class DayTimelineMetrics(
    val wakeMinutes: Int,
    val sleepMinutes: Int,
    val percentFinished: Int,
    val remainingMinutes: Int,
    val isInSleepHours: Boolean,
    val overrunMinutes: Int,
    val overrunSeverity: OverrunSeverity
)

private fun computeTimelineMetrics(
    nowMinutes: Int,
    dateKey: DateKey,
    config: TimelineConfig
): DayTimelineMetrics {
    val isoDay = dateKey.isoDayOfWeek()
    val sched = if (config.differentSleepPerDay) {
        config.perDaySleep[isoDay]
    } else null
    val wakeMin = sched?.wakeMinutes ?: config.defaultWakeMinutes
    val sleepMin = sched?.sleepMinutes ?: config.defaultSleepMinutes

    val totalAwake = if (sleepMin > wakeMin) {
        sleepMin - wakeMin
    } else {
        (1440 - wakeMin) + sleepMin
    }.coerceAtLeast(60)

    val inSleep = SleepWindowHelper.isMinuteInSleep(
        minuteOfDay = nowMinutes,
        schedule = SleepSchedule(sleepMinutes = sleepMin, wakeMinutes = wakeMin)
    )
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
    val overrunMin = if (inSleep) {
        BedtimeOverrunPolicy.computeOverrunMinutes(nowMinutes, wakeMin, sleepMin)
    } else {
        0
    }
    return DayTimelineMetrics(
        wakeMinutes = wakeMin,
        sleepMinutes = sleepMin,
        percentFinished = pct,
        remainingMinutes = remaining,
        isInSleepHours = inSleep,
        overrunMinutes = overrunMin,
        overrunSeverity = BedtimeOverrunPolicy.resolveSeverity(overrunMin)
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
 * Flat, opaque, zero-overlap Top 24-Hour Day Timeline Bar placed cleanly inside Scaffold topBar.
 * No floating transparency, no double clipping, and no stencil clipPath in Canvas.
 */
@Composable
fun PinnedDayTimelineBar(
    config: TimelineConfig,
    selectedDate: DateKey = DateKey.today(),
    onShiftDate: (Int) -> Unit = {},
    onSelectDate: (DateKey) -> Unit = {},
    onJumpToday: () -> Unit = {},
    onOpenClock: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val today = remember { DateKey.today() }
    val nowMinutes = rememberCurrentMinuteOfDay()
    val metrics = remember(nowMinutes, selectedDate, config) {
        computeTimelineMetrics(nowMinutes, selectedDate, config)
    }
    var compactPill by remember { mutableStateOf(false) }
    var showDateJumpDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.statusBars)
            .clickable { compactPill = !compactPill }
            .testTag("pinned_day_timeline_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (compactPill) 4.dp else 6.dp),
            verticalArrangement = Arrangement.spacedBy(if (compactPill) 0.dp else 5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(PillShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable(onClick = onOpenClock)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("top_clock_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = formatTimeMinutes(nowMinutes),
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    IconButton(
                        onClick = { onShiftDate(-1) },
                        modifier = Modifier.testTag("top_date_prev_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Prev day",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedDate != today) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        else Color.Transparent,
                        onClick = { showDateJumpDialog = true },
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .minimumInteractiveComponentSize()
                            .testTag("top_date_jump_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = null,
                                tint = if (selectedDate.isFriday()) adatyColors.fridayText else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${strings.weekdayShort(selectedDate.isoDayOfWeek())} ${selectedDate.day} ${strings.monthName(selectedDate.month).take(3)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedDate.isFriday()) adatyColors.fridayText else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { onShiftDate(1) },
                        modifier = Modifier.testTag("top_date_next_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next day",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (selectedDate != today) {
                        TextButton(
                            onClick = onJumpToday,
                            modifier = Modifier.testTag("top_date_today_btn")
                        ) {
                            Text(
                                text = strings.today,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (metrics.isInSleepHours) {
                        val negText = BedtimeOverrunPolicy.formatNegativeElapsed(metrics.overrunMinutes)
                        BedtimeOverrunBadge(
                            overrunMinutes = metrics.overrunMinutes,
                            severity = metrics.overrunSeverity,
                            isDark = adatyColors.isDark,
                            accessibilityText = strings.timelineOverrunContentDescFormat.format(negText)
                        )
                    } else {
                        Text(
                            text = "${metrics.percentFinished}%",
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = adatyColors.emeraldAccent,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .clip(PillShape)
                                .background(adatyColors.emeraldSoft)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("top_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = strings.navSettings,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (!compactPill) {
                TimelineTrackCanvas(
                    nowMinutes = nowMinutes,
                    wakeMinutes = metrics.wakeMinutes,
                    sleepMinutes = metrics.sleepMinutes,
                    slots = config.slots,
                    darkHeaderStyle = adatyColors.isDark,
                    barHeightDp = 7f,
                    isInSleepHours = metrics.isInSleepHours,
                    overrunSeverity = metrics.overrunSeverity
                )
            }
        }
        HorizontalDivider(
            thickness = 0.8.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }

    if (showDateJumpDialog) {
        TopBarDateJumpDialog(
            selectedDate = selectedDate,
            today = today,
            onSelectDate = { picked ->
                onSelectDate(picked)
                showDateJumpDialog = false
            },
            onDismiss = { showDateJumpDialog = false }
        )
    }
}

@Composable
private fun TopBarDateJumpDialog(
    selectedDate: DateKey,
    today: DateKey,
    onSelectDate: (DateKey) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var cursorMonth by remember { mutableStateOf(MonthKey(selectedDate.year, selectedDate.month)) }
    val weeks = remember(cursorMonth) {
        DateGridHelper.buildMonthGrid(cursorMonth, startIsoDay = 1)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { cursorMonth = cursorMonth.plusMonths(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev month")
                }
                Text(
                    text = "${strings.monthName(cursorMonth.month)} ${cursorMonth.year}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { cursorMonth = cursorMonth.plusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    (1..7).forEach { isoDay ->
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.weekdayShort(isoDay).take(2),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                weeks.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        row.days.forEach { day ->
                            val inMonth = day.month == cursorMonth.month
                            val isSelected = day == selectedDate
                            val isToday = day == today
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isToday -> MaterialTheme.colorScheme.primaryContainer
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable { onSelectDate(day) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = day.day.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        !inMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                        isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelectDate(today) }) {
                Text(strings.today, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close)
            }
        }
    )
}

/**
 * Lightweight O(1) 24-hour track without clipPath stencil overhead.
 * Uses pure drawRoundRect / drawRect / drawCircle GPU primitives.
 */
@Composable
private fun TimelineTrackCanvas(
    nowMinutes: Int,
    wakeMinutes: Int,
    sleepMinutes: Int,
    slots: List<SlotEntity>,
    darkHeaderStyle: Boolean,
    barHeightDp: Float,
    isInSleepHours: Boolean = false,
    overrunSeverity: OverrunSeverity = OverrunSeverity.NONE
) {
    val alertAccent = remember(overrunSeverity, darkHeaderStyle) {
        bedtimeOverrunAccentColor(overrunSeverity, darkHeaderStyle)
    }
    val sleepColor = if (isInSleepHours) {
        alertAccent.copy(alpha = if (darkHeaderStyle) 0.28f else 0.20f)
    } else if (darkHeaderStyle) {
        Color(0xFF0A101B)
    } else {
        Color(0xFFD5EDF5)
    }
    val awakeRemainingColor = if (darkHeaderStyle) Color(0xFF17253B) else Color(0xFFE1F3F9)
    val neonPassedBrush = remember(darkHeaderStyle, isInSleepHours, alertAccent) {
        Brush.horizontalGradient(
            colors = if (isInSleepHours) {
                listOf(Color(0xFFFFB74D), alertAccent)
            } else if (darkHeaderStyle) {
                listOf(Color(0xFF00F0FF), Color(0xFFE040FB), Color(0xFF00FF88))
            } else {
                listOf(Color(0xFF00B8D4), Color(0xFFD500F9), Color(0xFF00C853))
            }
        )
    }
    val arrowColor = if (isInSleepHours) {
        alertAccent
    } else if (darkHeaderStyle) {
        Color(0xFF00FF88)
    } else {
        Color(0xFF00B8D4)
    }
    val slotDotColor = if (darkHeaderStyle) Color(0xFFFFFFFF) else Color(0xFF07131F)
    val outlineColor = if (isInSleepHours) {
        alertAccent.copy(alpha = 0.55f)
    } else if (darkHeaderStyle) {
        Color(0xFF00F0FF).copy(alpha = 0.35f)
    } else {
        Color(0xFF00B8D4).copy(alpha = 0.35f)
    }

    val totalHeight = (barHeightDp + 10f).dp

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeight)
    ) {
        val barTop = 5.dp.toPx()
        val barHeight = barHeightDp.dp.toPx()
        val totalWidth = size.width
        val radius = barHeight / 2f
        val corner = CornerRadius(radius, radius)

        fun xOf(minute: Int): Float = (minute.coerceIn(0, 1440) / 1440f) * totalWidth

        // 1. Base remaining waking track
        drawRoundRect(
            color = awakeRemainingColor,
            topLeft = Offset(0f, barTop),
            size = Size(totalWidth, barHeight),
            cornerRadius = corner
        )

        // 2. Passed portion up to nowMinutes
        val nowX = xOf(nowMinutes)
        if (nowX > 0f) {
            drawRoundRect(
                brush = neonPassedBrush,
                topLeft = Offset(0f, barTop),
                size = Size(nowX, barHeight),
                cornerRadius = corner
            )
        }

        // 3. Sleep intervals (drawn directly with matching corners when at edges)
        if (sleepMinutes > wakeMinutes) {
            val wakeX = xOf(wakeMinutes)
            val sleepX = xOf(sleepMinutes)
            if (wakeX > 0f) {
                drawRoundRect(
                    color = sleepColor,
                    topLeft = Offset(0f, barTop),
                    size = Size(wakeX, barHeight),
                    cornerRadius = corner
                )
            }
            if (sleepX < totalWidth) {
                drawRoundRect(
                    color = sleepColor,
                    topLeft = Offset(sleepX, barTop),
                    size = Size(totalWidth - sleepX, barHeight),
                    cornerRadius = corner
                )
            }
        } else if (sleepMinutes < wakeMinutes) {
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

        // Subtle outer stroke
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(0f, barTop),
            size = Size(totalWidth, barHeight),
            cornerRadius = corner,
            style = Stroke(width = 0.8.dp.toPx())
        )

        // Slot marker dots
        val dotRadius = (barHeight * 0.25f).coerceIn(2.dp.toPx(), 2.8.dp.toPx())
        slots.forEach { slot ->
            val x = xOf(slot.timeMinutes).coerceIn(radius, (totalWidth - radius).coerceAtLeast(radius))
            drawCircle(
                color = slotDotColor.copy(alpha = 0.82f),
                radius = dotRadius,
                center = Offset(x, barTop + barHeight / 2f)
            )
        }

        // Current-time indicator needle
        val arrowX = xOf(nowMinutes).coerceIn(4.dp.toPx(), (totalWidth - 4.dp.toPx()).coerceAtLeast(4.dp.toPx()))
        drawLine(
            color = arrowColor,
            start = Offset(arrowX, barTop - 2.dp.toPx()),
            end = Offset(arrowX, barTop + barHeight + 2.dp.toPx()),
            strokeWidth = 2.dp.toPx()
        )
        drawCircle(
            color = Color.White,
            radius = 2.2.dp.toPx(),
            center = Offset(arrowX, barTop + barHeight / 2f)
        )
    }
}
