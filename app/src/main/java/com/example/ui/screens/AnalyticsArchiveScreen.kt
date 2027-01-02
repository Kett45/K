package com.example.ui.screens

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.AdatyRepository
import com.example.data.AppLanguage
import com.example.data.DayPhotoEntity
import com.example.data.HabitEntity
import com.example.data.HabitType
import com.example.data.VoiceNoteEntity
import com.example.localization.LocalAppStrings
import com.example.ui.AnalyticsUiState
import com.example.ui.components.ScreenContentSkeleton
import com.example.ui.components.TimelineDayDot
import com.example.ui.components.TimelineRangeSliderCard
import com.example.ui.components.TimelineZoomLevel
import com.example.ui.components.HabitSymbol
import com.example.ui.components.habitIconFor
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateKey
import com.example.util.MediaShareHelper
import com.example.util.formatNumberClean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// Shared constant shapes to avoid per-item allocations during scroll
private val AnalyticsShape22 = RoundedCornerShape(22.dp)
private val AnalyticsShape20 = RoundedCornerShape(20.dp)
private val AnalyticsShape14 = RoundedCornerShape(14.dp)
private val AnalyticsShape12 = RoundedCornerShape(12.dp)
private val AnalyticsShape11 = RoundedCornerShape(11.dp)
private val AnalyticsShape10 = RoundedCornerShape(10.dp)
private val AnalyticsShape9 = RoundedCornerShape(9.dp)

private val AnalyticsTimeFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm", Locale.GERMANY)
}

private fun formatTimeHhMm(epochMs: Long): String =
    AnalyticsTimeFormatter.get()?.format(Date(epochMs)).orEmpty()

private enum class AnalyticsTab(val labelDe: String) {
    DAYS("Tage & Verlauf"),
    HABITS("Gewohnheiten"),
    PHOTOS("Fotos"),
    RECORDINGS("Aufnahmen")
}

@Immutable
private data class DayActivityArchiveItem(
    val dateKey: DateKey,
    val dateIso: String,
    val totalHabits: Int,
    val completedHabits: Int,
    val score: Float,
    val completedHabitList: List<Pair<HabitEntity, Double?>>,
    val noteText: String,
    val photos: List<DayPhotoEntity>,
    val voiceNotes: List<VoiceNoteEntity>
)

@Immutable
private data class HabitRangeSummaryItem(
    val habit: HabitEntity,
    val applicableDays: Int,
    val completedCount: Int,
    val completionRatio: Float,
    val totalNumberSum: Double
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun AnalyticsArchiveScreen(
    uiState: AnalyticsUiState,
    onBack: () -> Unit,
    onOpenDay: (DateKey) -> Unit,
    onRenamePhoto: (DayPhotoEntity, String) -> Unit,
    onDeletePhoto: (DayPhotoEntity) -> Unit,
    onRenameVoiceNote: (VoiceNoteEntity, String) -> Unit,
    onDeleteVoiceNote: (VoiceNoteEntity) -> Unit,
    onExportZipRange: (start: DateKey, end: DateKey, isAllTime: Boolean, onDone: () -> Unit) -> Unit = { _, _, _, onDone -> onDone() },
    onCopyForAiRange: (start: DateKey, end: DateKey, isAllTime: Boolean, onDone: () -> Unit) -> Unit = { _, _, _, onDone -> onDone() }
) {
    BackHandler(onBack = onBack)

    if (!uiState.isLoaded) {
        ScreenContentSkeleton(cardHeights = listOf(52, 64, 140, 140))
        return
    }

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isAr = strings.language == AppLanguage.AR
    val adatyColors = LocalAdatyColors.current

    // Dynamic "today" that automatically refreshes whenever the user reopens/resumes the app
    var today by remember { mutableStateOf(DateKey.today()) }
    LifecycleResumeEffect(Unit) {
        val currentToday = DateKey.today()
        if (currentToday != today) {
            today = currentToday
        }
        onPauseOrDispose { }
    }

    // Discover the real earliest recorded date strictly from actual data (no hardcoded dates)
    val earliestRecordedDate = remember(
        uiState.entriesByDate.keys,
        uiState.notesByDate.keys,
        uiState.photosByDate.keys,
        uiState.voiceNotesByDate.keys,
        uiState.habits,
        today
    ) {
        val candidates = buildList {
            addAll(uiState.entriesByDate.keys)
            addAll(uiState.notesByDate.keys)
            addAll(uiState.photosByDate.keys)
            addAll(uiState.voiceNotesByDate.keys)
            uiState.habits.mapTo(this) { it.startDate }
        }.filter { it.length == 10 }
        val minIso = candidates.minOrNull()
        val parsed = minIso?.let { runCatching { DateKey.parse(it) }.getOrNull() }
        if (parsed != null && parsed <= today) parsed else today
    }

    var isAllTime by remember { mutableStateOf(true) }
    var zoomLevel by remember { mutableStateOf(TimelineZoomLevel.ALL) }
    var customStartDate by remember(earliestRecordedDate) { mutableStateOf(earliestRecordedDate) }
    var customEndDate by remember(today) { mutableStateOf(today) }
    var activeTab by remember { mutableStateOf(AnalyticsTab.DAYS) }
    var sortNewestFirst by remember { mutableStateOf(true) }

    var isExportingZip by remember { mutableStateOf(false) }
    var isCopyingAi by remember { mutableStateOf(false) }

    var previewPhoto by remember { mutableStateOf<DayPhotoEntity?>(null) }
    var renamingPhoto by remember { mutableStateOf<DayPhotoEntity?>(null) }
    var renamingVoice by remember { mutableStateOf<VoiceNoteEntity?>(null) }

    var voicePlaybackSpeed by remember { mutableFloatStateOf(1.0f) }
    var isMediaSelectMode by remember { mutableStateOf(false) }
    var selectedPhotoIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedVoiceIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    // Effective date range: when isAllTime is active, strictly spans [earliestRecordedDate..today]
    val (effectiveStart, effectiveEnd) = remember(
        isAllTime,
        customStartDate,
        customEndDate,
        earliestRecordedDate,
        today
    ) {
        if (isAllTime) {
            earliestRecordedDate to today
        } else {
            val s = customStartDate.coerceIn(earliestRecordedDate, today)
            val e = customEndDate.coerceIn(earliestRecordedDate, today)
            if (s <= e) s to e else e to s
        }
    }

    val startIso = effectiveStart.toIsoString()
    val endIso = effectiveEnd.toIsoString()

    // Compute real data dots for the dynamic timeline slider off the Main thread
    val dayDotsByEpoch by produceState<Map<Int, TimelineDayDot>>(
        initialValue = emptyMap(),
        uiState.habits,
        uiState.entriesByDate,
        uiState.notesByDate,
        uiState.photosByDate,
        uiState.voiceNotesByDate,
        earliestRecordedDate,
        today
    ) {
        value = withContext(Dispatchers.Default) {
            val allIsos = buildSet {
                addAll(uiState.entriesByDate.keys)
                addAll(uiState.notesByDate.keys)
                addAll(uiState.photosByDate.keys)
                addAll(uiState.voiceNotesByDate.keys)
            }
            val map = HashMap<Int, TimelineDayDot>(allIsos.size)
            for (iso in allIsos) {
                if (iso.length != 10) continue
                val dk = runCatching { DateKey.parse(iso) }.getOrNull() ?: continue
                if (dk < earliestRecordedDate || dk > today) continue
                val entriesForDay = uiState.entriesByDate[iso].orEmpty()
                val summary = AdatyRepository.computeDaySummary(iso, uiState.habits, entriesForDay)
                val hasNote = !uiState.notesByDate[iso].isNullOrBlank()
                val hasPhoto = !uiState.photosByDate[iso].isNullOrEmpty()
                val hasVoice = !uiState.voiceNotesByDate[iso].isNullOrEmpty()
                val hasCompleted = summary.completedHabits > 0
                if (hasCompleted || hasNote || hasPhoto || hasVoice) {
                    map[dk.epochDay] = TimelineDayDot(
                        dateKey = dk,
                        hasCompletedHabit = hasCompleted,
                        hasNote = hasNote,
                        hasPhoto = hasPhoto,
                        hasVoice = hasVoice,
                        score = summary.score
                    )
                }
            }
            map
        }
    }

    // Build all days within [effectiveStart..effectiveEnd] off the Main thread
    val emptyBundle = remember {
        AnalyticsComputedBundle(
            dayItems = emptyList(),
            habitSummaries = emptyList(),
            photos = emptyList(),
            voiceNotes = emptyList(),
            totalCompletedHabits = 0
        )
    }
    val rangeData by produceState(
        initialValue = emptyBundle,
        effectiveStart,
        effectiveEnd,
        startIso,
        endIso,
        sortNewestFirst,
        uiState.habits,
        uiState.entriesByDate,
        uiState.notesByDate,
        uiState.photosByDate,
        uiState.voiceNotesByDate,
        today
    ) {
        value = withContext(Dispatchers.Default) {
            val explicitIsosInRange = buildSet {
                uiState.entriesByDate.keys.filterTo(this) { it in startIso..endIso }
                uiState.notesByDate.keys.filterTo(this) { it in startIso..endIso }
                uiState.photosByDate.keys.filterTo(this) { it in startIso..endIso }
                uiState.voiceNotesByDate.keys.filterTo(this) { it in startIso..endIso }
            }

            val allIsos = LinkedHashSet<String>()
            val spanDays = effectiveStart.daysUntil(effectiveEnd).coerceAtLeast(0)
            if (spanDays <= 400) {
                var cursor = effectiveStart
                while (cursor <= effectiveEnd) {
                    allIsos.add(cursor.toIsoString())
                    cursor = cursor.plusDays(1)
                }
            }
            allIsos.addAll(explicitIsosInRange)

            val sortedIsos = if (sortNewestFirst) {
                allIsos.sortedDescending()
            } else {
                allIsos.sorted()
            }

            val todayIso = today.toIsoString()
            val dayItems = sortedIsos.mapNotNull { iso ->
                val dateKey = runCatching { DateKey.parse(iso) }.getOrNull() ?: return@mapNotNull null
                val entriesForDay = uiState.entriesByDate[iso].orEmpty()
                val summary = AdatyRepository.computeDaySummary(iso, uiState.habits, entriesForDay)
                val completedHabits = uiState.habits
                    .filter { h -> h.appliesToDate(iso) && AdatyRepository.isEntryCompleted(h, entriesForDay[h.id]) }
                    .map { h -> h to entriesForDay[h.id]?.numberValue }
                val noteText = uiState.notesByDate[iso].orEmpty().trim()
                val photos = uiState.photosByDate[iso].orEmpty()
                val voices = uiState.voiceNotesByDate[iso].orEmpty()

                val hasActivity = completedHabits.isNotEmpty() ||
                    noteText.isNotEmpty() ||
                    photos.isNotEmpty() ||
                    voices.isNotEmpty() ||
                    iso == todayIso

                if (!hasActivity && allIsos.size > 31) {
                    null
                } else {
                    DayActivityArchiveItem(
                        dateKey = dateKey,
                        dateIso = iso,
                        totalHabits = summary.totalHabits,
                        completedHabits = summary.completedHabits,
                        score = summary.score,
                        completedHabitList = completedHabits,
                        noteText = noteText,
                        photos = photos,
                        voiceNotes = voices
                    )
                }
            }

            val photosInRange = uiState.photosByDate
                .filterKeys { it in startIso..endIso }
                .values
                .flatten()
                .let { list ->
                    if (sortNewestFirst) list.sortedWith(compareByDescending<DayPhotoEntity> { it.date }.thenByDescending { it.createdAt })
                    else list.sortedWith(compareBy<DayPhotoEntity> { it.date }.thenBy { it.createdAt })
                }

            val voicesInRange = uiState.voiceNotesByDate
                .filterKeys { it in startIso..endIso }
                .values
                .flatten()
                .let { list ->
                    if (sortNewestFirst) list.sortedWith(compareByDescending<VoiceNoteEntity> { it.date }.thenByDescending { it.createdAt })
                    else list.sortedWith(compareBy<VoiceNoteEntity> { it.date }.thenBy { it.createdAt })
                }

            val allRangeIsos = allIsos.toList()
            val habitSummaries = uiState.habits
                .filter { it.active }
                .map { habit ->
                    var applicable = 0
                    var completed = 0
                    var sumNumber = 0.0
                    for (iso in allRangeIsos) {
                        if (habit.appliesToDate(iso)) {
                            applicable++
                            val entry = uiState.entriesByDate[iso]?.get(habit.id)
                            if (AdatyRepository.isEntryCompleted(habit, entry)) {
                                completed++
                            }
                            if (entry?.numberValue != null) {
                                sumNumber += entry.numberValue
                            }
                        }
                    }
                    val ratio = if (applicable > 0) (completed.toFloat() / applicable.toFloat()).coerceIn(0f, 1f) else 0f
                    HabitRangeSummaryItem(
                        habit = habit,
                        applicableDays = applicable,
                        completedCount = completed,
                        completionRatio = ratio,
                        totalNumberSum = sumNumber
                    )
                }
                .sortedByDescending { it.completedCount }

            val totalCompletedChecks = habitSummaries.sumOf { it.completedCount }

            AnalyticsComputedBundle(
                dayItems = dayItems,
                habitSummaries = habitSummaries,
                photos = photosInRange,
                voiceNotes = voicesInRange,
                totalCompletedHabits = totalCompletedChecks
            )
        }
    }

    // Audio player state for voice recordings archive
    var playingVoiceId by remember { mutableStateOf<Long?>(null) }
    val mediaPlayerRef = remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPlayback() {
        runCatching {
            mediaPlayerRef.value?.stop()
            mediaPlayerRef.value?.release()
        }
        mediaPlayerRef.value = null
        playingVoiceId = null
    }

    DisposableEffect(Unit) {
        onDispose { stopPlayback() }
    }

    val neonHeroBrush = remember(adatyColors.heroStart, adatyColors.heroEnd, adatyColors.heroGlow) {
        Brush.linearGradient(
            colors = listOf(adatyColors.heroStart, adatyColors.heroEnd, adatyColors.heroGlow)
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // --- 1. Top Header with Back Button & Sort Order Toggle ---
        item(key = "analytics_top_bar", contentType = "analytics_top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = AnalyticsShape12,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("analytics_back_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.back,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Analysen & Medienarchiv",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Tage, Gewohnheiten, Fotos & Sprachaufnahmen",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = AnalyticsShape12,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)),
                    onClick = { sortNewestFirst = !sortNewestFirst },
                    modifier = Modifier.testTag("analytics_sort_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapVert,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (sortNewestFirst) "Neueste" else "Älteste",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // --- 2. Dynamic Zoomable Timeline Slider Card (with real data dots & Weeks/Months/Years/All-Time) ---
        item(key = "analytics_date_range_card", contentType = "analytics_date_range_card") {
            TimelineRangeSliderCard(
                timelineStart = earliestRecordedDate,
                timelineEnd = today,
                selectedStart = effectiveStart,
                selectedEnd = effectiveEnd,
                zoomLevel = zoomLevel,
                isAllTime = isAllTime,
                dayDotsByEpoch = dayDotsByEpoch,
                heroBrush = neonHeroBrush,
                onRangeChange = { newStart, newEnd, newAllTime ->
                    customStartDate = newStart
                    customEndDate = newEnd
                    isAllTime = newAllTime
                },
                onZoomLevelChange = { newLevel ->
                    zoomLevel = newLevel
                },
                kpiContent = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NeonKpiMiniBadge(
                            label = if (isAr) "أيام" else "Tage",
                            value = rangeData.dayItems.size.toString(),
                            neonColor = Color(0xFF00F0FF),
                            modifier = Modifier.weight(1f)
                        )
                        NeonKpiMiniBadge(
                            label = if (isAr) "منجَز" else "Erledigt",
                            value = rangeData.totalCompletedHabits.toString(),
                            neonColor = Color(0xFF00FF88),
                            modifier = Modifier.weight(1f)
                        )
                        NeonKpiMiniBadge(
                            label = if (isAr) "صور" else "Fotos",
                            value = rangeData.photos.size.toString(),
                            neonColor = Color(0xFFE040FB),
                            modifier = Modifier.weight(1f)
                        )
                        NeonKpiMiniBadge(
                            label = if (isAr) "تسجيلات" else "Aufnahmen",
                            value = rangeData.voiceNotes.size.toString(),
                            neonColor = Color(0xFFFFEA00),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            )
        }

        // --- 2b. Moved Export & Share Card (uses the currently selected timeline range!) ---
        item(key = "analytics_export_card", contentType = "analytics_export_card") {
            Surface(
                shape = AnalyticsShape22,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("analytics_export_card")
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = AnalyticsShape9,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Archive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = strings.exportSectionTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val rangeSummary = if (isAllTime) {
                                    if (isAr) "كل الوقت (${formatGermanDate(effectiveStart)} – ${formatGermanDate(effectiveEnd)})"
                                    else "Alle Zeiten (${formatGermanDate(effectiveStart)} – ${formatGermanDate(effectiveEnd)})"
                                } else {
                                    "${formatGermanDate(effectiveStart)} – ${formatGermanDate(effectiveEnd)}"
                                }
                                Text(
                                    text = rangeSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isAr) {
                            "يشمل التصدير كل الملفات والبيانات: ${rangeData.dayItems.size} يوم • ${uiState.habits.size} عادة • ${rangeData.photos.size} صورة • ${rangeData.voiceNotes.size} تسجيل صوتي"
                        } else {
                            "Enthält alles im Zeitraum: ${rangeData.dayItems.size} Tage • ${uiState.habits.size} Gewohnheiten • ${rangeData.photos.size} Fotos • ${rangeData.voiceNotes.size} Aufnahmen"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            if (!isExportingZip) {
                                isExportingZip = true
                                onExportZipRange(effectiveStart, effectiveEnd, isAllTime) {
                                    isExportingZip = false
                                }
                            }
                        },
                        enabled = !isExportingZip,
                        shape = AnalyticsShape12,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("analytics_export_zip_btn")
                    ) {
                        if (isExportingZip) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Archive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.exportZipButton, fontWeight = FontWeight.Bold)
                    }

                    FilledTonalButton(
                        onClick = {
                            if (!isCopyingAi) {
                                isCopyingAi = true
                                onCopyForAiRange(effectiveStart, effectiveEnd, isAllTime) {
                                    isCopyingAi = false
                                }
                            }
                        },
                        enabled = !isCopyingAi,
                        shape = AnalyticsShape12,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("analytics_copy_ai_btn")
                    ) {
                        if (isCopyingAi) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.copyForAiButton, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // --- 3. 4 Neon Category Tabs (Tage | Gewohnheiten | Fotos | Aufnahmen) ---
        item(key = "analytics_tabs_bar", contentType = "analytics_tabs_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnalyticsTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val tabAccent = when (tab) {
                        AnalyticsTab.DAYS -> MaterialTheme.colorScheme.primary
                        AnalyticsTab.HABITS -> adatyColors.emeraldAccent
                        AnalyticsTab.PHOTOS -> MaterialTheme.colorScheme.tertiary
                        AnalyticsTab.RECORDINGS -> Color(0xFFFFEA00)
                    }
                    Surface(
                        shape = AnalyticsShape14,
                        color = if (selected) tabAccent.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) tabAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ),
                        onClick = { activeTab = tab },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("analytics_tab_${tab.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = when (tab) {
                                    AnalyticsTab.DAYS -> Icons.Filled.CalendarMonth
                                    AnalyticsTab.HABITS -> Icons.Filled.Checklist
                                    AnalyticsTab.PHOTOS -> Icons.Filled.PhotoLibrary
                                    AnalyticsTab.RECORDINGS -> Icons.Filled.Mic
                                },
                                contentDescription = tab.labelDe,
                                tint = if (selected) tabAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = tab.labelDe,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (selected) tabAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // --- 4. Tab Content ---
        when (activeTab) {
            AnalyticsTab.DAYS -> {
                if (rangeData.dayItems.isEmpty()) {
                    item(key = "days_empty", contentType = "analytics_empty") {
                        EmptyAnalyticsStateCard(
                            icon = Icons.Filled.CalendarMonth,
                            title = "Keine Einträge in diesem Zeitraum",
                            subtitle = "Wähle einen anderen Zeitraum oder erfasse Gewohnheiten, Notizen, Fotos und Sprachaufnahmen."
                        )
                    }
                } else {
                    items(
                        items = rangeData.dayItems,
                        key = { "day_archive_${it.dateIso}" },
                        contentType = { "analytics_day_card" }
                    ) { dayItem ->
                        val pct = (dayItem.score * 100f).roundToInt()
                        val weekdayName = strings.weekdayFull(dayItem.dateKey.isoDayOfWeek())
                        val scoreAccent = when {
                            dayItem.totalHabits == 0 -> MaterialTheme.colorScheme.primary
                            dayItem.score >= 0.8f -> adatyColors.emeraldAccent
                            dayItem.score >= 0.5f -> Color(0xFFFFEA00)
                            else -> Color(0xFFFF1744)
                        }

                        Surface(
                            shape = AnalyticsShape20,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 0.dp,
                            border = BorderStroke(1.dp, scoreAccent.copy(alpha = 0.45f)),
                            onClick = { onOpenDay(dayItem.dateKey) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("analytics_day_card_${dayItem.dateIso}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Header row: Date + Weekday + Completion Pill
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "$weekdayName, ${formatGermanDate(dayItem.dateKey)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${dayItem.completedHabits}/${dayItem.totalHabits} Gewohnheiten erledigt",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = AnalyticsShape10,
                                        color = scoreAccent.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, scoreAccent.copy(alpha = 0.55f))
                                    ) {
                                        Text(
                                            text = "$pct%",
                                            fontFamily = DisplayFontFamily,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = scoreAccent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                // Completed habits chips for that day
                                if (dayItem.completedHabitList.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        dayItem.completedHabitList.forEach { (habit, numVal) ->
                                            val hColor = Color(habit.colorHex)
                                            Surface(
                                                shape = AnalyticsShape9,
                                                color = hColor.copy(alpha = 0.15f),
                                                border = BorderStroke(0.8.dp, hColor.copy(alpha = 0.55f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    HabitSymbol(
                                                        iconKey = habit.iconKey,
                                                        tint = hColor,
                                                        iconSize = 13.dp,
                                                        emojiSize = 13.sp
                                                    )
                                                    val valSuffix = if (habit.habitTypeEnum() == HabitType.NUMBER && numVal != null) {
                                                        " (${formatNumberClean(numVal)})"
                                                    } else ""
                                                    Text(
                                                        text = habit.name + valSuffix,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Day Note if present
                                if (dayItem.noteText.isNotEmpty()) {
                                    Surface(
                                        shape = AnalyticsShape12,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.EditNote,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = dayItem.noteText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                // Media strip summary (Photos + Voice Notes attached on this day)
                                if (dayItem.photos.isNotEmpty() || dayItem.voiceNotes.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (dayItem.photos.isNotEmpty()) {
                                            Surface(
                                                shape = AnalyticsShape9,
                                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                                                onClick = { activeTab = AnalyticsTab.PHOTOS }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.PhotoCamera,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.tertiary,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = "${dayItem.photos.size} Foto(s)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.tertiary
                                                    )
                                                }
                                            }
                                        }
                                        if (dayItem.voiceNotes.isNotEmpty()) {
                                            val voiceAccent = Color(0xFFFFEA00)
                                            Surface(
                                                shape = AnalyticsShape9,
                                                color = voiceAccent.copy(alpha = 0.16f),
                                                border = BorderStroke(0.8.dp, voiceAccent.copy(alpha = 0.5f)),
                                                onClick = { activeTab = AnalyticsTab.RECORDINGS }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Mic,
                                                        contentDescription = null,
                                                        tint = voiceAccent,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = "${dayItem.voiceNotes.size} Aufnahme(n)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = voiceAccent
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

            AnalyticsTab.HABITS -> {
                if (rangeData.habitSummaries.isEmpty()) {
                    item(key = "habits_empty", contentType = "analytics_empty") {
                        EmptyAnalyticsStateCard(
                            icon = Icons.Filled.Checklist,
                            title = "Keine Gewohnheiten vorhanden",
                            subtitle = "Erstelle Gewohnheiten auf dem Startbildschirm, um ihre Entwicklung hier zu analysieren."
                        )
                    }
                } else {
                    items(
                        items = rangeData.habitSummaries,
                        key = { "habit_range_${it.habit.id}" },
                        contentType = { "analytics_habit_card" }
                    ) { item ->
                        val hColor = Color(item.habit.colorHex)
                        val pct = (item.completionRatio * 100f).roundToInt()

                        Surface(
                            shape = AnalyticsShape20,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 0.dp,
                            border = BorderStroke(1.dp, hColor.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("analytics_habit_card_${item.habit.id}")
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(AnalyticsShape11)
                                                .background(hColor.copy(alpha = 0.18f))
                                                .border(1.dp, hColor.copy(alpha = 0.6f), AnalyticsShape11),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            HabitSymbol(
                                                iconKey = item.habit.iconKey,
                                                tint = hColor,
                                                iconSize = 20.dp,
                                                emojiSize = 20.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = item.habit.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            val subtitleText = buildString {
                                                append("${item.completedCount} von ${item.applicableDays} Tagen erledigt")
                                                if (item.habit.habitTypeEnum() == HabitType.NUMBER && item.totalNumberSum > 0.0) {
                                                    append(" • Summe: ${formatNumberClean(item.totalNumberSum)}")
                                                }
                                            }
                                            Text(
                                                text = subtitleText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = AnalyticsShape10,
                                        color = hColor.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, hColor.copy(alpha = 0.55f))
                                    ) {
                                        Text(
                                            text = "$pct%",
                                            fontFamily = DisplayFontFamily,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = hColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                LinearProgressIndicator(
                                    progress = { item.completionRatio },
                                    color = hColor,
                                    trackColor = hColor.copy(alpha = 0.16f),
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }
                    }
                }
            }

            AnalyticsTab.PHOTOS -> {
                if (rangeData.photos.isEmpty()) {
                    item(key = "photos_empty", contentType = "analytics_empty") {
                        EmptyAnalyticsStateCard(
                            icon = Icons.Filled.PhotoLibrary,
                            title = "Keine Fotos im gewählten Zeitraum",
                            subtitle = "Nimm auf dem Startbildschirm unter „Tagesfotos“ ein Foto mit der Kamera auf oder wähle eines aus deiner Galerie."
                        )
                    }
                } else {
                    item(key = "photos_action_bar", contentType = "analytics_action_bar") {
                        Surface(
                            shape = AnalyticsShape14,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val totalSelectedMedia = selectedPhotoIds.size + selectedVoiceIds.size
                                val totalArchiveMedia = rangeData.photos.size + rangeData.voiceNotes.size
                                val allArchiveMediaSelected = totalArchiveMedia > 0 && totalSelectedMedia == totalArchiveMedia
                                Text(
                                    text = if (isMediaSelectMode) {
                                        strings.selectedCountFormat.format(totalSelectedMedia)
                                    } else {
                                        "${rangeData.photos.size} Fotos"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isMediaSelectMode) {
                                    TextButton(
                                        onClick = {
                                            if (allArchiveMediaSelected) {
                                                selectedPhotoIds = emptySet()
                                                selectedVoiceIds = emptySet()
                                            } else {
                                                selectedPhotoIds = rangeData.photos.map { it.id }.toSet()
                                                selectedVoiceIds = rangeData.voiceNotes.map { it.id }.toSet()
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = if (allArchiveMediaSelected) strings.clearSelection else strings.selectAll,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val photoPaths = rangeData.photos.filter { it.id in selectedPhotoIds }.map { it.filePath }
                                            val voicePaths = rangeData.voiceNotes.filter { it.id in selectedVoiceIds }.map { it.filePath }
                                            MediaShareHelper.shareMixedMedia(
                                                context = context,
                                                photoPaths = photoPaths,
                                                voicePaths = voicePaths,
                                                strings = strings
                                            )
                                        },
                                        enabled = totalSelectedMedia > 0,
                                        shape = CircleShape,
                                        modifier = Modifier.testTag("analytics_photos_share_selected_btn")
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = strings.shareSelected, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("${strings.share} ($totalSelectedMedia)")
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        if (isMediaSelectMode) {
                                            isMediaSelectMode = false
                                            selectedPhotoIds = emptySet()
                                            selectedVoiceIds = emptySet()
                                        } else {
                                            isMediaSelectMode = true
                                        }
                                    },
                                    modifier = Modifier.testTag("analytics_photos_select_mode_btn")
                                ) {
                                    Icon(
                                        imageVector = if (isMediaSelectMode) Icons.Filled.Close else Icons.Filled.Checklist,
                                        contentDescription = if (isMediaSelectMode) strings.clearSelection else strings.selectMode,
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    }
                    items(
                        items = rangeData.photos,
                        key = { "photo_archive_${it.id}" },
                        contentType = { "analytics_photo_card" }
                    ) { photo ->
                        val dateKey = remember(photo.date) {
                            runCatching { DateKey.parse(photo.date) }.getOrDefault(today)
                        }
                        val timeText = remember(photo.createdAt) {
                            formatTimeHhMm(photo.createdAt)
                        }
                        val isSelected = photo.id in selectedPhotoIds

                        Surface(
                            shape = AnalyticsShape20,
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                            shadowElevation = 0.dp,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AnalyticsShape20)
                                .combinedClickable(
                                    onClick = {
                                        if (isMediaSelectMode) {
                                            selectedPhotoIds = if (isSelected) selectedPhotoIds - photo.id else selectedPhotoIds + photo.id
                                        } else {
                                            previewPhoto = photo
                                        }
                                    },
                                    onLongClick = {
                                        isMediaSelectMode = true
                                        selectedPhotoIds = selectedPhotoIds + photo.id
                                    }
                                )
                                .testTag("analytics_photo_card_${photo.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (isMediaSelectMode) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                        contentDescription = strings.selectMode,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                LocalPhotoThumbnail(
                                    filePath = photo.filePath,
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(AnalyticsShape14)
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f),
                                            AnalyticsShape14
                                        )
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = photo.title.ifBlank { "Tagesfoto" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${strings.weekdayFull(dateKey.isoDayOfWeek())}, ${formatGermanDate(dateKey)} • $timeText Uhr",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    TextButton(
                                        onClick = { onOpenDay(dateKey) },
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text(
                                            text = "Zum Tag springen →",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                if (!isMediaSelectMode) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        IconButton(
                                            onClick = {
                                                MediaShareHelper.shareSingleFile(
                                                    context = context,
                                                    filePath = photo.filePath,
                                                    mimeType = "image/*",
                                                    title = photo.title,
                                                    strings = strings
                                                )
                                            },
                                            modifier = Modifier.testTag("analytics_photo_share_${photo.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Share,
                                                contentDescription = strings.share,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { renamingPhoto = photo }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Umbenennen",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeletePhoto(photo) }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = strings.delete,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnalyticsTab.RECORDINGS -> {
                if (rangeData.voiceNotes.isEmpty()) {
                    item(key = "voices_empty", contentType = "analytics_empty") {
                        EmptyAnalyticsStateCard(
                            icon = Icons.Filled.Mic,
                            title = "Keine Sprachaufnahmen im Zeitraum",
                            subtitle = "Halte den Mikrofon-Button unten gedrückt, um jederzeit eine Sprachnotiz aufzunehmen."
                        )
                    }
                } else {
                    item(key = "voices_action_bar", contentType = "analytics_action_bar") {
                        val voiceAccent = Color(0xFFFFEA00)
                        Surface(
                            shape = AnalyticsShape14,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, voiceAccent.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val totalSelectedMedia = selectedPhotoIds.size + selectedVoiceIds.size
                                val totalArchiveMedia = rangeData.photos.size + rangeData.voiceNotes.size
                                val allArchiveMediaSelected = totalArchiveMedia > 0 && totalSelectedMedia == totalArchiveMedia
                                Text(
                                    text = if (isMediaSelectMode) {
                                        strings.selectedCountFormat.format(totalSelectedMedia)
                                    } else {
                                        "${rangeData.voiceNotes.size} Aufnahmen"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                // Speed pill (1x -> 1.5x -> 2x)
                                Surface(
                                    shape = CircleShape,
                                    color = if (voicePlaybackSpeed > 1.05f) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    onClick = {
                                        val next = MediaShareHelper.nextSpeed(voicePlaybackSpeed)
                                        voicePlaybackSpeed = next
                                        MediaShareHelper.applyPlaybackSpeed(mediaPlayerRef.value, next)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("analytics_voice_speed_btn")
                                ) {
                                    Text(
                                        text = MediaShareHelper.formatSpeedLabel(voicePlaybackSpeed),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (voicePlaybackSpeed > 1.05f) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                if (isMediaSelectMode) {
                                    TextButton(
                                        onClick = {
                                            if (allArchiveMediaSelected) {
                                                selectedPhotoIds = emptySet()
                                                selectedVoiceIds = emptySet()
                                            } else {
                                                selectedPhotoIds = rangeData.photos.map { it.id }.toSet()
                                                selectedVoiceIds = rangeData.voiceNotes.map { it.id }.toSet()
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = if (allArchiveMediaSelected) strings.clearSelection else strings.selectAll,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val photoPaths = rangeData.photos.filter { it.id in selectedPhotoIds }.map { it.filePath }
                                            val voicePaths = rangeData.voiceNotes.filter { it.id in selectedVoiceIds }.map { it.filePath }
                                            MediaShareHelper.shareMixedMedia(
                                                context = context,
                                                photoPaths = photoPaths,
                                                voicePaths = voicePaths,
                                                strings = strings
                                            )
                                        },
                                        enabled = totalSelectedMedia > 0,
                                        shape = CircleShape,
                                        modifier = Modifier.testTag("analytics_voices_share_selected_btn")
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = strings.shareSelected, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("${strings.share} ($totalSelectedMedia)")
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        if (isMediaSelectMode) {
                                            isMediaSelectMode = false
                                            selectedPhotoIds = emptySet()
                                            selectedVoiceIds = emptySet()
                                        } else {
                                            isMediaSelectMode = true
                                        }
                                    },
                                    modifier = Modifier.testTag("analytics_voices_select_mode_btn")
                                ) {
                                    Icon(
                                        imageVector = if (isMediaSelectMode) Icons.Filled.Close else Icons.Filled.Checklist,
                                        contentDescription = if (isMediaSelectMode) strings.clearSelection else strings.selectMode,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                    items(
                        items = rangeData.voiceNotes,
                        key = { "voice_archive_${it.id}" },
                        contentType = { "analytics_voice_card" }
                    ) { voice ->
                        val isPlaying = playingVoiceId == voice.id
                        val isSelected = voice.id in selectedVoiceIds
                        val dateKey = remember(voice.date) {
                            runCatching { DateKey.parse(voice.date) }.getOrDefault(today)
                        }
                        val timeText = remember(voice.createdAt) {
                            formatTimeHhMm(voice.createdAt)
                        }

                        val voiceAccent = Color(0xFFFFEA00)
                        Surface(
                            shape = AnalyticsShape20,
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                            shadowElevation = 0.dp,
                            border = BorderStroke(
                                width = if (isSelected || isPlaying) 1.6.dp else 1.dp,
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isPlaying -> adatyColors.emeraldAccent
                                    else -> voiceAccent.copy(alpha = 0.55f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AnalyticsShape20)
                                .combinedClickable(
                                    onClick = {
                                        if (isMediaSelectMode) {
                                            selectedVoiceIds = if (isSelected) selectedVoiceIds - voice.id else selectedVoiceIds + voice.id
                                        }
                                    },
                                    onLongClick = {
                                        isMediaSelectMode = true
                                        selectedVoiceIds = selectedVoiceIds + voice.id
                                    }
                                )
                                .testTag("analytics_voice_card_${voice.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isMediaSelectMode) {
                                    IconButton(
                                        onClick = {
                                            selectedVoiceIds = if (isSelected) selectedVoiceIds - voice.id else selectedVoiceIds + voice.id
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                            contentDescription = strings.selectMode,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    // Neon Play/Pause Button (48dp touch target)
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isPlaying) adatyColors.emeraldAccent else MaterialTheme.colorScheme.primary,
                                        onClick = {
                                            if (isPlaying) {
                                                stopPlayback()
                                            } else {
                                                stopPlayback()
                                                val file = File(voice.filePath)
                                                if (file.exists()) {
                                                    runCatching {
                                                        val mp = MediaPlayer()
                                                        mediaPlayerRef.value = mp
                                                        playingVoiceId = voice.id
                                                        mp.setDataSource(file.absolutePath)
                                                        mp.setOnPreparedListener { player ->
                                                            if (mediaPlayerRef.value === player) {
                                                                player.start()
                                                                MediaShareHelper.applyPlaybackSpeed(player, voicePlaybackSpeed)
                                                            } else {
                                                                player.release()
                                                            }
                                                        }
                                                        mp.setOnCompletionListener {
                                                            stopPlayback()
                                                        }
                                                        mp.setOnErrorListener { _, _, _ ->
                                                            stopPlayback()
                                                            true
                                                        }
                                                        mp.prepareAsync()
                                                    }.onFailure {
                                                        stopPlayback()
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("analytics_voice_play_${voice.id}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                contentDescription = if (isPlaying) "Pause" else "Abspielen",
                                                tint = Color(0xFF021318),
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = voice.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${strings.weekdayFull(dateKey.isoDayOfWeek())}, ${formatGermanDate(dateKey)} • $timeText Uhr • ${formatVoiceDurationMs(voice.durationMs)}${if (isPlaying) " • ${MediaShareHelper.formatSpeedLabel(voicePlaybackSpeed)}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = voiceAccent,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    TextButton(
                                        onClick = { onOpenDay(dateKey) },
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text(
                                            text = "Zum Tag springen →",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                if (!isMediaSelectMode) {
                                    IconButton(
                                        onClick = {
                                            MediaShareHelper.shareSingleFile(
                                                context = context,
                                                filePath = voice.filePath,
                                                mimeType = "audio/*",
                                                title = voice.title,
                                                strings = strings
                                            )
                                        },
                                        modifier = Modifier.testTag("analytics_voice_share_${voice.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Share,
                                            contentDescription = strings.share,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { renamingVoice = voice },
                                        modifier = Modifier.testTag("analytics_voice_rename_${voice.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = strings.edit,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (isPlaying) stopPlayback()
                                            onDeleteVoiceNote(voice)
                                        },
                                        modifier = Modifier.testTag("analytics_voice_delete_${voice.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = strings.delete,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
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

    // Full-screen Photo Viewer Dialog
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

    // Rename Photo Dialog
    renamingPhoto?.let { photo ->
        var titleDraft by remember(photo.id) { mutableStateOf(photo.title) }
        AlertDialog(
            onDismissRequest = { renamingPhoto = null },
            title = { Text("Foto umbenennen") },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenamePhoto(photo, titleDraft)
                    renamingPhoto = null
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { renamingPhoto = null }) { Text(strings.cancel) }
            }
        )
    }

    // Rename Voice Note Dialog
    renamingVoice?.let { voice ->
        var titleDraft by remember(voice.id) { mutableStateOf(voice.title) }
        AlertDialog(
            onDismissRequest = { renamingVoice = null },
            title = { Text(strings.voiceRenameTitle) },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameVoiceNote(voice, titleDraft)
                    renamingVoice = null
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { renamingVoice = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Immutable
private data class AnalyticsComputedBundle(
    val dayItems: List<DayActivityArchiveItem>,
    val habitSummaries: List<HabitRangeSummaryItem>,
    val photos: List<DayPhotoEntity>,
    val voiceNotes: List<VoiceNoteEntity>,
    val totalCompletedHabits: Int
)

@Composable
private fun NeonKpiMiniBadge(
    label: String,
    value: String,
    neonColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = AnalyticsShape12,
        color = Color.Black.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, neonColor.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = DisplayFontFamily,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = neonColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyAnalyticsStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = AnalyticsShape22,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(AnalyticsShape14)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private object PhotoThumbnailCache {
    private val cache = object : LruCache<String, ImageBitmap>(12 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return ((value.width.toLong() * value.height.toLong() * 4L) / 1024L)
                .toInt()
                .coerceAtLeast(1)
        }
    }

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
}

@Composable
fun LocalPhotoThumbnail(
    filePath: String,
    modifier: Modifier = Modifier,
    maxDimensionPx: Int = 512
) {
    val cacheKey = "$filePath@$maxDimensionPx"
    val cached = remember(cacheKey) { PhotoThumbnailCache.get(cacheKey) }
    val imageBitmap by produceState<ImageBitmap?>(initialValue = cached, key1 = cacheKey) {
        value = cached ?: withContext(Dispatchers.IO) {
            decodeSampledBitmap(filePath, maxDimensionPx)?.asImageBitmap()?.also {
                PhotoThumbnailCache.put(cacheKey, it)
            }
        }
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val bmp = imageBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "Foto",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Filled.PhotoCamera,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun FullScreenPhotoDialog(
    photo: DayPhotoEntity,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val imageBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = photo.filePath) {
        value = withContext(Dispatchers.IO) {
            decodeSampledBitmap(photo.filePath, 1600)?.asImageBitmap()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .padding(16.dp)
        ) {
            val bmp = imageBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = photo.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .align(Alignment.Center)
                )
            }

            // Top bar with Date/Title + Close & Delete
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = photo.title.ifBlank { "Tagesfoto" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = photo.date,
                        fontFamily = DisplayFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF00F0FF)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val context = LocalContext.current
                    val strings = LocalAppStrings.current
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        onClick = {
                            MediaShareHelper.shareSingleFile(
                                context = context,
                                filePath = photo.filePath,
                                mimeType = "image/*",
                                title = photo.title,
                                strings = strings
                            )
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("fullscreen_photo_share_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = strings.share,
                                tint = Color.White
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Löschen",
                                tint = Color.White
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.2f),
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Schließen",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun decodeSampledBitmap(filePath: String, reqMaxDimension: Int): android.graphics.Bitmap? {
    return runCatching {
        val file = File(filePath)
        if (!file.exists()) return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        var inSampleSize = 1
        val maxDim = maxOf(options.outWidth, options.outHeight)
        if (maxDim > reqMaxDimension) {
            val halfDim = maxDim / 2
            while ((halfDim / inSampleSize) >= reqMaxDimension) {
                inSampleSize *= 2
            }
        }
        options.inJustDecodeBounds = false
        options.inSampleSize = inSampleSize
        BitmapFactory.decodeFile(file.absolutePath, options)
    }.getOrNull()
}

private fun formatGermanDate(dateKey: DateKey): String {
    val d = dateKey.day.toString().padStart(2, '0')
    val m = dateKey.month.toString().padStart(2, '0')
    return "$d.$m.${dateKey.year}"
}

private fun formatVoiceDurationMs(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(1L)
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return "%02d:%02d".format(mins, secs)
}
