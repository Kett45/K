package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.Immutable
import com.example.AdatyApplication
import com.example.alarm.AlarmScheduler
import com.example.data.AdatyRepository
import com.example.data.AppLanguage
import com.example.data.AppSettings
import com.example.data.DayEntryEntity
import com.example.data.DayGoalsPosition
import com.example.data.DaySummary
import com.example.data.FirstDayMode
import com.example.data.FreezeMode
import com.example.data.GoalEntity
import com.example.data.GoalScope
import com.example.data.HabitEntity
import com.example.data.ReminderDraft
import com.example.data.ReminderEntity
import com.example.data.SlotEntity
import com.example.data.StreakFreezeEntity
import com.example.data.ThemeMode
import com.example.data.VoiceNoteEntity
import com.example.export.ExportScope
import com.example.streak.FreezeBudget
import com.example.streak.HabitStreakInfo
import com.example.streak.StreakEngine
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class UndoEvent(
    val message: String,
    val undoLabel: String,
    val onUndo: () -> Unit
)

@Immutable
data class AdatyUiState(
    val settings: AppSettings = AppSettings(),
    val slots: List<SlotEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val entriesByDate: Map<String, Map<Long, DayEntryEntity>> = emptyMap(),
    val notesByDate: Map<String, String> = emptyMap(),
    val goals: List<GoalEntity> = emptyList(),
    val remindersByHabitId: Map<Long, ReminderEntity> = emptyMap(),
    val voiceNotesByDate: Map<String, List<VoiceNoteEntity>> = emptyMap(),
    val freezes: List<StreakFreezeEntity> = emptyList(),
    val selectedMonth: MonthKey = MonthKey.current(),
    val selectedDate: DateKey = DateKey.today(),
    val selectedWeekKey: String = DateKey.today().toIsoWeekKey(),
    val selectedDayStreaks: Map<Long, HabitStreakInfo> = emptyMap(),
    val topActiveStreak: Int = 0,
    val selectedDayFreezeBudget: FreezeBudget = FreezeBudget(0, 0, 0, 0, 0),
    val selectedMonthFreezeBudget: FreezeBudget = FreezeBudget(0, 0, 0, 0, 0),
    val monthGridSummaries: Map<String, DaySummary> = emptyMap()
)

class AdatyViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as AdatyApplication).repository

    private val _selectedMonth = MutableStateFlow(MonthKey.current())
    private val _selectedDate = MutableStateFlow(DateKey.today())
    private val _selectedWeekKey = MutableStateFlow(DateKey.today().toIsoWeekKey())

    private val _undoEvents = MutableSharedFlow<UndoEvent>(extraBufferCapacity = 4)
    val undoEvents: SharedFlow<UndoEvent> = _undoEvents.asSharedFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private val dataFlow = combine(
        repo.settingsFlow,
        repo.slotsFlow,
        repo.habitsFlow,
        repo.entriesFlow,
        repo.notesFlow
    ) { settings, slots, habits, entries, notes ->
        val entriesMap = entries.groupBy { it.date }
            .mapValues { (_, list) -> list.associateBy { it.habitId } }
        val notesMap = notes.associate { it.date to it.text }
        DataBundle(settings, slots, habits, entriesMap, notesMap)
    }.flowOn(Dispatchers.Default)

    private val metaFlow = combine(
        repo.goalsFlow,
        repo.remindersFlow,
        _selectedMonth,
        _selectedDate,
        _selectedWeekKey
    ) { goals, reminders, month, date, week ->
        MetaBundle(
            goals = goals,
            remindersByHabitId = reminders.associateBy { it.habitId },
            selectedMonth = month,
            selectedDate = date,
            selectedWeekKey = week
        )
    }.flowOn(Dispatchers.Default)

    private val mediaAndFreezeFlow = combine(repo.voiceNotesFlow, repo.freezesFlow) { voices, freezes ->
        Pair(voices.groupBy { it.date }, freezes)
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<AdatyUiState> = combine(dataFlow, metaFlow, mediaAndFreezeFlow) { d, m, (voiceMap, freezes) ->
        val dateKey = m.selectedDate
        val dateIso = dateKey.toIsoString()
        val sleepForDay = if (d.settings.differentSleepPerDay) {
            d.settings.perDaySleep[dateKey.isoDayOfWeek()]?.sleepMinutes ?: d.settings.defaultSleepMinutes
        } else {
            d.settings.defaultSleepMinutes
        }

        val applicableForDay = d.habits.filter { it.appliesToDate(dateIso) }
        val dayStreaks = applicableForDay.associate { habit ->
            habit.id to StreakEngine.computeHabitStreakInfo(
                habit = habit,
                entriesByDate = d.entriesByDate,
                freezes = freezes,
                referenceDate = dateKey,
                sleepMinutes = sleepForDay
            )
        }
        val topStreak = dayStreaks.values.maxOfOrNull { it.currentStreak } ?: 0

        val dayMonthKey = MonthKey(dateKey.year, dateKey.month)
        val dayFreezeBudget = StreakEngine.computeFreezeBudget(
            monthKey = dayMonthKey,
            habits = d.habits,
            entriesByDate = d.entriesByDate,
            freezes = freezes,
            freezeMode = d.settings.freezeMode
        )
        val monthFreezeBudget = if (m.selectedMonth == dayMonthKey) {
            dayFreezeBudget
        } else {
            StreakEngine.computeFreezeBudget(
                monthKey = m.selectedMonth,
                habits = d.habits,
                entriesByDate = d.entriesByDate,
                freezes = freezes,
                freezeMode = d.settings.freezeMode
            )
        }

        val weekRows = DateGridHelper.buildMonthGrid(m.selectedMonth, d.settings.resolvedStartIsoDay())
        val gridSummaries = HashMap<String, DaySummary>(42)
        for (row in weekRows) {
            for (day in row.days) {
                val iso = day.toIsoString()
                gridSummaries[iso] = AdatyRepository.computeDaySummary(
                    dateIso = iso,
                    allHabits = d.habits,
                    entriesForDate = d.entriesByDate[iso].orEmpty()
                )
            }
        }

        AdatyUiState(
            settings = d.settings,
            slots = d.slots,
            habits = d.habits,
            entriesByDate = d.entriesByDate,
            notesByDate = d.notesByDate,
            goals = m.goals,
            remindersByHabitId = m.remindersByHabitId,
            voiceNotesByDate = voiceMap,
            freezes = freezes,
            selectedMonth = m.selectedMonth,
            selectedDate = m.selectedDate,
            selectedWeekKey = m.selectedWeekKey,
            selectedDayStreaks = dayStreaks,
            topActiveStreak = topStreak,
            selectedDayFreezeBudget = dayFreezeBudget,
            selectedMonthFreezeBudget = monthFreezeBudget,
            monthGridSummaries = gridSummaries
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AdatyUiState()
        )

    private data class DataBundle(
        val settings: AppSettings,
        val slots: List<SlotEntity>,
        val habits: List<HabitEntity>,
        val entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
        val notesByDate: Map<String, String>
    )

    private data class MetaBundle(
        val goals: List<GoalEntity>,
        val remindersByHabitId: Map<Long, ReminderEntity>,
        val selectedMonth: MonthKey,
        val selectedDate: DateKey,
        val selectedWeekKey: String
    )

    // --- Navigation Selection ---
    fun selectMonth(monthKey: MonthKey) {
        _selectedMonth.value = monthKey
    }

    fun shiftMonth(delta: Int) {
        _selectedMonth.value = _selectedMonth.value.plusMonths(delta)
    }

    fun selectDate(dateKey: DateKey) {
        _selectedDate.value = dateKey
        _selectedMonth.value = MonthKey(dateKey.year, dateKey.month)
        _selectedWeekKey.value = dateKey.toIsoWeekKey()
    }

    fun shiftDate(deltaDays: Int) {
        selectDate(_selectedDate.value.plusDays(deltaDays))
    }

    fun jumpToToday() {
        selectDate(DateKey.today())
    }

    fun selectWeek(weekKey: String) {
        _selectedWeekKey.value = weekKey
    }

    // --- Habits ---
    fun toggleCheckHabit(
        dateIso: String,
        habit: HabitEntity,
        checkedMsg: String,
        uncheckedMsg: String,
        undoLabel: String
    ) {
        viewModelScope.launch {
            val newDone = repo.toggleCheckHabit(dateIso, habit.id)
            _undoEvents.tryEmit(
                UndoEvent(
                    message = if (newDone) "$checkedMsg: ${habit.name}" else "$uncheckedMsg: ${habit.name}",
                    undoLabel = undoLabel,
                    onUndo = {
                        viewModelScope.launch {
                            repo.setCheckHabitDone(dateIso, habit.id, !newDone)
                        }
                    }
                )
            )
        }
    }

    fun setNumberHabitValue(dateIso: String, habit: HabitEntity, value: Double?) {
        viewModelScope.launch {
            repo.setNumberHabitValue(dateIso, habit, value)
        }
    }

    fun updateHabitPresets(habit: HabitEntity, presetsCsv: String) {
        viewModelScope.launch {
            repo.updateHabitPresets(habit, presetsCsv)
        }
    }

    fun saveHabit(habit: HabitEntity, reminderDraft: ReminderDraft?) {
        viewModelScope.launch {
            repo.saveHabitWithReminder(habit, reminderDraft)
        }
    }

    fun archiveHabit(habit: HabitEntity, archive: Boolean) {
        viewModelScope.launch {
            repo.archiveHabit(habit, archive)
        }
    }

    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repo.deleteHabit(habit)
        }
    }

    fun moveHabitInSlot(slotHabits: List<HabitEntity>, fromIndex: Int, toIndex: Int) {
        if (fromIndex !in slotHabits.indices || toIndex !in slotHabits.indices || fromIndex == toIndex) return
        val mutable = slotHabits.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        viewModelScope.launch {
            repo.reorderHabitsInSlot(mutable)
        }
    }

    // --- Streak Freeze ---
    fun applyManualFreeze(dateIso: String, habitId: Long, successMsg: String, noFreezesMsg: String) {
        viewModelScope.launch {
            val ok = repo.applyManualFreeze(dateIso, habitId)
            _toastMessages.tryEmit(if (ok) successMsg else noFreezesMsg)
        }
    }

    // --- Day Note ---
    fun saveDayNote(dateIso: String, text: String) {
        viewModelScope.launch {
            repo.saveDayNote(dateIso, text)
        }
    }

    // --- Goals ---
    fun addGoal(
        scope: GoalScope,
        periodKey: String,
        text: String,
        parentGoalId: Long? = null,
        category: String? = null,
        targetDate: String? = null
    ) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repo.addGoal(scope, periodKey, text, parentGoalId, category, targetDate)
        }
    }

    fun toggleGoal(goal: GoalEntity) {
        viewModelScope.launch {
            repo.toggleGoal(goal)
        }
    }

    fun updateGoalText(goal: GoalEntity, newText: String) {
        if (newText.isBlank()) return
        viewModelScope.launch {
            repo.updateGoal(goal.copy(text = newText.trim()))
        }
    }

    fun updateGoal(goal: GoalEntity) {
        if (goal.text.isBlank()) return
        viewModelScope.launch {
            repo.updateGoal(
                goal.copy(
                    text = goal.text.trim(),
                    category = goal.category?.trim()?.takeIf { it.isNotEmpty() },
                    targetDate = goal.targetDate?.trim()?.takeIf { it.isNotEmpty() }
                )
            )
        }
    }

    fun linkGoalToParent(goal: GoalEntity, parentGoalId: Long?) {
        viewModelScope.launch {
            repo.updateGoal(goal.copy(parentGoalId = parentGoalId))
        }
    }

    fun deleteGoalWithUndo(goal: GoalEntity, deletedMsg: String, undoLabel: String) {
        viewModelScope.launch {
            repo.deleteGoal(goal)
            _undoEvents.tryEmit(
                UndoEvent(
                    message = deletedMsg,
                    undoLabel = undoLabel,
                    onUndo = {
                        viewModelScope.launch { repo.restoreGoal(goal) }
                    }
                )
            )
        }
    }

    fun moveGoal(goals: List<GoalEntity>, fromIndex: Int, toIndex: Int) {
        if (fromIndex !in goals.indices || toIndex !in goals.indices || fromIndex == toIndex) return
        val mutable = goals.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        viewModelScope.launch {
            repo.reorderGoals(mutable)
        }
    }

    fun carryOverGoals(scope: GoalScope, fromPeriodKey: String, toPeriodKey: String) {
        viewModelScope.launch {
            repo.carryOverGoals(scope, fromPeriodKey, toPeriodKey)
        }
    }

    fun copyLastMonth(targetMonth: MonthKey, successMsg: String, nothingMsg: String) {
        viewModelScope.launch {
            val count = repo.copyLastMonthInto(targetMonth)
            _toastMessages.tryEmit(if (count > 0) successMsg else nothingMsg)
        }
    }

    // --- Slots ---
    fun addSlot(name: String, timeMinutes: Int) {
        if (name.isBlank()) return
        viewModelScope.launch { repo.addSlot(name, timeMinutes) }
    }

    fun updateSlot(slot: SlotEntity) {
        viewModelScope.launch { repo.updateSlot(slot) }
    }

    fun moveSlot(slots: List<SlotEntity>, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch { repo.moveSlot(slots, fromIndex, toIndex) }
    }

    fun deleteSlot(slot: SlotEntity, onLastSlotError: () -> Unit) {
        viewModelScope.launch {
            val ok = repo.deleteSlot(slot)
            if (!ok) onLastSlotError()
        }
    }

    // --- Voice Notes ---
    fun renameVoiceNote(note: VoiceNoteEntity, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch { repo.renameVoiceNote(note, newTitle) }
    }

    fun deleteVoiceNote(note: VoiceNoteEntity) {
        viewModelScope.launch { repo.deleteVoiceNote(note) }
    }

    // --- Export, Copy for AI, Backup & Restore ---
    fun exportZip(
        scope: ExportScope,
        monthKey: MonthKey,
        onReady: (File) -> Unit,
        onError: () -> Unit
    ) {
        viewModelScope.launch {
            runCatching { repo.createExportZip(scope, monthKey) }
                .onSuccess(onReady)
                .onFailure { onError() }
        }
    }

    fun buildCopyForAi(
        scope: ExportScope,
        monthKey: MonthKey,
        onReady: (String) -> Unit,
        onError: () -> Unit
    ) {
        viewModelScope.launch {
            runCatching { repo.buildCopyForAiText(scope, monthKey) }
                .onSuccess(onReady)
                .onFailure { onError() }
        }
    }

    fun createFullBackup(destUri: Uri, successMsg: String, errorMsg: String) {
        viewModelScope.launch {
            runCatching { repo.createFullBackup(destUri) }
                .onSuccess { _toastMessages.tryEmit(successMsg) }
                .onFailure { _toastMessages.tryEmit(errorMsg) }
        }
    }

    fun restoreFullBackup(srcUri: Uri, successMsg: String, errorMsg: String) {
        viewModelScope.launch {
            runCatching { repo.restoreFullBackup(srcUri) }
                .onSuccess { _toastMessages.tryEmit(successMsg) }
                .onFailure { _toastMessages.tryEmit(errorMsg) }
        }
    }

    // --- Settings ---
    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repo.settingsStore.setLanguage(language)
            WidgetUpdater.refreshAll(getApplication())
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repo.settingsStore.setThemeMode(mode) }
    }

    fun setFirstDayMode(mode: FirstDayMode) {
        viewModelScope.launch {
            repo.settingsStore.setFirstDayMode(mode)
            WidgetUpdater.refreshAll(getApplication())
        }
    }

    fun setDayGoalsPosition(position: DayGoalsPosition) {
        viewModelScope.launch { repo.settingsStore.setDayGoalsPosition(position) }
    }

    fun setDefaultSleepWake(sleepMinutes: Int, wakeMinutes: Int) {
        viewModelScope.launch { repo.settingsStore.setDefaultSleepWake(sleepMinutes, wakeMinutes) }
    }

    fun setDifferentSleepPerDay(enabled: Boolean) {
        viewModelScope.launch { repo.settingsStore.setDifferentSleepPerDay(enabled) }
    }

    fun setSleepWakeForDay(isoDay: Int, sleepMinutes: Int, wakeMinutes: Int) {
        viewModelScope.launch { repo.settingsStore.setSleepWakeForDay(isoDay, sleepMinutes, wakeMinutes) }
    }

    fun setFreezeMode(mode: FreezeMode) {
        viewModelScope.launch {
            repo.settingsStore.setFreezeMode(mode)
            repo.applyAutoFreezesIfNeeded()
        }
    }

    fun setNightlySummary(enabled: Boolean, timeMinutes: Int) {
        viewModelScope.launch {
            repo.settingsStore.setNightlySummary(enabled, timeMinutes)
            AlarmScheduler.scheduleNightlySummary(getApplication(), enabled, timeMinutes)
        }
    }

    fun setOnboardingCompleted(completed: Boolean) {
        viewModelScope.launch { repo.settingsStore.setOnboardingCompleted(completed) }
    }

    fun scheduleTestAlarm(habitName: String) {
        AlarmScheduler.scheduleTestAlarm(getApplication(), habitName, delaySeconds = 5)
    }
}
