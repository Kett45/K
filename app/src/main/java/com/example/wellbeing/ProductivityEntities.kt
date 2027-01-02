package com.example.wellbeing

import androidx.compose.runtime.Immutable
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * User-defined classification for Digital Wellbeing Phase 3 (Productivity).
 * Stored in Room and synced across the user's devices via Firestore (zero content inspection;
 * raw device usage and sensor telemetry remain strictly local on-device).
 */
enum class AppProductivityCategory(val labelAr: String, val weight: Int) {
    PRODUCTIVE("منتج", 1),
    NEUTRAL("محايد", 0),
    DISTRACTING("مشتّت", -1);

    companion object {
        fun fromStored(value: String?): AppProductivityCategory {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NEUTRAL
        }
    }
}

@Immutable
@Entity(tableName = "app_productivity_categories")
data class AppProductivityEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val category: String,
    val updatedAtMs: Long
)

@Dao
interface ProductivityDao {

    @Query("SELECT * FROM app_productivity_categories ORDER BY appLabel ASC")
    fun observeAll(): Flow<List<AppProductivityEntity>>

    @Query("SELECT * FROM app_productivity_categories")
    suspend fun getAll(): List<AppProductivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppProductivityEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AppProductivityEntity>)

    @Query("DELETE FROM app_productivity_categories WHERE packageName = :packageName")
    suspend fun delete(packageName: String)
}
