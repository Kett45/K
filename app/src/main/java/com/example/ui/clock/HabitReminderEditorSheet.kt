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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.alarm.AudioRecorderHelper
import com.example.alarm.RingtonePreviewPlayer
import com.example.data.AlarmSoundType
import com.example.data.HabitEntity
import com.example.data.RecurrenceEngine
import com.example.data.ReminderEntity
import com.example.localization.AppStrings
import com.example.localization.LocalAppStrings
import com.example.util.DateKey
import com.example.util.MediaStorageHelper
import com.example.util.formatTimeMinutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Detail & edit sheet for habit-linked reminders opened from the Alarms tab.
 * Confirmed lock policy: only the link type and base habit schedule/recurrence are read-only;
 * alarm time, days, snooze, vibration, audio/recording, and background image remain editable.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HabitReminderEditorSheet(
    reminder: ReminderEntity,
    habit: HabitEntity?,
    onDismiss: () -> Unit,
    onSave: (ReminderEntity, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val habitName = habit?.name ?: strings.alarmTitleFallback
    var enabled by remember(reminder) { mutableStateOf(reminder.enabled) }
    var timeMinutes by remember(reminder) { mutableIntStateOf(reminder.timeMinutes) }
    var daysMask by remember(reminder) { mutableIntStateOf(reminder.daysOfWeekMask) }
    var snoozeMinutes by remember(reminder) { mutableIntStateOf(reminder.snoozeMinutes) }
    var vibrate by remember(reminder) { mutableStateOf(reminder.vibrate) }
    var soundType by remember(reminder) { mutableStateOf(reminder.soundTypeEnum()) }
    var soundUri by remember(reminder) { mutableStateOf(reminder.soundUri) }
    var bgImageUri by remember(reminder) { mutableStateOf(reminder.backgroundImageUri) }
    var followUpSpec by remember(reminder) { mutableStateOf(reminder.followUpSpec()) }

    val recorderHelper = remember { AudioRecorderHelper(context) }
    val ringtonePlayer = remember { RingtonePreviewPlayer(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var isPlayingPreview by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            recorderHelper.releaseAll()
            ringtonePlayer.stop()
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
                        prefix = "habit_audio",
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
                        prefix = "habit_bg",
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

    val scheduleSummary = remember(habit, strings) {
        formatHabitAlarmEndSummary(habit, strings)
    }
    val baseRecurrenceText = remember(habit, strings) {
        if (habit == null) null
        else {
            val cfg = RecurrenceEngine.configFromHabit(habit)
            val start = DateKey.parseOrNull(habit.startDate) ?: DateKey.today()
            RecurrenceEngine.describeRecurrence(cfg, start, strings)
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            recorderHelper.releaseAll()
            ringtonePlayer.stop()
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = habitName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    modifier = Modifier.testTag("habit_reminder_editor_enabled_switch")
                )
            }

            // Locked Info Banner: Link Type + Base Habit Schedule
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("habit_reminder_locked_info")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${strings.clockAlarmHabitBadge} · $scheduleSummary",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!baseRecurrenceText.isNullOrBlank()) {
                        Text(
                            text = "${strings.repeatSectionLabel}: $baseRecurrenceText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Editable Time Card
            Surface(
                shape = RoundedCornerShape(14.dp),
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
                    .testTag("habit_reminder_editor_time_btn")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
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
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Editable Alarm Days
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
                    val isSelected = (daysMask and bit) != 0
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable {
                                daysMask = if (isSelected) daysMask and bit.inv() else daysMask or bit
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.weekdayShort(isoDay),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider()

            // Vibrate & Snooze
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(strings.clockAlarmVibrate, style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = vibrate,
                    onCheckedChange = { vibrate = it }
                )
            }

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

            // Sound & Recording Preview
            Text(strings.soundOptionLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(
                    AlarmSoundType.SYSTEM to strings.soundSystem,
                    AlarmSoundType.FILE to strings.soundFile,
                    AlarmSoundType.RECORDING to strings.soundRecording
                )
                options.forEachIndexed { idx, (opt, label) ->
                    SegmentedButton(
                        selected = soundType == opt,
                        onClick = {
                            recorderHelper.stopPlaying()
                            isPlayingPreview = false
                            soundType = opt
                        },
                        shape = SegmentedButtonDefaults.itemShape(idx, options.size)
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (soundType == AlarmSoundType.RECORDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = {
                            if (isRecording) {
                                val saved = recorderHelper.stopRecording()
                                isRecording = false
                                if (saved != null) soundUri = saved
                            } else {
                                recorderHelper.stopPlaying()
                                isPlayingPreview = false
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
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
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (isRecording) "${strings.stopRecording} (${recordingSeconds}s)"
                            else strings.recordCustomSound
                        )
                    }
                    if (!soundUri.isNullOrBlank() && !isRecording) {
                        IconButton(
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
                            },
                            modifier = Modifier.testTag("habit_reminder_play_preview_btn")
                        ) {
                            Icon(
                                imageVector = if (isPlayingPreview) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = strings.playPreview,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            } else if (soundType == AlarmSoundType.FILE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { audioFilePicker.launch(arrayOf("audio/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (soundUri != null) strings.selectedAudioFile else strings.pickAudioFile)
                    }
                    if (!soundUri.isNullOrBlank()) {
                        IconButton(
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
                                contentDescription = strings.playPreview
                            )
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(strings.defaultSystemRingtone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Attached Image Thumbnail Preview
            Text(strings.alarmBackgroundLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            val imageFile = remember(bgImageUri) {
                bgImageUri?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (imageFile != null) {
                    AsyncImage(
                        model = imageFile,
                        contentDescription = strings.alarmBackgroundLabel,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("habit_reminder_image_thumbnail")
                    )
                }
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.pickBackgroundImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (imageFile != null) {
                    IconButton(onClick = { bgImageUri = null }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            HorizontalDivider()

            com.example.ui.components.FollowUpAttachmentSection(
                spec = followUpSpec,
                onSpecChange = { followUpSpec = it }
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = {
                        recorderHelper.releaseAll()
                        ringtonePlayer.stop()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(strings.cancel)
                }
                Button(
                    onClick = {
                        recorderHelper.releaseAll()
                        ringtonePlayer.stop()
                        val cleanedFollowUp = when (followUpSpec.type) {
                            com.example.data.FollowUpType.URL -> {
                                val normalized = com.example.data.FollowUpHelper.normalizeWebUrl(followUpSpec.uri)
                                if (normalized != null) followUpSpec.copy(uri = normalized)
                                else com.example.data.FollowUpSpec()
                            }
                            com.example.data.FollowUpType.LOCAL_VIDEO,
                            com.example.data.FollowUpType.LOCAL_AUDIO -> {
                                if (!followUpSpec.uri.isNullOrBlank()) followUpSpec
                                else com.example.data.FollowUpSpec()
                            }
                            com.example.data.FollowUpType.NONE -> com.example.data.FollowUpSpec()
                        }
                        onSave(
                            reminder.copy(
                                enabled = enabled,
                                timeMinutes = timeMinutes,
                                daysOfWeekMask = if (daysMask == 0) ReminderEntity.ALL_DAYS_MASK else daysMask,
                                snoozeMinutes = snoozeMinutes,
                                vibrate = vibrate,
                                soundType = soundType.name,
                                soundUri = soundUri,
                                backgroundImageUri = bgImageUri,
                                followUpType = cleanedFollowUp.type.name,
                                followUpUri = cleanedFollowUp.uri,
                                followUpLabel = cleanedFollowUp.label?.trim()?.takeIf { it.isNotEmpty() }
                            ),
                            habitName
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("habit_reminder_editor_save_btn")
                ) {
                    Text(strings.save, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

fun formatHabitAlarmEndSummary(habit: HabitEntity?, strings: AppStrings): String {
    if (habit == null) return "∞"
    val endDate = habit.endDate?.takeIf { it.isNotBlank() }
    val endType = habit.repeatEndType
    return when {
        endType == "ON_DATE" && endDate != null -> "→ $endDate"
        endType == "AFTER_COUNT" && habit.repeatEndCount != null -> "${habit.repeatEndCount}×"
        habit.repeatType == "NONE" -> habit.startDate
        habit.repeatType == null && endDate != null -> "→ $endDate"
        else -> "∞ ${strings.clockAlarmSnoozeUnlimited}"
    }
}
