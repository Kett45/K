package com.example.clock

import com.example.data.ClockAlarmEntity
import com.example.data.StopwatchLap
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object ClockMath {

    val AlarmEmojiPresets: List<String> = listOf(
        "⏰", "🌅", "🕌", "💊", "💪", "📚", "💼", "☕", "🍽️", "🌙", "✈️", "🎯"
    )

    /**
     * Computes the next trigger timestamp (epoch ms) for a standalone [ClockAlarmEntity].
     * - Supports one-time alarms (`daysOfWeekMask == 0`): fires today if in the future, otherwise tomorrow.
     * - Supports recurring alarms (`daysOfWeekMask != 0`): fires on the next matching ISO weekday.
     * - Supports `skipNext == true`: skips the very first upcoming occurrence and returns the one after it.
     */
    fun computeNextClockAlarmTriggerMillis(
        alarm: ClockAlarmEntity,
        nowMillis: Long = System.currentTimeMillis(),
        minAdvanceMillis: Long = 1500L
    ): Long? {
        if (!alarm.enabled) return null
        val hour = (alarm.timeMinutes / 60).coerceIn(0, 23)
        val minute = (alarm.timeMinutes % 60).coerceIn(0, 59)

        val baseCandidate = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (alarm.daysOfWeekMask == 0) {
            // One-time alarm: today if strictly ahead, otherwise tomorrow.
            val first = (baseCandidate.clone() as Calendar).apply {
                if (timeInMillis <= nowMillis + minAdvanceMillis) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            if (alarm.skipNext) {
                first.add(Calendar.DAY_OF_YEAR, 1)
            }
            return first.timeInMillis
        }

        // Recurring alarm: search up to 14 days so skipping one occurrence still finds the next.
        var skipped = false
        for (dayOffset in 0..14) {
            val testCal = (baseCandidate.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            if (testCal.timeInMillis <= nowMillis + minAdvanceMillis) continue
            val isoDay = calendarToIsoDay(testCal.get(Calendar.DAY_OF_WEEK))
            val bit = 1 shl (isoDay - 1)
            if ((alarm.daysOfWeekMask and bit) != 0) {
                if (alarm.skipNext && !skipped) {
                    skipped = true
                    continue
                }
                return testCal.timeInMillis
            }
        }
        return null
    }

    /**
     * Returns a compact human-readable countdown such as "2d 4h 15m", "3h 20m", "14m", or "<1m".
     */
    fun formatCountdown(
        diffMillis: Long,
        daysShort: String,
        hoursShort: String,
        minutesShort: String,
        lessThanMinuteLabel: String
    ): String {
        val safeMs = diffMillis.coerceAtLeast(0L)
        val totalMinutes = (safeMs + 30_000L) / 60_000L
        if (totalMinutes <= 0L) return lessThanMinuteLabel
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes % (24 * 60)) / 60
        val mins = totalMinutes % 60
        return buildString {
            if (days > 0L) {
                append(days).append(daysShort)
                if (hours > 0L || mins > 0L) append(' ')
            }
            if (hours > 0L) {
                append(hours).append(hoursShort)
                if (mins > 0L) append(' ')
            }
            if (mins > 0L || (days == 0L && hours == 0L)) {
                append(mins).append(minutesShort)
            }
        }
    }

    /**
     * Formats stopwatch milliseconds as `MM:SS.cc` or `HH:MM:SS.cc` (always Latin digits).
     */
    fun formatStopwatchMs(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val centis = (safe / 10L) % 100L
        val totalSeconds = safe / 1000L
        val seconds = totalSeconds % 60L
        val minutes = (totalSeconds / 60L) % 60L
        val hours = totalSeconds / 3600L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d.%02d", hours, minutes, seconds, centis)
        } else {
            String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
        }
    }

    /**
     * Formats countdown timer milliseconds as `HH:MM:SS` (or `MM:SS` if under 1 hour).
     */
    fun formatTimerMs(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = (safe + 999L) / 1000L
        val seconds = totalSeconds % 60L
        val minutes = (totalSeconds / 60L) % 60L
        val hours = totalSeconds / 3600L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    /**
     * Formats a duration in seconds for timer preset chips (e.g., `05:00`, `1:30:00`).
     */
    fun formatPresetDuration(durationSeconds: Long): String {
        val safe = durationSeconds.coerceAtLeast(1L)
        val hours = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    /**
     * Formats an epoch timestamp in 24-hour `HH:mm` format.
     */
    fun formatEpochTime24h(epochMillis: Long): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.US)
        return fmt.format(Date(epochMillis))
    }

    /**
     * Returns Pair(fastestLapNumber, slowestLapNumber) when at least 2 laps exist, else Pair(null, null).
     */
    fun findFastestAndSlowestLap(laps: List<StopwatchLap>): Pair<Int?, Int?> {
        if (laps.size < 2) return null to null
        val fastest = laps.minByOrNull { it.lapSplitMs }?.lapNumber
        val slowest = laps.maxByOrNull { it.lapSplitMs }?.lapNumber
        return if (fastest == slowest) null to null else fastest to slowest
    }

    private fun calendarToIsoDay(calDayOfWeek: Int): Int = when (calDayOfWeek) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 1
    }
}
