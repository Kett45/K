package com.example.ui.components

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.alarm.AudioRecorderHelper
import com.example.alarm.RingtonePickerHelper
import com.example.alarm.RingtonePreviewPlayer
import com.example.data.AlarmSoundType
import com.example.data.AppSettings
import com.example.data.HabitEntity
import com.example.data.HabitRepeatType
import com.example.data.HabitScope
import com.example.data.HabitType
import com.example.data.RecurrenceConfig
import com.example.data.RecurrenceEngine
import com.example.data.RecurrenceScope
import com.example.data.ReminderDraft
import com.example.data.ReminderEntity
import com.example.data.RepeatEndType
import com.example.data.SleepWindowHelper
import com.example.data.SlotEntity
import com.example.localization.LocalAppStrings
import com.example.util.DateKey
import com.example.util.MediaStorageHelper
import com.example.util.formatNumberClean
import com.example.util.formatTimeMinutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Compact, single-screen Add / Edit Habit hub ("Dialog" — never accidentally dismissed by scrolling).
 * All secondary pickers open as clean focused mini-dialogs while keeping 100% of existing features.
 * When a habit has a clock time, Morning / Midday / Evening slot is assigned automatically.
 */
@Composable
fun HabitEditorSheet(
    existingHabit: HabitEntity?,
    existingReminder: ReminderEntity?,
    slots: List<SlotEntity>,
    referenceDate: DateKey,
    settings: AppSettings = AppSettings(),
    initialStartMinutes: Int? = null,
    initialAllDay: Boolean? = null,
    onDismiss: () -> Unit,
    onSave: (HabitEntity, ReminderDraft?) -> Unit,
    onSaveWithScope: ((HabitEntity, ReminderDraft?, RecurrenceScope) -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onDeleteWithScope: ((RecurrenceScope) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val effectiveStartDate = remember(existingHabit, referenceDate) {
        existingHabit?.startDate?.let { DateKey.parseOrNull(it) } ?: referenceDate
    }
    val sleepSchedule = remember(settings, effectiveStartDate) {
        SleepWindowHelper.scheduleForDate(settings, effectiveStartDate)
    }

    var name by remember(existingHabit) { mutableStateOf(existingHabit?.name ?: "") }
    var type by remember(existingHabit) {
        mutableStateOf(existingHabit?.habitTypeEnum() ?: HabitType.CHECK)
    }
    var selectedSlotId by remember(existingHabit, slots) {
        val validExisting = existingHabit?.slotId?.takeIf { id -> slots.any { it.id == id } }
        mutableStateOf(validExisting ?: slots.firstOrNull()?.id ?: 1L)
    }
    var iconKey by remember(existingHabit) { mutableStateOf(existingHabit?.iconKey ?: "star") }
    var colorHex by remember(existingHabit) {
        mutableStateOf(existingHabit?.colorHex ?: HabitColorPalette.first())
    }
    var targetText by remember(existingHabit) {
        mutableStateOf(existingHabit?.targetValue?.let { formatNumberClean(it) } ?: "")
    }
    var presetsCsv by remember(existingHabit) {
        mutableStateOf(existingHabit?.numberPresetsCsv ?: "5,10,15,20,30")
    }

    // Time & Duration state (Google Calendar style, locked out of sleep hours)
    val defaultAwakeRange = remember(existingHabit, initialStartMinutes, sleepSchedule) {
        val desired = existingHabit?.startMinutes ?: initialStartMinutes ?: (9 * 60)
        val desiredDur = if (existingHabit?.startMinutes != null && existingHabit.endMinutes != null &&
            existingHabit.endMinutes > existingHabit.startMinutes
        ) {
            existingHabit.endMinutes - existingHabit.startMinutes
        } else 60
        SleepWindowHelper.clampToAwakeRange(desired, desiredDur, sleepSchedule)
    }
    var allDay by remember(existingHabit, initialAllDay, initialStartMinutes) {
        mutableStateOf(
            when {
                existingHabit != null -> existingHabit.allDay
                initialAllDay != null -> initialAllDay
                initialStartMinutes != null -> false
                else -> true
            }
        )
    }
    var startMinutes by remember(existingHabit, initialStartMinutes, defaultAwakeRange) {
        mutableIntStateOf(existingHabit?.startMinutes ?: defaultAwakeRange.first)
    }
    var endMinutes by remember(existingHabit, initialStartMinutes, defaultAwakeRange) {
        mutableIntStateOf(existingHabit?.endMinutes ?: defaultAwakeRange.second)
    }

    val invalidOrder = !allDay && endMinutes <= startMinutes
    val sleepConflict = !allDay && !invalidOrder &&
        SleepWindowHelper.isRangeOverlappingSleep(startMinutes, endMinutes, sleepSchedule)

    // Automatically resolve Morning / Midday / Evening slot whenever habit has a specific time
    val effectiveSlotId = if (!allDay) {
        resolveAutoSlotId(startMinutes, slots)
    } else {
        selectedSlotId
    }
    val effectiveSlot = slots.firstOrNull { it.id == effectiveSlotId }

    // Google Calendar recurrence config
    var recurrenceConfig by remember(existingHabit) {
        mutableStateOf(
            if (existingHabit != null) {
                RecurrenceEngine.configFromHabit(existingHabit)
            } else {
                RecurrenceConfig(type = HabitRepeatType.DAILY, interval = 1)
            }
        )
    }

    // Reminder state
    var alarmEnabled by remember(existingReminder) {
        mutableStateOf(existingReminder?.enabled ?: false)
    }
    var alarmTimeMinutes by remember(existingReminder) {
        mutableIntStateOf(existingReminder?.timeMinutes ?: (8 * 60))
    }
    var alarmDaysMask by remember(existingReminder) {
        mutableIntStateOf(existingReminder?.daysOfWeekMask ?: ReminderEntity.ALL_DAYS_MASK)
    }
    var alarmSnooze by remember(existingReminder) {
        mutableIntStateOf(existingReminder?.snoozeMinutes ?: 10)
    }
    var alarmVibrate by remember(existingReminder) {
        mutableStateOf(existingReminder?.vibrate ?: true)
    }
    var soundType by remember(existingReminder) {
        mutableStateOf(existingReminder?.soundTypeEnum() ?: AlarmSoundType.SYSTEM)
    }
    var soundUri by remember(existingReminder) { mutableStateOf(existingReminder?.soundUri) }
    var bgImageUri by remember(existingReminder) {
        mutableStateOf(existingReminder?.backgroundImageUri)
    }

    // Compact mini-dialog visibility flags
    var showTypeDialog by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showTimeDialog by remember { mutableStateOf(false) }
    var showRepeatPicker by remember { mutableStateOf(false) }
    var showCustomRepeat by remember { mutableStateOf(false) }
    var showAlarmDialog by remember { mutableStateOf(false) }
    var pendingSaveForScope by remember { mutableStateOf<Pair<HabitEntity, ReminderDraft>?>(null) }
    var showDeleteScopeDialog by remember { mutableStateOf(false) }

    // Lazy audio recorder
    var recorderHelperInstance by remember { mutableStateOf<AudioRecorderHelper?>(null) }
    val getRecorderHelper = remember(context) {
        {
            recorderHelperInstance ?: AudioRecorderHelper(context).also {
                recorderHelperInstance = it
            }
        }
    }
    val ringtonePlayer = remember { RingtonePreviewPlayer(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var isPlayingPreview by remember { mutableStateOf(false) }
    var isPlayingRingtone by remember { mutableStateOf(false) }
    var micNotice by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            recorderHelperInstance?.releaseAll()
            ringtonePlayer.stop()
        }
    }

    val systemRingtoneTitle = remember(soundType, soundUri, strings.defaultSystemRingtone) {
        if (soundType == AlarmSoundType.SYSTEM) {
            RingtonePickerHelper.resolveRingtoneTitle(
                context = context,
                uriString = soundUri,
                fallbackTitle = strings.defaultSystemRingtone
            )
        } else {
            strings.defaultSystemRingtone
        }
    }

    val systemRingtonePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked = RingtonePickerHelper.extractPickedRingtoneUri(result.data)
            if (picked != null) {
                ringtonePlayer.stop()
                isPlayingRingtone = false
                soundType = AlarmSoundType.SYSTEM
                soundUri = picked.toString()
            }
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                delay(1000L)
                recordingSeconds++
            }
        }
    }

    val audioFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val appContext = context.applicationContext
            coroutineScope.launch {
                val copied = withContext(Dispatchers.IO) {
                    MediaStorageHelper.copyUriToInternalFile(
                        context = appContext,
                        sourceUri = uri,
                        subDir = "alarm_audio",
                        prefix = "audio",
                        defaultExtension = "m4a"
                    )
                }
                if (copied != null) {
                    soundType = AlarmSoundType.FILE
                    soundUri = copied
                }
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val appContext = context.applicationContext
            coroutineScope.launch {
                val copied = withContext(Dispatchers.IO) {
                    MediaStorageHelper.copyUriToInternalFile(
                        context = appContext,
                        sourceUri = uri,
                        subDir = "alarm_images",
                        prefix = "bg",
                        defaultExtension = "jpg"
                    )
                }
                if (copied != null) {
                    bgImageUri = copied
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micNotice = false
            val path = getRecorderHelper().startRecording()
            if (path != null) {
                isRecording = true
                soundType = AlarmSoundType.RECORDING
            }
        } else {
            micNotice = true
        }
    }

    val closeSafely = {
        recorderHelperInstance?.releaseAll()
        ringtonePlayer.stop()
        onDismiss()
    }

    Dialog(
        onDismissRequest = closeSafely,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // --- Compact Top Action Bar ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = closeSafely,
                        modifier = Modifier.testTag("habit_editor_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.cancel
                        )
                    }
                    Text(
                        text = if (existingHabit == null) strings.addHabit else strings.editHabit,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                    )
                    if (existingHabit != null && (onDelete != null || onDeleteWithScope != null)) {
                        IconButton(
                            onClick = {
                                if (RecurrenceEngine.isRecurring(existingHabit) && onDeleteWithScope != null) {
                                    showDeleteScopeDialog = true
                                } else {
                                    recorderHelperInstance?.releaseAll()
                                    onDelete?.invoke()
                                    onDismiss()
                                }
                            },
                            modifier = Modifier.testTag("habit_editor_delete_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = strings.delete,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (isRecording) {
                                val saved = getRecorderHelper().stopRecording()
                                isRecording = false
                                if (saved != null) soundUri = saved
                            }
                            val trimmed = name.trim()
                            if (trimmed.isEmpty()) return@Button

                            val startIso = effectiveStartDate.toIsoString()
                            val endIso = when {
                                recurrenceConfig.type == HabitRepeatType.NONE -> startIso
                                recurrenceConfig.endType == RepeatEndType.ON_DATE -> recurrenceConfig.endDateIso
                                else -> null
                            }
                            val derivedScope = when (recurrenceConfig.type) {
                                HabitRepeatType.NONE -> HabitScope.DAY_ONLY
                                else -> HabitScope.FROM_DATE
                            }

                            val entity = HabitEntity(
                                id = existingHabit?.id ?: 0L,
                                name = trimmed,
                                type = type.name,
                                iconKey = iconKey,
                                colorHex = colorHex,
                                slotId = effectiveSlotId,
                                sortOrder = existingHabit?.sortOrder ?: 999,
                                active = existingHabit?.active ?: true,
                                createdAt = existingHabit?.createdAt ?: System.currentTimeMillis(),
                                targetValue = if (type == HabitType.NUMBER) targetText.toDoubleOrNull() else null,
                                numberPresetsCsv = presetsCsv.ifBlank { "5,10,15,20,30" },
                                scope = derivedScope.name,
                                startDate = startIso,
                                endDate = endIso,
                                allDay = allDay,
                                startMinutes = if (allDay) null else startMinutes,
                                endMinutes = if (allDay) null else endMinutes,
                                repeatType = recurrenceConfig.type.name,
                                repeatInterval = recurrenceConfig.normalizedInterval(),
                                repeatDaysMask = if (recurrenceConfig.type == HabitRepeatType.WEEKLY) {
                                    recurrenceConfig.effectiveDaysMask(effectiveStartDate)
                                } else 0,
                                repeatMonthlyMode = recurrenceConfig.monthlyMode.name,
                                repeatEndType = if (recurrenceConfig.type == HabitRepeatType.NONE) {
                                    RepeatEndType.NEVER.name
                                } else recurrenceConfig.endType.name,
                                repeatEndCount = if (recurrenceConfig.endType == RepeatEndType.AFTER_COUNT) {
                                    (recurrenceConfig.endCount ?: 1).coerceAtLeast(1)
                                } else null,
                                excludedDatesCsv = existingHabit?.excludedDatesCsv ?: ""
                            )

                            val reminderDraft = ReminderDraft(
                                enabled = alarmEnabled,
                                timeMinutes = alarmTimeMinutes,
                                daysOfWeekMask = alarmDaysMask,
                                soundType = soundType,
                                soundUri = soundUri,
                                backgroundImageUri = bgImageUri,
                                snoozeMinutes = alarmSnooze,
                                vibrate = alarmVibrate
                            )

                            if (existingHabit != null && RecurrenceEngine.isRecurring(existingHabit) && onSaveWithScope != null) {
                                pendingSaveForScope = entity to reminderDraft
                            } else {
                                recorderHelperInstance?.releaseAll()
                                ringtonePlayer.stop()
                                onSave(entity, reminderDraft)
                                onDismiss()
                            }
                        },
                        enabled = name.isNotBlank() && !invalidOrder && !sleepConflict,
                        shape = AdatyButtonTokens.PillShape,
                        modifier = Modifier
                            .heightIn(min = AdatyButtonTokens.MinTouchHeight)
                            .testTag("save_habit_button")
                    ) {
                        Text(strings.save, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                // --- Habit Name Input ---
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.habitNameLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("habit_name_input")
                )

                // --- Row 1: Type | Color & Icon ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val typeSummary = if (type == HabitType.NUMBER) {
                        val t = targetText.ifBlank { "—" }
                        "${strings.habitTypeNumber} ($t)"
                    } else strings.habitTypeCheck

                    CompactOptionTile(
                        icon = if (type == HabitType.NUMBER) Icons.Filled.Numbers else Icons.Filled.CheckCircle,
                        title = strings.habitTypeLabel,
                        value = typeSummary,
                        onClick = { showTypeDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("habit_tile_type")
                    )

                    // Appearance tile with live color+icon swatch
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showAppearanceDialog = true }
                            .testTag("habit_tile_appearance")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorHex))
                            ) {
                                HabitSymbol(
                                    iconKey = iconKey,
                                    tint = Color.White,
                                    iconSize = 16.dp
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.habitAppearanceLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = habitSymbolDisplayLabel(iconKey),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // --- Row 2: Time & Duration | Repeat ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val timeSummary = if (allDay) {
                        strings.habitAllDayLabel
                    } else if (!invalidOrder) {
                        "${formatTimeMinutes(startMinutes)}–${formatTimeMinutes(endMinutes)}"
                    } else {
                        "${formatTimeMinutes(startMinutes)}–?"
                    }
                    CompactOptionTile(
                        icon = if (sleepConflict) Icons.Filled.Bedtime else Icons.Filled.AccessTime,
                        title = strings.habitTimeDurationLabel,
                        value = timeSummary,
                        isError = invalidOrder || sleepConflict,
                        onClick = { showTimeDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("habit_tile_time")
                    )

                    CompactOptionTile(
                        icon = Icons.Filled.Repeat,
                        title = strings.repeatSectionLabel,
                        value = RecurrenceEngine.describeRecurrence(recurrenceConfig, effectiveStartDate, strings),
                        onClick = { showRepeatPicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("habit_repeat_row")
                    )
                }

                // --- Row 3: Alarm & Media (Full Width) ---
                val alarmSummary = if (alarmEnabled) {
                    buildString {
                        append("${strings.habitAlarmOnLabel} · ${formatTimeMinutes(alarmTimeMinutes)}")
                        append(" · ${alarmSnooze}${strings.minutesShort}")
                        if (soundType == AlarmSoundType.RECORDING) append(" · 🎙")
                        else if (soundType == AlarmSoundType.FILE) append(" · 🎵")
                        if (!bgImageUri.isNullOrBlank()) append(" · 🖼")
                        if (alarmVibrate) append(" · 📳")
                    }
                } else {
                    strings.habitAlarmOffLabel
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (alarmEnabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showAlarmDialog = true }
                        .testTag("habit_tile_alarm")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Alarm,
                                contentDescription = null,
                                tint = if (alarmEnabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = strings.habitAlarmMediaLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = alarmSummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // --- Compact Inline Conflict Warning (only when sleep/order conflicts) ---
                if (invalidOrder || sleepConflict) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .clickable { showTimeDialog = true }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (invalidOrder) strings.habitEndAfterStartWarning
                            else "${strings.habitSleepConflictWarning} (${formatTimeMinutes(sleepSchedule.sleepMinutes)}–${formatTimeMinutes(sleepSchedule.wakeMinutes)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // --- Subtle Auto-Assigned Period Badge (no manual selector clutter when timed!) ---
                if (effectiveSlot != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val badgeLabel = if (!allDay) {
                            "${strings.habitAutoSlotPrefix}: ${localizedSlotName(effectiveSlot, strings)}"
                        } else {
                            "${strings.habitSlotLabel}: ${localizedSlotName(effectiveSlot, strings)}"
                        }
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    // --- Focused Mini-Dialogs ---
    if (showTypeDialog) {
        HabitTypeDialog(
            type = type,
            targetText = targetText,
            presetsCsv = presetsCsv,
            onTypeChange = { type = it },
            onTargetChange = { targetText = it },
            onPresetsChange = { presetsCsv = it },
            onDismiss = { showTypeDialog = false }
        )
    }

    if (showAppearanceDialog) {
        HabitAppearanceDialog(
            colorHex = colorHex,
            iconKey = iconKey,
            onColorChange = { colorHex = it },
            onIconChange = { iconKey = it },
            onDismiss = { showAppearanceDialog = false }
        )
    }

    if (showTimeDialog) {
        HabitTimeDialog(
            allDay = allDay,
            startMinutes = startMinutes,
            endMinutes = endMinutes,
            sleepSchedule = sleepSchedule,
            slots = slots,
            selectedSlotId = effectiveSlotId,
            onAllDayChange = { allDay = it },
            onStartChange = { startMinutes = it },
            onEndChange = { endMinutes = it },
            onSlotChange = { selectedSlotId = it },
            onDismiss = { showTimeDialog = false }
        )
    }

    if (showRepeatPicker) {
        RecurrencePickerDialog(
            currentConfig = recurrenceConfig,
            startDate = effectiveStartDate,
            onSelect = { selected ->
                recurrenceConfig = selected
                showRepeatPicker = false
            },
            onOpenCustom = {
                showRepeatPicker = false
                showCustomRepeat = true
            },
            onDismiss = { showRepeatPicker = false }
        )
    }

    if (showCustomRepeat) {
        CustomRecurrenceDialog(
            initialConfig = recurrenceConfig,
            startDate = effectiveStartDate,
            onSave = { updated ->
                recurrenceConfig = updated
                showCustomRepeat = false
            },
            onDismiss = { showCustomRepeat = false }
        )
    }

    if (showAlarmDialog) {
        HabitAlarmMediaDialog(
            alarmEnabled = alarmEnabled,
            alarmTimeMinutes = alarmTimeMinutes,
            alarmDaysMask = alarmDaysMask,
            alarmSnooze = alarmSnooze,
            alarmVibrate = alarmVibrate,
            soundType = soundType,
            soundUri = soundUri,
            systemRingtoneTitle = systemRingtoneTitle,
            isPlayingRingtone = isPlayingRingtone,
            bgImageUri = bgImageUri,
            isRecording = isRecording,
            recordingSeconds = recordingSeconds,
            isPlayingPreview = isPlayingPreview,
            micNotice = micNotice,
            onAlarmEnabledChange = { alarmEnabled = it },
            onAlarmTimeChange = { alarmTimeMinutes = it },
            onAlarmDaysMaskChange = { alarmDaysMask = it },
            onAlarmSnoozeChange = { alarmSnooze = it },
            onAlarmVibrateChange = { alarmVibrate = it },
            onSoundTypeChange = { nextType ->
                if (nextType != AlarmSoundType.SYSTEM) {
                    ringtonePlayer.stop()
                    isPlayingRingtone = false
                } else {
                    recorderHelperInstance?.stopPlaying()
                    isPlayingPreview = false
                    if (soundUri != null && !soundUri!!.startsWith("content://")) {
                        soundUri = null
                    }
                }
                soundType = nextType
            },
            onPickSystemRingtone = {
                ringtonePlayer.stop()
                isPlayingRingtone = false
                runCatching {
                    systemRingtonePicker.launch(
                        RingtonePickerHelper.buildRingtonePickerIntent(
                            currentUriString = soundUri,
                            title = strings.pickSystemRingtone
                        )
                    )
                }
            },
            onToggleRingtonePreview = {
                if (isPlayingRingtone || ringtonePlayer.isPlaying()) {
                    ringtonePlayer.stop()
                    isPlayingRingtone = false
                } else {
                    isPlayingRingtone = ringtonePlayer.start(soundUri)
                }
            },
            onPickAudioFile = { audioFilePicker.launch(arrayOf("audio/*")) },
            onToggleRecording = { hasPerm ->
                if (isRecording) {
                    val saved = getRecorderHelper().stopRecording()
                    isRecording = false
                    if (saved != null) soundUri = saved
                } else if (hasPerm) {
                    micNotice = false
                    val path = getRecorderHelper().startRecording()
                    if (path != null) isRecording = true
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onTogglePreview = {
                val uri = soundUri ?: return@HabitAlarmMediaDialog
                if (isPlayingPreview) {
                    getRecorderHelper().stopPlaying()
                    isPlayingPreview = false
                } else {
                    isPlayingPreview = getRecorderHelper().startPlaying(uri) {
                        isPlayingPreview = false
                    }
                }
            },
            onPickImage = { req -> imagePicker.launch(req) },
            onClearBgImage = { bgImageUri = null },
            onDismiss = {
                ringtonePlayer.stop()
                isPlayingRingtone = false
                showAlarmDialog = false
            }
        )
    }

    pendingSaveForScope?.let { (editedEntity, draft) ->
        RecurringScopeDialog(
            isDelete = false,
            habitName = editedEntity.name,
            onConfirm = { scope ->
                pendingSaveForScope = null
                recorderHelperInstance?.releaseAll()
                onSaveWithScope?.invoke(editedEntity, draft, scope)
                onDismiss()
            },
            onDismiss = { pendingSaveForScope = null }
        )
    }

    if (showDeleteScopeDialog && existingHabit != null) {
        RecurringScopeDialog(
            isDelete = true,
            habitName = existingHabit.name,
            onConfirm = { scope ->
                showDeleteScopeDialog = false
                recorderHelperInstance?.releaseAll()
                onDeleteWithScope?.invoke(scope)
                onDismiss()
            },
            onDismiss = { showDeleteScopeDialog = false }
        )
    }
}

@Composable
private fun CompactOptionTile(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isError) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isError) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isError) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isError) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
