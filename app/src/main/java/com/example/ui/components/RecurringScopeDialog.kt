package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                options.forEach { (scope, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selected = scope }
                            .padding(horizontal = 4.dp)
                            .testTag("recurring_scope_${scope.name.lowercase()}")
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
