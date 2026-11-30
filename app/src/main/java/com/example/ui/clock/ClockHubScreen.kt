package com.example.ui.clock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ClockAlarmEntity
import com.example.localization.LocalAppStrings
import com.example.ui.ClockViewModel
import kotlin.math.cos
import kotlin.math.sin

enum class ClockSubTab {
    TIMER,
    ALARMS
}

@Composable
fun ClockHubScreen(
    clockViewModel: ClockViewModel = viewModel(),
    initialOpenAddAlarm: Boolean = false,
    onAddAlarmConsumed: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val uiState by clockViewModel.uiState.collectAsStateWithLifecycle()

    // Timer is now the primary default experience; Alarms is the second tab
    var selectedTab by rememberSaveable { mutableStateOf(ClockSubTab.TIMER) }
    var showAlarmEditor by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<ClockAlarmEntity?>(null) }

    LaunchedEffect(initialOpenAddAlarm) {
        if (initialOpenAddAlarm) {
            selectedTab = ClockSubTab.ALARMS
            editingAlarm = null
            showAlarmEditor = true
            onAddAlarmConsumed()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (selectedTab == ClockSubTab.ALARMS) {
                FloatingActionButton(
                    onClick = {
                        editingAlarm = null
                        showAlarmEditor = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .padding(bottom = 76.dp)
                        .size(52.dp)
                        .testTag("clock_add_alarm_fab")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = strings.clockAddAlarm
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Fast 2-Tab Selector: [المؤقت (Timer) | المنبهات (Alarms)]
            val tabs = remember {
                listOf(
                    ClockSubTab.TIMER,
                    ClockSubTab.ALARMS
                )
            }
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clock_sub_tabs")
            ) {
                tabs.forEachIndexed { index, tab ->
                    val label = when (tab) {
                        ClockSubTab.TIMER -> strings.clockTabTimer
                        ClockSubTab.ALARMS -> strings.clockTabAlarms
                    }
                    val icon = when (tab) {
                        ClockSubTab.TIMER -> Icons.Filled.HourglassBottom
                        ClockSubTab.ALARMS -> Icons.Filled.Alarm
                    }
                    SegmentedButton(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(index, tabs.size),
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("clock_tab_${tab.name.lowercase()}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Active Sub-Tab Body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (selectedTab) {
                    ClockSubTab.TIMER -> {
                        ClockTimerTab(
                            uiState = uiState,
                            onStartTimer = { durationMs, label, soundType, soundUri ->
                                clockViewModel.startNewTimer(
                                    durationMs = durationMs,
                                    label = label,
                                    soundType = soundType,
                                    soundUri = soundUri
                                )
                            },
                            onPauseTimer = { clockViewModel.pauseTimer(it) },
                            onResumeTimer = { clockViewModel.resumeTimer(it) },
                            onAddOneMin = { clockViewModel.addOneMinuteToTimer(it) },
                            onResetTimer = { clockViewModel.resetTimer(it) },
                            onDeleteTimer = { clockViewModel.deleteTimer(it) },
                            onSavePreset = { label, secs -> clockViewModel.addTimerPreset(label, secs) },
                            onUpdatePreset = { preset, newLabel, newSecs ->
                                clockViewModel.updateTimerPreset(preset, newLabel, newSecs)
                            },
                            onReplaceQuickPresets = { minutesList ->
                                clockViewModel.replaceQuickMinutePresets(minutesList)
                            },
                            onDeletePreset = { clockViewModel.deleteTimerPreset(it) }
                        )
                    }
                    ClockSubTab.ALARMS -> {
                        ClockAlarmsTab(
                            uiState = uiState,
                            onAddAlarm = {
                                editingAlarm = null
                                showAlarmEditor = true
                            },
                            onEditAlarm = { alarm ->
                                editingAlarm = alarm
                                showAlarmEditor = true
                            },
                            onToggleClockAlarm = { alarm, enabled ->
                                clockViewModel.setClockAlarmEnabled(alarm, enabled)
                            },
                            onToggleSkipNext = { alarm ->
                                clockViewModel.toggleSkipNext(alarm)
                            },
                            onDeleteClockAlarm = { alarm ->
                                clockViewModel.deleteClockAlarm(alarm)
                            },
                            onToggleHabitReminder = { reminder, habitName, enabled ->
                                clockViewModel.setHabitReminderEnabled(reminder, habitName, enabled)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAlarmEditor) {
        ClockAlarmEditorSheet(
            existingAlarm = editingAlarm,
            activeHabits = uiState.activeHabits,
            onDismiss = {
                showAlarmEditor = false
                editingAlarm = null
            },
            onSave = { savedAlarm ->
                clockViewModel.saveClockAlarm(savedAlarm)
                showAlarmEditor = false
                editingAlarm = null
            }
        )
    }
}

@Composable
fun AnalogClockDialCanvas(
    timeMinutes: Int,
    accentColor: Color,
    dialSizeDp: Int = 56,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(dialSizeDp.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = size.minDimension / 2f - 2.dp.toPx()

        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = radius,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.85f),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = 2.dp.toPx())
        )

        for (i in 0 until 12) {
            val angleRad = Math.toRadians((i * 30 - 90).toDouble())
            val outerR = radius - 3.dp.toPx()
            val innerR = if (i % 3 == 0) radius - 7.dp.toPx() else radius - 5.dp.toPx()
            drawLine(
                color = Color.White.copy(alpha = if (i % 3 == 0) 0.9f else 0.45f),
                start = Offset(
                    cx + (innerR * cos(angleRad)).toFloat(),
                    cy + (innerR * sin(angleRad)).toFloat()
                ),
                end = Offset(
                    cx + (outerR * cos(angleRad)).toFloat(),
                    cy + (outerR * sin(angleRad)).toFloat()
                ),
                strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        val hours = (timeMinutes / 60) % 12
        val minutes = timeMinutes % 60

        val hourAngle = Math.toRadians(((hours + minutes / 60.0) * 30.0 - 90.0))
        val hourLen = radius * 0.52f
        drawLine(
            color = Color.White,
            start = Offset(cx, cy),
            end = Offset(
                cx + (hourLen * cos(hourAngle)).toFloat(),
                cy + (hourLen * sin(hourAngle)).toFloat()
            ),
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round
        )

        val minAngle = Math.toRadians((minutes * 6.0 - 90.0))
        val minLen = radius * 0.74f
        drawLine(
            color = accentColor,
            start = Offset(cx, cy),
            end = Offset(
                cx + (minLen * cos(minAngle)).toFloat(),
                cy + (minLen * sin(minAngle)).toFloat()
            ),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )

        drawCircle(
            color = accentColor,
            radius = 3.dp.toPx(),
            center = Offset(cx, cy)
        )
    }
}
