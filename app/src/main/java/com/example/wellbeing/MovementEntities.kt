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
 * Room storage for Movement Analytics (daily summaries and walking/phone-while-walking sessions).
 * Synced to Firestore by the Primary device so linked Secondary devices see all sessions.
 * Automatically pruned after 365 days.
 */
@Immutable
@Entity(tableName = "movement_daily_summaries")
data class MovementDailySummaryEntity(
    @PrimaryKey val dateIso: String,
    val steps: Int,
    val estimatedDistanceMeters: Double,
    val walkingDurationMs: Long,
    val phoneWhileWalkingSteps: Int,
    val phoneWhileWalkingMs: Long,
    val phoneWhileWalkingSessions: Int,
    val hourlyStepsCsv: String,
    val hourlyPhoneWalkMsCsv: String,
    val lastUpdatedMs: Long
)

@Immutable
@Entity(
    tableName = "movement_sessions",
    indices = [Index("dateIso"), Index("isPhoneWhileWalking")]
)
data class MovementSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val durationMs: Long,
    val steps: Int,
    val distanceMeters: Double,
    val isPhoneWhileWalking: Boolean
)

@Immutable
@Entity(tableName = "movement_sensor_state")
data class MovementSensorStateEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val lastRawBootCounter: Long = -1L,
    val lastSampleTimeMs: Long = 0L,
    val lastSampleDateIso: String = "",
    val strideLengthMeters: Float = DEFAULT_STRIDE_METERS,
    val dailyStepGoal: Int = DEFAULT_DAILY_STEP_GOAL,
    val screenOnActive: Boolean = false,
    val screenOnStartTimeMs: Long = 0L,
    val screenOnStartBootCounter: Long = -1L,
    val trackingStartedDateIso: String = ""
) {
    companion object {
        const val SINGLETON_ID = 1
        const val DEFAULT_STRIDE_METERS = 0.76f
        const val DEFAULT_DAILY_STEP_GOAL = 8000
    }
}

@Dao
interface MovementAnalyticsDao {

    @Query("SELECT * FROM movement_daily_summaries WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getSummaryForDate(dateIso: String): MovementDailySummaryEntity?

    @Query("SELECT * FROM movement_daily_summaries WHERE dateIso BETWEEN :startIso AND :endIso ORDER BY dateIso ASC")
    fun observeSummariesInRange(startIso: String, endIso: String): Flow<List<MovementDailySummaryEntity>>

    @Query("SELECT * FROM movement_daily_summaries WHERE dateIso BETWEEN :startIso AND :endIso ORDER BY dateIso ASC")
    suspend fun getSummariesInRange(startIso: String, endIso: String): List<MovementDailySummaryEntity>

    @Query("SELECT * FROM movement_sessions WHERE dateIso BETWEEN :startIso AND :endIso ORDER BY startTimeMs DESC LIMIT :limit")
    suspend fun getSessionsInRange(startIso: String, endIso: String, limit: Int = 300): List<MovementSessionEntity>

    @Query("SELECT * FROM movement_sessions WHERE isPhoneWhileWalking = 1 AND dateIso BETWEEN :startIso AND :endIso ORDER BY startTimeMs DESC LIMIT :limit")
    suspend fun getPhoneWhileWalkingSessionsInRange(
        startIso: String,
        endIso: String,
        limit: Int = 200
    ): List<MovementSessionEntity>

    @Query("SELECT MIN(dateIso) FROM movement_daily_summaries")
    suspend fun getEarliestSummaryDate(): String?

    @Query("SELECT * FROM movement_sensor_state WHERE id = 1 LIMIT 1")
    suspend fun getSensorState(): MovementSensorStateEntity?

    @Query("SELECT * FROM movement_sessions WHERE dateIso = :dateIso ORDER BY startTimeMs DESC")
    suspend fun getSessionsForDate(dateIso: String): List<MovementSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSummary(summary: MovementDailySummaryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: MovementSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<MovementSessionEntity>)

    @Query("DELETE FROM movement_sessions WHERE dateIso = :dateIso")
    suspend fun deleteSessionsForDate(dateIso: String)

    @Transaction
    suspend fun replaceDaySnapshot(
        summary: MovementDailySummaryEntity,
        sessions: List<MovementSessionEntity>
    ) {
        upsertSummary(summary)
        deleteSessionsForDate(summary.dateIso)
        if (sessions.isNotEmpty()) insertSessions(sessions)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSensorState(state: MovementSensorStateEntity)

    @Query("DELETE FROM movement_daily_summaries WHERE dateIso < :cutoffIso")
    suspend fun pruneSummariesBefore(cutoffIso: String)

    @Query("DELETE FROM movement_sessions WHERE dateIso < :cutoffIso")
    suspend fun pruneSessionsBefore(cutoffIso: String)

    @Transaction
    suspend fun pruneOlderThan(cutoffIso: String) {
        pruneSummariesBefore(cutoffIso)
        pruneSessionsBefore(cutoffIso)
    }
}
