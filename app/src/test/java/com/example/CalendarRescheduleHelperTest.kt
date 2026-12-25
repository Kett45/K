package com.example

import com.example.data.SleepSchedule
import com.example.ui.components.CalendarRescheduleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarRescheduleHelperTest {

    @Test
    fun snapMinutesToQuarter_roundsAndClampsProperly() {
        assertEquals(0, CalendarRescheduleHelper.snapMinutesToQuarter(-10))
        assertEquals(0, CalendarRescheduleHelper.snapMinutesToQuarter(7))
        assertEquals(15, CalendarRescheduleHelper.snapMinutesToQuarter(8))
        assertEquals(600, CalendarRescheduleHelper.snapMinutesToQuarter(595))
        assertEquals(615, CalendarRescheduleHelper.snapMinutesToQuarter(608))
        assertEquals(1425, CalendarRescheduleHelper.snapMinutesToQuarter(1500))
    }

    @Test
    fun minuteFromGridY_mapsSingleAndSplitSegmentsAcrossSleepGap() {
        assertNull(CalendarRescheduleHelper.minuteFromGridY(50f, 60f, 26f, emptyList()))

        // Segment 0: 06:00..22:00 (16 hours), Segment 1 not present
        val awakeSingle = listOf((6..22).toList())
        assertEquals(6 * 60, CalendarRescheduleHelper.minuteFromGridY(0f, 60f, 26f, awakeSingle))
        assertEquals(7 * 60 + 30, CalendarRescheduleHelper.minuteFromGridY(90f, 60f, 26f, awakeSingle))

        // Split segments (daytime sleep 13:00..15:00): [08..12], [15..20]
        val awakeSplit = listOf((8..12).toList(), (15..20).toList())
        // 5 hours in segment 0 = 300px; sleep gap = 300..326px
        assertEquals(12 * 60 + 45, CalendarRescheduleHelper.minuteFromGridY(305f, 60f, 26f, awakeSplit))
        assertEquals(15 * 60, CalendarRescheduleHelper.minuteFromGridY(320f, 60f, 26f, awakeSplit))
        assertEquals(16 * 60 + 15, CalendarRescheduleHelper.minuteFromGridY(326f + 75f, 60f, 26f, awakeSplit))
    }

    @Test
    fun resolveDropRange_protectsOvernightAndDaytimeSleepWindows() {
        val overnightSleep = SleepSchedule(sleepMinutes = 23 * 60, wakeMinutes = 6 * 60 + 30)

        // Awake midday slot succeeds and preserves duration
        val awake = CalendarRescheduleHelper.resolveDropRange(
            rawStartMinutes = 14 * 60 + 7,
            durationMinutes = 60,
            schedule = overnightSleep
        )
        assertEquals(14 * 60, awake.startMinutes)
        assertEquals(15 * 60, awake.endMinutes)
        assertFalse(awake.blockedBySleep)

        // Dropping into late night sleep is blocked
        val lateNight = CalendarRescheduleHelper.resolveDropRange(
            rawStartMinutes = 22 * 60 + 30,
            durationMinutes = 60,
            schedule = overnightSleep
        )
        assertTrue(lateNight.blockedBySleep)

        // Dropping into early morning sleep is blocked
        val earlyMorning = CalendarRescheduleHelper.resolveDropRange(
            rawStartMinutes = 6 * 60,
            durationMinutes = 45,
            schedule = overnightSleep
        )
        assertTrue(earlyMorning.blockedBySleep)

        // Daytime sleep window (01:00..08:00) blocks overlapping drop
        val daytimeSleep = SleepSchedule(sleepMinutes = 60, wakeMinutes = 8 * 60)
        val overlap = CalendarRescheduleHelper.resolveDropRange(
            rawStartMinutes = 7 * 60 + 30,
            durationMinutes = 60,
            schedule = daytimeSleep
        )
        assertTrue(overlap.blockedBySleep)
    }

    @Test
    fun shiftReminderMinutes_preservesRelativeOffsetAndClamps() {
        assertEquals(14 * 60 + 45, CalendarRescheduleHelper.shiftReminderMinutes(10 * 60, 15 * 60, 9 * 60 + 45))
        assertEquals(0, CalendarRescheduleHelper.shiftReminderMinutes(10 * 60, 1 * 60, 2 * 60))
        assertEquals(1439, CalendarRescheduleHelper.shiftReminderMinutes(20 * 60, 23 * 60, 22 * 60))
    }
}
