package com.example

import com.example.cloud.CloudSyncCodec
import com.example.data.DayEntryEntity
import com.example.data.HabitEntity
import com.example.export.ExportBackupManager
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HabitBackupAndSyncCodecTest {

    @Test
    fun `backup habits round trip preserves timed range and recurrence fields`() {
        val original = listOf(
            HabitEntity(
                id = 10L,
                name = "Morning Run",
                type = "CHECK",
                iconKey = "run",
                colorHex = 0xFF2563EB,
                slotId = 2L,
                sortOrder = 3,
                active = true,
                createdAt = 1_765_000_000_000L,
                targetValue = null,
                numberPresetsCsv = "5,10,15,20,30",
                scope = "FROM_DATE",
                startDate = "2026-12-01",
                endDate = "2027-01-31",
                allDay = false,
                startMinutes = 420,
                endMinutes = 480,
                repeatType = "WEEKLY",
                repeatInterval = 2,
                repeatDaysMask = 0b0010101,
                repeatMonthlyMode = "NTH_WEEKDAY",
                repeatEndType = "AFTER_COUNT",
                repeatEndCount = 12,
                excludedDatesCsv = "2026-12-20"
            ),
            HabitEntity(
                id = 11L,
                name = "Read Book",
                type = "NUMBER",
                iconKey = "book",
                colorHex = 0xFF10B981,
                slotId = 3L,
                sortOrder = 4,
                active = true,
                createdAt = 1_765_000_001_000L,
                targetValue = 30.0,
                numberPresetsCsv = "10,20,30",
                scope = "FROM_DATE",
                startDate = "2026-12-01",
                endDate = null,
                allDay = true,
                startMinutes = null,
                endMinutes = null,
                repeatType = "DAILY",
                repeatInterval = 1,
                repeatDaysMask = 0,
                repeatMonthlyMode = "DAY_OF_MONTH",
                repeatEndType = "NEVER",
                repeatEndCount = null,
                excludedDatesCsv = ""
            )
        )

        val json = ExportBackupManager.habitsToJson(original)
        val restored = ExportBackupManager.parseHabits(json)

        assertEquals(2, restored.size)
        val timed = restored[0]
        assertFalse(timed.allDay)
        assertTrue(timed.hasTimedRange())
        assertEquals(420, timed.startMinutes)
        assertEquals(480, timed.endMinutes)
        assertEquals("WEEKLY", timed.repeatType)
        assertEquals(2, timed.repeatInterval)
        assertEquals(0b0010101, timed.repeatDaysMask)
        assertEquals("NTH_WEEKDAY", timed.repeatMonthlyMode)
        assertEquals("AFTER_COUNT", timed.repeatEndType)
        assertEquals(12, timed.repeatEndCount)
        assertEquals("2026-12-20", timed.excludedDatesCsv)
        assertEquals("2027-01-31", timed.endDate)

        val allDayHabit = restored[1]
        assertTrue(allDayHabit.allDay)
        assertFalse(allDayHabit.hasTimedRange())
        assertNull(allDayHabit.startMinutes)
        assertNull(allDayHabit.endMinutes)
        assertEquals("DAILY", allDayHabit.repeatType)
    }

    @Test
    fun `backup parseHabits handles legacy json and auto recovers valid timed range`() {
        val legacyArray = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("id", 1L)
                    put("name", "Legacy All Day")
                    put("slotId", 1L)
                    put("startDate", "2026-10-01")
                }
            )
            put(
                JSONObject().apply {
                    put("id", 2L)
                    put("name", "Corrupted All Day Flag")
                    put("slotId", 1L)
                    put("startDate", "2026-10-01")
                    put("allDay", true)
                    put("startMinutes", 540)
                    put("endMinutes", 600)
                }
            )
        }

        val parsed = ExportBackupManager.parseHabits(legacyArray)
        assertEquals(2, parsed.size)

        assertTrue(parsed[0].allDay)
        assertNull(parsed[0].startMinutes)
        assertNull(parsed[0].endMinutes)
        assertNull(parsed[0].repeatType)
        assertEquals(1, parsed[0].repeatInterval)

        assertFalse(parsed[1].allDay)
        assertTrue(parsed[1].hasTimedRange())
        assertEquals(540, parsed[1].startMinutes)
        assertEquals(600, parsed[1].endMinutes)
    }

    @Test
    fun `backup entries round trip preserves missed flag`() {
        val original = listOf(
            DayEntryEntity(
                date = "2026-12-24",
                habitId = 10L,
                done = false,
                numberValue = null,
                missed = true,
                updatedAt = 1_765_000_000_000L
            )
        )
        val restored = ExportBackupManager.parseEntries(ExportBackupManager.entriesToJson(original))
        assertEquals(1, restored.size)
        assertTrue(restored[0].missed)
        assertFalse(restored[0].done)
    }

    @Test
    fun `cloud sync codec preserves timed habit and enforces valid range over allDay`() {
        val original = HabitEntity(
            id = 5L,
            name = "Deep Work",
            slotId = 1L,
            startDate = "2026-12-01",
            allDay = false,
            startMinutes = 600,
            endMinutes = 720,
            repeatType = "WEEKLY",
            repeatInterval = 1,
            repeatDaysMask = 0b0011111,
            excludedDatesCsv = "2026-12-25"
        )
        val encoded = CloudSyncCodec.encodeHabit(original, slotSyncId = "slot_sync_1")
        val decoded = CloudSyncCodec.decodeHabit(encoded, slotId = 9L, existingId = 5L)

        assertFalse(decoded.allDay)
        assertTrue(decoded.hasTimedRange())
        assertEquals(600, decoded.startMinutes)
        assertEquals(720, decoded.endMinutes)
        assertEquals("WEEKLY", decoded.repeatType)
        assertEquals(0b0011111, decoded.repeatDaysMask)
        assertEquals("2026-12-25", decoded.excludedDatesCsv)
        assertEquals(9L, decoded.slotId)

        val corruptedJson = JSONObject(encoded).apply {
            put("allDay", true)
        }.toString()
        val recovered = CloudSyncCodec.decodeHabit(corruptedJson, slotId = 9L, existingId = 5L)
        assertFalse(recovered.allDay)
        assertTrue(recovered.hasTimedRange())
    }
}
