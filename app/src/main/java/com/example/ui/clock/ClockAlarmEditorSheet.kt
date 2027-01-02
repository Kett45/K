package com.example.ui.clock

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.alarm.AudioRecorderHelper
import com.example.alarm.RingtonePickerHelper
import com.example.alarm.RingtonePreviewPlayer
import com.example.clock.ClockMath
import com.example.data.AlarmSoundType
import com.example.data.ClockAlarmEntity
import com.example.data.HabitEntity
import com.example.localization.LocalAppStrings
import com.example.ui.components.CameraOrientationPolicy
import com.example.ui.theme.DisplayFontFamily
import com.example.util.MediaStorageHelper
import com.example.util.formatTimeMinutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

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
    var followUpSpec by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.followUpSpec() ?: com.example.data.FollowUpSpec())
    }
    var isTransformingImage by remember { mutableStateOf(false) }

    val recorderHelper = remember { AudioRecorderHelper(context) }
    val ringtonePlayer = remember { RingtonePreviewPlayer(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var isPlayingPreview by remember { mutableStateOf(false) }
    var isPlayingRingtone by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            recorderHelper.releaseAll()
            ringtonePlayer.stop()
        }
    }

    val ringtoneTitle = remember(soundType, soundUri, strings.defaultSystemRingtone) {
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

            // Optional Link to Habit (locked when editing an existing linked alarm)
            if (activeHabits.isNotEmpty()) {
                val isLinkLocked = existingAlarm?.linkedHabitId != null
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.clockAlarmLinkHabit,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (isLinkLocked) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = strings.clockAlarmHabitBadge,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = linkedHabitId == null,
                        enabled = !isLinkLocked,
                        onClick = { if (!isLinkLocked) linkedHabitId = null },
                        label = { Text(strings.clockAlarmNoLinkedHabit) }
                    )
                    activeHabits.forEach { habit ->
                        FilterChip(
                            selected = linkedHabitId == habit.id,
                            enabled = !isLinkLocked || linkedHabitId == habit.id,
                            onClick = {
                                if (!isLinkLocked) {
                                    linkedHabitId = habit.id
                                    if (label.isBlank()) label = habit.name
                                }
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
                Switch(
                    checked = vibrate,
                    onCheckedChange = { vibrate = it },
                    modifier = Modifier.testTag("clock_editor_vibrate_switch")
                )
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
                    onClick = {
                        recorderHelper.stopPlaying()
                        isPlayingPreview = false
                        val alreadySystem = soundType == AlarmSoundType.SYSTEM
                        soundType = AlarmSoundType.SYSTEM
                        if (soundUri != null && !soundUri!!.startsWith("content://")) {
                            soundUri = null
                        }
                        if (alreadySystem) {
                            runCatching {
                                systemRingtonePicker.launch(
                                    RingtonePickerHelper.buildRingtonePickerIntent(
                                        currentUriString = soundUri,
                                        title = strings.pickSystemRingtone
                                    )
                                )
                            }
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(0, 3)
                ) { Text(strings.soundSystem, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                SegmentedButton(
                    selected = soundType == AlarmSoundType.FILE,
                    onClick = {
                        ringtonePlayer.stop()
                        isPlayingRingtone = false
                        soundType = AlarmSoundType.FILE
                        audioFilePicker.launch(arrayOf("audio/*"))
                    },
                    shape = SegmentedButtonDefaults.itemShape(1, 3)
                ) { Text(strings.soundFile, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                SegmentedButton(
                    selected = soundType == AlarmSoundType.RECORDING,
                    onClick = {
                        ringtonePlayer.stop()
                        isPlayingRingtone = false
                        soundType = AlarmSoundType.RECORDING
                    },
                    shape = SegmentedButtonDefaults.itemShape(2, 3)
                ) { Text(strings.soundRecording, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
            }

            if (soundType == AlarmSoundType.SYSTEM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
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
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clock_editor_pick_ringtone_btn")
                    ) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = ringtoneTitle,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (isPlayingRingtone || ringtonePlayer.isPlaying()) {
                                ringtonePlayer.stop()
                                isPlayingRingtone = false
                            } else {
                                isPlayingRingtone = ringtonePlayer.start(soundUri)
                            }
                        },
                        modifier = Modifier.testTag("clock_editor_preview_ringtone_btn")
                    ) {
                        Icon(
                            imageVector = if (isPlayingRingtone) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlayingRingtone) strings.stopPreview else strings.playPreview
                        )
                    }
                }
            } else if (soundType == AlarmSoundType.FILE) {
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

            val currentBgPath = bgImageUri
            val hasValidBgFile = remember(currentBgPath) {
                if (currentBgPath.isNullOrBlank()) false
                else File(currentBgPath).let { it.exists() && it.isFile && it.length() > 0L }
            }
            val applyImageEdit: (rotateDeg: Float, flipHorizontal: Boolean, cropSquare: Boolean) -> Unit =
                { rotateDeg, flipHorizontal, cropSquare ->
                    val path = bgImageUri
                    if (!path.isNullOrBlank() && !isTransformingImage) {
                        val appContext = context.applicationContext
                        isTransformingImage = true
                        coroutineScope.launch {
                            val updatedPath = withContext(Dispatchers.IO) {
                                transformAlarmImage(
                                    context = appContext,
                                    sourcePath = path,
                                    rotateDeg = rotateDeg,
                                    flipHorizontal = flipHorizontal,
                                    cropSquare = cropSquare
                                )
                            }
                            if (updatedPath != null) {
                                bgImageUri = updatedPath
                            }
                            isTransformingImage = false
                        }
                    }
                }

            if (hasValidBgFile && currentBgPath != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clock_editor_img_preview_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(156.dp)
                                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        ) {
                            AsyncImage(
                                model = remember(currentBgPath) { File(currentBgPath) },
                                contentDescription = strings.customImageSelected,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isTransformingImage) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { applyImageEdit(90f, false, false) },
                                enabled = !isTransformingImage,
                                modifier = Modifier.testTag("clock_editor_img_rotate")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RotateRight,
                                    contentDescription = strings.alarmImgRotate,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { applyImageEdit(0f, true, false) },
                                enabled = !isTransformingImage,
                                modifier = Modifier.testTag("clock_editor_img_flip")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Flip,
                                    contentDescription = strings.alarmImgFlip,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { applyImageEdit(0f, false, true) },
                                enabled = !isTransformingImage,
                                modifier = Modifier.testTag("clock_editor_img_crop")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Crop,
                                    contentDescription = strings.alarmImgCrop,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = {
                                    imagePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isTransformingImage,
                                modifier = Modifier.testTag("clock_editor_img_replace")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Image,
                                    contentDescription = strings.alarmImgReplace,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { bgImageUri = null },
                                enabled = !isTransformingImage,
                                modifier = Modifier.testTag("clock_editor_img_remove")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = strings.alarmImgRemove,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clock_editor_img_pick")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (bgImageUri != null) strings.customImageSelected else strings.pickBackgroundImage)
                }
            }

            HorizontalDivider()

            com.example.ui.components.FollowUpAttachmentSection(
                spec = followUpSpec,
                onSpecChange = { followUpSpec = it }
            )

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
                                linkedHabitId = linkedHabitId,
                                followUpType = cleanedFollowUp.type.name,
                                followUpUri = cleanedFollowUp.uri,
                                followUpLabel = cleanedFollowUp.label?.trim()?.takeIf { it.isNotEmpty() }
                            )
                        )
                    },
                    enabled = !isTransformingImage,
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

/**
 * Decodes [sourcePath] with safe downsampling, applies EXIF orientation normalization,
 * applies requested [rotateDeg], [flipHorizontal], and optional center 1:1 [cropSquare],
 * and writes a brand-new timestamped JPEG inside filesDir/alarm_images so canceling the
 * editor never mutates the previously saved alarm background image.
 */
private fun transformAlarmImage(
    context: Context,
    sourcePath: String,
    rotateDeg: Float,
    flipHorizontal: Boolean,
    cropSquare: Boolean
): String? = runCatching {
    val sourceFile = File(sourcePath)
    if (!sourceFile.exists() || !sourceFile.isFile) return null

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
    var sampleSize = 1
    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
    while (maxDim / sampleSize > 2048) {
        sampleSize *= 2
    }

    val decoded = BitmapFactory.decodeFile(
        sourceFile.absolutePath,
        BitmapFactory.Options().apply { inSampleSize = sampleSize }
    ) ?: return null

    val exifOrientation = runCatching {
        ExifInterface(sourceFile.absolutePath)
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    val exifTransform = CameraOrientationPolicy.resolveTransform(exifOrientation, isFrontCamera = false)

    val matrix = Matrix()
    if (exifTransform.rotationDegrees != 0f) {
        matrix.postRotate(exifTransform.rotationDegrees)
    }
    if (exifTransform.flipHorizontalAfterRotate) {
        matrix.postScale(-1f, 1f)
    }
    if (rotateDeg != 0f) {
        matrix.postRotate(rotateDeg)
    }
    if (flipHorizontal) {
        matrix.postScale(-1f, 1f)
    }

    val transformed = if (!matrix.isIdentity) {
        Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    } else {
        decoded
    }
    if (transformed !== decoded) {
        decoded.recycle()
    }

    val finalBitmap = if (cropSquare && transformed.width != transformed.height) {
        val side = minOf(transformed.width, transformed.height)
        val x = ((transformed.width - side) / 2).coerceAtLeast(0)
        val y = ((transformed.height - side) / 2).coerceAtLeast(0)
        Bitmap.createBitmap(transformed, x, y, side, side).also {
            if (it !== transformed) transformed.recycle()
        }
    } else {
        transformed
    }

    val dir = File(context.filesDir, "alarm_images")
    if (!dir.exists()) dir.mkdirs()
    val outFile = File(dir, "clock_bg_${System.currentTimeMillis()}.jpg")
    FileOutputStream(outFile).use { out ->
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
    }
    finalBitmap.recycle()

    runCatching {
        ExifInterface(outFile.absolutePath).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            saveAttributes()
        }
    }
    outFile.absolutePath
}.getOrNull()
