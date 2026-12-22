package com.example.data

import com.example.util.DateKey

/**
 * Helper to enforce hidden & locked sleep hours across calendar grids and habit scheduling.
 */
object SleepWindowHelper {

    fun scheduleForDay(settings: AppSettings, isoDayOfWeek: Int): SleepSchedule {
        return if (settings.differentSleepPerDay) {
            settings.perDaySleep[isoDayOfWeek]
                ?: SleepSchedule(settings.defaultSleepMinutes, settings.defaultWakeMinutes)
        } else {
            SleepSchedule(settings.defaultSleepMinutes, settings.defaultWakeMinutes)
        }
    }

    fun scheduleForDate(settings: AppSettings, date: DateKey): SleepSchedule =
        scheduleForDay(settings, date.isoDayOfWeek())

    /**
     * Returns true if [minuteOfDay] (0..1439) falls strictly inside [sleepMinutes, wakeMinutes).
     * Handles overnight wrap-around (e.g., 23:00 -> 06:30).
     */
    fun isMinuteInSleep(minuteOfDay: Int, schedule: SleepSchedule): Boolean {
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        val sleep = ((schedule.sleepMinutes % 1440) + 1440) % 1440
        val wake = ((schedule.wakeMinutes % 1440) + 1440) % 1440
        if (sleep == wake) return false
        return if (sleep > wake) {
            // Overnight sleep: e.g. 23:00..24:00 or 00:00..06:30
            m >= sleep || m < wake
        } else {
            // Daytime sleep: e.g. 01:00..08:00
            m >= sleep && m < wake
        }
    }

    /**
     * Returns true if any minute of the interval [startMinutes, endMinutes) overlaps sleep.
     */
    fun isRangeOverlappingSleep(
        startMinutes: Int,
        endMinutes: Int,
        schedule: SleepSchedule
    ): Boolean {
        if (endMinutes <= startMinutes) {
            return isMinuteInSleep(startMinutes, schedule)
        }
        val sleep = ((schedule.sleepMinutes % 1440) + 1440) % 1440
        val wake = ((schedule.wakeMinutes % 1440) + 1440) % 1440
        if (sleep == wake) return false

        val clampedStart = startMinutes.coerceIn(0, 1440)
        val clampedEnd = endMinutes.coerceIn(0, 1440)

        return if (sleep > wake) {
            // Two asleep segments: [0, wake) and [sleep, 1440)
            (clampedStart < wake && clampedEnd > 0) ||
                (clampedStart < 1440 && clampedEnd > sleep)
        } else {
            // One asleep segment: [sleep, wake)
            clampedStart < wake && clampedEnd > sleep
        }
    }

    /**
     * Returns true when every minute in the clock hour [hour]:00..[hour]:59 is inside sleep.
     */
    fun isHourFullyInSleep(hour: Int, schedule: SleepSchedule): Boolean {
        val h = hour.coerceIn(0, 23)
        val start = h * 60
        for (m in start until start + 60 step 5) {
            if (!isMinuteInSleep(m, schedule)) return false
        }
        return true
    }

    /**
     * Visible awake hours (0..23) for a single day's sleep schedule.
     */
    fun visibleHoursForSchedule(schedule: SleepSchedule): List<Int> =
        (0..23).filterNot { isHourFullyInSleep(it, schedule) }

    /**
     * Visible hours across multiple days: hides an hour ONLY when every displayed day is fully asleep
     * in that hour, while individual cells inside partially asleep days remain locked/hidden.
     */
    fun visibleHoursForDates(settings: AppSettings, dates: List<DateKey>): List<Int> {
        if (dates.isEmpty()) return visibleHoursForSchedule(
            SleepSchedule(settings.defaultSleepMinutes, settings.defaultWakeMinutes)
        )
        val schedules = dates.map { scheduleForDate(settings, it) }
        return (0..23).filter { hour -> schedules.any { !isHourFullyInSleep(hour, it) } }
    }

    /**
     * Picks a valid awake default start/end time near [preferredStartMinutes] (60 min duration by default).
     */
    fun clampToAwakeRange(
        preferredStartMinutes: Int,
        durationMinutes: Int,
        schedule: SleepSchedule
    ): Pair<Int, Int> {
        val dur = durationMinutes.coerceIn(15, 720)
        if (!isRangeOverlappingSleep(preferredStartMinutes, preferredStartMinutes + dur, schedule) &&
            preferredStartMinutes + dur <= 1440
        ) {
            return preferredStartMinutes to (preferredStartMinutes + dur)
        }
        // Scan awake hours from wake time forward for the first fitting slot
        val wake = ((schedule.wakeMinutes % 1440) + 1440) % 1440
        val startCandidate = ((wake + 14) / 15) * 15
        var cursor = startCandidate
        while (cursor + dur <= 1440) {
            if (!isRangeOverlappingSleep(cursor, cursor + dur, schedule)) {
                return cursor to (cursor + dur)
            }
            cursor += 15
        }
        val fallbackStart = (wake / 15 * 15).coerceIn(0, 1440 - 30)
        return fallbackStart to (fallbackStart + 30).coerceAtMost(1440)
    }

    /**
     * Builds visible hour blocks split into continuous segments so we can show a subtle
     * non-interactive moon separator where sleep hours were removed.
     */
    fun splitIntoAwakeSegments(visibleHours: List<Int>): List<List<Int>> {
        if (visibleHours.isEmpty()) return emptyList()
        val result = mutableListOf<MutableList<Int>>()
        for (h in visibleHours) {
            if (result.isEmpty() || h != result.last().last() + 1) {
                result.add(mutableListOf(h))
            } else {
                result.last().add(h)
            }
        }
        return result
    }
}
