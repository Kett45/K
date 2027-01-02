package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.AdatyFirestore
import com.example.cloud.isGoogleSignInConfigured
import com.example.data.AdatyDatabase
import com.example.data.MediaCloudStatus
import com.example.data.SyncEntityType
import com.example.data.SyncMetadataEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseAndCloudVerificationTest {

    @Test
    fun `migration 10 to 11 creates sync_metadata table and indices`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(10) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val supportDb = helper.writableDatabase
            AdatyDatabase.MIGRATION_10_11.migrate(supportDb)

            supportDb.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='sync_metadata'"
            ).use { cursor ->
                assertTrue("sync_metadata table must exist", cursor.moveToFirst())
            }

            val indexNames = mutableSetOf<String>()
            supportDb.query(
                "SELECT name FROM sqlite_master WHERE type='index' AND tbl_name='sync_metadata'"
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    indexNames.add(cursor.getString(0))
                }
            }
            assertTrue(indexNames.contains("index_sync_metadata_syncId"))
            assertTrue(indexNames.contains("index_sync_metadata_entityType_deleted"))
        } finally {
            helper.close()
        }
    }

    @Test
    fun `room sync_metadata dao upsert read delete works`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AdatyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.syncMetadataDao()
            val item = SyncMetadataEntity(
                entityType = SyncEntityType.HABIT,
                localKey = "42",
                syncId = "sync_habit_42",
                updatedAtMs = 1_700_000_000_000L,
                cloudStatus = MediaCloudStatus.READY.name
            )
            dao.upsert(item)

            val byLocal = dao.getByLocal(SyncEntityType.HABIT, "42")
            assertNotNull(byLocal)
            assertEquals("sync_habit_42", byLocal?.syncId)
            assertEquals(MediaCloudStatus.READY, byLocal?.statusEnum())

            val bySyncId = dao.getBySyncId("sync_habit_42")
            assertEquals("42", bySyncId?.localKey)

            dao.deleteByLocal(SyncEntityType.HABIT, "42")
            assertNull(dao.getByLocal(SyncEntityType.HABIT, "42"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `firebase configuration resources are present and valid`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue("Firestore DB ID must be configured", AdatyFirestore.isConfigured(context))
        assertTrue("Google Sign-In client ID must be configured", isGoogleSignInConfigured(context))
    }

    @Test
    fun `codec round-trips document and app_productivity payloads`() {
        val doc = com.example.data.DocumentEntity(
            id = 7L,
            title = "Weekly Review",
            content = "Notes body",
            category = "Work",
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_100_000L,
            pinned = true,
            repeatType = "WEEKLY",
            repeatInterval = 1,
            repeatDaysMask = 16,
            startDate = "2026-12-01",
            endDate = "2027-01-31",
            excludedDatesCsv = "2026-12-25"
        )
        val encodedDoc = com.example.cloud.CloudSyncCodec.encodeDocument(doc)
        val decodedDoc = com.example.cloud.CloudSyncCodec.decodeDocument(encodedDoc, existingId = 99L)
        assertEquals(99L, decodedDoc.id)
        assertEquals(doc.title, decodedDoc.title)
        assertEquals(doc.content, decodedDoc.content)
        assertEquals(doc.category, decodedDoc.category)
        assertEquals(doc.pinned, decodedDoc.pinned)
        assertEquals(doc.repeatType, decodedDoc.repeatType)
        assertEquals(doc.repeatDaysMask, decodedDoc.repeatDaysMask)
        assertEquals(doc.startDate, decodedDoc.startDate)
        assertEquals(doc.endDate, decodedDoc.endDate)
        assertEquals(doc.excludedDatesCsv, decodedDoc.excludedDatesCsv)

        val prod = com.example.wellbeing.AppProductivityEntity(
            packageName = "org.read.app",
            appLabel = "Reader",
            category = "PRODUCTIVE",
            updatedAtMs = 1_700_000_200_000L
        )
        val encodedProd = com.example.cloud.CloudSyncCodec.encodeAppProductivity(prod)
        val decodedProd = com.example.cloud.CloudSyncCodec.decodeAppProductivity(encodedProd)
        assertEquals(prod, decodedProd)
    }

    @Test
    fun `deduplicator merges duplicate documents and sweeps orphaned sync_metadata`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AdatyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val metaDao = db.syncMetadataDao()
            val d1 = db.documentDao().insert(
                com.example.data.DocumentEntity(title = "Plan", content = "Step 1", category = "Ops", pinned = true)
            )
            val d2 = db.documentDao().insert(
                com.example.data.DocumentEntity(title = "  plan ", content = "Step 1", category = "ops", pinned = false)
            )
            // Mark d2 as synced loser, plus add an orphan synced habit metadata row and orphan local-only goal metadata row
            metaDao.upsert(
                SyncMetadataEntity(
                    entityType = SyncEntityType.DOCUMENT,
                    localKey = d2.toString(),
                    syncId = "doc_loser",
                    updatedAtMs = 100L,
                    cloudStatus = MediaCloudStatus.SYNCED.name
                )
            )
            metaDao.upsert(
                SyncMetadataEntity(
                    entityType = SyncEntityType.HABIT,
                    localKey = "9999",
                    syncId = "habit_orphan_synced",
                    updatedAtMs = 200L,
                    cloudStatus = MediaCloudStatus.SYNCED.name
                )
            )
            metaDao.upsert(
                SyncMetadataEntity(
                    entityType = SyncEntityType.GOAL,
                    localKey = "8888",
                    syncId = "goal_orphan_local",
                    updatedAtMs = 200L,
                    cloudStatus = MediaCloudStatus.LOCAL_ONLY.name
                )
            )

            val report = com.example.cloud.CloudDeduplicator.deduplicateLocalDatabase(db)
            assertEquals(1, report.documentsMerged)
            assertEquals(2, report.orphansCleaned)
            assertEquals(1, db.documentDao().getAll().size)
            // Already-synced record (d2) wins to preserve its cloud syncId link
            assertEquals(d2, db.documentDao().getAll().first().id)

            // Synced orphan must become a tombstone so Firestore drops it too
            val orphanHabitMeta = metaDao.getBySyncId("habit_orphan_synced")
            assertNotNull(orphanHabitMeta)
            assertTrue(orphanHabitMeta!!.deleted)

            // Unsynced orphan must be purged immediately
            assertNull(metaDao.getBySyncId("goal_orphan_local"))

            // Undo/restore clears deleted flag and resets hash so it re-pushes
            val restoreTs = orphanHabitMeta.updatedAtMs + 500L
            com.example.data.SyncMetadataHelper.clearDeletedForSync(metaDao, SyncEntityType.HABIT, "9999", nowMs = restoreTs)
            val restoredMeta = metaDao.getBySyncId("habit_orphan_synced")
            assertEquals(false, restoredMeta?.deleted)
            assertNull(restoredMeta?.remoteSha256)
            assertEquals(restoreTs, restoredMeta?.updatedAtMs)
        } finally {
            db.close()
        }
    }

    @Test
    fun `device role policy promotes first device and links subsequent devices as secondary`() {
        val first = com.example.cloud.CloudDeviceRolePolicy.resolveRole(
            existingDevices = emptyList(),
            myDeviceId = "dev_a"
        )
        assertEquals(com.example.cloud.CloudDeviceRole.PRIMARY, first.myRole)
        assertEquals("dev_a", first.primaryDeviceId)

        val devicesWithPrimary = listOf(
            com.example.cloud.CloudDeviceInfo("dev_a", "Primary Phone", com.example.cloud.CloudDeviceRole.PRIMARY, 1000L, 2000L)
        )
        val second = com.example.cloud.CloudDeviceRolePolicy.resolveRole(
            existingDevices = devicesWithPrimary,
            myDeviceId = "dev_b"
        )
        assertEquals(com.example.cloud.CloudDeviceRole.SECONDARY, second.myRole)
        assertEquals("dev_a", second.primaryDeviceId)

        val primaryRejoin = com.example.cloud.CloudDeviceRolePolicy.resolveRole(
            existingDevices = devicesWithPrimary,
            myDeviceId = "dev_a"
        )
        assertEquals(com.example.cloud.CloudDeviceRole.PRIMARY, primaryRejoin.myRole)
        assertEquals("dev_a", primaryRejoin.primaryDeviceId)

        assertTrue(com.example.cloud.CloudDeviceRolePolicy.canPushAuthoritativeSessions(com.example.cloud.CloudDeviceRole.PRIMARY))
        assertEquals(false, com.example.cloud.CloudDeviceRolePolicy.canPushAuthoritativeSessions(com.example.cloud.CloudDeviceRole.SECONDARY))
        assertTrue(com.example.cloud.CloudDeviceRolePolicy.shouldAcceptRemoteSessions(com.example.cloud.CloudDeviceRole.SECONDARY))
        assertEquals(false, com.example.cloud.CloudDeviceRolePolicy.shouldAcceptRemoteSessions(com.example.cloud.CloudDeviceRole.PRIMARY))
    }

    @Test
    fun `codec round-trips usage day, movement day, movement settings, stopwatch and caps oversized payloads`() {
        val usageSummary = com.example.wellbeing.UsageDailySummaryEntity(
            dateIso = "2026-12-31",
            totalForegroundMs = 12_345_000L,
            unlockCount = 42,
            sessionCount = 18,
            longestSessionMs = 2_400_000L,
            uniqueAppsCount = 2,
            hourlyForegroundMsCsv = "100,200,300",
            hourlyUnlocksCsv = "1,2,3",
            lastUpdatedMs = 1_700_000_000_000L
        )
        val usageApps = listOf(
            com.example.wellbeing.UsageDailyAppEntity(
                dateIso = "2026-12-31",
                packageName = "org.reader.app",
                appLabel = "Reader",
                foregroundMs = 8_000_000L,
                launchCount = 9,
                lastUsedAtMs = 1_700_000_000_000L,
                hourlyForegroundMsCsv = "0,100"
            )
        )
        val usageSessions = listOf(
            com.example.wellbeing.UsageSessionEntity(
                id = 1L,
                dateIso = "2026-12-31",
                startTimeMs = 1_700_000_000_000L,
                endTimeMs = 1_700_000_600_000L,
                durationMs = 600_000L,
                primaryPackageName = "org.reader.app",
                primaryAppLabel = "Reader"
            )
        )
        val encodedUsage = com.example.cloud.CloudSyncCodec.encodeUsageDay(usageSummary, usageApps, usageSessions, "dev_primary")
        val decodedUsage = com.example.cloud.CloudSyncCodec.decodeUsageDay(encodedUsage)
        assertEquals("dev_primary", decodedUsage.sourceDeviceId)
        assertEquals(usageSummary, decodedUsage.summary)
        assertEquals(usageApps, decodedUsage.apps)
        assertEquals(1, decodedUsage.sessions.size)
        assertEquals(usageSessions.first().primaryPackageName, decodedUsage.sessions.first().primaryPackageName)

        // Oversized usage payload must cap cleanly <= 90,000 chars
        val hugeApps = (1..200).map { i ->
            com.example.wellbeing.UsageDailyAppEntity(
                dateIso = "2026-12-31",
                packageName = "com.example.very.long.package.name.$i",
                appLabel = "App Label Number $i " + "x".repeat(40),
                foregroundMs = (200 - i) * 1000L,
                launchCount = i,
                lastUsedAtMs = 1_700_000_000_000L + i,
                hourlyForegroundMsCsv = (0..23).joinToString(",") { "${it * 10000}" }
            )
        }
        val hugeSessions = (1..500).map { i ->
            com.example.wellbeing.UsageSessionEntity(
                id = i.toLong(),
                dateIso = "2026-12-31",
                startTimeMs = 1_700_000_000_000L + i * 1000L,
                endTimeMs = 1_700_000_000_500L + i * 1000L,
                durationMs = 500L,
                primaryPackageName = "com.example.very.long.package.name.$i",
                primaryAppLabel = "Session App Label $i " + "y".repeat(40)
            )
        }
        val cappedUsage = com.example.cloud.CloudSyncCodec.encodeUsageDay(usageSummary, hugeApps, hugeSessions, "dev_primary")
        assertTrue("Encoded usage_day must be <= 90000 chars, got ${cappedUsage.length}", cappedUsage.length <= 90_000)

        val moveSummary = com.example.wellbeing.MovementDailySummaryEntity(
            dateIso = "2026-12-31",
            steps = 7540,
            estimatedDistanceMeters = 5428.8,
            walkingDurationMs = 3_600_000L,
            phoneWhileWalkingSteps = 1200,
            phoneWhileWalkingMs = 600_000L,
            phoneWhileWalkingSessions = 4,
            hourlyStepsCsv = "100,500",
            hourlyPhoneWalkMsCsv = "0,60000",
            lastUpdatedMs = 1_700_000_000_000L
        )
        val moveSessions = listOf(
            com.example.wellbeing.MovementSessionEntity(
                id = 1L,
                dateIso = "2026-12-31",
                startTimeMs = 1_700_000_000_000L,
                endTimeMs = 1_700_000_900_000L,
                durationMs = 900_000L,
                steps = 1500,
                distanceMeters = 1080.0,
                isPhoneWhileWalking = true
            )
        )
        val encodedMove = com.example.cloud.CloudSyncCodec.encodeMovementDay(moveSummary, moveSessions, "dev_primary")
        val decodedMove = com.example.cloud.CloudSyncCodec.decodeMovementDay(encodedMove)
        assertEquals("dev_primary", decodedMove.sourceDeviceId)
        assertEquals(moveSummary, decodedMove.summary)
        assertEquals(1, decodedMove.sessions.size)
        assertEquals(true, decodedMove.sessions.first().isPhoneWhileWalking)

        val moveState = com.example.wellbeing.MovementSensorStateEntity(
            id = 1,
            strideLengthMeters = 0.78f,
            dailyStepGoal = 10_000,
            trackingStartedDateIso = "2026-12-01"
        )
        val decodedMoveSettings = com.example.cloud.CloudSyncCodec.decodeMovementSettings(
            com.example.cloud.CloudSyncCodec.encodeMovementSettings(moveState)
        )
        assertEquals(0.78f, decodedMoveSettings.strideLengthMeters, 0.001f)
        assertEquals(10_000, decodedMoveSettings.dailyStepGoal)
        assertEquals("2026-12-01", decodedMoveSettings.trackingStartedDateIso)

        val stopwatch = com.example.data.StopwatchState(
            isRunning = true,
            startedAtEpochMs = 1_700_000_000_000L,
            accumulatedMs = 45_250L,
            laps = listOf(
                com.example.data.StopwatchLap(lapNumber = 1, lapSplitMs = 15_000L, totalElapsedMs = 15_000L),
                com.example.data.StopwatchLap(lapNumber = 2, lapSplitMs = 30_250L, totalElapsedMs = 45_250L)
            )
        )
        val decodedStopwatch = com.example.cloud.CloudSyncCodec.decodeStopwatch(
            com.example.cloud.CloudSyncCodec.encodeStopwatch(stopwatch)
        )
        assertEquals(stopwatch, decodedStopwatch)
    }

    @Test
    fun `habit emoji helpers support keyboard emojis, preset mappings, and fallback safely`() {
        assertEquals("emoji:🎯", com.example.ui.components.encodeCustomEmoji("🎯"))
        assertEquals("🎯", com.example.ui.components.extractCustomEmoji("emoji:🎯"))
        assertEquals("🎯", com.example.ui.components.habitEmojiFor("emoji:🎯"))
        // ZWJ emoji sequence stays intact as one grapheme cluster
        assertEquals("emoji:🏃‍♂️", com.example.ui.components.encodeCustomEmoji("🏃‍♂️💧"))
        // Built-in icon keys map cleanly to matching emojis for home-screen widgets
        assertEquals("🏃", com.example.ui.components.habitEmojiFor("run"))
        assertEquals("🌙", com.example.ui.components.habitEmojiFor("sleep"))
        assertEquals("💧", com.example.ui.components.habitEmojiFor("water"))
        assertEquals("⭐", com.example.ui.components.habitEmojiFor("unknown_key"))
        // Display label shows raw emoji directly
        assertEquals("🎯", com.example.ui.components.habitSymbolDisplayLabel("emoji:🎯"))
        assertEquals("Run", com.example.ui.components.habitSymbolDisplayLabel("run"))
    }

    @Test
    fun `follow-up url validation and cloud codec round-trip preserve alarm and reminder attachments`() {
        assertEquals("https://example.com/podcast", com.example.data.FollowUpHelper.normalizeWebUrl("example.com/podcast"))
        assertEquals("https://youtube.com/watch?v=123", com.example.data.FollowUpHelper.normalizeWebUrl("https://youtube.com/watch?v=123"))
        assertNull(com.example.data.FollowUpHelper.normalizeWebUrl("javascript:alert(1)"))
        assertNull(com.example.data.FollowUpHelper.normalizeWebUrl("   "))

        val alarm = com.example.data.ClockAlarmEntity(
            id = 7L,
            timeMinutes = 390,
            label = "Morning Podcast",
            followUpType = com.example.data.FollowUpType.URL.name,
            followUpUri = "https://example.com/ep1",
            followUpLabel = "Episode 1"
        )
        val decodedAlarm = com.example.cloud.CloudSyncCodec.decodeClockAlarm(
            com.example.cloud.CloudSyncCodec.encodeClockAlarm(alarm, linkedHabitSyncId = null),
            linkedHabitId = null,
            existingId = 7L
        )
        assertEquals("URL", decodedAlarm.followUpType)
        assertEquals("https://example.com/ep1", decodedAlarm.followUpUri)
        assertEquals("Episode 1", decodedAlarm.followUpLabel)

        val reminder = com.example.data.ReminderEntity(
            id = 3L,
            habitId = 9L,
            timeMinutes = 480,
            followUpType = com.example.data.FollowUpType.LOCAL_AUDIO.name,
            followUpUri = "content://media/external/audio/media/42",
            followUpLabel = "Morning Audio"
        )
        val decodedReminder = com.example.cloud.CloudSyncCodec.decodeReminder(
            com.example.cloud.CloudSyncCodec.encodeReminder(reminder, habitSyncId = "habit_9"),
            habitId = 9L,
            existingId = 3L
        )
        assertEquals("LOCAL_AUDIO", decodedReminder.followUpType)
        assertEquals("content://media/external/audio/media/42", decodedReminder.followUpUri)
        assertEquals("Morning Audio", decodedReminder.followUpLabel)
    }

    @Test
    fun `pdf documents dao supports insert, page turning, bookmarking, and widget kind registration`() = runBlocking {
        assertEquals(com.example.widget.WidgetKind.PDF_READER, com.example.widget.WidgetKind.fromKey("pdf_reader"))

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AdatyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.pdfDocumentDao()
            val id = dao.insert(
                com.example.data.PdfDocumentEntity(
                    title = "Book",
                    localPath = "/tmp/book.pdf",
                    pageCount = 120,
                    currentPage = 0,
                    bookmarkPage = 0,
                    fileSizeBytes = 1024L
                )
            )
            dao.updateCurrentPage(id, 14)
            assertEquals(14, dao.getById(id)?.currentPage)
            assertEquals(0, dao.getById(id)?.bookmarkPage)

            dao.updateBookmarkPage(id, 14)
            assertEquals(14, dao.getById(id)?.bookmarkPage)

            dao.rename(id, "Renamed Book")
            assertEquals("Renamed Book", dao.getById(id)?.title)
        } finally {
            db.close()
        }
    }
}
