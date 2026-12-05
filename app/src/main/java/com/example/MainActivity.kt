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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.Stable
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
import androidx.navigation.NavHostController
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
import com.example.ui.ChromeConfig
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

@Stable
private class ChromeBarsState {
    var barsVisible by mutableStateOf(true)
}

@Stable
private class AdatyModalState {
    var showHabitEditor by mutableStateOf(false)
    var editingHabit by mutableStateOf<HabitEntity?>(null)
    var preselectedSlotId by mutableStateOf<Long?>(null)
    var showGuideManually by mutableStateOf(false)
    var onboardingDismissedThisSession by mutableStateOf(false)
    var openAddAlarmFromWidget by mutableStateOf(false)
}

@Composable
fun AdatyAppRoot(
    viewModel: AdatyViewModel,
    clockViewModel: ClockViewModel = viewModel(),
    pendingDeepLink: PendingDeepLink? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val themeMode by viewModel.themeModeFlow.collectAsStateWithLifecycle()
    val strings = GermanStrings
    val direction = LayoutDirection.Ltr

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val barsState = remember { ChromeBarsState() }
    val modalState = remember { AdatyModalState() }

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
            modalState.openAddAlarmFromWidget = true
        }
        navController.navigate(route) {
            launchSingleTop = true
        }
        if (link.openAddHabit) {
            modalState.editingHabit = null
            modalState.preselectedSlotId = viewModel.chromeConfigFlow.value.slots.firstOrNull()?.id
            modalState.showHabitEditor = true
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

    val barsScrollConnection = remember(barsState) {
        var scrollAcc = 0f
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (VoiceRecordingService.state.value.isRecording) {
                    if (!barsState.barsVisible) barsState.barsVisible = true
                    scrollAcc = 0f
                    return Offset.Zero
                }
                val dy = available.y
                if (dy < -1f) {
                    if (scrollAcc > 0f) scrollAcc = 0f
                    scrollAcc += dy
                    if (scrollAcc < -32f && barsState.barsVisible) {
                        barsState.barsVisible = false
                        scrollAcc = 0f
                    }
                } else if (dy > 1f) {
                    if (scrollAcc < 0f) scrollAcc = 0f
                    scrollAcc += dy
                    if (scrollAcc > 14f && !barsState.barsVisible) {
                        barsState.barsVisible = true
                        scrollAcc = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }

    val baseDensity = LocalDensity.current

    CompositionLocalProvider(
        LocalDensity provides baseDensity,
        LocalAppStrings provides strings,
        LocalLayoutDirection provides direction
    ) {
        AdatyTheme(themeMode = themeMode) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    AdatySnackbarHost(
                        snackbarHostState = snackbarHostState,
                        barsState = barsState,
                        baseDensity = baseDensity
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
                    AdatyNavHostContent(
                        navController = navController,
                        viewModel = viewModel,
                        clockViewModel = clockViewModel,
                        snackbarHostState = snackbarHostState,
                        modalState = modalState,
                        baseDensity = baseDensity
                    )

                    AdatyFloatingChromeOverlay(
                        navController = navController,
                        viewModel = viewModel,
                        barsState = barsState,
                        modalState = modalState,
                        snackbarHostState = snackbarHostState,
                        baseDensity = baseDensity,
                        direction = direction
                    )
                }
            }

            AdatyModalOverlays(
                viewModel = viewModel,
                modalState = modalState
            )
        }
    }
}

@Composable
private fun AdatySnackbarHost(
    snackbarHostState: SnackbarHostState,
    barsState: ChromeBarsState,
    baseDensity: Density
) {
    val recordingState by VoiceRecordingService.state.collectAsStateWithLifecycle()
    val showBottomBar = barsState.barsVisible || recordingState.isRecording
    val barLiftPx = with(baseDensity) { -68.dp.toPx() }
    val snackTranslationYState = animateFloatAsState(
        targetValue = if (showBottomBar) barLiftPx else 0f,
        animationSpec = tween(160),
        label = "snack_bottom_translate"
    )
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .padding(bottom = 20.dp)
            .graphicsLayer { translationY = snackTranslationYState.value }
    )
}

@Composable
private fun AdatyNavHostContent(
    navController: NavHostController,
    viewModel: AdatyViewModel,
    clockViewModel: ClockViewModel,
    snackbarHostState: SnackbarHostState,
    modalState: AdatyModalState,
    baseDensity: Density
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()

    val handleExportZip: (ExportScope) -> Unit = remember(viewModel, context, strings, snackbarHostState, coroutineScope) {
        { scope ->
            viewModel.exportZip(
                scope = scope,
                monthKey = viewModel.uiState.value.selectedMonth,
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
    }

    val handleCopyForAi: (ExportScope) -> Unit = remember(viewModel, context, strings, snackbarHostState, coroutineScope) {
        { scope ->
            viewModel.buildCopyForAi(
                scope = scope,
                monthKey = viewModel.uiState.value.selectedMonth,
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
    }

    val onOpenDay: (DateKey) -> Unit = remember(viewModel, navController) {
        { dateKey ->
            viewModel.selectDate(dateKey)
            navController.navigate(AdatyRoutes.DAY) { launchSingleTop = true }
        }
    }
    val onOpenWeek: (String) -> Unit = remember(viewModel, navController) {
        { weekKey ->
            viewModel.selectWeek(weekKey)
            navController.navigate(AdatyRoutes.WEEK) { launchSingleTop = true }
        }
    }
    val onOpenStats: () -> Unit = remember(navController) {
        { navController.navigate(AdatyRoutes.STATS) { launchSingleTop = true } }
    }
    val onOpenClock: () -> Unit = remember(navController) {
        { navController.navigate(AdatyRoutes.CLOCK) { launchSingleTop = true } }
    }
    val onOpenAnalytics: () -> Unit = remember(navController) {
        { navController.navigate(AdatyRoutes.ANALYTICS) { launchSingleTop = true } }
    }
    val onBack: () -> Unit = remember(navController) {
        { navController.popBackStack() }
    }
    val onOpenAddHabitForSlot: (Long?) -> Unit = remember(viewModel, modalState) {
        { slotId ->
            modalState.editingHabit = null
            modalState.preselectedSlotId = slotId ?: viewModel.chromeConfigFlow.value.slots.firstOrNull()?.id
            modalState.showHabitEditor = true
        }
    }
    val onOpenAddHabitDefault: () -> Unit = remember(onOpenAddHabitForSlot) {
        { onOpenAddHabitForSlot(null) }
    }
    val onEditHabit: (HabitEntity) -> Unit = remember(modalState) {
        { habit ->
            modalState.editingHabit = habit
            modalState.preselectedSlotId = habit.slotId
            modalState.showHabitEditor = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = AdatyRoutes.DAY,
        modifier = Modifier.fillMaxSize(),
        enterTransition = { fadeIn(animationSpec = tween(110)) },
        exitTransition = { fadeOut(animationSpec = tween(90)) },
        popEnterTransition = { fadeIn(animationSpec = tween(110)) },
        popExitTransition = { fadeOut(animationSpec = tween(90)) }
    ) {
        composable(AdatyRoutes.MONTH) {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            MonthScreen(
                uiState = uiState,
                onShiftMonth = remember(viewModel) { { viewModel.shiftMonth(it) } },
                onSelectMonth = remember(viewModel) { { viewModel.selectMonth(it) } },
                onJumpToday = remember(viewModel) { { viewModel.jumpToToday() } },
                onOpenDay = onOpenDay,
                onOpenWeek = onOpenWeek,
                onOpenAddHabit = onOpenAddHabitDefault,
                onAddMonthGoal = remember(viewModel) {
                    { text ->
                        viewModel.addGoal(
                            scope = GoalScope.MONTH,
                            periodKey = viewModel.uiState.value.selectedMonth.toIsoString(),
                            text = text
                        )
                    }
                },
                onToggleGoal = remember(viewModel) { { viewModel.toggleGoal(it) } },
                onEditGoal = remember(viewModel) { { goal, text -> viewModel.updateGoalText(goal, text) } },
                onDeleteGoal = remember(viewModel, strings) {
                    { goal ->
                        viewModel.deleteGoalWithUndo(
                            goal = goal,
                            deletedMsg = strings.goalDeletedUndo,
                            undoLabel = strings.undo
                        )
                    }
                },
                onMoveGoal = remember(viewModel) { { list, from, to -> viewModel.moveGoal(list, from, to) } },
                onCarryOverMonthGoals = remember(viewModel) {
                    { fromMonth, toMonth -> viewModel.carryOverGoals(GoalScope.MONTH, fromMonth, toMonth) }
                },
                onAddWeekGoal = remember(viewModel) {
                    { weekKey, text ->
                        viewModel.addGoal(scope = GoalScope.WEEK, periodKey = weekKey, text = text)
                    }
                },
                onLinkGoal = remember(viewModel) { { goal, parentId -> viewModel.linkGoalToParent(goal, parentId) } },
                onCarryOverWeekGoals = remember(viewModel) {
                    { fromWeek, toWeek -> viewModel.carryOverGoals(GoalScope.WEEK, fromWeek, toWeek) }
                },
                onOpenStats = onOpenStats,
                onCopyLastMonth = remember(viewModel, strings) {
                    { targetMonth ->
                        viewModel.copyLastMonth(
                            targetMonth = targetMonth,
                            successMsg = strings.copyLastMonthSuccess,
                            nothingMsg = strings.copyLastMonthNothing
                        )
                    }
                }
            )
        }

        composable(AdatyRoutes.STATS) {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            StatsScreen(
                uiState = uiState,
                onBack = onBack,
                onShiftMonth = remember(viewModel) { { viewModel.shiftMonth(it) } },
                onOpenDay = onOpenDay,
                onRenameVoiceNote = remember(viewModel) { { note, title -> viewModel.renameVoiceNote(note, title) } },
                onDeleteVoiceNote = remember(viewModel) { { note -> viewModel.deleteVoiceNote(note) } },
                onExportZip = handleExportZip,
                onCopyForAi = handleCopyForAi
            )
        }

        composable(AdatyRoutes.WEEK) {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            WeekScreen(
                uiState = uiState,
                onBack = onBack,
                onSelectWeek = remember(viewModel) { { viewModel.selectWeek(it) } },
                onOpenDay = onOpenDay,
                onAddWeekGoal = remember(viewModel) {
                    { text ->
                        viewModel.addGoal(
                            scope = GoalScope.WEEK,
                            periodKey = viewModel.uiState.value.selectedWeekKey,
                            text = text
                        )
                    }
                },
                onToggleGoal = remember(viewModel) { { viewModel.toggleGoal(it) } },
                onEditGoal = remember(viewModel) { { goal, text -> viewModel.updateGoalText(goal, text) } },
                onDeleteGoal = remember(viewModel, strings) {
                    { goal ->
                        viewModel.deleteGoalWithUndo(
                            goal = goal,
                            deletedMsg = strings.goalDeletedUndo,
                            undoLabel = strings.undo
                        )
                    }
                },
                onMoveGoal = remember(viewModel) { { list, from, to -> viewModel.moveGoal(list, from, to) } },
                onLinkGoal = remember(viewModel) { { goal, parentId -> viewModel.linkGoalToParent(goal, parentId) } },
                onCarryOverWeekGoals = remember(viewModel) {
                    { fromWeek, toWeek -> viewModel.carryOverGoals(GoalScope.WEEK, fromWeek, toWeek) }
                }
            )
        }

        composable(AdatyRoutes.DAY) {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            DayScreen(
                uiState = uiState,
                onShiftDate = remember(viewModel) { { viewModel.shiftDate(it) } },
                onJumpToday = remember(viewModel) { { viewModel.jumpToToday() } },
                onToggleCheckHabit = remember(viewModel, strings) {
                    { dateIso, habit ->
                        viewModel.toggleCheckHabit(
                            dateIso = dateIso,
                            habit = habit,
                            checkedMsg = strings.habitCheckedUndo,
                            uncheckedMsg = strings.habitUncheckedUndo,
                            undoLabel = strings.undo
                        )
                    }
                },
                onSetNumberHabit = remember(viewModel) {
                    { dateIso, habit, value -> viewModel.setNumberHabitValue(dateIso, habit, value) }
                },
                onUpdatePresets = remember(viewModel) {
                    { habit, csv -> viewModel.updateHabitPresets(habit, csv) }
                },
                onOpenAddHabitForDay = onOpenAddHabitForSlot,
                onEditHabit = onEditHabit,
                onSaveNote = remember(viewModel) { { dateIso, text -> viewModel.saveDayNote(dateIso, text) } },
                onRenameVoiceNote = remember(viewModel) { { note, title -> viewModel.renameVoiceNote(note, title) } },
                onDeleteVoiceNote = remember(viewModel) { { note -> viewModel.deleteVoiceNote(note) } },
                onAddGoal = remember(viewModel) {
                    { scope, periodKey, text, parentId, category, targetDate ->
                        viewModel.addGoal(
                            scope = scope,
                            periodKey = periodKey,
                            text = text,
                            parentGoalId = parentId,
                            category = category,
                            targetDate = targetDate
                        )
                    }
                },
                onToggleGoal = remember(viewModel) { { viewModel.toggleGoal(it) } },
                onUpdateGoal = remember(viewModel) { { goal -> viewModel.updateGoal(goal) } },
                onDeleteGoal = remember(viewModel, strings) {
                    { goal ->
                        viewModel.deleteGoalWithUndo(
                            goal = goal,
                            deletedMsg = strings.goalDeletedUndo,
                            undoLabel = strings.undo
                        )
                    }
                },
                onMoveGoal = remember(viewModel) { { list, from, to -> viewModel.moveGoal(list, from, to) } },
                onLinkGoal = remember(viewModel) { { goal, parentId -> viewModel.linkGoalToParent(goal, parentId) } },
                onCarryOverGoals = remember(viewModel) {
                    { scope, fromKey, toKey -> viewModel.carryOverGoals(scope, fromKey, toKey) }
                },
                onOpenWeek = onOpenWeek,
                onOpenStats = onOpenStats,
                onOpenClock = onOpenClock,
                onManualFreeze = remember(viewModel, strings) {
                    { dateIso, habitId ->
                        viewModel.applyManualFreeze(
                            dateIso = dateIso,
                            habitId = habitId,
                            successMsg = strings.streakManualFreezeApplied,
                            noFreezesMsg = strings.streakNoFreezesLeft
                        )
                    }
                },
                onCreateCameraPhotoFile = remember(viewModel) {
                    { dateIso -> viewModel.createNewDayPhotoFile(dateIso) }
                },
                onAddCameraPhoto = remember(viewModel) {
                    { dateIso, file -> viewModel.addDayPhotoFromCameraFile(dateIso, file) }
                },
                onAddGalleryPhoto = remember(viewModel) {
                    { dateIso, uri -> viewModel.addDayPhotoFromGalleryUri(dateIso, uri) }
                },
                onDeletePhoto = remember(viewModel) { { photo -> viewModel.deleteDayPhoto(photo) } }
            )
        }

        composable(AdatyRoutes.HABITS) {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            HabitsScreen(
                uiState = uiState,
                onAddHabit = onOpenAddHabitDefault,
                onEditHabit = onEditHabit,
                onArchiveHabit = remember(viewModel) { { habit, archive -> viewModel.archiveHabit(habit, archive) } },
                onDeleteHabit = remember(viewModel) { { viewModel.deleteHabit(it) } },
                onMoveHabitInSlot = remember(viewModel) {
                    { list, from, to -> viewModel.moveHabitInSlot(list, from, to) }
                }
            )
        }

        composable(AdatyRoutes.CLOCK) {
            ClockHubScreen(
                clockViewModel = clockViewModel,
                initialOpenAddAlarm = modalState.openAddAlarmFromWidget,
                onAddAlarmConsumed = remember(modalState) { { modalState.openAddAlarmFromWidget = false } }
            )
        }

        composable(AdatyRoutes.SETTINGS) {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val screenWidthDp = LocalConfiguration.current.screenWidthDp.toFloat()
            SettingsScreen(
                uiState = uiState,
                screenWidthDp = screenWidthDp,
                baseDensity = baseDensity,
                onSetLanguage = remember(viewModel) { { viewModel.setLanguage(it) } },
                onSetThemeMode = remember(viewModel) { { viewModel.setThemeMode(it) } },
                onSetDisplayScalePreset = remember(viewModel, screenWidthDp) {
                    { viewModel.setDisplayScalePreset(it, screenWidthDp) }
                },
                onSetCustomUiScale = remember(viewModel) { { ui, font -> viewModel.setCustomUiScale(ui, font) } },
                onSetCustomFontScale = remember(viewModel) { { font, ui -> viewModel.setCustomFontScale(font, ui) } },
                onResetDisplayScaleToAuto = remember(viewModel) { { viewModel.resetDisplayScaleToAuto() } },
                onUpdateVisibility = remember(viewModel) { { viewModel.updateVisibility(it) } },
                onShowAllElements = remember(viewModel) { { viewModel.showAllElements() } },
                onSetFirstDayMode = remember(viewModel) { { viewModel.setFirstDayMode(it) } },
                onSetDayGoalsPosition = remember(viewModel) { { viewModel.setDayGoalsPosition(it) } },
                onSetDefaultSleepWake = remember(viewModel) { { s, w -> viewModel.setDefaultSleepWake(s, w) } },
                onSetDifferentSleepPerDay = remember(viewModel) { { viewModel.setDifferentSleepPerDay(it) } },
                onSetSleepWakeForDay = remember(viewModel) { { d, s, w -> viewModel.setSleepWakeForDay(d, s, w) } },
                onAddSlot = remember(viewModel) { { name, mins -> viewModel.addSlot(name, mins) } },
                onUpdateSlot = remember(viewModel) { { viewModel.updateSlot(it) } },
                onMoveSlot = remember(viewModel) { { list, from, to -> viewModel.moveSlot(list, from, to) } },
                onDeleteSlot = remember(viewModel, coroutineScope, snackbarHostState, strings) {
                    { slot ->
                        viewModel.deleteSlot(slot) {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(strings.cantDeleteLastSlot)
                            }
                        }
                    }
                },
                onTestAlarm = remember(viewModel, strings) {
                    { viewModel.scheduleTestAlarm(strings.testAlarmHabitName) }
                },
                onSetFreezeMode = remember(viewModel) { { viewModel.setFreezeMode(it) } },
                onSetNightlySummary = remember(viewModel) { { enabled, mins -> viewModel.setNightlySummary(enabled, mins) } },
                onExportZip = handleExportZip,
                onCopyForAi = handleCopyForAi,
                onCreateFullBackup = remember(viewModel, strings) {
                    { uri ->
                        viewModel.createFullBackup(
                            destUri = uri,
                            successMsg = strings.backupSuccessMsg,
                            errorMsg = strings.backupErrorMsg
                        )
                    }
                },
                onRestoreFullBackup = remember(viewModel, strings) {
                    { uri ->
                        viewModel.restoreFullBackup(
                            srcUri = uri,
                            successMsg = strings.restoreSuccessMsg,
                            errorMsg = strings.backupErrorMsg
                        )
                    }
                },
                onSetClockFaceStyle = remember(viewModel) { { style -> viewModel.setClockFaceStyle(style) } },
                onOpenClock = onOpenClock,
                onOpenGuide = remember(modalState) { { modalState.showGuideManually = true } },
                onOpenAnalytics = onOpenAnalytics
            )
        }

        composable(AdatyRoutes.ANALYTICS) {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            AnalyticsArchiveScreen(
                uiState = uiState,
                onBack = onBack,
                onOpenDay = onOpenDay,
                onRenamePhoto = remember(viewModel) { { photo, title -> viewModel.renameDayPhoto(photo, title) } },
                onDeletePhoto = remember(viewModel) { { photo -> viewModel.deleteDayPhoto(photo) } },
                onRenameVoiceNote = remember(viewModel) { { note, title -> viewModel.renameVoiceNote(note, title) } },
                onDeleteVoiceNote = remember(viewModel) { { note -> viewModel.deleteVoiceNote(note) } }
            )
        }
    }
}

@Composable
private fun BoxScope.AdatyFloatingChromeOverlay(
    navController: NavHostController,
    viewModel: AdatyViewModel,
    barsState: ChromeBarsState,
    modalState: AdatyModalState,
    snackbarHostState: SnackbarHostState,
    baseDensity: Density,
    direction: LayoutDirection
) {
    val strings = LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()

    val chromeConfig by viewModel.chromeConfigFlow.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AdatyRoutes.DAY

    LaunchedEffect(currentRoute) {
        barsState.barsVisible = true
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

    val visibility = chromeConfig.settings.visibility
    val isHomeScreen = currentRoute == AdatyRoutes.DAY
    val showSmartTopTimeline = visibility.showTopTimelineBar && isHomeScreen

    val activeTabIndex = remember(currentRoute, tabs) {
        val resolvedRoute = when (currentRoute) {
            AdatyRoutes.WEEK -> AdatyRoutes.MONTH
            AdatyRoutes.STATS -> AdatyRoutes.DAY
            AdatyRoutes.ANALYTICS -> AdatyRoutes.SETTINGS
            else -> currentRoute
        }
        tabs.indexOfFirst { it.route == resolvedRoute }.coerceAtLeast(0)
    }

    val navigateToTab: (String) -> Unit = remember(navController, barsState) {
        { targetRoute ->
            val curr = navController.currentBackStackEntry?.destination?.route
            if (curr != targetRoute) {
                barsState.barsVisible = true
                navController.navigate(targetRoute) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    val onOpenClockFromTopBar: () -> Unit = remember(navigateToTab) {
        { navigateToTab(AdatyRoutes.CLOCK) }
    }

    // 1. Floating Smart-Notification Top Day Timeline Pill (Home screen ONLY, kept alive for 0-recompose scroll)
    if (showSmartTopTimeline) {
        FloatingTopTimelineHost(
            chromeConfig = chromeConfig,
            barsState = barsState,
            onOpenClock = onOpenClockFromTopBar,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    // 2. Floating Add Habit FAB (rides smoothly above the auto-hiding bottom bar)
    if (
        visibility.showFloatingAddButton &&
        (currentRoute == AdatyRoutes.MONTH || currentRoute == AdatyRoutes.DAY)
    ) {
        FloatingFabHost(
            barsState = barsState,
            modalState = modalState,
            firstSlotId = chromeConfig.slots.firstOrNull()?.id,
            baseDensity = baseDensity,
            addHabitContentDescription = strings.addHabit,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }

    // 3. Bottom Navigation Capsule + Voice Recording Overlay + Summon Handle
    FloatingBottomBarSection(
        barsState = barsState,
        tabs = tabs,
        currentRoute = currentRoute,
        activeTabIndex = activeTabIndex,
        showBottomMicButton = visibility.showBottomMicButton,
        baseDensity = baseDensity,
        direction = direction,
        coroutineScope = coroutineScope,
        snackbarHostState = snackbarHostState,
        navigateToTab = navigateToTab
    )
}

@Composable
private fun FloatingTopTimelineHost(
    chromeConfig: ChromeConfig,
    barsState: ChromeBarsState,
    onOpenClock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val barsVisible = barsState.barsVisible
    val topBarVisState = animateFloatAsState(
        targetValue = if (barsVisible) 1f else 0f,
        animationSpec = tween(170),
        label = "top_timeline_vis"
    )
    Box(
        modifier = modifier.graphicsLayer {
            val p = topBarVisState.value
            alpha = p
            translationY = -(1f - p) * (size.height + 24f)
        }
    ) {
        PinnedDayTimelineBar(
            settings = chromeConfig.settings,
            slots = chromeConfig.slots,
            onOpenClock = onOpenClock,
            interactive = barsVisible
        )
    }
}

@Composable
private fun FloatingFabHost(
    barsState: ChromeBarsState,
    modalState: AdatyModalState,
    firstSlotId: Long?,
    baseDensity: Density,
    addHabitContentDescription: String,
    modifier: Modifier = Modifier
) {
    val recordingState by VoiceRecordingService.state.collectAsStateWithLifecycle()
    if (recordingState.isRecording) return

    val barLiftPx = with(baseDensity) { -68.dp.toPx() }
    val fabTranslationYState = animateFloatAsState(
        targetValue = if (barsState.barsVisible) barLiftPx else 0f,
        animationSpec = tween(160),
        label = "fab_bottom_translate"
    )

    FloatingActionButton(
        onClick = {
            modalState.editingHabit = null
            modalState.preselectedSlotId = firstSlotId
            modalState.showHabitEditor = true
        },
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(
            defaultElevation = 2.dp,
            pressedElevation = 4.dp
        ),
        modifier = modifier
            .padding(end = 16.dp, bottom = 20.dp)
            .graphicsLayer { translationY = fabTranslationYState.value }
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
            contentDescription = addHabitContentDescription,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun BoxScope.FloatingBottomBarSection(
    barsState: ChromeBarsState,
    tabs: List<BottomTab>,
    currentRoute: String,
    activeTabIndex: Int,
    showBottomMicButton: Boolean,
    baseDensity: Density,
    direction: LayoutDirection,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    snackbarHostState: SnackbarHostState,
    navigateToTab: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val recordingState by VoiceRecordingService.state.collectAsStateWithLifecycle()

    LaunchedEffect(recordingState.isRecording) {
        if (recordingState.isRecording) {
            barsState.barsVisible = true
        }
    }

    var micDragX by remember { mutableFloatStateOf(0f) }
    var micDragY by remember { mutableFloatStateOf(0f) }
    var bottomSwipeDragPx by remember { mutableFloatStateOf(0f) }

    val showBottomBar = barsState.barsVisible || recordingState.isRecording
    val voiceLiftPx = with(baseDensity) { -62.dp.toPx() }
    val swipeThresholdPx = with(baseDensity) { 46.dp.toPx() }

    val bottomBarVisState = animateFloatAsState(
        targetValue = if (showBottomBar) 1f else 0f,
        animationSpec = tween(160),
        label = "bottom_bar_vis"
    )

    val currentTabIndexState by rememberUpdatedState(activeTabIndex)
    val currentTabsState by rememberUpdatedState(tabs)
    val currentDirState by rememberUpdatedState(direction)
    val currentNavigateToTab by rememberUpdatedState(navigateToTab)
    val currentShowBottomBar by rememberUpdatedState(showBottomBar)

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

    // Floating Voice Recording Overlay Bar — GPU translationY avoids layout/measure pass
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
            .padding(bottom = 12.dp)
            .graphicsLayer { translationY = if (showBottomBar) voiceLiftPx else 0f }
    )

    // Chrome-Style Live Tab Switch Preview Pill while swiping horizontally on the bottom bar
    AnimatedVisibility(
        visible = swipePreviewTab != null && showBottomBar,
        enter = fadeIn(tween(90)),
        exit = fadeOut(tween(100)),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 90.dp)
    ) {
        swipePreviewTab?.let { target ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 2.dp,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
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

    // Subtle Bottom Handle when bottom bar is auto-hidden
    if (!showBottomBar) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.45f)
                .height(36.dp)
                .clickable { barsState.barsVisible = true }
                .pointerInput(barsState) {
                    detectVerticalDragGestures { _, dragAmount ->
                        if (dragAmount < -6f) {
                            barsState.barsVisible = true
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

    // Floating Auto-Hiding Bottom Navigation Capsule (kept alive in memory, GPU-only slide/fade)
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .graphicsLayer {
                val p = bottomBarVisState.value
                alpha = p
                translationY = (1f - p) * (size.height + 40f)
            }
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
            tonalElevation = 1.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(
                width = 1.dp,
                brush = navBorderBrush
            ),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = bottomSwipeDragPx * 0.22f }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            if (currentShowBottomBar) bottomSwipeDragPx = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (!currentShowBottomBar) return@detectHorizontalDragGestures
                            change.consume()
                            bottomSwipeDragPx = (bottomSwipeDragPx + dragAmount)
                                .coerceIn(-swipeThresholdPx * 2.2f, swipeThresholdPx * 2.2f)
                        },
                        onDragCancel = { bottomSwipeDragPx = 0f },
                        onDragEnd = {
                            if (!currentShowBottomBar) {
                                bottomSwipeDragPx = 0f
                                return@detectHorizontalDragGestures
                            }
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

                        val pillBg = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        } else {
                            Color.Transparent
                        }
                        val iconTint = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(enabled = showBottomBar) { navigateToTab(tab.route) }
                                .testTag(tab.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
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
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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

                        if (idx == 1 && (showBottomMicButton || recordingState.isRecording)) {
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
                                interactive = showBottomBar,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdatyModalOverlays(
    viewModel: AdatyViewModel,
    modalState: AdatyModalState
) {
    val chromeConfig by viewModel.chromeConfigFlow.collectAsStateWithLifecycle()

    if (modalState.showHabitEditor && chromeConfig.slots.isNotEmpty()) {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val habitForEdit = modalState.editingHabit
        val slotsOrdered = remember(chromeConfig.slots, habitForEdit, modalState.preselectedSlotId) {
            if (habitForEdit == null && modalState.preselectedSlotId != null) {
                val chosen = chromeConfig.slots.firstOrNull { it.id == modalState.preselectedSlotId }
                if (chosen != null) listOf(chosen) + chromeConfig.slots.filter { it.id != chosen.id }
                else chromeConfig.slots
            } else {
                chromeConfig.slots
            }
        }
        HabitEditorSheet(
            existingHabit = habitForEdit,
            existingReminder = habitForEdit?.let { uiState.remindersByHabitId[it.id] },
            slots = slotsOrdered,
            referenceDate = uiState.selectedDate,
            onDismiss = {
                modalState.showHabitEditor = false
                modalState.editingHabit = null
            },
            onSave = { habit, reminderDraft ->
                viewModel.saveHabit(habit, reminderDraft)
            }
        )
    }

    val showOnboarding = modalState.showGuideManually ||
        (!modalState.onboardingDismissedThisSession &&
            chromeConfig.slots.isNotEmpty() &&
            !chromeConfig.settings.onboardingCompleted)
    if (showOnboarding) {
        OnboardingGuideDialog(
            onFinish = {
                modalState.showGuideManually = false
                modalState.onboardingDismissedThisSession = true
                viewModel.setOnboardingCompleted(true)
            }
        )
    }
}

