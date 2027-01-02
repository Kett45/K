package com.example.wellbeing

import androidx.compose.runtime.Immutable
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Room storage for Digital Wellbeing Analytics (summaries, per-app stats, and sessions).
 * Synced to Firestore by the Primary device so linked Secondary devices see the full history.
 * Automatically pruned after 365 days.
 */
@Immutable
@Entity(tableName = "usage_daily_summaries")
data class UsageDailySummaryEntity(
    @PrimaryKey val dateIso: String,
    val totalForegroundMs: Long,
    val unlockCount: Int,
    val sessionCount: Int,
    val longestSessionMs: Long,
    val uniqueAppsCount: Int,
    val hourlyForegroundMsCsv: String,
    val hourlyUnlocksCsv: String,
    val lastUpdatedMs: Long
)

@Immutable
@Entity(
    tableName = "usage_daily_apps",
    primaryKeys = ["dateIso", "packageName"],
    indices = [Index("dateIso"), Index("packageName")]
)
data class UsageDailyAppEntity(
    val dateIso: String,
    val packageName: String,
    val appLabel: String,
    val foregroundMs: Long,
    val launchCount: Int,
    val lastUsedAtMs: Long,
    val hourlyForegroundMsCsv: String
)

@Immutable
@Entity(
    tableName = "usage_sessions",
    indices = [Index("dateIso"), Index("primaryPackageName")]
)
data class UsageSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val durationMs: Long,
    val primaryPackageName: String,
    val primaryAppLabel: String
)

@Dao
interface UsageAnalyticsDao {

    @Query("SELECT * FROM usage_daily_summaries WHERE dateIso BETWEEN :startIso AND :endIso ORDER BY dateIso ASC")
    fun observeSummariesInRange(startIso: String, endIso: String): Flow<List<UsageDailySummaryEntity>>

    @Query("SELECT * FROM usage_daily_summaries WHERE dateIso BETWEEN :startIso AND :endIso ORDER BY dateIso ASC")
    suspend fun getSummariesInRange(startIso: String, endIso: String): List<UsageDailySummaryEntity>

    @Query("SELECT * FROM usage_daily_apps WHERE dateIso BETWEEN :startIso AND :endIso ORDER BY dateIso ASC, foregroundMs DESC")
    fun observeAppsInRange(startIso: String, endIso: String): Flow<List<UsageDailyAppEntity>>

    @Query("SELECT * FROM usage_daily_apps WHERE dateIso BETWEEN :startIso AND :endIso ORDER BY dateIso ASC, foregroundMs DESC")
    suspend fun getAppsInRange(startIso: String, endIso: String): List<UsageDailyAppEntity>

    @Query("SELECT * FROM usage_daily_apps WHERE packageName = :packageName AND dateIso BETWEEN :startIso AND :endIso ORDER BY dateIso ASC")
    suspend fun getAppHistory(packageName: String, startIso: String, endIso: String): List<UsageDailyAppEntity>

    @Query("SELECT * FROM usage_daily_apps WHERE dateIso = :dateIso ORDER BY foregroundMs DESC")
    suspend fun getAppsForDate(dateIso: String): List<UsageDailyAppEntity>

    @Query("SELECT * FROM usage_sessions WHERE dateIso = :dateIso ORDER BY startTimeMs DESC")
    suspend fun getSessionsForDate(dateIso: String): List<UsageSessionEntity>

    @Query("SELECT * FROM usage_sessions WHERE dateIso BETWEEN :startIso AND :endIso ORDER BY startTimeMs DESC LIMIT :limit")
    suspend fun getSessionsInRange(startIso: String, endIso: String, limit: Int = 500): List<UsageSessionEntity>

    @Query("SELECT * FROM usage_sessions WHERE primaryPackageName = :packageName AND dateIso BETWEEN :startIso AND :endIso ORDER BY startTimeMs DESC LIMIT :limit")
    suspend fun getSessionsForApp(packageName: String, startIso: String, endIso: String, limit: Int = 250): List<UsageSessionEntity>

    @Query("SELECT MIN(dateIso) FROM usage_daily_summaries")
    suspend fun getEarliestSummaryDate(): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSummaries(items: List<UsageDailySummaryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApps(items: List<UsageDailyAppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(items: List<UsageSessionEntity>)

    @Query("DELETE FROM usage_daily_apps WHERE dateIso = :dateIso")
    suspend fun deleteAppsForDate(dateIso: String)

    @Query("DELETE FROM usage_sessions WHERE dateIso = :dateIso")
    suspend fun deleteSessionsForDate(dateIso: String)

    @Query("DELETE FROM usage_daily_summaries WHERE dateIso < :cutoffIso")
    suspend fun pruneSummariesBefore(cutoffIso: String)

    @Query("DELETE FROM usage_daily_apps WHERE dateIso < :cutoffIso")
    suspend fun pruneAppsBefore(cutoffIso: String)

    @Query("DELETE FROM usage_sessions WHERE dateIso < :cutoffIso")
    suspend fun pruneSessionsBefore(cutoffIso: String)

    @Transaction
    suspend fun replaceDaySnapshot(
        summary: UsageDailySummaryEntity,
        apps: List<UsageDailyAppEntity>,
        sessions: List<UsageSessionEntity>
    ) {
        upsertSummaries(listOf(summary))
        deleteAppsForDate(summary.dateIso)
        if (apps.isNotEmpty()) upsertApps(apps)
        deleteSessionsForDate(summary.dateIso)
        if (sessions.isNotEmpty()) insertSessions(sessions)
    }

    @Transaction
    suspend fun pruneOlderThan(cutoffIso: String) {
        pruneSummariesBefore(cutoffIso)
        pruneAppsBefore(cutoffIso)
        pruneSessionsBefore(cutoffIso)
    }
}
