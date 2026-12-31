package com.example

import com.example.util.DateKey
import com.example.wellbeing.MovementDailySummaryEntity
import com.example.wellbeing.MovementMath
import com.example.wellbeing.UsageDateRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MovementAnalyticsTest {

    @Test
    fun computeStepDelta_firstSampleReturnsZeroBaseline() {
        val res = MovementMath.computeStepDelta(previousRawCounter = null, currentRawCounter = 5400L)
        assertEquals(0, res.deltaSteps)
        assertTrue(res.isFirstSample)
        assertFalse(res.didReboot)
    }

    @Test
    fun computeStepDelta_normalIncrementAndRebootReset() {
        val normal = MovementMath.computeStepDelta(previousRawCounter = 1000L, currentRawCounter = 1350L)
        assertEquals(350, normal.deltaSteps)
        assertFalse(normal.didReboot)
        assertFalse(normal.isFirstSample)

        val rebooted = MovementMath.computeStepDelta(previousRawCounter = 8000L, currentRawCounter = 420L)
        assertEquals(420, rebooted.deltaSteps)
        assertTrue(rebooted.didReboot)
        assertFalse(rebooted.isFirstSample)
    }

    @Test
    fun computeStepDelta_guardsAgainstUnrealisticSpikes() {
        val spike = MovementMath.computeStepDelta(previousRawCounter = 100L, currentRawCounter = 500_000L)
        assertEquals(MovementMath.MAX_REASONABLE_DELTA_STEPS, spike.deltaSteps)
    }

    @Test
    fun distanceAndWalkingDuration_useClampedStrideAndCadence() {
        val dist = MovementMath.estimateDistanceMeters(steps = 1000, strideMeters = 0.75f)
        assertEquals(750.0, dist, 0.01)

        val clampedLow = MovementMath.estimateDistanceMeters(steps = 100, strideMeters = 0.1f)
        assertEquals(100 * MovementMath.MIN_STRIDE_METERS.toDouble(), clampedLow, 0.01)

        val durMs = MovementMath.estimateWalkingDurationMs(steps = 500, cadenceStepsPerMin = 100.0)
        assertEquals(5 * 60_000L, durMs)
    }

    @Test
    fun evaluateScreenSessionWalking_filtersFidgetingAndValidatesPace() {
        val start = 1_700_000_000_000L

        // Too few steps (fidgeting)
        assertNull(
            MovementMath.evaluateScreenSessionWalking(
                startBootCounter = 100L,
                endBootCounter = 105L,
                startTimeMs = start,
                endTimeMs = start + 60_000L,
                strideMeters = 0.76f
            )
        )

        // Device rebooted mid-session
        assertNull(
            MovementMath.evaluateScreenSessionWalking(
                startBootCounter = 1000L,
                endBootCounter = 50L,
                startTimeMs = start,
                endTimeMs = start + 60_000L,
                strideMeters = 0.76f
            )
        )

        // Continuous walking while using phone (180 steps in 2 minutes = 90 spm)
        val valid = MovementMath.evaluateScreenSessionWalking(
            startBootCounter = 1000L,
            endBootCounter = 1180L,
            startTimeMs = start,
            endTimeMs = start + 2 * 60_000L,
            strideMeters = 0.75f
        )
        assertNotNull(valid)
        assertEquals(180, valid!!.steps)
        assertEquals(2 * 60_000L, valid.durationMs)
        assertEquals(135.0, valid.distanceMeters, 0.01)

        // Long stationary screen session with small walk burst (20 steps in 30 minutes)
        // Credits estimated walking time rather than full 30 min!
        val intermittent = MovementMath.evaluateScreenSessionWalking(
            startBootCounter = 2000L,
            endBootCounter = 2020L,
            startTimeMs = start,
            endTimeMs = start + 30 * 60_000L,
            strideMeters = 0.76f
        )
        assertNotNull(intermittent)
        assertEquals(20, intermittent!!.steps)
        assertEquals(12_000L, intermittent.durationMs)
    }

    @Test
    fun buildChartBuckets_aggregatesWeeklyAndMonthlyCorrectly() {
        val range = UsageDateRange(DateKey(2026, 1, 1), DateKey(2026, 5, 31))
        val summaries = mapOf(
            "2026-01-12" to MovementDailySummaryEntity("2026-01-12", 4200, 3192.0, 2_520_000L, 120, 90_000L, 1, "", "", 0L),
            "2026-03-04" to MovementDailySummaryEntity("2026-03-04", 9100, 6916.0, 5_460_000L, 300, 200_000L, 2, "", "", 0L)
        )
        val buckets = MovementMath.buildChartBuckets(range, summaries)
        assertEquals(5, buckets.size)
        assertEquals(4200, buckets[0].steps)
        assertEquals(0, buckets[1].steps)
        assertEquals(9100, buckets[2].steps)
    }

    @Test
    fun formatters_produceCleanArabicUnits() {
        assertEquals("850 م", MovementMath.formatDistanceArabic(850.0))
        assertEquals("2.45 كم", MovementMath.formatDistanceArabic(2450.0))
        assertEquals("76 سم", MovementMath.formatStrideCm(0.76f))
        assertEquals("8,500", MovementMath.formatStepsArabic(8500))
    }
}
