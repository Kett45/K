package com.example

import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlin.math.abs
import com.example.data.AppLanguage
import com.example.data.DisplayScaleResolver
import com.example.data.GoalScope
import com.example.data.HabitEntity
import com.example.data.SettingsStore
import com.example.data.ThemeMode
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.example.export.ExportBackupManager
import com.example.export.ExportScope
import com.example.localization.GermanStrings
import com.example.localization.LocalAppStrings
import com.example.ui.AdatyViewModel
import com.example.ui.ClockViewModel
import com.example.ui.clock.ClockHubScreen
import com.example.ui.components.HabitEditorSheet
import com.example.ui.components.OnboardingGuideDialog
import com.example.ui.components.PinnedDayTimelineBar
import com.example.ui.components.TelegramMicButton
import com.example.ui.components.VoiceRecordingOverlayBar
import com.example.ui.screens.AnalyticsArchiveScreen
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
    const val CLOCK = "clock"
    const val SETTINGS = "settings"
    const val STATS = "stats"
    const val ANALYTICS = "analytics"
}

data class PendingDeepLink(
    val target: String,
    val dateIso: String? = null,
    val weekKey: String? = null,
    val monthIso: String? = null,
    val openAddHabit: Boolean = false,
    val openAddAlarm: Boolean = false,
    val id: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    private val deepLinkFlow = MutableStateFlow<PendingDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cachedTheme = SettingsStore.readCachedThemeMode(this)
        val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val darkStart = when (cachedTheme) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> isNight
        }
        window.setBackgroundDrawable(
            ColorDrawable(if (darkStart) 0xFF05080F.toInt() else 0xFFF0F7FA.toInt())
        )
        enableEdgeToEdge(
            statusBarStyle = if (darkStart) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            }
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        applyImmersiveFullScreen()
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

    private fun applyImmersiveFullScreen() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun parseIntentDeepLink(intent: Intent?) {
        val target = intent?.getStringExtra(WidgetDeepLink.EXTRA_NAV_TARGET) ?: return
        deepLinkFlow.value = PendingDeepLink(
            target = target,
            dateIso = intent.getStringExtra(WidgetDeepLink.EXTRA_NAV_DATE),
            weekKey = intent.getStringExtra(WidgetDeepLink.EXTRA_NAV_WEEK),
            monthIso = intent.getStringExtra(WidgetDeepLink.EXTRA_NAV_MONTH),
            openAddHabit = intent.getBooleanExtra(WidgetDeepLink.EXTRA_OPEN_ADD_HABIT, false),
            openAddAlarm = intent.getBooleanExtra(WidgetDeepLink.EXTRA_OPEN_ADD_ALARM, false)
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
    clockViewModel: ClockViewModel = viewModel(),
    pendingDeepLink: PendingDeepLink? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recordingState by VoiceRecordingService.state.collectAsStateWithLifecycle()
    val strings = GermanStrings
    val direction = LayoutDirection.Ltr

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
    var openAddAlarmFromWidget by remember { mutableStateOf(false) }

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
            WidgetDeepLink.TARGET_CLOCK -> AdatyRoutes.CLOCK
            else -> AdatyRoutes.MONTH
        }
        if (link.openAddAlarm) {
            openAddAlarmFromWidget = true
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
                route = AdatyRoutes.CLOCK,
                label = strings.clockHubTitle,
                selectedIcon = Icons.Filled.Alarm,
                unselectedIcon = Icons.Outlined.Alarm,
                testTag = "nav_clock"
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

    val visibility = uiState.settings.visibility

    // Smart top notification pill appears ONLY on the Home screen (DAY) and is completely hidden elsewhere
    val isHomeScreen = currentRoute == AdatyRoutes.DAY
    val showSmartTopTimeline = visibility.showTopTimelineBar && isHomeScreen

    // Auto-hide bars on downward scroll, reappear immediately on upward scroll or route change
    var barsVisible by remember { mutableStateOf(true) }
    LaunchedEffect(currentRoute, recordingState.isRecording) {
        barsVisible = true
    }

    val isRecordingState by rememberUpdatedState(recordingState.isRecording)
    val barsScrollConnection = remember {
        var scrollAcc = 0f
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isRecordingState) {
                    barsVisible = true
                    scrollAcc = 0f
                    return Offset.Zero
                }
                val dy = available.y
                if (dy < -1f) {
                    if (scrollAcc > 0f) scrollAcc = 0f
                    scrollAcc += dy
                    if (scrollAcc < -32f && barsVisible) {
                        barsVisible = false
                        scrollAcc = 0f
                    }
                } else if (dy > 1f) {
                    if (scrollAcc < 0f) scrollAcc = 0f
                    scrollAcc += dy
                    if (scrollAcc > 14f && !barsVisible) {
                        barsVisible = true
                        scrollAcc = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }

    val activeTabIndex = remember(currentRoute, tabs) {
        val resolvedRoute = when (currentRoute) {
            AdatyRoutes.WEEK -> AdatyRoutes.MONTH
            AdatyRoutes.STATS -> AdatyRoutes.DAY
            AdatyRoutes.ANALYTICS -> AdatyRoutes.SETTINGS
            else -> currentRoute
        }
        tabs.indexOfFirst { it.route == resolvedRoute }.coerceAtLeast(0)
    }

    val navigateToTab: (String) -> Unit = { targetRoute ->
        if (currentRoute != targetRoute) {
            barsVisible = true
            navController.navigate(targetRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = baseDensity

    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalAppStrings provides strings,
        LocalLayoutDirection provides direction
    ) {
        val haptic = LocalHapticFeedback.current
        val showBottomBar = barsVisible || recordingState.isRecording
        val barLiftPx = with(scaledDensity) { -68.dp.toPx() }
        val fabTranslationYPx by animateFloatAsState(
            targetValue = if (showBottomBar) barLiftPx else 0f,
            animationSpec = tween(180),
            label = "fab_bottom_translate"
        )
        var bottomSwipeDragPx by remember { mutableFloatStateOf(0f) }
        val swipeThresholdPx = with(scaledDensity) { 46.dp.toPx() }
        val currentTabIndexState by rememberUpdatedState(activeTabIndex)
        val currentTabsState by rememberUpdatedState(tabs)
        val currentDirState by rememberUpdatedState(direction)
        val currentNavigateToTab by rememberUpdatedState(navigateToTab)

        // Live Chrome-style target tab preview while swiping horizontally on the bottom bar (derivedStateOf prevents root recomposition on every drag pixel!)
        val swipeStep by remember(swipeThresholdPx, direction) {
            androidx.compose.runtime.derivedStateOf {
                val drag = bottomSwipeDragPx
                if (abs(drag) < swipeThresholdPx * 0.45f) 0
                else if (direction == LayoutDirection.Rtl) {
                    if (drag > 0f) 1 else -1
                } else {
                    if (drag < 0f) 1 else -1
                }
            }
        }
        val swipePreviewTab = remember(swipeStep, activeTabIndex, tabs) {
            if (swipeStep == 0) null
            else tabs.getOrNull(activeTabIndex + swipeStep)
        }

        AdatyTheme(themeMode = uiState.settings.themeMode) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .padding(bottom = 20.dp)
                            .graphicsLayer { translationY = fabTranslationYPx }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding)
                        .nestedScroll(barsScrollConnection)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AdatyRoutes.DAY,
                        modifier = Modifier.fillMaxSize(),
                        enterTransition = {
                            fadeIn(animationSpec = tween(150)) +
                                scaleIn(initialScale = 0.985f, animationSpec = tween(150))
                        },
                        exitTransition = { fadeOut(animationSpec = tween(110)) },
                        popEnterTransition = {
                            fadeIn(animationSpec = tween(150)) +
                                scaleIn(initialScale = 0.985f, animationSpec = tween(150))
                        },
                        popExitTransition = { fadeOut(animationSpec = tween(110)) }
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
                                onOpenClock = {
                                    navController.navigate(AdatyRoutes.CLOCK) {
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
                                },
                                onCreateCameraPhotoFile = { dateIso ->
                                    viewModel.createNewDayPhotoFile(dateIso)
                                },
                                onAddCameraPhoto = { dateIso, file ->
                                    viewModel.addDayPhotoFromCameraFile(dateIso, file)
                                },
                                onAddGalleryPhoto = { dateIso, uri ->
                                    viewModel.addDayPhotoFromGalleryUri(dateIso, uri)
                                },
                                onDeletePhoto = { photo ->
                                    viewModel.deleteDayPhoto(photo)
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

                        composable(AdatyRoutes.CLOCK) {
                            ClockHubScreen(
                                clockViewModel = clockViewModel,
                                initialOpenAddAlarm = openAddAlarmFromWidget,
                                onAddAlarmConsumed = { openAddAlarmFromWidget = false }
                            )
                        }

                        composable(AdatyRoutes.SETTINGS) {
                            val screenWidthDp = LocalConfiguration.current.screenWidthDp.toFloat()
                            SettingsScreen(
                                uiState = uiState,
                                screenWidthDp = screenWidthDp,
                                baseDensity = baseDensity,
                                onSetLanguage = { viewModel.setLanguage(it) },
                                onSetThemeMode = { viewModel.setThemeMode(it) },
                                onSetDisplayScalePreset = { viewModel.setDisplayScalePreset(it, screenWidthDp) },
                                onSetCustomUiScale = { ui, font -> viewModel.setCustomUiScale(ui, font) },
                                onSetCustomFontScale = { font, ui -> viewModel.setCustomFontScale(font, ui) },
                                onResetDisplayScaleToAuto = { viewModel.resetDisplayScaleToAuto() },
                                onUpdateVisibility = { viewModel.updateVisibility(it) },
                                onShowAllElements = { viewModel.showAllElements() },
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
                                onSetClockFaceStyle = { style -> viewModel.setClockFaceStyle(style) },
                                onOpenClock = {
                                    navController.navigate(AdatyRoutes.CLOCK) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenGuide = { showGuideManually = true },
                                onOpenAnalytics = {
                                    navController.navigate(AdatyRoutes.ANALYTICS) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable(AdatyRoutes.ANALYTICS) {
                            AnalyticsArchiveScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onOpenDay = { dateKey ->
                                    viewModel.selectDate(dateKey)
                                    navController.navigate(AdatyRoutes.DAY) {
                                        launchSingleTop = true
                                    }
                                },
                                onRenamePhoto = { photo, title ->
                                    viewModel.renameDayPhoto(photo, title)
                                },
                                onDeletePhoto = { photo ->
                                    viewModel.deleteDayPhoto(photo)
                                },
                                onRenameVoiceNote = { note, title ->
                                    viewModel.renameVoiceNote(note, title)
                                },
                                onDeleteVoiceNote = { note ->
                                    viewModel.deleteVoiceNote(note)
                                }
                            )
                        }
                    }

                    // 1. Floating Smart-Notification Top Day Timeline Pill (Home screen ONLY, hides smoothly on downward scroll)
                    AnimatedVisibility(
                        visible = showSmartTopTimeline && barsVisible,
                        enter = slideInVertically(animationSpec = tween(220)) { -it } + fadeIn(tween(180)),
                        exit = slideOutVertically(animationSpec = tween(200)) { -it } + fadeOut(tween(150)),
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        PinnedDayTimelineBar(
                            settings = uiState.settings,
                            slots = uiState.slots,
                            onOpenClock = { navigateToTab(AdatyRoutes.CLOCK) }
                        )
                    }

                    // 2. Floating Add Habit FAB (rides smoothly above the auto-hiding bottom bar)
                    if (
                        visibility.showFloatingAddButton &&
                        !recordingState.isRecording &&
                        (currentRoute == AdatyRoutes.MONTH || currentRoute == AdatyRoutes.DAY)
                    ) {
                        FloatingActionButton(
                            onClick = {
                                editingHabit = null
                                preselectedSlotId = uiState.slots.firstOrNull()?.id
                                showHabitEditor = true
                            },
                            shape = RoundedCornerShape(18.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            elevation = FloatingActionButtonDefaults.elevation(
                                defaultElevation = 6.dp,
                                pressedElevation = 8.dp
                            ),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 16.dp, bottom = 20.dp)
                                .graphicsLayer { translationY = fabTranslationYPx }
                                .size(54.dp)
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .testTag("fab_add_habit")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = strings.addHabit,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // 3. Floating Voice Recording Overlay Bar — sits cleanly above bottom dock with ZERO layout shift!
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
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (showBottomBar) 74.dp else 12.dp)
                    )

                    // 4. Chrome-Style Live Tab Switch Preview Pill while swiping horizontally on the bottom bar
                    AnimatedVisibility(
                        visible = swipePreviewTab != null && showBottomBar,
                        enter = fadeIn(tween(100)),
                        exit = fadeOut(tween(120)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 90.dp)
                    ) {
                        swipePreviewTab?.let { target ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = target.selectedIcon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = target.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // 5. Subtle Bottom Handle when bottom bar is auto-hidden (tap or swipe up to summon immediately)
                    if (!showBottomBar) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(0.45f)
                                .height(36.dp)
                                .clickable { barsVisible = true }
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures { _, dragAmount ->
                                        if (dragAmount < -6f) {
                                            barsVisible = true
                                        }
                                    }
                                }
                                .testTag("bottom_bar_summon_handle"),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 6.dp)
                                    .width(48.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f))
                            )
                        }
                    }

                    // 6. Floating Auto-Hiding Bottom Navigation Capsule with Neon Sliding Indicator & Chrome-Style Swipe
                    AnimatedVisibility(
                        visible = showBottomBar,
                        enter = slideInVertically(animationSpec = tween(200)) { it } + fadeIn(tween(160)),
                        exit = slideOutVertically(animationSpec = tween(180)) { it } + fadeOut(tween(140)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        val primaryColor = MaterialTheme.colorScheme.primary
                        val outlineVarColor = MaterialTheme.colorScheme.outlineVariant
                        val navBorderBrush = remember(primaryColor, outlineVarColor) {
                            Brush.horizontalGradient(
                                colors = listOf(
                                    primaryColor.copy(alpha = 0.45f),
                                    outlineVarColor.copy(alpha = 0.75f),
                                    Color(0xFF10F5A0).copy(alpha = 0.40f)
                                )
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            tonalElevation = 0.dp,
                            shadowElevation = 8.dp,
                            border = BorderStroke(
                                width = 1.dp,
                                brush = navBorderBrush
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { translationX = bottomSwipeDragPx * 0.22f }
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { bottomSwipeDragPx = 0f },
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            bottomSwipeDragPx = (bottomSwipeDragPx + dragAmount)
                                                .coerceIn(-swipeThresholdPx * 2.2f, swipeThresholdPx * 2.2f)
                                        },
                                        onDragCancel = { bottomSwipeDragPx = 0f },
                                        onDragEnd = {
                                            val drag = bottomSwipeDragPx
                                            bottomSwipeDragPx = 0f
                                            if (abs(drag) >= swipeThresholdPx) {
                                                val step = if (currentDirState == LayoutDirection.Rtl) {
                                                    if (drag > 0f) 1 else -1
                                                } else {
                                                    if (drag < 0f) 1 else -1
                                                }
                                                val targetIdx = (currentTabIndexState + step)
                                                    .coerceIn(0, currentTabsState.lastIndex)
                                                if (targetIdx != currentTabIndexState) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    currentNavigateToTab(currentTabsState[targetIdx].route)
                                                }
                                            }
                                        }
                                    )
                                }
                                .testTag("chrome_swipe_bottom_bar")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Subtle luminous horizontal swipe handle at top center
                                Box(
                                    modifier = Modifier
                                        .padding(top = 5.dp, bottom = 1.dp)
                                        .width(30.dp)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.32f))
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
                                        .padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    tabs.forEachIndexed { idx, tab ->
                                        val selected = currentRoute == tab.route ||
                                            (currentRoute == AdatyRoutes.WEEK && tab.route == AdatyRoutes.MONTH) ||
                                            (currentRoute == AdatyRoutes.STATS && tab.route == AdatyRoutes.DAY)

                                        val pillScale by animateFloatAsState(
                                            targetValue = if (selected) 1f else 0.88f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            ),
                                            label = "nav_pill_scale_${tab.route}"
                                        )
                                        val pillBg by animateColorAsState(
                                            targetValue = if (selected) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                            } else {
                                                Color.Transparent
                                            },
                                            animationSpec = tween(160),
                                            label = "nav_pill_bg_${tab.route}"
                                        )
                                        val iconTint by animateColorAsState(
                                            targetValue = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            animationSpec = tween(160),
                                            label = "nav_icon_tint_${tab.route}"
                                        )

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(56.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable { navigateToTab(tab.route) }
                                                .testTag(tab.testTag),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .graphicsLayer {
                                                        scaleX = pillScale
                                                        scaleY = pillScale
                                                    }
                                                    .width(48.dp)
                                                    .height(30.dp)
                                                    .clip(RoundedCornerShape(15.dp))
                                                    .background(pillBg)
                                                    .then(
                                                        if (selected) {
                                                            Modifier.border(
                                                                width = 0.85.dp,
                                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                                                shape = RoundedCornerShape(15.dp)
                                                            )
                                                        } else {
                                                            Modifier
                                                        }
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                    tint = iconTint,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Medium
                                                },
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        // Center Hold-to-Record Mic button in the bottom bar on the exact same icon & label level
                                        if (idx == 1 && (visibility.showBottomMicButton || recordingState.isRecording)) {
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
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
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
