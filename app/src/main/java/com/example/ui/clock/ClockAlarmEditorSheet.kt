package com.example.ui.clock

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.alarm.AudioRecorderHelper
import com.example.clock.ClockMath
import com.example.data.AlarmSoundType
import com.example.data.ClockAlarmEntity
import com.example.data.HabitEntity
import com.example.localization.LocalAppStrings
import com.example.ui.theme.DisplayFontFamily
import com.example.util.MediaStorageHelper
import com.example.util.formatTimeMinutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClockAlarmEditorSheet(
    existingAlarm: ClockAlarmEntity?,
    activeHabits: List<HabitEntity>,
    onDismiss: () -> Unit,
    onSave: (ClockAlarmEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var timeMinutes by remember(existingAlarm) {
        mutableIntStateOf(existingAlarm?.timeMinutes ?: (7 * 60))
    }
    var daysMask by remember(existingAlarm) {
        mutableIntStateOf(existingAlarm?.daysOfWeekMask ?: 0)
    }
    var label by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.label ?: "")
    }
    var emoji by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.emoji ?: "⏰")
    }
    var vibrate by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.vibrate ?: true)
    }
    var gradualVolume by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.gradualVolume ?: false)
    }
    var snoozeMinutes by remember(existingAlarm) {
        mutableIntStateOf(existingAlarm?.snoozeMinutes ?: 10)
    }
    var snoozeMaxCount by remember(existingAlarm) {
        mutableIntStateOf(existingAlarm?.snoozeMaxCount ?: 3)
    }
    var linkedHabitId by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.linkedHabitId)
    }
    var soundType by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.soundTypeEnum() ?: AlarmSoundType.SYSTEM)
    }
    var soundUri by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.soundUri)
    }
    var bgImageUri by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.backgroundImageUri)
    }

    val recorderHelper = remember { AudioRecorderHelper(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var isPlayingPreview by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { recorderHelper.releaseAll() }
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
                        prefix = "clock_audio",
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
                        prefix = "clock_bg",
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
            val path = recorderHelper.startRecording()
            if (path != null) {
                isRecording = true
                soundType = AlarmSoundType.RECORDING
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            recorderHelper.releaseAll()
            onDismiss()
        },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingAlarm == null) strings.clockAddAlarm else strings.clockEditAlarm,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Big 24h Time Picker Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                onClick = {
                    TimePickerDialog(
                        context,
                        { _, h, m -> timeMinutes = h * 60 + m },
                        timeMinutes / 60,
                        timeMinutes % 60,
                        true
                    ).show()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clock_editor_time_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AccessTime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.alarmTimeLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = formatTimeMinutes(timeMinutes),
                        fontFamily = DisplayFontFamily,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Label & Emoji Row
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text(strings.clockAlarmLabelHint) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clock_editor_label_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ClockMath.AlarmEmojiPresets.forEach { presetEmoji ->
                    val selected = emoji == presetEmoji
                    Surface(
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                        onClick = { emoji = presetEmoji },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = presetEmoji, fontSize = 18.sp)
                        }
                    }
                }
            }

            // Repeat Days (0 = One-time)
            Text(
                text = strings.repeatDaysLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val daysOrder = listOf(6, 7, 1, 2, 3, 4, 5)
                daysOrder.forEach { isoDay ->
                    val bit = 1 shl (isoDay - 1)
                    val isDaySelected = (daysMask and bit) != 0
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (isDaySelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable {
                                daysMask = if (isDaySelected) daysMask and bit.inv() else daysMask or bit
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.weekdayShort(isoDay),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDaySelected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Optional Link to Habit
            if (activeHabits.isNotEmpty()) {
                Text(
                    text = strings.clockAlarmLinkHabit,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = linkedHabitId == null,
                        onClick = { linkedHabitId = null },
                        label = { Text(strings.clockAlarmNoLinkedHabit) }
                    )
                    activeHabits.forEach { habit ->
                        FilterChip(
                            selected = linkedHabitId == habit.id,
                            onClick = {
                                linkedHabitId = habit.id
                                if (label.isBlank()) label = habit.name
                            },
                            label = { Text(habit.name) }
                        )
                    }
                }
            }

            HorizontalDivider()

            // Vibrate & Gradual Volume
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(strings.clockAlarmVibrate, style = MaterialTheme.typography.bodyMedium)
                Switch(checked = vibrate, onCheckedChange = { vibrate = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(strings.clockAlarmGradualVolume, style = MaterialTheme.typography.bodyMedium)
                Switch(checked = gradualVolume, onCheckedChange = { gradualVolume = it })
            }

            // Snooze Duration & Max Count
            Text(strings.snoozeLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(5, 10, 15, 30).forEach { mins ->
                    FilterChip(
                        selected = snoozeMinutes == mins,
                        onClick = { snoozeMinutes = mins },
                        label = { Text("$mins ${strings.minutesShort}") }
                    )
                }
            }

            Text(strings.clockAlarmSnoozeCount, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1, 3, 5, 0).forEach { cnt ->
                    FilterChip(
                        selected = snoozeMaxCount == cnt,
                        onClick = { snoozeMaxCount = cnt },
                        label = {
                            Text(if (cnt == 0) strings.clockAlarmSnoozeUnlimited else "$cnt×")
                        }
                    )
                }
            }

            // Sound & Background Image
            Text(strings.soundOptionLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = soundType == AlarmSoundType.SYSTEM,
                    onClick = { soundType = AlarmSoundType.SYSTEM },
                    shape = SegmentedButtonDefaults.itemShape(0, 3)
                ) { Text(strings.soundSystem, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                SegmentedButton(
                    selected = soundType == AlarmSoundType.FILE,
                    onClick = {
                        soundType = AlarmSoundType.FILE
                        audioFilePicker.launch(arrayOf("audio/*"))
                    },
                    shape = SegmentedButtonDefaults.itemShape(1, 3)
                ) { Text(strings.soundFile, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                SegmentedButton(
                    selected = soundType == AlarmSoundType.RECORDING,
                    onClick = { soundType = AlarmSoundType.RECORDING },
                    shape = SegmentedButtonDefaults.itemShape(2, 3)
                ) { Text(strings.soundRecording, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
            }

            if (soundType == AlarmSoundType.FILE) {
                OutlinedButton(
                    onClick = { audioFilePicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AudioFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (soundUri != null) strings.selectedAudioFile else strings.pickAudioFile)
                }
            } else if (soundType == AlarmSoundType.RECORDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (isRecording) {
                                val savedPath = recorderHelper.stopRecording()
                                isRecording = false
                                if (savedPath != null) soundUri = savedPath
                            } else {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    val path = recorderHelper.startRecording()
                                    if (path != null) isRecording = true
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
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
                    if (!isRecording && !soundUri.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                if (isPlayingPreview) {
                                    recorderHelper.stopPlaying()
                                    isPlayingPreview = false
                                } else {
                                    soundUri?.let { path ->
                                        isPlayingPreview = true
                                        recorderHelper.startPlaying(path) { isPlayingPreview = false }
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (isPlayingPreview) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Image, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (bgImageUri != null) strings.customImageSelected else strings.pickBackgroundImage)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = {
                        recorderHelper.releaseAll()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(strings.cancel)
                }
                Button(
                    onClick = {
                        recorderHelper.releaseAll()
                        onSave(
                            ClockAlarmEntity(
                                id = existingAlarm?.id ?: 0L,
                                timeMinutes = timeMinutes,
                                daysOfWeekMask = daysMask,
                                enabled = true,
                                label = label.trim(),
                                emoji = emoji,
                                soundType = soundType.name,
                                soundUri = soundUri,
                                backgroundImageUri = bgImageUri,
                                vibrate = vibrate,
                                gradualVolume = gradualVolume,
                                snoozeMinutes = snoozeMinutes,
                                snoozeMaxCount = snoozeMaxCount,
                                skipNext = false,
                                linkedHabitId = linkedHabitId
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("clock_editor_save_btn")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.save, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
