package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ClockAlertKind {
    HABIT_REMINDER,
    CLOCK_ALARM,
    TIMER;

    companion object {
        fun fromName(raw: String?): ClockAlertKind =
            entries.firstOrNull { it.name == raw } ?: HABIT_REMINDER
    }
}

@Immutable
@Entity(tableName = "clock_alarms")
data class ClockAlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timeMinutes: Int, // 0..1439 (24-hour format)
    val daysOfWeekMask: Int = 0, // 0 = one-time; bits 0..6 = Mon..Sun
    val enabled: Boolean = true,
    val label: String = "",
    val emoji: String = "⏰",
    val soundType: String = AlarmSoundType.SYSTEM.name, // SYSTEM | FILE | RECORDING
    val soundUri: String? = null,
    val backgroundImageUri: String? = null,
    val vibrate: Boolean = true,
    val gradualVolume: Boolean = false,
    val snoozeMinutes: Int = 10,
    val snoozeMaxCount: Int = 3, // 0 = unlimited
    val skipNext: Boolean = false,
    val linkedHabitId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val followUpType: String = FollowUpType.NONE.name, // NONE | URL | LOCAL_VIDEO | LOCAL_AUDIO
    val followUpUri: String? = null,
    val followUpLabel: String? = null
) {
    fun followUpSpec(): FollowUpSpec = FollowUpSpec(
        type = FollowUpType.fromName(followUpType),
        uri = followUpUri,
        label = followUpLabel
    )

    fun soundTypeEnum(): AlarmSoundType =
        runCatching { AlarmSoundType.valueOf(soundType) }.getOrDefault(AlarmSoundType.SYSTEM)

    fun isOneTime(): Boolean = daysOfWeekMask == 0

    fun isDayEnabled(isoDay1To7: Int): Boolean {
        val bit = 1 shl ((isoDay1To7 - 1).coerceIn(0, 6))
        return (daysOfWeekMask and bit) != 0
    }
}

@Immutable
@Entity(tableName = "timers")
data class TimerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String = "",
    val totalDurationMs: Long,
    val remainingMs: Long,
    val endAtEpochMs: Long? = null,
    val isRunning: Boolean = false,
    val soundType: String = AlarmSoundType.SYSTEM.name,
    val soundUri: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun soundTypeEnum(): AlarmSoundType =
        runCatching { AlarmSoundType.valueOf(soundType) }.getOrDefault(AlarmSoundType.SYSTEM)

    fun effectiveRemainingMs(nowMs: Long = System.currentTimeMillis()): Long {
        return if (isRunning && endAtEpochMs != null) {
            (endAtEpochMs - nowMs).coerceAtLeast(0L)
        } else {
            remainingMs.coerceAtLeast(0L)
        }
    }
}

@Immutable
@Entity(tableName = "timer_presets")
data class TimerPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val durationSeconds: Long,
    val sortOrder: Int = 0
)

@Immutable
@Entity(
    tableName = "world_cities",
    indices = [Index(value = ["cityKey"], unique = true)]
)
data class WorldCityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cityKey: String,
    val nameAr: String,
    val nameDe: String,
    val countryAr: String,
    val countryDe: String,
    val timeZoneId: String,
    val sortOrder: Int = 0
)

@Immutable
data class StopwatchLap(
    val lapNumber: Int,
    val lapSplitMs: Long,
    val totalElapsedMs: Long
)

@Immutable
data class StopwatchState(
    val isRunning: Boolean = false,
    val startedAtEpochMs: Long? = null,
    val accumulatedMs: Long = 0L,
    val laps: List<StopwatchLap> = emptyList()
) {
    fun currentElapsedMs(nowMs: Long = System.currentTimeMillis()): Long {
        val live = if (isRunning && startedAtEpochMs != null) {
            (nowMs - startedAtEpochMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return (accumulatedMs + live).coerceAtLeast(0L)
    }

    fun currentLapSplitMs(nowMs: Long = System.currentTimeMillis()): Long {
        val total = currentElapsedMs(nowMs)
        val prevTotal = laps.firstOrNull()?.totalElapsedMs ?: 0L
        return (total - prevTotal).coerceAtLeast(0L)
    }
}
