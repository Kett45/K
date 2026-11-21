package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AppLanguage
import com.example.data.GoalScope
import com.example.data.HabitEntity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.example.export.ExportBackupManager
import com.example.export.ExportScope
import com.example.localization.LocalAppStrings
import com.example.localization.stringsFor
import com.example.ui.AdatyViewModel
import com.example.ui.components.HabitEditorSheet
import com.example.ui.components.OnboardingGuideDialog
import com.example.ui.components.PinnedDayTimelineBar
import com.example.ui.components.TelegramMicButton
import com.example.ui.components.VoiceRecordingOverlayBar
import com.example.ui.screens.DayScreen
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.MonthScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.WeekScreen
import com.example.ui.theme.AdatyTheme
import com.example.util.DateKey
import com.example.util.MonthKey
import com.example.voice.VoiceRecordingService
import com.example.widget.WidgetDeepLink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

object AdatyRoutes {
    const val MONTH = "month"
    const val WEEK = "week"
    const val DAY = "day"
    const val HABITS = "habits"
    const val SETTINGS = "settings"
    const val STATS = "stats"
}

data class PendingDeepLink(
    val target: String,
    val dateIso: String? = null,
    val weekKey: String? = null,
    val monthIso: String? = null,
    val openAddHabit: Boolean = false,
    val id: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    private val deepLinkFlow = MutableStateFlow<PendingDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        parseIntentDeepLink(intent)

        setContent {
            val viewModel: AdatyViewModel = viewModel()
            val pendingLink by deepLinkFlow.collectAsStateWithLifecycle()
            AdatyAppRoot(
                viewModel = viewModel,
                pendingDeepLink = pendingLink,
                onDeepLinkConsumed = { deepLinkFlow.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseIntentDeepLink(intent)
    }

    private fun parseIntentDeepLink(intent: Intent?) {
        val target = intent?.getStringExtra(WidgetDeepLink.EXTRA_NAV_TARGET) ?: return
        deepLinkFlow.value = PendingDeepLink(
            target = target,
            dateIso = intent.getStringExtra(WidgetDeepLink.EXTRA_NAV_DATE),
            weekKey = intent.getStringExtra(WidgetDeepLink.EXTRA_NAV_WEEK),
            monthIso = intent.getStringExtra(WidgetDeepLink.EXTRA_NAV_MONTH),
            openAddHabit = intent.getBooleanExtra(WidgetDeepLink.EXTRA_OPEN_ADD_HABIT, false)
        )
    }
}

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun AdatyAppRoot(
    viewModel: AdatyViewModel,
    pendingDeepLink: PendingDeepLink? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recordingState by VoiceRecordingService.state.collectAsStateWithLifecycle()
    val strings = remember(uiState.settings.language) { stringsFor(uiState.settings.language) }
    val direction = if (uiState.settings.language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AdatyRoutes.DAY

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showHabitEditor by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var preselectedSlotId by remember { mutableStateOf<Long?>(null) }
    var showGuideManually by remember { mutableStateOf(false) }
    var onboardingDismissedThisSession by remember { mutableStateOf(false) }

    var micDragX by remember { mutableFloatStateOf(0f) }
    var micDragY by remember { mutableFloatStateOf(0f) }

    // Helper lambdas for Export ZIP & Copy for AI
    val handleExportZip: (ExportScope) -> Unit = { scope ->
        viewModel.exportZip(
            scope = scope,
            monthKey = uiState.selectedMonth,
            onReady = { zipFile ->
                ExportBackupManager.launchShareZip(context, zipFile, strings.exportZipButton)
            },
            onError = {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(strings.exportErrorMsg)
                }
            }
        )
    }
    val handleCopyForAi: (ExportScope) -> Unit = { scope ->
        viewModel.buildCopyForAi(
            scope = scope,
            monthKey = uiState.selectedMonth,
            onReady = { text ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Adaty AI Report", text))
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(strings.copyForAiSuccess)
                }
            },
            onError = {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(strings.exportErrorMsg)
                }
            }
        )
    }

    // Handle deep links from Home-Screen Widgets
    LaunchedEffect(pendingDeepLink?.id) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        link.monthIso?.let { viewModel.selectMonth(MonthKey.parse(it)) }
        link.dateIso?.let { viewModel.selectDate(DateKey.parse(it)) }
        link.weekKey?.let { viewModel.selectWeek(it) }

        val route = when (link.target) {
            WidgetDeepLink.TARGET_DAY -> AdatyRoutes.DAY
            WidgetDeepLink.TARGET_WEEK -> AdatyRoutes.WEEK
            else -> AdatyRoutes.MONTH
        }
        navController.navigate(route) {
            launchSingleTop = true
        }
        if (link.openAddHabit) {
            editingHabit = null
            preselectedSlotId = uiState.slots.firstOrNull()?.id
            showHabitEditor = true
        }
        onDeepLinkConsumed()
    }

    LaunchedEffect(Unit) {
        viewModel.undoEvents.collect { event ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.undoLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                event.onUndo()
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
        }
    }

    val tabs = remember(strings) {
        listOf(
            BottomTab(
                route = AdatyRoutes.DAY,
                label = strings.navHome,
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home,
                testTag = "nav_day"
            ),
            BottomTab(
                route = AdatyRoutes.MONTH,
                label = strings.navCalendar,
                selectedIcon = Icons.Filled.CalendarMonth,
                unselectedIcon = Icons.Outlined.CalendarMonth,
                testTag = "nav_month"
            ),
            BottomTab(
                route = AdatyRoutes.HABITS,
                label = strings.navHabits,
                selectedIcon = Icons.Filled.Checklist,
                unselectedIcon = Icons.Outlined.Checklist,
                testTag = "nav_habits"
            ),
            BottomTab(
                route = AdatyRoutes.SETTINGS,
                label = strings.navSettings,
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_settings"
            )
        )
    }

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides direction
    ) {
        AdatyTheme(themeMode = uiState.settings.themeMode) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    // Permanently pinned Dark 24h Day Timeline Bar across ALL screens
                    PinnedDayTimelineBar(
                        settings = uiState.settings,
                        slots = uiState.slots
                    )
                },
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (!recordingState.isRecording && (currentRoute == AdatyRoutes.MONTH || currentRoute == AdatyRoutes.DAY)) {
                        FloatingActionButton(
                            onClick = {
                                editingHabit = null
                                preselectedSlotId = uiState.slots.firstOrNull()?.id
                                showHabitEditor = true
                            },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("fab_add_habit")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = strings.addHabit,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                },
                bottomBar = {
                    // Compact fixed-height mobile NavigationBar — VoiceRecordingOverlayBar floats separately above it
                    // so pressing & holding the Mic NEVER shifts layout height or interrupts touch gestures!
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = currentRoute == tab.route ||
                                (currentRoute == AdatyRoutes.WEEK && tab.route == AdatyRoutes.MONTH) ||
                                (currentRoute == AdatyRoutes.STATS && tab.route == AdatyRoutes.DAY)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (currentRoute != tab.route) {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(21.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )

                            // Center Hold-to-Record Mic button in the bottom bar
                            if (idx == 1) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    TelegramMicButton(
                                        recordingState = recordingState,
                                        onShowHint = { msg ->
                                            coroutineScope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar(
                                                    message = msg,
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        },
                                        onDragProgress = { dx, dy ->
                                            micDragX = dx
                                            micDragY = dy
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AdatyRoutes.DAY,
                        enterTransition = { fadeIn(animationSpec = tween(100)) },
                        exitTransition = { fadeOut(animationSpec = tween(80)) },
                        popEnterTransition = { fadeIn(animationSpec = tween(100)) },
                        popExitTransition = { fadeOut(animationSpec = tween(80)) }
                    ) {
                        composable(AdatyRoutes.MONTH) {
                            MonthScreen(
                                uiState = uiState,
                                onShiftMonth = { viewModel.shiftMonth(it) },
                                onSelectMonth = { viewModel.selectMonth(it) },
                                onJumpToday = { viewModel.jumpToToday() },
                                onOpenDay = { dateKey ->
                                    viewModel.selectDate(dateKey)
                                    navController.navigate(AdatyRoutes.DAY) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenWeek = { weekKey ->
                                    viewModel.selectWeek(weekKey)
                                    navController.navigate(AdatyRoutes.WEEK) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenAddHabit = {
                                    editingHabit = null
                                    preselectedSlotId = uiState.slots.firstOrNull()?.id
                                    showHabitEditor = true
                                },
                                onAddMonthGoal = { text ->
                                    viewModel.addGoal(
                                        scope = GoalScope.MONTH,
                                        periodKey = uiState.selectedMonth.toIsoString(),
                                        text = text
                                    )
                                },
                                onToggleGoal = { viewModel.toggleGoal(it) },
                                onEditGoal = { goal, text -> viewModel.updateGoalText(goal, text) },
                                onDeleteGoal = { goal ->
                                    viewModel.deleteGoalWithUndo(
                                        goal = goal,
                                        deletedMsg = strings.goalDeletedUndo,
                                        undoLabel = strings.undo
                                    )
                                },
                                onMoveGoal = { list, from, to -> viewModel.moveGoal(list, from, to) },
                                onCarryOverMonthGoals = { fromMonth, toMonth ->
                                    viewModel.carryOverGoals(GoalScope.MONTH, fromMonth, toMonth)
                                },
                                onAddWeekGoal = { weekKey, text ->
                                    viewModel.addGoal(
                                        scope = GoalScope.WEEK,
                                        periodKey = weekKey,
                                        text = text
                                    )
                                },
                                onLinkGoal = { goal, parentId -> viewModel.linkGoalToParent(goal, parentId) },
                                onCarryOverWeekGoals = { fromWeek, toWeek ->
                                    viewModel.carryOverGoals(GoalScope.WEEK, fromWeek, toWeek)
                                },
                                onOpenStats = {
                                    navController.navigate(AdatyRoutes.STATS) {
                                        launchSingleTop = true
                                    }
                                },
                                onCopyLastMonth = { targetMonth ->
                                    viewModel.copyLastMonth(
                                        targetMonth = targetMonth,
                                        successMsg = strings.copyLastMonthSuccess,
                                        nothingMsg = strings.copyLastMonthNothing
                                    )
                                }
                            )
                        }

                        composable(AdatyRoutes.STATS) {
                            StatsScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onShiftMonth = { viewModel.shiftMonth(it) },
                                onOpenDay = { dateKey ->
                                    viewModel.selectDate(dateKey)
                                    navController.navigate(AdatyRoutes.DAY) {
                                        launchSingleTop = true
                                    }
                                },
                                onRenameVoiceNote = { note, title -> viewModel.renameVoiceNote(note, title) },
                                onDeleteVoiceNote = { note -> viewModel.deleteVoiceNote(note) },
                                onExportZip = handleExportZip,
                                onCopyForAi = handleCopyForAi
                            )
                        }

                        composable(AdatyRoutes.WEEK) {
                            WeekScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onSelectWeek = { viewModel.selectWeek(it) },
                                onOpenDay = { dateKey ->
                                    viewModel.selectDate(dateKey)
                                    navController.navigate(AdatyRoutes.DAY) {
                                        launchSingleTop = true
                                    }
                                },
                                onAddWeekGoal = { text ->
                                    viewModel.addGoal(
                                        scope = GoalScope.WEEK,
                                        periodKey = uiState.selectedWeekKey,
                                        text = text
                                    )
                                },
                                onToggleGoal = { viewModel.toggleGoal(it) },
                                onEditGoal = { goal, text -> viewModel.updateGoalText(goal, text) },
                                onDeleteGoal = { goal ->
                                    viewModel.deleteGoalWithUndo(
                                        goal = goal,
                                        deletedMsg = strings.goalDeletedUndo,
                                        undoLabel = strings.undo
                                    )
                                },
                                onMoveGoal = { list, from, to -> viewModel.moveGoal(list, from, to) },
                                onLinkGoal = { goal, parentId -> viewModel.linkGoalToParent(goal, parentId) },
                                onCarryOverWeekGoals = { fromWeek, toWeek ->
                                    viewModel.carryOverGoals(GoalScope.WEEK, fromWeek, toWeek)
                                }
                            )
                        }

                        composable(AdatyRoutes.DAY) {
                            DayScreen(
                                uiState = uiState,
                                onShiftDate = { viewModel.shiftDate(it) },
                                onJumpToday = { viewModel.jumpToToday() },
                                onToggleCheckHabit = { dateIso, habit ->
                                    viewModel.toggleCheckHabit(
                                        dateIso = dateIso,
                                        habit = habit,
                                        checkedMsg = strings.habitCheckedUndo,
                                        uncheckedMsg = strings.habitUncheckedUndo,
                                        undoLabel = strings.undo
                                    )
                                },
                                onSetNumberHabit = { dateIso, habit, value ->
                                    viewModel.setNumberHabitValue(dateIso, habit, value)
                                },
                                onUpdatePresets = { habit, csv ->
                                    viewModel.updateHabitPresets(habit, csv)
                                },
                                onOpenAddHabitForDay = { slotId ->
                                    editingHabit = null
                                    preselectedSlotId = slotId ?: uiState.slots.firstOrNull()?.id
                                    showHabitEditor = true
                                },
                                onEditHabit = { habit ->
                                    editingHabit = habit
                                    preselectedSlotId = habit.slotId
                                    showHabitEditor = true
                                },
                                onSaveNote = { dateIso, text -> viewModel.saveDayNote(dateIso, text) },
                                onRenameVoiceNote = { note, title -> viewModel.renameVoiceNote(note, title) },
                                onDeleteVoiceNote = { note -> viewModel.deleteVoiceNote(note) },
                                onAddGoal = { scope, periodKey, text, parentId, category, targetDate ->
                                    viewModel.addGoal(
                                        scope = scope,
                                        periodKey = periodKey,
                                        text = text,
                                        parentGoalId = parentId,
                                        category = category,
                                        targetDate = targetDate
                                    )
                                },
                                onToggleGoal = { viewModel.toggleGoal(it) },
                                onUpdateGoal = { goal -> viewModel.updateGoal(goal) },
                                onDeleteGoal = { goal ->
                                    viewModel.deleteGoalWithUndo(
                                        goal = goal,
                                        deletedMsg = strings.goalDeletedUndo,
                                        undoLabel = strings.undo
                                    )
                                },
                                onMoveGoal = { list, from, to -> viewModel.moveGoal(list, from, to) },
                                onLinkGoal = { goal, parentId -> viewModel.linkGoalToParent(goal, parentId) },
                                onCarryOverGoals = { scope, fromKey, toKey ->
                                    viewModel.carryOverGoals(scope, fromKey, toKey)
                                },
                                onOpenWeek = { wk ->
                                    viewModel.selectWeek(wk)
                                    navController.navigate(AdatyRoutes.WEEK) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenStats = {
                                    navController.navigate(AdatyRoutes.STATS) {
                                        launchSingleTop = true
                                    }
                                },
                                onManualFreeze = { dateIso, habitId ->
                                    viewModel.applyManualFreeze(
                                        dateIso = dateIso,
                                        habitId = habitId,
                                        successMsg = strings.streakManualFreezeApplied,
                                        noFreezesMsg = strings.streakNoFreezesLeft
                                    )
                                }
                            )
                        }

                        composable(AdatyRoutes.HABITS) {
                            HabitsScreen(
                                uiState = uiState,
                                onAddHabit = {
                                    editingHabit = null
                                    preselectedSlotId = uiState.slots.firstOrNull()?.id
                                    showHabitEditor = true
                                },
                                onEditHabit = { habit ->
                                    editingHabit = habit
                                    preselectedSlotId = habit.slotId
                                    showHabitEditor = true
                                },
                                onArchiveHabit = { habit, archive -> viewModel.archiveHabit(habit, archive) },
                                onDeleteHabit = { viewModel.deleteHabit(it) },
                                onMoveHabitInSlot = { list, from, to ->
                                    viewModel.moveHabitInSlot(list, from, to)
                                }
                            )
                        }

                        composable(AdatyRoutes.SETTINGS) {
                            SettingsScreen(
                                uiState = uiState,
                                onSetLanguage = { viewModel.setLanguage(it) },
                                onSetThemeMode = { viewModel.setThemeMode(it) },
                                onSetFirstDayMode = { viewModel.setFirstDayMode(it) },
                                onSetDayGoalsPosition = { viewModel.setDayGoalsPosition(it) },
                                onSetDefaultSleepWake = { s, w -> viewModel.setDefaultSleepWake(s, w) },
                                onSetDifferentSleepPerDay = { viewModel.setDifferentSleepPerDay(it) },
                                onSetSleepWakeForDay = { d, s, w -> viewModel.setSleepWakeForDay(d, s, w) },
                                onAddSlot = { name, mins -> viewModel.addSlot(name, mins) },
                                onUpdateSlot = { viewModel.updateSlot(it) },
                                onMoveSlot = { list, from, to -> viewModel.moveSlot(list, from, to) },
                                onDeleteSlot = { slot ->
                                    viewModel.deleteSlot(slot) {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(strings.cantDeleteLastSlot)
                                        }
                                    }
                                },
                                onTestAlarm = {
                                    viewModel.scheduleTestAlarm(strings.testAlarmHabitName)
                                },
                                onSetFreezeMode = { viewModel.setFreezeMode(it) },
                                onSetNightlySummary = { enabled, mins -> viewModel.setNightlySummary(enabled, mins) },
                                onExportZip = handleExportZip,
                                onCopyForAi = handleCopyForAi,
                                onCreateFullBackup = { uri ->
                                    viewModel.createFullBackup(
                                        destUri = uri,
                                        successMsg = strings.backupSuccessMsg,
                                        errorMsg = strings.backupErrorMsg
                                    )
                                },
                                onRestoreFullBackup = { uri ->
                                    viewModel.restoreFullBackup(
                                        srcUri = uri,
                                        successMsg = strings.restoreSuccessMsg,
                                        errorMsg = strings.backupErrorMsg
                                    )
                                },
                                onOpenGuide = { showGuideManually = true }
                            )
                        }
                    }

                    // Floating Voice Recording Overlay Bar — sits cleanly above bottom bar with ZERO layout shift!
                    VoiceRecordingOverlayBar(
                        recordingState = recordingState,
                        dragX = micDragX,
                        dragY = micDragY,
                        onStopAndSave = {
                            VoiceRecordingService.stopAndSave(context)
                            coroutineScope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(
                                    message = strings.voiceSavedMessage,
                                    duration = SnackbarDuration.Short
                                )
                            }
                        },
                        onCancel = {
                            VoiceRecordingService.cancel(context)
                            coroutineScope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(
                                    message = strings.voiceCancelledMessage,
                                    duration = SnackbarDuration.Short
                                )
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            if (showHabitEditor && uiState.slots.isNotEmpty()) {
                val habitForEdit = editingHabit
                val slotsOrdered = if (habitForEdit == null && preselectedSlotId != null) {
                    val chosen = uiState.slots.firstOrNull { it.id == preselectedSlotId }
                    if (chosen != null) listOf(chosen) + uiState.slots.filter { it.id != chosen.id }
                    else uiState.slots
                } else {
                    uiState.slots
                }
                HabitEditorSheet(
                    existingHabit = habitForEdit,
                    existingReminder = habitForEdit?.let { uiState.remindersByHabitId[it.id] },
                    slots = slotsOrdered,
                    referenceDate = uiState.selectedDate,
                    onDismiss = {
                        showHabitEditor = false
                        editingHabit = null
                    },
                    onSave = { habit, reminderDraft ->
                        viewModel.saveHabit(habit, reminderDraft)
                    }
                )
            }

            // First-run onboarding guide (once when slots loaded and not completed yet) or reopened from Settings
            val showOnboarding = showGuideManually ||
                (!onboardingDismissedThisSession && uiState.slots.isNotEmpty() && !uiState.settings.onboardingCompleted)
            if (showOnboarding) {
                OnboardingGuideDialog(
                    onFinish = {
                        showGuideManually = false
                        onboardingDismissedThisSession = true
                        viewModel.setOnboardingCompleted(true)
                    }
                )
            }
        }
    }
}
