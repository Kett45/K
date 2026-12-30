package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarViewDay
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GoalEntity
import com.example.data.HabitEntity
import com.example.data.RecurrenceScope
import com.example.localization.LocalAppStrings
import com.example.ui.MonthUiState
import com.example.ui.components.CalendarAgendaView
import com.example.ui.components.CalendarHourlyGrid
import com.example.ui.components.HabitQuickActionsSheet
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey
import kotlinx.coroutines.launch

enum class CalendarViewMode {
    AGENDA,
    DAY,
    THREE_DAY,
    WEEK,
    MONTH
}

/**
 * Unified Google Calendar-style Calendar Hub featuring a side drawer menu to switch between:
 * Terminübersicht (Agenda), Tag (Day), 3 Tage (3-Day), Woche (Week), and Monat (existing MonthScreen).
 */
@Composable
fun CalendarHubScreen(
    uiState: MonthUiState,
    onShiftMonth: (Int) -> Unit,
    onSelectMonth: (MonthKey) -> Unit,
    onJumpToday: () -> Unit,
    onOpenDay: (DateKey) -> Unit,
    onOpenWeek: (String) -> Unit,
    onOpenAddHabit: () -> Unit,
    onOpenAddHabitAtHour: (DateKey, Int) -> Unit,
    onEditHabit: (HabitEntity, DateKey) -> Unit,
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
    onCopyLastMonth: (MonthKey) -> Unit = {},
    externalViewMode: CalendarViewMode? = null,
    onExternalViewModeChange: ((CalendarViewMode) -> Unit)? = null,
    externalAnchorDate: DateKey? = null,
    onExternalAnchorDateChange: ((DateKey) -> Unit)? = null,
    onRescheduleHabit: ((HabitEntity, DateKey, Int, Int) -> Unit)? = null,
    onRescheduleBlockedBySleep: (() -> Unit)? = null,
    onDeleteHabitWithScope: ((HabitEntity, DateKey, RecurrenceScope) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var localViewMode by remember { mutableStateOf(CalendarViewMode.WEEK) }
    var localAnchorDate by remember { mutableStateOf(DateKey.today()) }
    var quickActionTarget by remember { mutableStateOf<Pair<HabitEntity, DateKey>?>(null) }
    val viewMode = externalViewMode ?: localViewMode
    val setViewMode: (CalendarViewMode) -> Unit = { next ->
        localViewMode = next
        onExternalViewModeChange?.invoke(next)
    }
    val anchorDate = externalAnchorDate ?: localAnchorDate
    val setAnchorDate: (DateKey) -> Unit = { next ->
        localAnchorDate = next
        onExternalAnchorDateChange?.invoke(next)
    }
    val startIsoDay = uiState.settings.resolvedStartIsoDay()

    val displayedDates = remember(viewMode, anchorDate, startIsoDay) {
        when (viewMode) {
            CalendarViewMode.DAY -> listOf(anchorDate)
            CalendarViewMode.THREE_DAY -> listOf(anchorDate, anchorDate.plusDays(1), anchorDate.plusDays(2))
            CalendarViewMode.WEEK -> DateGridHelper.datesForWeekKey(anchorDate.toIsoWeekKey(), startIsoDay)
            CalendarViewMode.AGENDA -> listOf(anchorDate)
            CalendarViewMode.MONTH -> emptyList()
        }
    }

    val headerLabel = remember(viewMode, anchorDate, uiState.selectedMonth, strings) {
        when (viewMode) {
            CalendarViewMode.MONTH -> "${strings.monthName(uiState.selectedMonth.month)} ${uiState.selectedMonth.year}"
            CalendarViewMode.WEEK -> "${strings.weekTitlePrefix} ${DateGridHelper.weekNumberFromKey(anchorDate.toIsoWeekKey())} • ${strings.monthName(anchorDate.month).take(3)}"
            else -> "${strings.monthName(anchorDate.month)} ${anchorDate.year}"
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier
                    .width(270.dp)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 16.dp, horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = strings.calMenuTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                    HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))

                    listOf(
                        Triple(CalendarViewMode.AGENDA, strings.calViewAgenda, Icons.Filled.ViewAgenda),
                        Triple(CalendarViewMode.DAY, strings.calViewDay, Icons.Filled.CalendarViewDay),
                        Triple(CalendarViewMode.THREE_DAY, strings.calViewThreeDay, Icons.Filled.ViewColumn),
                        Triple(CalendarViewMode.WEEK, strings.calViewWeek, Icons.Filled.CalendarViewWeek),
                        Triple(CalendarViewMode.MONTH, strings.calViewMonth, Icons.Filled.CalendarMonth)
                    ).forEach { (mode, label, icon) ->
                        NavigationDrawerItem(
                            icon = { Icon(icon, contentDescription = null) },
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = if (viewMode == mode) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            selected = viewMode == mode,
                            onClick = {
                                setViewMode(mode)
                                scope.launch { drawerState.close() }
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("cal_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // --- Unified Top Google Calendar Switcher Bar ---
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { scope.launch { drawerState.open() } },
                        modifier = Modifier.testTag("cal_drawer_menu_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = strings.calMenuTitle
                        )
                    }

                    Text(
                        text = headerLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                            .clickable { scope.launch { drawerState.open() } }
                    )

                    if (viewMode != CalendarViewMode.MONTH) {
                        // Today chip
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    setAnchorDate(DateKey.today())
                                    onJumpToday()
                                }
                                .padding(horizontal = 2.dp)
                                .testTag("cal_today_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Today,
                                    contentDescription = strings.today,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                setAnchorDate(
                                    when (viewMode) {
                                        CalendarViewMode.DAY -> anchorDate.plusDays(-1)
                                        CalendarViewMode.THREE_DAY -> anchorDate.plusDays(-3)
                                        CalendarViewMode.WEEK -> anchorDate.plusDays(-7)
                                        CalendarViewMode.AGENDA -> anchorDate.plusDays(-7)
                                        CalendarViewMode.MONTH -> anchorDate
                                    }
                                )
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                        }

                        IconButton(
                            onClick = {
                                setAnchorDate(
                                    when (viewMode) {
                                        CalendarViewMode.DAY -> anchorDate.plusDays(1)
                                        CalendarViewMode.THREE_DAY -> anchorDate.plusDays(3)
                                        CalendarViewMode.WEEK -> anchorDate.plusDays(7)
                                        CalendarViewMode.AGENDA -> anchorDate.plusDays(7)
                                        CalendarViewMode.MONTH -> anchorDate
                                    }
                                )
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        }
                    } else {
                        // Compact view mode badge when viewing MonthScreen (which already has its own month controls)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clickable { scope.launch { drawerState.open() } }
                                .padding(end = 6.dp)
                        ) {
                            Text(
                                text = strings.calViewMonth,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Quick horizontal mode pill indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    CalendarViewMode.DAY to strings.calViewDay,
                    CalendarViewMode.THREE_DAY to strings.calViewThreeDay,
                    CalendarViewMode.WEEK to strings.calViewWeek,
                    CalendarViewMode.MONTH to strings.calViewMonth,
                    CalendarViewMode.AGENDA to strings.calViewAgenda
                ).forEach { (mode, label) ->
                    val selected = viewMode == mode
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .clickable { setViewMode(mode) }
                            .testTag("cal_pill_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // --- Active View Body ---
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                when (viewMode) {
                    CalendarViewMode.MONTH -> {
                        MonthScreen(
                            uiState = uiState,
                            onShiftMonth = onShiftMonth,
                            onSelectMonth = onSelectMonth,
                            onJumpToday = onJumpToday,
                            onOpenDay = onOpenDay,
                            onOpenWeek = onOpenWeek,
                            onOpenAddHabit = onOpenAddHabit,
                            onAddMonthGoal = onAddMonthGoal,
                            onToggleGoal = onToggleGoal,
                            onEditGoal = onEditGoal,
                            onDeleteGoal = onDeleteGoal,
                            onMoveGoal = onMoveGoal,
                            onCarryOverMonthGoals = onCarryOverMonthGoals,
                            onAddWeekGoal = onAddWeekGoal,
                            onLinkGoal = onLinkGoal,
                            onCarryOverWeekGoals = onCarryOverWeekGoals,
                            onOpenStats = onOpenStats,
                            onCopyLastMonth = onCopyLastMonth
                        )
                    }
                    CalendarViewMode.AGENDA -> {
                        CalendarAgendaView(
                            anchorDate = anchorDate,
                            habits = uiState.habits,
                            entriesByDate = uiState.entriesByDate,
                            onOpenDay = onOpenDay,
                            onHabitClick = onEditHabit,
                            onHabitLongClick = onDeleteHabitWithScope?.let {
                                { habit, date -> quickActionTarget = habit to date }
                            }
                        )
                    }
                    CalendarViewMode.DAY,
                    CalendarViewMode.THREE_DAY,
                    CalendarViewMode.WEEK -> {
                        CalendarHourlyGrid(
                            dates = displayedDates,
                            habits = uiState.habits,
                            entriesByDate = uiState.entriesByDate,
                            settings = uiState.settings,
                            reminders = uiState.reminders,
                            onShiftPeriod = { deltaDays ->
                                setAnchorDate(anchorDate.plusDays(deltaDays))
                            },
                            onOpenDay = onOpenDay,
                            onHabitClick = onEditHabit,
                            onEmptyHourClick = onOpenAddHabitAtHour,
                            onHabitLongClick = onDeleteHabitWithScope?.let {
                                { habit, date -> quickActionTarget = habit to date }
                            },
                            onRescheduleHabit = onRescheduleHabit,
                            onRescheduleBlockedBySleep = onRescheduleBlockedBySleep
                        )
                    }
                }
            }
        }
    }

    quickActionTarget?.let { (habit, targetDate) ->
        val deleteHandler = onDeleteHabitWithScope
        if (deleteHandler != null) {
            val dateLabel = "${strings.weekdayShort(targetDate.isoDayOfWeek())} ${targetDate.day} ${strings.monthName(targetDate.month)}"
            HabitQuickActionsSheet(
                habit = habit,
                dateLabel = dateLabel,
                onEdit = { onEditHabit(habit, targetDate) },
                onDeleteWithScope = { recScope ->
                    deleteHandler(habit, targetDate, recScope)
                },
                onDismiss = { quickActionTarget = null }
            )
        }
    }
}
