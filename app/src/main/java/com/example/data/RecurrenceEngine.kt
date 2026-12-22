package com.example.data

import androidx.compose.runtime.Immutable
import com.example.localization.AppStrings
import com.example.util.DateKey
import kotlin.math.abs

enum class HabitRepeatType {
    NONE,
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY;

    companion object {
        fun fromRaw(raw: String?): HabitRepeatType? = when (raw) {
            "NONE" -> NONE
            "DAILY" -> DAILY
            "WEEKLY" -> WEEKLY
            "MONTHLY" -> MONTHLY
            "YEARLY" -> YEARLY
            else -> null
        }
    }
}

enum class MonthlyRepeatMode {
    DAY_OF_MONTH,
    NTH_WEEKDAY;

    companion object {
        fun fromRaw(raw: String?): MonthlyRepeatMode =
            if (raw == "NTH_WEEKDAY") NTH_WEEKDAY else DAY_OF_MONTH
    }
}

enum class RepeatEndType {
    NEVER,
    ON_DATE,
    AFTER_COUNT;

    companion object {
        fun fromRaw(raw: String?): RepeatEndType = when (raw) {
            "ON_DATE" -> ON_DATE
            "AFTER_COUNT" -> AFTER_COUNT
            else -> NEVER
        }
    }
}

enum class RecurrenceScope {
    THIS_ONLY,
    THIS_AND_FOLLOWING,
    ALL
}

@Immutable
data class RecurrenceConfig(
    val type: HabitRepeatType = HabitRepeatType.DAILY,
    val interval: Int = 1,
    val daysMask: Int = 0, // bit 0=Mon .. bit 6=Sun (ISO 1..7)
    val monthlyMode: MonthlyRepeatMode = MonthlyRepeatMode.DAY_OF_MONTH,
    val endType: RepeatEndType = RepeatEndType.NEVER,
    val endDateIso: String? = null,
    val endCount: Int? = null
) {
    fun normalizedInterval(): Int = interval.coerceIn(1, 365)

    fun effectiveDaysMask(startDate: DateKey): Int =
        if (daysMask != 0) daysMask else (1 shl (startDate.isoDayOfWeek() - 1))
}

object RecurrenceEngine {

    fun configFromHabit(habit: HabitEntity): RecurrenceConfig {
        val parsed = HabitRepeatType.fromRaw(habit.repeatType)
        if (parsed != null) {
            return RecurrenceConfig(
                type = parsed,
                interval = habit.repeatInterval.coerceIn(1, 365),
                daysMask = habit.repeatDaysMask,
                monthlyMode = MonthlyRepeatMode.fromRaw(habit.repeatMonthlyMode),
                endType = RepeatEndType.fromRaw(habit.repeatEndType),
                endDateIso = habit.endDate,
                endCount = habit.repeatEndCount
            )
        }
        // Legacy HabitScope mapping
        return when (habit.habitScopeEnum()) {
            HabitScope.DAY_ONLY -> RecurrenceConfig(type = HabitRepeatType.NONE)
            HabitScope.FROM_DATE -> RecurrenceConfig(
                type = HabitRepeatType.DAILY,
                interval = 1,
                endType = if (habit.endDate != null) RepeatEndType.ON_DATE else RepeatEndType.NEVER,
                endDateIso = habit.endDate
            )
            HabitScope.ALL_MONTH -> RecurrenceConfig(
                type = HabitRepeatType.DAILY,
                interval = 1,
                endType = if (habit.endDate != null) RepeatEndType.ON_DATE else RepeatEndType.NEVER,
                endDateIso = habit.endDate
            )
        }
    }

    fun isRecurring(habit: HabitEntity): Boolean {
        val rawType = HabitRepeatType.fromRaw(habit.repeatType)
        return when (rawType) {
            HabitRepeatType.NONE -> false
            null -> habit.habitScopeEnum() != HabitScope.DAY_ONLY
            else -> true
        }
    }

    fun appliesToDate(habit: HabitEntity, dateIso: String): Boolean {
        if (!habit.active) return false
        if (habit.isDateExcluded(dateIso)) return false
        val rawType = HabitRepeatType.fromRaw(habit.repeatType)
        if (rawType == null) {
            // Fast path for legacy habits
            return when (habit.habitScopeEnum()) {
                HabitScope.DAY_ONLY -> dateIso == habit.startDate
                HabitScope.FROM_DATE -> dateIso >= habit.startDate &&
                    (habit.endDate == null || dateIso <= habit.endDate)
                HabitScope.ALL_MONTH -> {
                    habit.startDate.length >= 7 &&
                        dateIso.startsWith(habit.startDate.substring(0, 7)) &&
                        (habit.endDate == null || dateIso <= habit.endDate)
                }
            }
        }

        if (dateIso < habit.startDate) return false
        val endType = RepeatEndType.fromRaw(habit.repeatEndType)
        if (endType == RepeatEndType.ON_DATE && habit.endDate != null && dateIso > habit.endDate) {
            return false
        }
        if (rawType == HabitRepeatType.NONE) {
            return dateIso == habit.startDate
        }

        val start = DateKey.parseOrNull(habit.startDate) ?: return false
        val target = DateKey.parseOrNull(dateIso) ?: return false
        val config = RecurrenceConfig(
            type = rawType,
            interval = habit.repeatInterval.coerceIn(1, 365),
            daysMask = habit.repeatDaysMask,
            monthlyMode = MonthlyRepeatMode.fromRaw(habit.repeatMonthlyMode),
            endType = endType,
            endDateIso = habit.endDate,
            endCount = habit.repeatEndCount
        )

        if (!matchesPattern(config, start, target)) return false
        if (endType == RepeatEndType.AFTER_COUNT) {
            val maxCount = (config.endCount ?: 1).coerceAtLeast(1)
            return occurrenceIndex(config, start, target, maxCount) in 1..maxCount
        }
        return true
    }

    private fun matchesPattern(config: RecurrenceConfig, start: DateKey, target: DateKey): Boolean {
        val interval = config.normalizedInterval()
        val daysDiff = target.epochDay - start.epochDay
        if (daysDiff < 0) return false

        return when (config.type) {
            HabitRepeatType.NONE -> daysDiff == 0
            HabitRepeatType.DAILY -> daysDiff % interval == 0
            HabitRepeatType.WEEKLY -> {
                val mask = config.effectiveDaysMask(start)
                val targetBit = 1 shl (target.isoDayOfWeek() - 1)
                if ((mask and targetBit) == 0) return false
                // Align both dates to Monday of their ISO week
                val startMonday = start.epochDay - (start.isoDayOfWeek() - 1)
                val targetMonday = target.epochDay - (target.isoDayOfWeek() - 1)
                val weeksDiff = (targetMonday - startMonday) / 7
                weeksDiff >= 0 && weeksDiff % interval == 0
            }
            HabitRepeatType.MONTHLY -> {
                val monthsDiff = (target.year - start.year) * 12 + (target.month - start.month)
                if (monthsDiff < 0 || monthsDiff % interval != 0) return false
                when (config.monthlyMode) {
                    MonthlyRepeatMode.DAY_OF_MONTH -> {
                        val maxDayInTarget = daysInMonth(target.year, target.month)
                        val desiredDay = start.day.coerceAtMost(maxDayInTarget)
                        target.day == desiredDay
                    }
                    MonthlyRepeatMode.NTH_WEEKDAY -> {
                        if (target.isoDayOfWeek() != start.isoDayOfWeek()) return false
                        val startOrdinal = (start.day - 1) / 7 + 1 // 1..5
                        val targetOrdinal = (target.day - 1) / 7 + 1
                        if (startOrdinal == 5) {
                            // Match last occurrence of that weekday in target month
                            target.day + 7 > daysInMonth(target.year, target.month)
                        } else {
                            targetOrdinal == startOrdinal
                        }
                    }
                }
            }
            HabitRepeatType.YEARLY -> {
                val yearsDiff = target.year - start.year
                if (yearsDiff < 0 || yearsDiff % interval != 0) return false
                if (target.month != start.month) return false
                val maxDay = daysInMonth(target.year, target.month)
                target.day == start.day.coerceAtMost(maxDay)
            }
        }
    }

    /**
     * Returns 1-based occurrence number of [target] (assuming [target] matches pattern),
     * or maxCount + 1 as soon as it exceeds [maxCount].
     */
    private fun occurrenceIndex(
        config: RecurrenceConfig,
        start: DateKey,
        target: DateKey,
        maxCount: Int
    ): Int {
        val interval = config.normalizedInterval()
        return when (config.type) {
            HabitRepeatType.NONE -> if (target == start) 1 else maxCount + 1
            HabitRepeatType.DAILY -> ((target.epochDay - start.epochDay) / interval) + 1
            HabitRepeatType.WEEKLY -> {
                val mask = config.effectiveDaysMask(start)
                val perWeek = Integer.bitCount(mask).coerceAtLeast(1)
                val startMonday = start.epochDay - (start.isoDayOfWeek() - 1)
                val targetMonday = target.epochDay - (target.isoDayOfWeek() - 1)
                val weekSteps = (targetMonday - startMonday) / (7 * interval)
                // Fast upper check: if even excluding first week we exceed maxCount
                if (weekSteps > maxCount + 2) return maxCount + 1
                var count = 0
                var cursorEpoch = start.epochDay
                val targetEpoch = target.epochDay
                while (cursorEpoch <= targetEpoch && count <= maxCount) {
                    val d = DateKey.fromEpochDay(cursorEpoch)
                    val dow = d.isoDayOfWeek()
                    val weekDiff = ((cursorEpoch - (dow - 1)) - startMonday) / 7
                    if (weekDiff % interval == 0 && (mask and (1 shl (dow - 1))) != 0) {
                        count++
                        if (cursorEpoch == targetEpoch) return count
                    }
                    cursorEpoch++
                }
                count.takeIf { it > 0 } ?: (maxCount + 1)
            }
            HabitRepeatType.MONTHLY -> {
                val monthsDiff = (target.year - start.year) * 12 + (target.month - start.month)
                (monthsDiff / interval) + 1
            }
            HabitRepeatType.YEARLY -> {
                ((target.year - start.year) / interval) + 1
            }
        }
    }

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if ((year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)) 29 else 28
        else -> 30
    }

    fun weekdayOrdinalInMonth(date: DateKey): Int = (date.day - 1) / 7 + 1

    fun describeRecurrence(
        config: RecurrenceConfig,
        startDate: DateKey,
        strings: AppStrings
    ): String {
        val interval = config.normalizedInterval()
        val base = when (config.type) {
            HabitRepeatType.NONE -> strings.repeatOnce
            HabitRepeatType.DAILY -> {
                if (interval == 1) strings.repeatDaily
                else strings.repeatEveryNDays(interval)
            }
            HabitRepeatType.WEEKLY -> {
                val mask = config.effectiveDaysMask(startDate)
                val allDays = mask == 0b1111111
                val singleDefaultDay = Integer.bitCount(mask) == 1 &&
                    (mask and (1 shl (startDate.isoDayOfWeek() - 1))) != 0
                val daysList = if (allDays) {
                    strings.clockAlarmEveryDay
                } else {
                    (1..7).filter { (mask and (1 shl (it - 1))) != 0 }
                        .joinToString(", ") { strings.weekdayShort(it) }
                }
                when {
                    interval == 1 && singleDefaultDay -> strings.repeatWeekly
                    interval == 1 && allDays -> strings.repeatDaily
                    interval == 1 -> "${strings.repeatWeekly} ($daysList)"
                    else -> "${strings.repeatEveryNWeeks(interval)} ($daysList)"
                }
            }
            HabitRepeatType.MONTHLY -> {
                val dayPart = when (config.monthlyMode) {
                    MonthlyRepeatMode.DAY_OF_MONTH -> strings.repeatMonthlyDayLabel(startDate.day)
                    MonthlyRepeatMode.NTH_WEEKDAY -> strings.repeatMonthlyOrdinalLabel(
                        ordinal = weekdayOrdinalInMonth(startDate),
                        weekdayName = strings.weekdayFull(startDate.isoDayOfWeek())
                    )
                }
                if (interval == 1) "${strings.repeatMonthly} ($dayPart)"
                else "${strings.repeatEveryNMonths(interval)} ($dayPart)"
            }
            HabitRepeatType.YEARLY -> {
                if (interval == 1) strings.repeatYearly
                else strings.repeatEveryNYears(interval)
            }
        }

        if (config.type == HabitRepeatType.NONE) return base
        return when (config.endType) {
            RepeatEndType.NEVER -> base
            RepeatEndType.ON_DATE -> {
                val end = config.endDateIso
                if (end.isNullOrBlank()) base else "$base • ${strings.repeatUntilPrefix} $end"
            }
            RepeatEndType.AFTER_COUNT -> {
                val c = (config.endCount ?: 1).coerceAtLeast(1)
                "$base • ${strings.repeatCountSuffix(c)}"
            }
        }
    }

    fun formatDuration(startMinutes: Int, endMinutes: Int, strings: AppStrings): String {
        val raw = if (endMinutes > startMinutes) endMinutes - startMinutes else abs(endMinutes - startMinutes)
        val mins = raw.coerceAtLeast(5)
        val h = mins / 60
        val m = mins % 60
        return when {
            h > 0 && m > 0 -> "$h ${strings.clockTimerHours} $m ${strings.minutesShort}"
            h > 0 -> "$h ${strings.clockTimerHours}"
            else -> "$m ${strings.minutesShort}"
        }
    }
}
