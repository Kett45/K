package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.HabitEntity
import com.example.localization.LocalAppStrings
import com.example.util.formatNumberClean

private val DecimalInputRegex = Regex("^\\d*\\.?\\d*$")
private val NumberChipShape12 = RoundedCornerShape(12.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NumberHabitDialog(
    habit: HabitEntity,
    currentValue: Double?,
    onDismiss: () -> Unit,
    onConfirmValue: (Double?) -> Unit,
    onSavePresets: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var customInput by remember(currentValue) {
        mutableStateOf(currentValue?.let { formatNumberClean(it) } ?: "")
    }
    var editingPresets by remember { mutableStateOf(false) }
    var presetsDraft by remember(habit.numberPresetsCsv) { mutableStateOf(habit.numberPresetsCsv) }
    val presets = remember(habit.numberPresetsCsv) { habit.parsedPresets() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                habit.targetValue?.let { target ->
                    Text(
                        text = "${strings.targetLabel}: ${formatNumberClean(target)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (editingPresets) {
                    OutlinedTextField(
                        value = presetsDraft,
                        onValueChange = { presetsDraft = it },
                        label = { Text(strings.presetsLabel) },
                        placeholder = { Text(strings.presetsHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { editingPresets = false }) { Text(strings.cancel) }
                        Button(
                            onClick = {
                                onSavePresets(presetsDraft)
                                editingPresets = false
                            }
                        ) { Text(strings.save) }
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            val selected = currentValue != null && currentValue == preset
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onConfirmValue(preset)
                                    onDismiss()
                                },
                                label = {
                                    Text(
                                        text = formatNumberClean(preset),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                shape = NumberChipShape12,
                                modifier = Modifier.testTag("number_preset_${formatNumberClean(preset)}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { text ->
                            if (text.isEmpty() || text.matches(DecimalInputRegex)) {
                                customInput = text
                            }
                        },
                        label = { Text(strings.customNumberLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("number_custom_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { editingPresets = true }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                            Text(strings.editPresets, style = MaterialTheme.typography.labelMedium)
                        }
                        if (currentValue != null) {
                            TextButton(
                                onClick = {
                                    onConfirmValue(null)
                                    onDismiss()
                                }
                            ) {
                                Text(
                                    text = strings.clearValue,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!editingPresets) {
                Button(
                    onClick = {
                        val parsed = customInput.toDoubleOrNull()
                        if (parsed != null && parsed > 0.0) {
                            onConfirmValue(parsed)
                        }
                        onDismiss()
                    },
                    modifier = Modifier.testTag("number_confirm_button")
                ) {
                    Text(strings.save)
                }
            }
        },
        dismissButton = {
            if (!editingPresets) {
                TextButton(onClick = onDismiss) { Text(strings.cancel) }
            }
        }
    )
}
