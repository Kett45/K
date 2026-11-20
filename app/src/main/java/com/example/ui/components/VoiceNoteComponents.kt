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
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import com.example.ui.theme.FredokaFontFamily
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
 * Telegram-style Mic button sitting inside the bottom bar:
 * - Hold = record
 * - Release = stop & save to today
 * - Slide up while holding = lock hands-free recording
 * - Slide sideways while holding = cancel & discard
 * - Very short tap (<350ms) = friendly hint only, nothing saved
 */
@Composable
fun TelegramMicButton(
    recordingState: VoiceRecordingState,
    onShowHint: (String) -> Unit,
    onDragProgress: (dragX: Float, dragY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val lockThresholdPx = with(density) { 68.dp.toPx() }
    val cancelThresholdPx = with(density) { 86.dp.toPx() }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            onShowHint(strings.micPermissionNeeded)
        } else {
            onShowHint(strings.voiceHoldToRecordHint)
        }
    }

    val pulse = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by pulse.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "pulse_scale"
    )

    val isActive = recordingState.isRecording
    val bgColor = if (isActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .size(54.dp)
            .scale(if (isActive) pulseScale else 1f)
            .clip(CircleShape)
            .background(bgColor)
            .pointerInput(strings, recordingState.isLocked) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downTime = System.currentTimeMillis()

                    // If already locked recording, tapping mic stops and saves!
                    if (VoiceRecordingService.state.value.isLocked) {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.all { !it.pressed }) break
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        VoiceRecordingService.stopAndSave(context)
                        onShowHint(strings.voiceSavedMessage)
                        return@awaitEachGesture
                    }

                    val hasMic = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasMic) {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.all { !it.pressed }) break
                        }
                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        return@awaitEachGesture
                    }

                    var started = false
                    var locked = false
                    var cancelled = false
                    var totalDx = 0f
                    var totalDy = 0f

                    // Start recording immediately on touch-down (if released < 350ms, cancel & show hint)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    VoiceRecordingService.start(context, DateKey.today().toIsoString())
                    started = true

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            break
                        }
                        val delta = change.position - change.previousPosition
                        totalDx += delta.x
                        totalDy += delta.y
                        onDragProgress(totalDx, totalDy)

                        if (!locked && !cancelled && totalDy < -lockThresholdPx) {
                            locked = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            VoiceRecordingService.lock(context)
                            onDragProgress(0f, 0f)
                            break
                        }

                        if (!locked && !cancelled && abs(totalDx) > cancelThresholdPx) {
                            cancelled = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            VoiceRecordingService.cancel(context)
                            onDragProgress(0f, 0f)
                            onShowHint(strings.voiceCancelledMessage)
                            break
                        }
                    }

                    onDragProgress(0f, 0f)

                    if (started && !locked && !cancelled) {
                        val heldMs = System.currentTimeMillis() - downTime
                        if (heldMs < 380L) {
                            VoiceRecordingService.cancel(context)
                            onShowHint(strings.voiceHoldToRecordHint)
                        } else {
                            VoiceRecordingService.stopAndSave(context)
                            onShowHint(strings.voiceSavedMessage)
                        }
                    }
                }
            }
            .testTag("telegram_mic_button"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (recordingState.isLocked) Icons.Filled.Check else Icons.Filled.Mic,
            contentDescription = strings.voiceHoldToRecordHint,
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
    }
}

/**
 * Floating recording bar displayed above the bottom navigation while recording (held or locked).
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
    AnimatedVisibility(
        visible = recordingState.isRecording,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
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
                            fontFamily = FredokaFontFamily,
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
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }

                    if (recordingState.isLocked) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledIconButton(
                                onClick = onCancel,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("voice_locked_cancel_btn")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = strings.voiceCancelRecording)
                            }
                            FilledIconButton(
                                onClick = onStopAndSave,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("voice_locked_save_btn")
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = strings.voiceStopAndSave)
                            }
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = strings.voiceSlideUpToLock,
                            tint = if (dragY < -30f) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Gesture hints when holding (not yet locked)
                if (!recordingState.isLocked) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "← ${strings.voiceSlideToCancel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (abs(dragX) > 30f) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "↑ ${strings.voiceSlideUpToLock}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (dragY < -25f) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = strings.voiceLockedRecording,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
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
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("day_voice_notes_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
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
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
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
                                    fontFamily = FredokaFontFamily,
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

    // Rename Dialog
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

    // Delete Confirmation Dialog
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
