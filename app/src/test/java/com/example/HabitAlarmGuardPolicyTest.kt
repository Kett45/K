package com.example

import com.example.alarm.HabitAlarmGuardPolicy
import com.example.data.HabitEntity
import com.example.data.HabitRepeatType
import com.example.data.HabitScope
import com.example.data.HabitType
import com.example.data.RecurrenceEngine
import com.example.data.RepeatEndType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitAlarmGuardPolicyTest {

    private fun dailyHabit(
        id: Long = 10L,
        startDate: String = "2026-12-01",
        active: Boolean = true,
        excludedDatesCsv: String = ""
    ) = HabitEntity(
        id = id,
        name = "Morning Walk",
        type = HabitType.CHECK.name,
        slotId = 1L,
        scope = HabitScope.FROM_DATE.name,
        startDate = startDate,
        repeatType = HabitRepeatType.DAILY.name,
        repeatInterval = 1,
        repeatEndType = RepeatEndType.NEVER.name,
        active = active,
        excludedDatesCsv = excludedDatesCsv
    )

    @Test
    fun activeHabitOnNormalDay_allowsRing() {
        val habit = dailyHabit()
        assertTrue(HabitAlarmGuardPolicy.shouldRingForHabit(habit, "2026-12-29", isTest = false))
    }

    @Test
    fun excludedDay_blocksRing_butAdjacentDaysStillRing() {
        val habit = dailyHabit().withExcludedDate("2026-12-29")

        assertTrue(RecurrenceEngine.isRecurring(habit))
        assertTrue(HabitAlarmGuardPolicy.shouldRingForHabit(habit, "2026-12-28", isTest = false))
        assertFalse(HabitAlarmGuardPolicy.shouldRingForHabit(habit, "2026-12-29", isTest = false))
        assertTrue(HabitAlarmGuardPolicy.shouldRingForHabit(habit, "2026-12-30", isTest = false))
    }

    @Test
    fun inactiveHabit_blocksRing() {
        val habit = dailyHabit(active = false)
        assertFalse(HabitAlarmGuardPolicy.shouldRingForHabit(habit, "2026-12-29", isTest = false))
    }

    @Test
    fun deletedOrMissingHabit_blocksRing() {
        assertFalse(HabitAlarmGuardPolicy.shouldRingForHabit(null, "2026-12-29", isTest = false))
    }

    @Test
    fun testAlarm_alwaysRings() {
        val excluded = dailyHabit().withExcludedDate("2026-12-29")
        assertTrue(HabitAlarmGuardPolicy.shouldRingForHabit(excluded, "2026-12-29", isTest = true))
        assertTrue(HabitAlarmGuardPolicy.shouldRingForHabit(null, "2026-12-29", isTest = true))
    }

    @Test
    fun dateBeforeStartDate_blocksRing() {
        val habit = dailyHabit(startDate = "2026-12-10")
        assertFalse(HabitAlarmGuardPolicy.shouldRingForHabit(habit, "2026-12-09", isTest = false))
    }

    @Test
    fun multipleExcludedDays_preservesRecurrenceSeries() {
        val habit = dailyHabit()
            .withExcludedDate("2026-12-20")
            .withExcludedDate("2026-12-25")

        assertFalse(HabitAlarmGuardPolicy.shouldRingForHabit(habit, "2026-12-20", isTest = false))
        assertFalse(HabitAlarmGuardPolicy.shouldRingForHabit(habit, "2026-12-25", isTest = false))
        assertTrue(HabitAlarmGuardPolicy.shouldRingForHabit(habit, "2026-12-21", isTest = false))
        assertTrue(HabitAlarmGuardPolicy.shouldRingForHabit(habit, "2026-12-26", isTest = false))
        assertTrue(RecurrenceEngine.isRecurring(habit))
    }
}
