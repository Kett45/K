package com.example.ui.clock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AlarmSoundType
import com.example.data.ClockAlarmEntity
import com.example.data.HabitEntity
import com.example.data.ReminderEntity
import com.example.localization.AppStrings
import com.example.localization.LocalAppStrings
import com.example.ui.ClockUiState
import com.example.ui.theme.DisplayFontFamily
import com.example.util.formatTimeMinutes

@Composable
fun ClockAlarmsTab(
    uiState: ClockUiState,
    onAddAlarm: () -> Unit,
    onEditAlarm: (ClockAlarmEntity) -> Unit,
    onToggleClockAlarm: (ClockAlarmEntity, Boolean) -> Unit,
    onToggleSkipNext: (ClockAlarmEntity) -> Unit,
    onDeleteClockAlarm: (ClockAlarmEntity) -> Unit,
    onToggleHabitReminder: (ReminderEntity, String, Boolean) -> Unit,
    onEditHabitReminder: (ReminderEntity) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val hasAnyAlarms = uiState.clockAlarms.isNotEmpty() || uiState.habitReminders.isNotEmpty()

    if (!hasAnyAlarms) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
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
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = strings.clockNoAlarmsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.clockNoAlarmsSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onAddAlarm,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("clock_empty_add_alarm_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.clockAddAlarm, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "clock_alarm_readiness") {
            com.example.ui.components.AlarmReadinessCard(compactWhenAllReady = true)
        }

        if (uiState.clockAlarms.isNotEmpty()) {
            item(key = "standalone_header") {
                Text(
                    text = strings.clockStandaloneAlarmsSection,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            items(items = uiState.clockAlarms, key = { "clock_alarm_${it.id}" }) { alarm ->
                val linkedHabit = alarm.linkedHabitId?.let { uiState.habitsById[it] }
                StandaloneAlarmCard(
                    alarm = alarm,
                    linkedHabitName = linkedHabit?.name,
                    strings = strings,
                    onClick = { onEditAlarm(alarm) },
                    onToggle = { enabled -> onToggleClockAlarm(alarm, enabled) },
                    onToggleSkipNext = { onToggleSkipNext(alarm) },
                    onDelete = { onDeleteClockAlarm(alarm) }
                )
            }
        }

        if (uiState.habitReminders.isNotEmpty()) {
            item(key = "habit_alarms_header") {
                Text(
                    text = strings.clockHabitAlarmsSection,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 2.dp)
                )
            }

            items(items = uiState.habitReminders, key = { "habit_rem_${it.id}" }) { reminder ->
                val habit = uiState.habitsById[reminder.habitId]
                val habitName = habit?.name ?: strings.alarmTitleFallback
                HabitReminderAlarmCard(
                    reminder = reminder,
                    habit = habit,
                    habitName = habitName,
                    strings = strings,
                    onClick = { onEditHabitReminder(reminder) },
                    onToggle = { enabled -> onToggleHabitReminder(reminder, habitName, enabled) }
                )
            }
        }
    }
}

@Composable
private fun StandaloneAlarmCard(
    alarm: ClockAlarmEntity,
    linkedHabitName: String?,
    strings: AppStrings,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onToggleSkipNext: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.5.dp,
        border = if (alarm.enabled) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("clock_alarm_card_${alarm.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                    Text(
                        text = alarm.emoji.ifBlank { "⏰" },
                        fontSize = 24.sp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatTimeMinutes(alarm.timeMinutes),
                            fontFamily = DisplayFontFamily,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (alarm.enabled) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val titleText = alarm.label.ifBlank {
                            linkedHabitName ?: strings.clockAlarmStandaloneBadge
                        }
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Switch(
                    checked = alarm.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("clock_alarm_switch_${alarm.id}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDaysSummary(alarm.daysOfWeekMask, strings),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (alarm.enabled && !alarm.isOneTime()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (alarm.skipNext) MaterialTheme.colorScheme.tertiaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            onClick = onToggleSkipNext,
                            modifier = Modifier.testTag("clock_alarm_skip_${alarm.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SkipNext,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = if (alarm.skipNext) strings.clockAlarmSkippedNext else strings.clockAlarmSkipNext,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("clock_alarm_delete_${alarm.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = strings.delete,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitReminderAlarmCard(
    reminder: ReminderEntity,
    habit: HabitEntity?,
    habitName: String,
    strings: AppStrings,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    val endSummary = formatHabitAlarmEndSummary(habit, strings)
    val hasRecordingOrFile = reminder.soundTypeEnum() != AlarmSoundType.SYSTEM && !reminder.soundUri.isNullOrBlank()
    val hasImage = !reminder.backgroundImageUri.isNullOrBlank()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (reminder.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("clock_habit_reminder_${reminder.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatTimeMinutes(reminder.timeMinutes),
                        fontFamily = DisplayFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (reminder.enabled) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = habitName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    if (hasRecordingOrFile) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = strings.soundRecording,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (hasImage) {
                        Icon(
                            imageVector = Icons.Filled.Image,
                            contentDescription = strings.alarmBackgroundLabel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = "${formatDaysSummary(reminder.daysOfWeekMask, strings)} • $endSummary",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Switch(
                checked = reminder.enabled,
                onCheckedChange = onToggle
            )
        }
    }
}

fun formatDaysSummary(mask: Int, strings: AppStrings): String {
    if (mask == 0) return strings.clockAlarmOneTime
    if (mask == ReminderEntity.ALL_DAYS_MASK) return strings.clockAlarmEveryDay
    val days = (1..7).filter { isoDay ->
        val bit = 1 shl (isoDay - 1)
        (mask and bit) != 0
    }
    return days.joinToString(" ، ") { strings.weekdayShort(it) }
}
