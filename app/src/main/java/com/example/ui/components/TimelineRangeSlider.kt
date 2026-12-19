package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.ui.theme.DisplayFontFamily
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey
import kotlin.math.abs
import kotlin.math.roundToInt

enum class TimelineZoomLevel(val labelDe: String, val labelAr: String) {
    ALL("Alle Zeiten", "كل الوقت"),
    YEARS("Jahre", "سنين"),
    MONTHS("Monate", "شهور"),
    WEEKS("Wochen", "أسابيع")
}

@Immutable
data class TimelineDayDot(
    val dateKey: DateKey,
    val hasCompletedHabit: Boolean,
    val hasNote: Boolean,
    val hasPhoto: Boolean,
    val hasVoice: Boolean,
    val score: Float
)

@Immutable
private data class TimelinePeriodOption(
    val id: String,
    val label: String,
    val startDate: DateKey,
    val endDate: DateKey
)

private enum class DragTarget { NONE, START_THUMB, END_THUMB, PAN_TRACK }

private val CardShape22 = RoundedCornerShape(22.dp)
private val ChipShape11 = RoundedCornerShape(11.dp)
private val ChipShape10 = RoundedCornerShape(10.dp)
private val CyanNeon = Color(0xFF00F0FF)
private val EmeraldNeon = Color(0xFF00FF88)
private val MagentaNeon = Color(0xFFE040FB)
private val YellowNeon = Color(0xFFFFEA00)

@Composable
fun TimelineRangeSliderCard(
    timelineStart: DateKey,
    timelineEnd: DateKey,
    selectedStart: DateKey,
    selectedEnd: DateKey,
    zoomLevel: TimelineZoomLevel,
    isAllTime: Boolean,
    dayDotsByEpoch: Map<Int, TimelineDayDot>,
    heroBrush: Brush,
    onRangeChange: (start: DateKey, end: DateKey, isAllTime: Boolean) -> Unit,
    onZoomLevelChange: (TimelineZoomLevel) -> Unit,
    kpiContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isAr = strings.language == AppLanguage.AR

    val minEpoch = timelineStart.epochDay
    val maxEpoch = timelineEnd.epochDay.coerceAtLeast(minEpoch)
    val fullSpan = (maxEpoch - minEpoch).coerceAtLeast(0)

    // Viewport bounds (always clamped inside [minEpoch..maxEpoch])
    var viewStartEpoch by remember(minEpoch, maxEpoch) { mutableIntStateOf(minEpoch) }
    var viewEndEpoch by remember(minEpoch, maxEpoch) { mutableIntStateOf(maxEpoch) }
    var selectedPeriodId by remember { mutableStateOf<String?>(null) }

    val safeViewStart = viewStartEpoch.coerceIn(minEpoch, maxEpoch)
    val safeViewEnd = viewEndEpoch.coerceIn(safeViewStart, maxEpoch)
    val viewSpan = (safeViewEnd - safeViewStart).coerceAtLeast(0)
    val isZoomedIn = fullSpan > 0 && viewSpan < fullSpan

    fun clampAndSetViewport(newStart: Int, newEnd: Int) {
        if (fullSpan <= 0) {
            viewStartEpoch = minEpoch
            viewEndEpoch = maxEpoch
            return
        }
        val desiredSpan = (newEnd - newStart).coerceIn(minOf(6, fullSpan), fullSpan)
        val clampedStart = newStart.coerceIn(minEpoch, (maxEpoch - desiredSpan).coerceAtLeast(minEpoch))
        viewStartEpoch = clampedStart
        viewEndEpoch = (clampedStart + desiredSpan).coerceAtMost(maxEpoch)
    }

    fun applyZoomLevel(level: TimelineZoomLevel) {
        onZoomLevelChange(level)
        selectedPeriodId = null
        when (level) {
            TimelineZoomLevel.ALL -> {
                viewStartEpoch = minEpoch
                viewEndEpoch = maxEpoch
                onRangeChange(timelineStart, timelineEnd, true)
            }
            TimelineZoomLevel.YEARS -> {
                val targetSpan = minOf(fullSpan, 365 * 2)
                if (targetSpan <= 0) {
                    clampAndSetViewport(minEpoch, maxEpoch)
                } else {
                    val center = (selectedStart.epochDay + selectedEnd.epochDay) / 2
                    clampAndSetViewport(center - targetSpan / 2, center + targetSpan / 2)
                }
            }
            TimelineZoomLevel.MONTHS -> {
                val targetSpan = minOf(fullSpan, 120) // ~4 months visible
                if (targetSpan <= 0) {
                    clampAndSetViewport(minEpoch, maxEpoch)
                } else {
                    val center = selectedEnd.epochDay - targetSpan / 3
                    clampAndSetViewport(center - targetSpan / 2, center + targetSpan / 2)
                }
            }
            TimelineZoomLevel.WEEKS -> {
                val targetSpan = minOf(fullSpan, 34) // ~5 weeks visible
                if (targetSpan <= 0) {
                    clampAndSetViewport(minEpoch, maxEpoch)
                } else {
                    val center = selectedEnd.epochDay - targetSpan / 4
                    clampAndSetViewport(center - targetSpan / 2, center + targetSpan / 2)
                }
            }
        }
    }

    fun zoomBy(factor: Float) {
        if (fullSpan <= 6) return
        val currentSpan = (safeViewEnd - safeViewStart).coerceAtLeast(6)
        val targetSpan = (currentSpan * factor).roundToInt().coerceIn(minOf(6, fullSpan), fullSpan)
        val center = (safeViewStart + safeViewEnd) / 2
        val half = targetSpan / 2
        clampAndSetViewport(center - half, center - half + targetSpan)
        val inferred = when {
            targetSpan >= fullSpan -> TimelineZoomLevel.ALL
            targetSpan <= 45 -> TimelineZoomLevel.WEEKS
            targetSpan <= 210 -> TimelineZoomLevel.MONTHS
            else -> TimelineZoomLevel.YEARS
        }
        onZoomLevelChange(inferred)
    }

    fun panByFraction(fraction: Float) {
        if (!isZoomedIn) return
        val delta = (viewSpan * fraction).roundToInt().let {
            if (it == 0) if (fraction > 0) 1 else -1 else it
        }
        clampAndSetViewport(safeViewStart + delta, safeViewEnd + delta)
    }

    // Build dynamic direct period chips (Years / Months / Weeks) strictly from [timelineStart..timelineEnd]
    val periodOptions = remember(zoomLevel, timelineStart, timelineEnd, isAr) {
        when (zoomLevel) {
            TimelineZoomLevel.ALL -> emptyList()
            TimelineZoomLevel.YEARS -> {
                (timelineStart.year..timelineEnd.year).map { yr ->
                    val s = maxOf(DateKey(yr, 1, 1), timelineStart)
                    val e = minOf(DateKey(yr, 12, 31), timelineEnd)
                    TimelinePeriodOption(id = "Y_$yr", label = yr.toString(), startDate = s, endDate = e)
                }.reversed()
            }
            TimelineZoomLevel.MONTHS -> {
                val list = ArrayList<TimelinePeriodOption>()
                var mk = MonthKey(timelineStart.year, timelineStart.month)
                val endMk = MonthKey(timelineEnd.year, timelineEnd.month)
                var guard = 0
                while (mk <= endMk && guard < 120) {
                    val s = maxOf(mk.firstDate(), timelineStart)
                    val e = minOf(mk.lastDate(), timelineEnd)
                    val mName = strings.monthName(mk.month).take(3)
                    list.add(
                        TimelinePeriodOption(
                            id = "M_${mk.toIsoString()}",
                            label = "$mName ${mk.year % 100}",
                            startDate = s,
                            endDate = e
                        )
                    )
                    mk = mk.plusMonths(1)
                    guard++
                }
                list.reversed()
            }
            TimelineZoomLevel.WEEKS -> {
                val list = ArrayList<TimelinePeriodOption>()
                val seen = HashSet<String>()
                var cursor = timelineEnd
                var guard = 0
                while (cursor >= timelineStart && guard < 200) {
                    val wk = cursor.toIsoWeekKey()
                    if (seen.add(wk)) {
                        val dates = DateGridHelper.datesForWeekKey(wk, startIsoDay = 1)
                        val s = maxOf(dates.first(), timelineStart)
                        val e = minOf(dates.last(), timelineEnd)
                        val wkNum = DateGridHelper.weekNumberFromKey(wk)
                        val prefix = if (isAr) "أ" else "KW "
                        list.add(
                            TimelinePeriodOption(
                                id = "W_$wk",
                                label = "$prefix$wkNum",
                                startDate = s,
                                endDate = e
                            )
                        )
                    }
                    cursor = cursor.plusDays(-7)
                    guard++
                }
                // Make sure the very first week containing timelineStart is always present
                val firstWk = timelineStart.toIsoWeekKey()
                if (seen.add(firstWk)) {
                    val dates = DateGridHelper.datesForWeekKey(firstWk, startIsoDay = 1)
                    val wkNum = DateGridHelper.weekNumberFromKey(firstWk)
                    val prefix = if (isAr) "أ" else "KW "
                    list.add(
                        TimelinePeriodOption(
                            id = "W_$firstWk",
                            label = "$prefix$wkNum",
                            startDate = maxOf(dates.first(), timelineStart),
                            endDate = minOf(dates.last(), timelineEnd)
                        )
                    )
                }
                list
            }
        }
    }

    // Dynamic axis tick labels inside the currently visible viewport
    val axisTicks = remember(safeViewStart, safeViewEnd, zoomLevel, isAr) {
        buildAxisTicks(
            viewStartEpoch = safeViewStart,
            viewEndEpoch = safeViewEnd,
            zoomLevel = zoomLevel,
            monthNameShort = { m -> strings.monthName(m).take(3) },
            isAr = isAr
        )
    }

    val currentDaysSelected = (selectedEnd.epochDay - selectedStart.epochDay + 1).coerceAtLeast(1)
    val latestViewStart by rememberUpdatedState(safeViewStart)
    val latestViewEnd by rememberUpdatedState(safeViewEnd)
    val latestSelectedStart by rememberUpdatedState(selectedStart)
    val latestSelectedEnd by rememberUpdatedState(selectedEnd)
    val latestOnRangeChange by rememberUpdatedState(onRangeChange)
    val latestOnZoomLevelChange by rememberUpdatedState(onZoomLevelChange)

    Surface(
        shape = CardShape22,
        color = Color.Transparent,
        shadowElevation = 0.dp,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape22)
            .background(heroBrush)
            .testTag("analytics_range_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // --- Header: Title + Selected Date Range Pill ---
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timeline,
                        contentDescription = null,
                        tint = CyanNeon,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isAr) "الشريط الزمني" else "Zeitachse",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = ChipShape10,
                    color = Color.Black.copy(alpha = 0.36f),
                    border = BorderStroke(0.9.dp, EmeraldNeon.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = "${formatCompactDate(selectedStart)} – ${formatCompactDate(selectedEnd)}",
                        fontFamily = DisplayFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldNeon,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            // --- View Level Tabs: Alle Zeiten | Jahre | Monate | Wochen ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TimelineZoomLevel.entries.forEach { level ->
                    val selected = zoomLevel == level
                    Surface(
                        shape = ChipShape11,
                        color = if (selected) CyanNeon else Color.White.copy(alpha = 0.10f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) CyanNeon else Color.White.copy(alpha = 0.24f)
                        ),
                        onClick = { applyZoomLevel(level) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("timeline_level_${level.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (isAr) level.labelAr else level.labelDe,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color(0xFF03131A) else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // --- Subtle Live Start/End Indicator Row ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isAr) {
                        "من: ${formatCompactDate(selectedStart)} • $currentDaysSelected يوم"
                    } else {
                        "Von: ${formatCompactDate(selectedStart)} • $currentDaysSelected Tage"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanNeon,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (isAllTime) {
                        if (isAr) "كل البيانات حتى اليوم" else "Alle Daten bis heute"
                    } else if (selectedEnd == timelineEnd) {
                        if (isAr) "إلى: اليوم (${formatCompactDate(selectedEnd)})" else "Bis: Heute (${formatCompactDate(selectedEnd)})"
                    } else {
                        if (isAr) "إلى: ${formatCompactDate(selectedEnd)}" else "Bis: ${formatCompactDate(selectedEnd)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MagentaNeon,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // --- Interactive Dynamic Timeline Slider Track (Always LTR chronologically) ---
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                val density = LocalDensity.current
                val horizontalPadPx = with(density) { 14.dp.toPx() }
                val handleHitPx = with(density) { 30.dp.toPx() }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.34f))
                        .padding(vertical = 8.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .testTag("analytics_timeline_slider")
                            .pointerInput(minEpoch, maxEpoch) {
                                awaitEachGesture {
                                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                                    val usableWidth = (size.width - 2f * horizontalPadPx).coerceAtLeast(1f)
                                    var activeTarget = DragTarget.NONE
                                    var panAccumPx = 0f

                                    val vStart = latestViewStart
                                    val vEnd = latestViewEnd
                                    val vSpan = (vEnd - vStart).coerceAtLeast(0)

                                    fun epochToX(epoch: Int): Float {
                                        if (vSpan == 0) return size.width / 2f
                                        return horizontalPadPx + ((epoch - vStart).toFloat() / vSpan.toFloat()) * usableWidth
                                    }

                                    fun xToEpoch(x: Float): Int {
                                        if (vSpan == 0) return minEpoch
                                        val frac = ((x - horizontalPadPx) / usableWidth).coerceIn(0f, 1f)
                                        return (vStart + (frac * vSpan).roundToInt()).coerceIn(minEpoch, maxEpoch)
                                    }

                                    val startX = epochToX(latestSelectedStart.epochDay)
                                    val endX = epochToX(latestSelectedEnd.epochDay)
                                    val dStart = abs(firstDown.position.x - startX)
                                    val dEnd = abs(firstDown.position.x - endX)

                                    activeTarget = when {
                                        dStart <= handleHitPx && dEnd <= handleHitPx -> {
                                            if (dStart <= dEnd) DragTarget.START_THUMB else DragTarget.END_THUMB
                                        }
                                        dStart <= handleHitPx -> DragTarget.START_THUMB
                                        dEnd <= handleHitPx -> DragTarget.END_THUMB
                                        vSpan < fullSpan -> DragTarget.PAN_TRACK
                                        else -> {
                                            if (dStart <= dEnd) DragTarget.START_THUMB else DragTarget.END_THUMB
                                        }
                                    }

                                    // If user tapped directly on full track away from handles, move nearest thumb
                                    if (activeTarget != DragTarget.PAN_TRACK && minOf(dStart, dEnd) > handleHitPx) {
                                        val tappedEpoch = xToEpoch(firstDown.position.x)
                                        selectedPeriodId = null
                                        if (activeTarget == DragTarget.START_THUMB) {
                                            val newStart = DateKey.fromEpochDay(tappedEpoch.coerceAtMost(latestSelectedEnd.epochDay))
                                            val allNow = newStart == timelineStart && latestSelectedEnd == timelineEnd
                                            latestOnRangeChange(newStart, latestSelectedEnd, allNow)
                                        } else {
                                            val newEnd = DateKey.fromEpochDay(tappedEpoch.coerceAtLeast(latestSelectedStart.epochDay))
                                            val allNow = latestSelectedStart == timelineStart && newEnd == timelineEnd
                                            latestOnRangeChange(latestSelectedStart, newEnd, allNow)
                                        }
                                    }

                                    var pinchStarted = false
                                    do {
                                        val event = awaitPointerEvent()
                                        val pressedCount = event.changes.count { it.pressed }
                                        if (pressedCount >= 2 && fullSpan > 6) {
                                            // Pinch-to-zoom & two-finger pan
                                            pinchStarted = true
                                            val zoom = event.calculateZoom()
                                            val pan = event.calculatePan()
                                            if (abs(zoom - 1f) > 0.01f || abs(pan.x) > 1f) {
                                                val curStart = latestViewStart
                                                val curEnd = latestViewEnd
                                                val curSpan = (curEnd - curStart).coerceAtLeast(6)
                                                val newSpan = (curSpan / zoom.coerceIn(0.5f, 2.0f))
                                                    .roundToInt()
                                                    .coerceIn(minOf(6, fullSpan), fullSpan)
                                                val panEpochDelta = -(pan.x / usableWidth * curSpan).roundToInt()
                                                val center = ((curStart + curEnd) / 2) + panEpochDelta
                                                val half = newSpan / 2
                                                clampAndSetViewport(center - half, center - half + newSpan)
                                                val inferred = when {
                                                    newSpan >= fullSpan -> TimelineZoomLevel.ALL
                                                    newSpan <= 45 -> TimelineZoomLevel.WEEKS
                                                    newSpan <= 210 -> TimelineZoomLevel.MONTHS
                                                    else -> TimelineZoomLevel.YEARS
                                                }
                                                latestOnZoomLevelChange(inferred)
                                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                            }
                                        } else if (!pinchStarted && pressedCount == 1) {
                                            val change = event.changes.firstOrNull() ?: continue
                                            if (change.positionChanged()) {
                                                when (activeTarget) {
                                                    DragTarget.START_THUMB -> {
                                                        selectedPeriodId = null
                                                        val epoch = xToEpoch(change.position.x)
                                                        val clamped = epoch.coerceIn(minEpoch, latestSelectedEnd.epochDay)
                                                        val newStart = DateKey.fromEpochDay(clamped)
                                                        if (newStart != latestSelectedStart) {
                                                            val allNow = newStart == timelineStart && latestSelectedEnd == timelineEnd
                                                            latestOnRangeChange(newStart, latestSelectedEnd, allNow)
                                                        }
                                                    }
                                                    DragTarget.END_THUMB -> {
                                                        selectedPeriodId = null
                                                        val epoch = xToEpoch(change.position.x)
                                                        val clamped = epoch.coerceIn(latestSelectedStart.epochDay, maxEpoch)
                                                        val newEnd = DateKey.fromEpochDay(clamped)
                                                        if (newEnd != latestSelectedEnd) {
                                                            val allNow = latestSelectedStart == timelineStart && newEnd == timelineEnd
                                                            latestOnRangeChange(latestSelectedStart, newEnd, allNow)
                                                        }
                                                    }
                                                    DragTarget.PAN_TRACK -> {
                                                        val dx = change.position.x - change.previousPosition.x
                                                        panAccumPx += dx
                                                        val curSpan = (latestViewEnd - latestViewStart).coerceAtLeast(1)
                                                        val pxPerDay = usableWidth / curSpan.toFloat()
                                                        val shiftDays = (panAccumPx / pxPerDay).toInt()
                                                        if (shiftDays != 0) {
                                                            panAccumPx -= shiftDays * pxPerDay
                                                            clampAndSetViewport(
                                                                latestViewStart - shiftDays,
                                                                latestViewEnd - shiftDays
                                                            )
                                                        }
                                                    }
                                                    DragTarget.NONE -> Unit
                                                }
                                                change.consume()
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                    ) {
                        val usableWidth = (size.width - 2f * horizontalPadPx).coerceAtLeast(1f)
                        val trackY = size.height * 0.50f
                        val trackHeight = 6.dp.toPx()

                        fun epochToX(epoch: Int): Float {
                            if (viewSpan == 0) return size.width / 2f
                            return horizontalPadPx + ((epoch - safeViewStart).toFloat() / viewSpan.toFloat()) * usableWidth
                        }

                        // Background base track
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.14f),
                            topLeft = Offset(horizontalPadPx, trackY - trackHeight / 2f),
                            size = Size(usableWidth, trackHeight),
                            cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
                        )

                        // Minor vertical tick lines for axis periods
                        for ((tickEpoch, _) in axisTicks) {
                            if (tickEpoch in safeViewStart..safeViewEnd) {
                                val tx = epochToX(tickEpoch)
                                drawLine(
                                    color = Color.White.copy(alpha = 0.22f),
                                    start = Offset(tx, trackY - 12.dp.toPx()),
                                    end = Offset(tx, trackY + 12.dp.toPx()),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                        }

                        // Selected range glowing bar (clamped to visible viewport)
                        val selStartEpoch = selectedStart.epochDay
                        val selEndEpoch = selectedEnd.epochDay
                        val barLeftEpoch = selStartEpoch.coerceIn(safeViewStart, safeViewEnd)
                        val barRightEpoch = selEndEpoch.coerceIn(safeViewStart, safeViewEnd)
                        if (selEndEpoch >= safeViewStart && selStartEpoch <= safeViewEnd) {
                            val leftX = epochToX(barLeftEpoch)
                            val rightX = epochToX(barRightEpoch)
                            val barW = (rightX - leftX).coerceAtLeast(4.dp.toPx())
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(CyanNeon, EmeraldNeon, MagentaNeon),
                                    startX = leftX,
                                    endX = leftX + barW
                                ),
                                topLeft = Offset(leftX, trackY - trackHeight / 2f),
                                size = Size(barW, trackHeight),
                                cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
                            )
                        }

                        // Real Data Dots along the timeline!
                        for ((epoch, dot) in dayDotsByEpoch) {
                            if (epoch !in safeViewStart..safeViewEnd) continue
                            val dx = epochToX(epoch)
                            val inSelection = epoch in selStartEpoch..selEndEpoch
                            val alpha = if (inSelection) 1f else 0.34f

                            val hasAnyActivity = dot.hasCompletedHabit || dot.hasNote || dot.hasPhoto || dot.hasVoice
                            if (!hasAnyActivity) continue

                            val dotRadius = when {
                                dot.score >= 0.8f -> 4.6.dp.toPx()
                                dot.hasCompletedHabit -> 3.8.dp.toPx()
                                else -> 3.0.dp.toPx()
                            }
                            val mainDotColor = when {
                                dot.hasCompletedHabit && dot.score >= 0.8f -> EmeraldNeon
                                dot.hasCompletedHabit -> CyanNeon
                                dot.hasPhoto -> MagentaNeon
                                dot.hasVoice -> YellowNeon
                                else -> Color.White
                            }

                            // Subtle glow halo for selected active dots
                            if (inSelection) {
                                drawCircle(
                                    color = mainDotColor.copy(alpha = 0.28f),
                                    radius = dotRadius + 3.dp.toPx(),
                                    center = Offset(dx, trackY)
                                )
                            }
                            drawCircle(
                                color = mainDotColor.copy(alpha = alpha),
                                radius = dotRadius,
                                center = Offset(dx, trackY)
                            )

                            // Stacked micro-dots above track for Photos (magenta) & below track for Voice (yellow)
                            if (dot.hasPhoto) {
                                drawCircle(
                                    color = MagentaNeon.copy(alpha = alpha),
                                    radius = 2.4.dp.toPx(),
                                    center = Offset(dx, trackY - 12.dp.toPx())
                                )
                            }
                            if (dot.hasVoice) {
                                drawCircle(
                                    color = YellowNeon.copy(alpha = alpha),
                                    radius = 2.4.dp.toPx(),
                                    center = Offset(dx, trackY + 12.dp.toPx())
                                )
                            }
                            if (dot.hasNote && !dot.hasPhoto) {
                                drawCircle(
                                    color = CyanNeon.copy(alpha = alpha * 0.9f),
                                    radius = 2.0.dp.toPx(),
                                    center = Offset(dx, trackY - 12.dp.toPx())
                                )
                            }
                        }

                        // Today live anchor marker on the right end
                        if (maxEpoch in safeViewStart..safeViewEnd) {
                            val todayX = epochToX(maxEpoch)
                            drawLine(
                                color = EmeraldNeon.copy(alpha = 0.85f),
                                start = Offset(todayX, trackY - 18.dp.toPx()),
                                end = Offset(todayX, trackY + 18.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        // Start Thumb Handle (if visible)
                        if (selStartEpoch in safeViewStart..safeViewEnd) {
                            val sx = epochToX(selStartEpoch)
                            drawCircle(
                                color = CyanNeon.copy(alpha = 0.30f),
                                radius = 15.dp.toPx(),
                                center = Offset(sx, trackY)
                            )
                            drawCircle(
                                color = Color(0xFF04141C),
                                radius = 10.5.dp.toPx(),
                                center = Offset(sx, trackY)
                            )
                            drawCircle(
                                color = CyanNeon,
                                radius = 10.5.dp.toPx(),
                                center = Offset(sx, trackY),
                                style = Stroke(width = 2.8.dp.toPx())
                            )
                            drawCircle(
                                color = CyanNeon,
                                radius = 3.2.dp.toPx(),
                                center = Offset(sx, trackY)
                            )
                        }

                        // End Thumb Handle (if visible)
                        if (selEndEpoch in safeViewStart..safeViewEnd) {
                            val ex = epochToX(selEndEpoch)
                            drawCircle(
                                color = MagentaNeon.copy(alpha = 0.30f),
                                radius = 15.dp.toPx(),
                                center = Offset(ex, trackY)
                            )
                            drawCircle(
                                color = Color(0xFF1A061E),
                                radius = 10.5.dp.toPx(),
                                center = Offset(ex, trackY)
                            )
                            drawCircle(
                                color = MagentaNeon,
                                radius = 10.5.dp.toPx(),
                                center = Offset(ex, trackY),
                                style = Stroke(width = 2.8.dp.toPx())
                            )
                            drawCircle(
                                color = MagentaNeon,
                                radius = 3.2.dp.toPx(),
                                center = Offset(ex, trackY)
                            )
                        }
                    }

                    // Dynamic Axis Labels below the timeline track
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val shownTicks = if (axisTicks.size > 5) {
                            listOf(
                                axisTicks.first(),
                                axisTicks[axisTicks.size / 4],
                                axisTicks[axisTicks.size / 2],
                                axisTicks[(axisTicks.size * 3) / 4],
                                axisTicks.last()
                            ).distinctBy { it.first }
                        } else axisTicks

                        if (shownTicks.isEmpty()) {
                            Text(
                                text = formatCompactDate(DateKey.fromEpochDay(safeViewStart)),
                                fontFamily = DisplayFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                            Text(
                                text = if (isAr) "اليوم" else "Heute",
                                fontFamily = DisplayFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldNeon
                            )
                        } else {
                            shownTicks.forEachIndexed { idx, (epoch, label) ->
                                val isTodayEdge = idx == shownTicks.lastIndex && epoch >= maxEpoch - 1
                                Text(
                                    text = if (isTodayEdge) {
                                        if (isAr) "اليوم" else "Heute"
                                    } else label,
                                    fontFamily = DisplayFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isTodayEdge) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isTodayEdge) EmeraldNeon else Color.White.copy(alpha = 0.72f),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Subtle Mini-Scrollbar showing viewport position inside full timeline when zoomed in
                    if (isZoomedIn && fullSpan > 0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .height(4.dp)
                        ) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.14f),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            )
                            val startFrac = (safeViewStart - minEpoch).toFloat() / fullSpan.toFloat()
                            val widthFrac = ((safeViewEnd - safeViewStart).toFloat() / fullSpan.toFloat()).coerceAtLeast(0.06f)
                            drawRoundRect(
                                color = CyanNeon.copy(alpha = 0.8f),
                                topLeft = Offset(startFrac * size.width, 0f),
                                size = Size(widthFrac * size.width, size.height),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            )
                        }
                    }
                }
            }

            // --- Compact Legend + Zoom & Pan Controls ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Legend Dots
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    LegendDot(color = EmeraldNeon, label = if (isAr) "عادات" else "Habits")
                    LegendDot(color = MagentaNeon, label = if (isAr) "صور" else "Fotos")
                    LegendDot(color = YellowNeon, label = if (isAr) "صوت" else "Audio")
                }

                // Pan & Zoom Buttons (48.dp touch targets!)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isZoomedIn) {
                        IconButton(
                            onClick = { panByFraction(-0.45f) },
                            enabled = safeViewStart > minEpoch,
                            modifier = Modifier.testTag("timeline_pan_left_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = if (isAr) "السابق" else "Zurück",
                                tint = if (safeViewStart > minEpoch) CyanNeon else Color.White.copy(alpha = 0.25f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = { panByFraction(0.45f) },
                            enabled = safeViewEnd < maxEpoch,
                            modifier = Modifier.testTag("timeline_pan_right_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = if (isAr) "التالي" else "Weiter",
                                tint = if (safeViewEnd < maxEpoch) CyanNeon else Color.White.copy(alpha = 0.25f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { zoomBy(1.8f) },
                        enabled = isZoomedIn,
                        modifier = Modifier.testTag("timeline_zoom_out_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ZoomOut,
                            contentDescription = if (isAr) "تصغير" else "Herauszoomen",
                            tint = if (isZoomedIn) Color.White else Color.White.copy(alpha = 0.28f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { zoomBy(0.55f) },
                        enabled = fullSpan > 6 && viewSpan > 6,
                        modifier = Modifier.testTag("timeline_zoom_in_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ZoomIn,
                            contentDescription = if (isAr) "تكبير" else "Hineinzoomen",
                            tint = if (fullSpan > 6 && viewSpan > 6) CyanNeon else Color.White.copy(alpha = 0.28f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // --- Direct Period Picker Chips (Years / Months / Weeks — generated dynamically!) ---
            if (periodOptions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    periodOptions.forEach { option ->
                        val isOptionSelected = selectedPeriodId == option.id ||
                            (selectedStart == option.startDate && selectedEnd == option.endDate)
                        Surface(
                            shape = ChipShape10,
                            color = if (isOptionSelected) EmeraldNeon else Color.White.copy(alpha = 0.09f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isOptionSelected) EmeraldNeon else Color.White.copy(alpha = 0.22f)
                            ),
                            onClick = {
                                selectedPeriodId = option.id
                                val isNowAll = option.startDate == timelineStart && option.endDate == timelineEnd
                                onRangeChange(option.startDate, option.endDate, isNowAll)
                                // Smoothly frame the picked period inside the viewport
                                val pSpan = (option.endDate.epochDay - option.startDate.epochDay).coerceAtLeast(1)
                                val pad = maxOf(2, pSpan / 2)
                                clampAndSetViewport(option.startDate.epochDay - pad, option.endDate.epochDay + pad)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("timeline_period_${option.id}")
                        ) {
                            Text(
                                text = option.label,
                                fontFamily = DisplayFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isOptionSelected) Color(0xFF03170F) else Color.White,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // --- KPI Badges injected right below ---
            kpiContent()
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(RoundedCornerShape(50))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f),
            maxLines = 1
        )
    }
}

private fun buildAxisTicks(
    viewStartEpoch: Int,
    viewEndEpoch: Int,
    zoomLevel: TimelineZoomLevel,
    monthNameShort: (Int) -> String,
    isAr: Boolean
): List<Pair<Int, String>> {
    val span = viewEndEpoch - viewStartEpoch
    if (span <= 0) return emptyList()
    val startDate = DateKey.fromEpochDay(viewStartEpoch)
    val endDate = DateKey.fromEpochDay(viewEndEpoch)

    return when {
        zoomLevel == TimelineZoomLevel.YEARS || span > 300 -> {
            (startDate.year..endDate.year).map { yr ->
                val e = DateKey(yr, 1, 1).epochDay.coerceIn(viewStartEpoch, viewEndEpoch)
                e to yr.toString()
            }.distinctBy { it.first }
        }
        zoomLevel == TimelineZoomLevel.MONTHS || span > 55 -> {
            val out = mutableListOf<Pair<Int, String>>()
            var mk = MonthKey(startDate.year, startDate.month)
            val endMk = MonthKey(endDate.year, endDate.month)
            var guard = 0
            while (mk <= endMk && guard < 24) {
                val e = mk.firstDate().epochDay.coerceIn(viewStartEpoch, viewEndEpoch)
                out.add(e to monthNameShort(mk.month))
                mk = mk.plusMonths(1)
                guard++
            }
            out.distinctBy { it.first }
        }
        span > 10 -> {
            val out = mutableListOf<Pair<Int, String>>()
            val seen = HashSet<String>()
            var cursor = startDate
            var guard = 0
            while (cursor <= endDate && guard < 16) {
                val wk = cursor.toIsoWeekKey()
                if (seen.add(wk)) {
                    val wkNum = DateGridHelper.weekNumberFromKey(wk)
                    val label = if (isAr) "أ$wkNum" else "KW$wkNum"
                    out.add(cursor.epochDay to label)
                }
                cursor = cursor.plusDays(7)
                guard++
            }
            if (out.lastOrNull()?.first != viewEndEpoch) {
                out.add(viewEndEpoch to formatDayMonth(endDate))
            }
            out
        }
        else -> {
            val step = (span / 3).coerceAtLeast(1)
            val out = mutableListOf<Pair<Int, String>>()
            var e = viewStartEpoch
            while (e < viewEndEpoch) {
                out.add(e to formatDayMonth(DateKey.fromEpochDay(e)))
                e += step
            }
            out.add(viewEndEpoch to formatDayMonth(endDate))
            out
        }
    }
}

private fun formatCompactDate(d: DateKey): String {
    val dd = d.day.toString().padStart(2, '0')
    val mm = d.month.toString().padStart(2, '0')
    return "$dd.$mm.${d.year}"
}

private fun formatDayMonth(d: DateKey): String {
    val dd = d.day.toString().padStart(2, '0')
    val mm = d.month.toString().padStart(2, '0')
    return "$dd.$mm"
}
