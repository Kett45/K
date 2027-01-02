package com.example.data

import android.content.Context
import androidx.room.withTransaction
import com.example.alarm.AlarmScheduler
import com.example.clock.WorldCitySpec
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ClockRepository(
    private val context: Context,
    private val db: AdatyDatabase,
    private val settingsStore: SettingsStore
) {
    val clockAlarmsFlow: Flow<List<ClockAlarmEntity>> = db.clockAlarmDao().observeAll()
    val timersFlow: Flow<List<TimerEntity>> = db.timerDao().observeAll()
    val timerPresetsFlow: Flow<List<TimerPresetEntity>> = db.timerPresetDao().observeAll()
    val worldCitiesFlow: Flow<List<WorldCityEntity>> = db.worldCityDao().observeAll()
    val stopwatchFlow: Flow<StopwatchState> = settingsStore.stopwatchFlow

    suspend fun ensureDefaultTimerPresets() {
        if (db.timerPresetDao().count() == 0) {
            db.timerPresetDao().insertAll(
                listOf(
                    TimerPresetEntity(label = "5", durationSeconds = 5 * 60L, sortOrder = 0),
                    TimerPresetEntity(label = "10", durationSeconds = 10 * 60L, sortOrder = 1),
                    TimerPresetEntity(label = "15", durationSeconds = 15 * 60L, sortOrder = 2),
                    TimerPresetEntity(label = "20", durationSeconds = 20 * 60L, sortOrder = 3),
                    TimerPresetEntity(label = "30", durationSeconds = 30 * 60L, sortOrder = 4),
                    TimerPresetEntity(label = "45", durationSeconds = 45 * 60L, sortOrder = 5),
                    TimerPresetEntity(label = "60", durationSeconds = 60 * 60L, sortOrder = 6)
                )
            )
        }
    }

    // --- Standalone Clock Alarms ---
    suspend fun saveClockAlarm(alarm: ClockAlarmEntity): Long {
        val id = db.clockAlarmDao().upsert(alarm)
        val finalAlarm = if (alarm.id != 0L) alarm else alarm.copy(id = id)
        if (finalAlarm.enabled) {
            AlarmScheduler.scheduleClockAlarm(context, finalAlarm)
        } else {
            AlarmScheduler.cancelClockAlarm(context, finalAlarm.id)
        }
        WidgetUpdater.refreshAll(context)
        return finalAlarm.id
    }

    suspend fun setClockAlarmEnabled(alarm: ClockAlarmEntity, enabled: Boolean) {
        val updated = alarm.copy(enabled = enabled, skipNext = if (!enabled) false else alarm.skipNext)
        db.clockAlarmDao().update(updated)
        if (enabled) {
            AlarmScheduler.scheduleClockAlarm(context, updated)
        } else {
            AlarmScheduler.cancelClockAlarm(context, updated.id)
        }
        WidgetUpdater.refreshAll(context)
    }

    suspend fun toggleSkipNext(alarm: ClockAlarmEntity) {
        if (!alarm.enabled) return
        val updated = alarm.copy(skipNext = !alarm.skipNext)
        db.clockAlarmDao().update(updated)
        AlarmScheduler.scheduleClockAlarm(context, updated)
        WidgetUpdater.refreshAll(context)
    }

    suspend fun deleteClockAlarm(alarm: ClockAlarmEntity) {
        AlarmScheduler.cancelClockAlarm(context, alarm.id)
        db.withTransaction {
            SyncMetadataHelper.markDeletedForSync(
                db.syncMetadataDao(),
                SyncEntityType.CLOCK_ALARM,
                alarm.id.toString()
            )
            db.clockAlarmDao().delete(alarm)
        }
        WidgetUpdater.refreshAll(context)
    }

    // --- Toggle Habit Reminder directly from Unified Alarms Tab ---
    suspend fun setHabitReminderEnabled(reminder: ReminderEntity, habitName: String, enabled: Boolean) {
        val updated = reminder.copy(enabled = enabled)
        db.reminderDao().upsert(updated)
        if (enabled) {
            AlarmScheduler.scheduleReminder(context, updated, habitName)
        } else {
            AlarmScheduler.cancelReminder(context, updated.id)
        }
        WidgetUpdater.refreshAll(context)
    }

    suspend fun saveHabitReminder(reminder: ReminderEntity, habitName: String) {
        db.reminderDao().upsert(reminder)
        if (reminder.enabled) {
            AlarmScheduler.scheduleReminder(context, reminder, habitName)
        } else {
            AlarmScheduler.cancelReminder(context, reminder.id)
        }
        WidgetUpdater.refreshAll(context)
    }

    // --- Concurrent Countdown Timers ---
    suspend fun startNewTimer(
        durationMs: Long,
        label: String,
        soundType: String = AlarmSoundType.SYSTEM.name,
        soundUri: String? = null
    ): Long {
        val safeDuration = durationMs.coerceAtLeast(1000L)
        val now = System.currentTimeMillis()
        val endAt = now + safeDuration
        val entity = TimerEntity(
            label = label.trim(),
            totalDurationMs = safeDuration,
            remainingMs = safeDuration,
            endAtEpochMs = endAt,
            isRunning = true,
            soundType = soundType,
            soundUri = soundUri,
            createdAt = now
        )
        val id = db.timerDao().insert(entity)
        val saved = entity.copy(id = id)
        AlarmScheduler.scheduleTimer(context, saved)
        com.example.alarm.TimerNotificationHelper.showOrUpdate(context, saved)
        return id
    }

    suspend fun pauseTimer(timer: TimerEntity) {
        if (!timer.isRunning) return
        val rem = timer.effectiveRemainingMs()
        AlarmScheduler.cancelTimer(context, timer.id)
        val updated = timer.copy(
            isRunning = false,
            remainingMs = rem,
            endAtEpochMs = null
        )
        db.timerDao().update(updated)
        com.example.alarm.TimerNotificationHelper.showOrUpdate(context, updated)
    }

    suspend fun resumeTimer(timer: TimerEntity) {
        if (timer.isRunning) return
        val rem = if (timer.remainingMs > 0L) timer.remainingMs else timer.totalDurationMs
        val endAt = System.currentTimeMillis() + rem.coerceAtLeast(1000L)
        val updated = timer.copy(
            isRunning = true,
            remainingMs = rem,
            endAtEpochMs = endAt
        )
        db.timerDao().update(updated)
        AlarmScheduler.scheduleTimer(context, updated)
        com.example.alarm.TimerNotificationHelper.showOrUpdate(context, updated)
    }

    suspend fun addOneMinuteToTimer(timer: TimerEntity) {
        val now = System.currentTimeMillis()
        val currentRem = timer.effectiveRemainingMs(now)
        val newRem = currentRem + 60_000L
        val newTotal = maxOf(timer.totalDurationMs, newRem)
        val updated = if (timer.isRunning) {
            timer.copy(
                totalDurationMs = newTotal,
                remainingMs = newRem,
                endAtEpochMs = now + newRem,
                isRunning = true
            )
        } else {
            timer.copy(
                totalDurationMs = newTotal,
                remainingMs = newRem,
                endAtEpochMs = null,
                isRunning = false
            )
        }
        db.timerDao().update(updated)
        if (updated.isRunning) {
            AlarmScheduler.scheduleTimer(context, updated)
        }
        com.example.alarm.TimerNotificationHelper.showOrUpdate(context, updated)
    }

    suspend fun resetTimer(timer: TimerEntity) {
        AlarmScheduler.cancelTimer(context, timer.id)
        com.example.alarm.TimerNotificationHelper.cancel(context, timer.id)
        db.timerDao().update(
            timer.copy(
                isRunning = false,
                remainingMs = timer.totalDurationMs,
                endAtEpochMs = null
            )
        )
    }

    suspend fun renameTimer(timer: TimerEntity, newLabel: String) {
        val updated = timer.copy(label = newLabel.trim())
        db.timerDao().update(updated)
        if (updated.isRunning) {
            AlarmScheduler.scheduleTimer(context, updated)
            com.example.alarm.TimerNotificationHelper.showOrUpdate(context, updated)
        } else if (updated.remainingMs > 0L && updated.remainingMs < updated.totalDurationMs) {
            com.example.alarm.TimerNotificationHelper.showOrUpdate(context, updated)
        }
    }

    suspend fun deleteTimer(timer: TimerEntity) {
        AlarmScheduler.cancelTimer(context, timer.id)
        com.example.alarm.TimerNotificationHelper.cancel(context, timer.id)
        db.withTransaction {
            SyncMetadataHelper.markDeletedForSync(
                db.syncMetadataDao(),
                SyncEntityType.TIMER,
                timer.id.toString()
            )
            db.timerDao().delete(timer)
        }
    }

    // --- Timer Presets ---
    suspend fun addTimerPreset(label: String, durationSeconds: Long) {
        if (durationSeconds <= 0L) return
        val existing = db.timerPresetDao().getAll()
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        db.timerPresetDao().insert(
            TimerPresetEntity(
                label = label.trim().ifBlank { "${(durationSeconds / 60).coerceAtLeast(1)}" },
                durationSeconds = durationSeconds,
                sortOrder = nextOrder
            )
        )
    }

    suspend fun updateTimerPreset(preset: TimerPresetEntity, newLabel: String, newDurationSeconds: Long) {
        if (newDurationSeconds <= 0L) return
        db.timerPresetDao().update(
            preset.copy(
                label = newLabel.trim().ifBlank { "${(newDurationSeconds / 60).coerceAtLeast(1)}" },
                durationSeconds = newDurationSeconds
            )
        )
    }

    suspend fun replaceQuickMinutePresets(minutesList: List<Int>) {
        val valid = minutesList.map { it.coerceIn(1, 1440) }.distinct()
        if (valid.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            val metaDao = db.syncMetadataDao()
            val oldPresets = db.timerPresetDao().getAll()
            oldPresets.forEach { old ->
                SyncMetadataHelper.markDeletedForSync(
                    metaDao,
                    SyncEntityType.TIMER_PRESET,
                    old.id.toString(),
                    now
                )
            }
            db.timerPresetDao().deleteAll()
            db.timerPresetDao().insertAll(
                valid.mapIndexed { idx, mins ->
                    TimerPresetEntity(
                        label = "$mins",
                        durationSeconds = mins * 60L,
                        sortOrder = idx
                    )
                }
            )
        }
    }

    suspend fun deleteTimerPreset(preset: TimerPresetEntity) {
        db.withTransaction {
            SyncMetadataHelper.markDeletedForSync(
                db.syncMetadataDao(),
                SyncEntityType.TIMER_PRESET,
                preset.id.toString()
            )
            db.timerPresetDao().delete(preset)
        }
    }

    // --- Stopwatch (DataStore timestamp persistence) ---
    suspend fun startStopwatch() {
        val cur = settingsStore.stopwatchFlow.first()
        if (cur.isRunning) return
        settingsStore.saveStopwatchState(
            cur.copy(
                isRunning = true,
                startedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun pauseStopwatch() {
        val cur = settingsStore.stopwatchFlow.first()
        if (!cur.isRunning) return
        val total = cur.currentElapsedMs(System.currentTimeMillis())
        settingsStore.saveStopwatchState(
            cur.copy(
                isRunning = false,
                startedAtEpochMs = null,
                accumulatedMs = total
            )
        )
    }

    suspend fun lapStopwatch() {
        val cur = settingsStore.stopwatchFlow.first()
        val now = System.currentTimeMillis()
        val total = cur.currentElapsedMs(now)
        if (total <= 0L) return
        val prevTotal = cur.laps.firstOrNull()?.totalElapsedMs ?: 0L
        val split = (total - prevTotal).coerceAtLeast(0L)
        val nextNum = cur.laps.size + 1
        val newLap = StopwatchLap(
            lapNumber = nextNum,
            lapSplitMs = split,
            totalElapsedMs = total
        )
        settingsStore.saveStopwatchState(
            cur.copy(laps = listOf(newLap) + cur.laps)
        )
    }

    suspend fun resetStopwatch() {
        settingsStore.saveStopwatchState(StopwatchState())
    }

    // --- World Clock Cities ---
    suspend fun addWorldCity(spec: WorldCitySpec) {
        val existing = db.worldCityDao().getAll()
        if (existing.any { it.cityKey == spec.cityKey }) return
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        db.worldCityDao().insert(
            WorldCityEntity(
                cityKey = spec.cityKey,
                nameAr = spec.nameAr,
                nameDe = spec.nameDe,
                countryAr = spec.countryAr,
                countryDe = spec.countryDe,
                timeZoneId = spec.timeZoneId,
                sortOrder = nextOrder
            )
        )
    }

    suspend fun deleteWorldCity(city: WorldCityEntity) {
        db.withTransaction {
            SyncMetadataHelper.markDeletedForSync(
                db.syncMetadataDao(),
                SyncEntityType.WORLD_CITY,
                city.cityKey
            )
            db.worldCityDao().delete(city)
        }
    }

    suspend fun moveWorldCity(cities: List<WorldCityEntity>, fromIndex: Int, toIndex: Int) {
        if (fromIndex !in cities.indices || toIndex !in cities.indices || fromIndex == toIndex) return
        val mutable = cities.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        db.worldCityDao().updateAll(mutable.mapIndexed { idx, c -> c.copy(sortOrder = idx) })
    }
}
