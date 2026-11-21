package com.example.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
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

/**
 * Executive Multi-Horizon Goals Hub right on the Home screen.
 * Supports: Day, Week, Month, Quarter (3 Months), Year, and Custom freeform goals
 * with categories/projects, optional target deadlines, parent linking, and carry-over.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FlexibleGoalsHub(
    referenceDate: DateKey,
    allGoals: List<GoalEntity>,
    onAddGoal: (scope: GoalScope, periodKey: String, text: String, parentGoalId: Long?, category: String?, targetDate: String?) -> Unit,
    onToggleGoal: (GoalEntity) -> Unit,
    onUpdateGoal: (GoalEntity) -> Unit,
    onDeleteGoal: (GoalEntity) -> Unit,
    onMoveGoal: (List<GoalEntity>, Int, Int) -> Unit,
    onLinkGoal: (GoalEntity, Long?) -> Unit,
    onCarryOver: (GoalScope, String, String) -> Unit,
    onOpenWeek: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val haptic = LocalHapticFeedback.current
    val today = remember { DateKey.today() }

    val scopes = remember {
        listOf(
            GoalScope.WEEK,
            GoalScope.MONTH,
            GoalScope.QUARTER,
            GoalScope.YEAR,
            GoalScope.CUSTOM,
            GoalScope.DAY
        )
    }

    var selectedScope by remember { mutableStateOf(GoalScope.WEEK) }
    var weekKey by remember(referenceDate) { mutableStateOf(referenceDate.toIsoWeekKey()) }
    var monthKey by remember(referenceDate) { mutableStateOf(MonthKey(referenceDate.year, referenceDate.month)) }
    var quarterKey by remember(referenceDate) { mutableStateOf(referenceDate.toQuarterKey()) }
    var yearKey by remember(referenceDate) { mutableStateOf(referenceDate.toYearKey()) }
    var selectedCustomCategory by remember { mutableStateOf<String?>(null) }

    var quickInput by remember { mutableStateOf("") }
    var menuGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var editorGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showCarryOverConfirm by remember { mutableStateOf(false) }

    val activePeriodKey = when (selectedScope) {
        GoalScope.DAY -> referenceDate.toIsoString()
        GoalScope.WEEK -> weekKey
        GoalScope.MONTH -> monthKey.toIsoString()
        GoalScope.QUARTER -> quarterKey
        GoalScope.YEAR -> yearKey
        GoalScope.CUSTOM -> CUSTOM_PERIOD_KEY
    }

    val prevPeriodKey: String? = when (selectedScope) {
        GoalScope.DAY -> referenceDate.plusDays(-1).toIsoString()
        GoalScope.WEEK -> DateGridHelper.shiftWeekKey(weekKey, -1)
        GoalScope.MONTH -> monthKey.plusMonths(-1).toIsoString()
        GoalScope.QUARTER -> DateGridHelper.shiftQuarterKey(quarterKey, -1)
        GoalScope.YEAR -> DateGridHelper.shiftYearKey(yearKey, -1)
        GoalScope.CUSTOM -> null
    }

    val rawScopeGoals = remember(allGoals, selectedScope, activePeriodKey) {
        if (selectedScope == GoalScope.CUSTOM) {
            allGoals.filter { it.scope == GoalScope.CUSTOM.name }
        } else {
            allGoals.filter { it.scope == selectedScope.name && it.periodKey == activePeriodKey }
        }
    }

    val customCategories = remember(allGoals) {
        allGoals
            .filter { it.scope == GoalScope.CUSTOM.name }
            .mapNotNull { it.category?.trim()?.takeIf { c -> c.isNotEmpty() } }
            .distinct()
    }

    val visibleGoals = remember(rawScopeGoals, selectedScope, selectedCustomCategory) {
        if (selectedScope == GoalScope.CUSTOM && selectedCustomCategory != null) {
            rawScopeGoals.filter { it.category == selectedCustomCategory }
        } else {
            rawScopeGoals
        }
    }

    val prevUnfinishedCount = remember(allGoals, selectedScope, prevPeriodKey) {
        if (prevPeriodKey == null) 0
        else allGoals.count { it.scope == selectedScope.name && it.periodKey == prevPeriodKey && !it.done }
    }

    val availableParentGoals = remember(allGoals, selectedScope, referenceDate, weekKey, monthKey, quarterKey, yearKey) {
        parentGoalsForScope(
            scope = selectedScope,
            allGoals = allGoals,
            weekKey = weekKey,
            monthIso = monthKey.toIsoString(),
            quarterKey = quarterKey,
            yearKey = yearKey
        )
    }

    val doneCount = visibleGoals.count { it.done }
    val totalCount = visibleGoals.size
    val progress = if (totalCount > 0) doneCount.toFloat() / totalCount.toFloat() else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("flexible_goals_hub"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // --- Executive Header ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = strings.goalsHubTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = formatPeriodLabel(
                                scope = selectedScope,
                                referenceDate = referenceDate,
                                weekKey = weekKey,
                                monthKey = monthKey,
                                quarterKey = quarterKey,
                                yearKey = yearKey,
                                strings = strings
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FilledTonalButton(
                    onClick = { showCreateSheet = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("goals_hub_add_detailed_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.addDetailedGoal,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // --- Horizontal 6-Horizon Switcher Pills ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                scopes.forEach { scope ->
                    val selected = scope == selectedScope
                    val pKey = when (scope) {
                        GoalScope.DAY -> referenceDate.toIsoString()
                        GoalScope.WEEK -> weekKey
                        GoalScope.MONTH -> monthKey.toIsoString()
                        GoalScope.QUARTER -> quarterKey
                        GoalScope.YEAR -> yearKey
                        GoalScope.CUSTOM -> CUSTOM_PERIOD_KEY
                    }
                    val scopeCount = if (scope == GoalScope.CUSTOM) {
                        allGoals.count { it.scope == GoalScope.CUSTOM.name }
                    } else {
                        allGoals.count { it.scope == scope.name && it.periodKey == pKey }
                    }
                    val scopeDone = if (scope == GoalScope.CUSTOM) {
                        allGoals.count { it.scope == GoalScope.CUSTOM.name && it.done }
                    } else {
                        allGoals.count { it.scope == scope.name && it.periodKey == pKey && it.done }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedScope = scope
                                selectedCustomCategory = null
                            }
                            .testTag("goal_scope_tab_${scope.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = scopeShortLabel(scope, strings),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            )
                            if (scopeCount > 0) {
                                Text(
                                    text = "$scopeDone/$scopeCount",
                                    fontFamily = DisplayFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                    else adatyColors.emeraldAccent
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // --- Period Stepper + Progress Bar Row ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (totalCount > 0 && doneCount == totalCount) adatyColors.emeraldSoft
                        else MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "$doneCount/$totalCount",
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (totalCount > 0 && doneCount == totalCount) adatyColors.emeraldAccent
                            else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = adatyColors.emeraldAccent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }

                // Period navigation arrows for Week / Month / Quarter / Year
                if (selectedScope in listOf(GoalScope.WEEK, GoalScope.MONTH, GoalScope.QUARTER, GoalScope.YEAR)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectedScope == GoalScope.WEEK) {
                            TextButton(
                                onClick = { onOpenWeek(weekKey) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text(
                                    text = strings.openWeekDetails,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                when (selectedScope) {
                                    GoalScope.WEEK -> weekKey = DateGridHelper.shiftWeekKey(weekKey, -1)
                                    GoalScope.MONTH -> monthKey = monthKey.plusMonths(-1)
                                    GoalScope.QUARTER -> quarterKey = DateGridHelper.shiftQuarterKey(quarterKey, -1)
                                    GoalScope.YEAR -> yearKey = DateGridHelper.shiftYearKey(yearKey, -1)
                                    else -> Unit
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous period",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                when (selectedScope) {
                                    GoalScope.WEEK -> weekKey = DateGridHelper.shiftWeekKey(weekKey, 1)
                                    GoalScope.MONTH -> monthKey = monthKey.plusMonths(1)
                                    GoalScope.QUARTER -> quarterKey = DateGridHelper.shiftQuarterKey(quarterKey, 1)
                                    GoalScope.YEAR -> yearKey = DateGridHelper.shiftYearKey(yearKey, 1)
                                    else -> Unit
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next period",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Custom category filter chips when CUSTOM scope has categories
            if (selectedScope == GoalScope.CUSTOM && customCategories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val allSelected = selectedCustomCategory == null
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (allSelected) adatyColors.emeraldSoft else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { selectedCustomCategory = null }
                    ) {
                        Text(
                            text = strings.exportScopeAll,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (allSelected) adatyColors.emeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    customCategories.forEach { cat ->
                        val catSel = selectedCustomCategory == cat
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (catSel) adatyColors.emeraldSoft else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { selectedCustomCategory = if (catSel) null else cat }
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

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Carry-over banner
            if (prevUnfinishedCount > 0 && prevPeriodKey != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${strings.carryOverBannerTitle} ($prevUnfinishedCount)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = { showCarryOverConfirm = true },
                        modifier = Modifier.testTag("goals_hub_carry_over_btn")
                    ) {
                        Text(
                            text = strings.carryOverAction,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Goals List
            if (visibleGoals.isEmpty()) {
                Text(
                    text = strings.goalsEmptyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                )
            } else {
                visibleGoals.forEachIndexed { index, goal ->
                    val children = remember(allGoals, goal.id) {
                        allGoals.filter { it.parentGoalId == goal.id }
                    }
                    val parentGoal = remember(allGoals, goal.parentGoalId) {
                        goal.parentGoalId?.let { pid -> allGoals.firstOrNull { it.id == pid } }
                    }

                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart || value == SwipeToDismissBoxValue.StartToEnd) {
                                onDeleteGoal(goal)
                                true
                            } else false
                        }
                    )

                    SwipeToDismissBox(
                        state = dismissState,
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = strings.delete,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    ) {
                        FlexibleGoalRow(
                            goal = goal,
                            today = today,
                            childrenDone = children.count { it.done },
                            childrenTotal = children.size,
                            parentLabel = parentGoal?.text,
                            onToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleGoal(goal)
                            },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuGoal = goal
                            }
                        )
                    }

                    if (index < visibleGoals.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            // Fast One-Line Quick Add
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
                    if (quickInput.isEmpty()) {
                        Text(
                            text = strings.addGoalPlaceholder,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = quickInput,
                        onValueChange = { quickInput = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (quickInput.isNotBlank()) {
                                    onAddGoal(
                                        selectedScope,
                                        activePeriodKey,
                                        quickInput.trim(),
                                        null,
                                        selectedCustomCategory,
                                        null
                                    )
                                    quickInput = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goals_hub_quick_input")
                    )
                }
                if (quickInput.isNotBlank()) {
                    IconButton(
                        onClick = {
                            onAddGoal(
                                selectedScope,
                                activePeriodKey,
                                quickInput.trim(),
                                null,
                                selectedCustomCategory,
                                null
                            )
                            quickInput = ""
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

    // Long-press Action Sheet
    menuGoal?.let { target ->
        val idx = visibleGoals.indexOfFirst { it.id == target.id }
        ModalBottomSheet(onDismissRequest = { menuGoal = null }) {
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
                        editorGoal = target
                        menuGoal = null
                    }
                )
                if (idx > 0) {
                    ListItem(
                        headlineContent = { Text(strings.moveUp) },
                        leadingContent = { Icon(Icons.Filled.ArrowUpward, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onMoveGoal(visibleGoals, idx, idx - 1)
                            menuGoal = null
                        }
                    )
                }
                if (idx in 0 until visibleGoals.lastIndex) {
                    ListItem(
                        headlineContent = { Text(strings.moveDown) },
                        leadingContent = { Icon(Icons.Filled.ArrowDownward, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onMoveGoal(visibleGoals, idx, idx + 1)
                            menuGoal = null
                        }
                    )
                }
                if (target.parentGoalId != null) {
                    ListItem(
                        headlineContent = { Text(strings.unlinkGoal) },
                        leadingContent = { Icon(Icons.Filled.LinkOff, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onLinkGoal(target, null)
                            menuGoal = null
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
                        menuGoal = null
                    }
                )
            }
        }
    }

    // Create Detailed Goal Bottom Sheet
    if (showCreateSheet) {
        GoalEditorSheet(
            existingGoal = null,
            initialScope = selectedScope,
            referenceDate = referenceDate,
            weekKey = weekKey,
            monthKey = monthKey,
            quarterKey = quarterKey,
            yearKey = yearKey,
            allGoals = allGoals,
            onDismiss = { showCreateSheet = false },
            onSaveNew = { scope, pKey, text, parentId, category, targetDate ->
                onAddGoal(scope, pKey, text, parentId, category, targetDate)
                selectedScope = scope
                showCreateSheet = false
            },
            onSaveEdit = { }
        )
    }

    // Edit Existing Goal Bottom Sheet
    editorGoal?.let { target ->
        GoalEditorSheet(
            existingGoal = target,
            initialScope = target.goalScopeEnum(),
            referenceDate = referenceDate,
            weekKey = weekKey,
            monthKey = monthKey,
            quarterKey = quarterKey,
            yearKey = yearKey,
            allGoals = allGoals,
            onDismiss = { editorGoal = null },
            onSaveNew = { _, _, _, _, _, _ -> },
            onSaveEdit = { updated ->
                onUpdateGoal(updated)
                editorGoal = null
            }
        )
    }

    // Carry-over confirm dialog
    if (showCarryOverConfirm && prevPeriodKey != null) {
        AlertDialog(
            onDismissRequest = { showCarryOverConfirm = false },
            title = { Text(strings.carryOverConfirmTitle) },
            text = { Text(strings.carryOverConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCarryOver(selectedScope, prevPeriodKey, activePeriodKey)
                        showCarryOverConfirm = false
                    }
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showCarryOverConfirm = false }) { Text(strings.cancel) }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun FlexibleGoalRow(
    goal: GoalEntity,
    today: DateKey,
    childrenDone: Int,
    childrenTotal: Int,
    parentLabel: String?,
    onToggle: () -> Unit,
    onLongPress: () -> Unit
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current

    val boxBg by animateColorAsState(
        targetValue = if (goal.done) adatyColors.emeraldAccent else Color.Transparent,
        label = "flex_goal_check_bg"
    )
    val boxBorder = if (goal.done) adatyColors.emeraldAccent else MaterialTheme.colorScheme.outline

    val deadlineBadge: Pair<String, Boolean>? = remember(goal.targetDate, today, strings) {
        val td = goal.targetDate?.takeIf { it.length == 10 } ?: return@remember null
        val target = DateKey.parse(td)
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
            .background(MaterialTheme.colorScheme.surface)
            .combinedClickable(
                onClick = onToggle,
                onLongClick = onLongPress
            )
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .testTag("goal_row_${goal.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(21.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(boxBg)
                .border(1.5.dp, boxBorder, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (goal.done) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!goal.category.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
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
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (deadlineBadge != null) {
                        val (text, isOverdue) = deadlineBadge
                        Surface(
                            shape = RoundedCornerShape(6.dp),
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
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (!parentLabel.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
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
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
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

                if (targetDate != null) {
                    val parsed = DateKey.parse(targetDate!!)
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
