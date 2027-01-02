package com.example

import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.ActionMode
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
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
import com.example.ui.clock.ClockHubScreen
import com.example.ui.components.AdatyArtOrbButton
import com.example.ui.components.HabitEditorSheet
import com.example.ui.components.OnboardingGuideDialog
import com.example.ui.components.PinnedDayTimelineBar
import com.example.ui.components.QuickCameraDialog
import com.example.ui.components.RemoteAlarmBannerHost
import com.example.ui.components.TelegramMicButton
import com.example.ui.components.VoiceRecordingOverlayBar
import com.example.ui.screens.AnalyticsArchiveScreen
import com.example.ui.screens.CalendarHubScreen
import com.example.ui.screens.CalendarViewMode
import com.example.ui.screens.DayScreen
import com.example.ui.screens.DocumentsScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.PdfLibraryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.WeekScreen
import com.example.ui.theme.AdatyTheme
import com.example.util.DateKey
import com.example.util.MonthKey
import com.example.util.formatTimeMinutes
import com.example.voice.VoiceRecordingService
import com.example.widget.WidgetDeepLink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

object AdatyRoutes {
    const val MONTH = "month"
    const val WEEK = "week"
    const val DAY = "day"
    const val DAY_HUB = "day_hub"
    const val HABITS = "habits"
    const val CLOCK = "clock"
    const val SETTINGS = "settings"
    const val STATS = "stats"
    const val ANALYTICS = "analytics"
    const val GOALS = "goals"
    const val DOCUMENTS = "documents"
    const val PDF_LIBRARY = "pdf_library"
}

data class PendingDeepLink(
    val target: String,
    val dateIso: String? = null,
    val weekKey: String? = null,
    val monthIso: String? = null,
    val goalScope: String? = null,
    val openAddHabit: Boolean = false,
    val openAddAlarm: Boolean = false,
    val pdfId: Long? = null,
    val id: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    private val deepLinkFlow = MutableStateFlow<PendingDeepLink?>(null)
    private var activeFloatingActionMode: ActionMode? = null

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
            },
            navigationBarStyle = if (darkStart) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            }
        )
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkStart
            isAppearanceLightNavigationBars = !darkStart
            show(WindowInsetsCompat.Type.systemBars())
        }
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
        finishActiveFloatingActionMode()
        super.onNewIntent(intent)
        setIntent(intent)
        parseIntentDeepLink(intent)
    }

    override fun onActionModeStarted(mode: ActionMode?) {
        if (mode?.type == ActionMode.TYPE_FLOATING) {
            val previous = activeFloatingActionMode
            activeFloatingActionMode = mode
            if (previous != null && previous !== mode) {
                runCatching { previous.finish() }
            }
        }
        super.onActionModeStarted(mode)
    }

    override fun onActionModeFinished(mode: ActionMode?) {
        if (mode != null && activeFloatingActionMode === mode) {
            activeFloatingActionMode = null
        }
        super.onActionModeFinished(mode)
    }

    override fun onPause() {
        finishActiveFloatingActionMode()
        super.onPause()
    }

    override fun onStop() {
        finishActiveFloatingActionMode()
        super.onStop()
    }

    override fun onDestroy() {
        finishActiveFloatingActionMode()
        super.onDestroy()
    }

    private fun finishActiveFloatingActionMode() {
        val mode = activeFloatingActionMode ?: return
        activeFloatingActionMode = null
        runCatching { mode.finish() }
    }

    private fun parseIntentDeepLink(intent: Intent?) {
        val target = intent?.getStringExtra(WidgetDeepLink.EXTRA_NAV_TARGET) ?: return
        deepLinkFlow.value = PendingDeepLink(
            target = target,
            dateIso = intent.getStringExtra(WidgetDeepLink.EXTRA_NAV_DATE),
            weekKey = intent.getStringExtra(WidgetDeepLink.EXTRA_NAV_WEEK),
            monthIso = intent.getStringExtra(WidgetDeepLink.EXTRA_NAV_MONTH),
            goalScope = intent.getStringExtra(WidgetDeepLink.EXTRA_NAV_GOAL_SCOPE),
            openAddHabit = intent.getBooleanExtra(WidgetDeepLink.EXTRA_OPEN_ADD_HABIT, false),
            openAddAlarm = intent.getBooleanExtra(WidgetDeepLink.EXTRA_OPEN_ADD_ALARM, false),
            pdfId = intent.getLongExtra(WidgetDeepLink.EXTRA_NAV_PDF_ID, 0L).takeIf { it > 0L }
        )
    }
}

private class SafeTextToolbar(
    private val delegate: TextToolbar
) : TextToolbar {
    override val status: TextToolbarStatus
        get() = delegate.status

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        if (delegate.status == TextToolbarStatus.Shown) {
            runCatching { delegate.hide() }
        }
        runCatching {
            delegate.showMenu(
                rect = rect,
                onCopyRequested = onCopyRequested,
                onPasteRequested = onPasteRequested,
                onCutRequested = onCutRequested,
                onSelectAllRequested = onSelectAllRequested
            )
        }
    }

    override fun hide() {
        if (delegate.status == TextToolbarStatus.Shown) {
            runCatching { delegate.hide() }
        }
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
private class AdatyModalState {
    var showHabitEditor by mutableStateOf(false)
    var editingHabit by mutableStateOf<HabitEntity?>(null)
    var preselectedSlotId by mutableStateOf<Long?>(null)
    var preselectedHabitDate by mutableStateOf<DateKey?>(null)
    var preselectedStartMinutes by mutableStateOf<Int?>(null)
    var showGuideManually by mutableStateOf(false)
    var onboardingDismissedThisSession by mutableStateOf(false)
    var openAddAlarmFromWidget by mutableStateOf(false)
    var showQuickCamera by mutableStateOf(false)
    var calendarViewMode by mutableStateOf(CalendarViewMode.WEEK)
    var calendarAnchorDate by mutableStateOf(DateKey.today())
    var pendingGoalScope by mutableStateOf<GoalScope?>(null)
    var pendingOpenDocId by mutableStateOf<Long?>(null)
    var pendingOpenPdfId by mutableStateOf<Long?>(null)
}

@Composable
fun AdatyAppRoot(
    viewModel: AdatyViewModel,
    pendingDeepLink: PendingDeepLink? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val themeMode by viewModel.themeModeFlow.collectAsStateWithLifecycle()
    val fontStyle by viewModel.fontStyleFlow.collectAsStateWithLifecycle()
    val strings = GermanStrings
    val direction = LayoutDirection.Ltr

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val modalState = remember { AdatyModalState() }
    val coroutineScope = rememberCoroutineScope()

    val chromeConfig by viewModel.chromeConfigFlow.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AdatyRoutes.DAY
    val visibility = chromeConfig.settings.visibility

    val focusManager = LocalFocusManager.current
    val rawTextToolbar = LocalTextToolbar.current
    val safeTextToolbar = remember(rawTextToolbar) { SafeTextToolbar(rawTextToolbar) }
    var lastRoute by remember { mutableStateOf(currentRoute) }
    LaunchedEffect(currentRoute) {
        if (currentRoute != lastRoute) {
            lastRoute = currentRoute
            safeTextToolbar.hide()
            focusManager.clearFocus(force = true)
        }
    }

    // Handle deep links from Home-Screen Widgets
    LaunchedEffect(pendingDeepLink?.id) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        link.monthIso?.let { raw -> MonthKey.parseOrNull(raw)?.let(viewModel::selectMonth) }
        link.dateIso?.let { raw -> DateKey.parseOrNull(raw)?.let(viewModel::selectDate) }
        link.weekKey?.let { viewModel.selectWeek(it) }

        val route = when (link.target) {
            WidgetDeepLink.TARGET_DAY -> AdatyRoutes.DAY
            WidgetDeepLink.TARGET_WEEK -> AdatyRoutes.WEEK
            WidgetDeepLink.TARGET_CLOCK -> AdatyRoutes.CLOCK
            WidgetDeepLink.TARGET_GOALS -> AdatyRoutes.GOALS
            WidgetDeepLink.TARGET_PDF -> AdatyRoutes.PDF_LIBRARY
            else -> AdatyRoutes.MONTH
        }
        if (link.target == WidgetDeepLink.TARGET_PDF) {
            modalState.pendingOpenPdfId = link.pdfId
        }
        if (link.target == WidgetDeepLink.TARGET_GOALS) {
            modalState.pendingGoalScope = link.goalScope?.let { raw ->
                GoalScope.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            }
        }
        if (link.openAddAlarm) {
            modalState.openAddAlarmFromWidget = true
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
                inclusive = false
            }
            launchSingleTop = true
            restoreState = route != AdatyRoutes.DAY
        }
        if (link.openAddHabit) {
            modalState.editingHabit = null
            modalState.preselectedSlotId = viewModel.chromeConfigFlow.value.slots.firstOrNull()?.id
            modalState.preselectedHabitDate = null
            modalState.preselectedStartMinutes = null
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

    val navigateToTab: (String) -> Unit = remember(navController) {
        { targetRoute ->
            val curr = navController.currentBackStackEntry?.destination?.route
            if (curr != targetRoute) {
                val startId = navController.graph.findStartDestination().id
                val shouldSaveCurrent = curr == AdatyRoutes.MONTH ||
                    curr == AdatyRoutes.HABITS ||
                    curr == AdatyRoutes.CLOCK ||
                    curr == AdatyRoutes.SETTINGS
                if (targetRoute == AdatyRoutes.DAY) {
                    navController.navigate(AdatyRoutes.DAY) {
                        popUpTo(startId) {
                            saveState = shouldSaveCurrent
                            inclusive = false
                        }
                        launchSingleTop = true
                        restoreState = false
                    }
                } else {
                    navController.navigate(targetRoute) {
                        popUpTo(startId) {
                            saveState = shouldSaveCurrent
                            inclusive = false
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        }
    }

    val onOpenClockFromTopBar: () -> Unit = remember(navigateToTab) {
        { navigateToTab(AdatyRoutes.CLOCK) }
    }
    val onOpenSettingsFromTopBar: () -> Unit = remember(navigateToTab) {
        { navigateToTab(AdatyRoutes.SETTINGS) }
    }

    val baseDensity = LocalDensity.current
    val showTopTimeline = visibility.showTopTimelineBar && currentRoute == AdatyRoutes.DAY
    val showFab = visibility.showFloatingAddButton &&
        (currentRoute == AdatyRoutes.MONTH || currentRoute == AdatyRoutes.DAY)

    CompositionLocalProvider(
        LocalDensity provides baseDensity,
        LocalAppStrings provides strings,
        LocalLayoutDirection provides direction,
        LocalTextToolbar provides safeTextToolbar
    ) {
        AdatyTheme(themeMode = themeMode, fontStyle = fontStyle) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    if (showTopTimeline) {
                        val timelineConfig by viewModel.timelineConfigFlow.collectAsStateWithLifecycle()
                        val dayUiState by viewModel.dayUiStateFlow.collectAsStateWithLifecycle()
                        PinnedDayTimelineBar(
                            config = timelineConfig,
                            selectedDate = dayUiState.selectedDate,
                            onShiftDate = remember(viewModel) { { viewModel.shiftDate(it) } },
                            onSelectDate = remember(viewModel) { { viewModel.selectDate(it) } },
                            onJumpToday = remember(viewModel) { { viewModel.jumpToToday() } },
                            onOpenClock = onOpenClockFromTopBar,
                            onOpenSettings = onOpenSettingsFromTopBar
                        )
                    } else if (currentRoute == AdatyRoutes.DAY) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onOpenSettingsFromTopBar,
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
                },
                bottomBar = {
                    val isStandaloneFullPage = currentRoute == AdatyRoutes.DOCUMENTS ||
                        currentRoute == AdatyRoutes.GOALS ||
                        currentRoute == AdatyRoutes.ANALYTICS ||
                        currentRoute == AdatyRoutes.STATS
                    if (!isStandaloneFullPage) {
                        val onOpenQuickCamera = remember(modalState) {
                            { modalState.showQuickCamera = true }
                        }
                        AdatyBottomBarContainer(
                            currentRoute = currentRoute,
                            showBottomMicButton = visibility.showBottomMicButton,
                            baseDensity = baseDensity,
                            coroutineScope = coroutineScope,
                            snackbarHostState = snackbarHostState,
                            navigateToTab = navigateToTab,
                            onOpenQuickCamera = onOpenQuickCamera
                        )
                    }
                },
                floatingActionButton = {
                    if (showFab) {
                        AdatyAddHabitFab(
                            modalState = modalState,
                            firstSlotId = chromeConfig.slots.firstOrNull()?.id,
                            addHabitContentDescription = strings.addHabit
                        )
                    }
                },
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState)
                }
            ) { innerPadding ->
                val handlesOwnStatusBar = currentRoute == AdatyRoutes.DAY ||
                    currentRoute == AdatyRoutes.STATS ||
                    currentRoute == AdatyRoutes.ANALYTICS ||
                    currentRoute == AdatyRoutes.GOALS ||
                    currentRoute == AdatyRoutes.DOCUMENTS
                val statusBarBg = if (currentRoute == AdatyRoutes.MONTH) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.background
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .then(
                            if (handlesOwnStatusBar) Modifier
                            else Modifier
                                .background(statusBarBg)
                                .windowInsetsPadding(WindowInsets.statusBars)
                        )
                ) {
                    RemoteAlarmBannerHost(
                        deviceId = chromeConfig.settings.deviceId,
                        enabled = chromeConfig.settings.cloudRemoteAlarmEnabled
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        AdatyNavHostContent(
                            navController = navController,
                            viewModel = viewModel,
                            snackbarHostState = snackbarHostState,
                            modalState = modalState,
                            baseDensity = baseDensity,
                            navigateToTab = navigateToTab
                        )
                    }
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
private fun AdatyNavHostContent(
    navController: NavHostController,
    viewModel: AdatyViewModel,
    snackbarHostState: SnackbarHostState,
    modalState: AdatyModalState,
    baseDensity: Density,
    navigateToTab: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()

    val handleExportZip: (ExportScope) -> Unit = remember(viewModel, context, strings, snackbarHostState, coroutineScope) {
        { scope ->
            viewModel.exportZip(
                scope = scope,
                monthKey = viewModel.currentSelectedMonth(),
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
                monthKey = viewModel.currentSelectedMonth(),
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

    val handleExportZipRange: (DateKey, DateKey, Boolean, () -> Unit) -> Unit = remember(viewModel, context, strings, snackbarHostState, coroutineScope) {
        { startDate, endDate, isAllTime, onDone ->
            viewModel.exportZipForRange(
                startDate = startDate,
                endDate = endDate,
                isAllTime = isAllTime,
                onReady = { zipFile ->
                    onDone()
                    ExportBackupManager.launchShareZip(context, zipFile, strings.exportZipButton)
                },
                onError = {
                    onDone()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(strings.exportErrorMsg)
                    }
                }
            )
        }
    }

    val handleCopyForAiRange: (DateKey, DateKey, Boolean, () -> Unit) -> Unit = remember(viewModel, context, strings, snackbarHostState, coroutineScope) {
        { startDate, endDate, isAllTime, onDone ->
            viewModel.buildCopyForAiForRange(
                startDate = startDate,
                endDate = endDate,
                isAllTime = isAllTime,
                onReady = { text ->
                    onDone()
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Adaty AI Report", text))
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(strings.copyForAiSuccess)
                    }
                },
                onError = {
                    onDone()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(strings.exportErrorMsg)
                    }
                }
            )
        }
    }

    val onOpenDay: (DateKey) -> Unit = remember(viewModel, navigateToTab) {
        { dateKey ->
            viewModel.selectDate(dateKey)
            navigateToTab(AdatyRoutes.DAY)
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
    val onOpenClock: () -> Unit = remember(navigateToTab) {
        { navigateToTab(AdatyRoutes.CLOCK) }
    }
    val onOpenDayHub: () -> Unit = remember(navController) {
        { navController.navigate(AdatyRoutes.DAY_HUB) { launchSingleTop = true } }
    }
    val onOpenAnalytics: () -> Unit = remember(navController) {
        { navController.navigate(AdatyRoutes.ANALYTICS) { launchSingleTop = true } }
    }
    val onOpenGoals: () -> Unit = remember(navController) {
        { navController.navigate(AdatyRoutes.GOALS) { launchSingleTop = true } }
    }
    val onOpenDocuments: () -> Unit = remember(navController, modalState) {
        {
            modalState.pendingOpenDocId = null
            navController.navigate(AdatyRoutes.DOCUMENTS) { launchSingleTop = true }
        }
    }
    val onOpenDocument: (Long) -> Unit = remember(navController, modalState) {
        { docId ->
            modalState.pendingOpenDocId = docId
            navController.navigate(AdatyRoutes.DOCUMENTS) { launchSingleTop = true }
        }
    }
    val onBack: () -> Unit = remember(navController) {
        { navController.popBackStack() }
    }
    val onOpenAddHabitForSlot: (Long?) -> Unit = remember(viewModel, modalState) {
        { slotId ->
            modalState.editingHabit = null
            modalState.preselectedSlotId = slotId ?: viewModel.chromeConfigFlow.value.slots.firstOrNull()?.id
            modalState.preselectedHabitDate = null
            modalState.preselectedStartMinutes = null
            modalState.showHabitEditor = true
        }
    }
    val onOpenAddHabitDefault: () -> Unit = remember(onOpenAddHabitForSlot) {
        { onOpenAddHabitForSlot(null) }
    }
    val onOpenAddHabitAtHour: (DateKey, Int) -> Unit = remember(viewModel, modalState) {
        { date, startMinutes ->
            modalState.editingHabit = null
            modalState.preselectedSlotId = viewModel.chromeConfigFlow.value.slots.firstOrNull()?.id
            modalState.preselectedHabitDate = date
            modalState.preselectedStartMinutes = startMinutes
            modalState.showHabitEditor = true
        }
    }
    val onEditHabit: (HabitEntity) -> Unit = remember(modalState) {
        { habit ->
            modalState.editingHabit = habit
            modalState.preselectedSlotId = habit.slotId
            modalState.preselectedHabitDate = null
            modalState.preselectedStartMinutes = null
            modalState.showHabitEditor = true
        }
    }
    val onEditHabitOnDate: (HabitEntity, DateKey) -> Unit = remember(modalState) {
        { habit, date ->
            modalState.editingHabit = habit
            modalState.preselectedSlotId = habit.slotId
            modalState.preselectedHabitDate = date
            modalState.preselectedStartMinutes = null
            modalState.showHabitEditor = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = AdatyRoutes.DAY,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        composable(AdatyRoutes.MONTH) {
            val uiState by viewModel.monthUiStateFlow.collectAsStateWithLifecycle()
            CalendarHubScreen(
                uiState = uiState,
                onShiftMonth = remember(viewModel) { { viewModel.shiftMonth(it) } },
                onSelectMonth = remember(viewModel) { { viewModel.selectMonth(it) } },
                onJumpToday = remember(viewModel) { { viewModel.jumpToToday() } },
                onOpenDay = onOpenDay,
                onOpenWeek = onOpenWeek,
                onOpenAddHabit = onOpenAddHabitDefault,
                onOpenAddHabitAtHour = onOpenAddHabitAtHour,
                onEditHabit = onEditHabitOnDate,
                onAddMonthGoal = remember(viewModel) {
                    { text ->
                        viewModel.addGoal(
                            scope = GoalScope.MONTH,
                            periodKey = viewModel.currentSelectedMonth().toIsoString(),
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
                },
                externalViewMode = modalState.calendarViewMode,
                onExternalViewModeChange = { modalState.calendarViewMode = it },
                externalAnchorDate = modalState.calendarAnchorDate,
                onExternalAnchorDateChange = { modalState.calendarAnchorDate = it },
                onRescheduleHabit = remember(viewModel, strings) {
                    { habit, date, newStart, newEnd ->
                        val rangeLabel = "${formatTimeMinutes(newStart)}–${formatTimeMinutes(newEnd)}"
                        viewModel.rescheduleHabitOnDate(
                            habit = habit,
                            occurrenceDateIso = date.toIsoString(),
                            newStartMinutes = newStart,
                            newEndMinutes = newEnd,
                            successMsg = strings.calRescheduledToast.format(rangeLabel)
                        )
                    }
                },
                onRescheduleBlockedBySleep = remember(viewModel, strings) {
                    { viewModel.showToast(strings.calDropSleepBlocked) }
                },
                onDeleteHabitWithScope = remember(viewModel, strings) {
                    { habit, targetDate, scope ->
                        val msg = if (scope == com.example.data.RecurrenceScope.THIS_ONLY) {
                            strings.habitDeletedThisDayUndo
                        } else {
                            strings.habitDeletedSeriesUndo
                        }
                        viewModel.deleteHabitWithScope(
                            habit = habit,
                            occurrenceDateIso = targetDate.toIsoString(),
                            scope = scope,
                            deletedMsg = msg,
                            undoLabel = strings.undo
                        )
                    }
                }
            )
        }

        composable(AdatyRoutes.STATS) {
            val context = LocalContext.current
            val app = context.applicationContext as AdatyApplication
            val wellbeingVm: com.example.ui.wellbeing.WellbeingAnalyticsViewModel = viewModel(
                factory = remember(app) {
                    com.example.ui.wellbeing.WellbeingAnalyticsViewModel.Factory(
                        app.usageAnalyticsRepository,
                        app.movementAnalyticsRepository,
                        app.productivityRepository,
                        app.settingsStore
                    )
                }
            )
            val uiState by viewModel.statsUiStateFlow.collectAsStateWithLifecycle()
            com.example.ui.wellbeing.WellbeingAnalyticsHubScreen(
                viewModel = wellbeingVm,
                onBack = onBack,
                habitsTabContent = {
                    StatsScreen(
                        uiState = uiState,
                        onBack = onBack,
                        onShiftMonth = remember(viewModel) { { viewModel.shiftMonth(it) } },
                        onOpenDay = onOpenDay,
                        onRenameVoiceNote = remember(viewModel) { { note, title -> viewModel.renameVoiceNote(note, title) } },
                        onDeleteVoiceNote = remember(viewModel) { { note -> viewModel.deleteVoiceNote(note) } },
                        onExportZip = handleExportZip,
                        onCopyForAi = handleCopyForAi,
                        embeddedInHub = true
                    )
                }
            )
        }

        composable(AdatyRoutes.WEEK) {
            val uiState by viewModel.weekUiStateFlow.collectAsStateWithLifecycle()
            WeekScreen(
                uiState = uiState,
                onBack = onBack,
                onSelectWeek = remember(viewModel) { { viewModel.selectWeek(it) } },
                onOpenDay = onOpenDay,
                onAddWeekGoal = remember(viewModel) {
                    { text ->
                        viewModel.addGoal(
                            scope = GoalScope.WEEK,
                            periodKey = viewModel.currentSelectedWeekKey(),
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
            val uiState by viewModel.dayUiStateFlow.collectAsStateWithLifecycle()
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
                onOpenDayHub = onOpenDayHub,
                onOpenGoals = onOpenGoals,
                onOpenDocuments = onOpenDocuments,
                onOpenDocument = onOpenDocument,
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
                onDeleteHabitWithScope = remember(viewModel, strings) {
                    { habit, dateIso, scope ->
                        val msg = if (scope == com.example.data.RecurrenceScope.THIS_ONLY) {
                            strings.habitDeletedThisDayUndo
                        } else {
                            strings.habitDeletedSeriesUndo
                        }
                        viewModel.deleteHabitWithScope(
                            habit = habit,
                            occurrenceDateIso = dateIso,
                            scope = scope,
                            deletedMsg = msg,
                            undoLabel = strings.undo
                        )
                    }
                }
            )
        }

        composable(AdatyRoutes.DAY_HUB) {
            val uiState by viewModel.dayUiStateFlow.collectAsStateWithLifecycle()
            com.example.ui.screens.DayMediaAndAlarmsScreen(
                uiState = uiState,
                onBack = onBack,
                onShiftDate = remember(viewModel) { { viewModel.shiftDate(it) } },
                onJumpToday = remember(viewModel) { { viewModel.jumpToToday() } },
                onCreateCameraPhotoFile = remember(viewModel) {
                    { dateIso -> viewModel.createNewDayPhotoFile(dateIso) }
                },
                onAddCameraPhoto = remember(viewModel) {
                    { dateIso, file -> viewModel.addDayPhotoFromCameraFile(dateIso, file) }
                },
                onAddGalleryPhoto = remember(viewModel) {
                    { dateIso, uri -> viewModel.addDayPhotoFromGalleryUri(dateIso, uri) }
                },
                onDeletePhoto = remember(viewModel) { { photo -> viewModel.deleteDayPhoto(photo) } },
                onRenameVoiceNote = remember(viewModel) { { note, title -> viewModel.renameVoiceNote(note, title) } },
                onDeleteVoiceNote = remember(viewModel) { { note -> viewModel.deleteVoiceNote(note) } },
                onEditHabit = onEditHabit,
                onOpenClock = onOpenClock
            )
        }

        composable(AdatyRoutes.HABITS) {
            val uiState by viewModel.habitsUiStateFlow.collectAsStateWithLifecycle()
            HabitsScreen(
                uiState = uiState,
                onAddHabit = onOpenAddHabitDefault,
                onEditHabit = onEditHabit,
                onArchiveHabit = remember(viewModel) { { habit, archive -> viewModel.archiveHabit(habit, archive) } },
                onDeleteHabit = remember(viewModel, strings) {
                    {
                        viewModel.deleteHabit(
                            habit = it,
                            deletedMsg = strings.habitDeletedSeriesUndo,
                            undoLabel = strings.undo
                        )
                    }
                },
                onDeleteHabitWithScope = remember(viewModel, strings) {
                    { habit, scope ->
                        val msg = if (scope == com.example.data.RecurrenceScope.THIS_ONLY) {
                            strings.habitDeletedThisDayUndo
                        } else {
                            strings.habitDeletedSeriesUndo
                        }
                        viewModel.deleteHabitWithScope(
                            habit = habit,
                            occurrenceDateIso = DateKey.today().toIsoString(),
                            scope = scope,
                            deletedMsg = msg,
                            undoLabel = strings.undo
                        )
                    }
                },
                onMoveHabitInSlot = remember(viewModel) {
                    { list, from, to -> viewModel.moveHabitInSlot(list, from, to) }
                }
            )
        }

        composable(AdatyRoutes.CLOCK) {
            ClockHubScreen(
                initialOpenAddAlarm = modalState.openAddAlarmFromWidget,
                onAddAlarmConsumed = remember(modalState) { { modalState.openAddAlarmFromWidget = false } },
                onBack = remember(navigateToTab) { { navigateToTab(AdatyRoutes.DAY) } }
            )
        }

        composable(AdatyRoutes.SETTINGS) {
            val uiState by viewModel.settingsUiStateFlow.collectAsStateWithLifecycle()
            SettingsScreen(
                uiState = uiState,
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
                onSetNightlySummary = remember(viewModel) { { enabled, mins -> viewModel.setNightlySummary(enabled, mins) } },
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
                onOpenAnalytics = onOpenAnalytics,
                onOpenPdfLibrary = remember(navController) {
                    {
                        navController.navigate(AdatyRoutes.PDF_LIBRARY) {
                            launchSingleTop = true
                        }
                    }
                },
                onSetFontStyle = remember(viewModel) { { viewModel.setFontStyle(it) } },
                onSetThemeMode = remember(viewModel) { { viewModel.setThemeMode(it) } }
            )
        }

        composable(AdatyRoutes.ANALYTICS) {
            val uiState by viewModel.analyticsUiStateFlow.collectAsStateWithLifecycle()
            AnalyticsArchiveScreen(
                uiState = uiState,
                onBack = onBack,
                onOpenDay = onOpenDay,
                onRenamePhoto = remember(viewModel) { { photo, title -> viewModel.renameDayPhoto(photo, title) } },
                onDeletePhoto = remember(viewModel) { { photo -> viewModel.deleteDayPhoto(photo) } },
                onRenameVoiceNote = remember(viewModel) { { note, title -> viewModel.renameVoiceNote(note, title) } },
                onDeleteVoiceNote = remember(viewModel) { { note -> viewModel.deleteVoiceNote(note) } },
                onExportZipRange = handleExportZipRange,
                onCopyForAiRange = handleCopyForAiRange
            )
        }

        composable(AdatyRoutes.GOALS) {
            val uiState by viewModel.goalsUiStateFlow.collectAsStateWithLifecycle()
            GoalsScreen(
                uiState = uiState,
                initialScope = modalState.pendingGoalScope,
                onInitialScopeConsumed = remember(modalState) { { modalState.pendingGoalScope = null } },
                onBack = onBack,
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
                onUpdateGoal = remember(viewModel) { { viewModel.updateGoal(it) } },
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
                onCopyGoalToPeriod = remember(viewModel, strings) {
                    { goal, targetScope, targetPeriodKey, includeChildren ->
                        viewModel.copyGoalToPeriod(
                            goal = goal,
                            targetScope = targetScope,
                            targetPeriodKey = targetPeriodKey,
                            includeChildren = includeChildren,
                            successMsg = "${strings.save}: ${goal.text}"
                        )
                    }
                },
                onLinkGoalsTogether = remember(viewModel, strings) {
                    { source, target ->
                        viewModel.linkGoalsTogether(
                            source = source,
                            target = target,
                            successMsg = "${strings.save}: ${source.text}"
                        )
                    }
                },
                onUnlinkGoalSync = remember(viewModel, strings) {
                    { goal ->
                        viewModel.unlinkGoalSync(
                            goal = goal,
                            successMsg = strings.unlinkGoal
                        )
                    }
                }
            )
        }

        composable(AdatyRoutes.DOCUMENTS) {
            val uiState by viewModel.documentsUiStateFlow.collectAsStateWithLifecycle()
            DocumentsScreen(
                uiState = uiState,
                initialDocId = modalState.pendingOpenDocId,
                onInitialDocConsumed = remember(modalState) { { modalState.pendingOpenDocId = null } },
                onBack = onBack,
                onSaveDocument = remember(viewModel) { { doc, onSaved -> viewModel.saveDocument(doc, onSaved) } },
                onDeleteDocument = remember(viewModel, strings) {
                    { doc ->
                        viewModel.deleteDocument(
                            doc = doc,
                            deletedMsg = strings.delete
                        )
                    }
                },
                onOpenPdfLibrary = remember(navController) {
                    {
                        navController.navigate(AdatyRoutes.PDF_LIBRARY) {
                            launchSingleTop = true
                        }
                    }
                },
                onShowMessage = remember(viewModel) { { msg -> viewModel.showToast(msg) } }
            )
        }

        composable(AdatyRoutes.PDF_LIBRARY) {
            PdfLibraryScreen(
                initialPdfId = modalState.pendingOpenPdfId,
                onInitialPdfConsumed = remember(modalState) { { modalState.pendingOpenPdfId = null } },
                onBack = onBack,
                onShowMessage = remember(viewModel) { { msg -> viewModel.showToast(msg) } }
            )
        }
    }
}

@Composable
private fun AdatyAddHabitFab(
    modalState: AdatyModalState,
    firstSlotId: Long?,
    addHabitContentDescription: String
) {
    val recordingState by VoiceRecordingService.state.collectAsStateWithLifecycle()
    if (recordingState.isRecording) return

    AdatyArtOrbButton(
        drawableRes = R.drawable.img_btn_focus_add,
        contentDescription = addHabitContentDescription,
        onClick = {
            modalState.editingHabit = null
            modalState.preselectedSlotId = firstSlotId
            modalState.preselectedHabitDate = null
            modalState.preselectedStartMinutes = null
            modalState.showHabitEditor = true
        },
        size = 58.dp,
        modifier = Modifier
            .padding(bottom = 12.dp)
            .testTag("fab_add_habit")
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdatyBottomBarContainer(
    currentRoute: String,
    showBottomMicButton: Boolean,
    baseDensity: Density,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    snackbarHostState: SnackbarHostState,
    navigateToTab: (String) -> Unit,
    onOpenQuickCamera: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val recordingState by VoiceRecordingService.state.collectAsStateWithLifecycle()

    // Symmetric 2 + Center + 2 (Physically Left -> Right):
    // [Clock | Habits | (Raised Center Mic/Camera) | Calendar | Home]
    // Settings is accessible via the persistent top-bar icon button.
    val tabs = remember(strings) {
        listOf(
            BottomTab(
                route = AdatyRoutes.CLOCK,
                label = strings.clockHubTitle,
                selectedIcon = Icons.Filled.Alarm,
                unselectedIcon = Icons.Outlined.Alarm,
                testTag = "nav_clock"
            ),
            BottomTab(
                route = AdatyRoutes.HABITS,
                label = strings.navHabits,
                selectedIcon = Icons.Filled.Checklist,
                unselectedIcon = Icons.Outlined.Checklist,
                testTag = "nav_habits"
            ),
            BottomTab(
                route = AdatyRoutes.MONTH,
                label = strings.navCalendar,
                selectedIcon = Icons.Filled.CalendarMonth,
                unselectedIcon = Icons.Outlined.CalendarMonth,
                testTag = "nav_month"
            ),
            BottomTab(
                route = AdatyRoutes.DAY,
                label = strings.navHome,
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home,
                testTag = "nav_day"
            )
        )
    }

    val activeTabIndex = remember(currentRoute, tabs) {
        val resolvedRoute = when (currentRoute) {
            AdatyRoutes.WEEK -> AdatyRoutes.MONTH
            AdatyRoutes.STATS, AdatyRoutes.DAY_HUB, AdatyRoutes.GOALS, AdatyRoutes.DOCUMENTS -> AdatyRoutes.DAY
            else -> currentRoute
        }
        tabs.indexOfFirst { it.route == resolvedRoute }
    }

    val micDragState = remember { MicDragState() }
    val bottomSwipeState = remember { BottomSwipeState() }
    val swipeThresholdPx = with(baseDensity) { 46.dp.toPx() }

    val tabClickCallbacks = remember(tabs, navigateToTab) {
        tabs.associate { tab -> tab.route to { navigateToTab(tab.route) } }
    }

    val currentTabIndexState by rememberUpdatedState(activeTabIndex)
    val currentTabsState by rememberUpdatedState(tabs)
    val currentNavigateToTab by rememberUpdatedState(navigateToTab)

    val pillShape = remember { RoundedCornerShape(15.dp) }
    val showCenterMic = showBottomMicButton || recordingState.isRecording

    // System bars remain visible (no immersive fullscreen), so use actual navigation bar insets.
    val systemBottomInset = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val safeBottomPadding = maxOf(systemBottomInset, 6.dp)

    // Solid opaque stacked bottom bar — lifted cleanly above gesture area
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(bottom = safeBottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Transient recording bar isolated cleanly above the raised center Mic button
        if (recordingState.isRecording) {
            MicRecordingOverlayHost(
                recordingState = recordingState,
                micDragState = micDragState,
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
                }
            )
            if (showCenterMic) {
                Spacer(modifier = Modifier.height(14.dp))
            }
        }

        // Transient swipe preview pill isolated cleanly above the raised center Mic button
        BottomSwipePreviewHost(
            bottomSwipeState = bottomSwipeState,
            swipeThresholdPx = swipeThresholdPx,
            activeTabIndex = activeTabIndex,
            tabs = tabs
        )
        if (showCenterMic) {
            Spacer(modifier = Modifier.height(14.dp))
        }

        HorizontalDivider(
            thickness = 0.8.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )

        // Lock physical horizontal order to LTR so gestures and symmetry stay consistent across languages
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .padding(horizontal = 6.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { bottomSwipeState.dragPx = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                bottomSwipeState.dragPx = (bottomSwipeState.dragPx + dragAmount)
                                    .coerceIn(-swipeThresholdPx * 2.2f, swipeThresholdPx * 2.2f)
                            },
                            onDragCancel = { bottomSwipeState.dragPx = 0f },
                            onDragEnd = {
                                val drag = bottomSwipeState.dragPx
                                bottomSwipeState.dragPx = 0f
                                val currIdx = currentTabIndexState
                                if (currIdx >= 0 && abs(drag) >= swipeThresholdPx) {
                                    val step = if (drag < 0f) 1 else -1
                                    val targetIdx = (currIdx + step)
                                        .coerceIn(0, currentTabsState.lastIndex)
                                    if (targetIdx != currIdx) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        currentNavigateToTab(currentTabsState[targetIdx].route)
                                    }
                                }
                            }
                        )
                    }
                    .testTag("chrome_swipe_bottom_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                @Composable
                fun RenderTab(tab: BottomTab, modifier: Modifier) {
                    val selected = currentRoute == tab.route ||
                        (currentRoute == AdatyRoutes.WEEK && tab.route == AdatyRoutes.MONTH) ||
                        ((currentRoute == AdatyRoutes.STATS ||
                            currentRoute == AdatyRoutes.DAY_HUB ||
                            currentRoute == AdatyRoutes.GOALS ||
                            currentRoute == AdatyRoutes.DOCUMENTS) && tab.route == AdatyRoutes.DAY)

                    val pillBg = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    }
                    val iconTint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Column(
                        modifier = modifier
                            .heightIn(min = 56.dp)
                            .clip(pillShape)
                            .clickable(onClick = tabClickCallbacks.getValue(tab.route))
                            .padding(vertical = 6.dp)
                            .testTag(tab.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .height(30.dp)
                                .clip(pillShape)
                                .background(pillBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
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
                }

                // Left pair: [Clock | Habits]
                RenderTab(tabs[0], Modifier.weight(1f))
                RenderTab(tabs[1], Modifier.weight(1f))

                // Dead-center raised prominent Record / Camera button
                if (showCenterMic) {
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
                            micDragState.x = dx
                            micDragState.y = dy
                        },
                        onOpenQuickCamera = onOpenQuickCamera,
                        interactive = true,
                        centeredProminent = true,
                        modifier = Modifier.weight(1.08f)
                    )
                }

                // Right pair: [Calendar | Home]
                RenderTab(tabs[2], Modifier.weight(1f))
                RenderTab(tabs[3], Modifier.weight(1f))
            }
        }
    }
}

@Stable
private class MicDragState {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
}

@Composable
private fun MicRecordingOverlayHost(
    recordingState: com.example.voice.VoiceRecordingState,
    micDragState: MicDragState,
    onStopAndSave: () -> Unit,
    onCancel: () -> Unit
) {
    VoiceRecordingOverlayBar(
        recordingState = recordingState,
        dragX = micDragState.x,
        dragY = micDragState.y,
        onStopAndSave = onStopAndSave,
        onCancel = onCancel,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Stable
private class BottomSwipeState {
    var dragPx by mutableFloatStateOf(0f)
}

@Composable
private fun BottomSwipePreviewHost(
    bottomSwipeState: BottomSwipeState,
    swipeThresholdPx: Float,
    activeTabIndex: Int,
    tabs: List<BottomTab>
) {
    val swipeStep by remember(swipeThresholdPx) {
        androidx.compose.runtime.derivedStateOf {
            val drag = bottomSwipeState.dragPx
            if (abs(drag) < swipeThresholdPx * 0.45f) 0
            else if (drag < 0f) 1 else -1
        }
    }
    val swipePreviewTab = remember(swipeStep, activeTabIndex, tabs) {
        if (swipeStep == 0 || activeTabIndex < 0) null
        else tabs.getOrNull(activeTabIndex + swipeStep)
    }
    if (swipePreviewTab != null) {
        Surface(
            shape = BottomPillShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = swipePreviewTab.selectedIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = swipePreviewTab.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private val BottomPillShape = RoundedCornerShape(999.dp)

@Composable
private fun AdatyModalOverlays(
    viewModel: AdatyViewModel,
    modalState: AdatyModalState
) {
    HabitEditorModalHost(viewModel = viewModel, modalState = modalState)
    OnboardingModalHost(viewModel = viewModel, modalState = modalState)
    QuickCameraModalHost(viewModel = viewModel, modalState = modalState)
}

@Composable
private fun HabitEditorModalHost(
    viewModel: AdatyViewModel,
    modalState: AdatyModalState
) {
    if (!modalState.showHabitEditor) return
    val chromeConfig by viewModel.chromeConfigFlow.collectAsStateWithLifecycle()
    if (chromeConfig.slots.isEmpty()) return
    val editorSeed by viewModel.habitEditorSeedFlow.collectAsStateWithLifecycle()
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
    val strings = LocalAppStrings.current
    val occIso = (modalState.preselectedHabitDate ?: editorSeed.selectedDate).toIsoString()
    HabitEditorSheet(
        existingHabit = habitForEdit,
        existingReminder = habitForEdit?.let { editorSeed.remindersByHabitId[it.id] },
        slots = slotsOrdered,
        referenceDate = modalState.preselectedHabitDate ?: editorSeed.selectedDate,
        settings = chromeConfig.settings,
        initialStartMinutes = modalState.preselectedStartMinutes,
        initialAllDay = if (modalState.preselectedStartMinutes != null) false else null,
        onDismiss = {
            modalState.showHabitEditor = false
            modalState.editingHabit = null
            modalState.preselectedHabitDate = null
            modalState.preselectedStartMinutes = null
        },
        onSave = { habit, reminderDraft ->
            viewModel.saveHabit(habit, reminderDraft)
        },
        onSaveWithScope = habitForEdit?.let { original ->
            { edited, reminderDraft, scope ->
                viewModel.saveHabitWithScope(
                    originalHabit = original,
                    editedHabit = edited,
                    reminderDraft = reminderDraft,
                    occurrenceDateIso = occIso,
                    scope = scope
                )
            }
        },
        onDelete = habitForEdit?.let { original ->
            {
                viewModel.deleteHabit(
                    habit = original,
                    deletedMsg = strings.habitDeletedSeriesUndo,
                    undoLabel = strings.undo
                )
            }
        },
        onDeleteWithScope = habitForEdit?.let { original ->
            { scope ->
                val msg = if (scope == com.example.data.RecurrenceScope.THIS_ONLY) {
                    strings.habitDeletedThisDayUndo
                } else {
                    strings.habitDeletedSeriesUndo
                }
                viewModel.deleteHabitWithScope(
                    habit = original,
                    occurrenceDateIso = occIso,
                    scope = scope,
                    deletedMsg = msg,
                    undoLabel = strings.undo
                )
            }
        }
    )
}

@Composable
private fun OnboardingModalHost(
    viewModel: AdatyViewModel,
    modalState: AdatyModalState
) {
    val needsOnboarding by viewModel.needsOnboardingFlow.collectAsStateWithLifecycle()
    val showOnboarding = modalState.showGuideManually ||
        (!modalState.onboardingDismissedThisSession && needsOnboarding)
    if (!showOnboarding) return
    OnboardingGuideDialog(
        onFinish = {
            modalState.showGuideManually = false
            modalState.onboardingDismissedThisSession = true
            viewModel.setOnboardingCompleted(true)
        }
    )
}

@Composable
private fun QuickCameraModalHost(
    viewModel: AdatyViewModel,
    modalState: AdatyModalState
) {
    if (!modalState.showQuickCamera) return
    val strings = LocalAppStrings.current
    val todayIso = remember { DateKey.today().toIsoString() }
    QuickCameraDialog(
        createOutputFile = { viewModel.createNewDayPhotoFile(todayIso) },
        onPhotoSaved = { file ->
            modalState.showQuickCamera = false
            viewModel.addDayPhotoFromCameraFile(
                dateIso = todayIso,
                file = file,
                savedMessage = strings.quickCameraSaved
            )
        },
        onDismiss = { modalState.showQuickCamera = false }
    )
}

