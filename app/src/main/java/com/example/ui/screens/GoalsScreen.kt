package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.GoalEntity
import com.example.data.GoalScope
import com.example.data.GoalTreeEngine
import com.example.data.GoalTreeNode
import com.example.localization.AppStrings
import com.example.localization.LocalAppStrings
import com.example.ui.GoalsUiState
import com.example.ui.components.ScreenContentSkeleton
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey

private val GoalCardShape = RoundedCornerShape(14.dp)
private val GoalPillShape = RoundedCornerShape(999.dp)
private val GoalsScreenScopes = listOf(
    GoalScope.WEEK,
    GoalScope.MONTH,
    GoalScope.QUARTER,
    GoalScope.YEAR,
    GoalScope.CUSTOM,
    GoalScope.DAY
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsScreen(
    uiState: GoalsUiState,
    initialScope: GoalScope? = null,
    onInitialScopeConsumed: () -> Unit = {},
    onBack: () -> Unit,
    onAddGoal: (scope: GoalScope, periodKey: String, text: String, parentGoalId: Long?, category: String?, targetDate: String?) -> Unit,
    onToggleGoal: (GoalEntity) -> Unit,
    onUpdateGoal: (GoalEntity) -> Unit,
    onDeleteGoal: (GoalEntity) -> Unit,
    onMoveGoal: (List<GoalEntity>, Int, Int) -> Unit,
    onLinkGoal: (GoalEntity, Long?) -> Unit,
    onCarryOverGoals: (GoalScope, String, String) -> Unit,
    onCopyGoalToPeriod: (goal: GoalEntity, targetScope: GoalScope, targetPeriodKey: String, includeChildren: Boolean) -> Unit,
    onLinkGoalsTogether: (source: GoalEntity, target: GoalEntity) -> Unit = { _, _ -> },
    onUnlinkGoalSync: (GoalEntity) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    if (!uiState.isLoaded) {
        ScreenContentSkeleton(cardHeights = listOf(56, 72, 72, 72))
        return
    }

    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val today = remember { DateKey.today() }

    var selectedScope by remember { mutableStateOf(initialScope ?: GoalScope.MONTH) }
    var weekKey by remember(uiState.selectedWeekKey) { mutableStateOf(uiState.selectedWeekKey) }
    var monthKey by remember(uiState.selectedMonth) { mutableStateOf(uiState.selectedMonth) }
    var quarterKey by remember(uiState.selectedDate) { mutableStateOf(uiState.selectedDate.toQuarterKey()) }
    var yearKey by remember(uiState.selectedDate) { mutableStateOf(uiState.selectedDate.toYearKey()) }
    var dayKey by remember(uiState.selectedDate) { mutableStateOf(uiState.selectedDate) }

    LaunchedEffect(initialScope) {
        if (initialScope != null) {
            selectedScope = initialScope
            onInitialScopeConsumed()
        }
    }

    var collapsedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var quickInput by remember { mutableStateOf(TextFieldValue("")) }
    var subGoalParent by remember { mutableStateOf<GoalEntity?>(null) }
    var subGoalInput by remember { mutableStateOf(TextFieldValue("")) }
    var menuGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var editingGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var copyingGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var linkingSourceGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var deletingLinkedGoal by remember { mutableStateOf<Pair<GoalEntity, Int>?>(null) }
    var showPeriodPicker by remember { mutableStateOf(false) }

    val activePeriodKey = when (selectedScope) {
        GoalScope.DAY -> dayKey.toIsoString()
        GoalScope.WEEK -> weekKey
        GoalScope.MONTH -> monthKey.toIsoString()
        GoalScope.QUARTER -> quarterKey
        GoalScope.YEAR -> yearKey
        GoalScope.CUSTOM -> "custom"
    }

    val prevPeriodKey: String? = when (selectedScope) {
        GoalScope.DAY -> dayKey.plusDays(-1).toIsoString()
        GoalScope.WEEK -> DateGridHelper.shiftWeekKey(weekKey, -1)
        GoalScope.MONTH -> monthKey.plusMonths(-1).toIsoString()
        GoalScope.QUARTER -> DateGridHelper.shiftQuarterKey(quarterKey, -1)
        GoalScope.YEAR -> DateGridHelper.shiftYearKey(yearKey, -1)
        GoalScope.CUSTOM -> null
    }

    val scopedGoals = remember(uiState.goals, selectedScope, activePeriodKey) {
        if (selectedScope == GoalScope.CUSTOM) {
            uiState.goals.filter { it.scope == GoalScope.CUSTOM.name }
        } else {
            uiState.goals.filter { it.scope == selectedScope.name && it.periodKey == activePeriodKey }
        }
    }

    val prevUnfinishedCount = remember(uiState.goals, selectedScope, prevPeriodKey) {
        if (prevPeriodKey == null) 0
        else uiState.goals.count { it.scope == selectedScope.name && it.periodKey == prevPeriodKey && !it.done }
    }

    val visibleNodes = remember(scopedGoals, collapsedIds) {
        GoalTreeEngine.buildVisibleTree(
            scopedGoals = scopedGoals,
            collapsedIds = collapsedIds
        )
    }

    val doneCount = remember(scopedGoals) { scopedGoals.count { it.done } }
    val totalCount = scopedGoals.size
    val progress = if (totalCount > 0) doneCount.toFloat() / totalCount.toFloat() else 0f

    val canStep = selectedScope != GoalScope.CUSTOM
    val isCurrent = when (selectedScope) {
        GoalScope.DAY -> dayKey == today
        GoalScope.WEEK -> weekKey == today.toIsoWeekKey()
        GoalScope.MONTH -> monthKey == MonthKey(today.year, today.month)
        GoalScope.QUARTER -> quarterKey == today.toQuarterKey()
        GoalScope.YEAR -> yearKey == today.toYearKey()
        GoalScope.CUSTOM -> true
    }

    fun stepPeriod(delta: Int) {
        when (selectedScope) {
            GoalScope.DAY -> dayKey = dayKey.plusDays(delta)
            GoalScope.WEEK -> weekKey = DateGridHelper.shiftWeekKey(weekKey, delta)
            GoalScope.MONTH -> monthKey = monthKey.plusMonths(delta)
            GoalScope.QUARTER -> quarterKey = DateGridHelper.shiftQuarterKey(quarterKey, delta)
            GoalScope.YEAR -> yearKey = DateGridHelper.shiftYearKey(yearKey, delta)
            GoalScope.CUSTOM -> Unit
        }
    }

    fun jumpCurrent() {
        dayKey = today
        weekKey = today.toIsoWeekKey()
        monthKey = MonthKey(today.year, today.month)
        quarterKey = today.toQuarterKey()
        yearKey = today.toYearKey()
    }

    fun submitQuickGoal() {
        val cleaned = quickInput.text.trim()
        if (cleaned.isNotEmpty()) {
            quickInput = TextFieldValue("", TextRange.Zero)
            onAddGoal(selectedScope, activePeriodKey, cleaned, null, null, null)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
    ) {
        // Top Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("goals_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.close
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Flag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRtl) "الأهداف" else "Ziele",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = GoalPillShape,
                        color = if (totalCount > 0 && doneCount == totalCount) adatyColors.emeraldSoft
                        else MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "$doneCount/$totalCount",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (totalCount > 0 && doneCount == totalCount) adatyColors.emeraldAccent
                            else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                // Scope Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GoalsScreenScopes.forEach { scope ->
                        val selected = scope == selectedScope
                        Surface(
                            shape = GoalPillShape,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            onClick = { selectedScope = scope },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("goals_scope_${scope.name.lowercase()}")
                        ) {
                            Text(
                                text = scopeLabelFor(scope, strings, isRtl),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                maxLines = 1
                            )
                        }
                    }
                }

                // Period Navigation Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (canStep) {
                        IconButton(
                            onClick = { stepPeriod(-1) },
                            modifier = Modifier.testTag("goals_screen_prev_period")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = if (isRtl) "السابق" else "Zurück"
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        onClick = {
                            if (selectedScope == GoalScope.MONTH || selectedScope == GoalScope.WEEK) {
                                showPeriodPicker = true
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("goals_screen_period_label")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = formatGoalPeriodTitle(
                                    scope = selectedScope,
                                    dayKey = dayKey,
                                    weekKey = weekKey,
                                    monthKey = monthKey,
                                    quarterKey = quarterKey,
                                    yearKey = yearKey,
                                    strings = strings,
                                    isRtl = isRtl
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (!isCurrent && canStep) {
                        TextButton(
                            onClick = ::jumpCurrent,
                            modifier = Modifier.testTag("goals_screen_jump_current")
                        ) {
                            Text(
                                text = if (isRtl) "الحالي" else "Heute",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (canStep) {
                        IconButton(
                            onClick = { stepPeriod(1) },
                            modifier = Modifier.testTag("goals_screen_next_period")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = if (isRtl) "التالي" else "Weiter"
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .height(5.dp)
                        .clip(GoalPillShape),
                    color = adatyColors.emeraldAccent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Carry-over banner
        if (prevUnfinishedCount > 0 && prevPeriodKey != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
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
                        modifier = Modifier.size(16.dp)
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
                    onClick = { onCarryOverGoals(selectedScope, prevPeriodKey, activePeriodKey) },
                    modifier = Modifier.testTag("goals_screen_carry_over_btn")
                ) {
                    Text(strings.carryOverAction, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Goal Tree List (0dp spacing so vertical tree connector lines join seamlessly across rows)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            if (visibleNodes.isEmpty()) {
                item(key = "goals_empty") {
                    Surface(
                        shape = GoalCardShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Flag,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = strings.goalsEmptyHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(
                    items = visibleNodes,
                    key = { node -> "goal_tree_${node.goal.id}" }
                ) { node ->
                    GoalTreeRow(
                        node = node,
                        isRtl = isRtl,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleGoal(node.goal)
                        },
                        onToggleExpand = {
                            collapsedIds = if (node.goal.id in collapsedIds) {
                                collapsedIds - node.goal.id
                            } else {
                                collapsedIds + node.goal.id
                            }
                        },
                        onAddSubGoal = {
                            subGoalParent = node.goal
                            subGoalInput = TextFieldValue("")
                        },
                        onOpenMenu = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuGoal = node.goal
                        }
                    )
                }
            }
        }

        // Fixed Quick-Add Footer (uses TextFieldValue reset to clear IME buffer cleanly!)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            shape = GoalCardShape
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (quickInput.text.isEmpty()) {
                        Text(
                            text = strings.addGoalPlaceholder,
                            style = MaterialTheme.typography.bodyMedium,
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
                        keyboardActions = KeyboardActions(onDone = { submitQuickGoal() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goals_screen_quick_input")
                    )
                }
                IconButton(
                    onClick = ::submitQuickGoal,
                    enabled = quickInput.text.isNotBlank(),
                    modifier = Modifier.testTag("goals_screen_quick_add_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = strings.add,
                        tint = if (quickInput.text.isNotBlank()) adatyColors.emeraldAccent
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }

    // Inline Add Sub-Goal Dialog
    subGoalParent?.let { parent ->
        AlertDialog(
            onDismissRequest = { subGoalParent = null },
            title = {
                Text(
                    text = if (isRtl) "إضافة هدف فرعي" else "Unterziel hinzufügen",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = parent.text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedTextField(
                        value = subGoalInput,
                        onValueChange = { subGoalInput = it },
                        placeholder = { Text(strings.addGoalPlaceholder) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val cleaned = subGoalInput.text.trim()
                                if (cleaned.isNotEmpty()) {
                                    subGoalInput = TextFieldValue("", TextRange.Zero)
                                    collapsedIds = collapsedIds - parent.id
                                    onAddGoal(
                                        parent.goalScopeEnum(),
                                        parent.periodKey,
                                        cleaned,
                                        parent.id,
                                        parent.category,
                                        parent.targetDate
                                    )
                                    subGoalParent = null
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("subgoal_text_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = subGoalInput.text.trim()
                        if (cleaned.isNotEmpty()) {
                            subGoalInput = TextFieldValue("", TextRange.Zero)
                            collapsedIds = collapsedIds - parent.id
                            onAddGoal(
                                parent.goalScopeEnum(),
                                parent.periodKey,
                                cleaned,
                                parent.id,
                                parent.category,
                                parent.targetDate
                            )
                            subGoalParent = null
                        }
                    },
                    modifier = Modifier.testTag("subgoal_save_btn")
                ) { Text(strings.add) }
            },
            dismissButton = {
                TextButton(onClick = { subGoalParent = null }) { Text(strings.cancel) }
            }
        )
    }

    // Long-press / Overflow Menu Bottom Sheet
    menuGoal?.let { target ->
        val siblings = scopedGoals
            .filter { it.parentGoalId == target.parentGoalId }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val idx = siblings.indexOfFirst { it.id == target.id }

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
                    headlineContent = { Text(if (isRtl) "إضافة هدف فرعي" else "Unterziel hinzufügen") },
                    leadingContent = { Icon(Icons.Filled.SubdirectoryArrowRight, contentDescription = null) },
                    modifier = Modifier.clickable {
                        subGoalParent = target
                        subGoalInput = TextFieldValue("")
                        menuGoal = null
                    }
                )
                val linkedCount = remember(target.linkedGroupId, uiState.goals) {
                    val gid = target.linkedGroupId?.takeIf { it.isNotBlank() }
                    if (gid == null) 1 else uiState.goals.count { it.linkedGroupId == gid }
                }
                ListItem(
                    headlineContent = { Text(if (isRtl) "نسخ مرتبط إلى أسبوع / شهر" else "Synchronisiert kopieren") },
                    supportingContent = {
                        Text(
                            text = if (isRtl) "يتزامن الإنجاز والاسم والحذف بين النسخ" else "Erledigt, Name & Löschen bleiben synchron",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    leadingContent = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                    modifier = Modifier.clickable {
                        copyingGoal = target
                        menuGoal = null
                    }
                )
                ListItem(
                    headlineContent = { Text(if (isRtl) "ربط بهدف موجود للمزامنة" else "Mit Ziel synchronisieren") },
                    leadingContent = { Icon(Icons.Filled.Link, contentDescription = null) },
                    modifier = Modifier.clickable {
                        linkingSourceGoal = target
                        menuGoal = null
                    }
                )
                if (linkedCount > 1) {
                    ListItem(
                        headlineContent = { Text(if (isRtl) "فك ارتباط النسخة ($linkedCount مرتبطة)" else "Sync-Verknüpfung lösen ($linkedCount)") },
                        leadingContent = { Icon(Icons.Filled.LinkOff, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onUnlinkGoalSync(target)
                            menuGoal = null
                        }
                    )
                }
                ListItem(
                    headlineContent = { Text(strings.edit) },
                    leadingContent = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    modifier = Modifier.clickable {
                        editDraft = target.text
                        editingGoal = target
                        menuGoal = null
                    }
                )
                if (idx > 0) {
                    ListItem(
                        headlineContent = { Text(strings.moveUp) },
                        leadingContent = { Icon(Icons.Filled.ArrowUpward, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onMoveGoal(siblings, idx, idx - 1)
                            menuGoal = null
                        }
                    )
                }
                if (idx in 0 until siblings.lastIndex) {
                    ListItem(
                        headlineContent = { Text(strings.moveDown) },
                        leadingContent = { Icon(Icons.Filled.ArrowDownward, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onMoveGoal(siblings, idx, idx + 1)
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
                    headlineContent = {
                        Text(
                            text = if (linkedCount > 1) "${strings.delete} ($linkedCount)" else strings.delete,
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    leadingContent = {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    modifier = Modifier.clickable {
                        if (linkedCount > 1) {
                            deletingLinkedGoal = target to linkedCount
                        } else {
                            onDeleteGoal(target)
                        }
                        menuGoal = null
                    }
                )
            }
        }
    }

    // Edit Goal Text Dialog
    editingGoal?.let { target ->
        AlertDialog(
            onDismissRequest = { editingGoal = null },
            title = { Text(strings.edit) },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = editDraft.trim()
                        if (cleaned.isNotEmpty()) {
                            onUpdateGoal(target.copy(text = cleaned))
                        }
                        editingGoal = null
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { editingGoal = null }) { Text(strings.cancel) }
            }
        )
    }

    // Copy Goal to Month / Week Dialog
    copyingGoal?.let { target ->
        CopyGoalToPeriodDialog(
            goal = target,
            initialMonth = monthKey,
            allGoals = uiState.goals,
            strings = strings,
            isRtl = isRtl,
            onDismiss = { copyingGoal = null },
            onConfirmCopy = { targetScope, targetPeriodKey, includeChildren ->
                onCopyGoalToPeriod(target, targetScope, targetPeriodKey, includeChildren)
                copyingGoal = null
            }
        )
    }

    // Link Existing Goal Dialog (for syncing legacy duplicate goals across periods)
    linkingSourceGoal?.let { source ->
        LinkExistingGoalDialog(
            source = source,
            allGoals = uiState.goals,
            strings = strings,
            isRtl = isRtl,
            onDismiss = { linkingSourceGoal = null },
            onSelectTarget = { target ->
                onLinkGoalsTogether(source, target)
                linkingSourceGoal = null
            }
        )
    }

    // Confirm Synced Group Deletion
    deletingLinkedGoal?.let { (target, count) ->
        AlertDialog(
            onDismissRequest = { deletingLinkedGoal = null },
            title = { Text(if (isRtl) "حذف الهدف ونسخه المرتبطة" else "Verknüpfte Ziele löschen") },
            text = {
                Text(
                    if (isRtl) {
                        "هذا الهدف مرتبط بـ $count نسخ عبر الفترات. سيتم حذف جميع النسخ معاً، ويمكنك التراجع فور الحذف."
                    } else {
                        "Dieses Ziel ist mit $count Kopien verknüpft. Alle Kopien werden zusammen gelöscht (Rückgängig möglich)."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGoal(target)
                        deletingLinkedGoal = null
                    },
                    modifier = Modifier.testTag("confirm_delete_linked_goal_btn")
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingLinkedGoal = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Quick Month / Week Picker Dialog
    if (showPeriodPicker) {
        GoalMonthWeekPickerDialog(
            selectedMonth = monthKey,
            strings = strings,
            isRtl = isRtl,
            onSelectMonth = { pickedMonth ->
                monthKey = pickedMonth
                selectedScope = GoalScope.MONTH
                showPeriodPicker = false
            },
            onSelectWeek = { pickedWeekKey ->
                weekKey = pickedWeekKey
                selectedScope = GoalScope.WEEK
                showPeriodPicker = false
            },
            onDismiss = { showPeriodPicker = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GoalTreeRow(
    node: GoalTreeNode,
    isRtl: Boolean,
    onToggle: () -> Unit,
    onToggleExpand: () -> Unit,
    onAddSubGoal: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val adatyColors = LocalAdatyColors.current
    val branchColor = MaterialTheme.colorScheme.outlineVariant
    val goal = node.goal
    val isParentVisual = node.depth == 0 || node.hasChildren
    val stepDp = 22.dp
    val indentDp = (node.depth * 22).dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                if (node.depth > 0) {
                    val stepPx = stepDp.toPx()
                    val strokePx = 1.25.dp.toPx()
                    val midY = size.height / 2f
                    // Draw crisp IDE vertical & branch guide lines aligned under parent checkbox center
                    for (lvl in 0 until node.depth) {
                        val x = if (isRtl) size.width - (lvl * stepPx + stepPx / 2f)
                        else (lvl * stepPx + stepPx / 2f)
                        val isDirectParent = lvl == node.depth - 1
                        if (isDirectParent) {
                            drawLine(
                                color = branchColor,
                                start = Offset(x, 0f),
                                end = Offset(x, if (node.hasNextSibling) size.height else midY),
                                strokeWidth = strokePx
                            )
                            val endX = if (isRtl) x - stepPx * 0.48f else x + stepPx * 0.48f
                            drawLine(
                                color = branchColor,
                                start = Offset(x, midY),
                                end = Offset(endX, midY),
                                strokeWidth = strokePx
                            )
                        } else if (node.ancestorContinues.getOrNull(lvl) == true) {
                            drawLine(
                                color = branchColor,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = strokePx
                            )
                        }
                    }
                }
            }
            .padding(start = indentDp)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (goal.done) {
                adatyColors.emeraldAccent.copy(alpha = 0.11f)
            } else {
                Color.Transparent
            },
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onToggle,
                    onLongClick = onOpenMenu
                )
                .testTag("goal_tree_row_${goal.id}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Checkbox visual centered at 11dp from row start (matches guide line center)
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(
                            if (goal.done) adatyColors.emeraldAccent else Color.Transparent
                        )
                        .border(
                            width = 1.5.dp,
                            color = if (goal.done) adatyColors.emeraldAccent
                            else if (isParentVisual) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(5.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (goal.done) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color(0xFF042617),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = goal.text,
                        style = if (isParentVisual) MaterialTheme.typography.bodyMedium
                        else MaterialTheme.typography.bodySmall,
                        fontWeight = if (isParentVisual && !goal.done) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (goal.done) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (goal.done) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (node.hasChildren || node.isLinked) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (node.hasChildren) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                                ) {
                                    Text(
                                        text = "${node.directChildrenDone}/${node.directChildrenTotal}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (node.directChildrenDone == node.directChildrenTotal) adatyColors.emeraldAccent
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (node.isLinked) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Link,
                                        contentDescription = if (isRtl) "مرتبط بمهام أخرى" else "Synchronisiert",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "${node.linkedCount}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                if (node.hasChildren) {
                    IconButton(
                        onClick = onToggleExpand,
                        modifier = Modifier.testTag("goal_expand_${goal.id}")
                    ) {
                        Icon(
                            imageVector = if (node.isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (node.isExpanded) "Collapse" else "Expand",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onAddSubGoal,
                    modifier = Modifier.testTag("goal_add_sub_${goal.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SubdirectoryArrowRight,
                        contentDescription = if (isRtl) "إضافة فرعي" else "Unterziel",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.testTag("goal_menu_${goal.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = if (isRtl) "خيارات" else "Optionen",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CopyGoalToPeriodDialog(
    goal: GoalEntity,
    initialMonth: MonthKey,
    allGoals: List<GoalEntity>,
    strings: AppStrings,
    isRtl: Boolean,
    onDismiss: () -> Unit,
    onConfirmCopy: (GoalScope, String, Boolean) -> Unit
) {
    var targetScope by remember { mutableStateOf(GoalScope.WEEK) }
    var pickedMonth by remember { mutableStateOf(initialMonth) }
    val weeksInMonth = remember(pickedMonth) {
        DateGridHelper.buildMonthGrid(pickedMonth, startIsoDay = 1)
    }
    var pickedWeekKey by remember(weeksInMonth) {
        mutableStateOf(weeksInMonth.firstOrNull()?.weekKey ?: DateKey.today().toIsoWeekKey())
    }
    val hasDescendants = remember(goal.id, allGoals) {
        allGoals.any { it.parentGoalId == goal.id }
    }
    var includeChildren by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isRtl) "نسخ الهدف إلى فترة أخرى" else "Ziel kopieren") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = goal.text,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = if (isRtl) {
                        "تبقى النسخة مرتبطة بنفس المهمة: أي تعليم أو تعديل اسم أو حذف يظهر في الطرفين فوراً."
                    } else {
                        "Die Kopie bleibt synchronisiert: Erledigt, Umbenennen und Löschen gelten für beide."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Scope toggle: Week vs Month
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(GoalScope.WEEK, GoalScope.MONTH).forEach { scope ->
                        val selected = targetScope == scope
                        Surface(
                            shape = GoalPillShape,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant,
                            onClick = { targetScope = scope },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = scopeLabelFor(scope, strings, isRtl),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Month stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { pickedMonth = pickedMonth.plusMonths(-1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev month")
                    }
                    Text(
                        text = "${strings.monthName(pickedMonth.month)} ${pickedMonth.year}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { pickedMonth = pickedMonth.plusMonths(1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                    }
                }

                if (targetScope == GoalScope.WEEK) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        weeksInMonth.forEach { row ->
                            val selected = pickedWeekKey == row.weekKey
                            val first = row.days.first()
                            val last = row.days.last()
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                onClick = { pickedWeekKey = row.weekKey },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${strings.weekTitlePrefix} ${row.weekNumber}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${first.day}.${first.month} – ${last.day}.${last.month}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (hasDescendants) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { includeChildren = !includeChildren },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = includeChildren,
                            onCheckedChange = { includeChildren = it }
                        )
                        Text(
                            text = if (isRtl) "تضمين الأهداف الفرعية" else "Unterziele mitkopieren",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val key = if (targetScope == GoalScope.WEEK) pickedWeekKey else pickedMonth.toIsoString()
                    onConfirmCopy(targetScope, key, includeChildren && hasDescendants)
                },
                modifier = Modifier.testTag("copy_goal_confirm_btn")
            ) {
                Text(if (isRtl) "نسخ" else "Kopieren", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun LinkExistingGoalDialog(
    source: GoalEntity,
    allGoals: List<GoalEntity>,
    strings: AppStrings,
    isRtl: Boolean,
    onDismiss: () -> Unit,
    onSelectTarget: (GoalEntity) -> Unit
) {
    val candidates = remember(source.id, source.linkedGroupId, allGoals) {
        val srcNorm = source.text.trim().lowercase()
        allGoals
            .filter { g ->
                g.id != source.id &&
                    !(source.linkedGroupId != null && g.linkedGroupId == source.linkedGroupId) &&
                    !(g.scope == source.scope && g.periodKey == source.periodKey)
            }
            .sortedWith(
                compareByDescending<GoalEntity> { it.text.trim().lowercase() == srcNorm }
                    .thenBy { it.periodKey }
                    .thenBy { it.sortOrder }
            )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isRtl) "ربط بهدف موجود" else "Mit vorhandenem Ziel verknüpfen") },
        text = {
            if (candidates.isEmpty()) {
                Text(
                    text = if (isRtl) "لا توجد أهداف في فترات أخرى للربط." else "Keine Ziele in anderen Zeiträumen gefunden.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(candidates, key = { it.id }) { candidate ->
                        val exactMatch = candidate.text.trim().equals(source.text.trim(), ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (exactMatch) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = if (exactMatch) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                            onClick = { onSelectTarget(candidate) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = candidate.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (exactMatch) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${scopeLabelFor(candidate.goalScopeEnum(), strings, isRtl)} • ${candidate.periodKey}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun GoalMonthWeekPickerDialog(
    selectedMonth: MonthKey,
    strings: AppStrings,
    isRtl: Boolean,
    onSelectMonth: (MonthKey) -> Unit,
    onSelectWeek: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var cursorMonth by remember { mutableStateOf(selectedMonth) }
    val weeks = remember(cursorMonth) {
        DateGridHelper.buildMonthGrid(cursorMonth, startIsoDay = 1)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { cursorMonth = cursorMonth.plusMonths(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev")
                }
                Text(
                    text = "${strings.monthName(cursorMonth.month)} ${cursorMonth.year}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { cursorMonth = cursorMonth.plusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    onClick = { onSelectMonth(cursorMonth) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isRtl) "أهداف شهر ${strings.monthName(cursorMonth.month)}"
                            else "Monatsziele ${strings.monthName(cursorMonth.month)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                weeks.forEach { row ->
                    val first = row.days.first()
                    val last = row.days.last()
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        onClick = { onSelectWeek(row.weekKey) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${strings.weekTitlePrefix} ${row.weekNumber}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${first.day}.${first.month} – ${last.day}.${last.month}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )
}

private fun scopeLabelFor(scope: GoalScope, strings: AppStrings, isRtl: Boolean): String = when (scope) {
    GoalScope.DAY -> if (isRtl) "اليوم" else "Tag"
    GoalScope.WEEK -> if (isRtl) "الأسبوع" else "Woche"
    GoalScope.MONTH -> if (isRtl) "الشهر" else "Monat"
    GoalScope.QUARTER -> if (isRtl) "ربع سنوي" else "Quartal"
    GoalScope.YEAR -> if (isRtl) "السنة" else "Jahr"
    GoalScope.CUSTOM -> if (isRtl) "مخصص" else "Frei"
}

private fun formatGoalPeriodTitle(
    scope: GoalScope,
    dayKey: DateKey,
    weekKey: String,
    monthKey: MonthKey,
    quarterKey: String,
    yearKey: String,
    strings: AppStrings,
    isRtl: Boolean
): String = when (scope) {
    GoalScope.DAY -> "${strings.weekdayShort(dayKey.isoDayOfWeek())} ${dayKey.day} ${strings.monthName(dayKey.month)}"
    GoalScope.WEEK -> "${strings.weekTitlePrefix} ${DateGridHelper.weekNumberFromKey(weekKey)} • ${DateGridHelper.weekYearFromKey(weekKey)}"
    GoalScope.MONTH -> "${strings.monthName(monthKey.month)} ${monthKey.year}"
    GoalScope.QUARTER -> "Q${DateGridHelper.quarterNumberFromKey(quarterKey)} • ${DateGridHelper.quarterYearFromKey(quarterKey)}"
    GoalScope.YEAR -> yearKey
    GoalScope.CUSTOM -> if (isRtl) "أهداف مخصصة" else "Freie Ziele"
}
