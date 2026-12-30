package com.example.ui

import androidx.compose.runtime.Immutable
import com.example.data.AppSettings
import com.example.data.DayEntryEntity
import com.example.data.DayPhotoEntity
import com.example.data.DaySummary
import com.example.data.DocumentEntity
import com.example.data.GoalEntity
import com.example.data.HabitEntity
import com.example.data.ReminderEntity
import com.example.data.SlotEntity
import com.example.data.StreakFreezeEntity
import com.example.data.VoiceNoteEntity
import com.example.streak.FreezeBudget
import com.example.streak.HabitStreakInfo
import com.example.util.DateKey
import com.example.util.MonthKey

@Immutable
data class DayUiState(
    val isCoreLoaded: Boolean = false,
    val isSecondaryLoaded: Boolean = false,
    val isMediaLoaded: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val slots: List<SlotEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val selectedDate: DateKey = DateKey.today(),
    val entriesForDay: Map<Long, DayEntryEntity> = emptyMap(),
    val remindersByHabitId: Map<Long, ReminderEntity> = emptyMap(),
    val dayNote: String = "",
    val goals: List<GoalEntity> = emptyList(),
    val selectedDayStreaks: Map<Long, HabitStreakInfo> = emptyMap(),
    val topActiveStreak: Int = 0,
    val selectedDayFreezeBudget: FreezeBudget = FreezeBudget(0, 0, 0, 0, 0),
    val dayVoiceNotes: List<VoiceNoteEntity> = emptyList(),
    val dayPhotos: List<DayPhotoEntity> = emptyList(),
    val scheduledDocuments: List<DocumentEntity> = emptyList()
)

@Immutable
data class MonthUiState(
    val isLoaded: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val habits: List<HabitEntity> = emptyList(),
    val entriesByDate: Map<String, Map<Long, DayEntryEntity>> = emptyMap(),
    val goals: List<GoalEntity> = emptyList(),
    val selectedMonth: MonthKey = MonthKey.current(),
    val monthGridSummaries: Map<String, DaySummary> = emptyMap(),
    val topActiveStreak: Int = 0,
    val selectedMonthFreezeBudget: FreezeBudget = FreezeBudget(0, 0, 0, 0, 0),
    val reminders: List<ReminderEntity> = emptyList()
)

@Immutable
data class WeekUiState(
    val isLoaded: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val habits: List<HabitEntity> = emptyList(),
    val entriesByDate: Map<String, Map<Long, DayEntryEntity>> = emptyMap(),
    val notesByDate: Map<String, String> = emptyMap(),
    val goals: List<GoalEntity> = emptyList(),
    val selectedWeekKey: String = DateKey.today().toIsoWeekKey()
)

@Immutable
data class HabitsUiState(
    val isLoaded: Boolean = false,
    val slots: List<SlotEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val remindersByHabitId: Map<Long, ReminderEntity> = emptyMap()
)

@Immutable
data class SettingsUiState(
    val isLoaded: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val slots: List<SlotEntity> = emptyList()
)

@Immutable
data class StatsUiState(
    val isLoaded: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val slots: List<SlotEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val entriesByDate: Map<String, Map<Long, DayEntryEntity>> = emptyMap(),
    val notesByDate: Map<String, String> = emptyMap(),
    val voiceNotesByDate: Map<String, List<VoiceNoteEntity>> = emptyMap(),
    val goals: List<GoalEntity> = emptyList(),
    val freezes: List<StreakFreezeEntity> = emptyList(),
    val selectedMonth: MonthKey = MonthKey.current(),
    val selectedMonthFreezeBudget: FreezeBudget = FreezeBudget(0, 0, 0, 0, 0)
)

@Immutable
data class AnalyticsUiState(
    val isLoaded: Boolean = false,
    val habits: List<HabitEntity> = emptyList(),
    val entriesByDate: Map<String, Map<Long, DayEntryEntity>> = emptyMap(),
    val notesByDate: Map<String, String> = emptyMap(),
    val photosByDate: Map<String, List<DayPhotoEntity>> = emptyMap(),
    val voiceNotesByDate: Map<String, List<VoiceNoteEntity>> = emptyMap()
)

@Immutable
data class GoalsUiState(
    val isLoaded: Boolean = false,
    val goals: List<GoalEntity> = emptyList(),
    val selectedDate: DateKey = DateKey.today(),
    val selectedWeekKey: String = DateKey.today().toIsoWeekKey(),
    val selectedMonth: MonthKey = MonthKey.current()
)

@Immutable
data class DocumentsUiState(
    val isLoaded: Boolean = false,
    val documents: List<DocumentEntity> = emptyList()
)

