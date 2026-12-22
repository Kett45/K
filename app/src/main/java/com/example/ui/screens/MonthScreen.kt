package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AdatyRepository
import com.example.data.DayCompletionState
import com.example.data.DayEntryEntity
import com.example.data.DaySummary
import com.example.data.GoalEntity
import com.example.data.GoalScope
import com.example.data.HabitEntity
import com.example.localization.LocalAppStrings
import com.example.ui.MonthUiState
import com.example.ui.components.CompactGoalsSection
import com.example.ui.components.ScreenContentSkeleton
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey

// Shared constant shapes to avoid per-cell/per-item allocations during scroll
private val MonthShape18 = RoundedCornerShape(18.dp)
private val MonthShape16 = RoundedCornerShape(16.dp)
private val MonthShape14 = RoundedCornerShape(14.dp)
private val MonthShape12 = RoundedCornerShape(12.dp)
private val MonthShape11 = RoundedCornerShape(11.dp)
private val MonthShape10 = RoundedCornerShape(10.dp)
private val MonthShape9 = RoundedCornerShape(9.dp)
private val MonthShape8 = RoundedCornerShape(8.dp)
private val MonthShapePill = RoundedCornerShape(999.dp)

private class MonthGoalIndex(
    val monthGoals: List<GoalEntity>,
    val prevMonthUnfinished: Int,
    val weekGoalsByKey: Map<String, List<GoalEntity>>,
    val weekStatsByKey: Map<String, Pair<Int, Int>>,
    val unfinishedWeekCountByKey: Map<String, Int>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthScreen(
    uiState: MonthUiState,
    onShiftMonth: (Int) -> Unit,
    onSelectMonth: (MonthKey) -> Unit,
    onJumpToday: () -> Unit,
    onOpenDay: (DateKey) -> Unit,
    onOpenWeek: (String) -> Unit,
    onOpenAddHabit: () -> Unit,
    onAddMonthGoal: (String) -> Unit,
    onToggleGoal: (GoalEntity) -> Unit,
    onEditGoal: (GoalEntity, String) -> Unit,
    onDeleteGoal: (GoalEntity) -> Unit,
    onMoveGoal: (List<GoalEntity>, Int, Int) -> Unit,
    onCarryOverMonthGoals: (String, String) -> Unit,
    onAddWeekGoal: (String, String) -> Unit = { _, _ -> },
    onLinkGoal: (GoalEntity, Long?) -> Unit = { _, _ -> },
    onCarryOverWeekGoals: (String, String) -> Unit = { _, _ -> },
    onOpenStats: () -> Unit = {},
    onCopyLastMonth: (MonthKey) -> Unit = {}
) {
    if (!uiState.isLoaded) {
        ScreenContentSkeleton(cardHeights = listOf(52, 260, 120, 120))
        return
    }
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl

    val monthKey = uiState.selectedMonth
    val monthIso = monthKey.toIsoString()
    val prevMonthIso = remember(monthKey) { monthKey.plusMonths(-1).toIsoString() }
    val today = remember { DateKey.today() }
    val startIsoDay = uiState.settings.resolvedStartIsoDay()

    val weekRows = remember(monthKey, startIsoDay) {
        DateGridHelper.buildMonthGrid(monthKey, startIsoDay)
    }
    val orderedWeekdays = remember(startIsoDay) {
        DateGridHelper.orderedIsoDays(startIsoDay)
    }

    val defaultWeekKeyInMonth = remember(weekRows, today) {
        weekRows.firstOrNull { row -> row.days.contains(today) }?.weekKey
            ?: weekRows.firstOrNull()?.weekKey
            ?: today.toIsoWeekKey()
    }
    var selectedWeekKeyInMonth by remember(monthKey, defaultWeekKeyInMonth) {
        mutableStateOf(defaultWeekKeyInMonth)
    }
    val selectedWeekRow = remember(weekRows, selectedWeekKeyInMonth) {
        weekRows.firstOrNull { it.weekKey == selectedWeekKeyInMonth } ?: weekRows.firstOrNull()
    }
    val activeWeekKey = selectedWeekRow?.weekKey ?: defaultWeekKeyInMonth
    val activeWeekNumber = selectedWeekRow?.weekNumber ?: DateGridHelper.weekNumberFromKey(activeWeekKey)
    val prevActiveWeekKey = remember(activeWeekKey) { DateGridHelper.shiftWeekKey(activeWeekKey, -1) }

    val monthGoalIndex = remember(uiState.goals, monthIso, prevMonthIso) {
        val monthGoalsList = ArrayList<GoalEntity>()
        val weekGoalsByKey = HashMap<String, ArrayList<GoalEntity>>()
        val weekStatsByKey = HashMap<String, Pair<Int, Int>>()
        val unfinishedWeeks = HashMap<String, Int>()
        var prevMonthUnfinishedCount = 0
        val monthScope = GoalScope.MONTH.name
        val weekScope = GoalScope.WEEK.name

        for (goal in uiState.goals) {
            when (goal.scope) {
                monthScope -> when (goal.periodKey) {
                    monthIso -> monthGoalsList.add(goal)
                    prevMonthIso -> if (!goal.done) prevMonthUnfinishedCount++
                }
                weekScope -> {
                    val key = goal.periodKey
                    weekGoalsByKey.getOrPut(key) { ArrayList() }.add(goal)
                    val cur = weekStatsByKey[key]
                    val newTotal = (cur?.first ?: 0) + 1
                    val newDone = (cur?.second ?: 0) + if (goal.done) 1 else 0
                    weekStatsByKey[key] = newTotal to newDone
                    if (!goal.done) {
                        unfinishedWeeks[key] = (unfinishedWeeks[key] ?: 0) + 1
                    }
                }
            }
        }
        MonthGoalIndex(
            monthGoals = monthGoalsList,
            prevMonthUnfinished = prevMonthUnfinishedCount,
            weekGoalsByKey = weekGoalsByKey,
            weekStatsByKey = weekStatsByKey,
            unfinishedWeekCountByKey = unfinishedWeeks
        )
    }

    val monthGoals = monthGoalIndex.monthGoals
    val prevMonthUnfinished = monthGoalIndex.prevMonthUnfinished
    val selectedWeekGoals = monthGoalIndex.weekGoalsByKey[activeWeekKey].orEmpty()
    val prevSelectedWeekUnfinished = monthGoalIndex.unfinishedWeekCountByKey[prevActiveWeekKey] ?: 0
    val weekGoalStats = monthGoalIndex.weekStatsByKey

    // Precomputed off the UI thread by AdatyViewModel!
    val summariesByDate = uiState.monthGridSummaries
    val topActiveStreak = uiState.topActiveStreak
    val freezeBudget = uiState.selectedMonthFreezeBudget

    val vis = uiState.settings.visibility

    var showMonthPicker by remember { mutableStateOf(false) }
    var showCopyLastMonthDialog by remember { mutableStateOf(false) }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // --- Month Header Bar ---
        item(key = "month_header", contentType = "month_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = MonthShape14,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 0.dp,
                    border = BorderStroke(
                        width = 0.85.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clickable { showMonthPicker = true }
                        .testTag("month_picker_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "${strings.monthName(monthKey.month)} ${monthKey.year}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = strings.monthPickerTitle,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(
                        onClick = onJumpToday,
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                        shape = MonthShape10,
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("month_today_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Today,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = strings.today,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    IconButton(
                        onClick = { onShiftMonth(-1) },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("month_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous month",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { onShiftMonth(1) },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("month_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next month",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // --- Quick Strip: Top Streak, Freezes, Stats & Copy Last Month ---
        if (vis.showMonthQuickStrip) {
        item(key = "month_quick_strip", contentType = "month_quick_strip") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (vis.showStreaksAndFreezes) {
                if (topActiveStreak > 0) {
                    Surface(
                        shape = MonthShape10,
                        color = adatyColors.mixedDayBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = adatyColors.mixedDayFg,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "$topActiveStreak",
                                fontFamily = DisplayFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = adatyColors.mixedDayFg
                            )
                        }
                    }
                }
                Surface(
                    shape = MonthShape10,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AcUnit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${freezeBudget.remaining}",
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            OutlinedButton(
                onClick = { showCopyLastMonthDialog = true },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = MonthShape11,
                modifier = Modifier
                    .height(34.dp)
                    .testTag("month_copy_last_btn")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = strings.copyLastMonthButton,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledTonalButton(
                onClick = onOpenStats,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = MonthShape11,
                modifier = Modifier
                    .height(34.dp)
                    .testTag("month_open_stats_btn")
            ) {
                Icon(Icons.Filled.Insights, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = strings.statsOpenButton,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        }
        }

        // --- Google-Calendar-Style Month Grid ---
        item(key = "month_calendar_grid", contentType = "month_calendar_grid") {
        Surface(
            shape = MonthShape16,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(monthKey, isRtl) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulated = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccumulated += dragAmount },
                        onDragEnd = {
                            val threshold = 110f
                            if (dragAccumulated > threshold) {
                                onShiftMonth(if (isRtl) 1 else -1)
                            } else if (dragAccumulated < -threshold) {
                                onShiftMonth(if (isRtl) -1 else 1)
                            }
                            dragAccumulated = 0f
                        }
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Weekday header row — week number always sits on the visual LEFT edge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isRtl) {
                        WeekColumnHeader(strings.weekShort)
                    }
                    orderedWeekdays.forEach { isoDay ->
                        val isFriday = isoDay == 5
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 4.dp)
                                .clip(MonthShape8)
                                .background(if (isFriday) adatyColors.fridayBg else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.weekdayShort(isoDay),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                color = if (isFriday) adatyColors.fridayText
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                    if (isRtl) {
                        WeekColumnHeader(strings.weekShort)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Calendar Weeks
                weekRows.forEach { weekRow ->
                    androidx.compose.runtime.key(weekRow.weekKey) {
                        val onWeekClick = remember(weekRow.weekKey, onOpenWeek) {
                            { onOpenWeek(weekRow.weekKey) }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (!isRtl) {
                                WeekNumberPill(
                                    weekNumber = weekRow.weekNumber,
                                    onClick = onWeekClick
                                )
                            }

                            weekRow.days.forEach { dateKey ->
                                androidx.compose.runtime.key(dateKey.toIsoString()) {
                                    val inCurrentMonth = dateKey.month == monthKey.month && dateKey.year == monthKey.year
                                    val summary = summariesByDate[dateKey.toIsoString()]
                                    val onCellClick = remember(dateKey, onOpenDay) {
                                        { onOpenDay(dateKey) }
                                    }
                                    MonthDayCell(
                                        dateKey = dateKey,
                                        isToday = dateKey == today,
                                        inCurrentMonth = inCurrentMonth,
                                        summary = summary,
                                        onClick = onCellClick,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (isRtl) {
                                WeekNumberPill(
                                    weekNumber = weekRow.weekNumber,
                                    onClick = onWeekClick
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        // --- Dedicated Week Goals & Month Goals Sections (visibility-controlled) ---
        if (vis.showGoalsSection) {
        item(key = "month_week_selector", contentType = "month_week_selector") {
        Surface(
            shape = MonthShape16,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("month_week_selector_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${strings.weekGoals} • ${strings.weekTitlePrefix} $activeWeekNumber",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(
                        onClick = { onOpenWeek(activeWeekKey) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("month_open_selected_week_btn")
                    ) {
                        Text(
                            text = strings.openWeekDetails,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = strings.openWeekDetails,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Horizontal week pills for every week in this month (using precomputed single-pass weekGoalStats)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    weekRows.forEach { row ->
                        val isSelected = row.weekKey == activeWeekKey
                        val (wkGoalsCount, wkDoneCount) = weekGoalStats[row.weekKey] ?: (0 to 0)
                        val containsToday = row.days.contains(today)
                        Surface(
                            shape = MonthShape11,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            border = if (!isSelected && containsToday) BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            ) else null,
                            modifier = Modifier
                                .clip(MonthShape11)
                                .clickable { selectedWeekKeyInMonth = row.weekKey }
                                .testTag("month_week_chip_${row.weekNumber}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${strings.weekShort} ${row.weekNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                if (wkGoalsCount > 0) {
                                    Text(
                                        text = "$wkDoneCount/$wkGoalsCount",
                                        fontFamily = DisplayFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                        else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        item(key = "month_week_goals", contentType = "month_goals_section") {
        CompactGoalsSection(
            title = "${strings.weekGoals} (${strings.weekShort} $activeWeekNumber)",
            goals = selectedWeekGoals,
            allGoals = uiState.goals,
            availableParentGoals = monthGoals,
            previousUnfinishedCount = prevSelectedWeekUnfinished,
            collapsible = true,
            initiallyExpanded = true,
            onAddGoal = { text -> onAddWeekGoal(activeWeekKey, text) },
            onToggleGoal = onToggleGoal,
            onEditGoal = onEditGoal,
            onDeleteGoal = onDeleteGoal,
            onMoveGoal = { from, to -> onMoveGoal(selectedWeekGoals, from, to) },
            onLinkGoal = onLinkGoal,
            onCarryOver = { onCarryOverWeekGoals(prevActiveWeekKey, activeWeekKey) },
            sectionTag = "month_week_goals_section"
        )
        }

        // --- Slim Collapsible Month Goals Section ---
        item(key = "month_goals", contentType = "month_goals_section") {
        CompactGoalsSection(
            title = strings.monthGoals,
            goals = monthGoals,
            allGoals = uiState.goals,
            previousUnfinishedCount = prevMonthUnfinished,
            collapsible = true,
            initiallyExpanded = false,
            onAddGoal = onAddMonthGoal,
            onToggleGoal = onToggleGoal,
            onEditGoal = onEditGoal,
            onDeleteGoal = onDeleteGoal,
            onMoveGoal = { from, to -> onMoveGoal(monthGoals, from, to) },
            onCarryOver = { onCarryOverMonthGoals(prevMonthIso, monthIso) },
            sectionTag = "month_goals_section"
        )
        }
        }

        // Friendly playful prompt if user hasn't created any habits yet
        if (uiState.habits.none { it.active }) {
        item(key = "month_empty_habits", contentType = "month_empty_habits") {
            Surface(
                shape = MonthShape18,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_mascot_happy_1795128094284),
                        contentDescription = strings.appName,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(MonthShape16),
                        contentScale = ContentScale.Crop
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.noHabitsYetTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.noHabitsYetSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = onOpenAddHabit,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("month_empty_add_habit")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.addHabit, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        }
    }

    // --- Month & Day Picker Sheet (lists months + days with Good/Mixed/Bad marked) ---
    if (showMonthPicker) {
        MonthAndDaysPickerSheet(
            currentMonth = monthKey,
            habits = uiState.habits,
            entriesByDate = uiState.entriesByDate,
            onSelectMonth = { onSelectMonth(it) },
            onOpenDay = { date ->
                showMonthPicker = false
                onOpenDay(date)
            },
            onDismiss = { showMonthPicker = false }
        )
    }

    if (showCopyLastMonthDialog) {
        AlertDialog(
            onDismissRequest = { showCopyLastMonthDialog = false },
            title = { Text(strings.copyLastMonthTitle) },
            text = { Text(strings.copyLastMonthBody) },
            confirmButton = {
                Button(onClick = {
                    onCopyLastMonth(monthKey)
                    showCopyLastMonthDialog = false
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showCopyLastMonthDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun WeekColumnHeader(label: String) {
    Box(
        modifier = Modifier.width(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun WeekNumberPill(
    weekNumber: Int,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(28.dp)
            .height(46.dp)
            .clip(MonthShape9)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .clickable(onClick = onClick)
            .testTag("week_pill_$weekNumber"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = weekNumber.toString(),
            fontFamily = DisplayFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun MonthDayCell(
    dateKey: DateKey,
    isToday: Boolean,
    inCurrentMonth: Boolean,
    summary: DaySummary?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val adatyColors = LocalAdatyColors.current
    val isFriday = dateKey.isFriday()

    val baseBg = when {
        !inCurrentMonth -> Color.Transparent
        summary != null && summary.totalHabits > 0 -> when (summary.state) {
            DayCompletionState.GOOD -> adatyColors.goodDayBg
            DayCompletionState.MIXED -> adatyColors.mixedDayBg
            DayCompletionState.BAD -> adatyColors.badDayBg
            DayCompletionState.EMPTY -> if (isFriday) adatyColors.fridayBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        }
        isFriday -> adatyColors.fridayBg
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
    }

    val borderColor = when {
        isToday -> MaterialTheme.colorScheme.primary
        isFriday && inCurrentMonth -> adatyColors.fridayBorder.copy(alpha = 0.65f)
        else -> Color.Transparent
    }

    val numberColor = when {
        !inCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        isToday -> MaterialTheme.colorScheme.primary
        isFriday -> adatyColors.fridayText
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .height(46.dp)
            .clip(MonthShape9)
            .background(baseBg)
            .border(
                width = if (isToday) 1.5.dp else if (isFriday && inCurrentMonth) 1.dp else 0.dp,
                color = borderColor,
                shape = MonthShape9
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 3.dp)
            .testTag("day_cell_${dateKey.toIsoString()}")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = dateKey.day.toString(),
                fontFamily = DisplayFontFamily,
                fontSize = 12.sp,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                color = numberColor
            )

            val marks = summary?.habitMarks.orEmpty()
            if (marks.isNotEmpty() && inCurrentMonth) {
                val visibleMarks = remember(marks) { marks.take(8) }
                val checkedBg = adatyColors.checkedCellBg
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                ) {
                    val count = visibleMarks.size
                    val radius = 2.5.dp.toPx()
                    val step = 7.dp.toPx()
                    val row1Count = minOf(count, 4)
                    val row2Count = (count - 4).coerceAtLeast(0)
                    val y1 = if (row2Count > 0) size.height * 0.28f else size.height * 0.5f
                    val y2 = size.height * 0.74f

                    val startX1 = (size.width - (row1Count - 1) * step) / 2f
                    for (i in 0 until row1Count) {
                        val m = visibleMarks[i]
                        drawCircle(
                            color = if (m.completed) checkedBg else Color(m.colorHex).copy(alpha = 0.32f),
                            radius = radius,
                            center = Offset(startX1 + i * step, y1)
                        )
                    }
                    if (row2Count > 0) {
                        val startX2 = (size.width - (row2Count - 1) * step) / 2f
                        for (i in 0 until row2Count) {
                            val m = visibleMarks[4 + i]
                            drawCircle(
                                color = if (m.completed) checkedBg else Color(m.colorHex).copy(alpha = 0.32f),
                                radius = radius,
                                center = Offset(startX2 + i * step, y2)
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(5.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthAndDaysPickerSheet(
    currentMonth: MonthKey,
    habits: List<HabitEntity>,
    entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
    onSelectMonth: (MonthKey) -> Unit,
    onOpenDay: (DateKey) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    var pickerYear by remember(currentMonth) { mutableStateOf(currentMonth.year) }

    val monthDays = remember(currentMonth) { currentMonth.allDates() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.monthPickerTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { pickerYear-- }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                    }
                    Text(
                        text = pickerYear.toString(),
                        fontFamily = DisplayFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { pickerYear++ }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }

            // 12 Month Pills (3 rows x 4)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (0 until 3).forEach { rowIdx ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..4).forEach { col ->
                            val m = rowIdx * 4 + col
                            val selected = currentMonth.year == pickerYear && currentMonth.month == m
                            Surface(
                                shape = MonthShape10,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectMonth(MonthKey(pickerYear, m)) }
                            ) {
                                Text(
                                    text = strings.monthName(m),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Days of selected month with Good / Mixed / Bad badges (precomputed once instead of per scroll frame)
            val pickerSummaries = remember(monthDays, habits, entriesByDate) {
                monthDays.associate { d ->
                    val iso = d.toIsoString()
                    iso to AdatyRepository.computeDaySummary(
                        dateIso = iso,
                        allHabits = habits,
                        entriesForDate = entriesByDate[iso].orEmpty()
                    )
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = monthDays,
                    key = { it.toIsoString() },
                    contentType = { "picker_day_row" }
                ) { dateKey ->
                    val iso = dateKey.toIsoString()
                    val summary = pickerSummaries.getValue(iso)
                    val (badgeBg, badgeFg, badgeText) = when (summary.state) {
                        DayCompletionState.GOOD -> Triple(adatyColors.goodDayBg, adatyColors.goodDayFg, strings.goodDay)
                        DayCompletionState.MIXED -> Triple(adatyColors.mixedDayBg, adatyColors.mixedDayFg, strings.mixedDay)
                        DayCompletionState.BAD -> Triple(adatyColors.badDayBg, adatyColors.badDayFg, strings.badDay)
                        DayCompletionState.EMPTY -> Triple(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            strings.noHabitsDay
                        )
                    }

                    Surface(
                        shape = MonthShape12,
                        color = if (dateKey.isFriday()) adatyColors.fridayBg.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDay(dateKey) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${dateKey.day}",
                                    fontFamily = DisplayFontFamily,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dateKey.isFriday()) adatyColors.fridayText
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.weekdayFull(dateKey.isoDayOfWeek()),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (summary.totalHabits > 0) {
                                    Text(
                                        text = "${summary.completedHabits}/${summary.totalHabits}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    shape = MonthShapePill,
                                    color = badgeBg
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeFg,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
