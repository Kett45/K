package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SlotDao {
    @Query("SELECT * FROM slots ORDER BY sortOrder ASC, timeMinutes ASC")
    fun observeAll(): Flow<List<SlotEntity>>

    @Query("SELECT * FROM slots ORDER BY sortOrder ASC, timeMinutes ASC")
    suspend fun getAll(): List<SlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(slot: SlotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(slots: List<SlotEntity>)

    @Update
    suspend fun update(slot: SlotEntity)

    @Update
    suspend fun updateAll(slots: List<SlotEntity>)

    @Delete
    suspend fun delete(slot: SlotEntity)

    @Query("DELETE FROM slots")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM slots")
    suspend fun count(): Int
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY slotId ASC, sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits ORDER BY slotId ASC, sortOrder ASC, id ASC")
    suspend fun getAll(): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun getById(id: Long): HabitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(habit: HabitEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(habits: List<HabitEntity>)

    @Update
    suspend fun update(habit: HabitEntity)

    @Update
    suspend fun updateAll(habits: List<HabitEntity>)

    @Delete
    suspend fun delete(habit: HabitEntity)

    @Query("DELETE FROM habits")
    suspend fun deleteAll()

    @Query("UPDATE habits SET slotId = :targetSlotId WHERE slotId = :fromSlotId")
    suspend fun moveHabitsToSlot(fromSlotId: Long, targetSlotId: Long)
}

@Dao
interface DayEntryDao {
    @Query("SELECT * FROM day_entries")
    fun observeAll(): Flow<List<DayEntryEntity>>

    @Query("SELECT * FROM day_entries")
    suspend fun getAll(): List<DayEntryEntity>

    @Query("SELECT * FROM day_entries WHERE date = :date")
    fun observeForDate(date: String): Flow<List<DayEntryEntity>>

    @Query("SELECT * FROM day_entries WHERE date = :date AND habitId = :habitId")
    suspend fun getEntry(date: String, habitId: Long): DayEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DayEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<DayEntryEntity>)

    @Query("DELETE FROM day_entries WHERE date = :date AND habitId = :habitId")
    suspend fun delete(date: String, habitId: Long)

    @Query("DELETE FROM day_entries")
    suspend fun deleteAll()
}

@Dao
interface DayNoteDao {
    @Query("SELECT * FROM day_notes")
    fun observeAll(): Flow<List<DayNoteEntity>>

    @Query("SELECT * FROM day_notes")
    suspend fun getAll(): List<DayNoteEntity>

    @Query("SELECT * FROM day_notes WHERE date = :date")
    fun observeForDate(date: String): Flow<DayNoteEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: DayNoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<DayNoteEntity>)

    @Query("DELETE FROM day_notes WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("DELETE FROM day_notes")
    suspend fun deleteAll()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<GoalEntity>

    @Query("SELECT * FROM goals WHERE scope = :scope AND periodKey = :periodKey ORDER BY sortOrder ASC, id ASC")
    suspend fun getForPeriod(scope: String, periodKey: String): List<GoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: GoalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(goals: List<GoalEntity>)

    @Update
    suspend fun update(goal: GoalEntity)

    @Update
    suspend fun updateAll(goals: List<GoalEntity>)

    @Delete
    suspend fun delete(goal: GoalEntity)

    @Query("DELETE FROM goals")
    suspend fun deleteAll()

    @Query("UPDATE goals SET parentGoalId = NULL WHERE parentGoalId = :deletedParentId")
    suspend fun clearParentLinks(deletedParentId: Long)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY timeMinutes ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY timeMinutes ASC")
    suspend fun getAll(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE enabled = 1")
    suspend fun getEnabled(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE habitId = :habitId LIMIT 1")
    suspend fun getForHabit(habitId: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getById(id: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: ReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reminders: List<ReminderEntity>)

    @Query("DELETE FROM reminders WHERE habitId = :habitId")
    suspend fun deleteForHabit(habitId: Long)

    @Delete
    suspend fun delete(reminder: ReminderEntity)

    @Query("DELETE FROM reminders")
    suspend fun deleteAll()
}

@Dao
interface VoiceNoteDao {
    @Query("SELECT * FROM voice_notes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VoiceNoteEntity>>

    @Query("SELECT * FROM voice_notes ORDER BY createdAt DESC")
    suspend fun getAll(): List<VoiceNoteEntity>

    @Query("SELECT * FROM voice_notes WHERE date = :date ORDER BY createdAt DESC")
    fun observeForDate(date: String): Flow<List<VoiceNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: VoiceNoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<VoiceNoteEntity>)

    @Update
    suspend fun update(note: VoiceNoteEntity)

    @Delete
    suspend fun delete(note: VoiceNoteEntity)

    @Query("DELETE FROM voice_notes")
    suspend fun deleteAll()
}

@Dao
interface StreakFreezeDao {
    @Query("SELECT * FROM streak_freezes ORDER BY date DESC")
    fun observeAll(): Flow<List<StreakFreezeEntity>>

    @Query("SELECT * FROM streak_freezes ORDER BY date DESC")
    suspend fun getAll(): List<StreakFreezeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(freeze: StreakFreezeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(freezes: List<StreakFreezeEntity>)

    @Query("DELETE FROM streak_freezes WHERE date = :date AND habitId = :habitId")
    suspend fun delete(date: String, habitId: Long)

    @Query("DELETE FROM streak_freezes")
    suspend fun deleteAll()
}
