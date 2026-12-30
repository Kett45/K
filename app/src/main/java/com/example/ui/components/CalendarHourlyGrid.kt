package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.AppSettings
import com.example.data.DayEntryEntity
import com.example.data.HabitEntity
import com.example.data.RecurrenceEngine
import com.example.data.ReminderEntity
import com.example.data.SettingsStore
import com.example.data.SleepWindowHelper
import com.example.localization.LocalAppStrings
import com.example.util.DateKey
import com.example.util.formatTimeMinutes
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val SleepGapHeight: Dp = 26.dp
private val AxisWidth: Dp = 48.dp
private val BlockShape = RoundedCornerShape(8.dp)
private val AllDayChipShape = RoundedCornerShape(6.dp)
private val BadgeShape = RoundedCornerShape(999.dp)

private data class TimedPlacement(
    val habit: HabitEntity,
    val startMin: Int,
    val endMin: Int,
    val colIndex: Int,
    val colCount: Int,
    val done: Boolean,
    val isReminderOnly: Boolean = false
)

private data class ActiveBlockDrag(
    val habit: HabitEntity,
    val date: DateKey,
    val originalStartMin: Int,
    val originalEndMin: Int,
    val durationMin: Int,
    val colIndex: Int,
    val colCount: Int,
    val currentTopPx: Float,
    val candidateStartMin: Int,
    val candidateEndMin: Int,
    val blockedBySleep: Boolean
)

/**
 * Google Calendar-style Day / 3-Day / Week hourly timeline grid.
 * Completely hides and locks hours that fall inside the user's configured sleep window.
 * Supports:
 * - Reminder-only habits placed directly at their alarm time (decluttering the All-Day strip)
 * - 2-finger vertical pinch-to-zoom between full-day overview and fine hourly detail
 * - Horizontal swipe left/right to shift periods (RTL-aware)
 * - Long-press vertical drag-and-drop rescheduling with 15-minute snapping
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalendarHourlyGrid(
    dates: List<DateKey>,
    habits: List<HabitEntity>,
    entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
    settings: AppSettings,
    onOpenDay: (DateKey) -> Unit,
    onHabitClick: (HabitEntity, DateKey) -> Unit,
    onEmptyHourClick: (DateKey, Int) -> Unit,
    reminders: List<ReminderEntity> = emptyList(),
    onShiftPeriod: ((Int) -> Unit)? = null,
    onHabitLongClick: ((HabitEntity, DateKey) -> Unit)? = null,
    onRescheduleHabit: ((HabitEntity, DateKey, Int, Int) -> Unit)? = null,
    onRescheduleBlockedBySleep: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val today = remember { DateKey.today() }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val coroutineScope = rememberCoroutineScope()

    var hourHeightDpValue by remember {
        mutableFloatStateOf(
            CalendarGridMath.clampHourHeightDp(SettingsStore.readCalendarHourHeightDp(context))
        )
    }
    val hourRowHeight: Dp = hourHeightDpValue.dp
    var isPinching by remember { mutableStateOf(false) }
    var swipeVisualOffsetPx by remember { mutableFloatStateOf(0f) }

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

    val remindersByHabitId = remember(reminders) {
        reminders.groupBy { it.habitId }
    }

    // Map each displayed day -> (allDayHabits, timedAndReminderPlacements)
    val daySchedules = remember(dates, habits, entriesByDate, remindersByHabitId) {
        dates.map { date ->
            val iso = date.toIsoString()
            val dayEntries = entriesByDate[iso].orEmpty()
            val applicable = habits.filter { it.appliesToDate(iso) }
            val (allDay, scheduled) = CalendarGridMath.partitionDayHabits(
                applicableHabits = applicable,
                isoDayOfWeek = date.isoDayOfWeek(),
                remindersByHabitId = remindersByHabitId
            )
            val placements = computeOverlapPlacements(scheduled, dayEntries)
            Triple(date, allDay, placements)
        }
    }

    // Precompute vertical Y offset for each visible hour
    val hourTopDp = remember(awakeSegments, hourHeightDpValue) {
        val rowDp = hourHeightDpValue.dp
        val map = HashMap<Int, Dp>(24)
        var cursor = 0.dp
        awakeSegments.forEachIndexed { segIdx, seg ->
            if (segIdx > 0) cursor += SleepGapHeight
            seg.forEach { h ->
                map[h] = cursor
                cursor += rowDp
            }
        }
        map to cursor
    }
    val hourOffsets = hourTopDp.first
    val totalGridHeight = hourTopDp.second

    val hourRowHeightPx = remember(density, hourHeightDpValue) {
        with(density) { hourHeightDpValue.dp.toPx() }
    }
    val sleepGapHeightPx = remember(density) { with(density) { SleepGapHeight.toPx() } }
    val totalGridHeightPx = remember(density, totalGridHeight) { with(density) { totalGridHeight.toPx() } }
    val swipeThresholdPx = remember(density) { with(density) { 56.dp.toPx() } }
    val swipeMaxVisualPx = remember(density) { with(density) { 44.dp.toPx() } }

    var activeDrag by remember { mutableStateOf<ActiveBlockDrag?>(null) }

    val latestAwakeSegments by rememberUpdatedState(awakeSegments)
    val latestOnReschedule by rememberUpdatedState(onRescheduleHabit)
    val latestOnSleepBlocked by rememberUpdatedState(onRescheduleBlockedBySleep)
    val latestOnHabitLongClick by rememberUpdatedState(onHabitLongClick)
    val latestTotalGridHeightPx by rememberUpdatedState(totalGridHeightPx)
    val latestHourRowHeightPx by rememberUpdatedState(hourRowHeightPx)
    val latestOnShiftPeriod by rememberUpdatedState(onShiftPeriod)
    val latestDatesCount by rememberUpdatedState(dates.size)
    val latestIsRtl by rememberUpdatedState(isRtl)
    val latestActiveDrag by rememberUpdatedState(activeDrag)

    // Initialize scroll directly near current hour on first frame (no jarring post-render jump)
    val initialScrollPx = remember(dates.firstOrNull(), visibleHours, density) {
        if (dates.contains(today)) {
            val targetHour = (nowMinutes / 60 - 1).coerceAtLeast(0)
            val yDp = hourOffsets[targetHour] ?: hourOffsets[visibleHours.firstOrNull() ?: 7] ?: 0.dp
            with(density) { yDp.roundToPx() }.coerceAtLeast(0)
        } else {
            0
        }
    }
    val scrollState = rememberScrollState(initial = initialScrollPx)

    // Keep visual swipe offset reset when displayed dates change
    LaunchedEffect(dates) {
        swipeVisualOffsetPx = 0f
    }

    val maxAllDayCount = remember(daySchedules) {
        daySchedules.maxOfOrNull { it.second.size } ?: 0
    }

    val horizontalSwipeModifier = if (onShiftPeriod != null) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var totalDx = 0f
                var totalDy = 0f
                var lockedHorizontal = false
                var sawMultiTouch = false
                val touchSlop = viewConfiguration.touchSlop

                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.isEmpty()) break
                    if (pressed.size >= 2 || latestActiveDrag != null || isPinching) {
                        sawMultiTouch = true
                        swipeVisualOffsetPx = 0f
                        continue
                    }
                    if (sawMultiTouch) continue

                    val change = pressed.first()
                    val delta = change.positionChange()
                    totalDx += delta.x
                    totalDy += delta.y

                    if (!lockedHorizontal) {
                        if (abs(totalDx) > touchSlop * 1.5f && abs(totalDx) > abs(totalDy) * 1.5f) {
                            lockedHorizontal = true
                        }
                    }
                    if (lockedHorizontal) {
                        change.consume()
                        swipeVisualOffsetPx = (totalDx * 0.4f).coerceIn(-swipeMaxVisualPx, swipeMaxVisualPx)
                    }
                }

                swipeVisualOffsetPx = 0f
                if (!sawMultiTouch && lockedHorizontal &&
                    CalendarGridMath.shouldTriggerHorizontalSwipe(totalDx, totalDy, swipeThresholdPx)
                ) {
                    val dir = CalendarGridMath.resolveSwipeShiftDirection(totalDx, latestIsRtl)
                    val step = CalendarGridMath.computeSwipeDayStep(latestDatesCount)
                    if (dir != 0) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnShiftPeriod?.invoke(dir * step)
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clipToBounds()
            .then(horizontalSwipeModifier)
            .graphicsLayer { translationX = swipeVisualOffsetPx }
    ) {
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
                                    .combinedClickable(
                                        onClick = { onHabitClick(habit, date) },
                                        onLongClick = onHabitLongClick?.let { callback ->
                                            {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                callback(habit, date)
                                            }
                                        }
                                    )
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
                    .clipToBounds()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            var didPinch = false
                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                if (pressed.size >= 2 && latestActiveDrag == null) {
                                    didPinch = true
                                    isPinching = true
                                    val zoom = event.calculateZoom()
                                    if (zoom.isFinite() && zoom != 1f && abs(zoom - 1f) > 0.002f) {
                                        val centroid = event.calculateCentroid(useCurrent = true)
                                        val oldDp = hourHeightDpValue
                                        val newDp = CalendarGridMath.clampHourHeightDp(oldDp * zoom)
                                        if (abs(newDp - oldDp) >= 0.05f) {
                                            val oldPx = with(density) { oldDp.dp.toPx() }
                                            val newPx = with(density) { newDp.dp.toPx() }
                                            val targetScroll = CalendarGridMath.computeAnchoredScrollPx(
                                                currentScrollPx = scrollState.value,
                                                touchMidYInViewportPx = centroid.y,
                                                oldHourHeightPx = oldPx,
                                                newHourHeightPx = newPx,
                                                maxScrollPx = scrollState.maxValue
                                            )
                                            hourHeightDpValue = newDp
                                            coroutineScope.launch {
                                                scrollState.scrollTo(targetScroll)
                                            }
                                        }
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            }
                            if (didPinch) {
                                isPinching = false
                                SettingsStore.writeCalendarHourHeightDp(context, hourHeightDpValue)
                            }
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState, enabled = activeDrag == null && !isPinching)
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
                                        .height(hourRowHeight)
                                ) {
                                    // Hour axis label
                                    Box(
                                        modifier = Modifier
                                            .width(AxisWidth)
                                            .fillMaxHeight()
                                            .padding(end = 6.dp, top = 1.dp),
                                        contentAlignment = Alignment.TopEnd
                                    ) {
                                        Text(
                                            text = "${hour.toString().padStart(2, '0')}:00",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = if (hourHeightDpValue < 32f) 8.sp else 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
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
                        val latestDaySleep by rememberUpdatedState(daySleep)

                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            val colWidth = maxWidth

                            val minBlockHeightDp = (hourHeightDpValue * 0.55f).dp.coerceIn(14.dp, 24.dp)

                            placements.forEach { p ->
                                // Never render timed blocks fully hidden in sleep
                                if (!SleepWindowHelper.isRangeOverlappingSleep(p.startMin, p.endMin, daySleep)) {
                                    val startHour = (p.startMin / 60).coerceIn(0, 23)
                                    val baseHourOffset = hourOffsets[startHour] ?: return@forEach
                                    val topDp = baseHourOffset + hourRowHeight * ((p.startMin % 60) / 60f)
                                    val durationMin = (p.endMin - p.startMin).coerceAtLeast(15)
                                    val heightDp = (hourRowHeight * (durationMin / 60f)).coerceAtLeast(minBlockHeightDp)
                                    val itemW = colWidth / p.colCount.coerceAtLeast(1)
                                    val leftDp = itemW * p.colIndex

                                    val isBeingDragged = activeDrag?.let {
                                        it.habit.id == p.habit.id &&
                                            it.date == date &&
                                            it.originalStartMin == p.startMin
                                    } == true

                                    val originTopPx = with(density) { topDp.toPx() }
                                    val latestOriginTopPx by rememberUpdatedState(originTopPx)
                                    val blockColor = Color(p.habit.colorHex)

                                    val canDragReschedule = onRescheduleHabit != null && !p.isReminderOnly
                                    val dragModifier = if (canDragReschedule) {
                                        Modifier.pointerInput(p.habit.id, date, p.startMin, p.endMin) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    if (latestOnReschedule == null) return@detectDragGesturesAfterLongPress
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    activeDrag = ActiveBlockDrag(
                                                        habit = p.habit,
                                                        date = date,
                                                        originalStartMin = p.startMin,
                                                        originalEndMin = p.endMin,
                                                        durationMin = durationMin,
                                                        colIndex = p.colIndex,
                                                        colCount = p.colCount,
                                                        currentTopPx = latestOriginTopPx,
                                                        candidateStartMin = p.startMin,
                                                        candidateEndMin = p.endMin,
                                                        blockedBySleep = false
                                                    )
                                                },
                                                onDrag = { change, dragAmount ->
                                                    val current = activeDrag ?: return@detectDragGesturesAfterLongPress
                                                    change.consume()
                                                    val nextY = (current.currentTopPx + dragAmount.y)
                                                        .coerceIn(0f, latestTotalGridHeightPx)
                                                    val rawMinute = CalendarRescheduleHelper.minuteFromGridY(
                                                        yPx = nextY,
                                                        hourRowHeightPx = latestHourRowHeightPx,
                                                        sleepGapHeightPx = sleepGapHeightPx,
                                                        awakeSegments = latestAwakeSegments
                                                    ) ?: return@detectDragGesturesAfterLongPress
                                                    val resolved = CalendarRescheduleHelper.resolveDropRange(
                                                        rawStartMinutes = rawMinute,
                                                        durationMinutes = current.durationMin,
                                                        schedule = latestDaySleep
                                                    )
                                                    if (resolved.startMinutes != current.candidateStartMin ||
                                                        resolved.blockedBySleep != current.blockedBySleep
                                                    ) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    activeDrag = current.copy(
                                                        currentTopPx = nextY,
                                                        candidateStartMin = resolved.startMinutes,
                                                        candidateEndMin = resolved.endMinutes,
                                                        blockedBySleep = resolved.blockedBySleep
                                                    )
                                                },
                                                onDragEnd = {
                                                    val finished = activeDrag
                                                    activeDrag = null
                                                    if (finished != null) {
                                                        if (finished.blockedBySleep) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            latestOnSleepBlocked?.invoke()
                                                        } else if (finished.candidateStartMin != finished.originalStartMin) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            latestOnReschedule?.invoke(
                                                                finished.habit,
                                                                finished.date,
                                                                finished.candidateStartMin,
                                                                finished.candidateEndMin
                                                            )
                                                        } else {
                                                            latestOnHabitLongClick?.invoke(
                                                                finished.habit,
                                                                finished.date
                                                            )
                                                        }
                                                    }
                                                },
                                                onDragCancel = {
                                                    activeDrag = null
                                                }
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }

                                    Box(
                                        modifier = Modifier
                                            .offset(x = leftDp + 1.dp, y = topDp + 1.dp)
                                            .width((itemW - 2.dp).coerceAtLeast(14.dp))
                                            .height((heightDp - 2.dp).coerceAtLeast(12.dp))
                                            .alpha(if (isBeingDragged) 0.25f else 1f)
                                            .clip(BlockShape)
                                            .background(
                                                blockColor.copy(
                                                    alpha = when {
                                                        p.done -> 0.48f
                                                        p.isReminderOnly -> 0.82f
                                                        else -> 0.90f
                                                    }
                                                )
                                            )
                                            .then(
                                                when {
                                                    isBeingDragged -> Modifier.border(
                                                        width = 1.dp,
                                                        color = blockColor,
                                                        shape = BlockShape
                                                    )
                                                    p.isReminderOnly -> Modifier.border(
                                                        width = 1.dp,
                                                        color = Color.White.copy(alpha = 0.65f),
                                                        shape = BlockShape
                                                    )
                                                    else -> Modifier
                                                }
                                            )
                                            .then(
                                                if (canDragReschedule) {
                                                    Modifier.clickable { onHabitClick(p.habit, date) }
                                                } else {
                                                    Modifier.combinedClickable(
                                                        onClick = { onHabitClick(p.habit, date) },
                                                        onLongClick = onHabitLongClick?.let { callback ->
                                                            {
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                callback(p.habit, date)
                                                            }
                                                        }
                                                    )
                                                }
                                            )
                                            .then(dragModifier)
                                            .padding(horizontal = 3.dp, vertical = 1.dp)
                                            .testTag("cal_event_block_${p.habit.id}_${date.toIsoString()}")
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
                                                        modifier = Modifier.size(if (hourHeightDpValue < 32f) 9.dp else 11.dp)
                                                    )
                                                } else if (p.isReminderOnly) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Notifications,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(if (hourHeightDpValue < 32f) 8.dp else 10.dp)
                                                    )
                                                }
                                                Text(
                                                    text = p.habit.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = when {
                                                        hourHeightDpValue < 30f -> 8.sp
                                                        dates.size >= 7 -> 9.sp
                                                        else -> 11.sp
                                                    },
                                                    lineHeight = when {
                                                        hourHeightDpValue < 30f -> 9.sp
                                                        dates.size >= 7 -> 10.sp
                                                        else -> 13.sp
                                                    },
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = if (heightDp >= 44.dp) 2 else 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (heightDp >= 42.dp && dates.size <= 3) {
                                                val subLabel = if (p.isReminderOnly) {
                                                    formatTimeMinutes(p.startMin)
                                                } else {
                                                    "${formatTimeMinutes(p.startMin)}–${formatTimeMinutes(p.endMin)} · ${
                                                        RecurrenceEngine.formatDuration(p.startMin, p.endMin, strings)
                                                    }"
                                                }
                                                Text(
                                                    text = subLabel,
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

                            // Elevated snapped preview + floating time badge for the actively dragged block
                            val drag = activeDrag
                            if (drag != null && drag.date == date) {
                                val candStartHour = (drag.candidateStartMin / 60).coerceIn(0, 23)
                                val candBaseOffset = hourOffsets[candStartHour]
                                val previewTopDp = if (candBaseOffset != null) {
                                    candBaseOffset + hourRowHeight * ((drag.candidateStartMin % 60) / 60f)
                                } else {
                                    with(density) { drag.currentTopPx.toDp() }
                                }
                                val previewHeightDp = (hourRowHeight * (drag.durationMin / 60f)).coerceAtLeast(minBlockHeightDp)
                                val itemW = colWidth / drag.colCount.coerceAtLeast(1)
                                val leftDp = itemW * drag.colIndex
                                val errorColor = MaterialTheme.colorScheme.error
                                val previewBg = if (drag.blockedBySleep) {
                                    errorColor.copy(alpha = 0.88f)
                                } else {
                                    Color(drag.habit.colorHex).copy(alpha = 0.96f)
                                }
                                val borderColor = if (drag.blockedBySleep) {
                                    errorColor
                                } else {
                                    Color.White.copy(alpha = 0.92f)
                                }

                                Box(
                                    modifier = Modifier
                                        .zIndex(10f)
                                        .offset(x = leftDp + 1.dp, y = previewTopDp + 1.dp)
                                        .width((itemW - 2.dp).coerceAtLeast(14.dp))
                                        .height((previewHeightDp - 2.dp).coerceAtLeast(22.dp))
                                        .shadow(8.dp, BlockShape)
                                        .clip(BlockShape)
                                        .background(previewBg)
                                        .border(2.dp, borderColor, BlockShape)
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = drag.habit.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = if (dates.size >= 7) 9.sp else 11.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // Floating time badge (flips below block if too close to top edge)
                                val badgeAbove = previewTopDp >= 34.dp
                                val badgeY = if (badgeAbove) {
                                    previewTopDp - 30.dp
                                } else {
                                    previewTopDp + previewHeightDp + 4.dp
                                }
                                val badgeBg = if (drag.blockedBySleep) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.inverseSurface
                                }
                                val badgeFg = if (drag.blockedBySleep) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.inverseOnSurface
                                }

                                Surface(
                                    shape = BadgeShape,
                                    color = badgeBg,
                                    shadowElevation = 6.dp,
                                    border = if (drag.blockedBySleep) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .zIndex(11f)
                                        .align(Alignment.TopCenter)
                                        .offset(y = badgeY)
                                        .widthIn(min = 64.dp)
                                        .testTag("cal_drag_time_badge")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        if (drag.blockedBySleep) {
                                            Icon(
                                                imageVector = Icons.Filled.Bedtime,
                                                contentDescription = strings.calDropSleepBlocked,
                                                tint = badgeFg,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                        Text(
                                            text = "${formatTimeMinutes(drag.candidateStartMin)}–${formatTimeMinutes(drag.candidateEndMin)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeFg,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // Current time indicator line on today's column
                            if (isToday) {
                                val nowHour = (nowMinutes / 60).coerceIn(0, 23)
                                val nowBase = hourOffsets[nowHour]
                                if (nowBase != null) {
                                    val nowY = nowBase + hourRowHeight * ((nowMinutes % 60) / 60f)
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

                // Subtle zoom level pill shown only during active pinch-to-zoom
                if (isPinching) {
                    val zoomPct = ((hourHeightDpValue / CalendarGridMath.DEFAULT_HOUR_HEIGHT_DP) * 100f).roundToInt()
                    Surface(
                        shape = BadgeShape,
                        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.9f),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "$zoomPct%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun computeOverlapPlacements(
    blocks: List<CalendarGridMath.ScheduledBlock>,
    dayEntries: Map<Long, DayEntryEntity>
): List<TimedPlacement> {
    if (blocks.isEmpty()) return emptyList()
    val result = ArrayList<TimedPlacement>(blocks.size)
    // Group overlapping intervals into clusters
    val cluster = mutableListOf<CalendarGridMath.ScheduledBlock>()
    var clusterEnd = -1

    fun flushCluster() {
        if (cluster.isEmpty()) return
        val cols = mutableListOf<Int>() // last endMinute per column
        val assignedCol = IntArray(cluster.size)
        cluster.forEachIndexed { idx, b ->
            val s = b.startMin
            val e = b.endMin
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
        cluster.forEachIndexed { idx, b ->
            result.add(
                TimedPlacement(
                    habit = b.habit,
                    startMin = b.startMin,
                    endMin = b.endMin,
                    colIndex = assignedCol[idx],
                    colCount = totalCols,
                    done = dayEntries[b.habit.id]?.done == true,
                    isReminderOnly = b.isReminderOnly
                )
            )
        }
        cluster.clear()
        clusterEnd = -1
    }

    for (b in blocks) {
        if (b.endMin <= b.startMin) continue
        if (cluster.isNotEmpty() && b.startMin >= clusterEnd) {
            flushCluster()
        }
        cluster.add(b)
        if (b.endMin > clusterEnd) clusterEnd = b.endMin
    }
    flushCluster()
    return result
}
