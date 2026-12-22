package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.DayEntryEntity
import com.example.data.HabitEntity
import com.example.data.RecurrenceEngine
import com.example.data.SleepWindowHelper
import com.example.localization.LocalAppStrings
import com.example.util.DateKey
import com.example.util.formatTimeMinutes
import java.util.Calendar

private val HourRowHeight: Dp = 60.dp
private val SleepGapHeight: Dp = 26.dp
private val AxisWidth: Dp = 48.dp
private val BlockShape = RoundedCornerShape(8.dp)
private val AllDayChipShape = RoundedCornerShape(6.dp)

private data class TimedPlacement(
    val habit: HabitEntity,
    val startMin: Int,
    val endMin: Int,
    val colIndex: Int,
    val colCount: Int,
    val done: Boolean
)

/**
 * Google Calendar-style Day / 3-Day / Week hourly timeline grid.
 * Completely hides and locks hours that fall inside the user's configured sleep window.
 */
@Composable
fun CalendarHourlyGrid(
    dates: List<DateKey>,
    habits: List<HabitEntity>,
    entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
    settings: AppSettings,
    onOpenDay: (DateKey) -> Unit,
    onHabitClick: (HabitEntity, DateKey) -> Unit,
    onEmptyHourClick: (DateKey, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val today = remember { DateKey.today() }
    val density = LocalDensity.current

    val visibleHours = remember(settings, dates) {
        SleepWindowHelper.visibleHoursForDates(settings, dates)
    }
    val awakeSegments = remember(visibleHours) {
        SleepWindowHelper.splitIntoAwakeSegments(visibleHours)
    }

    // Current time minutes for accent line
    val nowMinutes = remember {
        val cal = Calendar.getInstance()
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    // Map each displayed day -> (allDayHabits, timedPlacements)
    val daySchedules = remember(dates, habits, entriesByDate) {
        dates.map { date ->
            val iso = date.toIsoString()
            val dayEntries = entriesByDate[iso].orEmpty()
            val applicable = habits.filter { it.appliesToDate(iso) }
            val allDay = applicable.filter { !it.hasTimedRange() }
            val timed = applicable.filter { it.hasTimedRange() }
                .sortedBy { it.startMinutes ?: 0 }
            val placements = computeOverlapPlacements(timed, dayEntries)
            Triple(date, allDay, placements)
        }
    }

    // Precompute vertical Y offset for each visible hour
    val hourTopDp = remember(awakeSegments) {
        val map = HashMap<Int, Dp>(24)
        var cursor = 0.dp
        awakeSegments.forEachIndexed { segIdx, seg ->
            if (segIdx > 0) cursor += SleepGapHeight
            seg.forEach { h ->
                map[h] = cursor
                cursor += HourRowHeight
            }
        }
        map to cursor
    }
    val hourOffsets = hourTopDp.first
    val totalGridHeight = hourTopDp.second

    // Initialize scroll directly near current hour on first frame (no jarring post-render jump)
    val initialScrollPx = remember(dates.firstOrNull(), hourOffsets, visibleHours, density) {
        if (dates.contains(today)) {
            val targetHour = (nowMinutes / 60 - 1).coerceAtLeast(0)
            val yDp = hourOffsets[targetHour] ?: hourOffsets[visibleHours.firstOrNull() ?: 7] ?: 0.dp
            with(density) { yDp.roundToPx() }.coerceAtLeast(0)
        } else {
            0
        }
    }
    val scrollState = rememberScrollState(initial = initialScrollPx)

    val maxAllDayCount = remember(daySchedules) {
        daySchedules.maxOfOrNull { it.second.size } ?: 0
    }

    Column(modifier = modifier.fillMaxSize()) {
        // --- Sticky Day Headers ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(top = 6.dp, bottom = 6.dp)
        ) {
            Spacer(modifier = Modifier.width(AxisWidth))
            daySchedules.forEach { (date, _, _) ->
                val isToday = date == today
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenDay(date) }
                        .padding(vertical = 2.dp)
                ) {
                    Text(
                        text = strings.weekdayShort(date.isoDayOfWeek()),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isToday) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                if (isToday) MaterialTheme.colorScheme.primary
                                else Color.Transparent
                            )
                    ) {
                        Text(
                            text = date.day.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isToday) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // --- Sticky All-Day ("Ganztägig") Strip ---
        if (maxAllDayCount > 0) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = strings.calAllDayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    modifier = Modifier
                        .width(AxisWidth)
                        .padding(horizontal = 2.dp, vertical = 4.dp)
                )
                daySchedules.forEach { (date, allDayHabits, _) ->
                    val iso = date.toIsoString()
                    val dayEntries = entriesByDate[iso].orEmpty()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 1.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        allDayHabits.take(3).forEach { habit ->
                            val done = dayEntries[habit.id]?.done == true
                            Surface(
                                shape = AllDayChipShape,
                                color = Color(habit.colorHex).copy(alpha = if (done) 0.45f else 0.85f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onHabitClick(habit, date) }
                            ) {
                                Text(
                                    text = habit.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (allDayHabits.size > 3) {
                            Text(
                                text = "+${allDayHabits.size - 3}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { onOpenDay(date) }
                                    .padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // --- Scrollable Hourly Grid (Awake Hours ONLY — Sleep Hours Hidden & Locked) ---
        if (visibleHours.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.calSleepHiddenLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    awakeSegments.forEachIndexed { segIdx, segment ->
                        if (segIdx > 0) {
                            // Subtle non-interactive sleep gap banner (cannot be tapped!)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(SleepGapHeight)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bedtime,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.calSleepHiddenLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        segment.forEach { hour ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(HourRowHeight)
                            ) {
                                // Hour axis label
                                Box(
                                    modifier = Modifier
                                        .width(AxisWidth)
                                        .fillMaxHeight()
                                        .padding(end = 6.dp, top = 2.dp),
                                    contentAlignment = Alignment.TopEnd
                                ) {
                                    Text(
                                        text = "${hour.toString().padStart(2, '0')}:00",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                // Day hour cells (locked/masked if this specific day is asleep during this hour)
                                daySchedules.forEach { (date, _, _) ->
                                    val daySleep = SleepWindowHelper.scheduleForDate(settings, date)
                                    val cellAsleep = SleepWindowHelper.isHourFullyInSleep(hour, daySleep)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .background(
                                                if (cellAsleep) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                                else Color.Transparent
                                            )
                                            .border(
                                                width = 0.5.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                            )
                                            .then(
                                                if (!cellAsleep) {
                                                    Modifier
                                                        .clickable { onEmptyHourClick(date, hour * 60) }
                                                        .testTag("cal_cell_${date.toIsoString()}_$hour")
                                                } else {
                                                    Modifier
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(84.dp))
                }

                // --- Timed Habit Event Blocks Overlay ---
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(totalGridHeight)
                ) {
                    Spacer(modifier = Modifier.width(AxisWidth))
                    daySchedules.forEach { (date, _, placements) ->
                        val isToday = date == today
                        val daySleep = SleepWindowHelper.scheduleForDate(settings, date)
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            val colWidth = maxWidth

                            placements.forEach { p ->
                                // Never render timed blocks fully hidden in sleep
                                if (!SleepWindowHelper.isRangeOverlappingSleep(p.startMin, p.endMin, daySleep)) {
                                    val startHour = (p.startMin / 60).coerceIn(0, 23)
                                    val baseHourOffset = hourOffsets[startHour] ?: return@forEach
                                    val topDp = baseHourOffset + HourRowHeight * ((p.startMin % 60) / 60f)
                                    val durationMin = (p.endMin - p.startMin).coerceAtLeast(15)
                                    val heightDp = (HourRowHeight * (durationMin / 60f)).coerceAtLeast(24.dp)
                                    val itemW = colWidth / p.colCount.coerceAtLeast(1)
                                    val leftDp = itemW * p.colIndex

                                    val blockColor = Color(p.habit.colorHex)
                                    Box(
                                        modifier = Modifier
                                            .offset(x = leftDp + 1.dp, y = topDp + 1.dp)
                                            .width((itemW - 2.dp).coerceAtLeast(14.dp))
                                            .height((heightDp - 2.dp).coerceAtLeast(20.dp))
                                            .clip(BlockShape)
                                            .background(blockColor.copy(alpha = if (p.done) 0.55f else 0.90f))
                                            .clickable { onHabitClick(p.habit, date) }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                if (p.done) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                }
                                                Text(
                                                    text = p.habit.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = if (dates.size >= 7) 9.sp else 11.sp,
                                                    lineHeight = if (dates.size >= 7) 10.sp else 13.sp,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = if (heightDp >= 44.dp) 2 else 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (heightDp >= 42.dp && dates.size <= 3) {
                                                Text(
                                                    text = "${formatTimeMinutes(p.startMin)}–${formatTimeMinutes(p.endMin)} · ${
                                                        RecurrenceEngine.formatDuration(p.startMin, p.endMin, strings)
                                                    }",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.sp,
                                                    color = Color.White.copy(alpha = 0.9f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Current time indicator line on today's column
                            if (isToday) {
                                val nowHour = (nowMinutes / 60).coerceIn(0, 23)
                                val nowBase = hourOffsets[nowHour]
                                if (nowBase != null) {
                                    val nowY = nowBase + HourRowHeight * ((nowMinutes % 60) / 60f)
                                    Box(
                                        modifier = Modifier
                                            .offset(y = nowY)
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .background(MaterialTheme.colorScheme.error)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun computeOverlapPlacements(
    habits: List<HabitEntity>,
    dayEntries: Map<Long, DayEntryEntity>
): List<TimedPlacement> {
    if (habits.isEmpty()) return emptyList()
    val result = ArrayList<TimedPlacement>(habits.size)
    // Group overlapping intervals into clusters
    val cluster = mutableListOf<HabitEntity>()
    var clusterEnd = -1

    fun flushCluster() {
        if (cluster.isEmpty()) return
        val cols = mutableListOf<Int>() // last endMinute per column
        val assignedCol = IntArray(cluster.size)
        cluster.forEachIndexed { idx, h ->
            val s = h.startMinutes ?: 0
            val e = h.endMinutes ?: (s + 60)
            var found = -1
            for (c in cols.indices) {
                if (cols[c] <= s) {
                    found = c
                    break
                }
            }
            if (found >= 0) {
                cols[found] = e
                assignedCol[idx] = found
            } else {
                cols.add(e)
                assignedCol[idx] = cols.lastIndex
            }
        }
        val totalCols = cols.size.coerceAtLeast(1)
        cluster.forEachIndexed { idx, h ->
            val s = h.startMinutes ?: 0
            val e = h.endMinutes ?: (s + 60)
            result.add(
                TimedPlacement(
                    habit = h,
                    startMin = s,
                    endMin = e,
                    colIndex = assignedCol[idx],
                    colCount = totalCols,
                    done = dayEntries[h.id]?.done == true
                )
            )
        }
        cluster.clear()
        clusterEnd = -1
    }

    for (h in habits) {
        val s = h.startMinutes ?: continue
        val e = h.endMinutes ?: continue
        if (e <= s) continue
        if (cluster.isNotEmpty() && s >= clusterEnd) {
            flushCluster()
        }
        cluster.add(h)
        if (e > clusterEnd) clusterEnd = e
    }
    flushCluster()
    return result
}
