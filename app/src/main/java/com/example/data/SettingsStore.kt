package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.adatySettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "adaty_settings"
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FIRST_DAY_MODE = stringPreferencesKey("first_day_mode")
        val DAY_GOALS_POSITION = stringPreferencesKey("day_goals_position")
        val DEFAULT_SLEEP_MIN = intPreferencesKey("default_sleep_min")
        val DEFAULT_WAKE_MIN = intPreferencesKey("default_wake_min")
        val DIFF_SLEEP_PER_DAY = booleanPreferencesKey("diff_sleep_per_day")
        val FREEZE_MODE = stringPreferencesKey("freeze_mode")
        val NIGHTLY_SUMMARY_ENABLED = booleanPreferencesKey("nightly_summary_enabled")
        val NIGHTLY_SUMMARY_MIN = intPreferencesKey("nightly_summary_min")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")

        fun sleepForDay(isoDay: Int) = intPreferencesKey("sleep_day_$isoDay")
        fun wakeForDay(isoDay: Int) = intPreferencesKey("wake_day_$isoDay")
    }

    val settingsFlow: Flow<AppSettings> = context.adatySettingsDataStore.data.map { prefs ->
        val defaultSleep = prefs[Keys.DEFAULT_SLEEP_MIN] ?: (23 * 60)
        val defaultWake = prefs[Keys.DEFAULT_WAKE_MIN] ?: (6 * 60 + 30)
        val perDay = (1..7).associateWith { day ->
            SleepSchedule(
                sleepMinutes = prefs[Keys.sleepForDay(day)] ?: defaultSleep,
                wakeMinutes = prefs[Keys.wakeForDay(day)] ?: defaultWake
            )
        }
        AppSettings(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            firstDayMode = runCatching {
                FirstDayMode.valueOf(prefs[Keys.FIRST_DAY_MODE] ?: FirstDayMode.AUTO.name)
            }.getOrDefault(FirstDayMode.AUTO),
            dayGoalsPosition = runCatching {
                DayGoalsPosition.valueOf(prefs[Keys.DAY_GOALS_POSITION] ?: DayGoalsPosition.TOP.name)
            }.getOrDefault(DayGoalsPosition.TOP),
            defaultSleepMinutes = defaultSleep,
            defaultWakeMinutes = defaultWake,
            differentSleepPerDay = prefs[Keys.DIFF_SLEEP_PER_DAY] ?: false,
            perDaySleep = perDay,
            freezeMode = runCatching {
                FreezeMode.valueOf(prefs[Keys.FREEZE_MODE] ?: FreezeMode.HYBRID.name)
            }.getOrDefault(FreezeMode.HYBRID),
            nightlySummaryEnabled = prefs[Keys.NIGHTLY_SUMMARY_ENABLED] ?: true,
            nightlySummaryMinutes = prefs[Keys.NIGHTLY_SUMMARY_MIN] ?: (21 * 60 + 30),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.adatySettingsDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.adatySettingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFirstDayMode(mode: FirstDayMode) {
        context.adatySettingsDataStore.edit { it[Keys.FIRST_DAY_MODE] = mode.name }
    }

    suspend fun setDayGoalsPosition(position: DayGoalsPosition) {
        context.adatySettingsDataStore.edit { it[Keys.DAY_GOALS_POSITION] = position.name }
    }

    suspend fun setDefaultSleepWake(sleepMinutes: Int, wakeMinutes: Int) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_SLEEP_MIN] = sleepMinutes
            prefs[Keys.DEFAULT_WAKE_MIN] = wakeMinutes
        }
    }

    suspend fun setDifferentSleepPerDay(enabled: Boolean) {
        context.adatySettingsDataStore.edit { it[Keys.DIFF_SLEEP_PER_DAY] = enabled }
    }

    suspend fun setSleepWakeForDay(isoDay: Int, sleepMinutes: Int, wakeMinutes: Int) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.sleepForDay(isoDay)] = sleepMinutes
            prefs[Keys.wakeForDay(isoDay)] = wakeMinutes
        }
    }

    suspend fun setFreezeMode(mode: FreezeMode) {
        context.adatySettingsDataStore.edit { it[Keys.FREEZE_MODE] = mode.name }
    }

    suspend fun setNightlySummary(enabled: Boolean, timeMinutes: Int) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.NIGHTLY_SUMMARY_ENABLED] = enabled
            prefs[Keys.NIGHTLY_SUMMARY_MIN] = timeMinutes
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.adatySettingsDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun restoreAllSettings(settings: AppSettings) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = settings.language.code
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.FIRST_DAY_MODE] = settings.firstDayMode.name
            prefs[Keys.DAY_GOALS_POSITION] = settings.dayGoalsPosition.name
            prefs[Keys.DEFAULT_SLEEP_MIN] = settings.defaultSleepMinutes
            prefs[Keys.DEFAULT_WAKE_MIN] = settings.defaultWakeMinutes
            prefs[Keys.DIFF_SLEEP_PER_DAY] = settings.differentSleepPerDay
            prefs[Keys.FREEZE_MODE] = settings.freezeMode.name
            prefs[Keys.NIGHTLY_SUMMARY_ENABLED] = settings.nightlySummaryEnabled
            prefs[Keys.NIGHTLY_SUMMARY_MIN] = settings.nightlySummaryMinutes
            prefs[Keys.ONBOARDING_COMPLETED] = true
            settings.perDaySleep.forEach { (day, sched) ->
                prefs[Keys.sleepForDay(day)] = sched.sleepMinutes
                prefs[Keys.wakeForDay(day)] = sched.wakeMinutes
            }
        }
    }
}
