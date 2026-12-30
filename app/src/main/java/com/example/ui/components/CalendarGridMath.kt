package com.example.ui.components

import com.example.data.HabitEntity
import com.example.data.ReminderEntity
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure scheduling & gesture math helpers for [CalendarHourlyGrid].
 * Kept Android-free so JVM unit tests can verify every edge case directly.
 */
object CalendarGridMath {
    const val MIN_HOUR_HEIGHT_DP = 22f
    const val DEFAULT_HOUR_HEIGHT_DP = 60f
    const val MAX_HOUR_HEIGHT_DP = 112f
    const val DEFAULT_REMINDER_BLOCK_MINUTES = 30
    private const val MINUTES_PER_DAY = 1440

    data class ScheduledBlock(
        val habit: HabitEntity,
        val startMin: Int,
        val endMin: Int,
        val isReminderOnly: Boolean,
        val reminderMinutes: Int? = null
    )

    fun clampHourHeightDp(dp: Float): Float {
        if (!dp.isFinite()) return DEFAULT_HOUR_HEIGHT_DP
        return dp.coerceIn(MIN_HOUR_HEIGHT_DP, MAX_HOUR_HEIGHT_DP)
    }

    fun computeSwipeDayStep(dayCount: Int): Int = when {
        dayCount <= 1 -> 1
        dayCount <= 3 -> 3
        else -> 7
    }

    fun shouldTriggerHorizontalSwipe(
        totalDragX: Float,
        totalDragY: Float,
        thresholdPx: Float
    ): Boolean {
        if (thresholdPx <= 0f) return false
        return abs(totalDragX) >= thresholdPx && abs(totalDragX) > abs(totalDragY) * 1.4f
    }

    /**
     * Returns +1 to advance to the next period or -1 to go to the previous period.
     * In LTR, dragging left (negative X) advances; in RTL, dragging right (positive X) advances.
     */
    fun resolveSwipeShiftDirection(totalDragX: Float, isRtl: Boolean): Int {
        if (totalDragX == 0f) return 0
        val swipedForward = if (isRtl) totalDragX > 0f else totalDragX < 0f
        return if (swipedForward) 1 else -1
    }

    /**
     * Computes the new scroll Y so the content under [touchMidYInViewportPx] stays anchored
     * during vertical pinch-to-zoom.
     */
    fun computeAnchoredScrollPx(
        currentScrollPx: Int,
        touchMidYInViewportPx: Float,
        oldHourHeightPx: Float,
        newHourHeightPx: Float,
        maxScrollPx: Int
    ): Int {
        if (oldHourHeightPx <= 0f || newHourHeightPx <= 0f) {
            return currentScrollPx.coerceIn(0, maxScrollPx.coerceAtLeast(0))
        }
        val ratio = newHourHeightPx / oldHourHeightPx
        val contentYUnderFinger = currentScrollPx.coerceAtLeast(0) + touchMidYInViewportPx.coerceAtLeast(0f)
        val newScroll = (contentYUnderFinger * ratio - touchMidYInViewportPx.coerceAtLeast(0f)).roundToInt()
        return newScroll.coerceIn(0, maxScrollPx.coerceAtLeast(0))
    }

    /**
     * For a habit without an explicit timed range, returns the earliest enabled reminder time
     * applicable on [isoDayOfWeek] (1=Mon..7=Sun), or null if none exist.
     */
    fun resolveReminderOnlyStartMinutes(
        habit: HabitEntity,
        isoDayOfWeek: Int,
        reminders: List<ReminderEntity>
    ): Int? {
        if (habit.hasTimedRange()) return null
        return reminders
            .asSequence()
            .filter { it.enabled && it.habitId == habit.id && it.isDayEnabled(isoDayOfWeek) }
            .map { it.timeMinutes.coerceIn(0, MINUTES_PER_DAY - 1) }
            .minOrNull()
    }

    /**
     * Partitions habits applicable to a day into:
     * - first: truly all-day habits (no timed range AND no enabled reminder for that day)
     * - second: timed habits + reminder-only habits placed at their reminder hour, sorted by startMin
     */
    fun partitionDayHabits(
        applicableHabits: List<HabitEntity>,
        isoDayOfWeek: Int,
        remindersByHabitId: Map<Long, List<ReminderEntity>>
    ): Pair<List<HabitEntity>, List<ScheduledBlock>> {
        val allDay = mutableListOf<HabitEntity>()
        val scheduled = mutableListOf<ScheduledBlock>()

        for (habit in applicableHabits) {
            if (habit.hasTimedRange()) {
                val start = (habit.startMinutes ?: 0).coerceIn(0, MINUTES_PER_DAY - 1)
                val end = (habit.endMinutes ?: (start + DEFAULT_REMINDER_BLOCK_MINUTES))
                    .coerceIn(start + 1, MINUTES_PER_DAY)
                scheduled.add(
                    ScheduledBlock(
                        habit = habit,
                        startMin = start,
                        endMin = end,
                        isReminderOnly = false
                    )
                )
            } else {
                val habitReminders = remindersByHabitId[habit.id].orEmpty()
                val remStart = resolveReminderOnlyStartMinutes(habit, isoDayOfWeek, habitReminders)
                if (remStart != null) {
                    val remEnd = (remStart + DEFAULT_REMINDER_BLOCK_MINUTES).coerceAtMost(MINUTES_PER_DAY)
                    scheduled.add(
                        ScheduledBlock(
                            habit = habit,
                            startMin = remStart,
                            endMin = remEnd.coerceAtLeast(remStart + 1),
                            isReminderOnly = true,
                            reminderMinutes = remStart
                        )
                    )
                } else {
                    allDay.add(habit)
                }
            }
        }

        scheduled.sortWith(compareBy<ScheduledBlock> { it.startMin }.thenBy { it.isReminderOnly }.thenBy { it.habit.id })
        return allDay to scheduled
    }
}
