package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdatyRepository
import com.example.data.DayCompletionState
import com.example.data.GoalEntity
import com.example.data.GoalScope
import com.example.localization.LocalAppStrings
import com.example.ui.WeekUiState
import com.example.ui.components.ScreenContentSkeleton
import com.example.ui.components.CompactGoalsSection
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateGridHelper
import com.example.util.DateKey

private val WeekShape16 = RoundedCornerShape(16.dp)
private val WeekShape10 = RoundedCornerShape(10.dp)
private val WeekShapePill = RoundedCornerShape(999.dp)

@Composable
fun WeekScreen(
    uiState: WeekUiState,
    onBack: () -> Unit,
    onSelectWeek: (String) -> Unit,
    onOpenDay: (DateKey) -> Unit,
    onAddWeekGoal: (String) -> Unit,
    onToggleGoal: (GoalEntity) -> Unit,
    onEditGoal: (GoalEntity, String) -> Unit,
    onDeleteGoal: (GoalEntity) -> Unit,
    onMoveGoal: (List<GoalEntity>, Int, Int) -> Unit,
    onLinkGoal: (GoalEntity, Long?) -> Unit,
    onCarryOverWeekGoals: (String, String) -> Unit
) {
    if (!uiState.isLoaded) {
        ScreenContentSkeleton(cardHeights = listOf(52, 110, 190, 120))
        return
    }
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val weekKey = uiState.selectedWeekKey
    val prevWeekKey = remember(weekKey) { DateGridHelper.shiftWeekKey(weekKey, -1) }
    val nextWeekKey = remember(weekKey) { DateGridHelper.shiftWeekKey(weekKey, 1) }
    val weekNumber = remember(weekKey) { DateGridHelper.weekNumberFromKey(weekKey) }
    val weekYear = remember(weekKey) { DateGridHelper.weekYearFromKey(weekKey) }
    val startIsoDay = uiState.settings.resolvedStartIsoDay()

    val weekDays = remember(weekKey, startIsoDay) {
        DateGridHelper.datesForWeekKey(weekKey, startIsoDay)
    }
    val today = remember { DateKey.today() }

    val weekGoals = remember(uiState.goals, weekKey) {
        uiState.goals.filter { it.scope == GoalScope.WEEK.name && it.periodKey == weekKey }
    }
    val prevWeekUnfinished = remember(uiState.goals, prevWeekKey) {
        uiState.goals.count { it.scope == GoalScope.WEEK.name && it.periodKey == prevWeekKey && !it.done }
    }

    // Available parent Month goals (from the month of the middle day of this week)
    val parentMonthKey = remember(weekDays) { weekDays[3].toMonthKey() }
    val monthGoalsForLinking = remember(uiState.goals, parentMonthKey) {
        uiState.goals.filter { it.scope == GoalScope.MONTH.name && it.periodKey == parentMonthKey }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item(key = "week_header") {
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
                        onClick = onBack,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("week_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${strings.weekTitlePrefix} $weekNumber — $weekYear",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val first = weekDays.first()
                        val last = weekDays.last()
                        Text(
                            text = "${first.day} ${strings.monthName(first.month)} – ${last.day} ${strings.monthName(last.month)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (weekGoals.isNotEmpty()) {
                        val doneCount = weekGoals.count { it.done }
                        val ratio = doneCount.toFloat() / weekGoals.size.toFloat()
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .padding(end = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxSize(),
                                strokeWidth = 3.dp,
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Text(
                                text = "$doneCount/${weekGoals.size}",
                                fontFamily = FredokaFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(onClick = { onSelectWeek(prevWeekKey) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous week", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { onSelectWeek(nextWeekKey) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next week", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Week Goals at Top (linkable to Month goals)
        item(key = "week_goals_section") {
            CompactGoalsSection(
                title = strings.weekGoals,
                goals = weekGoals,
                allGoals = uiState.goals,
                availableParentGoals = monthGoalsForLinking,
                previousUnfinishedCount = prevWeekUnfinished,
                collapsible = false,
                initiallyExpanded = true,
                onAddGoal = onAddWeekGoal,
                onToggleGoal = onToggleGoal,
                onEditGoal = onEditGoal,
                onDeleteGoal = onDeleteGoal,
                onMoveGoal = { from, to -> onMoveGoal(weekGoals, from, to) },
                onLinkGoal = onLinkGoal,
                onCarryOver = { onCarryOverWeekGoals(prevWeekKey, weekKey) },
                sectionTag = "week_goals_section"
            )
        }

        // 7 Days Below
        items(items = weekDays, key = { it.toIsoString() }) { dateKey ->
            val iso = dateKey.toIsoString()
            val entriesForDay = uiState.entriesByDate[iso].orEmpty()
            val summary = remember(iso, uiState.habits, entriesForDay) {
                AdatyRepository.computeDaySummary(
                    dateIso = iso,
                    allHabits = uiState.habits,
                    entriesForDate = entriesForDay
                )
            }
            val note = uiState.notesByDate[iso].orEmpty()
            val isToday = dateKey == today
            val isFriday = dateKey.isFriday()

            val cardColor = when {
                isFriday -> adatyColors.fridayBg.copy(alpha = 0.7f)
                else -> MaterialTheme.colorScheme.surface
            }
            val barColor = when (summary.state) {
                DayCompletionState.GOOD -> adatyColors.goodDayFg
                DayCompletionState.MIXED -> adatyColors.mixedDayFg
                DayCompletionState.BAD -> adatyColors.badDayFg
                DayCompletionState.EMPTY -> MaterialTheme.colorScheme.outline
            }

            Surface(
                shape = WeekShape16,
                color = cardColor,
                border = BorderStroke(
                    width = if (isToday) 2.dp else 1.dp,
                    color = if (isToday) MaterialTheme.colorScheme.primary
                    else if (isFriday) adatyColors.fridayBorder
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDay(dateKey) }
                    .testTag("week_day_card_$iso")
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
                            Surface(
                                shape = WeekShape10,
                                color = if (isToday) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = dateKey.day.toString(),
                                    fontFamily = FredokaFontFamily,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isToday) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.weekdayFull(dateKey.isoDayOfWeek()),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFriday) adatyColors.fridayText
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${dateKey.day} ${strings.monthName(dateKey.month)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (summary.totalHabits > 0) {
                            Text(
                                text = "${summary.completedHabits} ${strings.habitsDoneOf} ${summary.totalHabits}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = barColor
                            )
                        } else {
                            Text(
                                text = strings.noHabitsDay,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (summary.totalHabits > 0) {
                        LinearProgressIndicator(
                            progress = { summary.score },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(WeekShapePill),
                            color = barColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }

                    if (note.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
