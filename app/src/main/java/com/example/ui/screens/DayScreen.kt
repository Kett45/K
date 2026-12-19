package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.view.SoundEffectConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.AdatyRepository
import com.example.data.DayEntryEntity
import com.example.data.DayPhotoEntity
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
import com.example.ui.DayUiState
import com.example.ui.components.AnimatedFlameBadge
import com.example.ui.components.ConfettiCelebrationOverlay
import com.example.ui.components.DayCoreSkeletonContent
import com.example.ui.components.DaySecondarySkeletonCard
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
import java.io.File
import kotlin.math.roundToInt

/**
 * Mobile-First Executive Home Dashboard (Default Start Screen):
 * Virtualized LazyColumn for buttery 60/120fps scrolling, precomputed background streaks,
 * compact Hero Card, Today's Habits by Time Slots, Flexible Multi-Horizon Goals Hub,
 * Day Note, and Voice Notes. (The 24h Day Timeline is permanently pinned at the top of the app.)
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
    onManualFreeze: (String, Long) -> Unit = { _, _ -> },
    onCreateCameraPhotoFile: (String) -> File = { File("") },
    onAddCameraPhoto: (String, File) -> Unit = { _, _ -> },
    onAddGalleryPhoto: (String, Uri) -> Unit = { _, _ -> },
    onDeletePhoto: (DayPhotoEntity) -> Unit = {}
) {
    if (!uiState.isCoreLoaded) {
        DayCoreSkeletonContent(
            modifier = Modifier.padding(
                top = if (uiState.settings.visibility.showTopTimelineBar) 68.dp else 0.dp
            )
        )
        return
    }

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    val dateKey = uiState.selectedDate
    val dateIso = dateKey.toIsoString()
    val today = remember { DateKey.today() }
    val isFriday = dateKey.isFriday()

    val entriesForDay = uiState.entriesForDay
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

    val storedNote = uiState.dayNote
    var noteDraft by remember(dateIso) { mutableStateOf(storedNote) }
    LaunchedEffect(storedNote, dateIso) {
        if (noteDraft != storedNote) noteDraft = storedNote
    }

    var numberDialogHabit by remember { mutableStateOf<HabitEntity?>(null) }

    // Precomputed off the UI thread by AdatyViewModel!
    val streakInfos = uiState.selectedDayStreaks
    val topActiveStreak = uiState.topActiveStreak
    val freezeBudget = uiState.selectedDayFreezeBudget
    val vis = uiState.settings.visibility

    val slotRenderModels = remember(uiState.slots, habitsBySlot, entriesForDay) {
        uiState.slots.map { slot ->
            val slotHabits = habitsBySlot[slot.id].orEmpty()
            val completedInSlot = slotHabits.count { h ->
                AdatyRepository.isEntryCompleted(h, entriesForDay[h.id])
            }
            Triple(slot, slotHabits, completedInSlot)
        }
    }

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
    var confettiTrigger by remember { mutableStateOf(0) }
    var confettiBaselineReady by remember(dateIso) { mutableStateOf(false) }
    var lastCelebratedScore by remember(dateIso) { mutableStateOf(summary.score) }
    var lastCelebratedMilestone by remember(dateIso) {
        mutableStateOf(streakInfos.values.mapNotNull { it.milestoneToday }.maxOrNull())
    }
    LaunchedEffect(uiState.isSecondaryLoaded, summary.score, streakInfos) {
        if (!uiState.isSecondaryLoaded) return@LaunchedEffect
        val curMilestone = streakInfos.values.mapNotNull { it.milestoneToday }.maxOrNull()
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

    val dayVoiceNotes = uiState.dayVoiceNotes
    val dayPhotos = uiState.dayPhotos

    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var previewPhoto by remember { mutableStateOf<DayPhotoEntity?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedFile = pendingCameraFile
        if (success && capturedFile != null && capturedFile.exists()) {
            onAddCameraPhoto(dateIso, capturedFile)
        }
        pendingCameraFile = null
    }

    val launchCameraCapture = {
        runCatching {
            val file = onCreateCameraPhotoFile(dateIso)
            pendingCameraFile = file
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            takePictureLauncher.launch(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        }
    }

    val pickGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAddGalleryPhoto(dateIso, uri)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = if (vis.showTopTimelineBar) 82.dp else 14.dp,
                bottom = 92.dp
            )
        ) {
            // --- Luxury Obsidian & Neon Glass Hero Summary Card ---
            if (vis.showDayHeroCard) {
                item(key = "home_hero_card") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        shadowElevation = 0.dp,
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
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
                // Sleek Glassmorphic Single-Row Date + Neon Completion + Clock + Stats Header Card
                item(key = "day_compact_date_bar") {
                    val headerBorderBrush = remember(adatyColors.emeraldAccent) {
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF38BDF8).copy(alpha = 0.45f),
                                Color(0xFF28344E).copy(alpha = 0.70f),
                                adatyColors.emeraldAccent.copy(alpha = 0.45f)
                            )
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 0.dp,
                        border = BorderStroke(1.dp, headerBorderBrush),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("day_compact_date_bar")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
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
                                        tint = MaterialTheme.colorScheme.primary,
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
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                if (summary.totalHabits > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = adatyColors.emeraldSoft,
                                        border = BorderStroke(
                                            width = 0.8.dp,
                                            color = adatyColors.emeraldAccent.copy(alpha = 0.50f)
                                        )
                                    ) {
                                        Text(
                                            text = "${summary.completedHabits}/${summary.totalHabits} • ${(summary.score * 100).roundToInt()}%",
                                            fontFamily = DisplayFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = adatyColors.emeraldAccent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (dateKey != today) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        border = BorderStroke(
                                            width = 0.8.dp,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)
                                        ),
                                        onClick = onJumpToday,
                                        modifier = Modifier.testTag("day_today_button")
                                    ) {
                                        Text(
                                            text = strings.today,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
            if (vis.showMascotCard && uiState.isSecondaryLoaded && mascotState != null && mascotState.mood != MascotMood.HIDDEN) {
                item(key = "mascot_card") {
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
            item(key = "habits_section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 2.dp, end = 2.dp, bottom = 12.dp),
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
                slotRenderModels.forEach { (slot, slotHabits, completedInSlot) ->
                    val allSlotDone = slotHabits.isNotEmpty() && completedInSlot == slotHabits.size
                    item(
                        key = "slot_header_${slot.id}",
                        contentType = if (slotHabits.isEmpty()) "slot_empty_card" else "slot_header"
                    ) {
                        val outerBorderColor = if (allSlotDone) {
                            adatyColors.emeraldAccent.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        }
                        if (slotHabits.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 0.dp,
                                border = BorderStroke(1.dp, outerBorderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SlotHeaderRow(
                                        slot = slot,
                                        totalCount = 0,
                                        completedCount = 0,
                                        allSlotDone = false,
                                        onAddHabit = remember(slot.id, onOpenAddHabitForDay) {
                                            { onOpenAddHabitForDay(slot.id) }
                                        }
                                    )
                                    Text(
                                        text = strings.noHabitsDay,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .slotCardTopCap(
                                        cornerRadius = 22.dp,
                                        strokeWidth = 1.dp,
                                        backgroundColor = MaterialTheme.colorScheme.surface,
                                        borderColor = outerBorderColor
                                    )
                                    .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp)
                            ) {
                                SlotHeaderRow(
                                    slot = slot,
                                    totalCount = slotHabits.size,
                                    completedCount = completedInSlot,
                                    allSlotDone = allSlotDone,
                                    onAddHabit = remember(slot.id, onOpenAddHabitForDay) {
                                        { onOpenAddHabitForDay(slot.id) }
                                    }
                                )
                            }
                        }
                    }

                    if (slotHabits.isNotEmpty()) {
                        itemsIndexed(
                            items = slotHabits,
                            key = { _, habit -> "slot_${slot.id}_habit_${habit.id}" },
                            contentType = { _, _ -> "day_habit_row" }
                        ) { index, habit ->
                            val isFirst = index == 0
                            val isLast = index == slotHabits.lastIndex
                            val outerBorderColor = if (allSlotDone) {
                                adatyColors.emeraldAccent.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                            }
                            val innerBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                            val innerBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)

                            val entry = entriesForDay[habit.id]
                            val reminder = uiState.remindersByHabitId[habit.id]
                            val streakInfo = if (vis.showStreaksAndFreezes) streakInfos[habit.id] else null

                            val onTap = remember(habit, dateIso, onToggleCheckHabit) {
                                {
                                    view.playSoundEffect(SoundEffectConstants.CLICK)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (habit.habitTypeEnum() == HabitType.CHECK) {
                                        onToggleCheckHabit(dateIso, habit)
                                    } else {
                                        numberDialogHabit = habit
                                    }
                                }
                            }
                            val onLongPress = remember(habit, onEditHabit) {
                                { onEditHabit(habit) }
                            }

                            val outerModifier = if (isLast) {
                                Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                                    .slotCardBottomCap(
                                        cornerRadius = 22.dp,
                                        strokeWidth = 1.dp,
                                        backgroundColor = MaterialTheme.colorScheme.surface,
                                        borderColor = outerBorderColor
                                    )
                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .slotCardMiddleSlice(
                                        strokeWidth = 1.dp,
                                        backgroundColor = MaterialTheme.colorScheme.surface,
                                        borderColor = outerBorderColor
                                    )
                                    .padding(horizontal = 12.dp)
                            }

                            val innerModifier = when {
                                isFirst && isLast -> Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(innerBg)
                                    .border(0.85.dp, innerBorder, RoundedCornerShape(16.dp))
                                isFirst -> Modifier
                                    .fillMaxWidth()
                                    .slotCardTopCap(16.dp, 0.85.dp, innerBg, innerBorder)
                                isLast -> Modifier
                                    .fillMaxWidth()
                                    .slotCardBottomCap(16.dp, 0.85.dp, innerBg, innerBorder)
                                else -> Modifier
                                    .fillMaxWidth()
                                    .slotCardMiddleSlice(0.85.dp, innerBg, innerBorder)
                            }

                            Box(modifier = outerModifier) {
                                Column(modifier = innerModifier) {
                                    DayHabitItemRow(
                                        habit = habit,
                                        entry = entry,
                                        reminder = reminder,
                                        streakInfo = streakInfo,
                                        onTap = onTap,
                                        onLongPress = onLongPress
                                    )
                                    if (!isLast) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 56.dp, end = 12.dp),
                                            thickness = 0.65.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // --- Section 2: Unified Multi-Horizon Flexible Goals Hub ---
            if (vis.showGoalsSection) {
                item(key = "flexible_goals_hub") {
                    if (!uiState.isSecondaryLoaded) {
                        DaySecondarySkeletonCard(
                            heightDp = 84,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    } else {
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
                            onOpenWeek = onOpenWeek,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                }
            }

            // --- Section 3: Day Note Card ---
            if (vis.showDayNoteCard) {
                item(key = "day_note_card") {
                    if (!uiState.isSecondaryLoaded) {
                        DaySecondarySkeletonCard(
                            heightDp = 76,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    } else {
                        Surface(
                        shape = RoundedCornerShape(20.dp),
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
            }

            // --- Section 4: Daily Photos Capture & Attachment (Tagesfotos) ---
            item(key = "day_photos_card") {
                if (!uiState.isMediaLoaded) {
                    DaySecondarySkeletonCard(
                        heightDp = 76,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                } else {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 0.dp,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("day_photos_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.PhotoCamera,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Tagesfotos (${dayPhotos.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            launchCameraCapture()
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("day_photo_camera_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoCamera,
                                        contentDescription = "Kamera",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Kamera", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        pickGalleryLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("day_photo_gallery_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoLibrary,
                                        contentDescription = "Galerie",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Galerie", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (dayPhotos.isEmpty()) {
                            Text(
                                text = "Halte besondere Momente oder Fortschritte dieses Tages per Kamera oder Galerie fest.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                dayPhotos.forEach { photo ->
                                    androidx.compose.runtime.key(photo.id) {
                                        Box(
                                            modifier = Modifier
                                                .size(92.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .border(
                                                    width = 1.2.dp,
                                                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f),
                                                    shape = RoundedCornerShape(14.dp)
                                                )
                                                .clickable { previewPhoto = photo }
                                                .testTag("day_photo_thumb_${photo.id}")
                                        ) {
                                            LocalPhotoThumbnail(
                                                filePath = photo.filePath,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = Color.Black.copy(alpha = 0.65f),
                                                onClick = { onDeletePhoto(photo) },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(24.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Delete,
                                                        contentDescription = strings.delete,
                                                        tint = Color(0xFFFF5252),
                                                        modifier = Modifier.size(13.dp)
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
                }
            }

            // --- Section 5: Per-Day Voice Recordings ---
            if (vis.showVoiceNotesSection) {
                item(key = "day_voice_notes") {
                    if (!uiState.isMediaLoaded) {
                        DaySecondarySkeletonCard(
                            heightDp = 64,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    } else {
                        DayVoiceNotesSection(
                            voiceNotes = dayVoiceNotes,
                            onRename = onRenameVoiceNote,
                            onDelete = onDeleteVoiceNote,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                }
            }
        }

        ConfettiCelebrationOverlay(triggerKey = confettiTrigger)
    }

    previewPhoto?.let { photo ->
        FullScreenPhotoDialog(
            photo = photo,
            onDismiss = { previewPhoto = null },
            onDelete = {
                onDeletePhoto(photo)
                previewPhoto = null
            }
        )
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

    val bgColor = if (completed) adatyColors.checkedCellBg.copy(alpha = 0.65f) else Color.Transparent
    val contentColor = if (completed) adatyColors.checkedCellFg else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("day_habit_row_${habit.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Neon Squircle Icon Badge
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    if (completed) adatyColors.emeraldAccent.copy(alpha = 0.18f)
                    else accent.copy(alpha = 0.15f)
                )
                .border(
                    width = 0.85.dp,
                    color = if (completed) adatyColors.emeraldAccent.copy(alpha = 0.55f)
                    else accent.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(11.dp)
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
                shape = RoundedCornerShape(10.dp),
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
            // Interactive Neon Checkmark Squircle Button
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (completed) adatyColors.emeraldAccent
                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                    )
                    .border(
                        width = if (completed) 1.dp else 1.5.dp,
                        color = if (completed) Color.White.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(10.dp)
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
                }
            }
        }
    }
}

@Composable
private fun SlotHeaderRow(
    slot: com.example.data.SlotEntity,
    totalCount: Int,
    completedCount: Int,
    allSlotDone: Boolean,
    onAddHabit: () -> Unit
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current

    Row(
        modifier = Modifier.fillMaxWidth(),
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
                    .height(18.dp)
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
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = localizedSlotName(slot, strings),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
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
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            if (totalCount > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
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
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            ),
            onClick = onAddHabit,
            modifier = Modifier.size(30.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = strings.addHabitToDay,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private fun Modifier.slotCardTopCap(
    cornerRadius: Dp,
    strokeWidth: Dp,
    backgroundColor: Color,
    borderColor: Color
): Modifier = this
    .clip(RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius))
    .background(backgroundColor)
    .drawWithCache {
        val strokePx = strokeWidth.toPx()
        val half = strokePx / 2f
        val r = cornerRadius.toPx().coerceAtMost(minOf(size.width / 2f, size.height))
        val path = Path().apply {
            moveTo(half, size.height)
            lineTo(half, r)
            arcTo(Rect(half, half, r * 2f - half, r * 2f - half), 180f, 90f, false)
            lineTo(size.width - r, half)
            arcTo(Rect(size.width - r * 2f + half, half, size.width - half, r * 2f - half), 270f, 90f, false)
            lineTo(size.width - half, size.height)
        }
        onDrawBehind {
            drawPath(path = path, color = borderColor, style = Stroke(width = strokePx))
        }
    }

private fun Modifier.slotCardMiddleSlice(
    strokeWidth: Dp,
    backgroundColor: Color,
    borderColor: Color
): Modifier = this
    .background(backgroundColor)
    .drawBehind {
        val strokePx = strokeWidth.toPx()
        val half = strokePx / 2f
        drawLine(
            color = borderColor,
            start = Offset(half, 0f),
            end = Offset(half, size.height),
            strokeWidth = strokePx
        )
        drawLine(
            color = borderColor,
            start = Offset(size.width - half, 0f),
            end = Offset(size.width - half, size.height),
            strokeWidth = strokePx
        )
    }

private fun Modifier.slotCardBottomCap(
    cornerRadius: Dp,
    strokeWidth: Dp,
    backgroundColor: Color,
    borderColor: Color
): Modifier = this
    .clip(RoundedCornerShape(bottomStart = cornerRadius, bottomEnd = cornerRadius))
    .background(backgroundColor)
    .drawWithCache {
        val strokePx = strokeWidth.toPx()
        val half = strokePx / 2f
        val r = cornerRadius.toPx().coerceAtMost(minOf(size.width / 2f, size.height))
        val path = Path().apply {
            moveTo(half, 0f)
            lineTo(half, size.height - r)
            arcTo(
                Rect(half, size.height - r * 2f + half, r * 2f - half, size.height - half),
                180f,
                -90f,
                false
            )
            lineTo(size.width - r, size.height - half)
            arcTo(
                Rect(size.width - r * 2f + half, size.height - r * 2f + half, size.width - half, size.height - half),
                90f,
                -90f,
                false
            )
            lineTo(size.width - half, 0f)
        }
        onDrawBehind {
            drawPath(path = path, color = borderColor, style = Stroke(width = strokePx))
        }
    }
