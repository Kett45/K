package com.example

import com.example.cloud.CloudDeduplicator
import com.example.data.DayEntryEntity
import com.example.data.HabitEntity
import com.example.data.ReminderEntity
import com.example.data.SlotEntity
import com.example.ui.components.CalendarGridMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeduplicationAndCalendarTest {

    @Test
    fun slotSignature_andDeterministicSyncId_groupDefaultsAndCustomSlots() {
        val s1 = SlotEntity(id = 1, name = "Tagesbeginn", timeMinutes = 420, sortOrder = 0, defaultKey = "start")
        val s2 = SlotEntity(id = 2, name = "Morning", timeMinutes = 450, sortOrder = 1, defaultKey = "START")
        val c1 = SlotEntity(id = 3, name = "  Abend  Routine ", timeMinutes = 1200, sortOrder = 2, defaultKey = null)
        val c2 = SlotEntity(id = 4, name = "abend routine", timeMinutes = 1200, sortOrder = 3, defaultKey = null)

        assertEquals(CloudDeduplicator.slotSignature(s1), CloudDeduplicator.slotSignature(s2))
        assertEquals("slot_default_start", CloudDeduplicator.deterministicSlotSyncId(s1))
        assertEquals("slot_default_midday", CloudDeduplicator.deterministicSlotSyncId(SlotEntity(id = 5, name = "Mittag", timeMinutes = 720, sortOrder = 1, defaultKey = "midday")))
        assertEquals("slot_default_end", CloudDeduplicator.deterministicSlotSyncId(SlotEntity(id = 6, name = "Tagesende", timeMinutes = 1140, sortOrder = 2, defaultKey = "end")))
        assertNull(CloudDeduplicator.deterministicSlotSyncId(c1))
        assertEquals(CloudDeduplicator.slotSignature(c1), CloudDeduplicator.slotSignature(c2))
    }

    @Test
    fun habitSignature_ignoresSlotAndCreatedAt_distinguishesRecurrence() {
        val h1 = HabitEntity(
            id = 1, name = "  Brot=Bibel=lessen ", slotId = 1, createdAt = 100L,
            startDate = "2026-12-20", repeatType = "DAILY", endDate = null
        )
        val h2 = HabitEntity(
            id = 9, name = "brot=bibel=lessen", slotId = 2, createdAt = 999L,
            startDate = "2026-12-20", repeatType = "DAILY", endDate = null
        )
        val h3 = h1.copy(id = 10, endDate = "2027-02-15")

        assertEquals(CloudDeduplicator.habitSignature(h1), CloudDeduplicator.habitSignature(h2))
        assertTrue(CloudDeduplicator.habitSignature(h1) != CloudDeduplicator.habitSignature(h3))
    }

    @Test
    fun mergeDayEntries_preservesDoneHigherValueAndClearsMissed() {
        val winner = DayEntryEntity(date = "2026-12-30", habitId = 10, done = false, numberValue = 3.0, missed = true, updatedAt = 200L)
        val loser = DayEntryEntity(date = "2026-12-30", habitId = 99, done = true, numberValue = 1.5, missed = false, updatedAt = 150L)

        val merged = CloudDeduplicator.mergeDayEntries(winner, loser, targetHabitId = 10)
        assertEquals(10L, merged.habitId)
        assertTrue(merged.done)
        assertEquals(3.0, merged.numberValue ?: 0.0, 0.0001)
        assertFalse(merged.missed)
        assertEquals(200L, merged.updatedAt)

        val loserNewerMissed = DayEntryEntity(date = "2026-12-30", habitId = 99, done = false, numberValue = 5.0, missed = true, updatedAt = 300L)
        val winnerUndone = DayEntryEntity(date = "2026-12-30", habitId = 10, done = false, numberValue = 2.0, missed = false, updatedAt = 100L)
        val merged2 = CloudDeduplicator.mergeDayEntries(winnerUndone, loserNewerMissed, targetHabitId = 10)
        assertFalse(merged2.done)
        assertTrue(merged2.missed)
        assertEquals(5.0, merged2.numberValue ?: 0.0, 0.0001)
        assertEquals(300L, merged2.updatedAt)
    }

    @Test
    fun pickWinnerIndex_prefersSyncedThenPriorityThenOlderThenLowerId() {
        data class FakeRow(val id: Long, val synced: Boolean, val active: Boolean, val created: Long)

        val rows = listOf(
            FakeRow(id = 1, synced = false, active = true, created = 10L),
            FakeRow(id = 2, synced = true, active = false, created = 500L),
            FakeRow(id = 3, synced = true, active = true, created = 300L),
            FakeRow(id = 4, synced = true, active = true, created = 200L)
        )
        val winnerIdx = CloudDeduplicator.pickWinnerIndex(
            items = rows,
            isSynced = { it.synced },
            priorityFlag = { it.active },
            createdAt = { it.created },
            localId = { it.id }
        )
        assertEquals(3, winnerIdx)
    }

    @Test
    fun calendarGridMath_placesReminderOnlyHabitAtAlarmHour_andKeepsUnscheduledAllDay() {
        val bible = HabitEntity(id = 1, name = "Brot=Bibel=lessen", slotId = 1, startDate = "2026-12-01", allDay = true)
        val unscheduled = HabitEntity(id = 2, name = "Journal", slotId = 1, startDate = "2026-12-01", allDay = true)
        val timed = HabitEntity(
            id = 3, name = "Prüfung ECL", slotId = 1, startDate = "2026-12-01",
            allDay = false, startMinutes = 9 * 60, endMinutes = 11 * 60
        )

        val reminders = mapOf(
            1L to listOf(
                ReminderEntity(id = 10, habitId = 1, timeMinutes = 8 * 60, enabled = true, daysOfWeekMask = ReminderEntity.ALL_DAYS_MASK),
                ReminderEntity(id = 11, habitId = 1, timeMinutes = 6 * 60 + 30, enabled = true, daysOfWeekMask = ReminderEntity.ALL_DAYS_MASK)
            )
        )

        val (allDay, scheduled) = CalendarGridMath.partitionDayHabits(
            applicableHabits = listOf(bible, unscheduled, timed),
            isoDayOfWeek = 3,
            remindersByHabitId = reminders
        )

        assertEquals(listOf(unscheduled.id), allDay.map { it.id })
        assertEquals(2, scheduled.size)
        // Sorted by startMin: bible (06:30 reminder-only) then timed (09:00)
        assertEquals(1L, scheduled[0].habit.id)
        assertTrue(scheduled[0].isReminderOnly)
        assertEquals(6 * 60 + 30, scheduled[0].startMin)
        assertEquals(7 * 60, scheduled[0].endMin)
        assertEquals(3L, scheduled[1].habit.id)
        assertFalse(scheduled[1].isReminderOnly)
    }

    @Test
    fun calendarGridMath_zoomClampSwipeAndAnchorMath() {
        assertEquals(CalendarGridMath.MIN_HOUR_HEIGHT_DP, CalendarGridMath.clampHourHeightDp(5f), 0.001f)
        assertEquals(CalendarGridMath.MAX_HOUR_HEIGHT_DP, CalendarGridMath.clampHourHeightDp(250f), 0.001f)
        assertEquals(60f, CalendarGridMath.clampHourHeightDp(Float.NaN), 0.001f)

        assertEquals(1, CalendarGridMath.computeSwipeDayStep(1))
        assertEquals(3, CalendarGridMath.computeSwipeDayStep(3))
        assertEquals(7, CalendarGridMath.computeSwipeDayStep(7))

        assertTrue(CalendarGridMath.shouldTriggerHorizontalSwipe(-120f, 30f, 80f))
        assertFalse(CalendarGridMath.shouldTriggerHorizontalSwipe(-120f, 100f, 80f))
        assertFalse(CalendarGridMath.shouldTriggerHorizontalSwipe(-50f, 0f, 80f))

        assertEquals(1, CalendarGridMath.resolveSwipeShiftDirection(-100f, isRtl = false))
        assertEquals(-1, CalendarGridMath.resolveSwipeShiftDirection(100f, isRtl = false))
        assertEquals(1, CalendarGridMath.resolveSwipeShiftDirection(100f, isRtl = true))
        assertEquals(-1, CalendarGridMath.resolveSwipeShiftDirection(-100f, isRtl = true))

        // Doubling hour height around midpoint Y=200 with scroll=300:
        // contentY = 500 -> newContentY = 1000 -> newScroll = 800
        val anchored = CalendarGridMath.computeAnchoredScrollPx(
            currentScrollPx = 300,
            touchMidYInViewportPx = 200f,
            oldHourHeightPx = 60f,
            newHourHeightPx = 120f,
            maxScrollPx = 2000
        )
        assertEquals(800, anchored)
    }
}
