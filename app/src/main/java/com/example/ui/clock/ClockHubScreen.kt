package com.example.ui.clock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ClockAlarmEntity
import com.example.data.ReminderEntity
import com.example.localization.LocalAppStrings
import com.example.ui.ClockViewModel

enum class ClockSubTab {
    TIMER,
    ALARMS
}

@Composable
fun ClockHubScreen(
    clockViewModel: ClockViewModel = viewModel(),
    initialOpenAddAlarm: Boolean = false,
    onAddAlarmConsumed: () -> Unit = {},
    onBack: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val uiState by clockViewModel.uiState.collectAsStateWithLifecycle()

    // Timer is now the primary default experience; Alarms is the second tab
    var selectedTab by rememberSaveable { mutableStateOf(ClockSubTab.TIMER) }
    var showAlarmEditor by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<ClockAlarmEntity?>(null) }
    var editingHabitReminder by remember { mutableStateOf<ReminderEntity?>(null) }

    BackHandler(enabled = !showAlarmEditor && editingHabitReminder == null) {
        onBack()
    }

    LaunchedEffect(initialOpenAddAlarm) {
        if (initialOpenAddAlarm) {
            selectedTab = ClockSubTab.ALARMS
            editingAlarm = null
            showAlarmEditor = true
            onAddAlarmConsumed()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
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
                        .padding(bottom = 16.dp)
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
                .background(MaterialTheme.colorScheme.background)
                .clipToBounds()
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
                    .clipToBounds()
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
                            onRenameTimer = { timer, newLabel -> clockViewModel.renameTimer(timer, newLabel) },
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
                            },
                            onEditHabitReminder = { reminder ->
                                editingHabitReminder = reminder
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

    editingHabitReminder?.let { targetReminder ->
        HabitReminderEditorSheet(
            reminder = targetReminder,
            habit = uiState.habitsById[targetReminder.habitId],
            onDismiss = { editingHabitReminder = null },
            onSave = { updatedReminder, habitName ->
                clockViewModel.saveHabitReminder(updatedReminder, habitName)
                editingHabitReminder = null
            }
        )
    }
}
