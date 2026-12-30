package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.HabitEntity
import com.example.data.RecurrenceEngine
import com.example.data.RecurrenceScope
import com.example.localization.LocalAppStrings

/**
 * Google Calendar-style scope chooser dialog for deleting or editing a recurring habit:
 * - Only this occurrence
 * - This and all following occurrences
 * - All occurrences
 */
@Composable
fun RecurringScopeDialog(
    isDelete: Boolean,
    habitName: String? = null,
    onConfirm: (RecurrenceScope) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selected by remember { mutableStateOf(RecurrenceScope.THIS_ONLY) }

    val options = listOf(
        RecurrenceScope.THIS_ONLY to strings.recurringScopeThisOnly,
        RecurrenceScope.THIS_AND_FOLLOWING to strings.recurringScopeThisAndFollowing,
        RecurrenceScope.ALL to strings.recurringScopeAll
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isDelete) strings.recurringDeleteTitle else strings.recurringEditTitle,
                    fontWeight = FontWeight.Bold
                )
                if (!habitName.isNullOrBlank()) {
                    Text(
                        text = habitName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { (scope, label) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selected = scope }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("recurring_scope_${scope.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            RadioButton(
                                selected = selected == scope,
                                onClick = { selected = scope }
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                        if (isDelete && scope == RecurrenceScope.THIS_ONLY) {
                            Text(
                                text = strings.recurringScopeThisOnlyHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 54.dp, end = 8.dp, bottom = 6.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selected) },
                modifier = Modifier.testTag("recurring_scope_confirm_btn")
            ) {
                Text(
                    text = if (isDelete) strings.delete else strings.save,
                    color = if (isDelete) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

/**
 * Compact quick-actions bottom sheet for a specific habit occurrence on a given date.
 * Gives one-tap access to "Delete this day only" without opening the full editor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitQuickActionsSheet(
    habit: HabitEntity,
    dateLabel: String,
    onEdit: () -> Unit,
    onDeleteWithScope: (RecurrenceScope) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isRecurring = remember(habit) { RecurrenceEngine.isRecurring(habit) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("habit_quick_actions_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = habit.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${strings.habitQuickActionsTitle} • $dateLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(4.dp))

            if (isRecurring) {
                QuickActionRow(
                    icon = Icons.Filled.EventBusy,
                    title = strings.habitDeleteThisDayAction,
                    subtitle = strings.recurringScopeThisOnlyHint,
                    tint = MaterialTheme.colorScheme.primary,
                    testTag = "quick_action_delete_this_only",
                    onClick = {
                        onDeleteWithScope(RecurrenceScope.THIS_ONLY)
                        onDismiss()
                    }
                )
                QuickActionRow(
                    icon = Icons.Filled.FastForward,
                    title = strings.habitDeleteFollowingAction,
                    subtitle = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    testTag = "quick_action_delete_following",
                    onClick = {
                        onDeleteWithScope(RecurrenceScope.THIS_AND_FOLLOWING)
                        onDismiss()
                    }
                )
                QuickActionRow(
                    icon = Icons.Filled.DeleteForever,
                    title = strings.habitDeleteAllAction,
                    subtitle = null,
                    tint = MaterialTheme.colorScheme.error,
                    testTag = "quick_action_delete_all",
                    onClick = {
                        onDeleteWithScope(RecurrenceScope.ALL)
                        onDismiss()
                    }
                )
            } else {
                QuickActionRow(
                    icon = Icons.Filled.DeleteForever,
                    title = strings.delete,
                    subtitle = null,
                    tint = MaterialTheme.colorScheme.error,
                    testTag = "quick_action_delete_single",
                    onClick = {
                        onDeleteWithScope(RecurrenceScope.ALL)
                        onDismiss()
                    }
                )
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 4.dp)
            )

            QuickActionRow(
                icon = Icons.Filled.Edit,
                title = strings.editHabit,
                subtitle = null,
                tint = MaterialTheme.colorScheme.onSurface,
                testTag = "quick_action_edit_habit",
                onClick = {
                    onDismiss()
                    onEdit()
                }
            )
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = tint
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
