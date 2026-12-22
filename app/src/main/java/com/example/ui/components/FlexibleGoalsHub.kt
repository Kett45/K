package com.example.ui.components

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.GoalEntity
import com.example.data.GoalScope
import com.example.localization.AppStrings
import com.example.localization.LocalAppStrings
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey

private const val CUSTOM_PERIOD_KEY = "custom"

private val GoalScopesOrder = listOf(
    GoalScope.WEEK,
    GoalScope.MONTH,
    GoalScope.QUARTER,
    GoalScope.YEAR,
    GoalScope.CUSTOM,
    GoalScope.DAY
)

private val GoalsHeaderShape = RoundedCornerShape(18.dp)
private val GoalsRowShape = RoundedCornerShape(14.dp)
private val GoalsPillShape = RoundedCornerShape(11.dp)
private val GoalsBtnShape = RoundedCornerShape(10.dp)
private val GoalsIconShape = RoundedCornerShape(8.dp)
private val GoalsBadgeShape = RoundedCornerShape(6.dp)
private val GoalsCapsuleShape = RoundedCornerShape(999.dp)

/**
 * Holds UI selection and derived visible list state for the virtualized Goals Hub.
 * Expensive modal-only lookups (carry-over count, available parent goals) are deferred
 * until a modal sheet or dialog is actually opened.
 */
@Stable
class FlexibleGoalsHubState(
    referenceDate: DateKey,
    val today: DateKey
) {
    var selectedScope by mutableStateOf(GoalScope.WEEK)
    var weekKey by mutableStateOf(referenceDate.toIsoWeekKey())
    var monthKey by mutableStateOf(MonthKey(referenceDate.year, referenceDate.month))
    var quarterKey by mutableStateOf(referenceDate.toQuarterKey())
    var yearKey by mutableStateOf(referenceDate.toYearKey())
    var selectedCustomCategory by mutableStateOf<String?>(null)

    var quickInput by mutableStateOf("")
    var menuGoal by mutableStateOf<GoalEntity?>(null)
    var editorGoal by mutableStateOf<GoalEntity?>(null)
    var showCreateSheet by mutableStateOf(false)
    var showCarryOverConfirm by mutableStateOf(false)
    var showPeriodPicker by mutableStateOf(false)

    var activePeriodKey by mutableStateOf(referenceDate.toIsoWeekKey())
        internal set
    var prevPeriodKey by mutableStateOf<String?>(null)
        internal set
    var customCategories by mutableStateOf<List<String>>(emptyList())
        internal set
    var visibleGoals by mutableStateOf<List<GoalEntity>>(emptyList())
        internal set
    var scopeGoalStats by mutableStateOf<Map<GoalScope, Pair<Int, Int>>>(emptyMap())
        internal set
    var childrenByParentId by mutableStateOf<Map<Long?, List<GoalEntity>>>(emptyMap())
        internal set
    var goalsById by mutableStateOf<Map<Long, GoalEntity>>(emptyMap())
        internal set
    var doneCount by mutableStateOf(0)
        internal set
    var totalCount by mutableStateOf(0)
        internal set
    var progress by mutableStateOf(0f)
        internal set
}

@Composable
fun rememberFlexibleGoalsHubState(
    referenceDate: DateKey,
    allGoals: List<GoalEntity>
): FlexibleGoalsHubState {
    val today = remember { DateKey.today() }
    val state = remember(referenceDate) { FlexibleGoalsHubState(referenceDate, today) }

    val activePeriodKey = when (state.selectedScope) {
        GoalScope.DAY -> referenceDate.toIsoString()
        GoalScope.WEEK -> state.weekKey
        GoalScope.MONTH -> state.monthKey.toIsoString()
        GoalScope.QUARTER -> state.quarterKey
        GoalScope.YEAR -> state.yearKey
        GoalScope.CUSTOM -> CUSTOM_PERIOD_KEY
    }
    val prevPeriodKey: String? = when (state.selectedScope) {
        GoalScope.DAY -> referenceDate.plusDays(-1).toIsoString()
        GoalScope.WEEK -> DateGridHelper.shiftWeekKey(state.weekKey, -1)
        GoalScope.MONTH -> state.monthKey.plusMonths(-1).toIsoString()
        GoalScope.QUARTER -> DateGridHelper.shiftQuarterKey(state.quarterKey, -1)
        GoalScope.YEAR -> DateGridHelper.shiftYearKey(state.yearKey, -1)
        GoalScope.CUSTOM -> null
    }

    val rawScopeGoals = remember(allGoals, state.selectedScope, activePeriodKey) {
        if (state.selectedScope == GoalScope.CUSTOM) {
            allGoals.filter { it.scope == GoalScope.CUSTOM.name }
        } else {
            allGoals.filter { it.scope == state.selectedScope.name && it.periodKey == activePeriodKey }
        }
    }

    val customCategories = remember(allGoals) {
        allGoals
            .filter { it.scope == GoalScope.CUSTOM.name }
            .mapNotNull { it.category?.trim()?.takeIf { c -> c.isNotEmpty() } }
            .distinct()
    }

    val visibleGoals = remember(rawScopeGoals, state.selectedScope, state.selectedCustomCategory) {
        if (state.selectedScope == GoalScope.CUSTOM && state.selectedCustomCategory != null) {
            rawScopeGoals.filter { it.category == state.selectedCustomCategory }
        } else {
            rawScopeGoals
        }
    }

    val scopeGoalStats = remember(allGoals, referenceDate, state.weekKey, state.monthKey, state.quarterKey, state.yearKey) {
        val dayIso = referenceDate.toIsoString()
        val monthIso = state.monthKey.toIsoString()
        GoalScopesOrder.associateWith { scope ->
            val pKey = when (scope) {
                GoalScope.DAY -> dayIso
                GoalScope.WEEK -> state.weekKey
                GoalScope.MONTH -> monthIso
                GoalScope.QUARTER -> state.quarterKey
                GoalScope.YEAR -> state.yearKey
                GoalScope.CUSTOM -> CUSTOM_PERIOD_KEY
            }
            var total = 0
            var done = 0
            for (g in allGoals) {
                val matches = if (scope == GoalScope.CUSTOM) {
                    g.scope == GoalScope.CUSTOM.name
                } else {
                    g.scope == scope.name && g.periodKey == pKey
                }
                if (matches) {
                    total++
                    if (g.done) done++
                }
            }
            total to done
        }
    }

    val childrenByParentId = remember(allGoals) {
        allGoals.filter { it.parentGoalId != null }.groupBy { it.parentGoalId }
    }
    val goalsById = remember(allGoals) {
        allGoals.associateBy { it.id }
    }

    var done = 0
    for (g in visibleGoals) {
        if (g.done) done++
    }
    val total = visibleGoals.size

    state.activePeriodKey = activePeriodKey
    state.prevPeriodKey = prevPeriodKey
    state.customCategories = customCategories
    state.visibleGoals = visibleGoals
    state.scopeGoalStats = scopeGoalStats
    state.childrenByParentId = childrenByParentId
    state.goalsById = goalsById
    state.doneCount = done
    state.totalCount = total
    state.progress = if (total > 0) done.toFloat() / total.toFloat() else 0f

    return state
}

/**
 * Emits the Multi-Horizon Goals Hub as independent, flat, virtualized LazyColumn items
 * so offscreen goal rows are never composed or measured while scrolling the Home screen.
 */
fun LazyListScope.flexibleGoalsHubItems(
    state: FlexibleGoalsHubState,
    referenceDate: DateKey,
    onToggleGoal: (GoalEntity) -> Unit,
    onAddGoal: (scope: GoalScope, periodKey: String, text: String, parentGoalId: Long?, category: String?, targetDate: String?) -> Unit,
    onOpenWeek: (String) -> Unit
) {
    item(key = "goals_hub_header", contentType = "goals_hub_header") {
        FlexibleGoalsHubHeader(
            state = state,
            referenceDate = referenceDate,
            onOpenWeek = onOpenWeek
        )
    }

    if (state.visibleGoals.isEmpty()) {
        item(key = "goals_hub_empty", contentType = "goals_hub_empty") {
            val strings = LocalAppStrings.current
            Surface(
                shape = GoalsRowShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 0.dp,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 5.dp)
            ) {
                Text(
                    text = strings.goalsEmptyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }
    } else {
        itemsIndexed(
            items = state.visibleGoals,
            key = { _, goal -> "goal_row_${goal.id}" },
            contentType = { _, _ -> "goal_row" }
        ) { _, goal ->
            val haptic = LocalHapticFeedback.current
            val children = state.childrenByParentId[goal.id].orEmpty()
            var childrenDone = 0
            for (c in children) {
                if (c.done) childrenDone++
            }
            val parentLabel = goal.parentGoalId?.let { pid -> state.goalsById[pid]?.text }

            Surface(
                shape = GoalsRowShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 0.dp,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 5.dp)
            ) {
                FlexibleGoalRow(
                    goal = goal,
                    today = state.today,
                    childrenDone = childrenDone,
                    childrenTotal = children.size,
                    parentLabel = parentLabel,
                    onToggle = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleGoal(goal)
                    },
                    onOpenMenu = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        state.menuGoal = goal
                    }
                )
            }
        }
    }

    item(key = "goals_hub_quick_add", contentType = "goals_hub_quick_add") {
        FlexibleGoalsQuickAddRow(
            state = state,
            onAddGoal = onAddGoal
        )
    }
}

@Composable
private fun FlexibleGoalsHubHeader(
    state: FlexibleGoalsHubState,
    referenceDate: DateKey,
    onOpenWeek: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val isArabic = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentWeekKey = remember(state.today) { state.today.toIsoWeekKey() }
    val currentMonthKey = remember(state.today) { MonthKey(state.today.year, state.today.month) }
    val isViewingCurrent = when (state.selectedScope) {
        GoalScope.WEEK -> state.weekKey == currentWeekKey
        GoalScope.MONTH -> state.monthKey == currentMonthKey
        GoalScope.QUARTER -> state.quarterKey == state.today.toQuarterKey()
        GoalScope.YEAR -> state.yearKey == state.today.toYearKey()
        else -> true
    }

    val canStepPeriod = state.selectedScope != GoalScope.DAY && state.selectedScope != GoalScope.CUSTOM

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .testTag("flexible_goals_hub"),
        shape = GoalsHeaderShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.52f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // --- Clean Top Row: Period Picker Dropdown Button + Top Prev/Next Arrows + Add (+) ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Single sleek dropdown pill replacing the static 6-tab bar
                Surface(
                    shape = GoalsPillShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    onClick = { state.showPeriodPicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("goals_period_picker_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(GoalsIconShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Flag,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = formatPeriodLabel(
                                scope = state.selectedScope,
                                referenceDate = referenceDate,
                                weekKey = state.weekKey,
                                monthKey = state.monthKey,
                                quarterKey = state.quarterKey,
                                yearKey = state.yearKey,
                                strings = strings
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = if (isArabic) "تغيير الفترة" else "Zeitraum wählen",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Prominent Prev / Next arrows right at the top
                if (canStepPeriod) {
                    IconButton(
                        onClick = {
                            when (state.selectedScope) {
                                GoalScope.WEEK -> state.weekKey = DateGridHelper.shiftWeekKey(state.weekKey, -1)
                                GoalScope.MONTH -> state.monthKey = state.monthKey.plusMonths(-1)
                                GoalScope.QUARTER -> state.quarterKey = DateGridHelper.shiftQuarterKey(state.quarterKey, -1)
                                GoalScope.YEAR -> state.yearKey = DateGridHelper.shiftYearKey(state.yearKey, -1)
                                else -> Unit
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("goals_prev_period_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = if (isArabic) "الفترة السابقة" else "Vorheriger Zeitraum",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            when (state.selectedScope) {
                                GoalScope.WEEK -> state.weekKey = DateGridHelper.shiftWeekKey(state.weekKey, 1)
                                GoalScope.MONTH -> state.monthKey = state.monthKey.plusMonths(1)
                                GoalScope.QUARTER -> state.quarterKey = DateGridHelper.shiftQuarterKey(state.quarterKey, 1)
                                GoalScope.YEAR -> state.yearKey = DateGridHelper.shiftYearKey(state.yearKey, 1)
                                else -> Unit
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("goals_next_period_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = if (isArabic) "الفترة التالية" else "Nächster Zeitraum",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Detailed add goal button (+)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    onClick = { state.showCreateSheet = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .testTag("goals_hub_add_detailed_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = strings.addDetailedGoal,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // --- Slim Progress Bar + Return-to-Current / Week Details Link ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = GoalsCapsuleShape,
                    color = if (state.totalCount > 0 && state.doneCount == state.totalCount) adatyColors.emeraldSoft
                    else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${state.doneCount}/${state.totalCount}",
                        fontFamily = DisplayFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (state.totalCount > 0 && state.doneCount == state.totalCount) adatyColors.emeraldAccent
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(GoalsCapsuleShape),
                    color = adatyColors.emeraldAccent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                if (!isViewingCurrent && canStepPeriod) {
                    Surface(
                        shape = GoalsCapsuleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        onClick = {
                            when (state.selectedScope) {
                                GoalScope.WEEK -> state.weekKey = currentWeekKey
                                GoalScope.MONTH -> state.monthKey = currentMonthKey
                                GoalScope.QUARTER -> state.quarterKey = state.today.toQuarterKey()
                                GoalScope.YEAR -> state.yearKey = state.today.toYearKey()
                                else -> Unit
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("goals_back_to_current_btn")
                    ) {
                        Text(
                            text = if (isArabic) "الحالي" else "Aktuell",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else if (state.selectedScope == GoalScope.WEEK) {
                    TextButton(
                        onClick = { onOpenWeek(state.weekKey) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = strings.openWeekDetails,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (state.selectedScope == GoalScope.CUSTOM && state.customCategories.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val allSelected = state.selectedCustomCategory == null
                    Surface(
                        shape = GoalsCapsuleShape,
                        color = if (allSelected) adatyColors.emeraldSoft
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        onClick = { state.selectedCustomCategory = null },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = strings.exportScopeAll,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (allSelected) adatyColors.emeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    state.customCategories.forEach { cat ->
                        val catSel = state.selectedCustomCategory == cat
                        Surface(
                            shape = GoalsCapsuleShape,
                            color = if (catSel) adatyColors.emeraldSoft
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            onClick = { state.selectedCustomCategory = if (catSel) null else cat },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (catSel) adatyColors.emeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlexibleGoalsQuickAddRow(
    state: FlexibleGoalsHubState,
    onAddGoal: (scope: GoalScope, periodKey: String, text: String, parentGoalId: Long?, category: String?, targetDate: String?) -> Unit
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current

    Surface(
        shape = GoalsRowShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 1.dp, bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (state.quickInput.isEmpty()) {
                    Text(
                        text = strings.addGoalPlaceholder,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = state.quickInput,
                    onValueChange = { state.quickInput = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (state.quickInput.isNotBlank()) {
                                onAddGoal(
                                    state.selectedScope,
                                    state.activePeriodKey,
                                    state.quickInput.trim(),
                                    null,
                                    state.selectedCustomCategory,
                                    null
                                )
                                state.quickInput = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goals_hub_quick_input")
                )
            }
            if (state.quickInput.isNotBlank()) {
                IconButton(
                    onClick = {
                        onAddGoal(
                            state.selectedScope,
                            state.activePeriodKey,
                            state.quickInput.trim(),
                            null,
                            state.selectedCustomCategory,
                            null
                        )
                        state.quickInput = ""
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("goals_hub_quick_add_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = strings.add,
                        tint = adatyColors.emeraldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Deferred modal host for the Goals Hub. Heavy sheets/dialogs and their data lookups
 * are composed strictly when a modal is opened.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlexibleGoalsHubModals(
    state: FlexibleGoalsHubState,
    referenceDate: DateKey,
    allGoals: List<GoalEntity>,
    onAddGoal: (scope: GoalScope, periodKey: String, text: String, parentGoalId: Long?, category: String?, targetDate: String?) -> Unit,
    onUpdateGoal: (GoalEntity) -> Unit,
    onDeleteGoal: (GoalEntity) -> Unit,
    onMoveGoal: (List<GoalEntity>, Int, Int) -> Unit,
    onLinkGoal: (GoalEntity, Long?) -> Unit,
    onCarryOver: (GoalScope, String, String) -> Unit
) {
    val strings = LocalAppStrings.current

    state.menuGoal?.let { target ->
        val idx = state.visibleGoals.indexOfFirst { it.id == target.id }
        ModalBottomSheet(onDismissRequest = { state.menuGoal = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = target.text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text(strings.edit) },
                    leadingContent = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    modifier = Modifier.clickable {
                        state.editorGoal = target
                        state.menuGoal = null
                    }
                )
                if (idx > 0) {
                    ListItem(
                        headlineContent = { Text(strings.moveUp) },
                        leadingContent = { Icon(Icons.Filled.ArrowUpward, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onMoveGoal(state.visibleGoals, idx, idx - 1)
                            state.menuGoal = null
                        }
                    )
                }
                if (idx in 0 until state.visibleGoals.lastIndex) {
                    ListItem(
                        headlineContent = { Text(strings.moveDown) },
                        leadingContent = { Icon(Icons.Filled.ArrowDownward, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onMoveGoal(state.visibleGoals, idx, idx + 1)
                            state.menuGoal = null
                        }
                    )
                }
                if (target.parentGoalId != null) {
                    ListItem(
                        headlineContent = { Text(strings.unlinkGoal) },
                        leadingContent = { Icon(Icons.Filled.LinkOff, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onLinkGoal(target, null)
                            state.menuGoal = null
                        }
                    )
                }
                ListItem(
                    headlineContent = { Text(strings.delete, color = MaterialTheme.colorScheme.error) },
                    leadingContent = {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    modifier = Modifier.clickable {
                        onDeleteGoal(target)
                        state.menuGoal = null
                    }
                )
            }
        }
    }

    if (state.showCreateSheet) {
        GoalEditorSheet(
            existingGoal = null,
            initialScope = state.selectedScope,
            referenceDate = referenceDate,
            weekKey = state.weekKey,
            monthKey = state.monthKey,
            quarterKey = state.quarterKey,
            yearKey = state.yearKey,
            allGoals = allGoals,
            onDismiss = { state.showCreateSheet = false },
            onSaveNew = { scope, pKey, text, parentId, category, targetDate ->
                onAddGoal(scope, pKey, text, parentId, category, targetDate)
                state.selectedScope = scope
                state.showCreateSheet = false
            },
            onSaveEdit = { }
        )
    }

    state.editorGoal?.let { target ->
        GoalEditorSheet(
            existingGoal = target,
            initialScope = target.goalScopeEnum(),
            referenceDate = referenceDate,
            weekKey = state.weekKey,
            monthKey = state.monthKey,
            quarterKey = state.quarterKey,
            yearKey = state.yearKey,
            allGoals = allGoals,
            onDismiss = { state.editorGoal = null },
            onSaveNew = { _, _, _, _, _, _ -> },
            onSaveEdit = { updated ->
                onUpdateGoal(updated)
                state.editorGoal = null
            }
        )
    }

    if (state.showPeriodPicker) {
        GoalPeriodPickerSheet(
            state = state,
            allGoals = allGoals,
            onDismiss = { state.showPeriodPicker = false }
        )
    }

    val prevKey = state.prevPeriodKey
    if (state.showCarryOverConfirm && prevKey != null) {
        AlertDialog(
            onDismissRequest = { state.showCarryOverConfirm = false },
            title = { Text(strings.carryOverConfirmTitle) },
            text = { Text(strings.carryOverConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCarryOver(state.selectedScope, prevKey, state.activePeriodKey)
                        state.showCarryOverConfirm = false
                    }
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { state.showCarryOverConfirm = false }) { Text(strings.cancel) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GoalPeriodPickerSheet(
    state: FlexibleGoalsHubState,
    allGoals: List<GoalEntity>,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val isArabic = LocalLayoutDirection.current == LayoutDirection.Rtl
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pickerYear by remember { mutableIntStateOf(state.monthKey.year) }

    val monthGoalCounts = remember(allGoals, pickerYear) {
        (1..12).associateWith { m ->
            val key = MonthKey(pickerYear, m).toIsoString()
            allGoals.count { it.scope == GoalScope.MONTH.name && it.periodKey == key }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (isArabic) "اختر الفترة أو الشهر" else "Zeitraum wählen",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )

            // Quick Current Horizon Buttons
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PeriodQuickChip(
                    label = if (isArabic) "الأسبوع الحالي" else "Diese Woche",
                    selected = state.selectedScope == GoalScope.WEEK && state.weekKey == state.today.toIsoWeekKey(),
                    testTag = "period_pick_this_week",
                    onClick = {
                        state.selectedScope = GoalScope.WEEK
                        state.weekKey = state.today.toIsoWeekKey()
                        state.selectedCustomCategory = null
                        onDismiss()
                    }
                )
                PeriodQuickChip(
                    label = if (isArabic) "الأسبوع القادم" else "Nächste Woche",
                    selected = false,
                    testTag = "period_pick_next_week",
                    onClick = {
                        state.selectedScope = GoalScope.WEEK
                        state.weekKey = DateGridHelper.shiftWeekKey(state.today.toIsoWeekKey(), 1)
                        state.selectedCustomCategory = null
                        onDismiss()
                    }
                )
                PeriodQuickChip(
                    label = if (isArabic) "الشهر الحالي" else "Dieser Monat",
                    selected = state.selectedScope == GoalScope.MONTH && state.monthKey == MonthKey(state.today.year, state.today.month),
                    testTag = "period_pick_this_month",
                    onClick = {
                        state.selectedScope = GoalScope.MONTH
                        state.monthKey = MonthKey(state.today.year, state.today.month)
                        state.selectedCustomCategory = null
                        onDismiss()
                    }
                )
                PeriodQuickChip(
                    label = if (isArabic) "اليوم" else "Heute",
                    selected = state.selectedScope == GoalScope.DAY,
                    testTag = "period_pick_today",
                    onClick = {
                        state.selectedScope = GoalScope.DAY
                        state.selectedCustomCategory = null
                        onDismiss()
                    }
                )
                PeriodQuickChip(
                    label = strings.customGoals,
                    selected = state.selectedScope == GoalScope.CUSTOM,
                    testTag = "period_pick_custom",
                    onClick = {
                        state.selectedScope = GoalScope.CUSTOM
                        state.selectedCustomCategory = null
                        onDismiss()
                    }
                )
            }

            HorizontalDivider()

            // Year Stepper + Direct 12-Month Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "اختر أي شهر" else "Monat wählen",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { pickerYear-- },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                    }
                    Text(
                        text = "$pickerYear",
                        fontFamily = DisplayFontFamily,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    IconButton(
                        onClick = { pickerYear++ },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..12).chunked(3).forEach { rowMonths ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowMonths.forEach { m ->
                            val candidate = MonthKey(pickerYear, m)
                            val isSelected = state.selectedScope == GoalScope.MONTH && state.monthKey == candidate
                            val count = monthGoalCounts[m] ?: 0
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                onClick = {
                                    state.selectedScope = GoalScope.MONTH
                                    state.monthKey = candidate
                                    state.selectedCustomCategory = null
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("period_pick_month_${pickerYear}_$m")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = strings.monthName(m),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (count > 0) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "($count)",
                                            fontFamily = DisplayFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                            else adatyColors.emeraldAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quarters & Full Year Shortcuts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (1..4).forEach { q ->
                    val qKey = "$pickerYear-Q$q"
                    val isSel = state.selectedScope == GoalScope.QUARTER && state.quarterKey == qKey
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSel) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                        onClick = {
                            state.selectedScope = GoalScope.QUARTER
                            state.quarterKey = qKey
                            state.selectedCustomCategory = null
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Q$q",
                                fontFamily = DisplayFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = {
                    state.selectedScope = GoalScope.YEAR
                    state.yearKey = pickerYear.toString().padStart(4, '0')
                    state.selectedCustomCategory = null
                    onDismiss()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "${strings.yearGoals} ($pickerYear)",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PeriodQuickChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FlexibleGoalRow(
    goal: GoalEntity,
    today: DateKey,
    childrenDone: Int,
    childrenTotal: Int,
    parentLabel: String?,
    onToggle: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current

    val boxBg = if (goal.done) adatyColors.emeraldAccent else Color.Transparent
    val boxBorder = if (goal.done) adatyColors.emeraldAccent else MaterialTheme.colorScheme.outline

    val deadlineBadge: Pair<String, Boolean>? = remember(goal.targetDate, today, strings) {
        val td = goal.targetDate?.takeIf { it.length == 10 } ?: return@remember null
        val target = DateKey.parseOrNull(td) ?: return@remember null
        val diff = today.daysUntil(target)
        val label = when {
            diff < 0 -> "${strings.goalOverdueLabel} (${-diff} ${strings.streakDaysUnit})"
            diff == 0 -> strings.goalDueTodayLabel
            else -> "${strings.goalDaysLeftPrefix} $diff ${strings.streakDaysUnit}"
        }
        Pair(label, diff < 0)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .combinedClickable(
                onClick = onToggle,
                onLongClick = onOpenMenu
            )
            .padding(start = 12.dp, end = 4.dp, top = 7.dp, bottom = 7.dp)
            .testTag("goal_row_${goal.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(GoalsBadgeShape)
                .background(boxBg)
                .border(1.5.dp, boxBorder, GoalsBadgeShape),
            contentAlignment = Alignment.Center
        ) {
            if (goal.done) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = goal.text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (goal.done) FontWeight.Normal else FontWeight.Medium,
                color = if (goal.done) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (goal.done) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (!goal.category.isNullOrBlank() || deadlineBadge != null || !parentLabel.isNullOrBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!goal.category.isNullOrBlank()) {
                        Surface(
                            shape = GoalsBadgeShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = goal.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    if (deadlineBadge != null) {
                        val (text, isOverdue) = deadlineBadge
                        Surface(
                            shape = GoalsBadgeShape,
                            color = if (isOverdue && !goal.done) MaterialTheme.colorScheme.errorContainer
                            else adatyColors.emeraldSoft.copy(alpha = 0.75f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = if (isOverdue && !goal.done) MaterialTheme.colorScheme.error
                                    else adatyColors.emeraldAccent,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOverdue && !goal.done) MaterialTheme.colorScheme.onErrorContainer
                                    else adatyColors.emeraldAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    if (!parentLabel.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = parentLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (childrenTotal > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "$childrenDone/$childrenTotal",
                    fontFamily = DisplayFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        IconButton(
            onClick = onOpenMenu,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = strings.edit,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GoalEditorSheet(
    existingGoal: GoalEntity?,
    initialScope: GoalScope,
    referenceDate: DateKey,
    weekKey: String,
    monthKey: MonthKey,
    quarterKey: String,
    yearKey: String,
    allGoals: List<GoalEntity>,
    onDismiss: () -> Unit,
    onSaveNew: (scope: GoalScope, periodKey: String, text: String, parentGoalId: Long?, category: String?, targetDate: String?) -> Unit,
    onSaveEdit: (GoalEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { DateKey.today() }

    var text by remember(existingGoal) { mutableStateOf(existingGoal?.text.orEmpty()) }
    var scope by remember(existingGoal, initialScope) { mutableStateOf(existingGoal?.goalScopeEnum() ?: initialScope) }
    var category by remember(existingGoal) { mutableStateOf(existingGoal?.category.orEmpty()) }
    var targetDate by remember(existingGoal) { mutableStateOf(existingGoal?.targetDate) }
    var parentGoalId by remember(existingGoal) { mutableStateOf(existingGoal?.parentGoalId) }

    val availableParents = remember(allGoals, scope, existingGoal?.id, weekKey, monthKey, quarterKey, yearKey) {
        parentGoalsForScope(
            scope = scope,
            allGoals = allGoals.filter { it.id != existingGoal?.id },
            weekKey = weekKey,
            monthIso = monthKey.toIsoString(),
            quarterKey = quarterKey,
            yearKey = yearKey
        )
    }

    val allScopes = remember {
        listOf(
            GoalScope.DAY,
            GoalScope.WEEK,
            GoalScope.MONTH,
            GoalScope.QUARTER,
            GoalScope.YEAR,
            GoalScope.CUSTOM
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existingGoal == null) strings.addDetailedGoal else strings.edit,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(strings.addGoalPlaceholder) },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_editor_text_input")
            )

            // Scope Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.goalScopeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allScopes.forEach { s ->
                        val selected = scope == s
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    scope = s
                                    parentGoalId = null
                                }
                                .testTag("goal_editor_scope_${s.name.lowercase()}")
                        ) {
                            Text(
                                text = scopeShortLabel(s, strings),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Category / Project Tag
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.goalCategoryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    strings.goalCategoryPresets.forEach { preset ->
                        val chosen = category == preset
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (chosen) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { category = if (chosen) "" else preset }
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (chosen) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    placeholder = { Text(strings.goalCategoryPlaceholder) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Target Deadline Presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.goalDeadlineLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (targetDate != null) {
                        TextButton(onClick = { targetDate = null }) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(strings.none, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                val deadlinePresets = remember(today, strings) {
                    listOf(
                        strings.goalDeadlinePreset14d to today.plusDays(14).toIsoString(),
                        strings.goalDeadlinePreset1m to today.plusDays(30).toIsoString(),
                        strings.goalDeadlinePreset3m to today.plusDays(90).toIsoString(),
                        strings.goalDeadlinePreset6m to today.plusDays(180).toIsoString(),
                        strings.goalDeadlinePreset1y to today.plusDays(365).toIsoString()
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    deadlinePresets.forEach { (label, iso) ->
                        val chosen = targetDate == iso
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (chosen) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { targetDate = if (chosen) null else iso }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (chosen) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                val currentTarget = targetDate
                val parsedTarget = currentTarget?.let { DateKey.parseOrNull(it) }
                if (parsedTarget != null) {
                    val parsed = parsedTarget
                    Text(
                        text = "${parsed.day} ${strings.monthName(parsed.month)} ${parsed.year}",
                        fontFamily = DisplayFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Optional Parent Goal Link
            if (availableParents.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.linkToParentGoal,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableParents.take(8).forEach { parent ->
                            val chosen = parentGoalId == parent.id
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (chosen) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { parentGoalId = if (chosen) null else parent.id }
                            ) {
                                Text(
                                    text = parent.text,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (chosen) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val cleaned = text.trim()
                    if (cleaned.isEmpty()) return@Button
                    val pKey = when (scope) {
                        GoalScope.DAY -> referenceDate.toIsoString()
                        GoalScope.WEEK -> weekKey
                        GoalScope.MONTH -> monthKey.toIsoString()
                        GoalScope.QUARTER -> quarterKey
                        GoalScope.YEAR -> yearKey
                        GoalScope.CUSTOM -> CUSTOM_PERIOD_KEY
                    }
                    if (existingGoal == null) {
                        onSaveNew(
                            scope,
                            pKey,
                            cleaned,
                            parentGoalId,
                            category.trim().takeIf { it.isNotEmpty() },
                            targetDate
                        )
                    } else {
                        onSaveEdit(
                            existingGoal.copy(
                                scope = scope.name,
                                periodKey = if (existingGoal.goalScopeEnum() == scope) existingGoal.periodKey else pKey,
                                text = cleaned,
                                parentGoalId = parentGoalId,
                                category = category.trim().takeIf { it.isNotEmpty() },
                                targetDate = targetDate
                            )
                        )
                    }
                },
                enabled = text.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("goal_editor_save_btn")
            ) {
                Text(
                    text = strings.save,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun scopeShortLabel(scope: GoalScope, strings: AppStrings): String = when (scope) {
    GoalScope.DAY -> strings.navDay
    GoalScope.WEEK -> strings.weekTitlePrefix
    GoalScope.MONTH -> strings.navMonth
    GoalScope.QUARTER -> strings.quarterGoals
    GoalScope.YEAR -> strings.yearGoals
    GoalScope.CUSTOM -> strings.customGoals
}

private fun formatPeriodLabel(
    scope: GoalScope,
    referenceDate: DateKey,
    weekKey: String,
    monthKey: MonthKey,
    quarterKey: String,
    yearKey: String,
    strings: AppStrings
): String = when (scope) {
    GoalScope.DAY -> "${referenceDate.day} ${strings.monthName(referenceDate.month)} ${referenceDate.year}"
    GoalScope.WEEK -> "${strings.weekGoals} • ${strings.weekTitlePrefix} ${DateGridHelper.weekNumberFromKey(weekKey)}"
    GoalScope.MONTH -> "${strings.monthGoals} • ${strings.monthName(monthKey.month)} ${monthKey.year}"
    GoalScope.QUARTER -> "${strings.quarterGoals} • ${strings.quarterShort}${DateGridHelper.quarterNumberFromKey(quarterKey)} ${DateGridHelper.quarterYearFromKey(quarterKey)}"
    GoalScope.YEAR -> "${strings.yearGoals} • $yearKey"
    GoalScope.CUSTOM -> strings.customGoals
}

private fun parentGoalsForScope(
    scope: GoalScope,
    allGoals: List<GoalEntity>,
    weekKey: String,
    monthIso: String,
    quarterKey: String,
    yearKey: String
): List<GoalEntity> = when (scope) {
    GoalScope.DAY -> allGoals.filter { it.scope == GoalScope.WEEK.name && it.periodKey == weekKey }
    GoalScope.WEEK -> allGoals.filter { it.scope == GoalScope.MONTH.name && it.periodKey == monthIso }
    GoalScope.MONTH -> allGoals.filter {
        (it.scope == GoalScope.QUARTER.name && it.periodKey == quarterKey) ||
            (it.scope == GoalScope.YEAR.name && it.periodKey == yearKey)
    }
    GoalScope.QUARTER -> allGoals.filter { it.scope == GoalScope.YEAR.name && it.periodKey == yearKey }
    GoalScope.YEAR -> allGoals.filter { it.scope == GoalScope.CUSTOM.name }
    GoalScope.CUSTOM -> allGoals.filter { it.scope == GoalScope.YEAR.name && it.periodKey == yearKey }
}
