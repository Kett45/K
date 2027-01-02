package com.example.ui.components

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.AlarmSoundType
import com.example.data.HabitType
import com.example.data.RecurrenceEngine
import com.example.data.SleepSchedule
import com.example.data.SleepWindowHelper
import com.example.data.SlotEntity
import com.example.localization.LocalAppStrings
import com.example.util.formatTimeMinutes
import java.io.File

private val HabitDialogDecimalRegex = Regex("^\\d*\\.?\\d*$")

/**
 * Automatically selects the best matching time-of-day slot (Morning / Midday / Evening)
 * based on midpoints between sorted slot start times.
 */
fun resolveAutoSlotId(startMinutes: Int, slots: List<SlotEntity>): Long {
    if (slots.isEmpty()) return 1L
    val sorted = slots.sortedBy { it.timeMinutes }
    if (sorted.size == 1) return sorted.first().id
    val clamped = startMinutes.coerceIn(0, 1439)
    for (i in 0 until sorted.lastIndex) {
        val midpoint = (sorted[i].timeMinutes + sorted[i + 1].timeMinutes) / 2
        if (clamped < midpoint) return sorted[i].id
    }
    return sorted.last().id
}

@Composable
internal fun HabitTypeDialog(
    type: HabitType,
    targetText: String,
    presetsCsv: String,
    onTypeChange: (HabitType) -> Unit,
    onTargetChange: (String) -> Unit,
    onPresetsChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.habitTypeLabel, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = type == HabitType.CHECK,
                        onClick = { onTypeChange(HabitType.CHECK) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("habit_type_check")
                    ) { Text(strings.habitTypeCheck, maxLines = 1) }
                    SegmentedButton(
                        selected = type == HabitType.NUMBER,
                        onClick = { onTypeChange(HabitType.NUMBER) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("habit_type_number")
                    ) { Text(strings.habitTypeNumber, maxLines = 1) }
                }

                if (type == HabitType.NUMBER) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { if (it.isEmpty() || it.matches(HabitDialogDecimalRegex)) onTargetChange(it) },
                        label = { Text(strings.targetValueLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = presetsCsv,
                        onValueChange = onPresetsChange,
                        label = { Text(strings.presetsLabel) },
                        placeholder = { Text(strings.presetsHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.repeatDone) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HabitAppearanceDialog(
    colorHex: Long,
    iconKey: String,
    onColorChange: (Long) -> Unit,
    onIconChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val currentEmoji = extractCustomEmoji(iconKey)
    var emojiInput by remember(iconKey) { mutableStateOf(currentEmoji.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(colorHex))
                ) {
                    HabitSymbol(
                        iconKey = iconKey,
                        tint = Color.White,
                        iconSize = 20.dp,
                        emojiSize = 21.sp
                    )
                }
                Text(strings.habitAppearanceLabel, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(strings.habitColorLabel, style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HabitColorPalette.forEach { hex ->
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { onColorChange(hex) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Keyboard Emoji input (supports any regular phone keyboard emoji)
                Text("إيموجي من الكيبورد", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = emojiInput,
                    onValueChange = { raw ->
                        if (raw.isBlank()) {
                            emojiInput = ""
                        } else {
                            // Keep the newest grapheme entered when user taps another emoji on keyboard
                            val trimmed = raw.trim()
                            val newest = if (emojiInput.isNotEmpty() && trimmed.startsWith(emojiInput)) {
                                trimmed.removePrefix(emojiInput)
                            } else {
                                trimmed
                            }
                            val encoded = encodeCustomEmoji(newest) ?: encodeCustomEmoji(trimmed)
                            val display = encoded?.let { extractCustomEmoji(it) }.orEmpty()
                            emojiInput = display
                            if (encoded != null) {
                                onIconChange(encoded)
                            }
                        }
                    },
                    placeholder = { Text("اكتب أو اختر أي إيموجي من الكيبورد ✨") },
                    singleLine = true,
                    trailingIcon = {
                        if (emojiInput.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    emojiInput = ""
                                    onIconChange("star")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = strings.delete
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("habit_emoji_keyboard_input")
                )

                // Quick emoji picks
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HabitEmojiQuickPicks.forEach { emoji ->
                        val encoded = "$EMOJI_ICON_PREFIX$emoji"
                        val selected = currentEmoji == emoji
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) Color(colorHex).copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) Color(colorHex) else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    emojiInput = emoji
                                    onIconChange(encoded)
                                }
                                .testTag("habit_emoji_pick_$emoji"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                }

                Text(strings.habitIconLabel, style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HabitIconCatalog.forEach { choice ->
                        val selected = iconKey == choice.key
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) Color(colorHex).copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) Color(colorHex) else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    emojiInput = ""
                                    onIconChange(choice.key)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = choice.icon,
                                contentDescription = choice.key,
                                tint = if (selected) Color(colorHex) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            AdatyPrimaryButton(
                text = strings.repeatDone,
                onClick = onDismiss,
                modifier = Modifier.testTag("habit_appearance_done_btn")
            )
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HabitTimeDialog(
    allDay: Boolean,
    startMinutes: Int,
    endMinutes: Int,
    sleepSchedule: SleepSchedule,
    slots: List<SlotEntity>,
    selectedSlotId: Long,
    onAllDayChange: (Boolean) -> Unit,
    onStartChange: (Int) -> Unit,
    onEndChange: (Int) -> Unit,
    onSlotChange: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val invalidOrder = !allDay && endMinutes <= startMinutes
    val sleepConflict = !allDay && !invalidOrder &&
        SleepWindowHelper.isRangeOverlappingSleep(startMinutes, endMinutes, sleepSchedule)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.habitTimeDurationLabel, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.habitAllDayLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Switch(
                        checked = allDay,
                        onCheckedChange = { isAllDay ->
                            onAllDayChange(isAllDay)
                            if (!isAllDay && SleepWindowHelper.isRangeOverlappingSleep(startMinutes, endMinutes, sleepSchedule)) {
                                val safe = SleepWindowHelper.clampToAwakeRange(
                                    startMinutes,
                                    (endMinutes - startMinutes).coerceAtLeast(30),
                                    sleepSchedule
                                )
                                onStartChange(safe.first)
                                onEndChange(safe.second)
                            }
                        },
                        modifier = Modifier.testTag("habit_allday_switch")
                    )
                }

                if (allDay) {
                    // Manual period selection only when habit has NO specific clock time
                    Text(
                        text = strings.habitSlotLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        slots.forEach { slot ->
                            FilterChip(
                                selected = selectedSlotId == slot.id,
                                onClick = { onSlotChange(slot.id) },
                                label = {
                                    Text("${localizedSlotName(slot, strings)} (${formatTimeMinutes(slot.timeMinutes)})")
                                }
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, selH, selM ->
                                        val nextStart = selH * 60 + selM
                                        val prevDur = (endMinutes - startMinutes).coerceAtLeast(15)
                                        onStartChange(nextStart)
                                        if (endMinutes <= nextStart) {
                                            onEndChange((nextStart + prevDur).coerceAtMost(1439))
                                        }
                                    },
                                    startMinutes / 60,
                                    startMinutes % 60,
                                    true
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("habit_start_time_btn")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(strings.habitStartTimeLabel, style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = formatTimeMinutes(startMinutes),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, selH, selM -> onEndChange(selH * 60 + selM) },
                                    endMinutes / 60,
                                    endMinutes % 60,
                                    true
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("habit_end_time_btn")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(strings.habitEndTimeLabel, style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = formatTimeMinutes(endMinutes),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Text(
                        text = "${strings.habitDurationLabel}: ${
                            if (!invalidOrder) RecurrenceEngine.formatDuration(startMinutes, endMinutes, strings)
                            else "—"
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (invalidOrder || sleepConflict) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(15, 30, 45, 60, 90, 120).forEach { dur ->
                            val selected = !invalidOrder && (endMinutes - startMinutes) == dur
                            FilterChip(
                                selected = selected,
                                onClick = { onEndChange((startMinutes + dur).coerceAtMost(1439)) },
                                label = {
                                    val lbl = if (dur >= 60 && dur % 60 == 0) "${dur / 60} ${strings.clockTimerHours}"
                                    else "$dur ${strings.minutesShort}"
                                    Text(lbl)
                                }
                            )
                        }
                    }

                    val autoSlot = slots.firstOrNull { it.id == resolveAutoSlotId(startMinutes, slots) }
                    if (autoSlot != null) {
                        Text(
                            text = "${strings.habitAutoSlotPrefix}: ${localizedSlotName(autoSlot, strings)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (invalidOrder) {
                        Text(
                            text = strings.habitEndAfterStartWarning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (sleepConflict) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bedtime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${strings.habitSleepConflictWarning} (${formatTimeMinutes(sleepSchedule.sleepMinutes)}–${formatTimeMinutes(sleepSchedule.wakeMinutes)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.repeatDone) }
        }
    )
}

@Composable
internal fun HabitAlarmMediaDialog(
    alarmEnabled: Boolean,
    alarmTimeMinutes: Int,
    alarmDaysMask: Int,
    alarmSnooze: Int,
    alarmVibrate: Boolean,
    soundType: AlarmSoundType,
    soundUri: String?,
    systemRingtoneTitle: String,
    isPlayingRingtone: Boolean,
    bgImageUri: String?,
    isRecording: Boolean,
    recordingSeconds: Int,
    isPlayingPreview: Boolean,
    micNotice: Boolean,
    onAlarmEnabledChange: (Boolean) -> Unit,
    onAlarmTimeChange: (Int) -> Unit,
    onAlarmDaysMaskChange: (Int) -> Unit,
    onAlarmSnoozeChange: (Int) -> Unit,
    onAlarmVibrateChange: (Boolean) -> Unit,
    onSoundTypeChange: (AlarmSoundType) -> Unit,
    onPickSystemRingtone: () -> Unit,
    onToggleRingtonePreview: () -> Unit,
    onPickAudioFile: () -> Unit,
    onToggleRecording: (Boolean) -> Unit,
    onTogglePreview: () -> Unit,
    onPickImage: (PickVisualMediaRequest) -> Unit,
    onClearBgImage: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(strings.habitAlarmMediaLabel, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.enableAlarm, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Switch(
                        checked = alarmEnabled,
                        onCheckedChange = onAlarmEnabledChange,
                        modifier = Modifier.testTag("habit_alarm_switch")
                    )
                }

                if (alarmEnabled) {
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, selH, selM -> onAlarmTimeChange(selH * 60 + selM) },
                                alarmTimeMinutes / 60,
                                alarmTimeMinutes % 60,
                                true
                            ).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("habit_alarm_time_btn")
                    ) {
                        Icon(Icons.Filled.AccessTime, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${strings.alarmTimeLabel}: ${formatTimeMinutes(alarmTimeMinutes)}",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(strings.repeatDaysLabel, style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf(6, 7, 1, 2, 3, 4, 5).forEach { isoDay ->
                            val bit = 1 shl (isoDay - 1)
                            val checked = (alarmDaysMask and bit) != 0
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (checked) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable {
                                        val next = alarmDaysMask xor bit
                                        if (next != 0) onAlarmDaysMaskChange(next)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = strings.weekdayShort(isoDay),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (checked) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Text(strings.snoozeLabel, style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5, 10, 15, 30).forEach { mins ->
                            FilterChip(
                                selected = alarmSnooze == mins,
                                onClick = { onAlarmSnoozeChange(mins) },
                                label = { Text("$mins") }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.clockAlarmVibrate, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = alarmVibrate,
                            onCheckedChange = onAlarmVibrateChange,
                            modifier = Modifier.testTag("habit_alarm_vibrate_switch")
                        )
                    }

                    Text(strings.soundOptionLabel, style = MaterialTheme.typography.labelMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = soundType == AlarmSoundType.SYSTEM,
                            onClick = {
                                val alreadySystem = soundType == AlarmSoundType.SYSTEM
                                onSoundTypeChange(AlarmSoundType.SYSTEM)
                                if (alreadySystem) onPickSystemRingtone()
                            },
                            shape = SegmentedButtonDefaults.itemShape(0, 3)
                        ) { Text(strings.soundSystem, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                        SegmentedButton(
                            selected = soundType == AlarmSoundType.FILE,
                            onClick = { onSoundTypeChange(AlarmSoundType.FILE) },
                            shape = SegmentedButtonDefaults.itemShape(1, 3)
                        ) { Text(strings.soundFile, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                        SegmentedButton(
                            selected = soundType == AlarmSoundType.RECORDING,
                            onClick = { onSoundTypeChange(AlarmSoundType.RECORDING) },
                            shape = SegmentedButtonDefaults.itemShape(2, 3)
                        ) { Text(strings.soundRecording, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                    }

                    when (soundType) {
                        AlarmSoundType.SYSTEM -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onPickSystemRingtone,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("habit_alarm_pick_ringtone_btn")
                                ) {
                                    Icon(Icons.Filled.MusicNote, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = systemRingtoneTitle,
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = onToggleRingtonePreview,
                                    modifier = Modifier.testTag("habit_alarm_preview_ringtone_btn")
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingRingtone) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = if (isPlayingRingtone) strings.stopPreview else strings.playPreview
                                    )
                                }
                            }
                        }
                        AlarmSoundType.FILE -> {
                            OutlinedButton(
                                onClick = onPickAudioFile,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.AudioFile, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (!soundUri.isNullOrBlank()) strings.selectedAudioFile
                                    else strings.pickAudioFile
                                )
                            }
                        }
                        AlarmSoundType.RECORDING -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        onToggleRecording(hasPerm)
                                    },
                                    colors = if (isRecording) {
                                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    } else ButtonDefaults.buttonColors(),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        if (isRecording) "${recordingSeconds}s" else strings.recordCustomSound,
                                        maxLines = 1
                                    )
                                }
                                if (!isRecording && !soundUri.isNullOrBlank() && File(soundUri).exists()) {
                                    OutlinedButton(onClick = onTogglePreview) {
                                        Icon(
                                            imageVector = if (isPlayingPreview) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                            contentDescription = null
                                        )
                                    }
                                }
                            }
                            if (micNotice) {
                                Text(
                                    text = strings.micPermissionNeeded,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else if (!isRecording && !soundUri.isNullOrBlank()) {
                                Text(
                                    text = strings.recordedSoundReady,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }

                    Text(strings.alarmBackgroundLabel, style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                onPickImage(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (!bgImageUri.isNullOrBlank()) strings.customImageSelected
                                else strings.pickBackgroundImage,
                                maxLines = 1
                            )
                        }
                        if (!bgImageUri.isNullOrBlank()) {
                            TextButton(onClick = onClearBgImage) {
                                Text(strings.useDefaultBackground, maxLines = 1)
                            }
                        }
                    }
                    if (!bgImageUri.isNullOrBlank() && File(bgImageUri).exists()) {
                        AsyncImage(
                            model = File(bgImageUri),
                            contentDescription = strings.alarmBackgroundLabel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.repeatDone) }
        }
    )
}
