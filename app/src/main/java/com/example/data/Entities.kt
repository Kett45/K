package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class AppLanguage(val code: String) {
    AR("ar"),
    DE("de");

    companion object {
        fun fromCode(@Suppress("UNUSED_PARAMETER") code: String?): AppLanguage = DE
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AppFontStyle {
    ARTISTIC,
    CLASSIC;

    companion object {
        fun fromName(raw: String?): AppFontStyle {
            return runCatching {
                if (raw.isNullOrBlank()) ARTISTIC else valueOf(raw.trim().uppercase())
            }.getOrDefault(ARTISTIC)
        }
    }
}

enum class FirstDayMode { AUTO, SATURDAY, MONDAY }

enum class DayGoalsPosition { TOP, BOTTOM }

enum class HabitType { CHECK, NUMBER }

enum class HabitScope { DAY_ONLY, FROM_DATE, ALL_MONTH }

enum class GoalScope { MONTH, WEEK, DAY, QUARTER, YEAR, CUSTOM }

enum class AlarmSoundType { SYSTEM, FILE, RECORDING }

enum class FreezeMode { HYBRID, MONTHLY_LIMIT, MANUAL_ONLY }

enum class DisplayScalePreset {
    AUTO,
    COMPACT,
    COMFORTABLE,
    LARGE,
    LOW_VISION,
    CUSTOM
}

enum class ScreenSizeTier {
    NARROW_PHONE,
    STANDARD_PHONE,
    LARGE_PHONE,
    TABLET
}

enum class ClockFaceStyle {
    DIGITAL_MODERN,
    ANALOG_CLASSIC,
    MINIMAL_CLEAN,
    NEON_NIGHT
}

@Immutable
data class UiVisibilitySettings(
    val showTopTimelineBar: Boolean = true,
    val showDayHeroCard: Boolean = false,
    val showMascotCard: Boolean = false,
    val showStreaksAndFreezes: Boolean = false,
    val showGoalsSection: Boolean = true,
    val showDayNoteCard: Boolean = true,
    val showVoiceNotesSection: Boolean = true,
    val showBottomMicButton: Boolean = true,
    val showMonthQuickStrip: Boolean = true,
    val showFloatingAddButton: Boolean = true
) {
    val allVisible: Boolean
        get() = showTopTimelineBar &&
            showDayHeroCard &&
            showMascotCard &&
            showStreaksAndFreezes &&
            showGoalsSection &&
            showDayNoteCard &&
            showVoiceNotesSection &&
            showBottomMicButton &&
            showMonthQuickStrip &&
            showFloatingAddButton
}

@Immutable
data class ResolvedDisplayScale(
    val uiScale: Float,
    val fontScale: Float,
    val screenTier: ScreenSizeTier,
    val autoUiScale: Float,
    val autoFontScale: Float
)

object DisplayScaleResolver {
    const val MIN_UI_SCALE = 0.80f
    const val MAX_UI_SCALE = 1.30f
    const val MIN_FONT_SCALE = 0.80f
    const val MAX_FONT_SCALE = 1.55f

    fun clampUiScale(value: Float): Float =
        value.coerceIn(MIN_UI_SCALE, MAX_UI_SCALE)

    fun clampFontScale(value: Float): Float =
        value.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)

    fun detectScreenTier(screenWidthDp: Float): ScreenSizeTier = when {
        screenWidthDp < 360f -> ScreenSizeTier.NARROW_PHONE
        screenWidthDp < 420f -> ScreenSizeTier.STANDARD_PHONE
        screenWidthDp < 600f -> ScreenSizeTier.LARGE_PHONE
        else -> ScreenSizeTier.TABLET
    }

    fun autoScalesForWidth(screenWidthDp: Float): Pair<Float, Float> =
        when (detectScreenTier(screenWidthDp)) {
            ScreenSizeTier.NARROW_PHONE -> 0.92f to 0.95f
            ScreenSizeTier.STANDARD_PHONE -> 1.00f to 1.00f
            ScreenSizeTier.LARGE_PHONE -> 1.05f to 1.04f
            ScreenSizeTier.TABLET -> 1.12f to 1.10f
        }

    fun presetScales(preset: DisplayScalePreset, screenWidthDp: Float): Pair<Float, Float> =
        when (preset) {
            DisplayScalePreset.AUTO -> autoScalesForWidth(screenWidthDp)
            DisplayScalePreset.COMPACT -> 0.88f to 0.92f
            DisplayScalePreset.COMFORTABLE -> 1.00f to 1.05f
            DisplayScalePreset.LARGE -> 1.12f to 1.22f
            DisplayScalePreset.LOW_VISION -> 1.20f to 1.40f
            DisplayScalePreset.CUSTOM -> autoScalesForWidth(screenWidthDp)
        }

    fun resolve(screenWidthDp: Float, settings: AppSettings): ResolvedDisplayScale {
        val tier = detectScreenTier(screenWidthDp)
        val (autoUi, autoFont) = autoScalesForWidth(screenWidthDp)
        val (rawUi, rawFont) = when (settings.displayScalePreset) {
            DisplayScalePreset.AUTO -> autoUi to autoFont
            DisplayScalePreset.CUSTOM -> settings.customUiScale to settings.customFontScale
            else -> presetScales(settings.displayScalePreset, screenWidthDp)
        }
        return ResolvedDisplayScale(
            uiScale = clampUiScale(rawUi),
            fontScale = clampFontScale(rawFont),
            screenTier = tier,
            autoUiScale = autoUi,
            autoFontScale = autoFont
        )
    }
}

@Immutable
@Entity(tableName = "slots")
data class SlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val timeMinutes: Int, // Minutes from midnight (e.g. 420 = 07:00)
    val sortOrder: Int,
    val defaultKey: String? = null // "start" | "midday" | "end" | null when user-renamed
)

@Immutable
@Entity(
    tableName = "habits",
    indices = [Index("slotId")]
)
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String = HabitType.CHECK.name, // CHECK | NUMBER
    val iconKey: String = "star",
    val colorHex: Long = 0xFF2563EB,
    val slotId: Long,
    val sortOrder: Int = 0,
    val active: Boolean = true, // false = archived
    val createdAt: Long = System.currentTimeMillis(),
    val targetValue: Double? = null,
    val numberPresetsCsv: String = "5,10,15,20,30",
    val scope: String = HabitScope.FROM_DATE.name, // DAY_ONLY | FROM_DATE | ALL_MONTH (legacy fallback)
    val startDate: String, // YYYY-MM-DD
    val endDate: String? = null, // YYYY-MM-DD (used for DAY_ONLY, ALL_MONTH, or ON_DATE)
    val allDay: Boolean = true,
    val startMinutes: Int? = null, // 0..1439 when !allDay
    val endMinutes: Int? = null, // 0..1439 when !allDay
    val repeatType: String? = null, // null = legacy scope | NONE | DAILY | WEEKLY | MONTHLY | YEARLY
    val repeatInterval: Int = 1,
    val repeatDaysMask: Int = 0, // bit (isoDay - 1): bit0=Mon .. bit6=Sun
    val repeatMonthlyMode: String = "DAY_OF_MONTH", // DAY_OF_MONTH | NTH_WEEKDAY
    val repeatEndType: String = "NEVER", // NEVER | ON_DATE | AFTER_COUNT
    val repeatEndCount: Int? = null,
    val excludedDatesCsv: String = "" // comma-separated YYYY-MM-DD excluded occurrences
) {
    @delegate:Transient
    private val cachedHabitType: HabitType by lazy(LazyThreadSafetyMode.PUBLICATION) {
        when (type) {
            "NUMBER" -> HabitType.NUMBER
            else -> HabitType.CHECK
        }
    }

    @delegate:Transient
    private val cachedHabitScope: HabitScope by lazy(LazyThreadSafetyMode.PUBLICATION) {
        when (scope) {
            "DAY_ONLY" -> HabitScope.DAY_ONLY
            "ALL_MONTH" -> HabitScope.ALL_MONTH
            else -> HabitScope.FROM_DATE
        }
    }

    @delegate:Transient
    private val cachedPresets: List<Double> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        numberPresetsCsv.split(",")
            .mapNotNull { it.trim().toDoubleOrNull() }
            .filter { it > 0 }
            .distinct()
            .ifEmpty { listOf(5.0, 10.0, 15.0, 20.0, 30.0) }
    }

    fun habitTypeEnum(): HabitType = cachedHabitType

    fun habitScopeEnum(): HabitScope = cachedHabitScope

    fun parsedPresets(): List<Double> = cachedPresets

    @delegate:Transient
    private val cachedExcludedDates: Set<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (excludedDatesCsv.isBlank()) emptySet()
        else excludedDatesCsv.split(",").mapNotNull { it.trim().takeIf(String::isNotEmpty) }.toSet()
    }

    fun hasTimedRange(): Boolean = !allDay && startMinutes != null && endMinutes != null && endMinutes > startMinutes

    fun isDateExcluded(dateIso: String): Boolean = cachedExcludedDates.contains(dateIso)

    fun withExcludedDate(dateIso: String): HabitEntity {
        val next = (cachedExcludedDates + dateIso).sorted().joinToString(",")
        return copy(excludedDatesCsv = next)
    }

    fun appliesToDate(dateIso: String): Boolean = RecurrenceEngine.appliesToDate(this, dateIso)
}

@Immutable
@Entity(
    tableName = "day_entries",
    primaryKeys = ["date", "habitId"],
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("habitId"), Index("date")]
)
data class DayEntryEntity(
    val date: String, // YYYY-MM-DD
    val habitId: Long,
    val done: Boolean = false,
    val numberValue: Double? = null,
    val missed: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "day_notes")
data class DayNoteEntity(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val text: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "goals",
    indices = [Index("scope", "periodKey"), Index("parentGoalId"), Index("linkedGroupId")]
)
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scope: String, // DAY | WEEK | MONTH | QUARTER | YEAR | CUSTOM
    val periodKey: String, // 2026-12-08 | 2026-W49 | 2026-12 | 2026-Q4 | 2026 | custom
    val text: String,
    val done: Boolean = false,
    val sortOrder: Int = 0,
    val parentGoalId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val carriedOverFrom: String? = null,
    val category: String? = null, // Optional project/area tag (e.g. Health, Work, Finance)
    val targetDate: String? = null, // Optional deadline YYYY-MM-DD
    val linkedGroupId: String? = null // Shared group UUID linking synced copies across periods
) {
    @delegate:Transient
    private val cachedGoalScope: GoalScope by lazy(LazyThreadSafetyMode.PUBLICATION) {
        when (scope) {
            "MONTH" -> GoalScope.MONTH
            "WEEK" -> GoalScope.WEEK
            "QUARTER" -> GoalScope.QUARTER
            "YEAR" -> GoalScope.YEAR
            "CUSTOM" -> GoalScope.CUSTOM
            else -> GoalScope.DAY
        }
    }

    fun goalScopeEnum(): GoalScope = cachedGoalScope
}

@Immutable
@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("habitId")]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val timeMinutes: Int, // 0..1439
    val daysOfWeekMask: Int = ALL_DAYS_MASK, // bit (isoDay - 1): bit0=Mon .. bit6=Sun
    val enabled: Boolean = true,
    val soundType: String = AlarmSoundType.SYSTEM.name, // SYSTEM | FILE | RECORDING
    val soundUri: String? = null,
    val backgroundImageUri: String? = null,
    val snoozeMinutes: Int = 10,
    val vibrate: Boolean = true,
    val followUpType: String = FollowUpType.NONE.name, // NONE | URL | LOCAL_VIDEO | LOCAL_AUDIO
    val followUpUri: String? = null,
    val followUpLabel: String? = null
) {
    fun followUpSpec(): FollowUpSpec = FollowUpSpec(
        type = FollowUpType.fromName(followUpType),
        uri = followUpUri,
        label = followUpLabel
    )

    fun soundTypeEnum(): AlarmSoundType = when (soundType) {
        "FILE" -> AlarmSoundType.FILE
        "RECORDING" -> AlarmSoundType.RECORDING
        else -> AlarmSoundType.SYSTEM
    }

    fun isDayEnabled(isoDay1To7: Int): Boolean {
        val bit = 1 shl ((isoDay1To7 - 1).coerceIn(0, 6))
        return (daysOfWeekMask and bit) != 0
    }

    companion object {
        const val ALL_DAYS_MASK = 0b1111111
    }
}

@Immutable
@Entity(
    tableName = "voice_notes",
    indices = [Index("date")]
)
data class VoiceNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // YYYY-MM-DD
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "day_photos",
    indices = [Index("date")]
)
data class DayPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // YYYY-MM-DD
    val title: String,
    val filePath: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "streak_freezes",
    primaryKeys = ["date", "habitId"],
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("habitId"), Index("date")]
)
data class StreakFreezeEntity(
    val date: String, // YYYY-MM-DD (the missed day protected by freeze)
    val habitId: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
data class SleepSchedule(
    val sleepMinutes: Int = 23 * 60, // 23:00
    val wakeMinutes: Int = 6 * 60 + 30 // 06:30
)

@Immutable
data class AppSettings(
    val language: AppLanguage = AppLanguage.DE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontStyle: AppFontStyle = AppFontStyle.ARTISTIC,
    val firstDayMode: FirstDayMode = FirstDayMode.MONDAY,
    val dayGoalsPosition: DayGoalsPosition = DayGoalsPosition.TOP,
    val defaultSleepMinutes: Int = 23 * 60,
    val defaultWakeMinutes: Int = 6 * 60 + 30,
    val differentSleepPerDay: Boolean = false,
    val perDaySleep: Map<Int, SleepSchedule> = (1..7).associateWith { SleepSchedule() },
    val freezeMode: FreezeMode = FreezeMode.HYBRID,
    val nightlySummaryEnabled: Boolean = true,
    val nightlySummaryMinutes: Int = 21 * 60 + 30, // 21:30
    val onboardingCompleted: Boolean = false,
    val displayScalePreset: DisplayScalePreset = DisplayScalePreset.AUTO,
    val customUiScale: Float = 1.0f,
    val customFontScale: Float = 1.0f,
    val clockFaceStyle: ClockFaceStyle = ClockFaceStyle.DIGITAL_MODERN,
    val visibility: UiVisibilitySettings = UiVisibilitySettings(),
    val cloudMediaSyncEnabled: Boolean = true,
    val cloudWifiOnlyMedia: Boolean = true,
    val cloudRemoteAlarmEnabled: Boolean = true,
    val lastSyncedAtMs: Long = 0L,
    val deviceId: String = "",
    val deviceRole: String = "",
    val primaryDeviceId: String = ""
) {
    fun resolvedStartIsoDay(): Int = when (firstDayMode) {
        FirstDayMode.AUTO -> 1
        FirstDayMode.SATURDAY -> 6
        FirstDayMode.MONDAY -> 1
    }

    fun isPrimaryDevice(): Boolean = deviceRole == "PRIMARY"
    fun isSecondaryDevice(): Boolean = deviceRole == "SECONDARY"
}

