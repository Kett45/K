package com.example.data

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import com.example.alarm.AlarmScheduler
import com.example.export.ExportBackupManager
import com.example.export.ExportScope
import com.example.streak.StreakEngine
import com.example.ui.components.DocumentSaveRules
import com.example.util.DateKey
import com.example.util.MonthKey
import com.example.widget.WidgetUpdater
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

enum class DayCompletionState { EMPTY, GOOD, MIXED, BAD }

@Immutable
data class DaySummary(
    val dateIso: String,
    val totalHabits: Int,
    val completedHabits: Int,
    val score: Float, // 0f..1f
    val state: DayCompletionState,
    val habitMarks: List<HabitMark>
)

@Immutable
data class HabitMark(
    val habitId: Long,
    val colorHex: Long,
    val completed: Boolean
)

@Immutable
data class DayCompletionCounts(
    val totalHabits: Int,
    val completedHabits: Int,
    val score: Float,
    val state: DayCompletionState
)

class AdatyRepository(
    private val context: Context,
    private val db: AdatyDatabase,
    val settingsStore: SettingsStore
) {
    val slotsFlow: Flow<List<SlotEntity>> = db.slotDao().observeAll()
    val habitsFlow: Flow<List<HabitEntity>> = db.habitDao().observeAll()
    val entriesFlow: Flow<List<DayEntryEntity>> = db.dayEntryDao().observeAll()
    val notesFlow: Flow<List<DayNoteEntity>> = db.dayNoteDao().observeAll()
    val goalsFlow: Flow<List<GoalEntity>> = db.goalDao().observeAll()
    val remindersFlow: Flow<List<ReminderEntity>> = db.reminderDao().observeAll()
    val voiceNotesFlow: Flow<List<VoiceNoteEntity>> = db.voiceNoteDao().observeAll()
    val dayPhotosFlow: Flow<List<DayPhotoEntity>> = db.dayPhotoDao().observeAll()
    val freezesFlow: Flow<List<StreakFreezeEntity>> = db.streakFreezeDao().observeAll()
    val documentsFlow: Flow<List<DocumentEntity>> = db.documentDao().observeAll()
    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow
    val clock: ClockRepository = ClockRepository(context, db, settingsStore)

    private val documentSaveMutex = Mutex()

    suspend fun saveDocument(doc: DocumentEntity): Long = documentSaveMutex.withLock {
        val cleanedTitle = DocumentSaveRules.effectiveTitle(doc.title)
        val normalizedDoc = doc.copy(
            title = cleanedTitle,
            category = doc.category.trim()
        )
        if (!DocumentSaveRules.isWorthSaving(normalizedDoc)) {
            return@withLock normalizedDoc.id
        }
        val now = System.currentTimeMillis()
        if (normalizedDoc.id == 0L) {
            val recent = db.documentDao().findRecentDuplicate(
                title = normalizedDoc.title,
                content = normalizedDoc.content,
                category = normalizedDoc.category,
                minCreatedAt = now - 10_000L
            )
            if (recent != null) {
                val merged = normalizedDoc.copy(
                    id = recent.id,
                    createdAt = recent.createdAt,
                    updatedAt = now
                )
                db.documentDao().update(merged)
                recent.id
            } else {
                db.documentDao().insert(normalizedDoc.copy(createdAt = now, updatedAt = now))
            }
        } else {
            val updated = normalizedDoc.copy(updatedAt = now)
            db.documentDao().update(updated)
            updated.id
        }
    }

    suspend fun deleteDocument(doc: DocumentEntity) {
        db.withTransaction {
            SyncMetadataHelper.markDeletedForSync(
                db.syncMetadataDao(),
                SyncEntityType.DOCUMENT,
                doc.id.toString()
            )
            db.documentDao().delete(doc)
        }
    }

    suspend fun getDocumentById(id: Long): DocumentEntity? = db.documentDao().getById(id)

    fun entriesForDateFlow(dateIso: String): Flow<List<DayEntryEntity>> =
        db.dayEntryDao().observeForDate(dateIso)

    fun noteForDateFlow(dateIso: String): Flow<DayNoteEntity?> =
        db.dayNoteDao().observeForDate(dateIso)

    fun voiceNotesForDateFlow(dateIso: String): Flow<List<VoiceNoteEntity>> =
        db.voiceNoteDao().observeForDate(dateIso)

    fun photosForDateFlow(dateIso: String): Flow<List<DayPhotoEntity>> =
        db.dayPhotoDao().observeForDate(dateIso)

    suspend fun ensureDefaultTimerPresets() = clock.ensureDefaultTimerPresets()

    suspend fun ensureDefaultSlots() {
        if (db.slotDao().count() == 0) {
            db.slotDao().insertAll(
                listOf(
                    SlotEntity(
                        name = "Tagesbeginn",
                        timeMinutes = 7 * 60,
                        sortOrder = 0,
                        defaultKey = "start"
                    ),
                    SlotEntity(
                        name = "Mittag",
                        timeMinutes = 12 * 60,
                        sortOrder = 1,
                        defaultKey = "midday"
                    ),
                    SlotEntity(
                        name = "Tagesende",
                        timeMinutes = 19 * 60,
                        sortOrder = 2,
                        defaultKey = "end"
                    )
                )
            )
        }
    }

    // --- Slots ---
    suspend fun addSlot(name: String, timeMinutes: Int) {
        val current = db.slotDao().getAll()
        db.slotDao().insert(
            SlotEntity(
                name = name.trim(),
                timeMinutes = timeMinutes,
                sortOrder = (current.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                defaultKey = null
            )
        )
        WidgetUpdater.refreshAll(context)
    }

    suspend fun updateSlot(slot: SlotEntity) {
        db.slotDao().update(slot.copy(defaultKey = null))
        WidgetUpdater.refreshAll(context)
    }

    suspend fun moveSlot(slots: List<SlotEntity>, fromIndex: Int, toIndex: Int) {
        if (fromIndex !in slots.indices || toIndex !in slots.indices || fromIndex == toIndex) return
        val mutable = slots.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        db.slotDao().updateAll(mutable.mapIndexed { idx, s -> s.copy(sortOrder = idx) })
        WidgetUpdater.refreshAll(context)
    }

    suspend fun deleteSlot(slot: SlotEntity): Boolean {
        val deleted = db.withTransaction {
            val all = db.slotDao().getAll()
            if (all.size <= 1) return@withTransaction false
            val fallback = all.first { it.id != slot.id }
            db.habitDao().moveHabitsToSlot(slot.id, fallback.id)
            SyncMetadataHelper.markDeletedForSync(
                db.syncMetadataDao(),
                SyncEntityType.SLOT,
                slot.id.toString()
            )
            db.slotDao().delete(slot)
            true
        }
        if (deleted) {
            WidgetUpdater.refreshAll(context)
        }
        return deleted
    }

    // --- Habits & Reminders ---
    suspend fun saveHabitWithReminder(
        habit: HabitEntity,
        reminderDraft: ReminderDraft?
    ): Long {
        val habitId = if (habit.id == 0L) {
            db.habitDao().insert(habit)
        } else {
            db.habitDao().update(habit)
            habit.id
        }

        val existingReminder = db.reminderDao().getForHabit(habitId)
        if (reminderDraft == null || !reminderDraft.enabled) {
            if (existingReminder != null) {
                AlarmScheduler.cancelReminder(context, existingReminder.id)
                db.reminderDao().upsert(existingReminder.copy(enabled = false))
            }
        } else {
            val entity = ReminderEntity(
                id = existingReminder?.id ?: 0L,
                habitId = habitId,
                timeMinutes = reminderDraft.timeMinutes,
                daysOfWeekMask = reminderDraft.daysOfWeekMask,
                enabled = true,
                soundType = reminderDraft.soundType.name,
                soundUri = reminderDraft.soundUri,
                backgroundImageUri = reminderDraft.backgroundImageUri,
                snoozeMinutes = reminderDraft.snoozeMinutes,
                vibrate = reminderDraft.vibrate
            )
            val savedId = db.reminderDao().upsert(entity)
            val finalReminder = entity.copy(id = if (entity.id != 0L) entity.id else savedId)
            AlarmScheduler.scheduleReminder(context, finalReminder, habit.name)
        }
        WidgetUpdater.refreshAll(context)
        return habitId
    }

    suspend fun archiveHabit(habit: HabitEntity, archived: Boolean) {
        db.habitDao().update(habit.copy(active = !archived))
        val reminder = db.reminderDao().getForHabit(habit.id)
        if (reminder != null) {
            if (archived) {
                AlarmScheduler.cancelReminder(context, reminder.id)
            } else if (reminder.enabled) {
                AlarmScheduler.scheduleReminder(context, reminder, habit.name)
            }
        }
        WidgetUpdater.refreshAll(context)
    }

    data class HabitDeleteUndoSnapshot(
        val previousHabit: HabitEntity,
        val previousReminder: ReminderEntity?,
        val wasFullyDeleted: Boolean
    )

    private suspend fun cancelPendingSnoozesForHabit(habitId: Long) {
        val reminder = db.reminderDao().getForHabit(habitId)
        if (reminder != null) {
            AlarmScheduler.cancelReminderSnooze(context, reminder.id)
        }
        val linkedAlarms = db.clockAlarmDao().getAll().filter { it.linkedHabitId == habitId }
        for (alarm in linkedAlarms) {
            AlarmScheduler.cancelClockAlarmSnooze(context, alarm.id)
        }
    }

    suspend fun deleteHabit(habit: HabitEntity): HabitDeleteUndoSnapshot {
        val reminder = db.reminderDao().getForHabit(habit.id)
        if (reminder != null) {
            AlarmScheduler.cancelReminder(context, reminder.id)
        }
        val linkedAlarms = db.clockAlarmDao().getAll().filter { it.linkedHabitId == habit.id }
        for (alarm in linkedAlarms) {
            AlarmScheduler.cancelClockAlarmSnooze(context, alarm.id)
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val metaDao = db.syncMetadataDao()
            // Tombstone/drop cascaded child records before Room ON DELETE CASCADE removes them
            db.dayEntryDao().getAll().filter { it.habitId == habit.id }.forEach { entry ->
                SyncMetadataHelper.markDeletedForSync(
                    metaDao,
                    SyncEntityType.DAY_ENTRY,
                    "${entry.date}_${entry.habitId}",
                    now
                )
            }
            db.streakFreezeDao().getAll().filter { it.habitId == habit.id }.forEach { freeze ->
                SyncMetadataHelper.markDeletedForSync(
                    metaDao,
                    SyncEntityType.STREAK_FREEZE,
                    "${freeze.date}_${freeze.habitId}",
                    now
                )
            }
            if (reminder != null) {
                SyncMetadataHelper.markDeletedForSync(
                    metaDao,
                    SyncEntityType.REMINDER,
                    reminder.id.toString(),
                    now
                )
            }
            SyncMetadataHelper.markDeletedForSync(
                metaDao,
                SyncEntityType.HABIT,
                habit.id.toString(),
                now
            )
            db.habitDao().delete(habit)
        }
        WidgetUpdater.refreshAll(context)
        return HabitDeleteUndoSnapshot(
            previousHabit = habit,
            previousReminder = reminder,
            wasFullyDeleted = true
        )
    }

    suspend fun deleteHabitWithScope(
        habit: HabitEntity,
        occurrenceDateIso: String,
        scope: RecurrenceScope
    ): HabitDeleteUndoSnapshot {
        val todayIso = DateKey.today().toIsoString()
        return when (scope) {
            RecurrenceScope.THIS_ONLY -> {
                if (!RecurrenceEngine.isRecurring(habit)) {
                    deleteHabit(habit)
                } else {
                    db.habitDao().update(habit.withExcludedDate(occurrenceDateIso))
                    if (occurrenceDateIso == todayIso) {
                        cancelPendingSnoozesForHabit(habit.id)
                    }
                    WidgetUpdater.refreshAll(context)
                    HabitDeleteUndoSnapshot(
                        previousHabit = habit,
                        previousReminder = null,
                        wasFullyDeleted = false
                    )
                }
            }
            RecurrenceScope.THIS_AND_FOLLOWING -> {
                if (occurrenceDateIso <= habit.startDate) {
                    deleteHabit(habit)
                } else {
                    val prevDayIso = (DateKey.parseOrNull(occurrenceDateIso) ?: DateKey.today()).plusDays(-1).toIsoString()
                    db.habitDao().update(
                        habit.copy(
                            endDate = prevDayIso,
                            repeatEndType = RepeatEndType.ON_DATE.name,
                            repeatEndCount = null
                        )
                    )
                    if (occurrenceDateIso <= todayIso) {
                        cancelPendingSnoozesForHabit(habit.id)
                    }
                    WidgetUpdater.refreshAll(context)
                    HabitDeleteUndoSnapshot(
                        previousHabit = habit,
                        previousReminder = null,
                        wasFullyDeleted = false
                    )
                }
            }
            RecurrenceScope.ALL -> deleteHabit(habit)
        }
    }

    suspend fun restoreHabitSnapshot(snapshot: HabitDeleteUndoSnapshot) {
        val now = System.currentTimeMillis()
        if (snapshot.wasFullyDeleted) {
            db.withTransaction {
                val metaDao = db.syncMetadataDao()
                db.habitDao().insert(snapshot.previousHabit)
                SyncMetadataHelper.clearDeletedForSync(
                    metaDao,
                    SyncEntityType.HABIT,
                    snapshot.previousHabit.id.toString(),
                    now
                )
                val prevRem = snapshot.previousReminder
                if (prevRem != null) {
                    db.reminderDao().upsert(prevRem)
                    SyncMetadataHelper.clearDeletedForSync(
                        metaDao,
                        SyncEntityType.REMINDER,
                        prevRem.id.toString(),
                        now
                    )
                }
            }
            val prevRem = snapshot.previousReminder
            if (prevRem != null && prevRem.enabled && snapshot.previousHabit.active) {
                AlarmScheduler.scheduleReminder(context, prevRem, snapshot.previousHabit.name)
            }
        } else {
            db.habitDao().update(snapshot.previousHabit)
            SyncMetadataHelper.markDirtyForSync(
                db.syncMetadataDao(),
                SyncEntityType.HABIT,
                snapshot.previousHabit.id.toString(),
                now
            )
            if (snapshot.previousHabit.active) {
                val reminder = db.reminderDao().getForHabit(snapshot.previousHabit.id)
                if (reminder != null && reminder.enabled) {
                    AlarmScheduler.scheduleReminder(context, reminder, snapshot.previousHabit.name)
                }
            }
        }
        WidgetUpdater.refreshAll(context)
    }

    suspend fun saveHabitWithScope(
        originalHabit: HabitEntity,
        editedHabit: HabitEntity,
        reminderDraft: ReminderDraft?,
        occurrenceDateIso: String,
        scope: RecurrenceScope
    ): Long {
        return when (scope) {
            RecurrenceScope.THIS_ONLY -> {
                // Exclude just this date on the original series and insert a standalone one-time habit
                db.habitDao().update(originalHabit.withExcludedDate(occurrenceDateIso))
                val singleCopy = editedHabit.copy(
                    id = 0L,
                    scope = HabitScope.DAY_ONLY.name,
                    startDate = occurrenceDateIso,
                    endDate = occurrenceDateIso,
                    repeatType = HabitRepeatType.NONE.name,
                    repeatInterval = 1,
                    repeatDaysMask = 0,
                    repeatEndType = RepeatEndType.NEVER.name,
                    repeatEndCount = null,
                    excludedDatesCsv = "",
                    createdAt = System.currentTimeMillis()
                )
                saveHabitWithReminder(singleCopy, reminderDraft)
            }
            RecurrenceScope.THIS_AND_FOLLOWING -> {
                if (occurrenceDateIso <= originalHabit.startDate) {
                    saveHabitWithReminder(
                        editedHabit.copy(excludedDatesCsv = originalHabit.excludedDatesCsv),
                        reminderDraft
                    )
                } else {
                    val prevDayIso = (DateKey.parseOrNull(occurrenceDateIso) ?: DateKey.today()).plusDays(-1).toIsoString()
                    db.habitDao().update(
                        originalHabit.copy(
                            endDate = prevDayIso,
                            repeatEndType = RepeatEndType.ON_DATE.name,
                            repeatEndCount = null
                        )
                    )
                    val newSeries = editedHabit.copy(
                        id = 0L,
                        startDate = occurrenceDateIso,
                        excludedDatesCsv = "",
                        createdAt = System.currentTimeMillis()
                    )
                    saveHabitWithReminder(newSeries, reminderDraft)
                }
            }
            RecurrenceScope.ALL -> {
                saveHabitWithReminder(
                    editedHabit.copy(excludedDatesCsv = originalHabit.excludedDatesCsv),
                    reminderDraft
                )
            }
        }
    }

    /**
     * Moves a single occurrence of [habit] on [occurrenceDateIso] to a new awake time range.
     * Recurring series are split via [RecurrenceScope.THIS_ONLY] so other occurrences stay intact,
     * while one-time habits are updated directly in place. Active reminders shift by the same delta.
     */
    suspend fun rescheduleHabitOccurrence(
        habit: HabitEntity,
        occurrenceDateIso: String,
        newStartMinutes: Int,
        newEndMinutes: Int
    ): Long {
        val safeStart = newStartMinutes.coerceIn(0, 1425)
        val safeEnd = newEndMinutes.coerceIn(safeStart + 15, 1440)
        val originalStart = habit.startMinutes ?: safeStart
        val isRecurring = RecurrenceEngine.isRecurring(habit)

        val editedHabit = habit.copy(
            allDay = false,
            startMinutes = safeStart,
            endMinutes = safeEnd
        )

        val existingReminder = db.reminderDao().getForHabit(habit.id)
        val shiftedDraft = if (existingReminder != null && existingReminder.enabled) {
            val delta = safeStart - originalStart
            val shiftedMinutes = (existingReminder.timeMinutes + delta).coerceIn(0, 1439)
            ReminderDraft(
                enabled = true,
                timeMinutes = shiftedMinutes,
                daysOfWeekMask = if (isRecurring) ReminderEntity.ALL_DAYS_MASK else existingReminder.daysOfWeekMask,
                soundType = existingReminder.soundTypeEnum(),
                soundUri = existingReminder.soundUri,
                backgroundImageUri = existingReminder.backgroundImageUri,
                snoozeMinutes = existingReminder.snoozeMinutes,
                vibrate = existingReminder.vibrate
            )
        } else {
            null
        }

        return if (isRecurring) {
            saveHabitWithScope(
                originalHabit = habit,
                editedHabit = editedHabit,
                reminderDraft = shiftedDraft,
                occurrenceDateIso = occurrenceDateIso,
                scope = RecurrenceScope.THIS_ONLY
            )
        } else {
            saveHabitWithReminder(editedHabit, shiftedDraft)
        }
    }

    suspend fun reorderHabitsInSlot(orderedHabits: List<HabitEntity>) {
        db.habitDao().updateAll(orderedHabits.mapIndexed { idx, h -> h.copy(sortOrder = idx) })
        WidgetUpdater.refreshAll(context)
    }

    suspend fun updateHabitPresets(habit: HabitEntity, presetsCsv: String) {
        db.habitDao().update(habit.copy(numberPresetsCsv = presetsCsv))
    }

    // --- Day Entries ---
    suspend fun toggleCheckHabit(dateIso: String, habitId: Long, refreshWidgets: Boolean = true): Boolean {
        val current = db.dayEntryDao().getEntry(dateIso, habitId)
        val newDone = !(current?.done ?: false)
        db.dayEntryDao().upsert(
            DayEntryEntity(
                date = dateIso,
                habitId = habitId,
                done = newDone,
                numberValue = current?.numberValue,
                updatedAt = System.currentTimeMillis()
            )
        )
        if (refreshWidgets) {
            WidgetUpdater.refreshHabitWidgets(context)
        }
        return newDone
    }

    suspend fun setCheckHabitDone(dateIso: String, habitId: Long, done: Boolean) {
        val current = db.dayEntryDao().getEntry(dateIso, habitId)
        db.dayEntryDao().upsert(
            DayEntryEntity(
                date = dateIso,
                habitId = habitId,
                done = done,
                numberValue = current?.numberValue,
                updatedAt = System.currentTimeMillis()
            )
        )
        WidgetUpdater.refreshHabitWidgets(context)
    }

    suspend fun setNumberHabitValue(dateIso: String, habit: HabitEntity, value: Double?) {
        val now = System.currentTimeMillis()
        val entryKey = "${dateIso}_${habit.id}"
        if (value == null || value <= 0.0) {
            db.withTransaction {
                SyncMetadataHelper.markDeletedForSync(
                    db.syncMetadataDao(),
                    SyncEntityType.DAY_ENTRY,
                    entryKey,
                    now
                )
                db.dayEntryDao().delete(dateIso, habit.id)
            }
        } else {
            val isDone = isNumberValueCompleted(habit, value)
            db.withTransaction {
                db.dayEntryDao().upsert(
                    DayEntryEntity(
                        date = dateIso,
                        habitId = habit.id,
                        done = isDone,
                        numberValue = value,
                        updatedAt = now
                    )
                )
                if (db.syncMetadataDao().getByLocal(SyncEntityType.DAY_ENTRY, entryKey)?.deleted == true) {
                    SyncMetadataHelper.clearDeletedForSync(
                        db.syncMetadataDao(),
                        SyncEntityType.DAY_ENTRY,
                        entryKey,
                        now
                    )
                }
            }
        }
        WidgetUpdater.refreshHabitWidgets(context)
    }

    suspend fun markHabitMissed(
        dateIso: String,
        habitId: Long,
        missed: Boolean = true,
        refreshWidgets: Boolean = true
    ) {
        val now = System.currentTimeMillis()
        val entryKey = "${dateIso}_${habitId}"
        if (missed) {
            db.withTransaction {
                db.dayEntryDao().upsert(
                    DayEntryEntity(
                        date = dateIso,
                        habitId = habitId,
                        done = false,
                        numberValue = null,
                        missed = true,
                        updatedAt = now
                    )
                )
                if (db.syncMetadataDao().getByLocal(SyncEntityType.DAY_ENTRY, entryKey)?.deleted == true) {
                    SyncMetadataHelper.clearDeletedForSync(
                        db.syncMetadataDao(),
                        SyncEntityType.DAY_ENTRY,
                        entryKey,
                        now
                    )
                }
            }
        } else {
            db.withTransaction {
                SyncMetadataHelper.markDeletedForSync(
                    db.syncMetadataDao(),
                    SyncEntityType.DAY_ENTRY,
                    entryKey,
                    now
                )
                db.dayEntryDao().delete(dateIso, habitId)
            }
        }
        if (refreshWidgets) {
            WidgetUpdater.refreshHabitWidgets(context)
        }
    }

    suspend fun markHabitDoneFromAlarm(habitId: Long) {
        val habit = db.habitDao().getById(habitId) ?: return
        val todayIso = DateKey.today().toIsoString()
        val current = db.dayEntryDao().getEntry(todayIso, habitId)
        val value = if (habit.habitTypeEnum() == HabitType.NUMBER) {
            current?.numberValue ?: habit.targetValue ?: habit.parsedPresets().firstOrNull() ?: 1.0
        } else null
        db.dayEntryDao().upsert(
            DayEntryEntity(
                date = todayIso,
                habitId = habitId,
                done = true,
                numberValue = value,
                updatedAt = System.currentTimeMillis()
            )
        )
        WidgetUpdater.refreshHabitWidgets(context)
    }

    // --- Day Notes ---
    suspend fun saveDayNote(dateIso: String, text: String) {
        val now = System.currentTimeMillis()
        if (text.isBlank()) {
            db.withTransaction {
                SyncMetadataHelper.markDeletedForSync(
                    db.syncMetadataDao(),
                    SyncEntityType.DAY_NOTE,
                    dateIso,
                    now
                )
                db.dayNoteDao().deleteByDate(dateIso)
            }
        } else {
            db.withTransaction {
                db.dayNoteDao().upsert(
                    DayNoteEntity(
                        date = dateIso,
                        text = text,
                        updatedAt = now
                    )
                )
                if (db.syncMetadataDao().getByLocal(SyncEntityType.DAY_NOTE, dateIso)?.deleted == true) {
                    SyncMetadataHelper.clearDeletedForSync(
                        db.syncMetadataDao(),
                        SyncEntityType.DAY_NOTE,
                        dateIso,
                        now
                    )
                }
            }
        }
    }

    // --- Voice Notes ---
    suspend fun renameVoiceNote(note: VoiceNoteEntity, newTitle: String) {
        val trimmed = newTitle.trim()
        db.voiceNoteDao().update(note.copy(title = trimmed))
        runCatching {
            (context.applicationContext as? com.example.AdatyApplication)
                ?.cloudSyncEngine?.notifyVoiceNoteRenamed(note.id, trimmed)
        }
    }

    suspend fun deleteVoiceNote(note: VoiceNoteEntity) {
        db.voiceNoteDao().delete(note)
        runCatching { File(note.filePath).delete() }
        runCatching {
            (context.applicationContext as? com.example.AdatyApplication)
                ?.cloudSyncEngine?.notifyLocalMediaDeleted(com.example.data.SyncEntityType.VOICE_NOTE, note.id)
        }
    }

    // --- Day Photos ---
    fun createNewDayPhotoFile(dateIso: String): File {
        val dir = File(context.filesDir, "day_photos")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "photo_${dateIso}_${System.currentTimeMillis()}.jpg")
    }

    suspend fun addDayPhotoFromFile(
        dateIso: String,
        title: String,
        file: File,
        exportToGallery: Boolean = true
    ): Long {
        if (exportToGallery) {
            runCatching {
                com.example.util.DeviceMediaExporter.exportPhotoToGallery(
                    context = context.applicationContext,
                    sourceFile = file
                )
            }
        }
        return db.dayPhotoDao().insert(
            DayPhotoEntity(
                date = dateIso,
                title = title.trim().ifEmpty { "Foto $dateIso" },
                filePath = file.absolutePath,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun addDayPhotoFromUri(dateIso: String, title: String, sourceUri: Uri): Long? {
        return runCatching {
            val destFile = createNewDayPhotoFile(dateIso)
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (!destFile.exists() || destFile.length() == 0L) return null
            addDayPhotoFromFile(dateIso, title, destFile, exportToGallery = false)
        }.getOrNull()
    }

    suspend fun renameDayPhoto(photo: DayPhotoEntity, newTitle: String) {
        db.dayPhotoDao().update(photo.copy(title = newTitle.trim().ifEmpty { photo.title }))
    }

    suspend fun deleteDayPhoto(photo: DayPhotoEntity) {
        db.dayPhotoDao().delete(photo)
        runCatching { File(photo.filePath).delete() }
        runCatching {
            (context.applicationContext as? com.example.AdatyApplication)
                ?.cloudSyncEngine?.notifyLocalMediaDeleted(com.example.data.SyncEntityType.DAY_PHOTO, photo.id)
        }
    }

    // --- Goals ---
    suspend fun addGoal(
        scope: GoalScope,
        periodKey: String,
        text: String,
        parentGoalId: Long? = null,
        category: String? = null,
        targetDate: String? = null
    ): Long {
        val existing = db.goalDao().getForPeriod(scope.name, periodKey)
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val id = db.goalDao().insert(
            GoalEntity(
                scope = scope.name,
                periodKey = periodKey,
                text = text.trim(),
                done = false,
                sortOrder = nextOrder,
                parentGoalId = parentGoalId,
                category = category?.trim()?.takeIf { it.isNotEmpty() },
                targetDate = targetDate?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
        WidgetUpdater.refreshGoalWidgets(context)
        return id
    }

    suspend fun toggleGoal(goal: GoalEntity) {
        db.withTransaction {
            val allGoals = db.goalDao().getAll()
            val updates = GoalTreeEngine.computeToggleUpdates(goal, !goal.done, allGoals)
            if (updates.isNotEmpty()) {
                db.goalDao().updateAll(updates)
            }
        }
        WidgetUpdater.refreshGoalWidgets(context)
    }

    suspend fun copyGoalToPeriod(
        goal: GoalEntity,
        targetScope: GoalScope,
        targetPeriodKey: String,
        includeChildren: Boolean = true
    ): Int {
        val insertedCount = db.withTransaction {
            val allGoals = db.goalDao().getAll()
            val currentRoot = allGoals.firstOrNull { it.id == goal.id } ?: goal
            val existingTarget = db.goalDao().getForPeriod(targetScope.name, targetPeriodKey)
            var nextOrder = (existingTarget.maxOfOrNull { it.sortOrder } ?: -1) + 1

            val rootGroupId = currentRoot.linkedGroupId?.takeIf { it.isNotBlank() }
                ?: java.util.UUID.randomUUID().toString()
            if (currentRoot.linkedGroupId != rootGroupId) {
                db.goalDao().update(currentRoot.copy(linkedGroupId = rootGroupId))
            }

            val newRootId = db.goalDao().insert(
                GoalEntity(
                    scope = targetScope.name,
                    periodKey = targetPeriodKey,
                    text = currentRoot.text,
                    done = currentRoot.done,
                    sortOrder = nextOrder++,
                    parentGoalId = null,
                    carriedOverFrom = currentRoot.periodKey,
                    category = currentRoot.category,
                    targetDate = currentRoot.targetDate,
                    linkedGroupId = rootGroupId
                )
            )
            var count = 1

            if (includeChildren) {
                val descendantsMap = GoalTreeEngine.collectDescendants(currentRoot.id, allGoals)
                val queue = ArrayDeque<Pair<Long, Long>>()
                queue.add(currentRoot.id to newRootId)
                while (queue.isNotEmpty()) {
                    val (oldParentId, newParentId) = queue.removeFirst()
                    val children = descendantsMap[oldParentId].orEmpty()
                    for (child in children) {
                        val childGroupId = child.linkedGroupId?.takeIf { it.isNotBlank() }
                            ?: java.util.UUID.randomUUID().toString()
                        if (child.linkedGroupId != childGroupId) {
                            db.goalDao().update(child.copy(linkedGroupId = childGroupId))
                        }
                        val newChildId = db.goalDao().insert(
                            GoalEntity(
                                scope = targetScope.name,
                                periodKey = targetPeriodKey,
                                text = child.text,
                                done = child.done,
                                sortOrder = nextOrder++,
                                parentGoalId = newParentId,
                                carriedOverFrom = child.periodKey,
                                category = child.category,
                                targetDate = child.targetDate,
                                linkedGroupId = childGroupId
                            )
                        )
                        count++
                        queue.add(child.id to newChildId)
                    }
                }
            }
            count
        }
        WidgetUpdater.refreshGoalWidgets(context)
        return insertedCount
    }

    suspend fun updateGoal(goal: GoalEntity) {
        db.withTransaction {
            val allGoals = db.goalDao().getAll()
            val updates = GoalTreeEngine.computeLinkedMetadataUpdates(goal, allGoals)
            if (updates.isNotEmpty()) {
                db.goalDao().updateAll(updates)
            } else {
                db.goalDao().update(goal)
            }
        }
        WidgetUpdater.refreshGoalWidgets(context)
    }

    suspend fun updateGoalParent(goal: GoalEntity, parentGoalId: Long?) {
        db.withTransaction {
            val allGoals = db.goalDao().getAll()
            val updated = goal.copy(parentGoalId = parentGoalId)
            val replaced = allGoals.map { if (it.id == goal.id) updated else it }
            db.goalDao().update(updated)
            // Re-evaluate completion of new & old parents safely
            val propagated = GoalTreeEngine.computeToggleUpdates(updated, updated.done, replaced)
            if (propagated.isNotEmpty()) {
                db.goalDao().updateAll(propagated)
            }
        }
        WidgetUpdater.refreshGoalWidgets(context)
    }

    suspend fun deleteGoal(goal: GoalEntity): List<GoalEntity> {
        val now = System.currentTimeMillis()
        val deleted = db.withTransaction {
            val allGoals = db.goalDao().getAll()
            val current = allGoals.firstOrNull { it.id == goal.id } ?: goal
            val toDelete = GoalTreeEngine.collectLinkedGroupForDelete(current, allGoals)
            val ids = toDelete.map { it.id }
            if (ids.isNotEmpty()) {
                val metaDao = db.syncMetadataDao()
                ids.forEach { id ->
                    SyncMetadataHelper.markDeletedForSync(
                        metaDao,
                        SyncEntityType.GOAL,
                        id.toString(),
                        now
                    )
                }
                db.goalDao().clearParentLinksForIds(ids)
                db.goalDao().deleteGoals(toDelete)
            }
            toDelete
        }
        WidgetUpdater.refreshGoalWidgets(context)
        return deleted
    }

    suspend fun restoreGoal(goal: GoalEntity) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.goalDao().insert(goal)
            SyncMetadataHelper.clearDeletedForSync(
                db.syncMetadataDao(),
                SyncEntityType.GOAL,
                goal.id.toString(),
                now
            )
        }
        WidgetUpdater.refreshGoalWidgets(context)
    }

    suspend fun restoreGoals(goals: List<GoalEntity>) {
        if (goals.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            val metaDao = db.syncMetadataDao()
            db.goalDao().insertAll(goals)
            goals.forEach { g ->
                SyncMetadataHelper.clearDeletedForSync(
                    metaDao,
                    SyncEntityType.GOAL,
                    g.id.toString(),
                    now
                )
            }
        }
        WidgetUpdater.refreshGoalWidgets(context)
    }

    /**
     * Links two existing goals (and any peers already in either group) into one synced group,
     * aligning text/category/targetDate/done state with [source].
     */
    suspend fun linkGoalsTogether(source: GoalEntity, target: GoalEntity) {
        if (source.id == target.id) return
        db.withTransaction {
            val allGoals = db.goalDao().getAll()
            val freshSource = allGoals.firstOrNull { it.id == source.id } ?: source
            val freshTarget = allGoals.firstOrNull { it.id == target.id } ?: target
            val groupId = freshSource.linkedGroupId?.takeIf { it.isNotBlank() }
                ?: freshTarget.linkedGroupId?.takeIf { it.isNotBlank() }
                ?: java.util.UUID.randomUUID().toString()
            val oldTargetGroup = freshTarget.linkedGroupId?.takeIf { it.isNotBlank() && it != groupId }

            val merged = allGoals.map { g ->
                when {
                    g.id == freshSource.id -> g.copy(linkedGroupId = groupId)
                    g.id == freshTarget.id || (oldTargetGroup != null && g.linkedGroupId == oldTargetGroup) || g.linkedGroupId == groupId -> {
                        g.copy(
                            linkedGroupId = groupId,
                            text = freshSource.text,
                            category = freshSource.category,
                            targetDate = freshSource.targetDate,
                            done = freshSource.done
                        )
                    }
                    else -> g
                }
            }
            val changed = merged.zip(allGoals).mapNotNull { (next, prev) -> if (next != prev) next else null }
            if (changed.isNotEmpty()) {
                db.goalDao().updateAll(changed)
            }
            val syncedSource = merged.first { it.id == freshSource.id }
            val propagated = GoalTreeEngine.computeToggleUpdates(syncedSource, syncedSource.done, merged)
            if (propagated.isNotEmpty()) {
                db.goalDao().updateAll(propagated)
            }
        }
        WidgetUpdater.refreshGoalWidgets(context)
    }

    /**
     * Detaches [goal] from its synced group so future edits/toggles/deletions are independent.
     */
    suspend fun unlinkGoalSync(goal: GoalEntity) {
        db.withTransaction {
            val gid = goal.linkedGroupId?.takeIf { it.isNotBlank() } ?: return@withTransaction
            db.goalDao().update(goal.copy(linkedGroupId = null))
            val remaining = db.goalDao().getByLinkedGroupId(gid)
            if (remaining.size == 1) {
                db.goalDao().update(remaining.first().copy(linkedGroupId = null))
            }
        }
        WidgetUpdater.refreshGoalWidgets(context)
    }

    suspend fun reorderGoals(orderedGoals: List<GoalEntity>) {
        db.goalDao().updateAll(orderedGoals.mapIndexed { idx, g -> g.copy(sortOrder = idx) })
        WidgetUpdater.refreshGoalWidgets(context)
    }

    suspend fun carryOverGoals(
        scope: GoalScope,
        fromPeriodKey: String,
        toPeriodKey: String
    ): Int {
        val added = db.withTransaction {
            val sourceUnfinished = db.goalDao().getForPeriod(scope.name, fromPeriodKey).filter { !it.done }
            if (sourceUnfinished.isEmpty()) return@withTransaction 0
            val existingTarget = db.goalDao().getForPeriod(scope.name, toPeriodKey)
            val existingTexts = HashSet<String>(existingTarget.size * 2 + 4)
            var maxOrder = -1
            for (g in existingTarget) {
                existingTexts.add(g.text.trim().lowercase())
                if (g.sortOrder > maxOrder) maxOrder = g.sortOrder
            }
            var nextOrder = maxOrder + 1
            val toInsert = ArrayList<GoalEntity>(sourceUnfinished.size)
            for (goal in sourceUnfinished) {
                val normalized = goal.text.trim().lowercase()
                if (!existingTexts.add(normalized)) continue
                toInsert.add(
                    GoalEntity(
                        scope = scope.name,
                        periodKey = toPeriodKey,
                        text = goal.text,
                        done = false,
                        sortOrder = nextOrder++,
                        parentGoalId = goal.parentGoalId,
                        carriedOverFrom = fromPeriodKey,
                        category = goal.category,
                        targetDate = goal.targetDate
                    )
                )
            }
            if (toInsert.isNotEmpty()) {
                db.goalDao().insertAll(toInsert)
            }
            toInsert.size
        }
        if (added > 0) WidgetUpdater.refreshGoalWidgets(context)
        return added
    }

    // --- Streak Freezes ---
    suspend fun applyAutoFreezesIfNeeded(prefetchedSettings: AppSettings? = null) {
        val settings = prefetchedSettings ?: settingsStore.settingsFlow.first()
        if (settings.freezeMode == FreezeMode.MANUAL_ONLY) return
        val habits = db.habitDao().getAll()
        if (habits.isEmpty()) return
        val entriesByDate = buildEntriesMap(db.dayEntryDao().getAll())
        val freezes = db.streakFreezeDao().getAll()
        val toInsert = StreakEngine.findAutoFreezeCandidates(
            habits = habits,
            entriesByDate = entriesByDate,
            freezes = freezes,
            settings = settings
        )
        if (toInsert.isNotEmpty()) {
            db.streakFreezeDao().insertAll(toInsert)
            WidgetUpdater.refreshHabitWidgets(context)
        }
    }

    suspend fun applyManualFreeze(dateIso: String, habitId: Long): Boolean {
        val settings = settingsStore.settingsFlow.first()
        val habits = db.habitDao().getAll()
        val entriesByDate = buildEntriesMap(db.dayEntryDao().getAll())
        val freezes = db.streakFreezeDao().getAll()
        val dateKey = DateKey.parseOrNull(dateIso) ?: return false
        val budget = StreakEngine.computeFreezeBudget(
            monthKey = MonthKey(dateKey.year, dateKey.month),
            habits = habits,
            entriesByDate = entriesByDate,
            freezes = freezes,
            freezeMode = settings.freezeMode
        )
        if (budget.remaining <= 0) return false
        db.streakFreezeDao().upsert(
            StreakFreezeEntity(
                date = dateIso,
                habitId = habitId,
                createdAt = System.currentTimeMillis()
            )
        )
        WidgetUpdater.refreshHabitWidgets(context)
        return true
    }

    // --- Copy Last Month into Target Month ---
    suspend fun copyLastMonthInto(targetMonth: MonthKey): Int {
        val prevMonth = targetMonth.plusMonths(-1)
        val prevPrefix = prevMonth.toIsoString()
        val targetPrefix = targetMonth.toIsoString()
        val targetStart = targetMonth.firstDate().toIsoString()
        val targetEnd = targetMonth.lastDate().toIsoString()

        val copiedCount = db.withTransaction {
            val allHabits = db.habitDao().getAll()
            val existingInTargetNames = HashSet<String>(allHabits.size * 2 + 4)
            val habitsToInsert = ArrayList<HabitEntity>()
            val now = System.currentTimeMillis()
            for (h in allHabits) {
                if (h.active && h.appliesToDate(targetStart)) {
                    existingInTargetNames.add(h.name.trim().lowercase())
                }
            }
            // Copy ALL_MONTH habits from previous month (FROM_DATE habits already carry over naturally)
            for (h in allHabits) {
                if (!h.active || h.habitScopeEnum() != HabitScope.ALL_MONTH || !h.startDate.startsWith(prevPrefix)) {
                    continue
                }
                val key = h.name.trim().lowercase()
                if (!existingInTargetNames.add(key)) continue
                habitsToInsert.add(
                    h.copy(
                        id = 0L,
                        startDate = targetStart,
                        endDate = targetEnd,
                        createdAt = now
                    )
                )
            }

            // Copy month goals from previous month without duplicates
            val prevGoals = db.goalDao().getForPeriod(GoalScope.MONTH.name, prevPrefix)
            val existingGoals = db.goalDao().getForPeriod(GoalScope.MONTH.name, targetPrefix)
            val existingGoalTexts = HashSet<String>(existingGoals.size * 2 + 4)
            var maxGoalOrder = -1
            for (g in existingGoals) {
                existingGoalTexts.add(g.text.trim().lowercase())
                if (g.sortOrder > maxGoalOrder) maxGoalOrder = g.sortOrder
            }
            var nextGoalOrder = maxGoalOrder + 1
            val goalsToInsert = ArrayList<GoalEntity>(prevGoals.size)
            for (g in prevGoals) {
                val key = g.text.trim().lowercase()
                if (!existingGoalTexts.add(key)) continue
                goalsToInsert.add(
                    GoalEntity(
                        scope = GoalScope.MONTH.name,
                        periodKey = targetPrefix,
                        text = g.text,
                        done = false,
                        sortOrder = nextGoalOrder++,
                        carriedOverFrom = prevPrefix
                    )
                )
            }

            if (habitsToInsert.isNotEmpty()) {
                db.habitDao().insertAll(habitsToInsert)
            }
            if (goalsToInsert.isNotEmpty()) {
                db.goalDao().insertAll(goalsToInsert)
            }
            habitsToInsert.size + goalsToInsert.size
        }

        if (copiedCount > 0) WidgetUpdater.refreshAll(context)
        return copiedCount
    }

    // --- Export & Full Backup/Restore ---
    suspend fun createExportZip(scope: ExportScope, monthKey: MonthKey): File =
        ExportBackupManager.createExportZip(context, db, settingsStore, scope, monthKey)

    suspend fun createExportZipForRange(startDate: DateKey, endDate: DateKey, isAllTime: Boolean): File =
        ExportBackupManager.createExportZipForRange(context, db, settingsStore, startDate, endDate, isAllTime)

    suspend fun buildCopyForAiText(scope: ExportScope, monthKey: MonthKey): String =
        ExportBackupManager.buildCopyForAiText(db, settingsStore, scope, monthKey)

    suspend fun buildCopyForAiTextForRange(startDate: DateKey, endDate: DateKey, isAllTime: Boolean): String =
        ExportBackupManager.buildCopyForAiTextForRange(db, settingsStore, startDate, endDate, isAllTime)

    suspend fun createFullBackup(destUri: Uri) =
        ExportBackupManager.createFullBackupToUri(context, db, settingsStore, destUri)

    suspend fun restoreFullBackup(srcUri: Uri) =
        ExportBackupManager.restoreFullBackupFromUri(context, db, settingsStore, srcUri)

    companion object {
        fun buildEntriesMap(entries: List<DayEntryEntity>): Map<String, Map<Long, DayEntryEntity>> {
            if (entries.isEmpty()) return emptyMap()
            val result = HashMap<String, HashMap<Long, DayEntryEntity>>((entries.size / 4).coerceAtLeast(8))
            for (entry in entries) {
                val byHabit = result.getOrPut(entry.date) { HashMap(8) }
                byHabit[entry.habitId] = entry
            }
            return result
        }

        fun isNumberValueCompleted(habit: HabitEntity, value: Double?): Boolean {
            if (value == null || value <= 0.0) return false
            val target = habit.targetValue
            return if (target != null && target > 0.0) value >= target else true
        }

        fun isEntryCompleted(habit: HabitEntity, entry: DayEntryEntity?): Boolean {
            if (entry == null || entry.missed) return false
            return when (habit.habitTypeEnum()) {
                HabitType.CHECK -> entry.done
                HabitType.NUMBER -> isNumberValueCompleted(habit, entry.numberValue)
            }
        }

        fun computeDayCounts(
            dateIso: String,
            allHabits: List<HabitEntity>,
            entriesForDate: Map<Long, DayEntryEntity>
        ): DayCompletionCounts {
            var total = 0
            var completed = 0
            for (habit in allHabits) {
                if (!habit.appliesToDate(dateIso)) continue
                total++
                if (isEntryCompleted(habit, entriesForDate[habit.id])) completed++
            }
            if (total == 0) {
                return DayCompletionCounts(0, 0, 0f, DayCompletionState.EMPTY)
            }
            val score = completed.toFloat() / total.toFloat()
            val state = when {
                score >= 0.75f -> DayCompletionState.GOOD
                score >= 0.35f -> DayCompletionState.MIXED
                else -> DayCompletionState.BAD
            }
            return DayCompletionCounts(total, completed, score, state)
        }

        fun computeDaySummary(
            dateIso: String,
            allHabits: List<HabitEntity>,
            entriesForDate: Map<Long, DayEntryEntity>
        ): DaySummary {
            val applicable = allHabits.filter { it.appliesToDate(dateIso) }
            if (applicable.isEmpty()) {
                return DaySummary(
                    dateIso = dateIso,
                    totalHabits = 0,
                    completedHabits = 0,
                    score = 0f,
                    state = DayCompletionState.EMPTY,
                    habitMarks = emptyList()
                )
            }
            var completed = 0
            val marks = applicable.map { habit ->
                val isDone = isEntryCompleted(habit, entriesForDate[habit.id])
                if (isDone) completed++
                HabitMark(habitId = habit.id, colorHex = habit.colorHex, completed = isDone)
            }
            val score = completed.toFloat() / applicable.size.toFloat()
            val state = when {
                score >= 0.75f -> DayCompletionState.GOOD
                score >= 0.35f -> DayCompletionState.MIXED
                else -> DayCompletionState.BAD
            }
            return DaySummary(
                dateIso = dateIso,
                totalHabits = applicable.size,
                completedHabits = completed,
                score = score,
                state = state,
                habitMarks = marks
            )
        }

        fun isDayPerfect(
            dateIso: String,
            allHabits: List<HabitEntity>,
            entriesForDate: Map<Long, DayEntryEntity>
        ): Boolean {
            var count = 0
            for (habit in allHabits) {
                if (!habit.appliesToDate(dateIso)) continue
                count++
                if (!isEntryCompleted(habit, entriesForDate[habit.id])) {
                    return false
                }
            }
            return count > 0
        }
    }
}

data class ReminderDraft(
    val enabled: Boolean = false,
    val timeMinutes: Int = 8 * 60,
    val daysOfWeekMask: Int = ReminderEntity.ALL_DAYS_MASK,
    val soundType: AlarmSoundType = AlarmSoundType.SYSTEM,
    val soundUri: String? = null,
    val backgroundImageUri: String? = null,
    val snoozeMinutes: Int = 10,
    val vibrate: Boolean = true
)
