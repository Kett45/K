package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

enum class MediaCloudStatus {
    LOCAL_ONLY,
    UPLOADING,
    READY,
    CLOUD_ONLY,
    DOWNLOADING,
    SYNCED,
    ERROR,
    TOO_LARGE;

    companion object {
        fun fromName(raw: String?): MediaCloudStatus =
            entries.firstOrNull { it.name == raw } ?: LOCAL_ONLY
    }
}

object SyncEntityType {
    const val SLOT = "slot"
    const val HABIT = "habit"
    const val DAY_ENTRY = "day_entry"
    const val DAY_NOTE = "day_note"
    const val GOAL = "goal"
    const val REMINDER = "reminder"
    const val CLOCK_ALARM = "clock_alarm"
    const val TIMER = "timer"
    const val TIMER_PRESET = "timer_preset"
    const val WORLD_CITY = "world_city"
    const val STREAK_FREEZE = "streak_freeze"
    const val VOICE_NOTE = "voice_note"
    const val DAY_PHOTO = "day_photo"
    const val DOCUMENT = "document"
    const val APP_PRODUCTIVITY = "app_productivity"
    const val USAGE_DAY = "usage_day"
    const val MOVEMENT_DAY = "movement_day"
    const val MOVEMENT_SETTINGS = "movement_settings"
    const val STOPWATCH = "stopwatch"
    const val SETTINGS = "settings"

    val STRUCTURED_LOCAL_TYPES: Set<String> = setOf(
        SLOT,
        HABIT,
        DAY_ENTRY,
        DAY_NOTE,
        GOAL,
        REMINDER,
        CLOCK_ALARM,
        TIMER,
        TIMER_PRESET,
        WORLD_CITY,
        STREAK_FREEZE,
        DOCUMENT,
        APP_PRODUCTIVITY
    )
}

/**
 * Shared metadata helpers for safe deletion tombstones and Undo restores so repositories
 * never leave zombie records in Firestore or orphaned rows in sync_metadata.
 */
object SyncMetadataHelper {
    suspend fun markDeletedForSync(
        metaDao: SyncMetadataDao,
        entityType: String,
        localKey: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val meta = metaDao.getByLocal(entityType, localKey) ?: return
        if (meta.cloudStatus == MediaCloudStatus.SYNCED.name) {
            metaDao.upsert(
                meta.copy(
                    deleted = true,
                    updatedAtMs = maxOf(meta.updatedAtMs + 1L, nowMs),
                    remoteSha256 = "tombstone_$nowMs"
                )
            )
        } else {
            metaDao.deleteByLocal(entityType, localKey)
        }
    }

    suspend fun clearDeletedForSync(
        metaDao: SyncMetadataDao,
        entityType: String,
        localKey: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val meta = metaDao.getByLocal(entityType, localKey) ?: return
        metaDao.upsert(
            meta.copy(
                deleted = false,
                updatedAtMs = maxOf(meta.updatedAtMs + 1L, nowMs),
                remoteSha256 = null
            )
        )
    }

    suspend fun markDirtyForSync(
        metaDao: SyncMetadataDao,
        entityType: String,
        localKey: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val meta = metaDao.getByLocal(entityType, localKey) ?: return
        metaDao.upsert(
            meta.copy(
                deleted = false,
                updatedAtMs = maxOf(meta.updatedAtMs + 1L, nowMs),
                remoteSha256 = null
            )
        )
    }
}

/**
 * Tracks cloud synchronization identity, LWW timestamp, tombstone state, and
 * chunked media transfer progress for user-authored Room tables (raw device
 * usage and sensor telemetry tables remain strictly local on-device).
 */
@Immutable
@Entity(
    tableName = "sync_metadata",
    primaryKeys = ["entityType", "localKey"],
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["entityType", "deleted"])
    ]
)
data class SyncMetadataEntity(
    val entityType: String,
    val localKey: String,
    val syncId: String,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
    val cloudStatus: String = MediaCloudStatus.LOCAL_ONLY.name,
    val progressCurrent: Int = 0,
    val progressTotal: Int = 0,
    val remoteSha256: String? = null,
    val remoteTotalBytes: Long = 0L,
    val remoteFileName: String? = null,
    val remoteMimeType: String? = null,
    val lastError: String? = null
) {
    fun statusEnum(): MediaCloudStatus = MediaCloudStatus.fromName(cloudStatus)
}

@Dao
interface SyncMetadataDao {
    @Query("SELECT * FROM sync_metadata")
    fun observeAll(): Flow<List<SyncMetadataEntity>>

    @Query("SELECT * FROM sync_metadata WHERE entityType = :entityType")
    fun observeByType(entityType: String): Flow<List<SyncMetadataEntity>>

    @Query("SELECT * FROM sync_metadata")
    suspend fun getAll(): List<SyncMetadataEntity>

    @Query("SELECT * FROM sync_metadata WHERE entityType = :entityType")
    suspend fun getByType(entityType: String): List<SyncMetadataEntity>

    @Query("SELECT * FROM sync_metadata WHERE entityType = :entityType AND localKey = :localKey LIMIT 1")
    suspend fun getByLocal(entityType: String, localKey: String): SyncMetadataEntity?

    @Query("SELECT * FROM sync_metadata WHERE syncId = :syncId LIMIT 1")
    suspend fun getBySyncId(syncId: String): SyncMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SyncMetadataEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<SyncMetadataEntity>)

    @Query("DELETE FROM sync_metadata WHERE entityType = :entityType AND localKey = :localKey")
    suspend fun deleteByLocal(entityType: String, localKey: String)

    @Query("DELETE FROM sync_metadata WHERE syncId = :syncId")
    suspend fun deleteBySyncId(syncId: String)

    @Query("SELECT COUNT(*) FROM sync_metadata WHERE cloudStatus = 'ERROR' OR cloudStatus = 'UPLOADING' OR cloudStatus = 'DOWNLOADING'")
    fun observePendingCount(): Flow<Int>
}
