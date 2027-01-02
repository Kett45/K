package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.adatySettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "adaty_settings"
)

class SettingsStore(private val context: Context) {

    companion object {
        private const val BOOT_PREFS = "adaty_fast_boot"
        private const val KEY_FAST_THEME_MODE = "fast_theme_mode"
        private const val KEY_FAST_FONT_STYLE = "fast_font_style"
        private const val KEY_FAST_DEVICE_ID = "fast_device_id"
        private const val KEY_CALENDAR_HOUR_HEIGHT_DP = "calendar_hour_height_dp"

        fun readCachedThemeMode(context: Context): ThemeMode {
            val raw = context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_FAST_THEME_MODE, ThemeMode.SYSTEM.name)
            return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.SYSTEM.name) }
                .getOrDefault(ThemeMode.SYSTEM)
        }

        fun writeCachedThemeMode(context: Context, mode: ThemeMode) {
            context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_FAST_THEME_MODE, mode.name)
                .apply()
        }

        fun readCachedFontStyle(context: Context): AppFontStyle {
            val raw = context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_FAST_FONT_STYLE, AppFontStyle.ARTISTIC.name)
            return AppFontStyle.fromName(raw)
        }

        fun writeCachedFontStyle(context: Context, style: AppFontStyle) {
            context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_FAST_FONT_STYLE, style.name)
                .apply()
        }

        fun readCalendarHourHeightDp(context: Context): Float {
            val raw = context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
                .getFloat(KEY_CALENDAR_HOUR_HEIGHT_DP, 60f)
            return if (raw.isFinite()) raw.coerceIn(22f, 112f) else 60f
        }

        fun writeCalendarHourHeightDp(context: Context, dp: Float) {
            val safe = if (dp.isFinite()) dp.coerceIn(22f, 112f) else 60f
            context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putFloat(KEY_CALENDAR_HOUR_HEIGHT_DP, safe)
                .apply()
        }

        fun getOrCreateDeviceId(context: Context): String {
            val prefs = context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_FAST_DEVICE_ID, null)
            if (!existing.isNullOrBlank()) return existing
            val generated = "dev_" + java.util.UUID.randomUUID().toString().replace("-", "").take(12)
            prefs.edit().putString(KEY_FAST_DEVICE_ID, generated).apply()
            return generated
        }
    }

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val FIRST_DAY_MODE = stringPreferencesKey("first_day_mode")
        val DAY_GOALS_POSITION = stringPreferencesKey("day_goals_position")
        val DEFAULT_SLEEP_MIN = intPreferencesKey("default_sleep_min")
        val DEFAULT_WAKE_MIN = intPreferencesKey("default_wake_min")
        val DIFF_SLEEP_PER_DAY = booleanPreferencesKey("diff_sleep_per_day")
        val FREEZE_MODE = stringPreferencesKey("freeze_mode")
        val NIGHTLY_SUMMARY_ENABLED = booleanPreferencesKey("nightly_summary_enabled")
        val NIGHTLY_SUMMARY_MIN = intPreferencesKey("nightly_summary_min")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")

        val DISPLAY_SCALE_PRESET = stringPreferencesKey("display_scale_preset")
        val CUSTOM_UI_SCALE = floatPreferencesKey("custom_ui_scale")
        val CUSTOM_FONT_SCALE = floatPreferencesKey("custom_font_scale")
        val CLOCK_FACE_STYLE = stringPreferencesKey("clock_face_style")

        val SHOW_TOP_TIMELINE_BAR = booleanPreferencesKey("vis_show_top_timeline_bar")
        val SHOW_DAY_HERO_CARD = booleanPreferencesKey("vis_show_day_hero_card")
        val SHOW_MASCOT_CARD = booleanPreferencesKey("vis_show_mascot_card")
        val SHOW_STREAKS_FREEZES = booleanPreferencesKey("vis_show_streaks_freezes")
        val SHOW_GOALS_SECTION = booleanPreferencesKey("vis_show_goals_section")
        val SHOW_DAY_NOTE_CARD = booleanPreferencesKey("vis_show_day_note_card")
        val SHOW_VOICE_NOTES_SECTION = booleanPreferencesKey("vis_show_voice_notes_section")
        val SHOW_BOTTOM_MIC_BUTTON = booleanPreferencesKey("vis_show_bottom_mic_button")
        val SHOW_MONTH_QUICK_STRIP = booleanPreferencesKey("vis_show_month_quick_strip")
        val SHOW_FLOATING_ADD_BUTTON = booleanPreferencesKey("vis_show_floating_add_button")

        val STOPWATCH_RUNNING = booleanPreferencesKey("clock_sw_running")
        val STOPWATCH_STARTED_AT = longPreferencesKey("clock_sw_started_at")
        val STOPWATCH_ACCUMULATED_MS = longPreferencesKey("clock_sw_accumulated_ms")
        val STOPWATCH_LAPS_JSON = stringPreferencesKey("clock_sw_laps_json")

        val CLOUD_MEDIA_SYNC_ENABLED = booleanPreferencesKey("cloud_media_sync_enabled")
        val CLOUD_WIFI_ONLY_MEDIA = booleanPreferencesKey("cloud_wifi_only_media")
        val CLOUD_REMOTE_ALARM_ENABLED = booleanPreferencesKey("cloud_remote_alarm_enabled")
        val CLOUD_LAST_SYNCED_MS = longPreferencesKey("cloud_last_synced_ms")
        val CLOUD_LAST_SYNC_ITEMS_PULL_MS = longPreferencesKey("cloud_last_sync_items_pull_ms")
        val CLOUD_LAST_MEDIA_PULL_MS = longPreferencesKey("cloud_last_media_pull_ms")
        val CLOUD_DEVICE_ROLE = stringPreferencesKey("cloud_device_role")
        val CLOUD_PRIMARY_DEVICE_ID = stringPreferencesKey("cloud_primary_device_id")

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
            fontStyle = AppFontStyle.fromName(prefs[Keys.FONT_STYLE]),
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
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            displayScalePreset = runCatching {
                DisplayScalePreset.valueOf(prefs[Keys.DISPLAY_SCALE_PRESET] ?: DisplayScalePreset.AUTO.name)
            }.getOrDefault(DisplayScalePreset.AUTO),
            customUiScale = DisplayScaleResolver.clampUiScale(prefs[Keys.CUSTOM_UI_SCALE] ?: 1.0f),
            customFontScale = DisplayScaleResolver.clampFontScale(prefs[Keys.CUSTOM_FONT_SCALE] ?: 1.0f),
            clockFaceStyle = runCatching {
                ClockFaceStyle.valueOf(prefs[Keys.CLOCK_FACE_STYLE] ?: ClockFaceStyle.DIGITAL_MODERN.name)
            }.getOrDefault(ClockFaceStyle.DIGITAL_MODERN),
            visibility = UiVisibilitySettings(
                showTopTimelineBar = prefs[Keys.SHOW_TOP_TIMELINE_BAR] ?: true,
                showDayHeroCard = prefs[Keys.SHOW_DAY_HERO_CARD] ?: false,
                showMascotCard = prefs[Keys.SHOW_MASCOT_CARD] ?: false,
                showStreaksAndFreezes = prefs[Keys.SHOW_STREAKS_FREEZES] ?: false,
                showGoalsSection = prefs[Keys.SHOW_GOALS_SECTION] ?: true,
                showDayNoteCard = prefs[Keys.SHOW_DAY_NOTE_CARD] ?: true,
                showVoiceNotesSection = prefs[Keys.SHOW_VOICE_NOTES_SECTION] ?: true,
                showBottomMicButton = prefs[Keys.SHOW_BOTTOM_MIC_BUTTON] ?: true,
                showMonthQuickStrip = prefs[Keys.SHOW_MONTH_QUICK_STRIP] ?: true,
                showFloatingAddButton = prefs[Keys.SHOW_FLOATING_ADD_BUTTON] ?: true
            ),
            cloudMediaSyncEnabled = prefs[Keys.CLOUD_MEDIA_SYNC_ENABLED] ?: true,
            cloudWifiOnlyMedia = prefs[Keys.CLOUD_WIFI_ONLY_MEDIA] ?: true,
            cloudRemoteAlarmEnabled = prefs[Keys.CLOUD_REMOTE_ALARM_ENABLED] ?: true,
            lastSyncedAtMs = prefs[Keys.CLOUD_LAST_SYNCED_MS] ?: 0L,
            deviceId = getOrCreateDeviceId(context),
            deviceRole = prefs[Keys.CLOUD_DEVICE_ROLE].orEmpty(),
            primaryDeviceId = prefs[Keys.CLOUD_PRIMARY_DEVICE_ID].orEmpty()
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.adatySettingsDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        writeCachedThemeMode(context, mode)
        context.adatySettingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFontStyle(style: AppFontStyle) {
        writeCachedFontStyle(context, style)
        context.adatySettingsDataStore.edit { it[Keys.FONT_STYLE] = style.name }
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

    suspend fun setDisplayScalePreset(preset: DisplayScalePreset, screenWidthDp: Float = 390f) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_SCALE_PRESET] = preset.name
            if (preset != DisplayScalePreset.CUSTOM) {
                val (ui, font) = DisplayScaleResolver.presetScales(preset, screenWidthDp)
                prefs[Keys.CUSTOM_UI_SCALE] = DisplayScaleResolver.clampUiScale(ui)
                prefs[Keys.CUSTOM_FONT_SCALE] = DisplayScaleResolver.clampFontScale(font)
            }
        }
    }

    suspend fun setCustomUiScale(scale: Float, currentFontScale: Float) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_SCALE_PRESET] = DisplayScalePreset.CUSTOM.name
            prefs[Keys.CUSTOM_UI_SCALE] = DisplayScaleResolver.clampUiScale(scale)
            prefs[Keys.CUSTOM_FONT_SCALE] = DisplayScaleResolver.clampFontScale(currentFontScale)
        }
    }

    suspend fun setCustomFontScale(scale: Float, currentUiScale: Float) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_SCALE_PRESET] = DisplayScalePreset.CUSTOM.name
            prefs[Keys.CUSTOM_UI_SCALE] = DisplayScaleResolver.clampUiScale(currentUiScale)
            prefs[Keys.CUSTOM_FONT_SCALE] = DisplayScaleResolver.clampFontScale(scale)
        }
    }

    suspend fun resetDisplayScaleToAuto() {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_SCALE_PRESET] = DisplayScalePreset.AUTO.name
            prefs[Keys.CUSTOM_UI_SCALE] = 1.0f
            prefs[Keys.CUSTOM_FONT_SCALE] = 1.0f
        }
    }

    suspend fun setClockFaceStyle(style: ClockFaceStyle) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.CLOCK_FACE_STYLE] = style.name
        }
    }

    suspend fun setCloudMediaSyncEnabled(enabled: Boolean) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.CLOUD_MEDIA_SYNC_ENABLED] = enabled
        }
    }

    suspend fun setCloudWifiOnlyMedia(enabled: Boolean) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.CLOUD_WIFI_ONLY_MEDIA] = enabled
        }
    }

    suspend fun setCloudRemoteAlarmEnabled(enabled: Boolean) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.CLOUD_REMOTE_ALARM_ENABLED] = enabled
        }
    }

    suspend fun setLastSyncedAtMs(epochMs: Long) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.CLOUD_LAST_SYNCED_MS] = epochMs
        }
    }

    val syncItemsPullWatermarkFlow: Flow<Long> = context.adatySettingsDataStore.data.map { prefs ->
        prefs[Keys.CLOUD_LAST_SYNC_ITEMS_PULL_MS] ?: 0L
    }

    val mediaPullWatermarkFlow: Flow<Long> = context.adatySettingsDataStore.data.map { prefs ->
        prefs[Keys.CLOUD_LAST_MEDIA_PULL_MS] ?: 0L
    }

    suspend fun setSyncItemsPullWatermarkMs(epochMs: Long) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.CLOUD_LAST_SYNC_ITEMS_PULL_MS] = epochMs.coerceAtLeast(0L)
        }
    }

    suspend fun setMediaPullWatermarkMs(epochMs: Long) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.CLOUD_LAST_MEDIA_PULL_MS] = epochMs.coerceAtLeast(0L)
        }
    }

    suspend fun resetCloudSyncWatermarks() {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.CLOUD_LAST_SYNC_ITEMS_PULL_MS] = 0L
            prefs[Keys.CLOUD_LAST_MEDIA_PULL_MS] = 0L
        }
    }

    suspend fun setDeviceLinkInfo(role: String, primaryDeviceId: String) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.CLOUD_DEVICE_ROLE] = role
            prefs[Keys.CLOUD_PRIMARY_DEVICE_ID] = primaryDeviceId
        }
    }

    suspend fun clearDeviceLinkInfo() {
        context.adatySettingsDataStore.edit { prefs ->
            prefs.remove(Keys.CLOUD_DEVICE_ROLE)
            prefs.remove(Keys.CLOUD_PRIMARY_DEVICE_ID)
        }
    }

    suspend fun updateVisibility(transform: (UiVisibilitySettings) -> UiVisibilitySettings) {
        context.adatySettingsDataStore.edit { prefs ->
            val current = UiVisibilitySettings(
                showTopTimelineBar = prefs[Keys.SHOW_TOP_TIMELINE_BAR] ?: true,
                showDayHeroCard = prefs[Keys.SHOW_DAY_HERO_CARD] ?: false,
                showMascotCard = prefs[Keys.SHOW_MASCOT_CARD] ?: false,
                showStreaksAndFreezes = prefs[Keys.SHOW_STREAKS_FREEZES] ?: false,
                showGoalsSection = prefs[Keys.SHOW_GOALS_SECTION] ?: true,
                showDayNoteCard = prefs[Keys.SHOW_DAY_NOTE_CARD] ?: true,
                showVoiceNotesSection = prefs[Keys.SHOW_VOICE_NOTES_SECTION] ?: true,
                showBottomMicButton = prefs[Keys.SHOW_BOTTOM_MIC_BUTTON] ?: true,
                showMonthQuickStrip = prefs[Keys.SHOW_MONTH_QUICK_STRIP] ?: true,
                showFloatingAddButton = prefs[Keys.SHOW_FLOATING_ADD_BUTTON] ?: true
            )
            val next = transform(current)
            prefs[Keys.SHOW_TOP_TIMELINE_BAR] = next.showTopTimelineBar
            prefs[Keys.SHOW_DAY_HERO_CARD] = next.showDayHeroCard
            prefs[Keys.SHOW_MASCOT_CARD] = next.showMascotCard
            prefs[Keys.SHOW_STREAKS_FREEZES] = next.showStreaksAndFreezes
            prefs[Keys.SHOW_GOALS_SECTION] = next.showGoalsSection
            prefs[Keys.SHOW_DAY_NOTE_CARD] = next.showDayNoteCard
            prefs[Keys.SHOW_VOICE_NOTES_SECTION] = next.showVoiceNotesSection
            prefs[Keys.SHOW_BOTTOM_MIC_BUTTON] = next.showBottomMicButton
            prefs[Keys.SHOW_MONTH_QUICK_STRIP] = next.showMonthQuickStrip
            prefs[Keys.SHOW_FLOATING_ADD_BUTTON] = next.showFloatingAddButton
        }
    }

    suspend fun showAllElements() {
        updateVisibility {
            UiVisibilitySettings(
                showTopTimelineBar = true,
                showDayHeroCard = true,
                showMascotCard = true,
                showStreaksAndFreezes = true,
                showGoalsSection = true,
                showDayNoteCard = true,
                showVoiceNotesSection = true,
                showBottomMicButton = true,
                showMonthQuickStrip = true,
                showFloatingAddButton = true
            )
        }
    }

    suspend fun restoreAllSettings(settings: AppSettings) {
        writeCachedThemeMode(context, settings.themeMode)
        writeCachedFontStyle(context, settings.fontStyle)
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = settings.language.code
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.FONT_STYLE] = settings.fontStyle.name
            prefs[Keys.FIRST_DAY_MODE] = settings.firstDayMode.name
            prefs[Keys.DAY_GOALS_POSITION] = settings.dayGoalsPosition.name
            prefs[Keys.DEFAULT_SLEEP_MIN] = settings.defaultSleepMinutes
            prefs[Keys.DEFAULT_WAKE_MIN] = settings.defaultWakeMinutes
            prefs[Keys.DIFF_SLEEP_PER_DAY] = settings.differentSleepPerDay
            prefs[Keys.FREEZE_MODE] = settings.freezeMode.name
            prefs[Keys.NIGHTLY_SUMMARY_ENABLED] = settings.nightlySummaryEnabled
            prefs[Keys.NIGHTLY_SUMMARY_MIN] = settings.nightlySummaryMinutes
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs[Keys.DISPLAY_SCALE_PRESET] = settings.displayScalePreset.name
            prefs[Keys.CUSTOM_UI_SCALE] = DisplayScaleResolver.clampUiScale(settings.customUiScale)
            prefs[Keys.CUSTOM_FONT_SCALE] = DisplayScaleResolver.clampFontScale(settings.customFontScale)
            prefs[Keys.CLOCK_FACE_STYLE] = settings.clockFaceStyle.name
            prefs[Keys.SHOW_TOP_TIMELINE_BAR] = settings.visibility.showTopTimelineBar
            prefs[Keys.SHOW_DAY_HERO_CARD] = settings.visibility.showDayHeroCard
            prefs[Keys.SHOW_MASCOT_CARD] = settings.visibility.showMascotCard
            prefs[Keys.SHOW_STREAKS_FREEZES] = settings.visibility.showStreaksAndFreezes
            prefs[Keys.SHOW_GOALS_SECTION] = settings.visibility.showGoalsSection
            prefs[Keys.SHOW_DAY_NOTE_CARD] = settings.visibility.showDayNoteCard
            prefs[Keys.SHOW_VOICE_NOTES_SECTION] = settings.visibility.showVoiceNotesSection
            prefs[Keys.SHOW_BOTTOM_MIC_BUTTON] = settings.visibility.showBottomMicButton
            prefs[Keys.SHOW_MONTH_QUICK_STRIP] = settings.visibility.showMonthQuickStrip
            prefs[Keys.SHOW_FLOATING_ADD_BUTTON] = settings.visibility.showFloatingAddButton
            settings.perDaySleep.forEach { (day, sched) ->
                prefs[Keys.sleepForDay(day)] = sched.sleepMinutes
                prefs[Keys.wakeForDay(day)] = sched.wakeMinutes
            }
        }
    }

    val stopwatchFlow: Flow<StopwatchState> = context.adatySettingsDataStore.data.map { prefs ->
        val running = prefs[Keys.STOPWATCH_RUNNING] ?: false
        val startedAt = prefs[Keys.STOPWATCH_STARTED_AT]?.takeIf { it > 0L }
        val accumulated = prefs[Keys.STOPWATCH_ACCUMULATED_MS] ?: 0L
        val laps = parseStopwatchLaps(prefs[Keys.STOPWATCH_LAPS_JSON])
        StopwatchState(
            isRunning = running && startedAt != null,
            startedAtEpochMs = if (running) startedAt else null,
            accumulatedMs = accumulated.coerceAtLeast(0L),
            laps = laps
        )
    }

    suspend fun saveStopwatchState(state: StopwatchState) {
        context.adatySettingsDataStore.edit { prefs ->
            prefs[Keys.STOPWATCH_RUNNING] = state.isRunning
            if (state.startedAtEpochMs != null) {
                prefs[Keys.STOPWATCH_STARTED_AT] = state.startedAtEpochMs
            } else {
                prefs.remove(Keys.STOPWATCH_STARTED_AT)
            }
            prefs[Keys.STOPWATCH_ACCUMULATED_MS] = state.accumulatedMs.coerceAtLeast(0L)
            prefs[Keys.STOPWATCH_LAPS_JSON] = serializeStopwatchLaps(state.laps)
        }
    }

    private fun serializeStopwatchLaps(laps: List<StopwatchLap>): String {
        val arr = JSONArray()
        laps.forEach { lap ->
            arr.put(JSONObject().apply {
                put("n", lap.lapNumber)
                put("s", lap.lapSplitMs)
                put("t", lap.totalElapsedMs)
            })
        }
        return arr.toString()
    }

    private fun parseStopwatchLaps(raw: String?): List<StopwatchLap> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                StopwatchLap(
                    lapNumber = o.getInt("n"),
                    lapSplitMs = o.getLong("s"),
                    totalElapsedMs = o.getLong("t")
                )
            }
        }.getOrDefault(emptyList())
    }
}

