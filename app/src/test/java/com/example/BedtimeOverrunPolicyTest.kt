package com.example

import com.example.ui.components.BedtimeOverrunPolicy
import com.example.ui.components.OverrunSeverity
import org.junit.Assert.assertEquals
import org.junit.Test

class BedtimeOverrunPolicyTest {

    @Test
    fun computeOverrunMinutes_normalScheduleBeforeAndAfterMidnight() {
        val wake = 6 * 60 + 30   // 06:30
        val sleep = 23 * 60      // 23:00

        // Daytime -> no overrun
        assertEquals(0, BedtimeOverrunPolicy.computeOverrunMinutes(14 * 60, wake, sleep))
        assertEquals(0, BedtimeOverrunPolicy.computeOverrunMinutes(sleep - 1, wake, sleep))

        // Exact bedtime & late evening
        assertEquals(0, BedtimeOverrunPolicy.computeOverrunMinutes(sleep, wake, sleep))
        assertEquals(45, BedtimeOverrunPolicy.computeOverrunMinutes(23 * 60 + 45, wake, sleep))

        // Across midnight rollover
        assertEquals(60, BedtimeOverrunPolicy.computeOverrunMinutes(0, wake, sleep))
        assertEquals(135, BedtimeOverrunPolicy.computeOverrunMinutes(1 * 60 + 15, wake, sleep))
        assertEquals(449, BedtimeOverrunPolicy.computeOverrunMinutes(wake - 1, wake, sleep))

        // Exact wake-up -> no longer in sleep overrun
        assertEquals(0, BedtimeOverrunPolicy.computeOverrunMinutes(wake, wake, sleep))
    }

    @Test
    fun computeOverrunMinutes_shiftedLateScheduleAndEqualBounds() {
        // Sleep 01:00, Wake 09:00
        val sleep = 60
        val wake = 9 * 60

        assertEquals(0, BedtimeOverrunPolicy.computeOverrunMinutes(23 * 60 + 30, wake, sleep))
        assertEquals(0, BedtimeOverrunPolicy.computeOverrunMinutes(sleep, wake, sleep))
        assertEquals(90, BedtimeOverrunPolicy.computeOverrunMinutes(2 * 60 + 30, wake, sleep))
        assertEquals(0, BedtimeOverrunPolicy.computeOverrunMinutes(wake, wake, sleep))

        // Equal bounds never produce overrun
        assertEquals(0, BedtimeOverrunPolicy.computeOverrunMinutes(12 * 60, 360, 360))
    }

    @Test
    fun resolveSeverity_andFormatNegativeElapsed() {
        assertEquals(OverrunSeverity.NONE, BedtimeOverrunPolicy.resolveSeverity(0))
        assertEquals(OverrunSeverity.MILD, BedtimeOverrunPolicy.resolveSeverity(1))
        assertEquals(OverrunSeverity.MILD, BedtimeOverrunPolicy.resolveSeverity(29))
        assertEquals(OverrunSeverity.MODERATE, BedtimeOverrunPolicy.resolveSeverity(30))
        assertEquals(OverrunSeverity.MODERATE, BedtimeOverrunPolicy.resolveSeverity(89))
        assertEquals(OverrunSeverity.SEVERE, BedtimeOverrunPolicy.resolveSeverity(90))
        assertEquals(OverrunSeverity.SEVERE, BedtimeOverrunPolicy.resolveSeverity(240))

        assertEquals("-0:00", BedtimeOverrunPolicy.formatNegativeElapsed(0))
        assertEquals("-0:45", BedtimeOverrunPolicy.formatNegativeElapsed(45))
        assertEquals("-2:15", BedtimeOverrunPolicy.formatNegativeElapsed(135))
        assertEquals("-7:29", BedtimeOverrunPolicy.formatNegativeElapsed(449))
    }
}
