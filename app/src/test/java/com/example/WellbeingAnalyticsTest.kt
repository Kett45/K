package com.example

import com.example.util.DateKey
import com.example.util.MonthKey
import com.example.wellbeing.DayBounds
import com.example.wellbeing.FallbackAppStat
import com.example.wellbeing.RawUsageEvent
import com.example.wellbeing.UsageBucketGranularity
import com.example.wellbeing.UsageDailySummaryEntity
import com.example.wellbeing.UsageDateRange
import com.example.wellbeing.UsageEventAggregator
import com.example.wellbeing.UsageRangeMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WellbeingAnalyticsTest {

    @Test
    fun previousEqualPeriod_matchesExactDayLength() {
        val range = UsageDateRange(DateKey(2026, 3, 10), DateKey(2026, 3, 16))
        assertEquals(7, range.dayCount)

        val prev = range.previousEqualPeriod()
        assertEquals(DateKey(2026, 3, 3), prev.startDate)
        assertEquals(DateKey(2026, 3, 9), prev.endDate)
        assertEquals(7, prev.dayCount)
    }

    @Test
    fun rangeForMonths_supportsOneTwoAndThreeMonths() {
        val oneMonth = UsageDateRange.forMonths(listOf(MonthKey(2026, 2)))
        assertNotNull(oneMonth)
        assertEquals(DateKey(2026, 2, 1), oneMonth!!.startDate)
        assertEquals(DateKey(2026, 2, 28), oneMonth.endDate)
        assertEquals(28, oneMonth.dayCount)

        val twoMonths = UsageDateRange.forMonths(listOf(MonthKey(2026, 3), MonthKey(2026, 4)))
        assertEquals(DateKey(2026, 3, 1), twoMonths!!.startDate)
        assertEquals(DateKey(2026, 4, 30), twoMonths.endDate)
        assertEquals(61, twoMonths.dayCount)

        val threeMonths = UsageDateRange.forMonths(
            listOf(MonthKey(2026, 1), MonthKey(2026, 3))
        )
        assertEquals(DateKey(2026, 1, 1), threeMonths!!.startDate)
        assertEquals(DateKey(2026, 3, 31), threeMonths.endDate)
        assertEquals(90, threeMonths.dayCount)
    }

    @Test
    fun weeksInMonth_clampsCleanlyInsideMonth() {
        val weeks = UsageRangeMath.weeksInMonth(MonthKey(2026, 3), startIsoDay = 6)
        assertTrue(weeks.size in 4..6)
        assertEquals(DateKey(2026, 3, 1), weeks.first().range.startDate)
        assertEquals(DateKey(2026, 3, 31), weeks.last().range.endDate)
        for (i in 0 until weeks.size - 1) {
            assertEquals(weeks[i].range.endDate.plusDays(1), weeks[i + 1].range.startDate)
        }
    }

    @Test
    fun bucketGranularity_scalesAutomaticallyWithRangeLength() {
        assertEquals(UsageBucketGranularity.DAILY, UsageRangeMath.bucketGranularity(7))
        assertEquals(UsageBucketGranularity.DAILY, UsageRangeMath.bucketGranularity(31))
        assertEquals(UsageBucketGranularity.WEEKLY, UsageRangeMath.bucketGranularity(60))
        assertEquals(UsageBucketGranularity.WEEKLY, UsageRangeMath.bucketGranularity(92))
        assertEquals(UsageBucketGranularity.MONTHLY, UsageRangeMath.bucketGranularity(180))
    }

    @Test
    fun buildChartBuckets_aggregatesMultiMonthRangeMonthly() {
        val range = UsageDateRange(DateKey(2026, 1, 1), DateKey(2026, 5, 31))
        val summaries = mapOf(
            "2026-01-10" to UsageDailySummaryEntity("2026-01-10", 3_600_000L, 10, 5, 900_000L, 2, "", "", 0L),
            "2026-03-05" to UsageDailySummaryEntity("2026-03-05", 7_200_000L, 20, 8, 1_200_000L, 3, "", "", 0L)
        )
        val buckets = UsageRangeMath.buildChartBuckets(range, summaries)
        assertEquals(5, buckets.size)
        assertEquals(3_600_000L, buckets[0].totalForegroundMs)
        assertEquals(0L, buckets[1].totalForegroundMs)
        assertEquals(7_200_000L, buckets[2].totalForegroundMs)
    }

    @Test
    fun calculateDelta_handlesZeroPreviousSafely() {
        val noPrev = UsageRangeMath.calculateDelta(5_000L, 0L)
        assertNull(noPrev.percentChange)
        assertEquals(5_000L, noPrev.diff)

        val drop = UsageRangeMath.calculateDelta(75L, 100L)
        assertEquals(-25, drop.percentChange)
        assertEquals(false, drop.isIncrease)
    }

    @Test
    fun aggregator_filtersSystemAppsDeduplicatesIntraAppAndSplitsHours() {
        val base = 1_700_000_000_000L
        val hour = 3_600_000L
        val min = 60_000L
        val boundaries = LongArray(25) { h -> base + h * hour }
        val bounds = DayBounds("2026-03-10", boundaries[0], boundaries[24], boundaries)

        val userApps = setOf("com.example.chat", "com.example.reader")
        val labels = mapOf("com.example.chat" to "المحادثة", "com.example.reader" to "القارئ")

        val events = listOf(
            // Screen on + unlock at 00:50
            RawUsageEvent(base + 50 * min, UsageEventAggregator.EVENT_SCREEN_INTERACTIVE, null),
            RawUsageEvent(base + 50 * min + 500, UsageEventAggregator.EVENT_KEYGUARD_HIDDEN, null),
            // Launch chat at 00:50 (crosses 01:00 boundary to 01:10 -> 20 min total: 10 in h0, 10 in h1)
            RawUsageEvent(base + 50 * min + 1000, UsageEventAggregator.EVENT_ACTIVITY_RESUMED, "com.example.chat"),
            // Intra-app activity resume (must NOT increment launchCount!)
            RawUsageEvent(base + 55 * min, UsageEventAggregator.EVENT_ACTIVITY_RESUMED, "com.example.chat"),
            // Background-only system service (must be ignored completely!)
            RawUsageEvent(base + 70 * min, UsageEventAggregator.EVENT_ACTIVITY_RESUMED, "com.android.systemservice"),
            // Screen off at 01:20
            RawUsageEvent(base + 80 * min, UsageEventAggregator.EVENT_SCREEN_NON_INTERACTIVE, null),
            // Second unlock + reader for 15 min
            RawUsageEvent(base + 2 * hour, UsageEventAggregator.EVENT_KEYGUARD_HIDDEN, null),
            RawUsageEvent(base + 2 * hour + 1000, UsageEventAggregator.EVENT_ACTIVITY_RESUMED, "com.example.reader"),
            RawUsageEvent(base + 2 * hour + 15 * min + 1000, UsageEventAggregator.EVENT_KEYGUARD_SHOWN, null)
        )

        val bundle = UsageEventAggregator.aggregateDay(
            events = events,
            dayBounds = bounds,
            userLaunchablePackages = userApps,
            appLabels = labels,
            nowMs = base + 12 * hour
        )

        assertEquals(2, bundle.summary.unlockCount)
        assertEquals(2, bundle.summary.sessionCount)
        assertEquals(2, bundle.apps.size) // systemservice excluded!

        val chat = bundle.apps.first { it.packageName == "com.example.chat" }
        assertEquals(1, chat.launchCount)
        val chatHourly = UsageRangeMath.parseHourlyLongs(chat.hourlyForegroundMsCsv)
        assertTrue("Hour 0 should have ~10m", chatHourly[0] in (9 * min)..(10 * min))
        assertTrue("Hour 1 should have ~10m", chatHourly[1] in (9 * min)..(10 * min))

        val reader = bundle.apps.first { it.packageName == "com.example.reader" }
        assertEquals(15 * min, reader.foregroundMs)
        assertEquals(1, reader.launchCount)
    }

    @Test
    fun aggregator_clampsMidnightSpanningSessionToDayBounds() {
        val base = 1_700_000_000_000L
        val hour = 3_600_000L
        val min = 60_000L
        val boundaries = LongArray(25) { h -> base + h * hour }
        val bounds = DayBounds("2026-03-11", boundaries[0], boundaries[24], boundaries)

        val events = listOf(
            // Started 20 minutes BEFORE midnight
            RawUsageEvent(base - 20 * min, UsageEventAggregator.EVENT_SCREEN_INTERACTIVE, null),
            RawUsageEvent(base - 19 * min, UsageEventAggregator.EVENT_ACTIVITY_RESUMED, "com.example.video"),
            // Ended 30 minutes AFTER midnight
            RawUsageEvent(base + 30 * min, UsageEventAggregator.EVENT_SCREEN_NON_INTERACTIVE, null)
        )

        val bundle = UsageEventAggregator.aggregateDay(
            events = events,
            dayBounds = bounds,
            userLaunchablePackages = setOf("com.example.video"),
            appLabels = mapOf("com.example.video" to "فيديو"),
            nowMs = base + 10 * hour
        )

        assertEquals(30 * min, bundle.summary.totalForegroundMs)
        assertEquals(1, bundle.summary.sessionCount)
        assertEquals(30 * min, bundle.sessions.first().durationMs)
    }

    @Test
    fun fallbackBundle_filtersUserAppsAndComputesTotal() {
        val bundle = UsageEventAggregator.buildFallbackDayBundle(
            dateIso = "2026-02-15",
            stats = listOf(
                FallbackAppStat("com.example.a", 120_000L, 5000L),
                FallbackAppStat("com.system.hidden", 999_000L, 6000L)
            ),
            userLaunchablePackages = setOf("com.example.a"),
            appLabels = mapOf("com.example.a" to "تطبيق أ"),
            nowMs = 10_000L
        )
        assertEquals(120_000L, bundle.summary.totalForegroundMs)
        assertEquals(1, bundle.apps.size)
        assertEquals("تطبيق أ", bundle.apps.first().appLabel)
    }
}
