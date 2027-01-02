package com.example

import com.example.data.AppSettings
import com.example.util.DateKey
import com.example.wellbeing.DayBounds
import com.example.wellbeing.RawUsageEvent
import com.example.wellbeing.SleepAnalyticsMath
import com.example.wellbeing.SleepNightStatus
import com.example.wellbeing.UsageDailySummaryEntity
import com.example.wellbeing.UsageDateRange
import com.example.wellbeing.UsageEventAggregator
import com.example.wellbeing.UsageRangeMath
import com.example.wellbeing.UsageSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SleepAndUnlockAnalyticsTest {

    private fun buildDayBounds(date: DateKey): DayBounds {
        val cal = Calendar.getInstance().apply {
            clear()
            set(date.year, date.month - 1, date.day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = cal.timeInMillis
        val boundaries = LongArray(25) { h -> startMs + h * 3_600_000L }
        return DayBounds(
            dateIso = date.toIsoString(),
            startMs = startMs,
            endMs = boundaries[24],
            hourBoundariesMs = boundaries
        )
    }

    private fun millisAt(date: DateKey, hour: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            clear()
            set(date.year, date.month - 1, date.day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun unlockCountFallsBackToScreenWakesWhenKeyguardSuppressed() {
        val day = DateKey(2026, 12, 30)
        val bounds = buildDayBounds(day)
        val events = mutableListOf<RawUsageEvent>()

        // Simulate 10 distinct phone wake/sleep cycles, but OEM only emits KEYGUARD_HIDDEN once.
        for (i in 0 until 10) {
            val baseMs = bounds.startMs + (8 + i) * 3_600_000L
            events.add(RawUsageEvent(baseMs, UsageEventAggregator.EVENT_SCREEN_INTERACTIVE, null))
            if (i == 0) {
                events.add(RawUsageEvent(baseMs + 500L, UsageEventAggregator.EVENT_KEYGUARD_HIDDEN, null))
            }
            events.add(RawUsageEvent(baseMs + 1_000L, UsageEventAggregator.EVENT_ACTIVITY_RESUMED, "com.test.app"))
            events.add(RawUsageEvent(baseMs + 60_000L, UsageEventAggregator.EVENT_ACTIVITY_PAUSED, "com.test.app"))
            events.add(RawUsageEvent(baseMs + 61_000L, UsageEventAggregator.EVENT_SCREEN_NON_INTERACTIVE, null))
        }

        val bundle = UsageEventAggregator.aggregateDay(
            events = events,
            dayBounds = bounds,
            userLaunchablePackages = setOf("com.test.app"),
            appLabels = mapOf("com.test.app" to "TestApp"),
            nowMs = bounds.endMs
        )

        assertEquals(10, bundle.summary.unlockCount)
        assertEquals(10, bundle.summary.sessionCount)
    }

    @Test
    fun unlockCountPrefersKeyguardWhenEmittedReliably() {
        val day = DateKey(2026, 12, 30)
        val bounds = buildDayBounds(day)
        val events = mutableListOf<RawUsageEvent>()

        for (i in 0 until 6) {
            val baseMs = bounds.startMs + (9 + i) * 3_600_000L
            events.add(RawUsageEvent(baseMs, UsageEventAggregator.EVENT_SCREEN_INTERACTIVE, null))
            if (i < 4) {
                events.add(RawUsageEvent(baseMs + 500L, UsageEventAggregator.EVENT_KEYGUARD_HIDDEN, null))
            }
            events.add(RawUsageEvent(baseMs + 30_000L, UsageEventAggregator.EVENT_SCREEN_NON_INTERACTIVE, null))
        }

        val bundle = UsageEventAggregator.aggregateDay(
            events = events,
            dayBounds = bounds,
            userLaunchablePackages = emptySet(),
            appLabels = emptyMap(),
            nowMs = bounds.endMs
        )

        // 4 * 4 >= 6, so reliable keyguard count (4) is preserved
        assertEquals(4, bundle.summary.unlockCount)
    }

    @Test
    fun circularMinuteHelpersHandleMidnightWrap() {
        assertEquals(60, SleepAnalyticsMath.circularMinuteDiff(30, 23 * 60 + 30))
        assertEquals(-60, SleepAnalyticsMath.circularMinuteDiff(23 * 60 + 30, 30))
        assertEquals(0, SleepAnalyticsMath.circularMeanMinutes(listOf(23 * 60 + 30, 30)))
        assertEquals(450, SleepAnalyticsMath.targetDurationMinutes(23 * 60, 6 * 60 + 30))
    }

    @Test
    fun sleepAnalyzerDetectsOvernightSessionGapAndOptimalStatus() {
        val prev = DateKey(2026, 12, 29)
        val wake = DateKey(2026, 12, 30)
        val sessions = listOf(
            UsageSessionEntity(
                dateIso = prev.toIsoString(),
                startTimeMs = millisAt(prev, 22, 30),
                endTimeMs = millisAt(prev, 23, 0),
                durationMs = 30L * 60_000L,
                primaryPackageName = "com.app",
                primaryAppLabel = "App"
            ),
            UsageSessionEntity(
                dateIso = wake.toIsoString(),
                startTimeMs = millisAt(wake, 6, 30),
                endTimeMs = millisAt(wake, 6, 45),
                durationMs = 15L * 60_000L,
                primaryPackageName = "com.app",
                primaryAppLabel = "App"
            )
        )

        val settings = AppSettings(
            defaultSleepMinutes = 23 * 60,
            defaultWakeMinutes = 6 * 60 + 30
        )
        val summary = SleepAnalyticsMath.analyzeRange(
            range = UsageDateRange.singleDay(wake),
            sessions = sessions,
            summariesByDate = emptyMap(),
            settings = settings
        )

        assertEquals(1, summary.nights.size)
        val night = summary.nights.first()
        assertTrue(night.isFromSessions)
        assertEquals(7L * 3_600_000L + 30L * 60_000L, night.estimatedDurationMs)
        assertEquals(0, night.bedtimeDeviationMinutes)
        assertEquals(0L, night.lateNightScreenMs)
        assertEquals(SleepNightStatus.OPTIMAL, night.status)
    }

    @Test
    fun sleepAnalyzerFallsBackToHourlySummariesWhenSessionsMissing() {
        val prev = DateKey(2026, 12, 29)
        val wake = DateKey(2026, 12, 30)
        val prevHours = LongArray(24) { if (it in 20..22) 15L * 60_000L else 0L }
        val wakeHours = LongArray(24) { if (it in 7..12) 20L * 60_000L else 0L }
        val map = mapOf(
            prev.toIsoString() to UsageDailySummaryEntity(
                dateIso = prev.toIsoString(),
                totalForegroundMs = 45L * 60_000L,
                unlockCount = 5,
                sessionCount = 5,
                longestSessionMs = 15L * 60_000L,
                uniqueAppsCount = 2,
                hourlyForegroundMsCsv = UsageRangeMath.encodeLongsCsv(prevHours),
                hourlyUnlocksCsv = "",
                lastUpdatedMs = 0L
            ),
            wake.toIsoString() to UsageDailySummaryEntity(
                dateIso = wake.toIsoString(),
                totalForegroundMs = 120L * 60_000L,
                unlockCount = 10,
                sessionCount = 10,
                longestSessionMs = 20L * 60_000L,
                uniqueAppsCount = 3,
                hourlyForegroundMsCsv = UsageRangeMath.encodeLongsCsv(wakeHours),
                hourlyUnlocksCsv = "",
                lastUpdatedMs = 0L
            )
        )

        val summary = SleepAnalyticsMath.analyzeRange(
            range = UsageDateRange.singleDay(wake),
            sessions = emptyList(),
            summariesByDate = map,
            settings = AppSettings(defaultSleepMinutes = 23 * 60, defaultWakeMinutes = 6 * 60 + 30)
        )

        assertEquals(1, summary.nights.size)
        val night = summary.nights.first()
        assertTrue(!night.isFromSessions)
        assertEquals(8L * 3_600_000L, night.estimatedDurationMs)
    }
}
