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
import com.example.data.DisplayScalePreset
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
import com.example.data.ClockFaceStyle
import com.example.data.DayPhotoEntity
import com.example.data.UiVisibilitySettings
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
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
    val photosByDate: Map<String, List<DayPhotoEntity>> = emptyMap(),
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

@Immutable
data class ChromeConfig(
    val settings: AppSettings = AppSettings(),
    val slots: List<SlotEntity> = emptyList()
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

    val themeModeFlow: StateFlow<ThemeMode> = repo.settingsFlow
        .map { it.themeMode }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = com.example.data.SettingsStore.readCachedThemeMode(application)
        )

    val chromeConfigFlow: StateFlow<ChromeConfig> = combine(
        repo.settingsFlow,
        repo.slotsFlow
    ) { settings, slots ->
        ChromeConfig(settings = settings, slots = slots)
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ChromeConfig(
                settings = AppSettings(
                    themeMode = com.example.data.SettingsStore.readCachedThemeMode(application)
                )
            )
        )

    private val entriesMapFlow = repo.entriesFlow
        .map { entries ->
            entries.groupBy { it.date }
                .mapValues { (_, list) -> list.associateBy { it.habitId } }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    private val notesMapFlow = repo.notesFlow
        .map { notes ->
            notes.associate { it.date to it.text }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    private val remindersMapFlow = repo.remindersFlow
        .map { reminders ->
            reminders.associateBy { it.habitId }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    private val voiceNotesMapFlow = repo.voiceNotesFlow
        .map { voices ->
            voices.groupBy { it.date }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    private val dayPhotosMapFlow = repo.dayPhotosFlow
        .map { photos ->
            photos.groupBy { it.date }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    private val mediaMapFlow = combine(
        voiceNotesMapFlow,
        dayPhotosMapFlow
    ) { voices, photos ->
        voices to photos
    }.flowOn(Dispatchers.Default)

    private val dataFlow = combine(
        repo.settingsFlow,
        repo.slotsFlow,
        repo.habitsFlow,
        entriesMapFlow,
        notesMapFlow
    ) { settings, slots, habits, entriesMap, notesMap ->
        DataBundle(settings, slots, habits, entriesMap, notesMap)
    }.flowOn(Dispatchers.Default)

    private val metaFlow = combine(
        repo.goalsFlow,
        remindersMapFlow,
        _selectedMonth,
        _selectedDate,
        _selectedWeekKey
    ) { goals, remindersByHabitId, month, date, week ->
        MetaBundle(
            goals = goals,
            remindersByHabitId = remindersByHabitId,
            selectedMonth = month,
            selectedDate = date,
            selectedWeekKey = week
        )
    }.flowOn(Dispatchers.Default)

    private val startIsoDayFlow = repo.settingsFlow
        .map { it.resolvedStartIsoDay() }
        .distinctUntilChanged()

    private val monthGridSummariesFlow = combine(
        repo.habitsFlow,
        entriesMapFlow,
        _selectedMonth,
        startIsoDayFlow
    ) { habits, entriesByDate, selectedMonth, startIsoDay ->
        val weekRows = DateGridHelper.buildMonthGrid(selectedMonth, startIsoDay)
        val gridSummaries = HashMap<String, DaySummary>(42)
        for (row in weekRows) {
            for (day in row.days) {
                val iso = day.toIsoString()
                gridSummaries[iso] = AdatyRepository.computeDaySummary(
                    dateIso = iso,
                    allHabits = habits,
                    entriesForDate = entriesByDate[iso].orEmpty()
                )
            }
        }
        gridSummaries
    }.flowOn(Dispatchers.Default)

    private val streakAndFreezeFlow = combine(
        repo.habitsFlow,
        entriesMapFlow,
        repo.freezesFlow,
        repo.settingsFlow,
        combine(_selectedMonth, _selectedDate) { m, d -> m to d }
    ) { habits, entriesByDate, freezes, settings, (selectedMonth, selectedDate) ->
        val dateIso = selectedDate.toIsoString()
        val sleepForDay = if (settings.differentSleepPerDay) {
            settings.perDaySleep[selectedDate.isoDayOfWeek()]?.sleepMinutes ?: settings.defaultSleepMinutes
        } else {
            settings.defaultSleepMinutes
        }

        val applicableForDay = habits.filter { it.appliesToDate(dateIso) }
        val dayStreaks = StreakEngine.computeHabitStreaksBatch(
            habits = applicableForDay,
            entriesByDate = entriesByDate,
            freezes = freezes,
            referenceDate = selectedDate,
            sleepMinutes = sleepForDay
        )
        val topStreak = dayStreaks.values.maxOfOrNull { it.currentStreak } ?: 0

        val dayMonthKey = MonthKey(selectedDate.year, selectedDate.month)
        val dayFreezeBudget = StreakEngine.computeFreezeBudget(
            monthKey = dayMonthKey,
            habits = habits,
            entriesByDate = entriesByDate,
            freezes = freezes,
            freezeMode = settings.freezeMode
        )
        val monthFreezeBudget = if (selectedMonth == dayMonthKey) {
            dayFreezeBudget
        } else {
            StreakEngine.computeFreezeBudget(
                monthKey = selectedMonth,
                habits = habits,
                entriesByDate = entriesByDate,
                freezes = freezes,
                freezeMode = settings.freezeMode
            )
        }

        ComputedStreakBundle(
            freezes = freezes,
            dayStreaks = dayStreaks,
            topStreak = topStreak,
            dayFreezeBudget = dayFreezeBudget,
            monthFreezeBudget = monthFreezeBudget
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    val uiState: StateFlow<AdatyUiState> = combine(
        dataFlow,
        metaFlow,
        mediaMapFlow,
        streakAndFreezeFlow,
        monthGridSummariesFlow
    ) { d, m, (voiceMap, photoMap), computed, gridSummaries ->
        AdatyUiState(
            settings = d.settings,
            slots = d.slots,
            habits = d.habits,
            entriesByDate = d.entriesByDate,
            notesByDate = d.notesByDate,
            goals = m.goals,
            remindersByHabitId = m.remindersByHabitId,
            voiceNotesByDate = voiceMap,
            photosByDate = photoMap,
            freezes = computed.freezes,
            selectedMonth = m.selectedMonth,
            selectedDate = m.selectedDate,
            selectedWeekKey = m.selectedWeekKey,
            selectedDayStreaks = computed.dayStreaks,
            topActiveStreak = computed.topStreak,
            selectedDayFreezeBudget = computed.dayFreezeBudget,
            selectedMonthFreezeBudget = computed.monthFreezeBudget,
            monthGridSummaries = gridSummaries
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AdatyUiState(
                settings = AppSettings(
                    themeMode = com.example.data.SettingsStore.readCachedThemeMode(application)
                )
            )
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

    private data class ComputedStreakBundle(
        val freezes: List<StreakFreezeEntity>,
        val dayStreaks: Map<Long, HabitStreakInfo>,
        val topStreak: Int,
        val dayFreezeBudget: FreezeBudget,
        val monthFreezeBudget: FreezeBudget
    )

    private var saveNoteJob: kotlinx.coroutines.Job? = null

    // --- Navigation Selection ---
    fun selectMonth(monthKey: MonthKey) {
        _selectedMonth.value = monthKey
    }

    fun shiftMonth(delta: Int) {
        _selectedMonth.value = _selectedMonth.value.plusMonths(delta)
    }

    fun selectDate(dateKey: DateKey) {
        _selectedDate.value = dateKey
        val targetMonth = MonthKey(dateKey.year, dateKey.month)
        if (_selectedMonth.value != targetMonth) {
            _selectedMonth.value = targetMonth
        }
        val targetWeek = dateKey.toIsoWeekKey()
        if (_selectedWeekKey.value != targetWeek) {
            _selectedWeekKey.value = targetWeek
        }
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
        viewModelScope.launch(Dispatchers.IO) {
            val newDone = repo.toggleCheckHabit(dateIso, habit.id)
            _undoEvents.tryEmit(
                UndoEvent(
                    message = if (newDone) "$checkedMsg: ${habit.name}" else "$uncheckedMsg: ${habit.name}",
                    undoLabel = undoLabel,
                    onUndo = {
                        viewModelScope.launch(Dispatchers.IO) {
                            repo.setCheckHabitDone(dateIso, habit.id, !newDone)
                        }
                    }
                )
            )
        }
    }

    fun setNumberHabitValue(dateIso: String, habit: HabitEntity, value: Double?) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.setNumberHabitValue(dateIso, habit, value)
        }
    }

    fun updateHabitPresets(habit: HabitEntity, presetsCsv: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.updateHabitPresets(habit, presetsCsv)
        }
    }

    fun saveHabit(habit: HabitEntity, reminderDraft: ReminderDraft?) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveHabitWithReminder(habit, reminderDraft)
        }
    }

    fun archiveHabit(habit: HabitEntity, archive: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.archiveHabit(habit, archive)
        }
    }

    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteHabit(habit)
        }
    }

    fun moveHabitInSlot(slotHabits: List<HabitEntity>, fromIndex: Int, toIndex: Int) {
        if (fromIndex !in slotHabits.indices || toIndex !in slotHabits.indices || fromIndex == toIndex) return
        val mutable = slotHabits.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        viewModelScope.launch(Dispatchers.IO) {
            repo.reorderHabitsInSlot(mutable)
        }
    }

    // --- Streak Freeze ---
    fun applyManualFreeze(dateIso: String, habitId: Long, successMsg: String, noFreezesMsg: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repo.applyManualFreeze(dateIso, habitId)
            _toastMessages.tryEmit(if (ok) successMsg else noFreezesMsg)
        }
    }

    // --- Day Note (Debounced so typing doesn't hammer SQLite or trigger full-screen flow recomputation on every keystroke) ---
    fun saveDayNote(dateIso: String, text: String) {
        saveNoteJob?.cancel()
        saveNoteJob = viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(350L)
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
        viewModelScope.launch(Dispatchers.IO) {
            repo.addGoal(scope, periodKey, text, parentGoalId, category, targetDate)
        }
    }

    fun toggleGoal(goal: GoalEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.toggleGoal(goal)
        }
    }

    fun updateGoalText(goal: GoalEntity, newText: String) {
        if (newText.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            repo.updateGoal(goal.copy(text = newText.trim()))
        }
    }

    fun updateGoal(goal: GoalEntity) {
        if (goal.text.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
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
        viewModelScope.launch(Dispatchers.IO) {
            repo.updateGoal(goal.copy(parentGoalId = parentGoalId))
        }
    }

    fun deleteGoalWithUndo(goal: GoalEntity, deletedMsg: String, undoLabel: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteGoal(goal)
            _undoEvents.tryEmit(
                UndoEvent(
                    message = deletedMsg,
                    undoLabel = undoLabel,
                    onUndo = {
                        viewModelScope.launch(Dispatchers.IO) { repo.restoreGoal(goal) }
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
        viewModelScope.launch(Dispatchers.IO) {
            repo.reorderGoals(mutable)
        }
    }

    fun carryOverGoals(scope: GoalScope, fromPeriodKey: String, toPeriodKey: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.carryOverGoals(scope, fromPeriodKey, toPeriodKey)
        }
    }

    fun copyLastMonth(targetMonth: MonthKey, successMsg: String, nothingMsg: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val count = repo.copyLastMonthInto(targetMonth)
            _toastMessages.tryEmit(if (count > 0) successMsg else nothingMsg)
        }
    }

    // --- Slots ---
    fun addSlot(name: String, timeMinutes: Int) {
        if (name.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) { repo.addSlot(name, timeMinutes) }
    }

    fun updateSlot(slot: SlotEntity) {
        viewModelScope.launch(Dispatchers.IO) { repo.updateSlot(slot) }
    }

    fun moveSlot(slots: List<SlotEntity>, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch(Dispatchers.IO) { repo.moveSlot(slots, fromIndex, toIndex) }
    }

    fun deleteSlot(slot: SlotEntity, onLastSlotError: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repo.deleteSlot(slot)
            if (!ok) onLastSlotError()
        }
    }

    // --- Voice Notes ---
    fun renameVoiceNote(note: VoiceNoteEntity, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) { repo.renameVoiceNote(note, newTitle) }
    }

    fun deleteVoiceNote(note: VoiceNoteEntity) {
        viewModelScope.launch(Dispatchers.IO) { repo.deleteVoiceNote(note) }
    }

    // --- Day Photos ---
    fun createNewDayPhotoFile(dateIso: String): File = repo.createNewDayPhotoFile(dateIso)

    fun addDayPhotoFromCameraFile(dateIso: String, file: File, title: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            repo.addDayPhotoFromFile(dateIso, title, file)
            _toastMessages.tryEmit("Foto gespeichert")
        }
    }

    fun addDayPhotoFromGalleryUri(dateIso: String, uri: Uri, title: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = repo.addDayPhotoFromUri(dateIso, title, uri)
            if (saved != null) {
                _toastMessages.tryEmit("Foto hinzugefügt")
            }
        }
    }

    fun renameDayPhoto(photo: DayPhotoEntity, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) { repo.renameDayPhoto(photo, newTitle) }
    }

    fun deleteDayPhoto(photo: DayPhotoEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteDayPhoto(photo)
            _toastMessages.tryEmit("Foto gelöscht")
        }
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

    fun setDisplayScalePreset(preset: DisplayScalePreset, screenWidthDp: Float) {
        viewModelScope.launch {
            repo.settingsStore.setDisplayScalePreset(preset, screenWidthDp)
        }
    }

    fun setCustomUiScale(scale: Float, currentFontScale: Float) {
        viewModelScope.launch {
            repo.settingsStore.setCustomUiScale(scale, currentFontScale)
        }
    }

    fun setCustomFontScale(scale: Float, currentUiScale: Float) {
        viewModelScope.launch {
            repo.settingsStore.setCustomFontScale(scale, currentUiScale)
        }
    }

    fun resetDisplayScaleToAuto() {
        viewModelScope.launch {
            repo.settingsStore.resetDisplayScaleToAuto()
        }
    }

    fun updateVisibility(transform: (UiVisibilitySettings) -> UiVisibilitySettings) {
        viewModelScope.launch {
            repo.settingsStore.updateVisibility(transform)
        }
    }

    fun showAllElements() {
        viewModelScope.launch {
            repo.settingsStore.showAllElements()
        }
    }

    fun setClockFaceStyle(style: ClockFaceStyle) {
        viewModelScope.launch {
            repo.settingsStore.setClockFaceStyle(style)
            WidgetUpdater.refreshAll(getApplication())
        }
    }

    fun scheduleTestAlarm(habitName: String) {
        AlarmScheduler.scheduleTestAlarm(getApplication(), habitName, delaySeconds = 5)
    }
}
