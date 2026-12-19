package com.example.data

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import com.example.alarm.AlarmScheduler
import com.example.export.ExportBackupManager
import com.example.export.ExportScope
import com.example.streak.StreakEngine
import com.example.util.DateKey
import com.example.util.MonthKey
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow
    val clock: ClockRepository = ClockRepository(context, db, settingsStore)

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
            db.slotDao().insert(
                SlotEntity(
                    name = "Tagesbeginn",
                    timeMinutes = 7 * 60,
                    sortOrder = 0,
                    defaultKey = "start"
                )
            )
            db.slotDao().insert(
                SlotEntity(
                    name = "Mittag",
                    timeMinutes = 12 * 60,
                    sortOrder = 1,
                    defaultKey = "midday"
                )
            )
            db.slotDao().insert(
                SlotEntity(
                    name = "Tagesende",
                    timeMinutes = 19 * 60,
                    sortOrder = 2,
                    defaultKey = "end"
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
        val all = db.slotDao().getAll()
        if (all.size <= 1) return false
        val fallback = all.first { it.id != slot.id }
        db.habitDao().moveHabitsToSlot(slot.id, fallback.id)
        db.slotDao().delete(slot)
        WidgetUpdater.refreshAll(context)
        return true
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
                snoozeMinutes = reminderDraft.snoozeMinutes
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

    suspend fun deleteHabit(habit: HabitEntity) {
        val reminder = db.reminderDao().getForHabit(habit.id)
        if (reminder != null) {
            AlarmScheduler.cancelReminder(context, reminder.id)
        }
        db.habitDao().delete(habit)
        WidgetUpdater.refreshAll(context)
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
        if (value == null || value <= 0.0) {
            db.dayEntryDao().delete(dateIso, habit.id)
        } else {
            val isDone = isNumberValueCompleted(habit, value)
            db.dayEntryDao().upsert(
                DayEntryEntity(
                    date = dateIso,
                    habitId = habit.id,
                    done = isDone,
                    numberValue = value,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        WidgetUpdater.refreshHabitWidgets(context)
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
        if (text.isBlank()) {
            db.dayNoteDao().deleteByDate(dateIso)
        } else {
            db.dayNoteDao().upsert(
                DayNoteEntity(
                    date = dateIso,
                    text = text,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    // --- Voice Notes ---
    suspend fun renameVoiceNote(note: VoiceNoteEntity, newTitle: String) {
        db.voiceNoteDao().update(note.copy(title = newTitle.trim()))
    }

    suspend fun deleteVoiceNote(note: VoiceNoteEntity) {
        db.voiceNoteDao().delete(note)
        runCatching { File(note.filePath).delete() }
    }

    // --- Day Photos ---
    fun createNewDayPhotoFile(dateIso: String): File {
        val dir = File(context.filesDir, "day_photos")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "photo_${dateIso}_${System.currentTimeMillis()}.jpg")
    }

    suspend fun addDayPhotoFromFile(dateIso: String, title: String, file: File): Long {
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
            addDayPhotoFromFile(dateIso, title, destFile)
        }.getOrNull()
    }

    suspend fun renameDayPhoto(photo: DayPhotoEntity, newTitle: String) {
        db.dayPhotoDao().update(photo.copy(title = newTitle.trim().ifEmpty { photo.title }))
    }

    suspend fun deleteDayPhoto(photo: DayPhotoEntity) {
        db.dayPhotoDao().delete(photo)
        runCatching { File(photo.filePath).delete() }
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
        db.goalDao().update(goal.copy(done = !goal.done))
        WidgetUpdater.refreshGoalWidgets(context)
    }

    suspend fun updateGoal(goal: GoalEntity) {
        db.goalDao().update(goal)
        WidgetUpdater.refreshGoalWidgets(context)
    }

    suspend fun deleteGoal(goal: GoalEntity) {
        db.goalDao().clearParentLinks(goal.id)
        db.goalDao().delete(goal)
        WidgetUpdater.refreshGoalWidgets(context)
    }

    suspend fun restoreGoal(goal: GoalEntity) {
        db.goalDao().insert(goal)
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
        val sourceUnfinished = db.goalDao().getForPeriod(scope.name, fromPeriodKey).filter { !it.done }
        if (sourceUnfinished.isEmpty()) return 0
        val existingTarget = db.goalDao().getForPeriod(scope.name, toPeriodKey)
        val existingTexts = existingTarget.map { it.text.trim().lowercase() }.toSet()
        var nextOrder = (existingTarget.maxOfOrNull { it.sortOrder } ?: -1) + 1
        var added = 0
        for (goal in sourceUnfinished) {
            if (goal.text.trim().lowercase() in existingTexts) continue
            db.goalDao().insert(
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
            added++
        }
        if (added > 0) WidgetUpdater.refreshGoalWidgets(context)
        return added
    }

    // --- Streak Freezes ---
    suspend fun applyAutoFreezesIfNeeded() {
        val settings = settingsStore.settingsFlow.first()
        val habits = db.habitDao().getAll()
        val entriesByDate = db.dayEntryDao().getAll()
            .groupBy { it.date }
            .mapValues { (_, list) -> list.associateBy { it.habitId } }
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
        val entriesByDate = db.dayEntryDao().getAll()
            .groupBy { it.date }
            .mapValues { (_, list) -> list.associateBy { it.habitId } }
        val freezes = db.streakFreezeDao().getAll()
        val dateKey = DateKey.parse(dateIso)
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

        val allHabits = db.habitDao().getAll()
        val existingInTargetNames = allHabits
            .filter { it.active && it.appliesToDate(targetStart) }
            .map { it.name.trim().lowercase() }
            .toHashSet()

        // Copy ALL_MONTH habits from previous month (FROM_DATE habits already carry over naturally)
        val prevMonthScopedHabits = allHabits.filter {
            it.active && it.habitScopeEnum() == HabitScope.ALL_MONTH && it.startDate.startsWith(prevPrefix)
        }

        var copiedCount = 0
        for (h in prevMonthScopedHabits) {
            if (h.name.trim().lowercase() in existingInTargetNames) continue
            db.habitDao().insert(
                h.copy(
                    id = 0L,
                    startDate = targetStart,
                    endDate = targetEnd,
                    createdAt = System.currentTimeMillis()
                )
            )
            existingInTargetNames.add(h.name.trim().lowercase())
            copiedCount++
        }

        // Copy month goals from previous month without duplicates
        val prevGoals = db.goalDao().getForPeriod(GoalScope.MONTH.name, prevPrefix)
        val existingGoals = db.goalDao().getForPeriod(GoalScope.MONTH.name, targetPrefix)
        val existingGoalTexts = existingGoals.map { it.text.trim().lowercase() }.toHashSet()
        var nextGoalOrder = (existingGoals.maxOfOrNull { it.sortOrder } ?: -1) + 1
        for (g in prevGoals) {
            if (g.text.trim().lowercase() in existingGoalTexts) continue
            db.goalDao().insert(
                GoalEntity(
                    scope = GoalScope.MONTH.name,
                    periodKey = targetPrefix,
                    text = g.text,
                    done = false,
                    sortOrder = nextGoalOrder++,
                    carriedOverFrom = prevPrefix
                )
            )
            existingGoalTexts.add(g.text.trim().lowercase())
            copiedCount++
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
        fun isNumberValueCompleted(habit: HabitEntity, value: Double?): Boolean {
            if (value == null || value <= 0.0) return false
            val target = habit.targetValue
            return if (target != null && target > 0.0) value >= target else true
        }

        fun isEntryCompleted(habit: HabitEntity, entry: DayEntryEntity?): Boolean {
            if (entry == null) return false
            return when (habit.habitTypeEnum()) {
                HabitType.CHECK -> entry.done
                HabitType.NUMBER -> isNumberValueCompleted(habit, entry.numberValue)
            }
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
    val snoozeMinutes: Int = 10
)
