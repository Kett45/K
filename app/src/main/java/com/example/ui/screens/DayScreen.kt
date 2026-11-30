package com.example.ui.screens

import android.view.SoundEffectConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdatyRepository
import com.example.data.DayEntryEntity
import com.example.data.GoalEntity
import com.example.data.GoalScope
import com.example.data.HabitEntity
import com.example.data.HabitType
import com.example.data.ReminderEntity
import com.example.data.VoiceNoteEntity
import com.example.localization.LocalAppStrings
import com.example.streak.FlameStatus
import com.example.streak.HabitStreakInfo
import com.example.streak.MascotMood
import com.example.streak.StreakEngine
import com.example.ui.AdatyUiState
import com.example.ui.components.AnimatedFlameBadge
import com.example.ui.components.ConfettiCelebrationOverlay
import com.example.ui.components.DayVoiceNotesSection
import com.example.ui.components.FlexibleGoalsHub
import com.example.ui.components.MascotCompanionCard
import com.example.ui.components.NumberHabitDialog
import com.example.ui.components.habitIconFor
import com.example.ui.components.localizedSlotName
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateKey
import com.example.util.formatNumberClean
import com.example.util.formatTimeMinutes
import kotlin.math.roundToInt

/**
 * Mobile-First Executive Home Dashboard (Default Start Screen):
 * Virtualized LazyColumn for buttery 60/120fps scrolling, precomputed background streaks,
 * compact Hero Card, Today's Habits by Time Slots, Flexible Multi-Horizon Goals Hub,
 * Day Note, and Voice Notes. (The 24h Day Timeline is permanently pinned at the top of the app.)
 */
@Composable
fun DayScreen(
    uiState: AdatyUiState,
    onShiftDate: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onToggleCheckHabit: (String, HabitEntity) -> Unit,
    onSetNumberHabit: (String, HabitEntity, Double?) -> Unit,
    onUpdatePresets: (HabitEntity, String) -> Unit,
    onOpenAddHabitForDay: (Long?) -> Unit,
    onEditHabit: (HabitEntity) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onRenameVoiceNote: (VoiceNoteEntity, String) -> Unit,
    onDeleteVoiceNote: (VoiceNoteEntity) -> Unit,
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
    onManualFreeze: (String, Long) -> Unit = { _, _ -> }
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    val dateKey = uiState.selectedDate
    val dateIso = dateKey.toIsoString()
    val today = remember { DateKey.today() }
    val isFriday = dateKey.isFriday()

    val entriesForDay = uiState.entriesByDate[dateIso].orEmpty()
    val summary = remember(dateIso, uiState.habits, entriesForDay) {
        AdatyRepository.computeDaySummary(dateIso, uiState.habits, entriesForDay)
    }

    val applicableHabits = remember(dateIso, uiState.habits) {
        uiState.habits.filter { it.appliesToDate(dateIso) }
    }

    val habitsBySlot = remember(uiState.slots, applicableHabits) {
        uiState.slots.associate { slot ->
            slot.id to applicableHabits
                .filter { it.slotId == slot.id }
                .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        }
    }

    val storedNote = uiState.notesByDate[dateIso].orEmpty()
    var noteDraft by remember(dateIso) { mutableStateOf(storedNote) }
    LaunchedEffect(storedNote, dateIso) {
        if (noteDraft != storedNote) noteDraft = storedNote
    }

    var numberDialogHabit by remember { mutableStateOf<HabitEntity?>(null) }

    // Precomputed off the UI thread by AdatyViewModel!
    val streakInfos = uiState.selectedDayStreaks
    val topActiveStreak = uiState.topActiveStreak
    val freezeBudget = uiState.selectedDayFreezeBudget

    val mascotState = remember(dateKey, summary, streakInfos, uiState.settings, strings) {
        StreakEngine.computeMascotState(
            dateKey = dateKey,
            dayTotalHabits = summary.totalHabits,
            dayCompletedHabits = summary.completedHabits,
            streakInfos = streakInfos,
            settings = uiState.settings,
            strings = strings
        )
    }
    val atRiskHabit = remember(applicableHabits, streakInfos) {
        applicableHabits.firstOrNull { h ->
            val st = streakInfos[h.id]
            st != null && st.status == FlameStatus.AT_RISK && !st.isFrozenToday
        }
    }

    // Trigger confetti on Perfect Day (100%) or Milestone reached
    var confettiTrigger by remember { mutableStateOf(0) }
    var lastCelebratedScore by remember(dateIso) { mutableStateOf(summary.score) }
    var lastCelebratedMilestone by remember(dateIso) {
        mutableStateOf(streakInfos.values.mapNotNull { it.milestoneToday }.maxOrNull())
    }
    LaunchedEffect(summary.score, streakInfos) {
        val hitPerfect = summary.totalHabits > 0 && summary.score >= 1f && lastCelebratedScore < 1f
        val curMilestone = streakInfos.values.mapNotNull { it.milestoneToday }.maxOrNull()
        val hitNewMilestone = curMilestone != null && curMilestone != lastCelebratedMilestone
        if (hitPerfect || hitNewMilestone) {
            confettiTrigger++
        }
        lastCelebratedScore = summary.score
        lastCelebratedMilestone = curMilestone
    }

    val animatedScore by animateFloatAsState(
        targetValue = summary.score,
        animationSpec = tween(durationMillis = 220),
        label = "day_score_anim"
    )

    val heroGradient = remember(adatyColors.heroStart, adatyColors.heroEnd, adatyColors.heroGlow) {
        Brush.linearGradient(
            colors = listOf(adatyColors.heroStart, adatyColors.heroEnd, adatyColors.heroGlow)
        )
    }

    val dayVoiceNotes = uiState.voiceNotesByDate[dateIso].orEmpty()
    val vis = uiState.settings.visibility

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = if (vis.showTopTimelineBar) 82.dp else 14.dp,
                bottom = 104.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // --- Soft Warm Paper Hero Summary Card (no heavy dark gradient blocks!) ---
            if (vis.showDayHeroCard) {
                item(key = "home_hero_card") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        shadowElevation = 1.dp,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(heroGradient)
                            .testTag("home_hero_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Top Row: Date Switcher + Calm Pill Actions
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
                                            shape = RoundedCornerShape(12.dp),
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
                                        shape = RoundedCornerShape(12.dp),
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

                            // Calm Score Ring + Metrics Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(56.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        progress = { animatedScore },
                                        modifier = Modifier.fillMaxSize(),
                                        strokeWidth = 5.5.dp,
                                        strokeCap = StrokeCap.Round,
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                    )
                                    Text(
                                        text = "${(animatedScore * 100).roundToInt()}%",
                                        fontFamily = DisplayFontFamily,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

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
                                                    shape = RoundedCornerShape(999.dp),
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
                                                shape = RoundedCornerShape(999.dp),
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
                // Sleek single-row Date + Completion + Clock + Stats Header Bar (borderless soft depth)
                item(key = "day_compact_date_bar") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 0.5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("day_compact_date_bar")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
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
                                        .size(32.dp)
                                        .testTag("day_prev_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = "Prev day",
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Text(
                                    text = "${strings.weekdayShort(dateKey.isoDayOfWeek())}، ${dateKey.day} ${strings.monthName(dateKey.month)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFriday) adatyColors.fridayText else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                IconButton(
                                    onClick = { onShiftDate(1) },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("day_next_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Next day",
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                if (summary.totalHabits > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = adatyColors.emeraldSoft
                                    ) {
                                        Text(
                                            text = "${summary.completedHabits}/${summary.totalHabits} • ${(summary.score * 100).roundToInt()}%",
                                            fontFamily = DisplayFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = adatyColors.emeraldAccent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (dateKey != today) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        onClick = onJumpToday,
                                        modifier = Modifier.testTag("day_today_button")
                                    ) {
                                        Text(
                                            text = strings.today,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onOpenClock,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("home_open_clock_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Alarm,
                                        contentDescription = strings.clockHubTitle,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onOpenStats,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("home_open_stats_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Insights,
                                        contentDescription = strings.statsOpenButton,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- Mascot Companion (only rendered when enabled & active) ---
            if (vis.showMascotCard && mascotState.mood != MascotMood.HIDDEN) {
                item(key = "mascot_card") {
                    MascotCompanionCard(
                        mascotState = mascotState,
                        freezeBudget = freezeBudget,
                        atRiskHabitName = atRiskHabit?.name,
                        onManualFreeze = atRiskHabit?.let { habit ->
                            { onManualFreeze(dateIso, habit.id) }
                        }
                    )
                }
            }

            // --- Section 1 Header: Today's Habits ---
            item(key = "habits_section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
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
                item(key = "habits_empty_card") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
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
                                    .clip(RoundedCornerShape(13.dp))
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
                                shape = RoundedCornerShape(12.dp),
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
                items(items = uiState.slots, key = { "slot_${it.id}" }) { slot ->
                    val slotHabits = habitsBySlot[slot.id].orEmpty()

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = localizedSlotName(slot, strings),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                    ) {
                                        Text(
                                            text = formatTimeMinutes(slot.timeMinutes),
                                            fontFamily = DisplayFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onOpenAddHabitForDay(slot.id) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = strings.addHabitToDay,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (slotHabits.isEmpty()) {
                                Text(
                                    text = strings.noHabitsDay,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            } else {
                                slotHabits.forEach { habit ->
                                    val entry = entriesForDay[habit.id]
                                    val reminder = uiState.remindersByHabitId[habit.id]
                                    val streakInfo = streakInfos[habit.id]
                                    DayHabitItemRow(
                                        habit = habit,
                                        entry = entry,
                                        reminder = reminder,
                                        streakInfo = if (vis.showStreaksAndFreezes) streakInfo else null,
                                        onTap = {
                                            view.playSoundEffect(SoundEffectConstants.CLICK)
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (habit.habitTypeEnum() == HabitType.CHECK) {
                                                onToggleCheckHabit(dateIso, habit)
                                            } else {
                                                numberDialogHabit = habit
                                            }
                                        },
                                        onLongPress = { onEditHabit(habit) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- Section 2: Unified Multi-Horizon Flexible Goals Hub ---
            if (vis.showGoalsSection) {
                item(key = "flexible_goals_hub") {
                    FlexibleGoalsHub(
                        referenceDate = dateKey,
                        allGoals = uiState.goals,
                        onAddGoal = onAddGoal,
                        onToggleGoal = onToggleGoal,
                        onUpdateGoal = onUpdateGoal,
                        onDeleteGoal = onDeleteGoal,
                        onMoveGoal = onMoveGoal,
                        onLinkGoal = onLinkGoal,
                        onCarryOver = onCarryOverGoals,
                        onOpenWeek = onOpenWeek
                    )
                }
            }

            // --- Section 3: Day Note Card ---
            if (vis.showDayNoteCard) {
                item(key = "day_note_card") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.EditNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = strings.dayNoteTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedTextField(
                                value = noteDraft,
                                onValueChange = {
                                    noteDraft = it
                                    onSaveNote(dateIso, it)
                                },
                                placeholder = {
                                    Text(
                                        text = strings.dayNotePlaceholder,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                textStyle = MaterialTheme.typography.bodyMedium,
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("day_note_input")
                            )
                        }
                    }
                }
            }

            // --- Section 4: Per-Day Voice Recordings ---
            if (vis.showVoiceNotesSection) {
                item(key = "day_voice_notes") {
                    DayVoiceNotesSection(
                        voiceNotes = dayVoiceNotes,
                        onRename = onRenameVoiceNote,
                        onDelete = onDeleteVoiceNote
                    )
                }
            }
        }

        ConfettiCelebrationOverlay(triggerKey = confettiTrigger)
    }

    // Number Habit Chooser Dialog
    numberDialogHabit?.let { habit ->
        NumberHabitDialog(
            habit = habit,
            currentValue = entriesForDay[habit.id]?.numberValue,
            onDismiss = { numberDialogHabit = null },
            onConfirmValue = { value -> onSetNumberHabit(dateIso, habit, value) },
            onSavePresets = { csv -> onUpdatePresets(habit, csv) }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayHabitItemRow(
    habit: HabitEntity,
    entry: DayEntryEntity?,
    reminder: ReminderEntity?,
    streakInfo: HabitStreakInfo?,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val adatyColors = LocalAdatyColors.current
    val completed = AdatyRepository.isEntryCompleted(habit, entry)
    val accent = Color(habit.colorHex)

    val bgColor by animateColorAsState(
        targetValue = if (completed) adatyColors.checkedCellBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        animationSpec = tween(160),
        label = "habit_cell_bg"
    )
    val contentColor = if (completed) adatyColors.checkedCellFg else MaterialTheme.colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            )
            .testTag("day_habit_row_${habit.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (completed) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else accent.copy(alpha = 0.12f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = habitIconFor(habit.iconKey),
                    contentDescription = null,
                    tint = if (completed) MaterialTheme.colorScheme.primary else accent,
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
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (reminder != null && reminder.enabled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Alarm,
                            contentDescription = null,
                            tint = contentColor.copy(alpha = 0.65f),
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = formatTimeMinutes(reminder.timeMinutes),
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.65f)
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
                    shape = RoundedCornerShape(10.dp),
                    color = if (completed) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else accent.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (completed) Icons.Filled.Check else Icons.Filled.Numbers,
                            contentDescription = null,
                            tint = if (completed) MaterialTheme.colorScheme.primary else accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = badgeText,
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (completed) MaterialTheme.colorScheme.primary else accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                        .then(
                            if (!completed) Modifier.border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                shape = CircleShape
                            ) else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (completed) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
