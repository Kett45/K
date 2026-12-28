package com.example.ui.clock

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.alarm.AudioRecorderHelper
import com.example.alarm.TimerNotificationHelper
import com.example.clock.ClockMath
import com.example.data.AlarmSoundType
import com.example.data.TimerEntity
import com.example.data.TimerPresetEntity
import com.example.localization.LocalAppStrings
import com.example.ui.ClockUiState
import com.example.ui.theme.DisplayFontFamily
import com.example.util.MediaStorageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TimerShape28 = RoundedCornerShape(28.dp)
private val TimerShape24 = RoundedCornerShape(24.dp)
private val TimerShape16 = RoundedCornerShape(16.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClockTimerTab(
    uiState: ClockUiState,
    onStartTimer: (durationMs: Long, label: String, soundType: String, soundUri: String?) -> Unit,
    onPauseTimer: (TimerEntity) -> Unit,
    onResumeTimer: (TimerEntity) -> Unit,
    onAddOneMin: (TimerEntity) -> Unit,
    onResetTimer: (TimerEntity) -> Unit,
    onDeleteTimer: (TimerEntity) -> Unit,
    onRenameTimer: (TimerEntity, String) -> Unit = { _, _ -> },
    onSavePreset: (String, Long) -> Unit,
    onUpdatePreset: (TimerPresetEntity, String, Long) -> Unit,
    onReplaceQuickPresets: (List<Int>) -> Unit,
    onDeletePreset: (TimerPresetEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var hours by rememberSaveable { mutableIntStateOf(0) }
    var minutes by rememberSaveable { mutableIntStateOf(10) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }
    var label by rememberSaveable { mutableStateOf("") }

    var soundTypeName by rememberSaveable { mutableStateOf(AlarmSoundType.SYSTEM.name) }
    val soundType = remember(soundTypeName) {
        when (soundTypeName) {
            "FILE" -> AlarmSoundType.FILE
            "RECORDING" -> AlarmSoundType.RECORDING
            else -> AlarmSoundType.SYSTEM
        }
    }
    var soundUri by rememberSaveable { mutableStateOf<String?>(null) }

    var showEditPresetsDialog by remember { mutableStateOf(false) }
    var editingSinglePreset by remember { mutableStateOf<TimerPresetEntity?>(null) }

    val hasActiveTimers = uiState.timers.isNotEmpty()
    var showSetupManually by rememberSaveable { mutableStateOf(false) }
    val isSetupVisible = !hasActiveTimers || showSetupManually

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            uiState.timers.forEach { timer ->
                TimerNotificationHelper.showOrUpdate(context, timer)
            }
        }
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
                        prefix = "timer_audio",
                        defaultExtension = "m4a"
                    )
                }
                if (copied != null) {
                    soundTypeName = AlarmSoundType.FILE.name
                    soundUri = copied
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
                soundTypeName = AlarmSoundType.RECORDING.name
            }
        }
    }

    val totalSelectedSeconds = (hours * 3600L) + (minutes * 60L) + seconds
    val totalSelectedMs = totalSelectedSeconds * 1000L

    fun applyDurationSecondsToPicker(durationSecs: Long) {
        val safe = durationSecs.coerceIn(0L, 23 * 3600L + 59 * 60L + 59L)
        hours = (safe / 3600L).toInt()
        minutes = ((safe % 3600L) / 60L).toInt()
        seconds = (safe % 60L).toInt()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("clock_timer_list"),
            contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        // 1. ALWAYS-VISIBLE COMPACT SETUP AT THE TOP (WHEEL PICKERS + QUICK CHIPS)
        if (isSetupVisible) {
            item(key = "samsung_wheel_setup_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = TimerShape28,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Force LTR for HH : MM : SS wheel ordering even when app locale is Arabic
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SamsungTimerWheel(
                                    value = hours,
                                    range = 0..23,
                                    unitLabel = strings.clockTimerHours,
                                    onValueChange = { hours = it },
                                    tagPrefix = "timer_hours"
                                )
                                Text(
                                    text = ":",
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 32.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 22.dp)
                                )
                                SamsungTimerWheel(
                                    value = minutes,
                                    range = 0..59,
                                    unitLabel = strings.clockTimerMinutes,
                                    onValueChange = { minutes = it },
                                    tagPrefix = "timer_minutes"
                                )
                                Text(
                                    text = ":",
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 32.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 22.dp)
                                )
                                SamsungTimerWheel(
                                    value = seconds,
                                    range = 0..59,
                                    unitLabel = strings.clockTimerSeconds,
                                    onValueChange = { seconds = it },
                                    tagPrefix = "timer_seconds"
                                )
                            }
                        }

                        // Clean centered quick increment pill chips (Reset sits beside Start below)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(1, 5, 10).forEach { addMins ->
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        applyDurationSecondsToPicker(totalSelectedSeconds + addMins * 60L)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("timer_quick_add_${addMins}m")
                                ) {
                                    Text(
                                        text = "+$addMins ${strings.minutesShort}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. CIRCULAR PRESET CAPSULES STRIP
            item(key = "circular_presets_section") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.clockTimerPresetsTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            onClick = { showEditPresetsDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("timer_edit_presets_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = strings.editPresets,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = strings.editPresets,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        uiState.timerPresets.forEach { preset ->
                            val isSelected = totalSelectedSeconds == preset.durationSeconds
                            val minsPart = preset.durationSeconds / 60L
                            val secsPart = preset.durationSeconds % 60L
                            val title = if (secsPart == 0L && minsPart > 0L) {
                                "$minsPart"
                            } else {
                                ClockMath.formatPresetDuration(preset.durationSeconds)
                            }
                            val subtitle = if (secsPart == 0L && minsPart > 0L) {
                                strings.minutesShort
                            } else {
                                ""
                            }

                            SamsungCircularPresetCapsule(
                                title = title,
                                subtitle = subtitle,
                                isSelected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    applyDurationSecondsToPicker(preset.durationSeconds)
                                },
                                testTag = "timer_preset_${preset.id}"
                            )
                        }

                        // Circular "+" capsule to save current wheel duration or manage presets
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            ),
                            onClick = {
                                if (totalSelectedSeconds > 0L && uiState.timerPresets.none { it.durationSeconds == totalSelectedSeconds }) {
                                    val mins = (totalSelectedSeconds / 60L).coerceAtLeast(1L)
                                    onSavePreset("$mins", totalSelectedSeconds)
                                } else {
                                    showEditPresetsDialog = true
                                }
                            },
                            modifier = Modifier
                                .size(72.dp)
                                .testTag("clock_timer_save_preset_btn")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = strings.add,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = strings.add,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // 4. COMPACT SOUND & LABEL OPTIONS + FULL-PILL START BUTTON
            item(key = "timer_sound_and_start_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = TimerShape24,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = when (soundType) {
                                    AlarmSoundType.RECORDING -> Icons.Filled.Mic
                                    AlarmSoundType.FILE -> Icons.Filled.AudioFile
                                    AlarmSoundType.SYSTEM -> Icons.Filled.NotificationsActive
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.soundOptionLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = soundType == AlarmSoundType.RECORDING,
                                onClick = {
                                    recorderHelper.stopPlaying()
                                    isPlayingPreview = false
                                    soundTypeName = AlarmSoundType.RECORDING.name
                                },
                                shape = SegmentedButtonDefaults.itemShape(0, 3),
                                modifier = Modifier.testTag("timer_sound_recording_tab")
                            ) {
                                Text(
                                    text = strings.soundRecording,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            SegmentedButton(
                                selected = soundType == AlarmSoundType.FILE,
                                onClick = {
                                    recorderHelper.stopPlaying()
                                    isPlayingPreview = false
                                    soundTypeName = AlarmSoundType.FILE.name
                                    if (soundUri == null) {
                                        audioFilePicker.launch(arrayOf("audio/*"))
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(1, 3),
                                modifier = Modifier.testTag("timer_sound_file_tab")
                            ) {
                                Text(
                                    text = strings.soundFile,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            SegmentedButton(
                                selected = soundType == AlarmSoundType.SYSTEM,
                                onClick = {
                                    recorderHelper.stopPlaying()
                                    isPlayingPreview = false
                                    soundTypeName = AlarmSoundType.SYSTEM.name
                                },
                                shape = SegmentedButtonDefaults.itemShape(2, 3),
                                modifier = Modifier.testTag("timer_sound_system_tab")
                            ) {
                                Text(
                                    text = strings.soundSystem,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (soundType == AlarmSoundType.RECORDING) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        if (isRecording) {
                                            val savedPath = recorderHelper.stopRecording()
                                            isRecording = false
                                            if (savedPath != null) soundUri = savedPath
                                        } else {
                                            recorderHelper.stopPlaying()
                                            isPlayingPreview = false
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
                                    colors = if (isRecording) {
                                        ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        )
                                    } else {
                                        ButtonDefaults.buttonColors()
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("timer_record_voice_btn")
                                ) {
                                    Icon(
                                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isRecording) {
                                            "${strings.stopRecording} (${recordingSeconds}s)"
                                        } else {
                                            strings.recordCustomSound
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (!isRecording && !soundUri.isNullOrBlank()) {
                                    FilledTonalButton(
                                        onClick = {
                                            if (isPlayingPreview) {
                                                recorderHelper.stopPlaying()
                                                isPlayingPreview = false
                                            } else {
                                                soundUri?.let { path ->
                                                    isPlayingPreview = true
                                                    recorderHelper.startPlaying(path) {
                                                        isPlayingPreview = false
                                                    }
                                                }
                                            }
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("timer_preview_voice_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (isPlayingPreview) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                            contentDescription = strings.playPreview,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isPlayingPreview) strings.stopPreview else strings.playPreview,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            if (!isRecording && !soundUri.isNullOrBlank()) {
                                Text(
                                    text = "✓ ${strings.recordedSoundReady}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else if (soundType == AlarmSoundType.FILE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { audioFilePicker.launch(arrayOf("audio/*")) },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("timer_pick_audio_file_btn")
                                ) {
                                    Icon(
                                        Icons.Filled.AudioFile,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (soundUri != null) strings.selectedAudioFile else strings.pickAudioFile,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!soundUri.isNullOrBlank()) {
                                    FilledTonalIconButton(
                                        onClick = {
                                            if (isPlayingPreview) {
                                                recorderHelper.stopPlaying()
                                                isPlayingPreview = false
                                            } else {
                                                soundUri?.let { path ->
                                                    isPlayingPreview = true
                                                    recorderHelper.startPlaying(path) {
                                                        isPlayingPreview = false
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isPlayingPreview) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                            contentDescription = strings.playPreview
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            label = { Text(strings.clockTimerLabelHint) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clock_timer_label_input"),
                            shape = TimerShape16
                        )
                    }
                }
            }
        }

        // 4. ULTRA-COMPACT ACTIVE / PAUSED TIMER ROWS STACKED DIRECTLY BELOW THE CREATOR
        if (hasActiveTimers) {
            item(key = "active_timers_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HourglassTop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${strings.clockTimerActiveTitle} (${uiState.timers.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (showSetupManually) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.primaryContainer,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showSetupManually = !showSetupManually
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("timer_toggle_setup_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (showSetupManually) Icons.Filled.Stop else Icons.Filled.Add,
                                contentDescription = strings.add,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (showSetupManually) strings.cancel else strings.add,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            items(uiState.timers, key = { "timer_${it.id}" }) { timer ->
                CompactActiveTimerRow(
                    timer = timer,
                    onPause = { onPauseTimer(timer) },
                    onResume = { onResumeTimer(timer) },
                    onAddOneMin = { onAddOneMin(timer) },
                    onReset = { onResetTimer(timer) },
                    onDelete = { onDeleteTimer(timer) },
                    onRename = { newName -> onRenameTimer(timer, newName) }
                )
            }
        }
        }

        // Fixed bottom action bar: circular Reset icon + full-width Start pill button
        if (isSetupVisible) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                hours = 0
                                minutes = 0
                                seconds = 0
                            },
                            enabled = totalSelectedMs > 0L,
                            modifier = Modifier
                                .size(54.dp)
                                .testTag("timer_wheel_reset_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = strings.clockTimerReset,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Button(
                            onClick = {
                                if (totalSelectedMs > 0L) {
                                    if (isRecording) {
                                        val savedPath = recorderHelper.stopRecording()
                                        isRecording = false
                                        if (savedPath != null) soundUri = savedPath
                                    }
                                    recorderHelper.stopPlaying()
                                    isPlayingPreview = false
                                    val effectiveSoundType = if (
                                        (soundType == AlarmSoundType.RECORDING || soundType == AlarmSoundType.FILE) &&
                                        soundUri.isNullOrBlank()
                                    ) {
                                        AlarmSoundType.SYSTEM.name
                                    } else {
                                        soundType.name
                                    }
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onStartTimer(
                                        totalSelectedMs,
                                        label.trim(),
                                        effectiveSoundType,
                                        soundUri
                                    )
                                    label = ""
                                    showSetupManually = false

                                    coroutineScope.launch {
                                        listState.animateScrollToItem(0)
                                    }

                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val hasNotifPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!hasNotifPerm) {
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                }
                            },
                            enabled = totalSelectedMs > 0L,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("clock_timer_start_btn")
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${strings.clockTimerStart}  •  ${ClockMath.formatPresetDuration(totalSelectedSeconds)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditPresetsDialog) {
        EditTimerPresetsDialog(
            presets = uiState.timerPresets,
            onDismiss = { showEditPresetsDialog = false },
            onSaveBulkMinutes = { minutesList ->
                onReplaceQuickPresets(minutesList)
                showEditPresetsDialog = false
            },
            onEditSingle = { preset ->
                editingSinglePreset = preset
            },
            onDeletePreset = onDeletePreset
        )
    }

    editingSinglePreset?.let { targetPreset ->
        EditSinglePresetDialog(
            preset = targetPreset,
            onDismiss = { editingSinglePreset = null },
            onSave = { newMinutes ->
                onUpdatePreset(targetPreset, "$newMinutes", newMinutes * 60L)
                editingSinglePreset = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditTimerPresetsDialog(
    presets: List<TimerPresetEntity>,
    onDismiss: () -> Unit,
    onSaveBulkMinutes: (List<Int>) -> Unit,
    onEditSingle: (TimerPresetEntity) -> Unit,
    onDeletePreset: (TimerPresetEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    val initialCsv = remember(presets) {
        presets.map { (it.durationSeconds / 60L).coerceAtLeast(1L) }.joinToString(", ")
    }
    var csvInput by remember(initialCsv) { mutableStateOf(initialCsv) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.editPresets,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.presetsLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = csvInput,
                    onValueChange = { csvInput = it },
                    placeholder = { Text(strings.presetsHint) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timer_presets_csv_input")
                )

                if (presets.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            val mins = (preset.durationSeconds / 60L).coerceAtLeast(1L)
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                onClick = { onEditSingle(preset) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "$mins ${strings.minutesShort}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = strings.edit,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = strings.delete,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier
                                            .size(15.dp)
                                            .clickable { onDeletePreset(preset) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = csvInput
                        .split(",", "،", " ")
                        .mapNotNull { it.trim().toIntOrNull() }
                        .filter { it in 1..1440 }
                    if (parsed.isNotEmpty()) {
                        onSaveBulkMinutes(parsed)
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("timer_presets_save_btn")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
private fun EditSinglePresetDialog(
    preset: TimerPresetEntity,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    val strings = LocalAppStrings.current
    var minutesText by remember(preset) {
        mutableStateOf("${(preset.durationSeconds / 60L).coerceAtLeast(1L)}")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.editPresets,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            OutlinedTextField(
                value = minutesText,
                onValueChange = { minutesText = it.filter { ch -> ch.isDigit() } },
                label = { Text(strings.clockTimerMinutes) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val mins = minutesText.toIntOrNull()?.coerceIn(1, 1440)
                    if (mins != null) {
                        onSave(mins)
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
