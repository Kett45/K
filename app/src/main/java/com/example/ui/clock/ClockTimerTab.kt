package com.example.ui.clock

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
        runCatching { AlarmSoundType.valueOf(soundTypeName) }.getOrDefault(AlarmSoundType.SYSTEM)
    }
    var soundUri by rememberSaveable { mutableStateOf<String?>(null) }

    var showEditPresetsDialog by remember { mutableStateOf(false) }
    var editingSinglePreset by remember { mutableStateOf<TimerPresetEntity?>(null) }

    // While there is at least one active/paused timer, hide the setup box by default so the active timer
    // sits prominently at the very top of the screen, with a button to open setup if the user wants to add another timer!
    val hasActiveTimers = uiState.timers.isNotEmpty()
    var showSetupWhenTimersActive by rememberSaveable { mutableStateOf(false) }
    val isSetupVisible = !hasActiveTimers || showSetupWhenTimersActive

    LaunchedEffect(hasActiveTimers) {
        if (!hasActiveTimers) {
            showSetupWhenTimersActive = false
        }
    }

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
            val copied = MediaStorageHelper.copyUriToInternalFile(
                context = context,
                sourceUri = uri,
                subDir = "alarm_audio",
                prefix = "timer_audio",
                defaultExtension = "m4a"
            )
            if (copied != null) {
                soundTypeName = AlarmSoundType.FILE.name
                soundUri = copied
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

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("clock_timer_list"),
        contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. ACTIVE / PAUSED TIMERS AT THE VERY TOP OF THE SCREEN!
        if (hasActiveTimers) {
            item(key = "active_timers_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HourglassTop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.clockTimerActiveTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Toggle button to add another timer or hide the setup box
                    FilledTonalButton(
                        onClick = { showSetupWhenTimersActive = !showSetupWhenTimersActive },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("timer_toggle_add_another_btn")
                    ) {
                        Icon(
                            imageVector = if (showSetupWhenTimersActive) Icons.Filled.Close else Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (showSetupWhenTimersActive) strings.close else "${strings.add} ${strings.clockTabTimer}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            items(uiState.timers, key = { "timer_${it.id}" }) { timer ->
                ActiveTimerCard(
                    timer = timer,
                    onPause = { onPauseTimer(timer) },
                    onResume = { onResumeTimer(timer) },
                    onAddOneMin = { onAddOneMin(timer) },
                    onReset = { onResetTimer(timer) },
                    onDelete = { onDeleteTimer(timer) }
                )
            }
        }

        // 2. TOP QUICK EDITABLE NUMBERS BAR + MAIN TIMER SETUP (Auto-hidden while timer is running unless user taps "+ إضافة مؤقت")
        if (isSetupVisible) {
            item(key = "quick_presets_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 0.5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.clockTimerPresetsTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                onClick = { showEditPresetsDialog = true },
                                modifier = Modifier.testTag("timer_edit_presets_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            uiState.timerPresets.forEach { preset ->
                                val isSelected = totalSelectedSeconds == preset.durationSeconds
                                val minsPart = preset.durationSeconds / 60L
                                val secsPart = preset.durationSeconds % 60L
                                val numberTitle = if (secsPart == 0L && minsPart > 0L) {
                                    "$minsPart"
                                } else {
                                    preset.label
                                }
                                val unitSubtitle = if (secsPart == 0L && minsPart > 0L) {
                                    strings.clockTimerMinutes
                                } else {
                                    ClockMath.formatPresetDuration(preset.durationSeconds)
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            applyDurationSecondsToPicker(preset.durationSeconds)
                                        }
                                        .testTag("timer_preset_${preset.id}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = numberTitle,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        Text(
                                            text = unitSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }

                            // Quick "+" chip to add current picker time or new number preset
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                onClick = {
                                    if (totalSelectedSeconds > 0L && uiState.timerPresets.none { it.durationSeconds == totalSelectedSeconds }) {
                                        val mins = (totalSelectedSeconds / 60L).coerceAtLeast(1L)
                                        onSavePreset("$mins", totalSelectedSeconds)
                                    } else {
                                        showEditPresetsDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("clock_timer_save_preset_btn")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = strings.add,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = strings.add,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // MAIN TIMER COUNTER + CUSTOM VOICE RECORDING / SOUND + START BUTTON
            item(key = "main_timer_setup_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // H : M : S big counter
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DurationUnitStepper(
                                value = hours,
                                unitLabel = strings.clockTimerHours,
                                range = 0..23,
                                onValueChange = { hours = it },
                                tagPrefix = "timer_hours"
                            )
                            Text(
                                text = ":",
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            DurationUnitStepper(
                                value = minutes,
                                unitLabel = strings.clockTimerMinutes,
                                range = 0..59,
                                onValueChange = { minutes = it },
                                tagPrefix = "timer_minutes"
                            )
                            Text(
                                text = ":",
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            DurationUnitStepper(
                                value = seconds,
                                unitLabel = strings.clockTimerSeconds,
                                range = 0..59,
                                onValueChange = { seconds = it },
                                tagPrefix = "timer_seconds"
                            )
                        }

                        // Fast +1m / +5m / +10m / Reset chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(1, 5, 10).forEach { addMins ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                    onClick = {
                                        applyDurationSecondsToPicker(totalSelectedSeconds + addMins * 60L)
                                    }
                                ) {
                                    Text(
                                        text = "+$addMins ${strings.minutesShort}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                onClick = {
                                    hours = 0
                                    minutes = 0
                                    seconds = 0
                                }
                            ) {
                                Text(
                                    text = strings.clockTimerReset,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Custom Sound & Direct Voice Recording Box
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                                    if (savedPath != null) {
                                                        soundUri = savedPath
                                                    }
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
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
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
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.testTag("timer_preview_voice_btn")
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
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("timer_pick_audio_file_btn")
                                        ) {
                                            Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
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
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (isPlayingPreview) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                    contentDescription = strings.playPreview
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Optional Label Input
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            label = { Text(strings.clockTimerLabelHint) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clock_timer_label_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        // Big Primary START Button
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
                                    showSetupWhenTimersActive = false
                                    onStartTimer(
                                        totalSelectedMs,
                                        label.trim(),
                                        effectiveSoundType,
                                        soundUri
                                    )
                                    label = ""

                                    // Scroll immediately to the very top so the user sees the running timer!
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(0)
                                    }

                                    // Request notification permission on Android 13+ if not yet granted so the live countdown appears in the status bar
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("clock_timer_start_btn"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${strings.clockTimerStart} (${ClockMath.formatPresetDuration(totalSelectedSeconds)})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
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

@Composable
private fun DurationUnitStepper(
    value: Int,
    unitLabel: String,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    tagPrefix: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FilledTonalIconButton(
            onClick = {
                val next = if (value >= range.last) range.first else value + 1
                onValueChange(next)
            },
            modifier = Modifier
                .size(40.dp)
                .testTag("${tagPrefix}_inc")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "+", modifier = Modifier.size(18.dp))
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .width(74.dp)
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "%02d".format(value),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 30.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = unitLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        FilledTonalIconButton(
            onClick = {
                val prev = if (value <= range.first) range.last else value - 1
                onValueChange(prev)
            },
            modifier = Modifier
                .size(40.dp)
                .testTag("${tagPrefix}_dec")
        ) {
            Icon(Icons.Filled.Remove, contentDescription = "-", modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ActiveTimerCard(
    timer: TimerEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onAddOneMin: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isRunning = timer.isRunning

    // Isolated per-card ticker: only recomposes THIS card once every 500ms while running!
    var nowMillis by remember(timer.id, timer.isRunning, timer.endAtEpochMs) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(timer.id, isRunning, timer.endAtEpochMs) {
        while (isRunning) {
            nowMillis = System.currentTimeMillis()
            delay(500L)
        }
    }

    val remainingMs = timer.effectiveRemainingMs(nowMillis)
    val isFinished = remainingMs == 0L
    val progress = if (timer.totalDurationMs > 0L) {
        (remainingMs.toFloat() / timer.totalDurationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val soundType = timer.soundTypeEnum()
    val soundBadgeText = when (soundType) {
        AlarmSoundType.RECORDING -> strings.soundRecording
        AlarmSoundType.FILE -> strings.soundFile
        AlarmSoundType.SYSTEM -> strings.soundSystem
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_timer_card_${timer.id}"),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.5.dp,
            color = when {
                isFinished -> MaterialTheme.colorScheme.error
                isRunning -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isFinished -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                isRunning -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                else -> MaterialTheme.colorScheme.surfaceContainer
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Live status dot
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isFinished -> MaterialTheme.colorScheme.error
                                    isRunning -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outline
                                }
                            )
                    )
                    Text(
                        text = timer.label.ifBlank { strings.clockTabTimer },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = when (soundType) {
                                    AlarmSoundType.RECORDING -> Icons.Filled.Mic
                                    AlarmSoundType.FILE -> Icons.Filled.AudioFile
                                    AlarmSoundType.SYSTEM -> Icons.Filled.NotificationsActive
                                },
                                contentDescription = null,
                                modifier = Modifier.size(11.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = soundBadgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                if (isRunning && !isFinished && timer.endAtEpochMs != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${strings.clockTimerEndsAt} ${ClockMath.formatEpochTime24h(timer.endAtEpochMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else if (isFinished) {
                    Text(
                        text = strings.clockTimerFinishedTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Big Prominent Countdown Readout
            Text(
                text = ClockMath.formatTimerMs(remainingMs),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 44.sp
                ),
                color = if (isFinished) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isRunning && !isFinished) {
                    FilledTonalButton(
                        onClick = onPause,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Pause, contentDescription = strings.clockTimerPause, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.clockTimerPause, fontWeight = FontWeight.Bold)
                    }
                } else if (!isFinished) {
                    Button(
                        onClick = onResume,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = strings.clockTimerResume, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.clockTimerResume, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onAddOneMin,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(strings.clockTimerPlusOneMin, fontWeight = FontWeight.Bold)
                }

                FilledTonalIconButton(onClick = onReset) {
                    Icon(Icons.Filled.Refresh, contentDescription = strings.clockTimerReset)
                }

                FilledTonalIconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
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
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                onClick = { onEditSingle(preset) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                                            .size(14.dp)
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
