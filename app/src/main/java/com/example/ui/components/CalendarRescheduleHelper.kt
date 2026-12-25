package com.example.ui.components

import com.example.data.SleepSchedule
import com.example.data.SleepWindowHelper
import kotlin.math.roundToInt

/**
 * Pure geometry and scheduling helpers for long-press vertical drag-and-drop rescheduling
 * inside [CalendarHourlyGrid].
 */
internal object CalendarRescheduleHelper {

    const val SNAP_MINUTES = 15
    private const val MINUTES_PER_DAY = 1440

    data class DropResolution(
        val startMinutes: Int,
        val endMinutes: Int,
        val blockedBySleep: Boolean
    )

    /**
     * Snaps [rawMinutes] to the nearest 15-minute increment within [0, 1425].
     */
    fun snapMinutesToQuarter(rawMinutes: Int): Int {
        val clamped = rawMinutes.coerceIn(0, MINUTES_PER_DAY - SNAP_MINUTES)
        val snapped = ((clamped.toFloat() / SNAP_MINUTES).roundToInt() * SNAP_MINUTES)
        return snapped.coerceIn(0, MINUTES_PER_DAY - SNAP_MINUTES)
    }

    /**
     * Converts a vertical Y position [yPx] within the scrollable hourly grid into a minute-of-day,
     * properly accounting for hidden sleep gap separators between [awakeSegments].
     *
     * Returns null when [awakeSegments] is empty or [hourRowHeightPx] is invalid.
     */
    fun minuteFromGridY(
        yPx: Float,
        hourRowHeightPx: Float,
        sleepGapHeightPx: Float,
        awakeSegments: List<List<Int>>
    ): Int? {
        if (awakeSegments.isEmpty() || hourRowHeightPx <= 0f) return null
        val targetY = yPx.coerceAtLeast(0f)
        var cursorY = 0f

        awakeSegments.forEachIndexed { segIdx, segment ->
            if (segment.isEmpty()) return@forEachIndexed
            if (segIdx > 0) {
                val gapEnd = cursorY + sleepGapHeightPx
                if (targetY < gapEnd) {
                    // Inside a sleep gap separator: clamp toward the closer awake edge
                    val distToPrev = targetY - cursorY
                    val distToNext = gapEnd - targetY
                    return if (distToPrev <= distToNext) {
                        val prevHour = awakeSegments[segIdx - 1].last()
                        ((prevHour + 1) * 60 - SNAP_MINUTES).coerceIn(0, MINUTES_PER_DAY - SNAP_MINUTES)
                    } else {
                        segment.first() * 60
                    }
                }
                cursorY = gapEnd
            }

            val segHeight = segment.size * hourRowHeightPx
            if (targetY < cursorY + segHeight) {
                val localOffset = (targetY - cursorY).coerceAtLeast(0f)
                val hourIdx = (localOffset / hourRowHeightPx).toInt().coerceIn(0, segment.lastIndex)
                val minuteFraction = (localOffset - hourIdx * hourRowHeightPx) / hourRowHeightPx
                val minuteInHour = (minuteFraction * 60f).roundToInt().coerceIn(0, 59)
                return (segment[hourIdx] * 60 + minuteInHour).coerceIn(0, MINUTES_PER_DAY - 1)
            }
            cursorY += segHeight
        }

        // Below the bottom of the last awake segment
        val lastHour = awakeSegments.last().lastOrNull() ?: return null
        return ((lastHour + 1) * 60 - SNAP_MINUTES).coerceIn(0, MINUTES_PER_DAY - SNAP_MINUTES)
    }

    /**
     * Snaps [rawStartMinutes] to a 15-minute slot preserving [durationMinutes], clamped to the
     * day boundary, and flags whether the resulting interval collides with [schedule].
     */
    fun resolveDropRange(
        rawStartMinutes: Int,
        durationMinutes: Int,
        schedule: SleepSchedule
    ): DropResolution {
        val safeDuration = durationMinutes.coerceIn(SNAP_MINUTES, 720)
        val maxStart = (MINUTES_PER_DAY - safeDuration).coerceAtLeast(0)
        val snappedStart = snapMinutesToQuarter(rawStartMinutes).coerceIn(0, maxStart)
        val snappedEnd = (snappedStart + safeDuration).coerceAtMost(MINUTES_PER_DAY)
        val blocked = SleepWindowHelper.isRangeOverlappingSleep(snappedStart, snappedEnd, schedule)
        return DropResolution(
            startMinutes = snappedStart,
            endMinutes = snappedEnd,
            blockedBySleep = blocked
        )
    }

    /**
     * Shifts a reminder timestamp by the same delta applied to its parent habit start time.
     */
    fun shiftReminderMinutes(
        originalHabitStart: Int,
        newHabitStart: Int,
        reminderMinutes: Int
    ): Int {
        val delta = newHabitStart - originalHabitStart
        return (reminderMinutes + delta).coerceIn(0, MINUTES_PER_DAY - 1)
    }
}
