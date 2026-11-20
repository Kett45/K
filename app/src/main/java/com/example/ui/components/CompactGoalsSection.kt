package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.localization.LocalAppStrings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CompactGoalsSection(
    title: String,
    goals: List<GoalEntity>,
    allGoals: List<GoalEntity>,
    availableParentGoals: List<GoalEntity> = emptyList(),
    previousUnfinishedCount: Int = 0,
    collapsible: Boolean = false,
    initiallyExpanded: Boolean = true,
    onAddGoal: (String) -> Unit,
    onToggleGoal: (GoalEntity) -> Unit,
    onEditGoal: (GoalEntity, String) -> Unit,
    onDeleteGoal: (GoalEntity) -> Unit,
    onMoveGoal: (Int, Int) -> Unit,
    onLinkGoal: ((GoalEntity, Long?) -> Unit)? = null,
    onCarryOver: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    sectionTag: String = "goals_section"
) {
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    var expanded by remember(collapsible) { mutableStateOf(initiallyExpanded) }
    var quickInput by remember { mutableStateOf("") }
    var menuGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var editingGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var linkingGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var showCarryOverConfirm by remember { mutableStateOf(false) }

    val doneCount = goals.count { it.done }
    val totalCount = goals.size
    val progress = if (totalCount > 0) doneCount.toFloat() / totalCount.toFloat() else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(sectionTag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Compact Header Row (~42dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
                    .clickable(enabled = collapsible) { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("${sectionTag}_header"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Flag,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "$doneCount/$totalCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                if (collapsible) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = !collapsible || expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Carry-over banner if previous period has unfinished goals
                    if (previousUnfinishedCount > 0 && onCarryOver != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))
                                .padding(horizontal = 12.dp, vertical = 4.dp),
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
                                    text = "${strings.carryOverBannerTitle} ($previousUnfinishedCount)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { showCarryOverConfirm = true },
                                modifier = Modifier.testTag("${sectionTag}_carry_over_btn")
                            ) {
                                Text(
                                    text = strings.carryOverAction,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (goals.isEmpty()) {
                        Text(
                            text = strings.goalsEmptyHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    } else {
                        goals.forEachIndexed { index, goal ->
                            val children = remember(allGoals, goal.id) {
                                allGoals.filter { it.parentGoalId == goal.id }
                            }
                            val parentGoal = remember(availableParentGoals, goal.parentGoalId) {
                                goal.parentGoalId?.let { pid -> availableParentGoals.firstOrNull { it.id == pid } }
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
                                            .height(40.dp)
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
                                CompactGoalRow(
                                    goal = goal,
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
                            if (index < goals.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                    // Quick One-Line Add (Enter adds & keeps field open!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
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
                                            onAddGoal(quickInput.trim())
                                            quickInput = ""
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("${sectionTag}_quick_input")
                            )
                        }
                        if (quickInput.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    onAddGoal(quickInput.trim())
                                    quickInput = ""
                                },
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("${sectionTag}_quick_add_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = strings.add,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Long-press action sheet (Edit, Reorder, Link to parent, Delete)
    menuGoal?.let { target ->
        val idx = goals.indexOfFirst { it.id == target.id }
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
                            onMoveGoal(idx, idx - 1)
                            menuGoal = null
                        }
                    )
                }
                if (idx in 0 until goals.lastIndex) {
                    ListItem(
                        headlineContent = { Text(strings.moveDown) },
                        leadingContent = { Icon(Icons.Filled.ArrowDownward, contentDescription = null) },
                        modifier = Modifier.clickable {
                            onMoveGoal(idx, idx + 1)
                            menuGoal = null
                        }
                    )
                }
                if (onLinkGoal != null && availableParentGoals.isNotEmpty()) {
                    ListItem(
                        headlineContent = { Text(strings.linkToParentGoal) },
                        leadingContent = { Icon(Icons.Filled.Link, contentDescription = null) },
                        modifier = Modifier.clickable {
                            linkingGoal = target
                            menuGoal = null
                        }
                    )
                }
                if (onLinkGoal != null && target.parentGoalId != null) {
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
                        Text(strings.delete, color = MaterialTheme.colorScheme.error)
                    },
                    leadingContent = {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    modifier = Modifier.clickable {
                        onDeleteGoal(target)
                        menuGoal = null
                    }
                )
            }
        }
    }

    // Edit Goal Dialog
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
                        if (editDraft.isNotBlank()) onEditGoal(target, editDraft.trim())
                        editingGoal = null
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { editingGoal = null }) { Text(strings.cancel) }
            }
        )
    }

    // Link to Parent Goal Dialog
    linkingGoal?.let { target ->
        AlertDialog(
            onDismissRequest = { linkingGoal = null },
            title = { Text(strings.selectParentGoal) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    availableParentGoals.forEach { parent ->
                        val selected = target.parentGoalId == parent.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onLinkGoal?.invoke(target, parent.id)
                                    linkingGoal = null
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Filled.Check else Icons.Filled.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = parent.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { linkingGoal = null }) { Text(strings.close) }
            }
        )
    }

    // Carry-over confirmation dialog
    if (showCarryOverConfirm) {
        AlertDialog(
            onDismissRequest = { showCarryOverConfirm = false },
            title = { Text(strings.carryOverConfirmTitle) },
            text = { Text(strings.carryOverConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCarryOver?.invoke()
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactGoalRow(
    goal: GoalEntity,
    childrenDone: Int,
    childrenTotal: Int,
    parentLabel: String?,
    onToggle: () -> Unit,
    onLongPress: () -> Unit
) {
    val boxBg by animateColorAsState(
        targetValue = if (goal.done) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "goal_check_bg"
    )
    val boxBorder = if (goal.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .background(MaterialTheme.colorScheme.surface)
            .combinedClickable(
                onClick = onToggle,
                onLongClick = onLongPress
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Tiny crisp 18dp checkbox inside a comfortable tap row
        Box(
            modifier = Modifier
                .size(19.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(boxBg)
                .border(1.5.dp, boxBorder, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (goal.done) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = goal.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (goal.done) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (goal.done) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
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

        if (childrenTotal > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "$childrenDone/$childrenTotal",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
