package com.example.alarm

import com.example.data.HabitEntity
import com.example.data.RecurrenceEngine

/**
 * Pure policy determining whether a habit-linked alarm (habit reminder or linked clock alarm)
 * should ring on a given calendar date. Kept Android-free for fast JVM unit testing.
 */
object HabitAlarmGuardPolicy {
    fun shouldRingForHabit(
        habit: HabitEntity?,
        dateIso: String,
        isTest: Boolean
    ): Boolean {
        if (isTest) return true
        if (habit == null) return false
        return RecurrenceEngine.appliesToDate(habit, dateIso)
    }
}
