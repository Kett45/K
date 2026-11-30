package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AdatyApplication
import com.example.clock.WorldCitySpec
import com.example.data.ClockAlarmEntity
import com.example.data.ClockFaceStyle
import com.example.data.HabitEntity
import com.example.data.ReminderEntity
import com.example.data.StopwatchState
import com.example.data.TimerEntity
import com.example.data.TimerPresetEntity
import com.example.data.WorldCityEntity
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ClockUiState(
    val clockAlarms: List<ClockAlarmEntity> = emptyList(),
    val habitReminders: List<ReminderEntity> = emptyList(),
    val habitsById: Map<Long, HabitEntity> = emptyMap(),
    val activeHabits: List<HabitEntity> = emptyList(),
    val timers: List<TimerEntity> = emptyList(),
    val timerPresets: List<TimerPresetEntity> = emptyList(),
    val stopwatch: StopwatchState = StopwatchState(),
    val worldCities: List<WorldCityEntity> = emptyList(),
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
        clockRepo.timerPresetsFlow,
        clockRepo.stopwatchFlow,
        clockRepo.worldCitiesFlow
    ) { timers, presets, stopwatch, cities ->
        ClockToolsSlice(timers, presets, stopwatch, cities)
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<ClockUiState> = combine(
        alarmsAndHabitsFlow,
        timersAndClockToolsFlow,
        appRepo.settingsFlow
    ) { (alarms, reminders, habits), tools, settings ->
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
            timers = tools.timers,
            timerPresets = tools.presets,
            stopwatch = tools.stopwatch,
            worldCities = tools.cities,
            clockFaceStyle = settings.clockFaceStyle
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ClockUiState()
        )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            clockRepo.ensureDefaultTimerPresets()
        }
    }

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

    // --- Stopwatch ---
    fun startStopwatch() {
        viewModelScope.launch { clockRepo.startStopwatch() }
    }

    fun pauseStopwatch() {
        viewModelScope.launch { clockRepo.pauseStopwatch() }
    }

    fun lapStopwatch() {
        viewModelScope.launch { clockRepo.lapStopwatch() }
    }

    fun resetStopwatch() {
        viewModelScope.launch { clockRepo.resetStopwatch() }
    }

    // --- World Clock ---
    fun addWorldCity(spec: WorldCitySpec) {
        viewModelScope.launch { clockRepo.addWorldCity(spec) }
    }

    fun deleteWorldCity(city: WorldCityEntity) {
        viewModelScope.launch { clockRepo.deleteWorldCity(city) }
    }

    fun moveWorldCity(cities: List<WorldCityEntity>, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch { clockRepo.moveWorldCity(cities, fromIndex, toIndex) }
    }

    fun setClockFaceStyle(style: ClockFaceStyle) {
        viewModelScope.launch {
            appRepo.settingsStore.setClockFaceStyle(style)
            WidgetUpdater.refreshAll(getApplication())
        }
    }

    private data class ClockToolsSlice(
        val timers: List<TimerEntity>,
        val presets: List<TimerPresetEntity>,
        val stopwatch: StopwatchState,
        val cities: List<WorldCityEntity>
    )
}
