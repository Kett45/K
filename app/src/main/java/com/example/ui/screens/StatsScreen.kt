package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.example.ui.components.RichNoteCodec
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VoiceNoteEntity
import com.example.export.ExportScope
import com.example.localization.LocalAppStrings
import com.example.stats.DayStatPoint
import com.example.stats.GoalRingStat
import com.example.stats.MonthlyStatsReport
import com.example.stats.StatsEngine
import com.example.ui.StatsUiState
import com.example.ui.components.DayVoiceNotesSection
import com.example.ui.components.ScreenContentSkeleton
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    uiState: StatsUiState,
    onBack: () -> Unit,
    onShiftMonth: (Int) -> Unit,
    onOpenDay: (DateKey) -> Unit,
    onRenameVoiceNote: (VoiceNoteEntity, String) -> Unit,
    onDeleteVoiceNote: (VoiceNoteEntity) -> Unit,
    onExportZip: (ExportScope) -> Unit,
    onCopyForAi: (ExportScope) -> Unit,
    embeddedInHub: Boolean = false
) {
    if (!uiState.isLoaded) {
        ScreenContentSkeleton(cardHeights = listOf(52, 160, 180, 120))
        return
    }
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val monthKey = uiState.selectedMonth

    val reportState by produceState<MonthlyStatsReport?>(
        initialValue = null,
        monthKey,
        uiState.slots,
        uiState.habits,
        uiState.entriesByDate,
        uiState.notesByDate,
        uiState.voiceNotesByDate,
        uiState.goals,
        uiState.freezes,
        uiState.settings,
        strings
    ) {
        value = withContext(Dispatchers.Default) {
            StatsEngine.computeMonthStats(
                monthKey = monthKey,
                slots = uiState.slots,
                habits = uiState.habits,
                entriesByDate = uiState.entriesByDate,
                notesByDate = uiState.notesByDate,
                voiceNotesByDate = uiState.voiceNotesByDate,
                goals = uiState.goals,
                freezes = uiState.freezes,
                startIsoDay = uiState.settings.resolvedStartIsoDay(),
                strings = strings
            )
        }
    }

    val freezeBudget = uiState.selectedMonthFreezeBudget

    var selectedBadDay by remember { mutableStateOf<DayStatPoint?>(null) }
    var exportScope by remember { mutableStateOf(ExportScope.MONTH) }

    val report = reportState
    if (report == null) {
        ScreenContentSkeleton(cardHeights = listOf(52, 160, 180, 120))
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // --- Header ---
        item(key = "stats_header") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (!embeddedInHub) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("stats_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back, modifier = Modifier.size(20.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (embeddedInHub) "${strings.monthName(monthKey.month)} ${monthKey.year}" else strings.statsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!embeddedInHub) {
                        Text(
                            text = "${strings.monthName(monthKey.month)} ${monthKey.year}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
            Row {
                IconButton(onClick = { onShiftMonth(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { onShiftMonth(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", modifier = Modifier.size(20.dp))
                }
            }
        }
        }

        // --- Overall Rate Hero Card ---
        item(key = "stats_overall_hero") {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(82.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        progress = { report.overallRate },
                        modifier = Modifier.fillMaxSize(),
                        strokeWidth = 8.dp,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                    )
                    Text(
                        text = "${(report.overallRate * 100).roundToInt()}%",
                        fontFamily = FredokaFontFamily,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = strings.statsOverallRate,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${report.totalCompletedChecks} ${strings.habitsDoneOf} ${report.totalScheduledChecks}",
                        fontFamily = FredokaFontFamily,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${report.perfectDaysCount} (100%)",
                                fontFamily = FredokaFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.AcUnit,
                                contentDescription = null,
                                tint = Color(0xFF0288D1),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${freezeBudget.remaining}",
                                fontFamily = FredokaFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0277BD)
                            )
                        }
                    }
                }
            }
        }
        }

        if (report.activeDaysCount == 0) {
            item(key = "stats_no_data") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.statsNoDataYet,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(18.dp)
                )
            }
            }
        } else {
            // --- Plain-Language Conclusions ---
            if (report.conclusions.isNotEmpty()) {
                item(key = "stats_conclusions") {
                StatsCard(title = strings.statsConclusionsTitle, icon = Icons.Filled.AutoAwesome) {
                    report.conclusions.forEach { line ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                }
            }

            // --- Monthly Score Chart (Paper 2-18 scale + daily curve) ---
            item(key = "stats_daily_chart") {
            StatsCard(title = strings.statsDailyChartTitle, icon = Icons.Filled.Insights) {
                Text(
                    text = strings.statsDailyChartSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MonthlyPaperScoreChart(
                    points = report.dailyPoints,
                    primaryColor = MaterialTheme.colorScheme.primary,
                    goodColor = adatyColors.goodDayFg,
                    mixedColor = adatyColors.mixedDayFg,
                    badColor = adatyColors.badDayFg,
                    gridColor = MaterialTheme.colorScheme.outlineVariant
                )
            }
            }

            // --- Goal Completion Rings (Month + Each Week) ---
            if (report.monthGoalRing.total > 0 || report.weekGoalRings.any { it.total > 0 }) {
                item(key = "stats_goal_rings") {
                StatsCard(title = strings.statsGoalRingsTitle, icon = Icons.Filled.EmojiEvents) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GoalRingBadge(
                            stat = report.monthGoalRing,
                            large = true,
                            ringColor = MaterialTheme.colorScheme.primary
                        )
                        report.weekGoalRings.forEach { wkRing ->
                            GoalRingBadge(
                                stat = wkRing,
                                large = false,
                                ringColor = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
                }
            }

            // --- Best Days & Worst Days (tapping bad day opens note + voice player) ---
            if (report.bestDays.isNotEmpty() || report.worstDays.isNotEmpty()) {
                item(key = "stats_best_worst_days") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (report.bestDays.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = adatyColors.goodDayBg.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, adatyColors.goodDayFg.copy(alpha = 0.35f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = adatyColors.goodDayFg, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.statsBestDays, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = adatyColors.goodDayFg)
                                }
                                report.bestDays.forEach { d ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onOpenDay(d.dateKey) }
                                            .padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${d.dateKey.day} ${strings.monthName(d.dateKey.month).take(3)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("${(d.rate * 100).roundToInt()}%", fontFamily = FredokaFontFamily, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = adatyColors.goodDayFg)
                                    }
                                }
                            }
                        }
                    }

                    if (report.worstDays.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = adatyColors.badDayBg.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, adatyColors.badDayFg.copy(alpha = 0.35f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.AutoMirrored.Filled.TrendingDown, contentDescription = null, tint = adatyColors.badDayFg, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.statsWorstDays, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = adatyColors.badDayFg)
                                }
                                report.worstDays.forEach { d ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { selectedBadDay = d }
                                            .padding(vertical = 3.dp)
                                            .testTag("stats_bad_day_${d.dateKey.toIsoString()}"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("${d.dateKey.day} ${strings.monthName(d.dateKey.month).take(3)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                            if (d.note.isNotBlank()) {
                                                Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(13.dp), tint = adatyColors.badDayFg)
                                            }
                                            if (d.voiceCount > 0) {
                                                Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(13.dp), tint = adatyColors.badDayFg)
                                            }
                                        }
                                        Text("${(d.rate * 100).roundToInt()}%", fontFamily = FredokaFontFamily, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = adatyColors.badDayFg)
                                    }
                                }
                                Text(
                                    text = strings.statsTapBadDayHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
                }
                }
            }

            // --- Weak Periods (Slots Breakdown) ---
            if (report.slotStats.any { it.total > 0 }) {
                item(key = "stats_weak_periods") {
                StatsCard(title = strings.statsWeakPeriods, icon = Icons.Filled.Schedule) {
                    report.slotStats.filter { it.total > 0 }.forEach { s ->
                        val barColor = when {
                            s.rate >= 0.75f -> adatyColors.goodDayFg
                            s.rate >= 0.45f -> adatyColors.mixedDayFg
                            else -> adatyColors.badDayFg
                        }
                        StatBarRow(
                            label = s.displayName,
                            detail = "${s.completed}/${s.total}",
                            rate = s.rate,
                            barColor = barColor
                        )
                    }
                }
                }
            }

            // --- Weekday Performance ---
            if (report.weekdayStats.any { it.activeDays > 0 }) {
                item(key = "stats_weekdays") {
                StatsCard(title = strings.statsWeekdaysTitle, icon = Icons.Filled.Insights) {
                    report.weekdayStats.forEach { w ->
                        if (w.activeDays > 0) {
                            val barColor = when {
                                w.rate >= 0.75f -> adatyColors.goodDayFg
                                w.rate >= 0.45f -> adatyColors.mixedDayFg
                                else -> adatyColors.badDayFg
                            }
                            StatBarRow(
                                label = w.label,
                                detail = "${(w.rate * 100).roundToInt()}%",
                                rate = w.rate,
                                barColor = barColor
                            )
                        }
                    }
                }
                }
            }

            // --- Best Habits & Longest Streaks ---
            if (report.bestHabits.isNotEmpty()) {
                item(key = "stats_best_habits") {
                StatsCard(title = strings.statsBestHabits, icon = Icons.AutoMirrored.Filled.TrendingUp) {
                    report.bestHabits.forEach { h ->
                        StatBarRow(
                            label = h.habit.name,
                            detail = "${h.completedDays}/${h.totalDays}",
                            rate = h.rate,
                            barColor = Color(h.habit.colorHex)
                        )
                    }
                }
                }
            }

            if (report.weakHabits.isNotEmpty()) {
                item(key = "stats_weak_habits") {
                StatsCard(title = strings.statsWeakHabits, icon = Icons.AutoMirrored.Filled.TrendingDown) {
                    report.weakHabits.forEach { h ->
                        StatBarRow(
                            label = h.habit.name,
                            detail = "${h.completedDays}/${h.totalDays}",
                            rate = h.rate,
                            barColor = adatyColors.badDayFg
                        )
                    }
                }
                }
            }

            if (report.longestStreakHabits.isNotEmpty()) {
                item(key = "stats_longest_streaks") {
                StatsCard(title = strings.statsLongestStreaks, icon = Icons.Filled.LocalFireDepartment) {
                    report.longestStreakHabits.forEach { h ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = h.habit.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFFFF6B35).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "🔥 ${h.longestStreak} ${strings.streakDaysUnit}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFD84315),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
                }
            }
        }

        // --- Direct Export & Copy for AI Card ---
        item(key = "stats_export_card") {
        StatsCard(title = strings.exportSectionTitle, icon = Icons.Filled.Archive) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = exportScope == ExportScope.MONTH,
                    onClick = { exportScope = ExportScope.MONTH },
                    shape = SegmentedButtonDefaults.itemShape(0, 3)
                ) { Text(strings.exportScopeMonth, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                SegmentedButton(
                    selected = exportScope == ExportScope.LAST_30_DAYS,
                    onClick = { exportScope = ExportScope.LAST_30_DAYS },
                    shape = SegmentedButtonDefaults.itemShape(1, 3)
                ) { Text(strings.exportScopeLast30, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                SegmentedButton(
                    selected = exportScope == ExportScope.ALL,
                    onClick = { exportScope = ExportScope.ALL },
                    shape = SegmentedButtonDefaults.itemShape(2, 3)
                ) { Text(strings.exportScopeAll, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }

            Button(
                onClick = { onExportZip(exportScope) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stats_export_zip_btn")
            ) {
                Icon(Icons.Filled.Archive, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.exportZipButton, fontWeight = FontWeight.Bold)
            }

            FilledTonalButton(
                onClick = { onCopyForAi(exportScope) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stats_copy_ai_btn")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.copyForAiButton, fontWeight = FontWeight.Bold)
            }
        }
        }

        item(key = "stats_bottom_spacer") {
            Spacer(modifier = Modifier.height(92.dp))
        }
    }

    // --- Bad Day Detail Bottom Sheet (Note + Playable Voice Notes) ---
    selectedBadDay?.let { badDay ->
        val iso = badDay.dateKey.toIsoString()
        val voices = uiState.voiceNotesByDate[iso].orEmpty()
        ModalBottomSheet(onDismissRequest = { selectedBadDay = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.statsBadDayDetailTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${strings.weekdayFull(badDay.dateKey.isoDayOfWeek())} — ${badDay.dateKey.day} ${strings.monthName(badDay.dateKey.month)} (${(badDay.rate * 100).roundToInt()}%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider()

                // Written Note
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.dayNoteTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val readableNote = remember(badDay.note) {
                            RichNoteCodec.toPlainReadableText(badDay.note)
                        }
                        Text(
                            text = readableNote.ifBlank { strings.statsNoNoteForDay },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (readableNote.isNotBlank()) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Voice Notes Player
                if (voices.isNotEmpty()) {
                    DayVoiceNotesSection(
                        voiceNotes = voices,
                        onRename = onRenameVoiceNote,
                        onDelete = onDeleteVoiceNote
                    )
                } else {
                    Text(
                        text = strings.statsNoVoiceForDay,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedButton(
                    onClick = {
                        selectedBadDay = null
                        onOpenDay(badDay.dateKey)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.statsOpenFullDay, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StatsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}

@Composable
private fun MonthlyPaperScoreChart(
    points: List<DayStatPoint>,
    primaryColor: Color,
    goodColor: Color,
    mixedColor: Color,
    badColor: Color,
    gridColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left paper scale labels (18 down to 2)
            Column(
                modifier = Modifier
                    .height(150.dp)
                    .width(24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf("18", "14", "10", "6", "2").forEach { mark ->
                    Text(
                        text = mark,
                        fontFamily = FredokaFontFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(150.dp)
            ) {
                val w = size.width
                val h = size.height
                val topPad = 8f
                val botPad = 8f
                val usableH = (h - topPad - botPad).coerceAtLeast(1f)

                // Horizontal paper gridlines for 2, 6, 10, 14, 18
                for (i in 0..4) {
                    val y = topPad + usableH * (i / 4f)
                    drawLine(
                        color = gridColor.copy(alpha = 0.45f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                if (points.isEmpty()) return@Canvas
                val stepX = w / points.size.toFloat()
                val barW = (stepX * 0.56f).coerceIn(2f, 12f)

                val linePath = Path()
                var started = false

                points.forEachIndexed { idx, pt ->
                    val cx = stepX * idx + stepX * 0.5f
                    if (pt.total > 0) {
                        val norm = ((pt.paperScore - 2f) / 16f).coerceIn(0.04f, 1f)
                        val y = topPad + usableH * (1f - norm)
                        val barColor = when {
                            pt.rate >= 0.75f -> goodColor
                            pt.rate >= 0.35f -> mixedColor
                            else -> badColor
                        }
                        drawRoundRect(
                            color = barColor.copy(alpha = 0.28f),
                            topLeft = Offset(cx - barW / 2f, y),
                            size = Size(barW, (topPad + usableH) - y),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        if (!started) {
                            linePath.moveTo(cx, y)
                            started = true
                        } else {
                            linePath.lineTo(cx, y)
                        }
                        drawCircle(
                            color = barColor,
                            radius = 3.dp.toPx(),
                            center = Offset(cx, y)
                        )
                    }
                }

                if (started) {
                    drawPath(
                        path = linePath,
                        brush = Brush.horizontalGradient(listOf(primaryColor, goodColor)),
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }

        // X-axis day markers (1, 8, 15, 22, last)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 30.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val lastDay = points.size.coerceAtLeast(1)
            listOf(1, 8, 15, 22, lastDay).distinct().forEach { day ->
                Text(
                    text = day.toString(),
                    fontFamily = FredokaFontFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GoalRingBadge(
    stat: GoalRingStat,
    large: Boolean,
    ringColor: Color
) {
    val sizeDp = if (large) 70.dp else 56.dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.width(if (large) 82.dp else 64.dp)
    ) {
        Box(
            modifier = Modifier.size(sizeDp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                progress = { stat.rate },
                modifier = Modifier.fillMaxSize(),
                strokeWidth = if (large) 6.dp else 5.dp,
                color = ringColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Text(
                text = if (stat.total == 0) "-" else "${stat.done}/${stat.total}",
                fontFamily = FredokaFontFamily,
                fontSize = if (large) 13.sp else 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = stat.title,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatBarRow(
    label: String,
    detail: String,
    rate: Float,
    barColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$detail (${(rate * 100).roundToInt()}%)",
                fontFamily = FredokaFontFamily,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = barColor
            )
        }
        LinearProgressIndicator(
            progress = { rate.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}
