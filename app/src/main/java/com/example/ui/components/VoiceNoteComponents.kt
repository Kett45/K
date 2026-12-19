package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.VoiceNoteEntity
import com.example.localization.LocalAppStrings
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateKey
import com.example.voice.VoiceRecordingService
import com.example.voice.VoiceRecordingState
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import kotlin.math.abs

fun formatDurationMs(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

/**
 * Rock-solid Hold-to-Record Mic button sitting in the bottom bar:
 * - Press & Hold = immediately starts recording (zero layout shift!)
 * - Lift finger = immediately stops & saves to today's voice notes!
 * - Slide sideways (>96dp) while holding = cancels & discards cleanly
 * - Brief tap (<250ms) = friendly hold-and-release hint only, nothing saved
 * - Stable pointerInput(Unit) + try/finally guarantees recording NEVER gets stuck!
 */
@Composable
fun TelegramMicButton(
    recordingState: VoiceRecordingState,
    onShowHint: (String) -> Unit,
    onDragProgress: (dragX: Float, dragY: Float) -> Unit,
    interactive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val currentStrings by rememberUpdatedState(strings)
    val currentOnShowHint by rememberUpdatedState(onShowHint)
    val currentOnDragProgress by rememberUpdatedState(onDragProgress)
    val currentInteractive by rememberUpdatedState(interactive)
    val cancelThresholdPx = with(density) { 96.dp.toPx() }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            currentOnShowHint(currentStrings.micPermissionNeeded)
        } else {
            currentOnShowHint(currentStrings.voiceHoldReleaseHint)
        }
    }

    val isActive = recordingState.isRecording
    val pulseScale = if (isActive) {
        val pulse = rememberInfiniteTransition(label = "mic_pulse")
        pulse.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(tween(480), RepeatMode.Reverse),
            label = "pulse_scale"
        ).value
    } else {
        1.0f
    }
    val bgColor = if (isActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .height(56.dp)
            .testTag("telegram_mic_button")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (!currentInteractive) return@awaitEachGesture
                    down.consume()
                    val downTime = System.currentTimeMillis()

                    val hasMic = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasMic) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.all { !it.pressed }) break
                        }
                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        return@awaitEachGesture
                    }

                    // If an earlier recording somehow remained active, stop it cleanly first
                    if (VoiceRecordingService.state.value.isRecording) {
                        VoiceRecordingService.stopAndSave(context)
                        currentOnShowHint(currentStrings.voiceSavedMessage)
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.all { !it.pressed }) break
                        }
                        return@awaitEachGesture
                    }

                    var cancelled = false
                    var finishedCleanly = false
                    var totalDx = 0f
                    var totalDy = 0f

                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    VoiceRecordingService.start(context, DateKey.today().toIsoString())

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                break
                            }
                            change.consume()
                            val delta = change.position - change.previousPosition
                            totalDx += delta.x
                            totalDy += delta.y
                            currentOnDragProgress(totalDx, totalDy)

                            if (!cancelled && abs(totalDx) > cancelThresholdPx) {
                                cancelled = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                VoiceRecordingService.cancel(context)
                                currentOnDragProgress(0f, 0f)
                                currentOnShowHint(currentStrings.voiceCancelledMessage)
                                finishedCleanly = true
                                break
                            }
                        }

                        if (!cancelled) {
                            val heldMs = System.currentTimeMillis() - downTime
                            if (heldMs < 250L) {
                                VoiceRecordingService.cancel(context)
                                currentOnShowHint(currentStrings.voiceHoldReleaseHint)
                            } else {
                                VoiceRecordingService.stopAndSave(context)
                                currentOnShowHint(currentStrings.voiceSavedMessage)
                            }
                            finishedCleanly = true
                        }
                    } finally {
                        currentOnDragProgress(0f, 0f)
                        // Guarantee recording stops cleanly even if pointer gesture gets interrupted by OS
                        if (!finishedCleanly && VoiceRecordingService.state.value.isRecording) {
                            val heldMs = System.currentTimeMillis() - downTime
                            if (heldMs >= 450L && !cancelled) {
                                VoiceRecordingService.stopAndSave(context)
                                currentOnShowHint(currentStrings.voiceSavedMessage)
                            } else {
                                VoiceRecordingService.cancel(context)
                            }
                        }
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(32.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isActive) {
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(32.dp)
                        .scale(pulseScale)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.25f))
                )
            }
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(30.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = strings.voiceHoldReleaseHint,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = strings.soundRecording,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = bgColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Floating recording bar displayed as an OVERLAY above the bottom navigation
 * (never changes bottomBar height, preventing touch interruption!).
 */
@Composable
fun VoiceRecordingOverlayBar(
    recordingState: VoiceRecordingState,
    dragX: Float,
    dragY: Float,
    onStopAndSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current

    AnimatedVisibility(
        visible = recordingState.isRecording,
        enter = slideInVertically(tween(90)) { it / 2 } + fadeIn(tween(90)),
        exit = slideOutVertically(tween(75)) { it / 2 } + fadeOut(tween(75)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("voice_recording_overlay")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatDurationMs(recordingState.elapsedMs),
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    // Live Waveform Bars
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                            .height(26.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.5.dp, Alignment.CenterHorizontally)
                    ) {
                        val bars = recordingState.amplitudes.takeLast(22)
                        bars.forEach { amp ->
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height((6f + amp * 20f).dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(adatyColors.emeraldAccent)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledIconButton(
                            onClick = onCancel,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("voice_locked_cancel_btn")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = strings.voiceCancelRecording, modifier = Modifier.size(16.dp))
                        }
                        FilledIconButton(
                            onClick = onStopAndSave,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = adatyColors.emeraldAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("voice_locked_save_btn")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = strings.voiceStopAndSave, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.voiceRecordingReleaseNow,
                        style = MaterialTheme.typography.labelSmall,
                        color = adatyColors.emeraldAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "← ${strings.voiceSlideToCancel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (abs(dragX) > 35f) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Per-day Voice Recordings section displayed inside DayScreen (play, rename, delete).
 */
@Composable
fun DayVoiceNotesSection(
    voiceNotes: List<VoiceNoteEntity>,
    onRename: (VoiceNoteEntity, String) -> Unit,
    onDelete: (VoiceNoteEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    if (voiceNotes.isEmpty()) return

    val strings = LocalAppStrings.current
    var playingId by remember { mutableStateOf<Long?>(null) }
    var playbackProgress by remember { mutableFloatStateOf(0f) }
    var playbackPosMs by remember { mutableLongStateOf(0L) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    var renamingNote by remember { mutableStateOf<VoiceNoteEntity?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deletingNote by remember { mutableStateOf<VoiceNoteEntity?>(null) }

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        playingId = null
        playbackProgress = 0f
        playbackPosMs = 0L
    }

    DisposableEffect(Unit) {
        onDispose { stopPlayback() }
    }

    LaunchedEffect(playingId) {
        while (playingId != null) {
            val mp = mediaPlayer
            if (mp != null && mp.isPlaying) {
                val dur = mp.duration.coerceAtLeast(1)
                playbackPosMs = mp.currentPosition.toLong()
                playbackProgress = (mp.currentPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            }
            delay(150L)
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("day_voice_notes_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${strings.voiceRecordingsTitle} (${voiceNotes.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            voiceNotes.forEach { note ->
                val isPlayingThis = playingId == note.id
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledIconButton(
                                onClick = {
                                    if (isPlayingThis) {
                                        stopPlayback()
                                    } else {
                                        stopPlayback()
                                        val file = File(note.filePath)
                                        if (file.exists()) {
                                            runCatching {
                                                val mp = MediaPlayer().apply {
                                                    setDataSource(file.absolutePath)
                                                    prepare()
                                                    setOnCompletionListener { stopPlayback() }
                                                    start()
                                                }
                                                mediaPlayer = mp
                                                playingId = note.id
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("voice_play_btn_${note.id}")
                            ) {
                                Icon(
                                    imageVector = if (isPlayingThis) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlayingThis) strings.stopPreview else strings.playPreview
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isPlayingThis) {
                                        "${formatDurationMs(playbackPosMs)} / ${formatDurationMs(note.durationMs)}"
                                    } else {
                                        formatDurationMs(note.durationMs)
                                    },
                                    fontFamily = DisplayFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = {
                                    renameDraft = note.title
                                    renamingNote = note
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = strings.edit,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = { deletingNote = note },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = strings.delete,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (isPlayingThis) {
                            LinearProgressIndicator(
                                progress = { playbackProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }
                    }
                }
            }
        }
    }

    renamingNote?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingNote = null },
            title = { Text(strings.voiceRenameTitle) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameDraft.isNotBlank()) onRename(target, renameDraft.trim())
                        renamingNote = null
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { renamingNote = null }) { Text(strings.cancel) }
            }
        )
    }

    deletingNote?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingNote = null },
            title = { Text(strings.voiceDeleteConfirmTitle) },
            text = { Text("${target.title}\n${strings.voiceDeleteConfirmBody}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (playingId == target.id) stopPlayback()
                        onDelete(target)
                        deletingNote = null
                    }
                ) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingNote = null }) { Text(strings.cancel) }
            }
        )
    }
}
