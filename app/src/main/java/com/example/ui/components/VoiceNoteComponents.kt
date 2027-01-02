package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.VoiceNoteEntity
import com.example.localization.LocalAppStrings
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateKey
import com.example.util.MediaShareHelper
import com.example.voice.VoiceRecordingService
import com.example.voice.VoiceRecordingState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs

private val VoiceShape20 = RoundedCornerShape(20.dp)
private val VoiceShape16 = RoundedCornerShape(16.dp)
private val VoiceShape15 = RoundedCornerShape(15.dp)
private val VoiceShape14 = RoundedCornerShape(14.dp)
private val VoiceShapePill = RoundedCornerShape(999.dp)

fun formatDurationMs(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    if (mins < 100L) {
        val m = mins.toInt()
        val s = secs.toInt()
        val chars = CharArray(5)
        chars[0] = ('0' + (m / 10))
        chars[1] = ('0' + (m % 10))
        chars[2] = ':'
        chars[3] = ('0' + (s / 10))
        chars[4] = ('0' + (s % 10))
        return String(chars)
    }
    val s = secs.toInt()
    val sb = StringBuilder(8)
    sb.append(mins).append(':')
    sb.append(('0' + (s / 10))).append(('0' + (s % 10)))
    return sb.toString()
}

private enum class MicGestureMode {
    IDLE,
    CAMERA,
    LOCK,
    RECORDING
}

/**
 * WhatsApp-style Hold-to-Record Mic button sitting at the far right of the bottom bar:
 * - On touch down (0px): does NOT start recording immediately
 * - Slide LEFT (>12dp): instantly morphs icon to Camera (zero recording!) and opens Quick 1:1 Camera
 *   at ~52dp or on finger release while in Camera mode
 * - Slide UP or RIGHT (>16dp): instantly morphs icon to Lock (emerald) and atomically starts locked
 *   recording at ~44dp UP or ~36dp RIGHT
 * - Hold stationary inside center (<12dp): starts normal hold-to-record after a brief stationary pause
 */
@Composable
fun TelegramMicButton(
    recordingState: VoiceRecordingState,
    onShowHint: (String) -> Unit,
    onDragProgress: (dragX: Float, dragY: Float) -> Unit,
    onOpenQuickCamera: () -> Unit,
    interactive: Boolean = true,
    centeredProminent: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val currentStrings by rememberUpdatedState(strings)
    val currentOnShowHint by rememberUpdatedState(onShowHint)
    val currentOnDragProgress by rememberUpdatedState(onDragProgress)
    val currentOnOpenQuickCamera by rememberUpdatedState(onOpenQuickCamera)
    val currentInteractive by rememberUpdatedState(interactive)

    val intentDeadzonePx = with(density) { 12.dp.toPx() }
    val lockUpIntentPx = with(density) { 16.dp.toPx() }
    val lockRightIntentPx = with(density) { 16.dp.toPx() }
    val lockUpTriggerPx = with(density) { 44.dp.toPx() }
    val lockRightTriggerPx = with(density) { 36.dp.toPx() }
    val cameraTriggerPx = with(density) { 52.dp.toPx() }
    val maxFollowX = with(density) { 26.dp.toPx() }
    val maxFollowY = with(density) { 20.dp.toPx() }

    var gestureMode by remember { mutableStateOf(MicGestureMode.IDLE) }
    var rawDragOffsetX by remember { mutableFloatStateOf(0f) }
    var rawDragOffsetY by remember { mutableFloatStateOf(0f) }

    val animatedOffsetX by animateFloatAsState(
        targetValue = rawDragOffsetX,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f),
        label = "mic_follow_x"
    )
    val animatedOffsetY by animateFloatAsState(
        targetValue = rawDragOffsetY,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f),
        label = "mic_follow_y"
    )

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
    val isLocked = recordingState.isLocked
    val displayMode = when {
        gestureMode == MicGestureMode.CAMERA -> MicGestureMode.CAMERA
        gestureMode == MicGestureMode.LOCK -> MicGestureMode.LOCK
        isLocked -> MicGestureMode.LOCK
        isActive -> MicGestureMode.RECORDING
        else -> MicGestureMode.IDLE
    }

    val pulseScale = if (isActive && displayMode != MicGestureMode.CAMERA) {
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

    val targetBgColor = when (displayMode) {
        MicGestureMode.CAMERA -> MaterialTheme.colorScheme.secondary
        MicGestureMode.LOCK -> adatyColors.emeraldAccent
        MicGestureMode.RECORDING -> MaterialTheme.colorScheme.error
        MicGestureMode.IDLE -> MaterialTheme.colorScheme.primary
    }
    val bgColor by animateColorAsState(
        targetValue = targetBgColor,
        animationSpec = tween(120),
        label = "mic_mode_color"
    )

    fun classifyMode(dx: Float, dy: Float, defaultMode: MicGestureMode): MicGestureMode = when {
        dx < -intentDeadzonePx && abs(dx) >= abs(dy) * 0.7f -> MicGestureMode.CAMERA
        dy < -lockUpIntentPx || dx > lockRightIntentPx -> MicGestureMode.LOCK
        else -> defaultMode
    }

    fun resetVisuals() {
        gestureMode = MicGestureMode.IDLE
        rawDragOffsetX = 0f
        rawDragOffsetY = 0f
        currentOnDragProgress(0f, 0f)
    }

    Column(
        modifier = modifier
            .height(if (centeredProminent) 74.dp else 56.dp)
            .testTag("telegram_mic_button")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (!currentInteractive) return@awaitEachGesture
                    down.consume()
                    val downTime = System.currentTimeMillis()

                    // If recording is already active (e.g. locked hands-free), tapping Mic saves & finishes cleanly
                    if (VoiceRecordingService.state.value.isRecording) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.all { !it.pressed }) break
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        VoiceRecordingService.stopAndSave(context)
                        currentOnShowHint(currentStrings.voiceSavedMessage)
                        return@awaitEachGesture
                    }

                    val hasMic = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasMic) {
                        var totalDx = 0f
                        var totalDy = 0f
                        var triggeredCamera = false
                        var lastMode = MicGestureMode.IDLE
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val ch = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                if (ch == null || !ch.pressed) break
                                ch.consume()
                                val delta = ch.position - ch.previousPosition
                                totalDx += delta.x
                                totalDy += delta.y
                                val nextMode = classifyMode(totalDx, totalDy, MicGestureMode.IDLE)
                                if (nextMode == MicGestureMode.CAMERA) {
                                    if (lastMode != MicGestureMode.CAMERA) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    lastMode = MicGestureMode.CAMERA
                                    gestureMode = MicGestureMode.CAMERA
                                    rawDragOffsetX = (totalDx * 0.48f).coerceIn(-maxFollowX, 0f)
                                    rawDragOffsetY = 0f
                                    if (totalDx <= -cameraTriggerPx) {
                                        triggeredCamera = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        currentOnOpenQuickCamera()
                                        break
                                    }
                                } else {
                                    lastMode = MicGestureMode.IDLE
                                    gestureMode = MicGestureMode.IDLE
                                    rawDragOffsetX = (totalDx * 0.25f).coerceIn(-maxFollowX * 0.3f, maxFollowX * 0.3f)
                                    rawDragOffsetY = 0f
                                }
                            }
                            if (!triggeredCamera) {
                                if (lastMode == MicGestureMode.CAMERA) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnOpenQuickCamera()
                                } else {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        } finally {
                            resetVisuals()
                        }
                        return@awaitEachGesture
                    }

                    var cancelled = false
                    var locked = false
                    var finishedCleanly = false
                    var recordingStarted = false
                    var totalDx = 0f
                    var totalDy = 0f
                    var activeMode = MicGestureMode.IDLE

                    fun updateThumbFollow(mode: MicGestureMode, dx: Float, dy: Float) {
                        when (mode) {
                            MicGestureMode.CAMERA -> {
                                rawDragOffsetX = (dx * 0.48f).coerceIn(-maxFollowX, 0f)
                                rawDragOffsetY = 0f
                            }
                            MicGestureMode.LOCK -> {
                                rawDragOffsetX = (dx * 0.42f).coerceIn(0f, maxFollowX * 0.7f)
                                rawDragOffsetY = (dy * 0.45f).coerceIn(-maxFollowY, 0f)
                            }
                            else -> {
                                rawDragOffsetX = (dx * 0.25f).coerceIn(-maxFollowX * 0.25f, maxFollowX * 0.25f)
                                rawDragOffsetY = (dy * 0.25f).coerceIn(-maxFollowY * 0.25f, maxFollowY * 0.25f)
                            }
                        }
                    }

                    try {
                        // Phase 1: Pure distance-first window — MediaRecorder is NOT started on touch down.
                        // Moving past ~12dp left or ~16dp up/right immediately locks into intent mode
                        // so sliding left for camera NEVER triggers recording.
                        val preStartResult = withTimeoutOrNull(260L) {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) {
                                    return@withTimeoutOrNull "released"
                                }
                                change.consume()
                                val delta = change.position - change.previousPosition
                                totalDx += delta.x
                                totalDy += delta.y
                                val nextMode = classifyMode(totalDx, totalDy, MicGestureMode.IDLE)
                                if (nextMode != MicGestureMode.IDLE) {
                                    activeMode = nextMode
                                    gestureMode = nextMode
                                    updateThumbFollow(nextMode, totalDx, totalDy)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    return@withTimeoutOrNull "intent"
                                }
                                updateThumbFollow(MicGestureMode.IDLE, totalDx, totalDy)
                            }
                        }

                        if (preStartResult == "released") {
                            currentOnShowHint(currentStrings.voiceHoldReleaseHint)
                            return@awaitEachGesture
                        }

                        // Phase 2: User moved decisively before hold threshold — stay in intent loop (no recording yet!)
                        if (preStartResult == "intent") {
                            // Check if threshold was already crossed inside the first pointer jump
                            if (activeMode == MicGestureMode.CAMERA && totalDx <= -cameraTriggerPx) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnOpenQuickCamera()
                                return@awaitEachGesture
                            }
                            if (activeMode == MicGestureMode.LOCK && (totalDy <= -lockUpTriggerPx || totalDx >= lockRightTriggerPx)) {
                                locked = true
                                finishedCleanly = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                VoiceRecordingService.start(context, DateKey.today().toIsoString(), startLocked = true)
                                return@awaitEachGesture
                            }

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
                                val nextMode = classifyMode(totalDx, totalDy, MicGestureMode.IDLE)
                                if (nextMode != activeMode) {
                                    activeMode = nextMode
                                    gestureMode = nextMode
                                    if (nextMode != MicGestureMode.IDLE) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                                updateThumbFollow(activeMode, totalDx, totalDy)

                                if (activeMode == MicGestureMode.CAMERA && totalDx <= -cameraTriggerPx) {
                                    cancelled = true
                                    finishedCleanly = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnOpenQuickCamera()
                                    return@awaitEachGesture
                                }

                                if (activeMode == MicGestureMode.LOCK && (totalDy <= -lockUpTriggerPx || totalDx >= lockRightTriggerPx)) {
                                    locked = true
                                    finishedCleanly = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    VoiceRecordingService.start(context, DateKey.today().toIsoString(), startLocked = true)
                                    return@awaitEachGesture
                                }
                            }

                            // Finger lifted before crossing full trigger distance
                            when (activeMode) {
                                MicGestureMode.CAMERA -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnOpenQuickCamera()
                                }
                                MicGestureMode.LOCK -> {
                                    currentOnShowHint(currentStrings.voiceSlideToLock)
                                }
                                else -> {
                                    currentOnShowHint(currentStrings.voiceHoldReleaseHint)
                                }
                            }
                            return@awaitEachGesture
                        }

                        // Phase 3: Finger remained stationary inside <12dp deadzone for 260ms -> normal hold-to-record
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        recordingStarted = true
                        activeMode = MicGestureMode.RECORDING
                        gestureMode = MicGestureMode.RECORDING
                        VoiceRecordingService.start(context, DateKey.today().toIsoString(), startLocked = false)
                        currentOnDragProgress(totalDx, totalDy)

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

                            val nextMode = classifyMode(totalDx, totalDy, MicGestureMode.RECORDING)
                            if (nextMode != activeMode) {
                                activeMode = nextMode
                                gestureMode = nextMode
                                if (nextMode == MicGestureMode.CAMERA || nextMode == MicGestureMode.LOCK) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            updateThumbFollow(activeMode, totalDx, totalDy)

                            // Drag UP or RIGHT -> lock recording hands-free (WhatsApp style)
                            if (!locked && (totalDy <= -lockUpTriggerPx || totalDx >= lockRightTriggerPx)) {
                                locked = true
                                finishedCleanly = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                VoiceRecordingService.lock(context)
                                break
                            }

                            // Drag LEFT -> discard temp recording & open Quick 1:1 Camera directly
                            if (!cancelled && totalDx <= -cameraTriggerPx) {
                                cancelled = true
                                finishedCleanly = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                VoiceRecordingService.cancel(context)
                                currentOnOpenQuickCamera()
                                break
                            }
                        }

                        if (!cancelled && !locked) {
                            val heldMs = System.currentTimeMillis() - downTime
                            if (heldMs < 600L) {
                                VoiceRecordingService.cancel(context)
                                currentOnShowHint(currentStrings.voiceHoldReleaseHint)
                            } else {
                                VoiceRecordingService.stopAndSave(context)
                                currentOnShowHint(currentStrings.voiceSavedMessage)
                            }
                            finishedCleanly = true
                        }
                    } finally {
                        resetVisuals()
                        // Guarantee recording stops cleanly only if NOT intentionally locked
                        if (
                            recordingStarted &&
                            !finishedCleanly &&
                            !locked &&
                            VoiceRecordingService.state.value.isRecording &&
                            !VoiceRecordingService.state.value.isLocked
                        ) {
                            val heldMs = System.currentTimeMillis() - downTime
                            if (heldMs >= 650L && !cancelled) {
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
        val visualShape = if (centeredProminent) CircleShape else VoiceShape15
        val haloShape = if (centeredProminent) CircleShape else VoiceShape16
        val buttonWidth = if (centeredProminent) 54.dp else 46.dp
        val buttonHeight = if (centeredProminent) 54.dp else 30.dp
        val haloWidth = if (centeredProminent) 62.dp else 48.dp
        val haloHeight = if (centeredProminent) 62.dp else 32.dp
        val raiseOffsetPx = with(density) { if (centeredProminent) (-14).dp.toPx() else 0f }
        val iconSize = if (centeredProminent) 24.dp else 19.dp
        val ringColor = MaterialTheme.colorScheme.surface

        Box(
            modifier = Modifier
                .width(haloWidth)
                .height(if (centeredProminent) 48.dp else 32.dp)
                .graphicsLayer {
                    translationX = animatedOffsetX
                    translationY = animatedOffsetY + raiseOffsetPx
                },
            contentAlignment = Alignment.Center
        ) {
            if (isActive && displayMode != MicGestureMode.CAMERA) {
                Box(
                    modifier = Modifier
                        .width(haloWidth)
                        .height(haloHeight)
                        .scale(pulseScale)
                        .clip(haloShape)
                        .background(bgColor.copy(alpha = 0.25f))
                )
            }
            Surface(
                shape = visualShape,
                color = bgColor,
                shadowElevation = if (centeredProminent) 4.dp else 0.dp,
                border = if (centeredProminent) BorderStroke(3.dp, ringColor) else null,
                modifier = Modifier
                    .width(buttonWidth)
                    .height(buttonHeight)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Crossfade(
                        targetState = displayMode,
                        animationSpec = tween(110),
                        label = "mic_mode_icon"
                    ) { mode ->
                        when (mode) {
                            MicGestureMode.CAMERA -> Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = strings.quickCameraShort,
                                tint = Color.White,
                                modifier = Modifier.size(iconSize)
                            )
                            MicGestureMode.LOCK -> Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = strings.voiceLockShort,
                                tint = Color.White,
                                modifier = Modifier.size(iconSize)
                            )
                            MicGestureMode.IDLE -> {
                                if (centeredProminent) {
                                    val previewPainter = if (LocalInspectionMode.current) {
                                        painterResource(R.drawable.img_btn_voice_record)
                                    } else {
                                        null
                                    }
                                    AsyncImage(
                                        model = R.drawable.img_btn_voice_record,
                                        contentDescription = strings.voiceHoldReleaseHint,
                                        placeholder = previewPainter,
                                        error = previewPainter,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Mic,
                                        contentDescription = strings.voiceHoldReleaseHint,
                                        tint = Color.White,
                                        modifier = Modifier.size(iconSize)
                                    )
                                }
                            }
                            MicGestureMode.RECORDING -> Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = strings.voiceHoldReleaseHint,
                                tint = Color.White,
                                modifier = Modifier.size(iconSize)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(if (centeredProminent) 2.dp else 3.dp))
        Text(
            text = when (displayMode) {
                MicGestureMode.CAMERA -> strings.quickCameraShort
                MicGestureMode.LOCK -> strings.voiceLockShort
                MicGestureMode.RECORDING, MicGestureMode.IDLE -> strings.soundRecording
            },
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
            shape = VoiceShape20,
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
                                    .clip(VoiceShapePill)
                                    .background(adatyColors.emeraldAccent)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledIconButton(
                            onClick = onCancel,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("voice_locked_cancel_btn")
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = strings.voiceCancelRecording,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        FilledIconButton(
                            onClick = onStopAndSave,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = adatyColors.emeraldAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("voice_locked_save_btn")
                        ) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = strings.voiceStopAndSave,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                if (recordingState.isLocked) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = adatyColors.emeraldAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = strings.voiceLockedStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = adatyColors.emeraldAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    val pullingLock = dragY < -20f || dragX > 20f
                    val pullingCamera = dragX < -25f
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = null,
                                tint = if (pullingCamera) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "← ${strings.voiceSlideForCamera}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pullingCamera) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (pullingCamera) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = if (pullingLock) adatyColors.emeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "↑ / →",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pullingLock) adatyColors.emeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Per-day Voice Recordings section displayed inside DayScreen (play, rename, delete).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DayVoiceNotesSection(
    voiceNotes: List<VoiceNoteEntity>,
    onRename: (VoiceNoteEntity, String) -> Unit,
    onDelete: (VoiceNoteEntity) -> Unit,
    modifier: Modifier = Modifier,
    externalSelectionMode: Boolean? = null,
    externalSelectedIds: Set<Long>? = null,
    onEnterSelectionMode: (() -> Unit)? = null,
    onToggleSelection: ((Long) -> Unit)? = null,
    onClearSelection: (() -> Unit)? = null
) {
    if (voiceNotes.isEmpty()) return

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var playingId by remember { mutableStateOf<Long?>(null) }
    var playbackProgress by remember { mutableFloatStateOf(0f) }
    var playbackPosMs by remember { mutableLongStateOf(0L) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    var localSelectionMode by remember { mutableStateOf(false) }
    var localSelectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val isUnified = externalSelectionMode != null && externalSelectedIds != null
    val isSelectionMode = externalSelectionMode ?: localSelectionMode
    val selectedIds = externalSelectedIds ?: localSelectedIds

    var renamingNote by remember { mutableStateOf<VoiceNoteEntity?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deletingNote by remember { mutableStateOf<VoiceNoteEntity?>(null) }

    // Prune deleted items from local selection automatically
    LaunchedEffect(voiceNotes) {
        if (!isUnified) {
            val validIds = voiceNotes.map { it.id }.toSet()
            localSelectedIds = localSelectedIds.intersect(validIds)
            if (localSelectionMode && voiceNotes.isEmpty()) {
                localSelectionMode = false
            }
        }
    }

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
        shape = VoiceShape20,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSelectionMode) {
                            strings.selectedCountFormat.format(selectedIds.size)
                        } else {
                            "${strings.voiceRecordingsTitle} (${voiceNotes.size})"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Speed pill (1x -> 1.5x -> 2x) always handy in header
                Surface(
                    shape = VoiceShapePill,
                    color = if (playbackSpeed > 1.05f) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    onClick = {
                        val next = MediaShareHelper.nextSpeed(playbackSpeed)
                        playbackSpeed = next
                        MediaShareHelper.applyPlaybackSpeed(mediaPlayer, next)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_speed_toggle_btn")
                ) {
                    Text(
                        text = MediaShareHelper.formatSpeedLabel(playbackSpeed),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = DisplayFontFamily,
                        color = if (playbackSpeed > 1.05f) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                IconButton(
                    onClick = {
                        if (isUnified) {
                            if (isSelectionMode) onClearSelection?.invoke() else onEnterSelectionMode?.invoke()
                        } else if (localSelectionMode) {
                            localSelectionMode = false
                            localSelectedIds = emptySet()
                        } else {
                            localSelectionMode = true
                        }
                    },
                    modifier = Modifier.testTag("voice_select_mode_btn")
                ) {
                    Icon(
                        imageVector = if (isSelectionMode) Icons.Filled.Close else Icons.Filled.Checklist,
                        contentDescription = if (isSelectionMode) strings.clearSelection else strings.selectMode,
                        tint = if (isSelectionMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (isSelectionMode && !isUnified) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            localSelectedIds = if (localSelectedIds.size == voiceNotes.size) {
                                emptySet()
                            } else {
                                voiceNotes.map { it.id }.toSet()
                            }
                        },
                        modifier = Modifier.testTag("voice_select_all_btn")
                    ) {
                        Text(
                            text = if (localSelectedIds.size == voiceNotes.size) strings.clearSelection else strings.selectAll,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            val files = voiceNotes.filter { it.id in localSelectedIds }.map { it.filePath }
                            MediaShareHelper.shareMultipleFiles(
                                context = context,
                                filePaths = files,
                                mimeType = "audio/*",
                                strings = strings
                            )
                        },
                        enabled = localSelectedIds.isNotEmpty(),
                        shape = VoiceShapePill,
                        modifier = Modifier.testTag("voice_share_selected_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = strings.shareSelected,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${strings.shareSelected} (${localSelectedIds.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            voiceNotes.forEach { note ->
                val isPlayingThis = playingId == note.id
                val isSelected = note.id in selectedIds
                Surface(
                    shape = VoiceShape14,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    border = if (isSelected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(VoiceShape14)
                        .combinedClickable(
                            onClick = {
                                if (isSelectionMode) {
                                    if (isUnified) {
                                        onToggleSelection?.invoke(note.id)
                                    } else {
                                        localSelectedIds = if (isSelected) localSelectedIds - note.id else localSelectedIds + note.id
                                    }
                                }
                            },
                            onLongClick = {
                                if (isUnified) {
                                    onEnterSelectionMode?.invoke()
                                    if (!isSelected) onToggleSelection?.invoke(note.id)
                                } else {
                                    localSelectionMode = true
                                    localSelectedIds = localSelectedIds + note.id
                                }
                            }
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isSelectionMode) {
                                IconButton(
                                    onClick = {
                                        if (isUnified) {
                                            onToggleSelection?.invoke(note.id)
                                        } else {
                                            localSelectedIds = if (isSelected) localSelectedIds - note.id else localSelectedIds + note.id
                                        }
                                    },
                                    modifier = Modifier.testTag("voice_check_${note.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                        contentDescription = strings.selectMode,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                IconButton(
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
                                                    MediaShareHelper.applyPlaybackSpeed(mp, playbackSpeed)
                                                    mediaPlayer = mp
                                                    playingId = note.id
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                        .testTag("voice_play_btn_${note.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingThis) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (isPlayingThis) strings.stopPreview else strings.playPreview,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))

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
                                        "${formatDurationMs(playbackPosMs)} / ${formatDurationMs(note.durationMs)} • ${MediaShareHelper.formatSpeedLabel(playbackSpeed)}"
                                    } else {
                                        formatDurationMs(note.durationMs)
                                    },
                                    fontFamily = DisplayFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!isSelectionMode) {
                                // Share single recording
                                IconButton(
                                    onClick = {
                                        MediaShareHelper.shareSingleFile(
                                            context = context,
                                            filePath = note.filePath,
                                            mimeType = "audio/*",
                                            title = note.title,
                                            strings = strings
                                        )
                                    },
                                    modifier = Modifier.testTag("voice_share_btn_${note.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = strings.share,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // Rename button next to recording (per user preference)
                                IconButton(
                                    onClick = {
                                        renameDraft = note.title
                                        renamingNote = note
                                    },
                                    modifier = Modifier.testTag("voice_rename_btn_${note.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = strings.edit,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { deletingNote = note },
                                    modifier = Modifier.testTag("voice_delete_btn_${note.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = strings.delete,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (isPlayingThis) {
                            LinearProgressIndicator(
                                progress = { playbackProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .height(4.dp)
                                    .clip(VoiceShapePill)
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
