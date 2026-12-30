package com.example.cloud

import com.example.data.AppFontStyle
import com.example.data.AppLanguage
import com.example.data.AppSettings
import com.example.data.ClockAlarmEntity
import com.example.data.ClockFaceStyle
import com.example.data.DayEntryEntity
import com.example.data.DayGoalsPosition
import com.example.data.DayNoteEntity
import com.example.data.DisplayScalePreset
import com.example.data.FirstDayMode
import com.example.data.FreezeMode
import com.example.data.GoalEntity
import com.example.data.HabitEntity
import com.example.data.ReminderEntity
import com.example.data.SleepSchedule
import com.example.data.SlotEntity
import com.example.data.StreakFreezeEntity
import com.example.data.ThemeMode
import com.example.data.TimerEntity
import com.example.data.TimerPresetEntity
import com.example.data.UiVisibilitySettings
import com.example.data.WorldCityEntity
import org.json.JSONObject

/**
 * Pure JSON encoder/decoder for Adaty structured sync payloads.
 * Foreign keys are stored as cross-device syncIds rather than local Room auto-increment IDs.
 */
object CloudSyncCodec {

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (!has(key) || isNull(key)) null else optLong(key)

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (!has(key) || isNull(key)) null else optDouble(key)

    fun encodeSlot(e: SlotEntity): String = JSONObject().apply {
        put("name", e.name)
        put("timeMinutes", e.timeMinutes)
        put("sortOrder", e.sortOrder)
        put("defaultKey", e.defaultKey ?: JSONObject.NULL)
    }.toString()

    fun decodeSlot(json: String, existingId: Long = 0L): SlotEntity {
        val o = JSONObject(json)
        return SlotEntity(
            id = existingId,
            name = o.optString("name"),
            timeMinutes = o.optInt("timeMinutes", 420),
            sortOrder = o.optInt("sortOrder", 0),
            defaultKey = o.optStringOrNull("defaultKey")
        )
    }

    fun encodeHabit(e: HabitEntity, slotSyncId: String): String = JSONObject().apply {
        put("name", e.name)
        put("type", e.type)
        put("iconKey", e.iconKey)
        put("colorHex", e.colorHex)
        put("slotSyncId", slotSyncId)
        put("sortOrder", e.sortOrder)
        put("active", e.active)
        put("createdAt", e.createdAt)
        put("targetValue", e.targetValue ?: JSONObject.NULL)
        put("numberPresetsCsv", e.numberPresetsCsv)
        put("scope", e.scope)
        put("startDate", e.startDate)
        put("endDate", e.endDate ?: JSONObject.NULL)
        put("allDay", e.allDay)
        put("startMinutes", e.startMinutes ?: JSONObject.NULL)
        put("endMinutes", e.endMinutes ?: JSONObject.NULL)
        put("repeatType", e.repeatType ?: JSONObject.NULL)
        put("repeatInterval", e.repeatInterval)
        put("repeatDaysMask", e.repeatDaysMask)
        put("repeatMonthlyMode", e.repeatMonthlyMode)
        put("repeatEndType", e.repeatEndType)
        put("repeatEndCount", e.repeatEndCount ?: JSONObject.NULL)
        put("excludedDatesCsv", e.excludedDatesCsv)
    }.toString()

    fun decodeHabit(json: String, slotId: Long, existingId: Long = 0L): HabitEntity {
        val o = JSONObject(json)
        val startMin = o.optIntOrNull("startMinutes")
        val endMin = o.optIntOrNull("endMinutes")
        val hasValidRange = startMin != null && endMin != null && endMin > startMin
        val resolvedAllDay = if (hasValidRange) false else o.optBoolean("allDay", true)
        return HabitEntity(
            id = existingId,
            name = o.optString("name"),
            type = o.optString("type", "CHECK"),
            iconKey = o.optString("iconKey", "star"),
            colorHex = o.optLong("colorHex", 0xFF2563EB),
            slotId = slotId,
            sortOrder = o.optInt("sortOrder", 0),
            active = o.optBoolean("active", true),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            targetValue = o.optDoubleOrNull("targetValue"),
            numberPresetsCsv = o.optString("numberPresetsCsv", "5,10,15,20,30"),
            scope = o.optString("scope", "FROM_DATE"),
            startDate = o.optString("startDate", "2026-01-01"),
            endDate = o.optStringOrNull("endDate"),
            allDay = resolvedAllDay,
            startMinutes = startMin,
            endMinutes = endMin,
            repeatType = o.optStringOrNull("repeatType"),
            repeatInterval = o.optInt("repeatInterval", 1),
            repeatDaysMask = o.optInt("repeatDaysMask", 0),
            repeatMonthlyMode = o.optString("repeatMonthlyMode", "DAY_OF_MONTH"),
            repeatEndType = o.optString("repeatEndType", "NEVER"),
            repeatEndCount = o.optIntOrNull("repeatEndCount"),
            excludedDatesCsv = o.optString("excludedDatesCsv", "")
        )
    }

    fun encodeDayEntry(e: DayEntryEntity, habitSyncId: String): String = JSONObject().apply {
        put("date", e.date)
        put("habitSyncId", habitSyncId)
        put("done", e.done)
        put("numberValue", e.numberValue ?: JSONObject.NULL)
        put("missed", e.missed)
        put("updatedAt", e.updatedAt)
    }.toString()

    fun decodeDayEntry(json: String, habitId: Long): DayEntryEntity {
        val o = JSONObject(json)
        return DayEntryEntity(
            date = o.optString("date"),
            habitId = habitId,
            done = o.optBoolean("done", false),
            numberValue = o.optDoubleOrNull("numberValue"),
            missed = o.optBoolean("missed", false),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    fun encodeDayNote(e: DayNoteEntity): String = JSONObject().apply {
        put("date", e.date)
        put("text", e.text)
        put("updatedAt", e.updatedAt)
    }.toString()

    fun decodeDayNote(json: String): DayNoteEntity {
        val o = JSONObject(json)
        return DayNoteEntity(
            date = o.optString("date"),
            text = o.optString("text"),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    fun encodeGoal(e: GoalEntity, parentGoalSyncId: String?): String = JSONObject().apply {
        put("scope", e.scope)
        put("periodKey", e.periodKey)
        put("text", e.text)
        put("done", e.done)
        put("sortOrder", e.sortOrder)
        put("parentGoalSyncId", parentGoalSyncId ?: JSONObject.NULL)
        put("createdAt", e.createdAt)
        put("carriedOverFrom", e.carriedOverFrom ?: JSONObject.NULL)
        put("category", e.category ?: JSONObject.NULL)
        put("targetDate", e.targetDate ?: JSONObject.NULL)
        put("linkedGroupId", e.linkedGroupId ?: JSONObject.NULL)
    }.toString()

    fun decodeGoal(json: String, parentGoalId: Long?, existingId: Long = 0L): GoalEntity {
        val o = JSONObject(json)
        return GoalEntity(
            id = existingId,
            scope = o.optString("scope", "DAY"),
            periodKey = o.optString("periodKey"),
            text = o.optString("text"),
            done = o.optBoolean("done", false),
            sortOrder = o.optInt("sortOrder", 0),
            parentGoalId = parentGoalId,
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            carriedOverFrom = o.optStringOrNull("carriedOverFrom"),
            category = o.optStringOrNull("category"),
            targetDate = o.optStringOrNull("targetDate"),
            linkedGroupId = o.optStringOrNull("linkedGroupId")
        )
    }

    fun encodeReminder(e: ReminderEntity, habitSyncId: String): String = JSONObject().apply {
        put("habitSyncId", habitSyncId)
        put("timeMinutes", e.timeMinutes)
        put("daysOfWeekMask", e.daysOfWeekMask)
        put("enabled", e.enabled)
        put("soundType", e.soundType)
        put("soundUri", e.soundUri ?: JSONObject.NULL)
        put("backgroundImageUri", e.backgroundImageUri ?: JSONObject.NULL)
        put("snoozeMinutes", e.snoozeMinutes)
        put("vibrate", e.vibrate)
    }.toString()

    fun decodeReminder(json: String, habitId: Long, existingId: Long = 0L): ReminderEntity {
        val o = JSONObject(json)
        return ReminderEntity(
            id = existingId,
            habitId = habitId,
            timeMinutes = o.optInt("timeMinutes", 480),
            daysOfWeekMask = o.optInt("daysOfWeekMask", ReminderEntity.ALL_DAYS_MASK),
            enabled = o.optBoolean("enabled", true),
            soundType = o.optString("soundType", "SYSTEM"),
            soundUri = o.optStringOrNull("soundUri"),
            backgroundImageUri = o.optStringOrNull("backgroundImageUri"),
            snoozeMinutes = o.optInt("snoozeMinutes", 10),
            vibrate = o.optBoolean("vibrate", true)
        )
    }

    fun encodeClockAlarm(e: ClockAlarmEntity, linkedHabitSyncId: String?): String = JSONObject().apply {
        put("timeMinutes", e.timeMinutes)
        put("daysOfWeekMask", e.daysOfWeekMask)
        put("enabled", e.enabled)
        put("label", e.label)
        put("emoji", e.emoji)
        put("soundType", e.soundType)
        put("soundUri", e.soundUri ?: JSONObject.NULL)
        put("backgroundImageUri", e.backgroundImageUri ?: JSONObject.NULL)
        put("vibrate", e.vibrate)
        put("gradualVolume", e.gradualVolume)
        put("snoozeMinutes", e.snoozeMinutes)
        put("snoozeMaxCount", e.snoozeMaxCount)
        put("skipNext", e.skipNext)
        put("linkedHabitSyncId", linkedHabitSyncId ?: JSONObject.NULL)
        put("createdAt", e.createdAt)
    }.toString()

    fun decodeClockAlarm(json: String, linkedHabitId: Long?, existingId: Long = 0L): ClockAlarmEntity {
        val o = JSONObject(json)
        return ClockAlarmEntity(
            id = existingId,
            timeMinutes = o.optInt("timeMinutes", 420),
            daysOfWeekMask = o.optInt("daysOfWeekMask", 0),
            enabled = o.optBoolean("enabled", true),
            label = o.optString("label", ""),
            emoji = o.optString("emoji", "⏰"),
            soundType = o.optString("soundType", "SYSTEM"),
            soundUri = o.optStringOrNull("soundUri"),
            backgroundImageUri = o.optStringOrNull("backgroundImageUri"),
            vibrate = o.optBoolean("vibrate", true),
            gradualVolume = o.optBoolean("gradualVolume", false),
            snoozeMinutes = o.optInt("snoozeMinutes", 10),
            snoozeMaxCount = o.optInt("snoozeMaxCount", 3),
            skipNext = o.optBoolean("skipNext", false),
            linkedHabitId = linkedHabitId,
            createdAt = o.optLong("createdAt", System.currentTimeMillis())
        )
    }

    fun encodeTimer(e: TimerEntity): String = JSONObject().apply {
        put("label", e.label)
        put("totalDurationMs", e.totalDurationMs)
        put("remainingMs", e.remainingMs)
        put("endAtEpochMs", e.endAtEpochMs ?: JSONObject.NULL)
        put("isRunning", e.isRunning)
        put("soundType", e.soundType)
        put("soundUri", e.soundUri ?: JSONObject.NULL)
        put("createdAt", e.createdAt)
    }.toString()

    fun decodeTimer(json: String, existingId: Long = 0L): TimerEntity {
        val o = JSONObject(json)
        return TimerEntity(
            id = existingId,
            label = o.optString("label", ""),
            totalDurationMs = o.optLong("totalDurationMs", 60_000L),
            remainingMs = o.optLong("remainingMs", 60_000L),
            endAtEpochMs = o.optLongOrNull("endAtEpochMs"),
            isRunning = o.optBoolean("isRunning", false),
            soundType = o.optString("soundType", "SYSTEM"),
            soundUri = o.optStringOrNull("soundUri"),
            createdAt = o.optLong("createdAt", System.currentTimeMillis())
        )
    }

    fun encodeTimerPreset(e: TimerPresetEntity): String = JSONObject().apply {
        put("label", e.label)
        put("durationSeconds", e.durationSeconds)
        put("sortOrder", e.sortOrder)
    }.toString()

    fun decodeTimerPreset(json: String, existingId: Long = 0L): TimerPresetEntity {
        val o = JSONObject(json)
        return TimerPresetEntity(
            id = existingId,
            label = o.optString("label", ""),
            durationSeconds = o.optLong("durationSeconds", 300L),
            sortOrder = o.optInt("sortOrder", 0)
        )
    }

    fun encodeWorldCity(e: WorldCityEntity): String = JSONObject().apply {
        put("cityKey", e.cityKey)
        put("nameAr", e.nameAr)
        put("nameDe", e.nameDe)
        put("countryAr", e.countryAr)
        put("countryDe", e.countryDe)
        put("timeZoneId", e.timeZoneId)
        put("sortOrder", e.sortOrder)
    }.toString()

    fun decodeWorldCity(json: String, existingId: Long = 0L): WorldCityEntity {
        val o = JSONObject(json)
        return WorldCityEntity(
            id = existingId,
            cityKey = o.optString("cityKey"),
            nameAr = o.optString("nameAr"),
            nameDe = o.optString("nameDe"),
            countryAr = o.optString("countryAr"),
            countryDe = o.optString("countryDe"),
            timeZoneId = o.optString("timeZoneId", "UTC"),
            sortOrder = o.optInt("sortOrder", 0)
        )
    }

    fun encodeStreakFreeze(e: StreakFreezeEntity, habitSyncId: String): String = JSONObject().apply {
        put("date", e.date)
        put("habitSyncId", habitSyncId)
        put("createdAt", e.createdAt)
    }.toString()

    fun decodeStreakFreeze(json: String, habitId: Long): StreakFreezeEntity {
        val o = JSONObject(json)
        return StreakFreezeEntity(
            date = o.optString("date"),
            habitId = habitId,
            createdAt = o.optLong("createdAt", System.currentTimeMillis())
        )
    }

    fun encodeSettings(s: AppSettings): String = JSONObject().apply {
        put("language", s.language.code)
        put("themeMode", s.themeMode.name)
        put("fontStyle", s.fontStyle.name)
        put("firstDayMode", s.firstDayMode.name)
        put("dayGoalsPosition", s.dayGoalsPosition.name)
        put("defaultSleepMinutes", s.defaultSleepMinutes)
        put("defaultWakeMinutes", s.defaultWakeMinutes)
        put("differentSleepPerDay", s.differentSleepPerDay)
        put("freezeMode", s.freezeMode.name)
        put("nightlySummaryEnabled", s.nightlySummaryEnabled)
        put("nightlySummaryMinutes", s.nightlySummaryMinutes)
        put("displayScalePreset", s.displayScalePreset.name)
        put("customUiScale", s.customUiScale.toDouble())
        put("customFontScale", s.customFontScale.toDouble())
        put("clockFaceStyle", s.clockFaceStyle.name)
        val perDay = JSONObject()
        s.perDaySleep.forEach { (day, sched) ->
            perDay.put(day.toString(), JSONObject().apply {
                put("s", sched.sleepMinutes)
                put("w", sched.wakeMinutes)
            })
        }
        put("perDaySleep", perDay)
        put("visibility", JSONObject().apply {
            put("topTimeline", s.visibility.showTopTimelineBar)
            put("hero", s.visibility.showDayHeroCard)
            put("mascot", s.visibility.showMascotCard)
            put("streaks", s.visibility.showStreaksAndFreezes)
            put("goals", s.visibility.showGoalsSection)
            put("note", s.visibility.showDayNoteCard)
            put("voice", s.visibility.showVoiceNotesSection)
            put("mic", s.visibility.showBottomMicButton)
            put("monthStrip", s.visibility.showMonthQuickStrip)
            put("fab", s.visibility.showFloatingAddButton)
        })
    }.toString()

    fun decodeSettings(json: String, current: AppSettings): AppSettings {
        val o = JSONObject(json)
        val perDayObj = o.optJSONObject("perDaySleep")
        val perDay = (1..7).associateWith { day ->
            val d = perDayObj?.optJSONObject(day.toString())
            if (d != null) {
                SleepSchedule(
                    sleepMinutes = d.optInt("s", current.defaultSleepMinutes),
                    wakeMinutes = d.optInt("w", current.defaultWakeMinutes)
                )
            } else {
                current.perDaySleep[day] ?: SleepSchedule()
            }
        }
        val visObj = o.optJSONObject("visibility")
        val vis = if (visObj != null) {
            UiVisibilitySettings(
                showTopTimelineBar = visObj.optBoolean("topTimeline", true),
                showDayHeroCard = visObj.optBoolean("hero", false),
                showMascotCard = visObj.optBoolean("mascot", false),
                showStreaksAndFreezes = visObj.optBoolean("streaks", false),
                showGoalsSection = visObj.optBoolean("goals", true),
                showDayNoteCard = visObj.optBoolean("note", true),
                showVoiceNotesSection = visObj.optBoolean("voice", true),
                showBottomMicButton = visObj.optBoolean("mic", true),
                showMonthQuickStrip = visObj.optBoolean("monthStrip", true),
                showFloatingAddButton = visObj.optBoolean("fab", true)
            )
        } else {
            current.visibility
        }
        return current.copy(
            language = AppLanguage.fromCode(o.optString("language", current.language.code)),
            themeMode = ThemeMode.entries.firstOrNull { it.name == o.optString("themeMode") } ?: current.themeMode,
            fontStyle = AppFontStyle.entries.firstOrNull { it.name == o.optString("fontStyle") } ?: current.fontStyle,
            firstDayMode = FirstDayMode.entries.firstOrNull { it.name == o.optString("firstDayMode") } ?: current.firstDayMode,
            dayGoalsPosition = DayGoalsPosition.entries.firstOrNull { it.name == o.optString("dayGoalsPosition") } ?: current.dayGoalsPosition,
            defaultSleepMinutes = o.optInt("defaultSleepMinutes", current.defaultSleepMinutes),
            defaultWakeMinutes = o.optInt("defaultWakeMinutes", current.defaultWakeMinutes),
            differentSleepPerDay = o.optBoolean("differentSleepPerDay", current.differentSleepPerDay),
            perDaySleep = perDay,
            freezeMode = FreezeMode.entries.firstOrNull { it.name == o.optString("freezeMode") } ?: current.freezeMode,
            nightlySummaryEnabled = o.optBoolean("nightlySummaryEnabled", current.nightlySummaryEnabled),
            nightlySummaryMinutes = o.optInt("nightlySummaryMinutes", current.nightlySummaryMinutes),
            displayScalePreset = DisplayScalePreset.entries.firstOrNull { it.name == o.optString("displayScalePreset") } ?: current.displayScalePreset,
            customUiScale = o.optDouble("customUiScale", current.customUiScale.toDouble()).toFloat(),
            customFontScale = o.optDouble("customFontScale", current.customFontScale.toDouble()).toFloat(),
            clockFaceStyle = ClockFaceStyle.entries.firstOrNull { it.name == o.optString("clockFaceStyle") } ?: current.clockFaceStyle,
            visibility = vis
        )
    }
}
