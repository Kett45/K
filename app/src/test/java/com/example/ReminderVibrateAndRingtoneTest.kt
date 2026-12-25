package com.example

import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.RingtonePickerHelper
import com.example.cloud.CloudSyncCodec
import com.example.data.AdatyDatabase
import com.example.data.HabitEntity
import com.example.data.ReminderEntity
import com.example.data.SlotEntity
import com.example.export.ExportBackupManager
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderVibrateAndRingtoneTest {

    @Test
    fun `migration 11 to 12 adds vibrate column defaulting to 1`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(11) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE `reminders` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `habitId` INTEGER NOT NULL,
                                `timeMinutes` INTEGER NOT NULL,
                                `daysOfWeekMask` INTEGER NOT NULL,
                                `enabled` INTEGER NOT NULL,
                                `soundType` TEXT NOT NULL,
                                `soundUri` TEXT,
                                `backgroundImageUri` TEXT,
                                `snoozeMinutes` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            "INSERT INTO `reminders` (habitId, timeMinutes, daysOfWeekMask, enabled, soundType, snoozeMinutes) VALUES (1, 480, 127, 1, 'SYSTEM', 10)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            AdatyDatabase.MIGRATION_11_12.migrate(db)
            db.query("SELECT vibrate FROM reminders WHERE habitId = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun `room persists reminder vibrate false and true`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AdatyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val slotId = db.slotDao().insert(SlotEntity(name = "Morning", timeMinutes = 420, sortOrder = 0))
            val habitId = db.habitDao().insert(
                HabitEntity(name = "Stretch", slotId = slotId, startDate = "2026-12-24")
            )
            db.reminderDao().upsert(
                ReminderEntity(
                    habitId = habitId,
                    timeMinutes = 450,
                    vibrate = false,
                    soundType = "SYSTEM",
                    soundUri = "content://media/internal/audio/media/42"
                )
            )
            val loaded = db.reminderDao().getForHabit(habitId)
            assertNotNull(loaded)
            assertFalse(loaded!!.vibrate)
            assertEquals("content://media/internal/audio/media/42", loaded.soundUri)
        } finally {
            db.close()
        }
    }

    @Test
    fun `backup and cloud codec preserve reminder vibrate and default legacy to true`() {
        val reminders = listOf(
            ReminderEntity(
                id = 5L,
                habitId = 2L,
                timeMinutes = 510,
                vibrate = false,
                soundType = "SYSTEM",
                soundUri = "content://media/internal/audio/media/99"
            )
        )
        val restored = ExportBackupManager.parseReminders(
            ExportBackupManager.remindersToJson(reminders, emptyMap()),
            emptyMap()
        )
        assertEquals(1, restored.size)
        assertFalse(restored[0].vibrate)
        assertEquals("content://media/internal/audio/media/99", restored[0].soundUri)

        val legacyArr = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("id", 7L)
                    put("habitId", 2L)
                    put("timeMinutes", 540)
                }
            )
        }
        assertTrue(ExportBackupManager.parseReminders(legacyArr, emptyMap())[0].vibrate)

        val encoded = CloudSyncCodec.encodeReminder(reminders[0], habitSyncId = "h_sync_2")
        val decoded = CloudSyncCodec.decodeReminder(encoded, habitId = 2L, existingId = 5L)
        assertFalse(decoded.vibrate)
        assertEquals("content://media/internal/audio/media/99", decoded.soundUri)

        val legacySyncJson = JSONObject(encoded).apply { remove("vibrate") }.toString()
        assertTrue(CloudSyncCodec.decodeReminder(legacySyncJson, habitId = 2L, existingId = 5L).vibrate)
    }

    @Test
    fun `ringtone picker intent configures system alarm picker and extracts picked uri`() {
        val currentUri = "content://media/internal/audio/media/15"
        val intent = RingtonePickerHelper.buildRingtonePickerIntent(
            currentUriString = currentUri,
            title = "Systemton wählen"
        )
        assertEquals(RingtoneManager.ACTION_RINGTONE_PICKER, intent.action)
        assertEquals(
            RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE,
            intent.getIntExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, 0)
        )
        assertTrue(intent.getBooleanExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false))
        assertFalse(intent.getBooleanExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true))

        val resultIntent = Intent().apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri.parse(currentUri))
        }
        assertEquals(currentUri, RingtonePickerHelper.extractPickedRingtoneUri(resultIntent)?.toString())
    }
}
