package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class AppLanguage(val code: String) {
    AR("ar"),
    DE("de");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: AR
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class FirstDayMode { AUTO, SATURDAY, MONDAY }

enum class DayGoalsPosition { TOP, BOTTOM }

enum class HabitType { CHECK, NUMBER }

enum class HabitScope { DAY_ONLY, FROM_DATE, ALL_MONTH }

enum class GoalScope { MONTH, WEEK, DAY, QUARTER, YEAR, CUSTOM }

enum class AlarmSoundType { SYSTEM, FILE, RECORDING }

enum class FreezeMode { HYBRID, MONTHLY_LIMIT, MANUAL_ONLY }

@Entity(tableName = "slots")
data class SlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val timeMinutes: Int, // Minutes from midnight (e.g. 420 = 07:00)
    val sortOrder: Int,
    val defaultKey: String? = null // "start" | "midday" | "end" | null when user-renamed
)

@Entity(
    tableName = "habits",
    indices = [Index("slotId")]
)
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String = HabitType.CHECK.name, // CHECK | NUMBER
    val iconKey: String = "star",
    val colorHex: Long = 0xFF2563EB,
    val slotId: Long,
    val sortOrder: Int = 0,
    val active: Boolean = true, // false = archived
    val createdAt: Long = System.currentTimeMillis(),
    val targetValue: Double? = null,
    val numberPresetsCsv: String = "5,10,15,20,30",
    val scope: String = HabitScope.FROM_DATE.name, // DAY_ONLY | FROM_DATE | ALL_MONTH
    val startDate: String, // YYYY-MM-DD
    val endDate: String? = null // YYYY-MM-DD (used for DAY_ONLY or ALL_MONTH)
) {
    fun habitTypeEnum(): HabitType =
        runCatching { HabitType.valueOf(type) }.getOrDefault(HabitType.CHECK)

    fun habitScopeEnum(): HabitScope =
        runCatching { HabitScope.valueOf(scope) }.getOrDefault(HabitScope.FROM_DATE)

    fun parsedPresets(): List<Double> =
        numberPresetsCsv.split(",")
            .mapNotNull { it.trim().toDoubleOrNull() }
            .filter { it > 0 }
            .distinct()
            .ifEmpty { listOf(5.0, 10.0, 15.0, 20.0, 30.0) }

    fun appliesToDate(dateIso: String): Boolean {
        if (!active) return false
        return when (habitScopeEnum()) {
            HabitScope.DAY_ONLY -> dateIso == startDate
            HabitScope.FROM_DATE -> dateIso >= startDate && (endDate == null || dateIso <= endDate)
            HabitScope.ALL_MONTH -> {
                val monthPrefix = startDate.take(7)
                dateIso.startsWith(monthPrefix) &&
                    (endDate == null || dateIso <= endDate)
            }
        }
    }
}

@Entity(
    tableName = "day_entries",
    primaryKeys = ["date", "habitId"],
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("habitId"), Index("date")]
)
data class DayEntryEntity(
    val date: String, // YYYY-MM-DD
    val habitId: Long,
    val done: Boolean = false,
    val numberValue: Double? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "day_notes")
data class DayNoteEntity(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val text: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "goals",
    indices = [Index("scope", "periodKey"), Index("parentGoalId")]
)
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scope: String, // DAY | WEEK | MONTH | QUARTER | YEAR | CUSTOM
    val periodKey: String, // 2026-12-08 | 2026-W49 | 2026-12 | 2026-Q4 | 2026 | custom
    val text: String,
    val done: Boolean = false,
    val sortOrder: Int = 0,
    val parentGoalId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val carriedOverFrom: String? = null,
    val category: String? = null, // Optional project/area tag (e.g. Health, Work, Finance)
    val targetDate: String? = null // Optional deadline YYYY-MM-DD
) {
    fun goalScopeEnum(): GoalScope =
        runCatching { GoalScope.valueOf(scope) }.getOrDefault(GoalScope.DAY)
}

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("habitId")]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val timeMinutes: Int, // 0..1439
    val daysOfWeekMask: Int = ALL_DAYS_MASK, // bit (isoDay - 1): bit0=Mon .. bit6=Sun
    val enabled: Boolean = true,
    val soundType: String = AlarmSoundType.SYSTEM.name, // SYSTEM | FILE | RECORDING
    val soundUri: String? = null,
    val backgroundImageUri: String? = null,
    val snoozeMinutes: Int = 10
) {
    fun soundTypeEnum(): AlarmSoundType =
        runCatching { AlarmSoundType.valueOf(soundType) }.getOrDefault(AlarmSoundType.SYSTEM)

    fun isDayEnabled(isoDay1To7: Int): Boolean {
        val bit = 1 shl ((isoDay1To7 - 1).coerceIn(0, 6))
        return (daysOfWeekMask and bit) != 0
    }

    companion object {
        const val ALL_DAYS_MASK = 0b1111111
    }
}

@Entity(
    tableName = "voice_notes",
    indices = [Index("date")]
)
data class VoiceNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // YYYY-MM-DD
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "streak_freezes",
    primaryKeys = ["date", "habitId"],
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("habitId"), Index("date")]
)
data class StreakFreezeEntity(
    val date: String, // YYYY-MM-DD (the missed day protected by freeze)
    val habitId: Long,
    val createdAt: Long = System.currentTimeMillis()
)

data class SleepSchedule(
    val sleepMinutes: Int = 23 * 60, // 23:00
    val wakeMinutes: Int = 6 * 60 + 30 // 06:30
)

data class AppSettings(
    val language: AppLanguage = AppLanguage.AR,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val firstDayMode: FirstDayMode = FirstDayMode.AUTO,
    val dayGoalsPosition: DayGoalsPosition = DayGoalsPosition.TOP,
    val defaultSleepMinutes: Int = 23 * 60,
    val defaultWakeMinutes: Int = 6 * 60 + 30,
    val differentSleepPerDay: Boolean = false,
    val perDaySleep: Map<Int, SleepSchedule> = (1..7).associateWith { SleepSchedule() },
    val freezeMode: FreezeMode = FreezeMode.HYBRID,
    val nightlySummaryEnabled: Boolean = true,
    val nightlySummaryMinutes: Int = 21 * 60 + 30, // 21:30
    val onboardingCompleted: Boolean = false
) {
    fun resolvedStartIsoDay(): Int = when (firstDayMode) {
        FirstDayMode.AUTO -> if (language == AppLanguage.AR) 6 else 1
        FirstDayMode.SATURDAY -> 6
        FirstDayMode.MONDAY -> 1
    }
}

