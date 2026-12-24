package com.example

import com.example.alarm.AlarmRepeatPolicy
import com.example.data.ClockAlertKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmRepeatPolicyTest {

    @Test
    fun clockAlarm_finiteRepeatCount_repeatsUntilFinalCycleThenStops() {
        // snoozeMaxCount = 3 means initial ring (used=0) + 3 repeats (used=1,2,3); final cycle stops
        assertTrue(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.CLOCK_ALARM, snoozeMaxCount = 3, snoozeUsedCount = 0, isTest = false))
        assertTrue(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.CLOCK_ALARM, snoozeMaxCount = 3, snoozeUsedCount = 1, isTest = false))
        assertTrue(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.CLOCK_ALARM, snoozeMaxCount = 3, snoozeUsedCount = 2, isTest = false))
        assertFalse(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.CLOCK_ALARM, snoozeMaxCount = 3, snoozeUsedCount = 3, isTest = false))
    }

    @Test
    fun clockAlarm_singleRepeat_stopsAfterSecondRing() {
        assertTrue(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.CLOCK_ALARM, snoozeMaxCount = 1, snoozeUsedCount = 0, isTest = false))
        assertFalse(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.CLOCK_ALARM, snoozeMaxCount = 1, snoozeUsedCount = 1, isTest = false))
    }

    @Test
    fun habitReminder_respectsRepeatCap() {
        assertTrue(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.HABIT_REMINDER, snoozeMaxCount = 3, snoozeUsedCount = 2, isTest = false))
        assertFalse(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.HABIT_REMINDER, snoozeMaxCount = 3, snoozeUsedCount = 3, isTest = false))
    }

    @Test
    fun unlimitedRepeat_isBoundedForUnattendedSafety() {
        val cap = AlarmRepeatPolicy.MAX_UNATTENDED_UNLIMITED_REPEATS
        assertTrue(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.CLOCK_ALARM, snoozeMaxCount = 0, snoozeUsedCount = cap - 1, isTest = false))
        assertFalse(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.CLOCK_ALARM, snoozeMaxCount = 0, snoozeUsedCount = cap, isTest = false))
    }

    @Test
    fun timerAndTestAlarms_neverRepeat() {
        assertFalse(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.TIMER, snoozeMaxCount = 5, snoozeUsedCount = 0, isTest = false))
        assertFalse(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.CLOCK_ALARM, snoozeMaxCount = 5, snoozeUsedCount = 0, isTest = true))
        assertFalse(AlarmRepeatPolicy.shouldScheduleNextRepeat(ClockAlertKind.HABIT_REMINDER, snoozeMaxCount = 3, snoozeUsedCount = 0, isTest = true))
    }

    @Test
    fun nextUsedCount_incrementsMonotonically() {
        assertEquals(1, AlarmRepeatPolicy.nextUsedCount(0))
        assertEquals(2, AlarmRepeatPolicy.nextUsedCount(1))
        assertEquals(1, AlarmRepeatPolicy.nextUsedCount(-3))
    }
}
