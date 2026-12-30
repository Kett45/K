package com.example.ui.screens

import android.view.SoundEffectConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.AdatyRepository
import com.example.data.DayEntryEntity
import com.example.data.DocumentEntity
import com.example.data.GoalEntity
import com.example.data.GoalScope
import com.example.data.HabitEntity
import com.example.data.HabitType
import com.example.data.RecurrenceScope
import com.example.data.ReminderEntity
import com.example.data.SlotEntity
import com.example.localization.LocalAppStrings
import com.example.streak.FlameStatus
import com.example.streak.HabitStreakInfo
import com.example.streak.MascotMood
import com.example.streak.StreakEngine
import com.example.ui.DayUiState
import com.example.ui.components.AnimatedFlameBadge
import com.example.ui.components.ConfettiCelebrationOverlay
import com.example.ui.components.DayCoreSkeletonContent
import com.example.ui.components.DaySecondarySkeletonCard
import com.example.ui.components.HabitQuickActionsSheet
import com.example.ui.components.MascotCompanionCard
import com.example.ui.components.NumberHabitDialog
import com.example.ui.components.RichNoteCard
import com.example.ui.components.habitIconFor
import com.example.ui.components.localizedSlotName
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateKey
import com.example.util.formatNumberClean
import com.example.util.formatTimeMinutes
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// Shared constant shapes to avoid per-item RoundedCornerShape allocations during scroll
private val Shape22 = RoundedCornerShape(22.dp)
private val Shape20 = RoundedCornerShape(20.dp)
private val Shape14 = RoundedCornerShape(14.dp)
private val Shape13 = RoundedCornerShape(13.dp)
private val Shape12 = RoundedCornerShape(12.dp)
private val Shape11 = RoundedCornerShape(11.dp)
private val Shape10 = RoundedCornerShape(10.dp)
private val Shape8 = RoundedCornerShape(8.dp)
private val ShapePill = RoundedCornerShape(999.dp)

@Immutable
private data class HabitRowModel(
    val habit: HabitEntity,
    val entry: DayEntryEntity?,
    val completed: Boolean
)

@Immutable
private data class SlotRenderModel(
    val slot: SlotEntity,
    val rows: List<HabitRowModel>,
    val completedCount: Int
)

/**
 * Mobile-First Executive Home Dashboard (Default Start Screen):
 * Flat, single-layer virtualized LazyColumn with zero chrome overlap,
 * precomputed completion/streak models, virtualized Multi-Horizon Goals Hub,
 * debounced Day Note, lazy-mounted Photo launchers with LazyRow gallery, and Voice Notes.
 */
@Composable
fun DayScreen(
    uiState: DayUiState,
    onShiftDate: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onToggleCheckHabit: (String, HabitEntity) -> Unit,
    onSetNumberHabit: (String, HabitEntity, Double?) -> Unit,
    onUpdatePresets: (HabitEntity, String) -> Unit,
    onOpenAddHabitForDay: (Long?) -> Unit,
    onEditHabit: (HabitEntity) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onAddGoal: (scope: GoalScope, periodKey: String, text: String, parentGoalId: Long?, category: String?, targetDate: String?) -> Unit,
    onToggleGoal: (GoalEntity) -> Unit,
    onUpdateGoal: (GoalEntity) -> Unit,
    onDeleteGoal: (GoalEntity) -> Unit,
    onMoveGoal: (List<GoalEntity>, Int, Int) -> Unit,
    onLinkGoal: (GoalEntity, Long?) -> Unit,
    onCarryOverGoals: (GoalScope, String, String) -> Unit,
    onOpenWeek: (String) -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenClock: () -> Unit = {},
    onOpenDayHub: () -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onOpenDocuments: () -> Unit = {},
    onOpenDocument: (Long) -> Unit = {},
    onManualFreeze: (String, Long) -> Unit = { _, _ -> },
    onDeleteHabitWithScope: ((HabitEntity, String, RecurrenceScope) -> Unit)? = null
) {
    if (!uiState.isCoreLoaded) {
        DayCoreSkeletonContent()
        return
    }

    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val listState = rememberLazyListState()

    val dateKey = uiState.selectedDate
    val dateIso = dateKey.toIsoString()
    var today by remember { mutableStateOf(DateKey.today()) }
    LifecycleResumeEffect(Unit) {
        val currentToday = DateKey.today()
        if (currentToday != today) {
            today = currentToday
        }
        onPauseOrDispose { }
    }
    val isFriday = dateKey.isFriday()

    val entriesForDay = uiState.entriesForDay
    val applicableHabits = remember(dateIso, uiState.habits) {
        uiState.habits.filter { it.appliesToDate(dateIso) }
    }
    val summary = remember(dateIso, applicableHabits, entriesForDay) {
        AdatyRepository.computeDayCounts(dateIso, applicableHabits, entriesForDay)
    }

    val sortedHabitsBySlot = remember(uiState.slots, applicableHabits) {
        val grouped = applicableHabits.groupBy { it.slotId }
        HashMap<Long, List<HabitEntity>>(uiState.slots.size * 2 + 2).apply {
            for (slot in uiState.slots) {
                val list = grouped[slot.id]
                put(
                    slot.id,
                    if (list.isNullOrEmpty()) emptyList()
                    else list.sortedWith(compareBy({ it.sortOrder }, { it.id }))
                )
            }
        }
    }

    val slotRenderModels = remember(uiState.slots, sortedHabitsBySlot, entriesForDay) {
        uiState.slots.map { slot ->
            val sorted = sortedHabitsBySlot[slot.id].orEmpty()
            var doneCount = 0
            val rows = ArrayList<HabitRowModel>(sorted.size)
            for (habit in sorted) {
                val entry = entriesForDay[habit.id]
                val completed = AdatyRepository.isEntryCompleted(habit, entry)
                if (completed) doneCount++
                rows.add(HabitRowModel(habit = habit, entry = entry, completed = completed))
            }
            SlotRenderModel(slot = slot, rows = rows, completedCount = doneCount)
        }
    }

    // Debounced Day Note saving: avoids synchronous Room writes on every keystroke while
    // flushing any unsaved draft on date change or screen disposal.
    val storedNote = uiState.dayNote
    var noteDraft by remember(dateIso) { mutableStateOf(storedNote) }
    var lastSyncedNote by remember(dateIso) { mutableStateOf(storedNote) }
    val latestNoteDraft by rememberUpdatedState(noteDraft)
    val latestLastSynced by rememberUpdatedState(lastSyncedNote)
    val latestOnSaveNote by rememberUpdatedState(onSaveNote)

    LaunchedEffect(storedNote, dateIso) {
        if (storedNote != lastSyncedNote && noteDraft == lastSyncedNote) {
            noteDraft = storedNote
            lastSyncedNote = storedNote
        } else if (storedNote == noteDraft) {
            lastSyncedNote = storedNote
        }
    }
    LaunchedEffect(noteDraft, dateIso) {
        if (noteDraft != lastSyncedNote) {
            delay(400L)
            latestOnSaveNote(dateIso, noteDraft)
            lastSyncedNote = noteDraft
        }
    }
    DisposableEffect(dateIso) {
        onDispose {
            if (latestNoteDraft != latestLastSynced) {
                latestOnSaveNote(dateIso, latestNoteDraft)
            }
        }
    }

    var numberDialogHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var quickActionHabit by remember { mutableStateOf<HabitEntity?>(null) }

    val activeDayReminderCount = remember(applicableHabits, uiState.remindersByHabitId) {
        applicableHabits.count { h -> h.active && uiState.remindersByHabitId[h.id]?.enabled == true }
    }

    // Stable shared row callbacks (avoids per-row closure allocations during scroll)
    val currentDateIso by rememberUpdatedState(dateIso)
    val currentOnToggleCheck by rememberUpdatedState(onToggleCheckHabit)
    val currentOnEditHabit by rememberUpdatedState(onEditHabit)
    val currentOnDeleteWithScope by rememberUpdatedState(onDeleteHabitWithScope)
    val onTapHabit = remember(view, haptic) {
        { habit: HabitEntity ->
            view.playSoundEffect(SoundEffectConstants.CLICK)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (habit.habitTypeEnum() == HabitType.CHECK) {
                currentOnToggleCheck(currentDateIso, habit)
            } else {
                numberDialogHabit = habit
            }
        }
    }
    val onLongPressHabit = remember {
        { habit: HabitEntity ->
            if (currentOnDeleteWithScope != null) {
                quickActionHabit = habit
            } else {
                currentOnEditHabit(habit)
            }
        }
    }

    // Precomputed off the UI thread by AdatyViewModel!
    val streakInfos = uiState.selectedDayStreaks
    val topActiveStreak = uiState.topActiveStreak
    val freezeBudget = uiState.selectedDayFreezeBudget
    val vis = uiState.settings.visibility
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // Habits start collapsed by default on the Home screen.
    var expandedSlotIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val mascotState = remember(
        uiState.isSecondaryLoaded,
        vis.showMascotCard,
        dateKey,
        summary,
        streakInfos,
        uiState.settings,
        strings
    ) {
        if (uiState.isSecondaryLoaded && vis.showMascotCard) {
            StreakEngine.computeMascotState(
                dateKey = dateKey,
                dayTotalHabits = summary.totalHabits,
                dayCompletedHabits = summary.completedHabits,
                streakInfos = streakInfos,
                settings = uiState.settings,
                strings = strings
            )
        } else {
            null
        }
    }
    val atRiskHabit = remember(uiState.isSecondaryLoaded, vis.showMascotCard, applicableHabits, streakInfos) {
        if (!uiState.isSecondaryLoaded || !vis.showMascotCard) {
            null
        } else {
            applicableHabits.firstOrNull { h ->
                val st = streakInfos[h.id]
                st != null && st.status == FlameStatus.AT_RISK && !st.isFrozenToday
            }
        }
    }

    // Trigger confetti on Perfect Day (100%) or Milestone reached (after Stage 2 baseline loads)
    var confettiTrigger by remember { mutableIntStateOf(0) }
    var confettiBaselineReady by remember(dateIso) { mutableStateOf(false) }
    var lastCelebratedScore by remember(dateIso) { mutableStateOf(summary.score) }
    var lastCelebratedMilestone by remember(dateIso) {
        var maxMs: Int? = null
        for (info in streakInfos.values) {
            val ms = info.milestoneToday
            if (ms != null && (maxMs == null || ms > maxMs)) maxMs = ms
        }
        mutableStateOf(maxMs)
    }
    LaunchedEffect(uiState.isSecondaryLoaded, summary.score, streakInfos) {
        if (!uiState.isSecondaryLoaded) return@LaunchedEffect
        var curMilestone: Int? = null
        for (info in streakInfos.values) {
            val ms = info.milestoneToday
            if (ms != null && (curMilestone == null || ms > curMilestone)) curMilestone = ms
        }
        if (!confettiBaselineReady) {
            confettiBaselineReady = true
            lastCelebratedScore = summary.score
            lastCelebratedMilestone = curMilestone
            return@LaunchedEffect
        }
        val hitPerfect = summary.totalHabits > 0 && summary.score >= 1f && lastCelebratedScore < 1f
        val hitNewMilestone = curMilestone != null && curMilestone != lastCelebratedMilestone
        if (hitPerfect || hitNewMilestone) {
            confettiTrigger++
        }
        lastCelebratedScore = summary.score
        lastCelebratedMilestone = curMilestone
    }

    val heroGradient = remember(adatyColors.heroStart, adatyColors.heroEnd, adatyColors.heroGlow) {
        Brush.linearGradient(
            colors = listOf(adatyColors.heroStart, adatyColors.heroEnd, adatyColors.heroGlow)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 88.dp
            )
        ) {
            // --- Single-Layer Flat Hero Summary Card ---
            if (vis.showDayHeroCard) {
                item(key = "home_hero_card", contentType = "home_hero_card") {
                    Surface(
                        shape = Shape22,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 0.dp,
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("home_hero_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind { drawRect(brush = heroGradient) }
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                    IconButton(
                                        onClick = { onShiftDate(-1) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("day_prev_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            contentDescription = "Prev day",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .padding(horizontal = 4.dp)
                                    ) {
                                        Text(
                                            text = strings.weekdayFull(dateKey.isoDayOfWeek()),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isFriday) adatyColors.fridayText else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${dateKey.day} ${strings.monthName(dateKey.month)} ${dateKey.year}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onShiftDate(1) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("day_next_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = "Next day",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (dateKey != today) {
                                        Surface(
                                            shape = Shape12,
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                            onClick = onJumpToday,
                                            modifier = Modifier.testTag("day_today_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Today,
                                                    contentDescription = strings.today,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = strings.today,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        shape = Shape12,
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                        onClick = onOpenStats,
                                        modifier = Modifier.testTag("home_open_stats_btn")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Insights,
                                                contentDescription = strings.statsOpenButton,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = strings.statsOpenButton,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                DayScoreRing(score = summary.score)

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (summary.totalHabits > 0) {
                                            "${summary.completedHabits} ${strings.habitsDoneOf} ${summary.totalHabits}"
                                        } else {
                                            strings.noHabitsDay
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (vis.showStreaksAndFreezes) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (topActiveStreak > 0) {
                                                Surface(
                                                    shape = ShapePill,
                                                    color = adatyColors.mixedDayBg
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.LocalFireDepartment,
                                                            contentDescription = null,
                                                            tint = adatyColors.mixedDayFg,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text(
                                                            text = "$topActiveStreak ${strings.streakDaysUnit}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = adatyColors.mixedDayFg,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }
                                                }
                                            }
                                            Surface(
                                                shape = ShapePill,
                                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.AcUnit,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Text(
                                                        text = "${freezeBudget.remaining}",
                                                        fontFamily = DisplayFontFamily,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        softWrap = false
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
            } else {
                // Separate date bar removed — date navigation now lives inside the top bar.
                item(key = "day_quick_shortcuts", contentType = "day_quick_shortcuts") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (summary.totalHabits > 0) {
                            Surface(
                                shape = Shape10,
                                color = adatyColors.emeraldSoft,
                                border = BorderStroke(0.8.dp, adatyColors.emeraldAccent.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "${summary.completedHabits}/${summary.totalHabits} • ${(summary.score * 100).roundToInt()}%",
                                    fontFamily = DisplayFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = adatyColors.emeraldAccent,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            shape = Shape10,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            onClick = onOpenGoals,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_open_goals_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Flag,
                                    contentDescription = if (isRtl) "الأهداف" else "Ziele",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isRtl) "الأهداف" else "Ziele",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Surface(
                            shape = Shape10,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            onClick = onOpenDocuments,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_open_docs_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Description,
                                    contentDescription = if (isRtl) "المستندات" else "Dokumente",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isRtl) "وورد" else "Docs",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenStats,
                            modifier = Modifier.testTag("home_open_stats_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Insights,
                                contentDescription = strings.statsOpenButton,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // --- Mascot Companion ---
            if (vis.showMascotCard && uiState.isSecondaryLoaded && mascotState != null && mascotState.mood != MascotMood.HIDDEN) {
                item(key = "mascot_card", contentType = "mascot_card") {
                    MascotCompanionCard(
                        mascotState = mascotState,
                        freezeBudget = freezeBudget,
                        atRiskHabitName = atRiskHabit?.name,
                        onManualFreeze = atRiskHabit?.let { habit ->
                            { onManualFreeze(dateIso, habit.id) }
                        },
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
            }

            // --- Section 1 Header: Today's Habits ---
            item(key = "habits_section_header", contentType = "section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 2.dp, end = 2.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Checklist,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.todayHabitsSectionTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (applicableHabits.isNotEmpty()) {
                        Text(
                            text = "${summary.completedHabits}/${summary.totalHabits}",
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = adatyColors.emeraldAccent
                        )
                    }
                }
            }

            if (applicableHabits.isEmpty()) {
                item(key = "habits_empty_card", contentType = "habits_empty_card") {
                    Surface(
                        shape = Shape20,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 0.dp,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(Shape13)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Checklist,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = strings.noHabitsForDayTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.noHabitsForDaySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { onOpenAddHabitForDay(uiState.slots.firstOrNull()?.id) },
                                shape = Shape12,
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("day_empty_add_habit")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(strings.addHabitToDay, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            } else {
                // Flat, single-layer slot headers + independent flat habit row cards (zero Path/clipPath!)
                slotRenderModels.forEach { slotModel ->
                    val slot = slotModel.slot
                    val rows = slotModel.rows
                    val allSlotDone = rows.isNotEmpty() && slotModel.completedCount == rows.size
                    val isSlotExpanded = slot.id in expandedSlotIds

                    item(
                        key = "slot_header_${slot.id}",
                        contentType = "slot_header"
                    ) {
                        Surface(
                            shape = Shape14,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = if (isSlotExpanded && rows.isNotEmpty()) 5.dp else 8.dp)
                        ) {
                            SlotHeaderRow(
                                slot = slot,
                                totalCount = rows.size,
                                completedCount = slotModel.completedCount,
                                allSlotDone = allSlotDone,
                                isExpanded = isSlotExpanded,
                                onToggleExpand = {
                                    expandedSlotIds = if (isSlotExpanded) {
                                        expandedSlotIds - slot.id
                                    } else {
                                        expandedSlotIds + slot.id
                                    }
                                },
                                onAddHabit = remember(slot.id, onOpenAddHabitForDay) {
                                    { onOpenAddHabitForDay(slot.id) }
                                }
                            )
                        }
                    }

                    if (isSlotExpanded && rows.isNotEmpty()) {
                        itemsIndexed(
                            items = rows,
                            key = { _, row -> "slot_${slot.id}_habit_${row.habit.id}" },
                            contentType = { _, _ -> "day_habit_row" }
                        ) { index, row ->
                            val isLast = index == rows.lastIndex
                            val habit = row.habit
                            val reminder = uiState.remindersByHabitId[habit.id]
                            val streakInfo = if (vis.showStreaksAndFreezes) streakInfos[habit.id] else null

                            val isMissed = !row.completed && (row.entry?.missed == true)
                            val rowBg = if (row.completed) {
                                adatyColors.checkedCellBg.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                            val rowBorder = when {
                                row.completed -> adatyColors.emeraldAccent.copy(alpha = 0.42f)
                                isMissed -> MaterialTheme.colorScheme.error.copy(alpha = 0.38f)
                                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f)
                            }

                            Surface(
                                shape = Shape14,
                                color = rowBg,
                                shadowElevation = 0.dp,
                                border = BorderStroke(0.8.dp, rowBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = if (isLast) 8.dp else 5.dp)
                            ) {
                                val rowOnTap = remember(habit, onTapHabit) { { onTapHabit(habit) } }
                                val rowOnLongPress = remember(habit, onLongPressHabit) { { onLongPressHabit(habit) } }
                                DayHabitItemRow(
                                    habit = habit,
                                    entry = row.entry,
                                    completed = row.completed,
                                    reminder = reminder,
                                    streakInfo = streakInfo,
                                    onTap = rowOnTap,
                                    onLongPress = rowOnLongPress,
                                    onOpenMenu = if (onDeleteHabitWithScope != null) rowOnLongPress else null
                                )
                            }
                        }
                    }
                }
            }

            // --- Scheduled / Pinned Word Documents for this date ---
            if (uiState.scheduledDocuments.isNotEmpty()) {
                item(key = "day_scheduled_docs_header", contentType = "section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isRtl) "مستندات اليوم" else "Dokumente heute",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                itemsIndexed(
                    items = uiState.scheduledDocuments,
                    key = { _, doc -> "day_doc_${doc.id}" },
                    contentType = { _, _ -> "day_doc_row" }
                ) { idx, doc ->
                    Surface(
                        shape = Shape14,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                        onClick = { onOpenDocument(doc.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (idx == uiState.scheduledDocuments.lastIndex) 10.dp else 5.dp)
                            .testTag("day_doc_card_${doc.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = doc.recurrenceSummary(isRtl),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // --- Section 3: Compact Day Note Button (opens fullscreen rich editor) ---
            if (vis.showDayNoteCard) {
                item(
                    key = "day_note_card",
                    contentType = "day_note_card"
                ) {
                    if (!uiState.isSecondaryLoaded) {
                        DaySecondarySkeletonCard(
                            heightDp = 64,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    } else {
                        RichNoteCard(
                            rawNote = noteDraft,
                            onNoteChange = { noteDraft = it },
                            compactMode = true,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                }
            }

            // --- Section 4: Unified Photos, Audio Notes & Alarms Hub Button ---
            item(
                key = "day_media_alarms_hub_btn",
                contentType = "day_media_alarms_hub_btn"
            ) {
                DayMediaAndAlarmsHubButton(
                    photoCount = uiState.dayPhotos.size,
                    voiceCount = uiState.dayVoiceNotes.size,
                    alarmCount = activeDayReminderCount,
                    onClick = onOpenDayHub,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
        }

        if (confettiTrigger > 0) {
            ConfettiCelebrationOverlay(triggerKey = confettiTrigger)
        }
    }

    numberDialogHabit?.let { habit ->
        NumberHabitDialog(
            habit = habit,
            currentValue = entriesForDay[habit.id]?.numberValue,
            onDismiss = { numberDialogHabit = null },
            onConfirmValue = { value -> onSetNumberHabit(dateIso, habit, value) },
            onSavePresets = { csv -> onUpdatePresets(habit, csv) }
        )
    }

    quickActionHabit?.let { habit ->
        val deleteHandler = onDeleteHabitWithScope
        if (deleteHandler != null) {
            val dateLabel = "${strings.weekdayShort(dateKey.isoDayOfWeek())} ${dateKey.day} ${strings.monthName(dateKey.month)}"
            HabitQuickActionsSheet(
                habit = habit,
                dateLabel = dateLabel,
                onEdit = { onEditHabit(habit) },
                onDeleteWithScope = { recScope ->
                    deleteHandler(habit, dateIso, recScope)
                },
                onDismiss = { quickActionHabit = null }
            )
        }
    }
}

@Composable
private fun DayMediaAndAlarmsHubButton(
    photoCount: Int,
    voiceCount: Int,
    alarmCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    Surface(
        shape = Shape20,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
        ),
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("day_open_media_alarms_hub_btn")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(Shape13)
                    .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = strings.dayHubTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HubCountChip(
                        icon = Icons.Filled.PhotoLibrary,
                        count = photoCount,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    HubCountChip(
                        icon = Icons.Filled.Mic,
                        count = voiceCount,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    HubCountChip(
                        icon = Icons.Filled.Alarm,
                        count = alarmCount,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = strings.dayHubTitle,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun HubCountChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int,
    tint: Color
) {
    Surface(
        shape = ShapePill,
        color = tint.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = count.toString(),
                fontFamily = DisplayFontFamily,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = tint
            )
        }
    }
}

@Composable
private fun DayScoreRing(score: Float) {
    val animatedScore = animateFloatAsState(
        targetValue = score,
        animationSpec = tween(durationMillis = 110),
        label = "day_score_anim"
    )
    Box(
        modifier = Modifier.size(56.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            progress = { animatedScore.value },
            modifier = Modifier.fillMaxSize(),
            strokeWidth = 5.5.dp,
            strokeCap = StrokeCap.Round,
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        )
        Text(
            text = "${(score * 100).roundToInt()}%",
            fontFamily = DisplayFontFamily,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayHabitItemRow(
    habit: HabitEntity,
    entry: DayEntryEntity?,
    completed: Boolean,
    reminder: ReminderEntity?,
    streakInfo: HabitStreakInfo?,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onOpenMenu: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val accent = Color(habit.colorHex)
    val isMissed = !completed && (entry?.missed == true)
    val contentColor = if (completed) adatyColors.checkedCellFg else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            )
            .padding(
                start = 12.dp,
                end = if (onOpenMenu != null) 2.dp else 12.dp,
                top = 6.dp,
                bottom = 6.dp
            )
            .testTag("day_habit_row_${habit.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(Shape11)
                .background(
                    if (completed) adatyColors.emeraldAccent.copy(alpha = 0.18f)
                    else accent.copy(alpha = 0.15f)
                )
                .border(
                    width = 0.85.dp,
                    color = if (completed) adatyColors.emeraldAccent.copy(alpha = 0.55f)
                    else accent.copy(alpha = 0.42f),
                    shape = Shape11
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = habitIconFor(habit.iconKey),
                contentDescription = null,
                tint = if (completed) adatyColors.emeraldAccent else accent,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = habit.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (completed) FontWeight.Bold else FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isMissed) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = strings.habitMissedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            if (reminder != null && reminder.enabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Alarm,
                        contentDescription = null,
                        tint = contentColor.copy(alpha = 0.68f),
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = formatTimeMinutes(reminder.timeMinutes),
                        fontFamily = DisplayFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.68f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        if (streakInfo != null && (streakInfo.currentStreak > 0 || streakInfo.isFrozenToday)) {
            AnimatedFlameBadge(
                info = streakInfo,
                onDarkBackground = adatyColors.isDark
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        if (habit.habitTypeEnum() == HabitType.NUMBER) {
            val valNum = entry?.numberValue
            val badgeText = buildString {
                append(valNum?.let { formatNumberClean(it) } ?: "0")
                habit.targetValue?.let { append("/${formatNumberClean(it)}") }
            }
            Surface(
                shape = Shape10,
                color = if (completed) adatyColors.emeraldAccent.copy(alpha = 0.18f) else accent.copy(alpha = 0.14f),
                border = BorderStroke(
                    width = 0.85.dp,
                    color = if (completed) adatyColors.emeraldAccent.copy(alpha = 0.55f) else accent.copy(alpha = 0.42f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (completed) Icons.Filled.Check else Icons.Filled.Numbers,
                        contentDescription = null,
                        tint = if (completed) adatyColors.emeraldAccent else accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = badgeText,
                        fontFamily = DisplayFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (completed) adatyColors.emeraldAccent else accent,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(Shape10)
                    .background(
                        when {
                            completed -> adatyColors.emeraldAccent
                            isMissed -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.surface
                        }
                    )
                    .border(
                        width = if (completed) 1.dp else 1.5.dp,
                        color = when {
                            completed -> Color.White.copy(alpha = 0.35f)
                            isMissed -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
                        },
                        shape = Shape10
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (completed) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color(0xFF042617),
                        modifier = Modifier.size(16.dp)
                    )
                } else if (isMissed) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.habitMissedLabel,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        if (onOpenMenu != null) {
            IconButton(
                onClick = onOpenMenu,
                modifier = Modifier.testTag("day_habit_menu_${habit.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = strings.habitQuickActionsTitle,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SlotHeaderRow(
    slot: SlotEntity,
    totalCount: Int,
    completedCount: Int,
    allSlotDone: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onAddHabit: () -> Unit
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggleExpand)
            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            .testTag("day_slot_header_${slot.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(16.dp)
                    .clip(CircleShape)
                    .background(
                        if (allSlotDone) adatyColors.emeraldAccent
                        else MaterialTheme.colorScheme.primary
                    )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = if (allSlotDone) adatyColors.emeraldAccent else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = localizedSlotName(slot, strings),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = Shape8,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                border = BorderStroke(
                    width = 0.7.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
                )
            ) {
                Text(
                    text = formatTimeMinutes(slot.timeMinutes),
                    fontFamily = DisplayFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            if (totalCount > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = Shape8,
                    color = if (allSlotDone) {
                        adatyColors.emeraldSoft
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    },
                    border = BorderStroke(
                        width = 0.7.dp,
                        color = if (allSlotDone) {
                            adatyColors.emeraldAccent.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        }
                    )
                ) {
                    Text(
                        text = "$completedCount/$totalCount",
                        fontFamily = DisplayFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (allSlotDone) {
                            adatyColors.emeraldAccent
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = onAddHabit,
            modifier = Modifier.testTag("day_slot_add_${slot.id}")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = strings.addHabitToDay,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Icon(
            imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = if (isExpanded) "Collapse" else "Expand",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(end = 6.dp)
                .size(20.dp)
        )
    }
}
