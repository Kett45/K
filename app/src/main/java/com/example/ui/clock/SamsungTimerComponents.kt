package com.example.ui.clock

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clock.ClockMath
import com.example.data.AlarmSoundType
import com.example.data.TimerEntity
import com.example.localization.LocalAppStrings
import com.example.ui.theme.DisplayFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Samsung Clock-inspired vertical snapping drum wheel picker for Hours / Minutes / Seconds.
 */
@Composable
fun SamsungTimerWheel(
    value: Int,
    range: IntRange,
    unitLabel: String,
    onValueChange: (Int) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val itemHeight = 52.dp
    val totalCount = range.last - range.first + 1
    val safeValue = value.coerceIn(range)
    val targetIndex = safeValue - range.first

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = targetIndex)
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    val latestValue by rememberUpdatedState(safeValue)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    var programmaticScrollCount by remember { mutableIntStateOf(0) }
    var lastUserEmittedValue by remember { mutableIntStateOf(safeValue) }

    fun currentCenteredIndex(): Int? {
        val layoutInfo = listState.layoutInfo
        if (layoutInfo.visibleItemsInfo.isEmpty()) return null
        val center = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
        return layoutInfo.visibleItemsInfo.minByOrNull { item ->
            abs((item.offset + item.size / 2) - center)
        }?.index
    }

    // Sync wheel whenever an external Reset, preset capsule, or +1/+5/+10 chip changes the value
    LaunchedEffect(safeValue) {
        if (safeValue == lastUserEmittedValue) return@LaunchedEffect
        lastUserEmittedValue = safeValue
        val centered = currentCenteredIndex()
        if (centered != targetIndex || listState.firstVisibleItemScrollOffset != 0 || listState.isScrollInProgress) {
            programmaticScrollCount++
            try {
                val distance = abs((centered ?: targetIndex) - targetIndex)
                if (distance > 8 || listState.isScrollInProgress || targetIndex == 0) {
                    listState.scrollToItem(targetIndex)
                } else {
                    listState.animateScrollToItem(targetIndex)
                }
            } finally {
                programmaticScrollCount = (programmaticScrollCount - 1).coerceAtLeast(0)
            }
        }
    }

    // Track the currently centered index during user drag/fling and emit crisp haptic ticks
    LaunchedEffect(listState) {
        snapshotFlow { currentCenteredIndex() }
            .distinctUntilChanged()
            .collect { centeredIdx ->
                if (
                    centeredIdx != null &&
                    centeredIdx in 0 until totalCount &&
                    listState.isScrollInProgress &&
                    programmaticScrollCount == 0
                ) {
                    val newVal = range.first + centeredIdx
                    if (newVal != latestValue) {
                        lastUserEmittedValue = newVal
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnValueChange(newVal)
                    }
                }
            }
    }

    // Also commit final settled position when a user scroll finishes
    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress && programmaticScrollCount == 0) {
            val centeredIdx = currentCenteredIndex()
            if (centeredIdx != null && centeredIdx in 0 until totalCount) {
                val newVal = range.first + centeredIdx
                if (newVal != latestValue) {
                    lastUserEmittedValue = newVal
                    latestOnValueChange(newVal)
                }
            }
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = unitLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )

        Box(
            modifier = Modifier
                .width(84.dp)
                .height(itemHeight * 3)
                .testTag("${tagPrefix}_wheel"),
            contentAlignment = Alignment.Center
        ) {
            // Subtle Samsung-style center focus band
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
            ) {}

            LazyColumn(
                state = listState,
                flingBehavior = snapBehavior,
                contentPadding = PaddingValues(vertical = itemHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                items(count = totalCount, key = { it }) { idx ->
                    val itemValue = range.first + idx
                    val isCentered by remember(idx) {
                        derivedStateOf {
                            val layoutInfo = listState.layoutInfo
                            val center = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                            val info = layoutInfo.visibleItemsInfo.firstOrNull { it.index == idx }
                            if (info == null) false
                            else abs((info.offset + info.size / 2) - center) < info.size * 0.48f
                        }
                    }

                    val textColor by animateColorAsState(
                        targetValue = if (isCentered) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                        },
                        animationSpec = tween(durationMillis = 120),
                        label = "wheel_color"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(itemHeight)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                lastUserEmittedValue = itemValue
                                latestOnValueChange(itemValue)
                                coroutineScope.launch {
                                    programmaticScrollCount++
                                    try {
                                        listState.animateScrollToItem(idx)
                                    } finally {
                                        programmaticScrollCount = (programmaticScrollCount - 1).coerceAtLeast(0)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "%02d".format(itemValue),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontFamily = DisplayFontFamily,
                                fontWeight = if (isCentered) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = if (isCentered) 34.sp else 24.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = textColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.alpha(if (isCentered) 1f else 0.72f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Circular Samsung Clock-style quick duration preset capsule.
 */
@Composable
fun SamsungCircularPresetCapsule(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(160),
        label = "preset_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(160),
        label = "preset_fg"
    )
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }

    Surface(
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        onClick = onClick,
        modifier = Modifier
            .size(72.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor.copy(alpha = if (isSelected) 0.9f else 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Modern Samsung Clock-inspired active/paused timer card with circular progress ring.
 */
@Composable
fun SamsungActiveTimerRingCard(
    timer: TimerEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onAddOneMin: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
    onRename: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isArabic = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isRunning = timer.isRunning
    var showRenameDialog by remember { mutableStateOf(false) }

    var nowMillis by remember(timer.id, timer.isRunning, timer.endAtEpochMs) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(timer.id, isRunning, timer.endAtEpochMs) {
        while (isRunning) {
            nowMillis = System.currentTimeMillis()
            delay(250L)
        }
    }

    val remainingMs = timer.effectiveRemainingMs(nowMillis)
    val isFinished = remainingMs == 0L
    val rawProgress = if (timer.totalDurationMs > 0L) {
        (remainingMs.toFloat() / timer.totalDurationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 220),
        label = "timer_ring_progress"
    )

    val ringActiveColor = when {
        isFinished -> MaterialTheme.colorScheme.error
        isRunning -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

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
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isFinished -> MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                isRunning -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isFinished -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Tappable timer name / rename pill (always available while running or paused)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                onClick = { showRenameDialog = true },
                modifier = Modifier.testTag("timer_rename_btn_${timer.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = timer.label.ifBlank { strings.clockTimerLabelHint.substringBefore("(").trim() },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = strings.edit,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Circular Progress Ring with centered readout
            Box(
                modifier = Modifier.size(236.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 11.dp.toPx()
                    val inset = strokePx / 2f + 4.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)

                    // Background track ring
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    // Remaining progress arc
                    val sweep = 360f * animatedProgress
                    if (sweep > 0.5f) {
                        drawArc(
                            color = ringActiveColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )

                        // Glowing head dot at the tip of the arc
                        val tipAngleRad = Math.toRadians((-90f + sweep).toDouble())
                        val radius = arcSize.width / 2f
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dotX = cx + (radius * cos(tipAngleRad)).toFloat()
                        val dotY = cy + (radius * sin(tipAngleRad)).toFloat()
                        drawCircle(
                            color = ringActiveColor.copy(alpha = 0.25f),
                            radius = strokePx * 0.95f,
                            center = Offset(dotX, dotY)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = strokePx * 0.36f,
                            center = Offset(dotX, dotY)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    // End time / finished status pill (respects system 12h/24h!)
                    if (isRunning && !isFinished && timer.endAtEpochMs != null) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = "${strings.clockTimerEndsAt} ${ClockMath.formatEpochTimeForSystem(context, timer.endAtEpochMs, isArabic)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                maxLines = 1
                            )
                        }
                    } else if (isFinished) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error
                        ) {
                            Text(
                                text = strings.clockTimerFinishedTitle,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                maxLines = 1
                            )
                        }
                    } else {
                        Text(
                            text = timer.label.ifBlank { strings.clockTabTimer },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Prominent countdown digits
                    val formatted = ClockMath.formatTimerMs(remainingMs)
                    Text(
                        text = formatted,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (formatted.length > 5) 36.sp else 46.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isFinished) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )

                    // Label & sound badge row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isRunning && !isFinished && timer.label.isNotBlank()) {
                            Text(
                                text = timer.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = when (soundType) {
                                AlarmSoundType.RECORDING -> Icons.Filled.Mic
                                AlarmSoundType.FILE -> Icons.Filled.AudioFile
                                AlarmSoundType.SYSTEM -> Icons.Filled.NotificationsActive
                            },
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = soundBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            // Sleek Samsung-style bottom pill action bar (all >= 48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onAddOneMin,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("timer_add_one_min_${timer.id}")
                ) {
                    Text(
                        text = strings.clockTimerPlusOneMin,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (isRunning && !isFinished) {
                    Button(
                        onClick = onPause,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("timer_pause_${timer.id}")
                    ) {
                        Icon(
                            Icons.Filled.Pause,
                            contentDescription = strings.clockTimerPause,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            strings.clockTimerPause,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                } else if (!isFinished) {
                    val isRefilledReady = remainingMs >= timer.totalDurationMs
                    Button(
                        onClick = onResume,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("timer_resume_${timer.id}")
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = if (isRefilledReady) strings.clockTimerStart else strings.clockTimerResume,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (isRefilledReady) strings.clockTimerStart else strings.clockTimerResume,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                FilledTonalIconButton(
                    onClick = onReset,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("timer_reset_${timer.id}")
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = strings.clockTimerReset,
                        modifier = Modifier.size(22.dp)
                    )
                }

                FilledTonalIconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("timer_delete_${timer.id}")
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }

    if (showRenameDialog) {
        var draftLabel by remember(timer.id, timer.label) { mutableStateOf(timer.label) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = {
                Text(
                    text = strings.clockTimerLabelHint.substringBefore("(").trim(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = draftLabel,
                    onValueChange = { draftLabel = it },
                    singleLine = true,
                    placeholder = { Text(strings.clockTimerLabelHint) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timer_rename_input_${timer.id}")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRename(draftLabel)
                        showRenameDialog = false
                    },
                    modifier = Modifier.testTag("timer_rename_save_${timer.id}")
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

/**
 * Ultra-compact horizontal active/paused timer row stacked below the always-visible creator.
 * Displays the timer name opposite the countdown time, a thin progress bar, and accessible 48dp actions.
 */
@Composable
fun CompactActiveTimerRow(
    timer: TimerEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onAddOneMin: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
    onRename: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isArabic = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isRunning = timer.isRunning
    var showRenameDialog by remember { mutableStateOf(false) }

    var nowMillis by remember(timer.id, timer.isRunning, timer.endAtEpochMs) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(timer.id, isRunning, timer.endAtEpochMs) {
        while (isRunning) {
            nowMillis = System.currentTimeMillis()
            delay(250L)
        }
    }

    val remainingMs = timer.effectiveRemainingMs(nowMillis)
    val isFinished = remainingMs == 0L
    val rawProgress = if (timer.totalDurationMs > 0L) {
        (remainingMs.toFloat() / timer.totalDurationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 200),
        label = "compact_timer_progress"
    )

    val accentColor = when {
        isFinished -> MaterialTheme.colorScheme.error
        isRunning -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            isFinished -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
            isRunning -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = if (isFinished || isRunning) 1.dp else 0.75.dp,
            color = when {
                isFinished -> MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                isRunning -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_timer_card_${timer.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Timer Name & End Time (tappable to rename)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showRenameDialog = true }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                        .testTag("timer_rename_btn_${timer.id}"),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = timer.label.ifBlank { strings.timerDefaultName },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = strings.edit,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    val subtitle = when {
                        isFinished -> strings.clockTimerFinishedTitle
                        isRunning && timer.endAtEpochMs != null ->
                            "${strings.clockTimerEndsAt} ${ClockMath.formatEpochTimeForSystem(context, timer.endAtEpochMs, isArabic)}"
                        else -> strings.clockTimerPause
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = if (isFinished) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Countdown readout opposite the name
                val formatted = ClockMath.formatTimerMs(remainingMs)
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (formatted.length > 5) 16.sp else 19.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                // Compact +1m action (48dp touch target)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { onAddOneMin() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("timer_add_one_min_${timer.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+1",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Play / Pause icon button (unsized for 48dp minimum touch target)
                if (isRunning && !isFinished) {
                    IconButton(
                        onClick = onPause,
                        modifier = Modifier.testTag("timer_pause_${timer.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = strings.clockTimerPause,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else if (!isFinished) {
                    IconButton(
                        onClick = onResume,
                        modifier = Modifier.testTag("timer_resume_${timer.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = strings.clockTimerResume,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier.testTag("timer_reset_${timer.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = strings.clockTimerReset,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Delete icon button (unsized for 48dp minimum touch target)
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("timer_delete_${timer.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Thin linear countdown bar flush along the bottom edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(3.dp)
                        .background(accentColor)
                )
            }
        }
    }

    if (showRenameDialog) {
        var draftLabel by remember(timer.id, timer.label) { mutableStateOf(timer.label) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = {
                Text(
                    text = strings.clockTimerLabelHint.substringBefore("(").trim(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = draftLabel,
                    onValueChange = { draftLabel = it },
                    singleLine = true,
                    placeholder = { Text(strings.clockTimerLabelHint) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timer_rename_input_${timer.id}")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRename(draftLabel)
                        showRenameDialog = false
                    },
                    modifier = Modifier.testTag("timer_rename_save_${timer.id}")
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

