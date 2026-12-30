package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import com.example.util.DateKey
import kotlinx.coroutines.flow.Flow

/**
 * Rich Word-style document stored internally in Room (table: `documents`, added in migration 12->13).
 * Supports single-day or recurring weekday scheduling (e.g. every Friday indefinitely or until an end date).
 */
@Immutable
@Entity(
    tableName = "documents",
    indices = [Index("pinned"), Index("updatedAt")]
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String = "",
    val category: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pinned: Boolean = false,
    val repeatType: String = "NONE", // NONE | DAILY | WEEKLY | MONTHLY | YEARLY | UNSCHEDULED
    val repeatInterval: Int = 1,
    val repeatDaysMask: Int = 0, // bit 0=Mon .. bit 6=Sun (ISO 1..7)
    val startDate: String? = null, // YYYY-MM-DD when scheduled
    val endDate: String? = null, // YYYY-MM-DD optional end date
    val excludedDatesCsv: String = ""
) {
    fun appliesToDate(dateIso: String): Boolean {
        val start = startDate?.takeIf { it.isNotBlank() } ?: return false
        if (repeatType == "UNSCHEDULED") return false
        if (excludedDatesCsv.isNotBlank()) {
            val excluded = excludedDatesCsv.split(",").any { it.trim() == dateIso }
            if (excluded) return false
        }
        val effectiveEndType = if (!endDate.isNullOrBlank()) RepeatEndType.ON_DATE.name else RepeatEndType.NEVER.name
        val syntheticHabit = HabitEntity(
            id = 0,
            name = title,
            slotId = 0,
            active = true,
            startDate = start,
            endDate = endDate?.takeIf { it.isNotBlank() },
            repeatType = repeatType,
            repeatInterval = repeatInterval.coerceAtLeast(1),
            repeatDaysMask = repeatDaysMask,
            repeatEndType = effectiveEndType
        )
        return RecurrenceEngine.appliesToDate(syntheticHabit, dateIso)
    }

    fun isScheduled(): Boolean = repeatType != "UNSCHEDULED" && !startDate.isNullOrBlank()

    fun recurrenceSummary(isRtl: Boolean): String {
        if (!isScheduled()) return if (isRtl) "غير مجدول" else "Nicht geplant"
        val dayLabels = if (isRtl) {
            listOf("إث", "ثل", "أر", "خم", "جم", "سب", "أح")
        } else {
            listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
        }
        val base = when (repeatType) {
            "DAILY" -> if (repeatInterval > 1) {
                if (isRtl) "كل $repeatInterval أيام" else "Alle $repeatInterval Tage"
            } else {
                if (isRtl) "يوميًا" else "Täglich"
            }
            "WEEKLY" -> {
                val days = (1..7).filter { (repeatDaysMask and (1 shl (it - 1))) != 0 }
                    .joinToString(", ") { dayLabels[it - 1] }
                if (days.isNotEmpty()) {
                    if (isRtl) "أسبوعيًا ($days)" else "Wöchentlich ($days)"
                } else {
                    if (isRtl) "أسبوعيًا" else "Wöchentlich"
                }
            }
            "MONTHLY" -> if (isRtl) "شهريًا" else "Monatlich"
            "YEARLY" -> if (isRtl) "سنويًا" else "Jährlich"
            else -> startDate.orEmpty()
        }
        return if (!endDate.isNullOrBlank()) {
            val endLabel = if (isRtl) "حتى $endDate" else "bis $endDate"
            "$base • $endLabel"
        } else if (repeatType != "NONE") {
            "$base • ∞"
        } else {
            base
        }
    }

    companion object {
        fun fridayMask(): Int = 1 shl (5 - 1) // ISO Friday = 5
        fun defaultStartDate(): String = DateKey.today().toIsoString()
    }
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY pinned DESC, updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents ORDER BY pinned DESC, updatedAt DESC, id DESC")
    suspend fun getAll(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DocumentEntity?

    @Query(
        "SELECT * FROM documents " +
            "WHERE title = :title AND content = :content AND category = :category " +
            "AND createdAt >= :minCreatedAt " +
            "ORDER BY id DESC LIMIT 1"
    )
    suspend fun findRecentDuplicate(
        title: String,
        content: String,
        category: String,
        minCreatedAt: Long
    ): DocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(doc: DocumentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(docs: List<DocumentEntity>)

    @Update
    suspend fun update(doc: DocumentEntity)

    @Delete
    suspend fun delete(doc: DocumentEntity)

    @Query("DELETE FROM documents")
    suspend fun deleteAll()
}
