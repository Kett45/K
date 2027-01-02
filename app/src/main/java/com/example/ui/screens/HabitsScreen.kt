package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HabitEntity
import com.example.data.HabitScope
import com.example.data.HabitType
import com.example.data.RecurrenceEngine
import com.example.data.RecurrenceScope
import com.example.data.ReminderEntity
import com.example.localization.LocalAppStrings
import com.example.ui.HabitsUiState
import com.example.ui.components.AdatyArtEmblem
import com.example.ui.components.AdatyPrimaryButton
import com.example.ui.components.RecurringScopeDialog
import com.example.ui.components.ScreenContentSkeleton
import com.example.ui.components.HabitSymbol
import com.example.ui.components.habitIconFor
import com.example.ui.components.localizedSlotName
import com.example.ui.theme.FredokaFontFamily
import com.example.util.formatTimeMinutes

private val HabitsShape22 = RoundedCornerShape(22.dp)
private val HabitsShape18 = RoundedCornerShape(18.dp)
private val HabitsShape16 = RoundedCornerShape(16.dp)
private val HabitsShape12 = RoundedCornerShape(12.dp)
private val HabitsShape11 = RoundedCornerShape(11.dp)
private val HabitsShape8 = RoundedCornerShape(8.dp)
private val HabitsShapePill = RoundedCornerShape(999.dp)

@Composable
fun HabitsScreen(
    uiState: HabitsUiState,
    onAddHabit: () -> Unit,
    onEditHabit: (HabitEntity) -> Unit,
    onArchiveHabit: (HabitEntity, Boolean) -> Unit,
    onDeleteHabit: (HabitEntity) -> Unit,
    onDeleteHabitWithScope: ((HabitEntity, RecurrenceScope) -> Unit)? = null,
    onMoveHabitInSlot: (List<HabitEntity>, Int, Int) -> Unit
) {
    if (!uiState.isLoaded) {
        ScreenContentSkeleton(cardHeights = listOf(48, 140, 140, 110))
        return
    }
    val strings = LocalAppStrings.current
    var showArchived by remember { mutableStateOf(false) }
    var habitPendingDelete by remember { mutableStateOf<HabitEntity?>(null) }
    var expandedSlotIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val filteredHabits = remember(uiState.habits, showArchived) {
        uiState.habits.filter { it.active != showArchived }
    }

    val habitsBySlot = remember(uiState.slots, filteredHabits) {
        uiState.slots.mapNotNull { slot ->
            val list = filteredHabits
                .filter { it.slotId == slot.id }
                .sortedWith(compareBy({ it.sortOrder }, { it.id }))
            if (list.isEmpty()) null else Pair(slot, list)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header
        item(key = "habits_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    AdatyArtEmblem(
                        drawableRes = R.drawable.img_btn_habits_growth,
                        contentDescription = null,
                        size = 38.dp
                    )
                    Text(
                        text = strings.habitsManagerTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                AdatyPrimaryButton(
                    text = strings.addHabit,
                    icon = Icons.Filled.Add,
                    onClick = onAddHabit,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("habits_add_button")
                )
            }
        }

        // Active / Archived Segmented Tabs
        item(key = "habits_tabs") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !showArchived,
                    onClick = { showArchived = false },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("habits_tab_active")
                ) { Text(strings.active, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                SegmentedButton(
                    selected = showArchived,
                    onClick = { showArchived = true },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("habits_tab_archived")
                ) { Text(strings.archived, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
            }
        }

        if (filteredHabits.isEmpty()) {
            item(key = "habits_empty") {
                Surface(
                    shape = HabitsShape22,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_mascot_happy_1795128094284),
                            contentDescription = null,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(HabitsShape18),
                            contentScale = ContentScale.Crop
                        )
                        Text(
                            text = strings.noHabitsYetTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = strings.noHabitsYetSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(items = habitsBySlot, key = { (slot, _) -> "habits_slot_${slot.id}" }) { (slot, slotHabits) ->
                val isExpanded = slot.id in expandedSlotIds
                Surface(
                    shape = HabitsShape18,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    expandedSlotIds = if (isExpanded) {
                                        expandedSlotIds - slot.id
                                    } else {
                                        expandedSlotIds + slot.id
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("habits_slot_header_${slot.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .height(16.dp)
                                    .clip(HabitsShapePill)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = localizedSlotName(slot, strings),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = HabitsShape8,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                                border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
                            ) {
                                Text(
                                    text = formatTimeMinutes(slot.timeMinutes),
                                    fontFamily = FredokaFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = HabitsShape8,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                            ) {
                                Text(
                                    text = "${slotHabits.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(
                                imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (isExpanded) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                slotHabits.forEachIndexed { idx, habit ->
                                    androidx.compose.runtime.key(habit.id) {
                                        val reminder = uiState.remindersByHabitId[habit.id]
                                        HabitManagerCard(
                                            habit = habit,
                                            reminder = reminder,
                                            canMoveUp = idx > 0,
                                            canMoveDown = idx < slotHabits.lastIndex,
                                            isArchived = showArchived,
                                            onEdit = remember(habit, onEditHabit) { { onEditHabit(habit) } },
                                            onMoveUp = remember(slotHabits, idx, onMoveHabitInSlot) {
                                                { onMoveHabitInSlot(slotHabits, idx, idx - 1) }
                                            },
                                            onMoveDown = remember(slotHabits, idx, onMoveHabitInSlot) {
                                                { onMoveHabitInSlot(slotHabits, idx, idx + 1) }
                                            },
                                            onToggleArchive = remember(habit, showArchived, onArchiveHabit) {
                                                { onArchiveHabit(habit, !showArchived) }
                                            },
                                            onDelete = remember(habit) { { habitPendingDelete = habit } }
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

    habitPendingDelete?.let { target ->
        if (RecurrenceEngine.isRecurring(target) && onDeleteHabitWithScope != null) {
            RecurringScopeDialog(
                isDelete = true,
                habitName = target.name,
                onConfirm = { scope ->
                    onDeleteHabitWithScope(target, scope)
                    habitPendingDelete = null
                },
                onDismiss = { habitPendingDelete = null }
            )
        } else {
            AlertDialog(
                onDismissRequest = { habitPendingDelete = null },
                title = { Text(strings.deleteHabitConfirmTitle) },
                text = { Text("${target.name}\n${strings.deleteHabitConfirmBody}") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDeleteHabit(target)
                            habitPendingDelete = null
                        }
                    ) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { habitPendingDelete = null }) { Text(strings.cancel) }
                }
            )
        }
    }
}

@Composable
private fun HabitManagerCard(
    habit: HabitEntity,
    reminder: ReminderEntity?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    isArchived: Boolean,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val accent = Color(habit.colorHex)
    val scopeLabel = when (habit.habitScopeEnum()) {
        HabitScope.DAY_ONLY -> strings.scopeDayOnly
        HabitScope.FROM_DATE -> strings.scopeFromDate
        HabitScope.ALL_MONTH -> strings.scopeAllMonth
    }
    val typeLabel = if (habit.habitTypeEnum() == HabitType.NUMBER) strings.habitTypeNumber else strings.habitTypeCheck

    Surface(
        shape = HabitsShape12,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("habit_manager_card_${habit.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(HabitsShape8)
                        .background(accent.copy(alpha = 0.16f))
                        .border(
                            width = 0.8.dp,
                            color = accent.copy(alpha = 0.45f),
                            shape = HabitsShape8
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    HabitSymbol(
                        iconKey = habit.iconKey,
                        tint = accent,
                        iconSize = 17.dp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = habit.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$typeLabel • $scopeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (reminder != null && reminder.enabled) {
                    Surface(
                        shape = HabitsShapePill,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Alarm,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = formatTimeMinutes(reminder.timeMinutes),
                                fontFamily = FredokaFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Compact Action Row (preserving 48dp accessible touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canMoveUp) {
                    IconButton(onClick = onMoveUp) {
                        Icon(
                            imageVector = Icons.Filled.ArrowUpward,
                            contentDescription = strings.moveUp,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                if (canMoveDown) {
                    IconButton(onClick = onMoveDown) {
                        Icon(
                            imageVector = Icons.Filled.ArrowDownward,
                            contentDescription = strings.moveDown,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = strings.edit,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onToggleArchive) {
                    Icon(
                        imageVector = if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                        contentDescription = if (isArchived) strings.unarchive else strings.archive,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}
