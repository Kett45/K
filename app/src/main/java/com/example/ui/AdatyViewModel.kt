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
import com.example.data.DocumentEntity
import com.example.data.FirstDayMode
import com.example.data.FreezeMode
import com.example.data.GoalEntity
import com.example.data.GoalScope
import com.example.data.HabitEntity
import com.example.data.ReminderDraft
import com.example.data.ReminderEntity
import com.example.data.SlotEntity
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

@Immutable
data class UndoEvent(
    val message: String,
    val undoLabel: String,
    val onUndo: () -> Unit
)

@Immutable
data class ChromeConfig(
    val settings: AppSettings = AppSettings(),
    val slots: List<SlotEntity> = emptyList()
)

@Immutable
data class HabitEditorSeed(
    val remindersByHabitId: Map<Long, ReminderEntity> = emptyMap(),
    val selectedDate: DateKey = DateKey.today()
)

@Immutable
data class TimelineConfig(
    val defaultSleepMinutes: Int = 23 * 60,
    val defaultWakeMinutes: Int = 6 * 60 + 30,
    val differentSleepPerDay: Boolean = false,
    val perDaySleep: Map<Int, com.example.data.SleepSchedule> = (1..7).associateWith {
        com.example.data.SleepSchedule()
    },
    val slots: List<SlotEntity> = emptyList()
)

private val EmptyFreezeBudget = FreezeBudget(0, 0, 0, 0, 0)
private val EmptyDayStreakSlice = DayStreakSlice(emptyMap(), 0, EmptyFreezeBudget)

private data class DayStreakSlice(
    val dayStreaks: Map<Long, HabitStreakInfo>,
    val topStreak: Int,
    val freezeBudget: FreezeBudget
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

    private val cachedTheme = com.example.data.SettingsStore.readCachedThemeMode(application)
    private val cachedFontStyle = com.example.data.SettingsStore.readCachedFontStyle(application)

    val themeModeFlow: StateFlow<ThemeMode> = repo.settingsFlow
        .map { it.themeMode }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = cachedTheme
        )

    val fontStyleFlow: StateFlow<com.example.data.AppFontStyle> = repo.settingsFlow
        .map { it.fontStyle }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = cachedFontStyle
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
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = ChromeConfig(
                settings = AppSettings(themeMode = cachedTheme)
            )
        )

    val timelineConfigFlow: StateFlow<TimelineConfig> = combine(
        repo.settingsFlow
            .map { settings ->
                TimelineConfig(
                    defaultSleepMinutes = settings.defaultSleepMinutes,
                    defaultWakeMinutes = settings.defaultWakeMinutes,
                    differentSleepPerDay = settings.differentSleepPerDay,
                    perDaySleep = settings.perDaySleep
                )
            }
            .distinctUntilChanged(),
        repo.slotsFlow
    ) { slice, slots ->
        slice.copy(slots = slots)
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = TimelineConfig()
        )

    val needsOnboardingFlow: StateFlow<Boolean> = combine(
        repo.settingsFlow.map { it.onboardingCompleted }.distinctUntilChanged(),
        repo.slotsFlow.map { it.isNotEmpty() }.distinctUntilChanged()
    ) { completed, hasSlots ->
        hasSlots && !completed
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = false
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val selectedDateIsoFlow: Flow<String> = _selectedDate
        .map { it.toIsoString() }
        .distinctUntilChanged()

    private val entriesMapFlow = repo.entriesFlow
        .map { entries -> AdatyRepository.buildEntriesMap(entries) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), replay = 1)

    private val notesMapFlow = repo.notesFlow
        .map { notes ->
            notes.associate { it.date to it.text }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), replay = 1)

    private val remindersMapFlow = repo.remindersFlow
        .map { reminders ->
            reminders.associateBy { it.habitId }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), replay = 1)

    private val voiceNotesMapFlow = repo.voiceNotesFlow
        .map { voices ->
            voices.groupBy { it.date }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), replay = 1)

    private val dayPhotosMapFlow = repo.dayPhotosFlow
        .map { photos ->
            photos.groupBy { it.date }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), replay = 1)

    private val startIsoDayFlow = repo.settingsFlow
        .map { it.resolvedStartIsoDay() }
        .distinctUntilChanged()

    private val needDayStreaksFlow = repo.settingsFlow
        .map { it.visibility.showStreaksAndFreezes || it.visibility.showMascotCard }
        .distinctUntilChanged()

    private val needMonthStreaksFlow = repo.settingsFlow
        .map { it.visibility.showStreaksAndFreezes }
        .distinctUntilChanged()

    private val streakSettingsFlow = repo.settingsFlow
        .map { settings ->
            StreakSettingsKey(
                differentSleepPerDay = settings.differentSleepPerDay,
                defaultSleepMinutes = settings.defaultSleepMinutes,
                perDaySleep = settings.perDaySleep,
                freezeMode = settings.freezeMode
            )
        }
        .distinctUntilChanged()

    // --- Lightweight flow for HabitEditorSheet so opening it from other tabs never triggers full DayUiState ---
    val habitEditorSeedFlow: StateFlow<HabitEditorSeed> = combine(
        remindersMapFlow,
        _selectedDate
    ) { reminders, date ->
        HabitEditorSeed(
            remindersByHabitId = reminders,
            selectedDate = date
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = HabitEditorSeed()
        )

    // --- Unified Parallel Day Screen Flow (single atomic emission, zero artificial delays or flicker) ---
    @OptIn(ExperimentalCoroutinesApi::class)
    private val dayCoreFlow: Flow<DayCoreBundle> = combine(
        repo.settingsFlow,
        repo.slotsFlow,
        repo.habitsFlow,
        selectedDateIsoFlow.flatMapLatest { dateIso ->
            repo.entriesForDateFlow(dateIso).map { list -> list.associateBy { it.habitId } }
        },
        combine(remindersMapFlow, _selectedDate) { reminders, date -> reminders to date }
    ) { settings, slots, habits, entriesForDay, (reminders, date) ->
        DayCoreBundle(
            settings = settings,
            slots = slots,
            habits = habits,
            entriesForDay = entriesForDay,
            remindersByHabitId = reminders,
            selectedDate = date
        )
    }.flowOn(Dispatchers.Default)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dayStreaksOnlyFlow: Flow<DayStreakSlice> = needDayStreaksFlow
        .flatMapLatest { needed ->
            if (!needed) {
                flowOf(EmptyDayStreakSlice)
            } else {
                combine(
                    repo.habitsFlow,
                    entriesMapFlow,
                    repo.freezesFlow,
                    streakSettingsFlow,
                    _selectedDate
                ) { habits, entriesByDate, freezes, streakSettings, selectedDate ->
                    val dateIso = selectedDate.toIsoString()
                    val sleepForDay = if (streakSettings.differentSleepPerDay) {
                        streakSettings.perDaySleep[selectedDate.isoDayOfWeek()]?.sleepMinutes
                            ?: streakSettings.defaultSleepMinutes
                    } else {
                        streakSettings.defaultSleepMinutes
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
                        freezeMode = streakSettings.freezeMode
                    )
                    DayStreakSlice(dayStreaks, topStreak, dayFreezeBudget)
                }
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val daySecondaryFlow: Flow<DaySecondaryBundle> = combine(
        selectedDateIsoFlow.flatMapLatest { repo.noteForDateFlow(it) },
        repo.goalsFlow,
        dayStreaksOnlyFlow
    ) { noteEntity, goals, streakSlice ->
        DaySecondaryBundle(
            dayNote = noteEntity?.text.orEmpty(),
            goals = goals,
            streaks = streakSlice
        )
    }.flowOn(Dispatchers.Default)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dayMediaFlow: Flow<DayMediaBundle> = selectedDateIsoFlow.flatMapLatest { dateIso ->
        combine(
            repo.voiceNotesForDateFlow(dateIso),
            repo.photosForDateFlow(dateIso)
        ) { voices, photos ->
            DayMediaBundle(voices = voices, photos = photos)
        }
    }.flowOn(Dispatchers.Default)

    val dayUiStateFlow: StateFlow<DayUiState> = combine(
        dayCoreFlow,
        daySecondaryFlow,
        dayMediaFlow,
        repo.documentsFlow
    ) { core, secondary, media, allDocs ->
        val dateIso = core.selectedDate.toIsoString()
        val scheduledDocs = allDocs.filter { it.pinned || it.appliesToDate(dateIso) }
        DayUiState(
            isCoreLoaded = true,
            isSecondaryLoaded = true,
            isMediaLoaded = true,
            settings = core.settings,
            slots = core.slots,
            habits = core.habits,
            selectedDate = core.selectedDate,
            entriesForDay = core.entriesForDay,
            remindersByHabitId = core.remindersByHabitId,
            dayNote = secondary.dayNote,
            goals = secondary.goals,
            selectedDayStreaks = secondary.streaks.dayStreaks,
            topActiveStreak = secondary.streaks.topStreak,
            selectedDayFreezeBudget = secondary.streaks.freezeBudget,
            dayVoiceNotes = media.voices,
            dayPhotos = media.photos,
            scheduledDocuments = scheduledDocs
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = DayUiState(
                isCoreLoaded = false,
                settings = AppSettings(themeMode = cachedTheme)
            )
        )

    // --- Isolated Month Screen Flow (stops when Month tab closes) ---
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

    @OptIn(ExperimentalCoroutinesApi::class)
    private val monthStreakFlow: Flow<Pair<Int, FreezeBudget>> = needMonthStreaksFlow
        .flatMapLatest { needed ->
            if (!needed) {
                flowOf(0 to EmptyFreezeBudget)
            } else {
                combine(
                    repo.habitsFlow,
                    entriesMapFlow,
                    repo.freezesFlow,
                    streakSettingsFlow,
                    _selectedMonth
                ) { habits, entriesByDate, freezes, streakSettings, selectedMonth ->
                    val monthFreezeBudget = StreakEngine.computeFreezeBudget(
                        monthKey = selectedMonth,
                        habits = habits,
                        entriesByDate = entriesByDate,
                        freezes = freezes,
                        freezeMode = streakSettings.freezeMode
                    )
                    val today = DateKey.today()
                    val sleepToday = if (streakSettings.differentSleepPerDay) {
                        streakSettings.perDaySleep[today.isoDayOfWeek()]?.sleepMinutes
                            ?: streakSettings.defaultSleepMinutes
                    } else {
                        streakSettings.defaultSleepMinutes
                    }
                    val applicableToday = habits.filter { it.appliesToDate(today.toIsoString()) }
                    val topStreak = StreakEngine.computeHabitStreaksBatch(
                        habits = applicableToday,
                        entriesByDate = entriesByDate,
                        freezes = freezes,
                        referenceDate = today,
                        sleepMinutes = sleepToday
                    ).values.maxOfOrNull { it.currentStreak } ?: 0
                    topStreak to monthFreezeBudget
                }
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    val monthUiStateFlow: StateFlow<MonthUiState> = combine(
        combine(repo.settingsFlow, repo.habitsFlow, entriesMapFlow) { s, h, e -> Triple(s, h, e) },
        combine(repo.goalsFlow, _selectedMonth, repo.remindersFlow) { g, m, r -> Triple(g, m, r) },
        monthGridSummariesFlow,
        monthStreakFlow
    ) { (settings, habits, entriesByDate), (goals, selectedMonth, reminders), summaries, (topStreak, budget) ->
        MonthUiState(
            isLoaded = true,
            settings = settings,
            habits = habits,
            entriesByDate = entriesByDate,
            goals = goals,
            selectedMonth = selectedMonth,
            monthGridSummaries = summaries,
            topActiveStreak = topStreak,
            selectedMonthFreezeBudget = budget,
            reminders = reminders
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = MonthUiState(
                isLoaded = false,
                settings = AppSettings(themeMode = cachedTheme)
            )
        )

    // --- Isolated Week Screen Flow ---
    val weekUiStateFlow: StateFlow<WeekUiState> = combine(
        combine(repo.settingsFlow, repo.habitsFlow, entriesMapFlow) { s, h, e -> Triple(s, h, e) },
        combine(notesMapFlow, repo.goalsFlow, _selectedWeekKey) { n, g, w -> Triple(n, g, w) }
    ) { (settings, habits, entriesByDate), (notesByDate, goals, weekKey) ->
        WeekUiState(
            isLoaded = true,
            settings = settings,
            habits = habits,
            entriesByDate = entriesByDate,
            notesByDate = notesByDate,
            goals = goals,
            selectedWeekKey = weekKey
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = WeekUiState(
                isLoaded = false,
                settings = AppSettings(themeMode = cachedTheme)
            )
        )

    // --- Isolated Habits Manager Flow (zero entries/notes/goals/media!) ---
    val habitsUiStateFlow: StateFlow<HabitsUiState> = combine(
        repo.slotsFlow,
        repo.habitsFlow,
        remindersMapFlow
    ) { slots, habits, reminders ->
        HabitsUiState(
            isLoaded = true,
            slots = slots,
            habits = habits,
            remindersByHabitId = reminders
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = HabitsUiState(isLoaded = false)
        )

    // --- Ultra-lightweight Settings Flow (settings + slots only!) ---
    val settingsUiStateFlow: StateFlow<SettingsUiState> = combine(
        repo.settingsFlow,
        repo.slotsFlow
    ) { settings, slots ->
        SettingsUiState(
            isLoaded = true,
            settings = settings,
            slots = slots
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = SettingsUiState(
                isLoaded = false,
                settings = AppSettings(themeMode = cachedTheme)
            )
        )

    // --- On-Demand Stats Screen Flow (full history only when opened!) ---
    val statsUiStateFlow: StateFlow<StatsUiState> = combine(
        combine(repo.settingsFlow, repo.slotsFlow, repo.habitsFlow) { s, sl, h -> Triple(s, sl, h) },
        combine(entriesMapFlow, notesMapFlow, voiceNotesMapFlow) { e, n, v -> Triple(e, n, v) },
        combine(repo.goalsFlow, repo.freezesFlow, _selectedMonth) { g, f, m -> Triple(g, f, m) }
    ) { (settings, slots, habits), (entriesByDate, notesByDate, voiceMap), (goals, freezes, selectedMonth) ->
        val monthFreezeBudget = StreakEngine.computeFreezeBudget(
            monthKey = selectedMonth,
            habits = habits,
            entriesByDate = entriesByDate,
            freezes = freezes,
            freezeMode = settings.freezeMode
        )
        StatsUiState(
            isLoaded = true,
            settings = settings,
            slots = slots,
            habits = habits,
            entriesByDate = entriesByDate,
            notesByDate = notesByDate,
            voiceNotesByDate = voiceMap,
            goals = goals,
            freezes = freezes,
            selectedMonth = selectedMonth,
            selectedMonthFreezeBudget = monthFreezeBudget
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = StatsUiState(
                isLoaded = false,
                settings = AppSettings(themeMode = cachedTheme)
            )
        )

    // --- On-Demand Analytics & Media Archive Flow (full media only when opened!) ---
    val analyticsUiStateFlow: StateFlow<AnalyticsUiState> = combine(
        repo.habitsFlow,
        entriesMapFlow,
        notesMapFlow,
        dayPhotosMapFlow,
        voiceNotesMapFlow
    ) { habits, entriesByDate, notesByDate, photosByDate, voiceMap ->
        AnalyticsUiState(
            isLoaded = true,
            habits = habits,
            entriesByDate = entriesByDate,
            notesByDate = notesByDate,
            photosByDate = photosByDate,
            voiceNotesByDate = voiceMap
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = AnalyticsUiState(isLoaded = false)
        )

    // --- Lightweight Dedicated Goals Screen Flow ---
    val goalsUiStateFlow: StateFlow<GoalsUiState> = combine(
        repo.goalsFlow,
        _selectedDate,
        _selectedWeekKey,
        _selectedMonth
    ) { goals, date, weekKey, month ->
        GoalsUiState(
            isLoaded = true,
            goals = goals,
            selectedDate = date,
            selectedWeekKey = weekKey,
            selectedMonth = month
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = GoalsUiState(isLoaded = false)
        )

    // --- Documents Library Flow ---
    val documentsUiStateFlow: StateFlow<DocumentsUiState> = repo.documentsFlow
        .map { docs ->
            DocumentsUiState(isLoaded = true, documents = docs)
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = DocumentsUiState(isLoaded = false)
        )

    private data class StreakSettingsKey(
        val differentSleepPerDay: Boolean,
        val defaultSleepMinutes: Int,
        val perDaySleep: Map<Int, com.example.data.SleepSchedule>,
        val freezeMode: FreezeMode
    )

    private data class DayCoreBundle(
        val settings: AppSettings,
        val slots: List<SlotEntity>,
        val habits: List<HabitEntity>,
        val entriesForDay: Map<Long, DayEntryEntity>,
        val remindersByHabitId: Map<Long, ReminderEntity>,
        val selectedDate: DateKey
    )

    private data class DaySecondaryBundle(
        val dayNote: String,
        val goals: List<GoalEntity>,
        val streaks: DayStreakSlice
    )

    private data class DayMediaBundle(
        val voices: List<VoiceNoteEntity>,
        val photos: List<DayPhotoEntity>
    )

    fun currentSelectedMonth(): MonthKey = _selectedMonth.value

    fun currentSelectedWeekKey(): String = _selectedWeekKey.value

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

    fun deleteHabit(
        habit: HabitEntity,
        deletedMsg: String? = null,
        undoLabel: String? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = repo.deleteHabit(habit)
            if (deletedMsg != null && undoLabel != null) {
                _undoEvents.tryEmit(
                    UndoEvent(
                        message = "$deletedMsg: ${habit.name}",
                        undoLabel = undoLabel,
                        onUndo = {
                            viewModelScope.launch(Dispatchers.IO) {
                                repo.restoreHabitSnapshot(snapshot)
                            }
                        }
                    )
                )
            }
        }
    }

    fun deleteHabitWithScope(
        habit: HabitEntity,
        occurrenceDateIso: String,
        scope: com.example.data.RecurrenceScope,
        deletedMsg: String? = null,
        undoLabel: String? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = repo.deleteHabitWithScope(habit, occurrenceDateIso, scope)
            if (deletedMsg != null && undoLabel != null) {
                _undoEvents.tryEmit(
                    UndoEvent(
                        message = "$deletedMsg: ${habit.name}",
                        undoLabel = undoLabel,
                        onUndo = {
                            viewModelScope.launch(Dispatchers.IO) {
                                repo.restoreHabitSnapshot(snapshot)
                            }
                        }
                    )
                )
            }
        }
    }

    fun saveHabitWithScope(
        originalHabit: HabitEntity,
        editedHabit: HabitEntity,
        reminderDraft: ReminderDraft?,
        occurrenceDateIso: String,
        scope: com.example.data.RecurrenceScope
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveHabitWithScope(originalHabit, editedHabit, reminderDraft, occurrenceDateIso, scope)
        }
    }

    fun rescheduleHabitOnDate(
        habit: HabitEntity,
        occurrenceDateIso: String,
        newStartMinutes: Int,
        newEndMinutes: Int,
        successMsg: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.rescheduleHabitOccurrence(habit, occurrenceDateIso, newStartMinutes, newEndMinutes)
            _toastMessages.tryEmit(successMsg)
        }
    }

    fun showToast(message: String) {
        _toastMessages.tryEmit(message)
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
            repo.updateGoalParent(goal, parentGoalId)
        }
    }

    fun deleteGoalWithUndo(goal: GoalEntity, deletedMsg: String, undoLabel: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val deletedGroup = repo.deleteGoal(goal)
            _undoEvents.tryEmit(
                UndoEvent(
                    message = if (deletedGroup.size > 1) "$deletedMsg (${deletedGroup.size})" else deletedMsg,
                    undoLabel = undoLabel,
                    onUndo = {
                        viewModelScope.launch(Dispatchers.IO) { repo.restoreGoals(deletedGroup) }
                    }
                )
            )
        }
    }

    fun linkGoalsTogether(source: GoalEntity, target: GoalEntity, successMsg: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.linkGoalsTogether(source, target)
            _toastMessages.tryEmit(successMsg)
        }
    }

    fun unlinkGoalSync(goal: GoalEntity, successMsg: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.unlinkGoalSync(goal)
            _toastMessages.tryEmit(successMsg)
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

    fun copyGoalToPeriod(
        goal: GoalEntity,
        targetScope: GoalScope,
        targetPeriodKey: String,
        includeChildren: Boolean,
        successMsg: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.copyGoalToPeriod(goal, targetScope, targetPeriodKey, includeChildren)
            _toastMessages.tryEmit(successMsg)
        }
    }

    // --- Word Documents ---
    fun saveDocument(doc: DocumentEntity, onSaved: ((Long) -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = repo.saveDocument(doc)
            if (onSaved != null) {
                launch(Dispatchers.Main) { onSaved(id) }
            }
        }
    }

    fun deleteDocument(doc: DocumentEntity, deletedMsg: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteDocument(doc)
            _toastMessages.tryEmit(deletedMsg)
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

    fun addDayPhotoFromCameraFile(
        dateIso: String,
        file: File,
        title: String = "",
        savedMessage: String = "Foto gespeichert"
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.addDayPhotoFromFile(dateIso, title, file)
            _toastMessages.tryEmit(savedMessage)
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

    fun exportZipForRange(
        startDate: DateKey,
        endDate: DateKey,
        isAllTime: Boolean,
        onReady: (File) -> Unit,
        onError: () -> Unit
    ) {
        viewModelScope.launch {
            runCatching { repo.createExportZipForRange(startDate, endDate, isAllTime) }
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

    fun buildCopyForAiForRange(
        startDate: DateKey,
        endDate: DateKey,
        isAllTime: Boolean,
        onReady: (String) -> Unit,
        onError: () -> Unit
    ) {
        viewModelScope.launch {
            runCatching { repo.buildCopyForAiTextForRange(startDate, endDate, isAllTime) }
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

    fun setFontStyle(style: com.example.data.AppFontStyle) {
        viewModelScope.launch { repo.settingsStore.setFontStyle(style) }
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
}
