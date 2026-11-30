package com.example

import com.example.alarm.AlarmScheduler
import com.example.data.AppLanguage
import com.example.data.AppSettings
import com.example.data.DayEntryEntity
import com.example.data.DisplayScalePreset
import com.example.data.DisplayScaleResolver
import com.example.data.FreezeMode
import com.example.data.HabitEntity
import com.example.data.HabitScope
import com.example.data.HabitType
import com.example.data.ReminderEntity
import com.example.data.ScreenSizeTier
import com.example.data.SlotEntity
import com.example.data.StreakFreezeEntity
import com.example.data.UiVisibilitySettings
import com.example.localization.stringsFor
import com.example.stats.StatsEngine
import com.example.streak.FlameLevel
import com.example.streak.FlameStatus
import com.example.streak.StreakEngine
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdatyCoreUnitTest {

    private fun sampleHabit(
        id: Long = 1L,
        slotId: Long = 1L,
        type: HabitType = HabitType.CHECK,
        target: Double? = null
    ) = HabitEntity(
        id = id,
        name = "Test Habit $id",
        type = type.name,
        iconKey = "star",
        colorHex = 0xFFFF6B35,
        slotId = slotId,
        sortOrder = 0,
        active = true,
        createdAt = 0L,
        targetValue = target,
        numberPresetsCsv = "5,10,15",
        scope = HabitScope.FROM_DATE.name,
        startDate = "2025-01-01",
        endDate = null
    )

    @Test
    fun `streak engine bridges frozen gap and enters melting state on resume`() {
        val habit = sampleHabit(id = 10L)
        val day1 = DateKey(2025, 5, 1)
        val day2 = DateKey(2025, 5, 2)
        val day3Frozen = DateKey(2025, 5, 3)
        val day4Resume = DateKey(2025, 5, 4)

        val entries = mapOf(
            day1.toIsoString() to mapOf(10L to DayEntryEntity(day1.toIsoString(), 10L, done = true)),
            day2.toIsoString() to mapOf(10L to DayEntryEntity(day2.toIsoString(), 10L, done = true)),
            day4Resume.toIsoString() to mapOf(10L to DayEntryEntity(day4Resume.toIsoString(), 10L, done = true))
        )
        val freezes = listOf(StreakFreezeEntity(day3Frozen.toIsoString(), 10L, createdAt = 0L))

        val info = StreakEngine.computeHabitStreakInfo(
            habit = habit,
            entriesByDate = entries,
            freezes = freezes,
            referenceDate = day4Resume
        )

        assertEquals(3, info.currentStreak)
        assertEquals(3, info.longestStreak)
        assertEquals(FlameLevel.SPARK, info.level)
        assertEquals(FlameStatus.MELTING, info.status)
        assertEquals(3, info.milestoneToday)
    }

    @Test
    fun `streak engine computes hybrid freeze budget with perfect days bonus`() {
        val h1 = sampleHabit(id = 1L)
        val month = MonthKey(2025, 2)
        val entries = (1..6).associate { day ->
            val iso = DateKey(2025, 2, day).toIsoString()
            iso to mapOf(1L to DayEntryEntity(iso, 1L, done = true))
        }
        val used = listOf(StreakFreezeEntity("2025-02-07", 1L, 0L))

        val budget = StreakEngine.computeFreezeBudget(
            monthKey = month,
            habits = listOf(h1),
            entriesByDate = entries,
            freezes = used,
            freezeMode = FreezeMode.HYBRID
        )

        // 6 perfect days -> 2 earned + 2 base = 4 allowed; 1 used -> 3 remaining
        assertEquals(6, budget.perfectDaysThisMonth)
        assertEquals(2, budget.earnedFromPerfectDays)
        assertEquals(4, budget.totalAllowed)
        assertEquals(1, budget.usedThisMonth)
        assertEquals(3, budget.remaining)
    }

    @Test
    fun `stats engine calculates monthly completion rate and plain conclusions`() {
        val slots = listOf(
            SlotEntity(id = 1L, name = "Morning", timeMinutes = 420, sortOrder = 0, defaultKey = "morning"),
            SlotEntity(id = 2L, name = "Night", timeMinutes = 1260, sortOrder = 1, defaultKey = "night")
        )
        val hMorning = sampleHabit(id = 1L, slotId = 1L)
        val hNight = sampleHabit(id = 2L, slotId = 2L)
        val month = MonthKey(2025, 3)

        val entries = month.allDates().associate { d ->
            val iso = d.toIsoString()
            iso to mapOf(
                1L to DayEntryEntity(iso, 1L, done = true),
                2L to DayEntryEntity(iso, 2L, done = d.day <= 10)
            )
        }

        val reportAr = StatsEngine.computeMonthStats(
            monthKey = month,
            slots = slots,
            habits = listOf(hMorning, hNight),
            entriesByDate = entries,
            notesByDate = emptyMap(),
            voiceNotesByDate = emptyMap(),
            goals = emptyList(),
            freezes = emptyList(),
            startIsoDay = 6,
            strings = stringsFor(AppLanguage.AR)
        )

        assertEquals(31, reportAr.activeDaysCount)
        assertEquals(10, reportAr.perfectDaysCount)
        assertTrue(reportAr.overallRate > 0.6f)
        assertTrue(reportAr.conclusions.isNotEmpty())
        assertEquals(1.0f, reportAr.slotStats.first { it.slot.id == 1L }.rate, 0.001f)
        assertTrue(reportAr.slotStats.first { it.slot.id == 2L }.rate < 0.4f)
    }

    @Test
    fun `date grid helper builds valid month grids for both Saturday and Monday week starts`() {
        val month = MonthKey(2026, 4)
        val arGrid = DateGridHelper.buildMonthGrid(month, startIsoDay = 6)
        val deGrid = DateGridHelper.buildMonthGrid(month, startIsoDay = 1)

        assertTrue(arGrid.size in 4..6)
        assertTrue(deGrid.size in 4..6)
        assertTrue(arGrid.all { it.days.size == 7 })
        assertTrue(deGrid.all { it.days.size == 7 })
        assertEquals(6, arGrid.first().days.first().isoDayOfWeek())
        assertEquals(1, deGrid.first().days.first().isoDayOfWeek())
    }

    @Test
    fun `alarm scheduler always schedules strictly in the future`() {
        val now = 1_750_000_000_000L
        val next = AlarmScheduler.computeNextTriggerMillis(
            timeMinutes = 8 * 60,
            daysMask = ReminderEntity.ALL_DAYS_MASK,
            nowMillis = now,
            minAdvanceMillis = 60_000L
        )
        assertNotNull(next)
        assertTrue(next!! > now + 60_000L)
    }

    @Test
    fun `flexible goals date helpers compute quarters, years, and countdown days accurately`() {
        val nov = DateKey(2026, 11, 21)
        assertEquals(4, nov.quarterNumber())
        assertEquals("2026-Q4", nov.toQuarterKey())
        assertEquals("2026", nov.toYearKey())

        assertEquals("2027-Q1", DateGridHelper.shiftQuarterKey("2026-Q4", 1))
        assertEquals("2026-Q3", DateGridHelper.shiftQuarterKey("2026-Q4", -1))
        assertEquals("2025-Q4", DateGridHelper.shiftQuarterKey("2026-Q1", -1))
        assertEquals("2027", DateGridHelper.shiftYearKey("2026", 1))
        assertEquals("2025", DateGridHelper.shiftYearKey("2026", -1))

        assertEquals(14, nov.daysUntil(nov.plusDays(14)))
        assertEquals(-5, nov.daysUntil(nov.plusDays(-5)))
        assertEquals(0, nov.daysUntil(nov))
    }

    @Test
    fun `display scale resolver auto detects screen tiers and clamps custom scales safely`() {
        val narrow = DisplayScaleResolver.resolve(340f, AppSettings(displayScalePreset = DisplayScalePreset.AUTO))
        assertEquals(ScreenSizeTier.NARROW_PHONE, narrow.screenTier)
        assertEquals(0.92f, narrow.uiScale, 0.001f)
        assertEquals(0.95f, narrow.fontScale, 0.001f)

        val standard = DisplayScaleResolver.resolve(390f, AppSettings(displayScalePreset = DisplayScalePreset.AUTO))
        assertEquals(ScreenSizeTier.STANDARD_PHONE, standard.screenTier)
        assertEquals(1.00f, standard.uiScale, 0.001f)
        assertEquals(1.00f, standard.fontScale, 0.001f)

        val large = DisplayScaleResolver.resolve(460f, AppSettings(displayScalePreset = DisplayScalePreset.AUTO))
        assertEquals(ScreenSizeTier.LARGE_PHONE, large.screenTier)
        assertTrue(large.uiScale > 1.0f)

        val tablet = DisplayScaleResolver.resolve(720f, AppSettings(displayScalePreset = DisplayScalePreset.AUTO))
        assertEquals(ScreenSizeTier.TABLET, tablet.screenTier)
        assertEquals(1.12f, tablet.uiScale, 0.001f)

        val lowVision = DisplayScaleResolver.resolve(390f, AppSettings(displayScalePreset = DisplayScalePreset.LOW_VISION))
        assertEquals(1.20f, lowVision.uiScale, 0.001f)
        assertEquals(1.40f, lowVision.fontScale, 0.001f)

        val clamped = DisplayScaleResolver.resolve(
            390f,
            AppSettings(
                displayScalePreset = DisplayScalePreset.CUSTOM,
                customUiScale = 5.0f,
                customFontScale = 0.1f
            )
        )
        assertEquals(DisplayScaleResolver.MAX_UI_SCALE, clamped.uiScale, 0.001f)
        assertEquals(DisplayScaleResolver.MIN_FONT_SCALE, clamped.fontScale, 0.001f)
    }

    @Test
    fun `ui visibility settings default to compact clean layout and detect all visible`() {
        val defaults = UiVisibilitySettings()
        assertFalse(defaults.showDayHeroCard)
        assertFalse(defaults.showMascotCard)
        assertFalse(defaults.showStreaksAndFreezes)
        assertTrue(defaults.showGoalsSection)
        assertFalse(defaults.allVisible)

        val fullVisible = defaults.copy(
            showDayHeroCard = true,
            showMascotCard = true,
            showStreaksAndFreezes = true
        )
        assertTrue(fullVisible.allVisible)
    }

    @Test
    fun `clock math computes next alarm trigger and skipNext accurately`() {
        val now = 1_750_000_000_000L
        val baseAlarm = com.example.data.ClockAlarmEntity(
            timeMinutes = 7 * 60 + 30,
            daysOfWeekMask = ReminderEntity.ALL_DAYS_MASK,
            enabled = true,
            skipNext = false
        )
        val normalTrigger = com.example.clock.ClockMath.computeNextClockAlarmTriggerMillis(
            alarm = baseAlarm,
            nowMillis = now
        )
        val skippedTrigger = com.example.clock.ClockMath.computeNextClockAlarmTriggerMillis(
            alarm = baseAlarm.copy(skipNext = true),
            nowMillis = now
        )

        assertNotNull(normalTrigger)
        assertNotNull(skippedTrigger)
        assertTrue(normalTrigger!! > now)
        assertTrue(skippedTrigger!! > normalTrigger)
        assertEquals(24 * 3600_000L, skippedTrigger - normalTrigger)
    }

    @Test
    fun `clock math formats stopwatch, timer, and identifies fastest and slowest laps`() {
        assertEquals("01:05.42", com.example.clock.ClockMath.formatStopwatchMs(65_420L))
        assertEquals("05:00", com.example.clock.ClockMath.formatTimerMs(300_000L))

        val laps = listOf(
            com.example.data.StopwatchLap(lapNumber = 1, lapSplitMs = 12_000L, totalElapsedMs = 12_000L),
            com.example.data.StopwatchLap(lapNumber = 2, lapSplitMs = 9_500L, totalElapsedMs = 21_500L),
            com.example.data.StopwatchLap(lapNumber = 3, lapSplitMs = 15_200L, totalElapsedMs = 36_700L)
        )
        val (fastest, slowest) = com.example.clock.ClockMath.findFastestAndSlowestLap(laps)
        assertEquals(2, fastest)
        assertEquals(3, slowest)
    }

    @Test
    fun `world city catalog searches offline cities and computes 24h snapshot`() {
        val cairoMatches = com.example.clock.WorldCityCatalog.search("القاهرة")
        assertTrue(cairoMatches.isNotEmpty())
        val snapshot = com.example.clock.WorldCityCatalog.computeSnapshot("Africa/Cairo", 1_750_000_000_000L)
        assertEquals(5, snapshot.time24h.length)
        assertTrue(snapshot.utcOffsetLabel.startsWith("UTC"))
    }

    @Test
    fun `timer entity stores custom voice recording sound and calculates effective remaining time`() {
        val now = 1_750_000_000_000L
        val timer = com.example.data.TimerEntity(
            id = 7L,
            label = "مذاكرة",
            totalDurationMs = 15 * 60_000L,
            remainingMs = 15 * 60_000L,
            endAtEpochMs = now + 10 * 60_000L,
            isRunning = true,
            soundType = com.example.data.AlarmSoundType.RECORDING.name,
            soundUri = "/data/user/0/com.example/files/alarm_audio/timer_voice.m4a"
        )
        assertEquals(com.example.data.AlarmSoundType.RECORDING, timer.soundTypeEnum())
        assertEquals(10 * 60_000L, timer.effectiveRemainingMs(now))
        assertEquals(com.example.ui.clock.ClockSubTab.TIMER, com.example.ui.clock.ClockSubTab.entries.first())
    }
}
