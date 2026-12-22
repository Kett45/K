package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.HabitRepeatType
import com.example.data.MonthlyRepeatMode
import com.example.data.RecurrenceConfig
import com.example.data.RecurrenceEngine
import com.example.data.RepeatEndType
import com.example.localization.LocalAppStrings
import com.example.util.DateKey

/**
 * Google Calendar-style quick repeat picker matching Screenshot_20261221-085550_Calendar:
 * Einmalig / Täglich / Wöchentlich / Monatlich / Jährlich / Benutzerdefiniert…
 */
@Composable
fun RecurrencePickerDialog(
    currentConfig: RecurrenceConfig,
    startDate: DateKey,
    onSelect: (RecurrenceConfig) -> Unit,
    onOpenCustom: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isStandard = currentConfig.interval == 1 &&
        currentConfig.endType == RepeatEndType.NEVER &&
        (currentConfig.type != HabitRepeatType.WEEKLY ||
            currentConfig.daysMask == 0 ||
            currentConfig.daysMask == (1 shl (startDate.isoDayOfWeek() - 1))) &&
        (currentConfig.type != HabitRepeatType.MONTHLY ||
            currentConfig.monthlyMode == MonthlyRepeatMode.DAY_OF_MONTH)

    val options = remember(strings) {
        listOf(
            HabitRepeatType.NONE to strings.repeatOnce,
            HabitRepeatType.DAILY to strings.repeatDaily,
            HabitRepeatType.WEEKLY to strings.repeatWeekly,
            HabitRepeatType.MONTHLY to strings.repeatMonthly,
            HabitRepeatType.YEARLY to strings.repeatYearly
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                options.forEach { (type, label) ->
                    val selected = isStandard && currentConfig.type == type
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val next = when (type) {
                                    HabitRepeatType.NONE -> RecurrenceConfig(type = HabitRepeatType.NONE)
                                    HabitRepeatType.WEEKLY -> RecurrenceConfig(
                                        type = HabitRepeatType.WEEKLY,
                                        interval = 1,
                                        daysMask = 1 shl (startDate.isoDayOfWeek() - 1)
                                    )
                                    else -> RecurrenceConfig(type = type, interval = 1)
                                }
                                onSelect(next)
                            }
                            .padding(vertical = 8.dp, horizontal = 6.dp)
                            .testTag("repeat_opt_${type.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }

                // Custom option
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenCustom() }
                        .padding(vertical = 8.dp, horizontal = 6.dp)
                        .testTag("repeat_opt_custom"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = !isStandard, onClick = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = strings.repeatCustom,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (!isStandard) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

/**
 * Google Calendar-style custom recurrence editor ("Benutzerdefinierte Wiederholung").
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomRecurrenceDialog(
    initialConfig: RecurrenceConfig,
    startDate: DateKey,
    onSave: (RecurrenceConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var unitType by remember(initialConfig) {
        mutableStateOf(
            if (initialConfig.type == HabitRepeatType.NONE) HabitRepeatType.WEEKLY
            else initialConfig.type
        )
    }
    var interval by remember(initialConfig) {
        mutableIntStateOf(initialConfig.interval.coerceIn(1, 99))
    }
    var daysMask by remember(initialConfig, startDate) {
        val seed = if (initialConfig.daysMask != 0) initialConfig.daysMask
        else (1 shl (startDate.isoDayOfWeek() - 1))
        mutableIntStateOf(seed)
    }
    var monthlyMode by remember(initialConfig) {
        mutableStateOf(initialConfig.monthlyMode)
    }
    var endType by remember(initialConfig) {
        mutableStateOf(initialConfig.endType)
    }
    var endDateIso by remember(initialConfig, startDate) {
        mutableStateOf(initialConfig.endDateIso ?: startDate.plusDays(30).toIsoString())
    }
    var endCount by remember(initialConfig) {
        mutableIntStateOf((initialConfig.endCount ?: 10).coerceIn(1, 999))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        title = {
            Text(
                text = strings.repeatCustomTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Repeat every [N] [Unit]
                Text(text = strings.repeatEveryLabel, style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (interval > 1) interval-- }
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "-")
                            }
                            Text(
                                text = interval.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = { if (interval < 99) interval++ }
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "+")
                            }
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        HabitRepeatType.DAILY to strings.repeatUnitDays,
                        HabitRepeatType.WEEKLY to strings.repeatUnitWeeks,
                        HabitRepeatType.MONTHLY to strings.repeatUnitMonths,
                        HabitRepeatType.YEARLY to strings.repeatUnitYears
                    ).forEach { (t, label) ->
                        FilterChip(
                            selected = unitType == t,
                            onClick = { unitType = t },
                            label = { Text(label) }
                        )
                    }
                }

                // Weekly weekday toggles
                if (unitType == HabitRepeatType.WEEKLY) {
                    HorizontalDivider()
                    Text(text = strings.repeatOnWeekdays, style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf(1, 2, 3, 4, 5, 6, 7).forEach { isoDay ->
                            val bit = 1 shl (isoDay - 1)
                            val checked = (daysMask and bit) != 0
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (checked) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable {
                                        val next = daysMask xor bit
                                        if (next != 0) daysMask = next
                                    }
                            ) {
                                Text(
                                    text = strings.weekdayShort(isoDay),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (checked) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Monthly mode choices
                if (unitType == HabitRepeatType.MONTHLY) {
                    HorizontalDivider()
                    val ord = RecurrenceEngine.weekdayOrdinalInMonth(startDate)
                    val dowName = strings.weekdayFull(startDate.isoDayOfWeek())
                    listOf(
                        MonthlyRepeatMode.DAY_OF_MONTH to strings.repeatMonthlyDayLabel(startDate.day),
                        MonthlyRepeatMode.NTH_WEEKDAY to strings.repeatMonthlyOrdinalLabel(ord, dowName)
                    ).forEach { (mode, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { monthlyMode = mode }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = monthlyMode == mode, onClick = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                // Ends section: Never / On date / After N occurrences
                HorizontalDivider()
                Text(text = strings.repeatEndsLabel, style = MaterialTheme.typography.labelLarge)

                // Never
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { endType = RepeatEndType.NEVER }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = endType == RepeatEndType.NEVER, onClick = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.repeatEndsNever, style = MaterialTheme.typography.bodyMedium)
                }

                // On date
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { endType = RepeatEndType.ON_DATE }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = endType == RepeatEndType.ON_DATE, onClick = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.repeatEndsOnDate, style = MaterialTheme.typography.bodyMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            endType = RepeatEndType.ON_DATE
                            val parsed = DateKey.parseOrNull(endDateIso) ?: startDate
                            DatePickerDialog(
                                context,
                                { _, y, mZero, d ->
                                    endDateIso = DateKey(y, mZero + 1, d).toIsoString()
                                },
                                parsed.year,
                                parsed.month - 1,
                                parsed.day
                            ).show()
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(endDateIso, style = MaterialTheme.typography.labelMedium)
                    }
                }

                // After N occurrences
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { endType = RepeatEndType.AFTER_COUNT }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = endType == RepeatEndType.AFTER_COUNT, onClick = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.repeatEndsAfter, style = MaterialTheme.typography.bodyMedium)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                endType = RepeatEndType.AFTER_COUNT
                                if (endCount > 1) endCount--
                            }) {
                                Icon(Icons.Filled.Remove, contentDescription = "-", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "$endCount ${strings.repeatOccurrencesUnit}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = {
                                endType = RepeatEndType.AFTER_COUNT
                                if (endCount < 999) endCount++
                            }) {
                                Icon(Icons.Filled.Add, contentDescription = "+", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = RecurrenceConfig(
                        type = unitType,
                        interval = interval.coerceIn(1, 99),
                        daysMask = if (unitType == HabitRepeatType.WEEKLY) daysMask else 0,
                        monthlyMode = if (unitType == HabitRepeatType.MONTHLY) monthlyMode else MonthlyRepeatMode.DAY_OF_MONTH,
                        endType = endType,
                        endDateIso = if (endType == RepeatEndType.ON_DATE) endDateIso else null,
                        endCount = if (endType == RepeatEndType.AFTER_COUNT) endCount else null
                    )
                    onSave(result)
                },
                modifier = Modifier.testTag("repeat_custom_done_btn")
            ) { Text(strings.repeatDone) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
