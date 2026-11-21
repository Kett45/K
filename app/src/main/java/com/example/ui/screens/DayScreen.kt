package com.example.ui.screens

import android.view.SoundEffectConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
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
import com.example.ui.components.CompactGoalsSection
import com.example.ui.components.ConfettiCelebrationOverlay
import com.example.ui.components.DayTimelineCard
import com.example.ui.components.DayVoiceNotesSection
import com.example.ui.components.MascotCompanionCard
import com.example.ui.components.NumberHabitDialog
import com.example.ui.components.habitIconFor
import com.example.ui.components.localizedSlotName
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey
import com.example.util.formatNumberClean
import com.example.util.formatTimeMinutes
import kotlin.math.roundToInt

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
    onAddDayGoal: (String) -> Unit,
    onToggleGoal: (GoalEntity) -> Unit,
    onEditGoal: (GoalEntity, String) -> Unit,
    onDeleteGoal: (GoalEntity) -> Unit,
    onMoveGoal: (List<GoalEntity>, Int, Int) -> Unit,
    onLinkGoal: (GoalEntity, Long?) -> Unit,
    onAddWeekGoal: (String, String) -> Unit = { _, _ -> },
    onCarryOverWeekGoals: (String, String) -> Unit = { _, _ -> },
    onManualFreeze: (String, Long) -> Unit = { _, _ -> }
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    val dateKey = uiState.selectedDate
    val dateIso = dateKey.toIsoString()
    val weekKey = remember(dateKey) { dateKey.toIsoWeekKey() }
    val isFriday = dateKey.isFriday()

    val entriesForDay = uiState.entriesByDate[dateIso].orEmpty()
    val summary = remember(dateIso, uiState.habits, entriesForDay) {
        AdatyRepository.computeDaySummary(dateIso, uiState.habits, entriesForDay)
    }

    val dayGoals = remember(uiState.goals, dateIso) {
        uiState.goals.filter { it.scope == GoalScope.DAY.name && it.periodKey == dateIso }
    }
    val weekGoalsForLinking = remember(uiState.goals, weekKey) {
        uiState.goals.filter { it.scope == GoalScope.WEEK.name && it.periodKey == weekKey }
    }
    val weekNumber = remember(weekKey) { DateGridHelper.weekNumberFromKey(weekKey) }
    val prevWeekKey = remember(weekKey) { DateGridHelper.shiftWeekKey(weekKey, -1) }
    val prevWeekUnfinished = remember(uiState.goals, prevWeekKey) {
        uiState.goals.count { it.scope == GoalScope.WEEK.name && it.periodKey == prevWeekKey && !it.done }
    }
    val currentMonthKey = remember(dateKey) { dateKey.toMonthKey() }
    val monthGoalsForLinking = remember(uiState.goals, currentMonthKey) {
        uiState.goals.filter { it.scope == GoalScope.MONTH.name && it.periodKey == currentMonthKey }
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

    // Trigger lightweight confetti burst on Perfect Day (100%) or Milestone reached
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
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 260f),
        label = "day_score_anim"
    )

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // --- Day Header & Score Card ---
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isFriday) adatyColors.fridayBg else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.dp,
                color = if (isFriday) adatyColors.fridayBorder else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = { onShiftDate(-1) },
                        modifier = Modifier.testTag("day_prev_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev day")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = strings.weekdayFull(dateKey.isoDayOfWeek()),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isFriday) adatyColors.fridayText else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${dateKey.day} ${strings.monthName(dateKey.month)} ${dateKey.year}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onShiftDate(1) },
                        modifier = Modifier.testTag("day_next_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
                    }
                }

                // Day Score Ring
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (dateKey != DateKey.today()) {
                        IconButton(
                            onClick = onJumpToday,
                            modifier = Modifier.testTag("day_today_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Today,
                                contentDescription = strings.today,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Box(
                        modifier = Modifier.size(54.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            progress = { animatedScore },
                            modifier = Modifier.fillMaxSize(),
                            strokeWidth = 5.dp,
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Text(
                            text = "${(animatedScore * 100).roundToInt()}%",
                            fontFamily = FredokaFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // --- Mascot Companion (appears only on progress, milestones, freeze, worry, or near bedtime) ---
        MascotCompanionCard(
            mascotState = mascotState,
            freezeBudget = freezeBudget,
            atRiskHabitName = atRiskHabit?.name,
            onManualFreeze = atRiskHabit?.let { habit ->
                { onManualFreeze(dateIso, habit.id) }
            }
        )

        // --- Day Timeline (24h sleep/passed/awake shading + current arrow + slots) ---
        DayTimelineCard(
            dateKey = dateKey,
            settings = uiState.settings,
            slots = uiState.slots
        )

        // Day Goals (ABOVE habits if configured)
        if (uiState.settings.dayGoalsPosition == DayGoalsPosition.TOP) {
            CompactGoalsSection(
                title = strings.dayGoals,
                goals = dayGoals,
                allGoals = uiState.goals,
                availableParentGoals = weekGoalsForLinking,
                collapsible = false,
                initiallyExpanded = true,
                onAddGoal = onAddDayGoal,
                onToggleGoal = onToggleGoal,
                onEditGoal = onEditGoal,
                onDeleteGoal = onDeleteGoal,
                onMoveGoal = { from, to -> onMoveGoal(dayGoals, from, to) },
                onLinkGoal = onLinkGoal,
                sectionTag = "day_goals_section"
            )
        }

        // --- Day Slots & Habits ---
        if (applicableHabits.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_mascot_happy_1795128094284),
                        contentDescription = null,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.Crop
                    )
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
                        modifier = Modifier.testTag("day_empty_add_habit")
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
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Slot Header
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
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = formatTimeMinutes(slot.timeMinutes),
                                    fontFamily = FredokaFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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

            // Add habit to this day button
            OutlinedButton(
                onClick = { onOpenAddHabitForDay(uiState.slots.firstOrNull()?.id) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("day_add_habit_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.addHabitToDay)
            }
        }

        // Day Goals (BELOW habits if configured)
        if (uiState.settings.dayGoalsPosition == DayGoalsPosition.BOTTOM) {
            CompactGoalsSection(
                title = strings.dayGoals,
                goals = dayGoals,
                allGoals = uiState.goals,
                availableParentGoals = weekGoalsForLinking,
                collapsible = false,
                initiallyExpanded = true,
                onAddGoal = onAddDayGoal,
                onToggleGoal = onToggleGoal,
                onEditGoal = onEditGoal,
                onDeleteGoal = onDeleteGoal,
                onMoveGoal = { from, to -> onMoveGoal(dayGoals, from, to) },
                onLinkGoal = onLinkGoal,
                sectionTag = "day_goals_section"
            )
        }

        // --- Slim Collapsible This Week's Goals Section ---
        CompactGoalsSection(
            title = "${strings.thisWeekGoals} (${strings.weekShort} $weekNumber)",
            goals = weekGoalsForLinking,
            allGoals = uiState.goals,
            availableParentGoals = monthGoalsForLinking,
            previousUnfinishedCount = prevWeekUnfinished,
            collapsible = true,
            initiallyExpanded = false,
            onAddGoal = { text -> onAddWeekGoal(weekKey, text) },
            onToggleGoal = onToggleGoal,
            onEditGoal = onEditGoal,
            onDeleteGoal = onDeleteGoal,
            onMoveGoal = { from, to -> onMoveGoal(weekGoalsForLinking, from, to) },
            onLinkGoal = onLinkGoal,
            onCarryOver = { onCarryOverWeekGoals(prevWeekKey, weekKey) },
            sectionTag = "day_week_goals_section"
        )

        // --- Day Note Card ---
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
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
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("day_note_input")
                )
            }
        }

        // --- Per-Day Voice Recordings ---
        val dayVoiceNotes = uiState.voiceNotesByDate[dateIso].orEmpty()
        DayVoiceNotesSection(
            voiceNotes = dayVoiceNotes,
            onRename = onRenameVoiceNote,
            onDelete = onDeleteVoiceNote
        )

        Spacer(modifier = Modifier.height(72.dp))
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

    // PRD: tap check habit = cell fills black with a check!
    val bgColor by animateColorAsState(
        targetValue = if (completed) adatyColors.checkedCellBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        label = "habit_cell_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (completed) adatyColors.checkedCellFg else MaterialTheme.colorScheme.onSurface,
        label = "habit_cell_fg"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (completed) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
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
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left icon badge
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (completed) Color.White.copy(alpha = 0.16f) else accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = habitIconFor(habit.iconKey),
                    contentDescription = null,
                    tint = if (completed) Color.White else accent,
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
                            fontFamily = FredokaFontFamily,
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
                    color = if (completed) Color.White.copy(alpha = 0.2f) else accent.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (completed) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = Color.White,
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
                            fontFamily = FredokaFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (completed) Color.White else accent
                        )
                    }
                }
            } else {
                // Crisp checkmark circle
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (completed) Color.White else Color.Transparent)
                        .then(
                            if (!completed) Modifier.background(MaterialTheme.colorScheme.surface)
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (completed) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = adatyColors.checkedCellBg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
