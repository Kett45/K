package com.example.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AdatyApplication
import com.example.data.ClockAlarmEntity
import com.example.data.ClockFaceStyle
import com.example.data.HabitEntity
import com.example.data.ReminderEntity
import com.example.data.TimerEntity
import com.example.data.TimerPresetEntity
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class ClockUiState(
    val clockAlarms: List<ClockAlarmEntity> = emptyList(),
    val habitReminders: List<ReminderEntity> = emptyList(),
    val habitsById: Map<Long, HabitEntity> = emptyMap(),
    val activeHabits: List<HabitEntity> = emptyList(),
    val timers: List<TimerEntity> = emptyList(),
    val timerPresets: List<TimerPresetEntity> = emptyList(),
    val clockFaceStyle: ClockFaceStyle = ClockFaceStyle.DIGITAL_MODERN
)

class ClockViewModel(application: Application) : AndroidViewModel(application) {
    private val appRepo = (application as AdatyApplication).repository
    private val clockRepo = appRepo.clock

    private val alarmsAndHabitsFlow = combine(
        clockRepo.clockAlarmsFlow,
        appRepo.remindersFlow,
        appRepo.habitsFlow
    ) { alarms, reminders, habits ->
        Triple(alarms, reminders, habits)
    }.flowOn(Dispatchers.Default)

    private val timersAndClockToolsFlow = combine(
        clockRepo.timersFlow,
        clockRepo.timerPresetsFlow
    ) { timers, presets ->
        timers to presets
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<ClockUiState> = combine(
        alarmsAndHabitsFlow,
        timersAndClockToolsFlow,
        appRepo.settingsFlow
    ) { (alarms, reminders, habits), (timers, presets), settings ->
        val byId = habits.associateBy { it.id }
        val activeHabits = habits.filter { it.active }
        val validHabitReminders = reminders.filter { r ->
            val h = byId[r.habitId]
            h != null && h.active
        }
        ClockUiState(
            clockAlarms = alarms,
            habitReminders = validHabitReminders,
            habitsById = byId,
            activeHabits = activeHabits,
            timers = timers,
            timerPresets = presets,
            clockFaceStyle = settings.clockFaceStyle
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000L),
            initialValue = ClockUiState()
        )

    // --- Alarms ---
    fun saveClockAlarm(alarm: ClockAlarmEntity) {
        viewModelScope.launch { clockRepo.saveClockAlarm(alarm) }
    }

    fun setClockAlarmEnabled(alarm: ClockAlarmEntity, enabled: Boolean) {
        viewModelScope.launch { clockRepo.setClockAlarmEnabled(alarm, enabled) }
    }

    fun toggleSkipNext(alarm: ClockAlarmEntity) {
        viewModelScope.launch { clockRepo.toggleSkipNext(alarm) }
    }

    fun deleteClockAlarm(alarm: ClockAlarmEntity) {
        viewModelScope.launch { clockRepo.deleteClockAlarm(alarm) }
    }

    fun setHabitReminderEnabled(reminder: ReminderEntity, habitName: String, enabled: Boolean) {
        viewModelScope.launch { clockRepo.setHabitReminderEnabled(reminder, habitName, enabled) }
    }

    fun saveHabitReminder(reminder: ReminderEntity, habitName: String) {
        viewModelScope.launch { clockRepo.saveHabitReminder(reminder, habitName) }
    }

    // --- Timers ---
    fun startNewTimer(
        durationMs: Long,
        label: String,
        soundType: String = com.example.data.AlarmSoundType.SYSTEM.name,
        soundUri: String? = null
    ) {
        viewModelScope.launch {
            clockRepo.startNewTimer(
                durationMs = durationMs,
                label = label,
                soundType = soundType,
                soundUri = soundUri
            )
        }
    }

    fun pauseTimer(timer: TimerEntity) {
        viewModelScope.launch { clockRepo.pauseTimer(timer) }
    }

    fun resumeTimer(timer: TimerEntity) {
        viewModelScope.launch { clockRepo.resumeTimer(timer) }
    }

    fun addOneMinuteToTimer(timer: TimerEntity) {
        viewModelScope.launch { clockRepo.addOneMinuteToTimer(timer) }
    }

    fun resetTimer(timer: TimerEntity) {
        viewModelScope.launch { clockRepo.resetTimer(timer) }
    }

    fun renameTimer(timer: TimerEntity, newLabel: String) {
        viewModelScope.launch { clockRepo.renameTimer(timer, newLabel) }
    }

    fun deleteTimer(timer: TimerEntity) {
        viewModelScope.launch { clockRepo.deleteTimer(timer) }
    }

    fun addTimerPreset(label: String, durationSeconds: Long) {
        viewModelScope.launch { clockRepo.addTimerPreset(label, durationSeconds) }
    }

    fun updateTimerPreset(preset: TimerPresetEntity, newLabel: String, newDurationSeconds: Long) {
        viewModelScope.launch { clockRepo.updateTimerPreset(preset, newLabel, newDurationSeconds) }
    }

    fun replaceQuickMinutePresets(minutesList: List<Int>) {
        viewModelScope.launch { clockRepo.replaceQuickMinutePresets(minutesList) }
    }

    fun deleteTimerPreset(preset: TimerPresetEntity) {
        viewModelScope.launch { clockRepo.deleteTimerPreset(preset) }
    }

    fun setClockFaceStyle(style: ClockFaceStyle) {
        viewModelScope.launch {
            appRepo.settingsStore.setClockFaceStyle(style)
            WidgetUpdater.refreshAll(getApplication())
        }
    }
}
