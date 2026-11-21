package com.example.ui.screens

import android.view.SoundEffectConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.scale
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
import com.example.data.DayGoalsPosition
import com.example.data.GoalEntity
import com.example.data.GoalScope
import com.example.data.HabitEntity
import com.example.data.HabitType
import com.example.data.ReminderEntity
import com.example.data.VoiceNoteEntity
import com.example.localization.LocalAppStrings
import com.example.streak.FlameStatus
import com.example.streak.HabitStreakInfo
import com.example.streak.StreakEngine
import com.example.ui.AdatyUiState
import com.example.ui.components.AnimatedFlameBadge
import com.example.ui.components.ConfettiCelebrationOverlay
import com.example.ui.components.DayTimelineCard
import com.example.ui.components.DayVoiceNotesSection
import com.example.ui.components.FlexibleGoalsHub
import com.example.ui.components.MascotCompanionCard
import com.example.ui.components.NumberHabitDialog
import com.example.ui.components.habitIconFor
import com.example.ui.components.localizedSlotName
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateKey
import com.example.util.MonthKey
import com.example.util.formatNumberClean
import com.example.util.formatTimeMinutes
import kotlin.math.roundToInt

/**
 * Executive Home Dashboard (Default Start Screen):
 * Combines the Executive Hero Summary Card, Today's Habits by Time Slots,
 * the Unified Multi-Horizon Flexible Goals Hub (Day / Week / Month / 3 Months / Year / Custom),
 * Day Note, and Voice Recordings.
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

    val storedNote = uiState.notesByDate[dateIso].orEmpty()
    var noteDraft by remember(dateIso) { mutableStateOf(storedNote) }
    LaunchedEffect(storedNote, dateIso) {
        if (noteDraft != storedNote) noteDraft = storedNote
    }

    var numberDialogHabit by remember { mutableStateOf<HabitEntity?>(null) }

    // Streak & Freeze computation for applicable habits on this day
    val sleepForDay = remember(dateKey, uiState.settings) {
        if (uiState.settings.differentSleepPerDay) {
            uiState.settings.perDaySleep[dateKey.isoDayOfWeek()]?.sleepMinutes
                ?: uiState.settings.defaultSleepMinutes
        } else {
            uiState.settings.defaultSleepMinutes
        }
    }
    val streakInfos = remember(dateKey, applicableHabits, uiState.entriesByDate, uiState.freezes, sleepForDay) {
        applicableHabits.associate { habit ->
            habit.id to StreakEngine.computeHabitStreakInfo(
                habit = habit,
                entriesByDate = uiState.entriesByDate,
                freezes = uiState.freezes,
                referenceDate = dateKey,
                sleepMinutes = sleepForDay
            )
        }
    }
    val topActiveStreak = remember(streakInfos) {
        streakInfos.values.maxOfOrNull { it.currentStreak } ?: 0
    }
    val freezeBudget = remember(dateKey, uiState.habits, uiState.entriesByDate, uiState.freezes, uiState.settings.freezeMode) {
        StreakEngine.computeFreezeBudget(
            monthKey = MonthKey(dateKey.year, dateKey.month),
            habits = uiState.habits,
            entriesByDate = uiState.entriesByDate,
            freezes = uiState.freezes,
            freezeMode = uiState.settings.freezeMode
        )
    }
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
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 240f),
        label = "day_score_anim"
    )

    val heroGradient = Brush.linearGradient(
        colors = listOf(adatyColors.heroStart, adatyColors.heroEnd, adatyColors.heroGlow)
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // --- Executive Hero Header Card ---
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(heroGradient)
                    .testTag("home_hero_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Top Row: Date Switcher + Stats Shortcut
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
                                    tint = Color.White.copy(alpha = 0.9f)
                                )
                            }
                            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = strings.weekdayFull(dateKey.isoDayOfWeek()),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFriday) Color(0xFFFDE047) else Color.White
                                )
                                Text(
                                    text = "${dateKey.day} ${strings.monthName(dateKey.month)} ${dateKey.year}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f)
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
                                    tint = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (dateKey != today) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    onClick = onJumpToday,
                                    modifier = Modifier.testTag("day_today_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Today,
                                            contentDescription = strings.today,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = strings.today,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                onClick = onOpenStats,
                                modifier = Modifier.testTag("home_open_stats_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Insights,
                                        contentDescription = strings.statsOpenButton,
                                        tint = Color(0xFF34D399),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.statsOpenButton,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Row inside Hero: Executive Completion Ring + KPI Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(66.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                progress = { animatedScore },
                                modifier = Modifier.fillMaxSize(),
                                strokeWidth = 6.dp,
                                strokeCap = StrokeCap.Round,
                                color = Color(0xFF34D399),
                                trackColor = Color.White.copy(alpha = 0.18f)
                            )
                            Text(
                                text = "${(animatedScore * 100).roundToInt()}%",
                                fontFamily = DisplayFontFamily,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.dayScoreLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Text(
                                text = if (summary.totalHabits > 0) {
                                    "${summary.completedHabits} ${strings.habitsDoneOf} ${summary.totalHabits}"
                                } else {
                                    strings.noHabitsDay
                                },
                                fontFamily = DisplayFontFamily,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (topActiveStreak > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color.White.copy(alpha = 0.14f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.LocalFireDepartment,
                                                contentDescription = null,
                                                tint = Color(0xFFFBBF24),
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = "$topActiveStreak ${strings.streakDaysUnit}",
                                                fontFamily = DisplayFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AcUnit,
                                            contentDescription = null,
                                            tint = Color(0xFF7DD3FC),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "${freezeBudget.remaining}",
                                            fontFamily = DisplayFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // --- Mascot Companion (contextual only on milestones/risk/bedtime) ---
            MascotCompanionCard(
                mascotState = mascotState,
                freezeBudget = freezeBudget,
                atRiskHabitName = atRiskHabit?.name,
                onManualFreeze = atRiskHabit?.let { habit ->
                    { onManualFreeze(dateIso, habit.id) }
                }
            )

            // --- Day Timeline ---
            DayTimelineCard(
                dateKey = dateKey,
                settings = uiState.settings,
                slots = uiState.slots
            )

            // --- Section 1: Today's Habits (or Goals Hub first if user preferred TOP? Keeping Habits immediately accessible right below Hero!) ---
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
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.todayHabitsSectionTitle,
                        style = MaterialTheme.typography.titleMedium,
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

            if (applicableHabits.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Checklist,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = strings.noHabitsForDayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.noHabitsForDaySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { onOpenAddHabitForDay(uiState.slots.firstOrNull()?.id) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("day_empty_add_habit")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addHabitToDay)
                        }
                    }
                }
            } else {
                uiState.slots.forEach { slot ->
                    val slotHabits = applicableHabits
                        .filter { it.slotId == slot.id }
                        .sortedWith(compareBy({ it.sortOrder }, { it.id }))

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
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
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = formatTimeMinutes(slot.timeMinutes),
                                            fontFamily = DisplayFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            if (slotHabits.isEmpty()) {
                                Text(
                                    text = strings.noHabitsDay,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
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
                                        streakInfo = streakInfo,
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

                OutlinedButton(
                    onClick = { onOpenAddHabitForDay(uiState.slots.firstOrNull()?.id) },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("day_add_habit_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.addHabitToDay, fontWeight = FontWeight.SemiBold)
                }
            }

            // --- Section 2: Unified Multi-Horizon Flexible Goals Hub (Week | Month | 3 Months | Year | Custom | Day) ---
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

            // --- Section 3: Day Note Card ---
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.EditNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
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
                        placeholder = { Text(strings.dayNotePlaceholder) },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("day_note_input")
                    )
                }
            }

            // --- Section 4: Per-Day Voice Recordings ---
            val dayVoiceNotes = uiState.voiceNotesByDate[dateIso].orEmpty()
            DayVoiceNotesSection(
                voiceNotes = dayVoiceNotes,
                onRename = onRenameVoiceNote,
                onDelete = onDeleteVoiceNote
            )

            Spacer(modifier = Modifier.height(84.dp))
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
        targetValue = if (completed) adatyColors.checkedCellBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        label = "habit_cell_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (completed) adatyColors.checkedCellFg else MaterialTheme.colorScheme.onSurface,
        label = "habit_cell_fg"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (completed) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
        label = "habit_scale"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .scale(checkScale)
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
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (completed) Color(0xFF34D399).copy(alpha = 0.22f) else accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = habitIconFor(habit.iconKey),
                    contentDescription = null,
                    tint = if (completed) Color(0xFF34D399) else accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (reminder != null && reminder.enabled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Alarm,
                            contentDescription = null,
                            tint = if (completed) Color.White.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = formatTimeMinutes(reminder.timeMinutes),
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (completed) Color.White.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            if (streakInfo != null && (streakInfo.currentStreak > 0 || streakInfo.isFrozenToday)) {
                AnimatedFlameBadge(
                    info = streakInfo,
                    onDarkBackground = completed
                )
                Spacer(modifier = Modifier.width(6.dp))
            }

            if (habit.habitTypeEnum() == HabitType.NUMBER) {
                val valNum = entry?.numberValue
                val badgeText = buildString {
                    append(valNum?.let { formatNumberClean(it) } ?: "0")
                    habit.targetValue?.let { append(" / ${formatNumberClean(it)}") }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (completed) Color(0xFF34D399).copy(alpha = 0.25f) else accent.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (completed) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = Color(0xFF34D399),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Numbers,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = badgeText,
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (completed) Color.White else accent
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (completed) Color(0xFF10B981) else MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    if (completed) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}
