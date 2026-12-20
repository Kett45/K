package com.example.ui.components

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.alarm.AudioRecorderHelper
import com.example.data.AlarmSoundType
import com.example.data.HabitEntity
import com.example.data.HabitScope
import com.example.data.HabitType
import com.example.data.ReminderDraft
import com.example.data.ReminderEntity
import com.example.data.SlotEntity
import com.example.localization.LocalAppStrings
import com.example.util.DateKey
import com.example.util.MediaStorageHelper
import com.example.util.MonthKey
import com.example.util.formatNumberClean
import com.example.util.formatTimeMinutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val EditorDecimalRegex = Regex("^\\d*\\.?\\d*$")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HabitEditorSheet(
    existingHabit: HabitEntity?,
    existingReminder: ReminderEntity?,
    slots: List<SlotEntity>,
    referenceDate: DateKey,
    onDismiss: () -> Unit,
    onSave: (HabitEntity, ReminderDraft?) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(existingHabit) { mutableStateOf(existingHabit?.name ?: "") }
    var type by remember(existingHabit) {
        mutableStateOf(existingHabit?.habitTypeEnum() ?: HabitType.CHECK)
    }
    var selectedSlotId by remember(existingHabit, slots) {
        val validExisting = existingHabit?.slotId?.takeIf { id -> slots.any { it.id == id } }
        mutableStateOf(validExisting ?: slots.firstOrNull()?.id ?: 1L)
    }
    var scope by remember(existingHabit) {
        mutableStateOf(existingHabit?.habitScopeEnum() ?: HabitScope.FROM_DATE)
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
    var soundType by remember(existingReminder) {
        mutableStateOf(existingReminder?.soundTypeEnum() ?: AlarmSoundType.SYSTEM)
    }
    var soundUri by remember(existingReminder) { mutableStateOf(existingReminder?.soundUri) }
    var bgImageUri by remember(existingReminder) {
        mutableStateOf(existingReminder?.backgroundImageUri)
    }

    // Lazy custom audio recorder inside the editor — only instantiated if user actually records or previews
    var recorderHelperInstance by remember { mutableStateOf<AudioRecorderHelper?>(null) }
    val getRecorderHelper = remember(context) {
        {
            recorderHelperInstance ?: AudioRecorderHelper(context).also {
                recorderHelperInstance = it
            }
        }
    }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var isPlayingPreview by remember { mutableStateOf(false) }
    var micNotice by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { recorderHelperInstance?.releaseAll() }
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

    ModalBottomSheet(
        onDismissRequest = {
            recorderHelperInstance?.releaseAll()
            onDismiss()
        },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existingHabit == null) strings.addHabit else strings.editHabit,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(strings.habitNameLabel) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("habit_name_input")
            )

            // Type selector
            Text(text = strings.habitTypeLabel, style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = type == HabitType.CHECK,
                    onClick = { type = HabitType.CHECK },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("habit_type_check")
                ) { Text(strings.habitTypeCheck) }
                SegmentedButton(
                    selected = type == HabitType.NUMBER,
                    onClick = { type = HabitType.NUMBER },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("habit_type_number")
                ) { Text(strings.habitTypeNumber) }
            }

            if (type == HabitType.NUMBER) {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { if (it.isEmpty() || it.matches(EditorDecimalRegex)) targetText = it },
                    label = { Text(strings.targetValueLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = presetsCsv,
                    onValueChange = { presetsCsv = it },
                    label = { Text(strings.presetsLabel) },
                    placeholder = { Text(strings.presetsHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Slot selector
            Text(text = strings.habitSlotLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                slots.forEach { slot ->
                    FilterChip(
                        selected = selectedSlotId == slot.id,
                        onClick = { selectedSlotId = slot.id },
                        label = {
                            Text("${localizedSlotName(slot, strings)} (${formatTimeMinutes(slot.timeMinutes)})")
                        }
                    )
                }
            }

            // Scope selector
            Text(text = strings.habitScopeLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    HabitScope.DAY_ONLY to strings.scopeDayOnly,
                    HabitScope.FROM_DATE to strings.scopeFromDate,
                    HabitScope.ALL_MONTH to strings.scopeAllMonth
                ).forEach { (sc, label) ->
                    FilterChip(
                        selected = scope == sc,
                        onClick = { scope = sc },
                        label = { Text(label) }
                    )
                }
            }

            // Color picker
            Text(text = strings.habitColorLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HabitColorPalette.forEach { hex ->
                    val selected = colorHex == hex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (selected) 3.dp else 0.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { colorHex = hex },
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

            // Icon picker
            Text(text = strings.habitIconLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HabitIconCatalog.forEach { choice ->
                    val selected = iconKey == choice.key
                    Box(
                        modifier = Modifier
                            .size(42.dp)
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
                            .clickable { iconKey = choice.key },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = choice.icon,
                            contentDescription = choice.key,
                            tint = if (selected) Color(colorHex) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            HorizontalDivider()

            // --- Real Alarm Section ---
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Alarm,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.enableAlarm,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Switch(
                            checked = alarmEnabled,
                            onCheckedChange = { alarmEnabled = it },
                            modifier = Modifier.testTag("habit_alarm_switch")
                        )
                    }

                    if (alarmEnabled) {
                        // Alarm Time Picker Row
                        OutlinedButton(
                            onClick = {
                                val h = alarmTimeMinutes / 60
                                val m = alarmTimeMinutes % 60
                                TimePickerDialog(
                                    context,
                                    { _, selH, selM -> alarmTimeMinutes = selH * 60 + selM },
                                    h,
                                    m,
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
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Days of week chips
                        Text(text = strings.repeatDaysLabel, style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val daysOrder = listOf(6, 7, 1, 2, 3, 4, 5) // Sat..Fri
                            daysOrder.forEach { isoDay ->
                                val bit = 1 shl (isoDay - 1)
                                val checked = (alarmDaysMask and bit) != 0
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (checked) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surface
                                        )
                                        .clickable {
                                            val next = alarmDaysMask xor bit
                                            if (next != 0) alarmDaysMask = next
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = strings.weekdayShort(isoDay),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (checked) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Snooze choices
                        Text(text = strings.snoozeLabel, style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15, 30).forEach { mins ->
                                FilterChip(
                                    selected = alarmSnooze == mins,
                                    onClick = { alarmSnooze = mins },
                                    label = { Text("$mins ${strings.minutesShort}") }
                                )
                            }
                        }

                        // Sound options: System / Phone file / Record in-app
                        Text(text = strings.soundOptionLabel, style = MaterialTheme.typography.labelMedium)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = soundType == AlarmSoundType.SYSTEM,
                                onClick = {
                                    soundType = AlarmSoundType.SYSTEM
                                    soundUri = null
                                },
                                shape = SegmentedButtonDefaults.itemShape(0, 3)
                            ) { Text(strings.soundSystem, maxLines = 1) }
                            SegmentedButton(
                                selected = soundType == AlarmSoundType.FILE,
                                onClick = { soundType = AlarmSoundType.FILE },
                                shape = SegmentedButtonDefaults.itemShape(1, 3)
                            ) { Text(strings.soundFile, maxLines = 1) }
                            SegmentedButton(
                                selected = soundType == AlarmSoundType.RECORDING,
                                onClick = { soundType = AlarmSoundType.RECORDING },
                                shape = SegmentedButtonDefaults.itemShape(2, 3)
                            ) { Text(strings.soundRecording, maxLines = 1) }
                        }

                        when (soundType) {
                            AlarmSoundType.SYSTEM -> Unit
                            AlarmSoundType.FILE -> {
                                OutlinedButton(
                                    onClick = { audioFilePicker.launch(arrayOf("audio/*")) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.AudioFile, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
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
                                            if (isRecording) {
                                                val saved = getRecorderHelper().stopRecording()
                                                isRecording = false
                                                if (saved != null) soundUri = saved
                                            } else {
                                                val hasPerm = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (hasPerm) {
                                                    micNotice = false
                                                    val path = getRecorderHelper().startRecording()
                                                    if (path != null) isRecording = true
                                                } else {
                                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            }
                                        },
                                        colors = if (isRecording) {
                                            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                        } else {
                                            ButtonDefaults.buttonColors()
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (isRecording) "${strings.stopRecording} (${recordingSeconds}s)"
                                            else strings.recordCustomSound
                                        )
                                    }

                                    if (!isRecording && !soundUri.isNullOrBlank() && File(soundUri!!).exists()) {
                                        OutlinedButton(
                                            onClick = {
                                                if (isPlayingPreview) {
                                                    getRecorderHelper().stopPlaying()
                                                    isPlayingPreview = false
                                                } else {
                                                    isPlayingPreview = getRecorderHelper().startPlaying(soundUri!!) {
                                                        isPlayingPreview = false
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (isPlayingPreview) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                contentDescription = null
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (isPlayingPreview) strings.stopPreview else strings.playPreview)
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

                        // Background image picker (zero-permission Android Photo Picker)
                        Text(text = strings.alarmBackgroundLabel, style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    imagePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (!bgImageUri.isNullOrBlank()) strings.customImageSelected
                                    else strings.pickBackgroundImage
                                )
                            }
                            if (!bgImageUri.isNullOrBlank()) {
                                TextButton(onClick = { bgImageUri = null }) {
                                    Text(strings.useDefaultBackground)
                                }
                            }
                        }

                        if (!bgImageUri.isNullOrBlank() && File(bgImageUri!!).exists()) {
                            AsyncImage(
                                model = File(bgImageUri!!),
                                contentDescription = strings.alarmBackgroundLabel,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(96.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        recorderHelperInstance?.releaseAll()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(strings.cancel) }

                Button(
                    onClick = {
                        if (isRecording) {
                            val saved = getRecorderHelper().stopRecording()
                            isRecording = false
                            if (saved != null) soundUri = saved
                        }
                        val trimmed = name.trim()
                        if (trimmed.isEmpty()) return@Button

                        val startIso = when (scope) {
                            HabitScope.DAY_ONLY -> existingHabit?.startDate ?: referenceDate.toIsoString()
                            HabitScope.FROM_DATE -> existingHabit?.startDate ?: referenceDate.toIsoString()
                            HabitScope.ALL_MONTH -> {
                                val m = MonthKey(referenceDate.year, referenceDate.month)
                                m.firstDate().toIsoString()
                            }
                        }
                        val endIso = when (scope) {
                            HabitScope.DAY_ONLY -> startIso
                            HabitScope.FROM_DATE -> null
                            HabitScope.ALL_MONTH -> {
                                val m = MonthKey(referenceDate.year, referenceDate.month)
                                m.lastDate().toIsoString()
                            }
                        }

                        val entity = HabitEntity(
                            id = existingHabit?.id ?: 0L,
                            name = trimmed,
                            type = type.name,
                            iconKey = iconKey,
                            colorHex = colorHex,
                            slotId = selectedSlotId,
                            sortOrder = existingHabit?.sortOrder ?: 999,
                            active = existingHabit?.active ?: true,
                            createdAt = existingHabit?.createdAt ?: System.currentTimeMillis(),
                            targetValue = if (type == HabitType.NUMBER) targetText.toDoubleOrNull() else null,
                            numberPresetsCsv = presetsCsv.ifBlank { "5,10,15,20,30" },
                            scope = scope.name,
                            startDate = startIso,
                            endDate = endIso
                        )

                        val reminderDraft = ReminderDraft(
                            enabled = alarmEnabled,
                            timeMinutes = alarmTimeMinutes,
                            daysOfWeekMask = alarmDaysMask,
                            soundType = soundType,
                            soundUri = soundUri,
                            backgroundImageUri = bgImageUri,
                            snoozeMinutes = alarmSnooze
                        )

                        recorderHelperInstance?.releaseAll()
                        onSave(entity, reminderDraft)
                        onDismiss()
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_habit_button")
                ) { Text(strings.save) }
            }
        }
    }
}
