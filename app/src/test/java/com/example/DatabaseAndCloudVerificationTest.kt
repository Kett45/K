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
}
