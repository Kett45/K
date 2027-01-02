package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.clock.ClockMath
import com.example.data.AdatyDatabase
import com.example.data.AlarmSoundType
import com.example.data.ClockAlarmEntity
import com.example.data.ClockAlertKind
import com.example.data.ReminderEntity
import com.example.data.TimerEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

object AlarmScheduler {

    const val EXTRA_ALERT_KIND = "extra_alert_kind"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_CLOCK_ALARM_ID = "extra_clock_alarm_id"
    const val EXTRA_TIMER_ID = "extra_timer_id"
    const val EXTRA_HABIT_ID = "extra_habit_id"
    const val EXTRA_HABIT_NAME = "extra_habit_name"
    const val EXTRA_EMOJI = "extra_emoji"
    const val EXTRA_SOUND_TYPE = "extra_sound_type"
    const val EXTRA_SOUND_URI = "extra_sound_uri"
    const val EXTRA_BG_IMAGE_URI = "extra_bg_image_uri"
    const val EXTRA_VIBRATE = "extra_vibrate"
    const val EXTRA_GRADUAL_VOLUME = "extra_gradual_volume"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    const val EXTRA_SNOOZE_MAX_COUNT = "extra_snooze_max_count"
    const val EXTRA_SNOOZE_USED_COUNT = "extra_snooze_used_count"
    const val EXTRA_IS_TEST = "extra_is_test"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_RING_SESSION_ID = "extra_ring_session_id"
    const val EXTRA_FOLLOW_UP_TYPE = "extra_follow_up_type"
    const val EXTRA_FOLLOW_UP_URI = "extra_follow_up_uri"
    const val EXTRA_FOLLOW_UP_LABEL = "extra_follow_up_label"

    const val DEFAULT_HABIT_SNOOZE_MAX_COUNT = 3

    private const val CLOCK_ALARM_REQ_OFFSET = 100_000
    private const val TIMER_REQ_OFFSET = 200_000
    private const val SNOOZE_REQ_OFFSET = 500_000
    private const val CLOCK_SNOOZE_REQ_OFFSET = 600_000
    private const val TEST_ALARM_REQ_CODE = 999_999
    private const val NIGHTLY_SUMMARY_REQ_CODE = 888_777

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    // --- Habit Reminders ---
    fun scheduleReminder(
        context: Context,
        reminder: ReminderEntity,
        habitName: String,
        minAdvanceMillis: Long = 1500L
    ) {
        if (!reminder.enabled || reminder.daysOfWeekMask == 0) {
            cancelReminder(context, reminder.id)
            return
        }
        val triggerAtMillis = computeNextTriggerMillis(
            timeMinutes = reminder.timeMinutes,
            daysMask = reminder.daysOfWeekMask,
            minAdvanceMillis = minAdvanceMillis
        ) ?: return

        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            putExtra(EXTRA_ALERT_KIND, ClockAlertKind.HABIT_REMINDER.name)
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_HABIT_ID, reminder.habitId)
            putExtra(EXTRA_HABIT_NAME, habitName)
            putExtra(EXTRA_SOUND_TYPE, reminder.soundType)
            putExtra(EXTRA_SOUND_URI, reminder.soundUri)
            putExtra(EXTRA_BG_IMAGE_URI, reminder.backgroundImageUri)
            putExtra(EXTRA_VIBRATE, reminder.vibrate)
            putExtra(EXTRA_GRADUAL_VOLUME, false)
            putExtra(EXTRA_SNOOZE_MINUTES, reminder.snoozeMinutes)
            putExtra(EXTRA_SNOOZE_MAX_COUNT, DEFAULT_HABIT_SNOOZE_MAX_COUNT)
            putExtra(EXTRA_SNOOZE_USED_COUNT, 0)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_IS_SNOOZE, false)
            putExtra(EXTRA_FOLLOW_UP_TYPE, reminder.followUpType)
            putExtra(EXTRA_FOLLOW_UP_URI, reminder.followUpUri)
            putExtra(EXTRA_FOLLOW_UP_LABEL, reminder.followUpLabel)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExactOrFallback(context, triggerAtMillis, pendingIntent)
    }

    fun scheduleSnooze(
        context: Context,
        reminderId: Long,
        habitId: Long,
        habitName: String,
        soundType: String,
        soundUri: String?,
        bgImageUri: String?,
        snoozeMinutes: Int,
        snoozeMaxCount: Int = DEFAULT_HABIT_SNOOZE_MAX_COUNT,
        snoozeUsedCount: Int = 0,
        vibrate: Boolean = true,
        followUpType: String = "NONE",
        followUpUri: String? = null,
        followUpLabel: String? = null
    ) {
        val triggerAt = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            putExtra(EXTRA_ALERT_KIND, ClockAlertKind.HABIT_REMINDER.name)
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_HABIT_ID, habitId)
            putExtra(EXTRA_HABIT_NAME, habitName)
            putExtra(EXTRA_SOUND_TYPE, soundType)
            putExtra(EXTRA_SOUND_URI, soundUri)
            putExtra(EXTRA_BG_IMAGE_URI, bgImageUri)
            putExtra(EXTRA_VIBRATE, vibrate)
            putExtra(EXTRA_GRADUAL_VOLUME, false)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(EXTRA_SNOOZE_MAX_COUNT, snoozeMaxCount)
            putExtra(EXTRA_SNOOZE_USED_COUNT, snoozeUsedCount)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_IS_SNOOZE, true)
            putExtra(EXTRA_FOLLOW_UP_TYPE, followUpType)
            putExtra(EXTRA_FOLLOW_UP_URI, followUpUri)
            putExtra(EXTRA_FOLLOW_UP_LABEL, followUpLabel)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            SNOOZE_REQ_OFFSET + reminderId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrFallback(context, triggerAt, pendingIntent)
    }

    fun cancelReminder(context: Context, reminderId: Long) {
        cancelBroadcast(context, reminderId.toInt())
        cancelReminderSnooze(context, reminderId)
    }

    fun cancelReminderSnooze(context: Context, reminderId: Long) {
        if (reminderId > 0L) {
            cancelBroadcast(context, SNOOZE_REQ_OFFSET + reminderId.toInt())
        }
    }

    // --- Standalone Clock Alarms ---
    fun scheduleClockAlarm(
        context: Context,
        alarm: ClockAlarmEntity,
        minAdvanceMillis: Long = 1500L
    ) {
        if (!alarm.enabled) {
            cancelClockAlarm(context, alarm.id)
            return
        }
        val triggerAtMillis = ClockMath.computeNextClockAlarmTriggerMillis(
            alarm = alarm,
            nowMillis = System.currentTimeMillis(),
            minAdvanceMillis = minAdvanceMillis
        ) ?: return

        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            putExtra(EXTRA_ALERT_KIND, ClockAlertKind.CLOCK_ALARM.name)
            putExtra(EXTRA_CLOCK_ALARM_ID, alarm.id)
            putExtra(EXTRA_HABIT_ID, alarm.linkedHabitId ?: -1L)
            putExtra(EXTRA_HABIT_NAME, alarm.label)
            putExtra(EXTRA_EMOJI, alarm.emoji)
            putExtra(EXTRA_SOUND_TYPE, alarm.soundType)
            putExtra(EXTRA_SOUND_URI, alarm.soundUri)
            putExtra(EXTRA_BG_IMAGE_URI, alarm.backgroundImageUri)
            putExtra(EXTRA_VIBRATE, alarm.vibrate)
            putExtra(EXTRA_GRADUAL_VOLUME, alarm.gradualVolume)
            putExtra(EXTRA_SNOOZE_MINUTES, alarm.snoozeMinutes)
            putExtra(EXTRA_SNOOZE_MAX_COUNT, alarm.snoozeMaxCount)
            putExtra(EXTRA_SNOOZE_USED_COUNT, 0)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_IS_SNOOZE, false)
            putExtra(EXTRA_FOLLOW_UP_TYPE, alarm.followUpType)
            putExtra(EXTRA_FOLLOW_UP_URI, alarm.followUpUri)
            putExtra(EXTRA_FOLLOW_UP_LABEL, alarm.followUpLabel)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            CLOCK_ALARM_REQ_OFFSET + alarm.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExactOrFallback(context, triggerAtMillis, pendingIntent)
    }

    fun scheduleClockAlarmSnooze(
        context: Context,
        clockAlarmId: Long,
        linkedHabitId: Long,
        label: String,
        emoji: String,
        soundType: String,
        soundUri: String?,
        bgImageUri: String?,
        vibrate: Boolean,
        gradualVolume: Boolean,
        snoozeMinutes: Int,
        snoozeMaxCount: Int,
        snoozeUsedCount: Int,
        followUpType: String = "NONE",
        followUpUri: String? = null,
        followUpLabel: String? = null
    ) {
        val triggerAt = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            putExtra(EXTRA_ALERT_KIND, ClockAlertKind.CLOCK_ALARM.name)
            putExtra(EXTRA_CLOCK_ALARM_ID, clockAlarmId)
            putExtra(EXTRA_HABIT_ID, linkedHabitId)
            putExtra(EXTRA_HABIT_NAME, label)
            putExtra(EXTRA_EMOJI, emoji)
            putExtra(EXTRA_SOUND_TYPE, soundType)
            putExtra(EXTRA_SOUND_URI, soundUri)
            putExtra(EXTRA_BG_IMAGE_URI, bgImageUri)
            putExtra(EXTRA_VIBRATE, vibrate)
            putExtra(EXTRA_GRADUAL_VOLUME, gradualVolume)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(EXTRA_SNOOZE_MAX_COUNT, snoozeMaxCount)
            putExtra(EXTRA_SNOOZE_USED_COUNT, snoozeUsedCount)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_IS_SNOOZE, true)
            putExtra(EXTRA_FOLLOW_UP_TYPE, followUpType)
            putExtra(EXTRA_FOLLOW_UP_URI, followUpUri)
            putExtra(EXTRA_FOLLOW_UP_LABEL, followUpLabel)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            CLOCK_SNOOZE_REQ_OFFSET + clockAlarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrFallback(context, triggerAt, pendingIntent)
    }

    fun cancelClockAlarm(context: Context, alarmId: Long) {
        cancelBroadcast(context, CLOCK_ALARM_REQ_OFFSET + alarmId.toInt())
        cancelClockAlarmSnooze(context, alarmId)
    }

    fun cancelClockAlarmSnooze(context: Context, alarmId: Long) {
        if (alarmId > 0L) {
            cancelBroadcast(context, CLOCK_SNOOZE_REQ_OFFSET + alarmId.toInt())
        }
    }

    // --- Concurrent Countdown Timers ---
    fun scheduleTimer(context: Context, timer: TimerEntity) {
        val endAt = timer.endAtEpochMs
        if (!timer.isRunning || endAt == null || endAt <= System.currentTimeMillis()) {
            cancelTimer(context, timer.id)
            return
        }
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            putExtra(EXTRA_ALERT_KIND, ClockAlertKind.TIMER.name)
            putExtra(EXTRA_TIMER_ID, timer.id)
            putExtra(EXTRA_HABIT_NAME, timer.label)
            putExtra(EXTRA_EMOJI, "⏳")
            putExtra(EXTRA_SOUND_TYPE, timer.soundType)
            putExtra(EXTRA_SOUND_URI, timer.soundUri)
            putExtra(EXTRA_VIBRATE, true)
            putExtra(EXTRA_GRADUAL_VOLUME, false)
            putExtra(EXTRA_SNOOZE_MINUTES, 1)
            putExtra(EXTRA_SNOOZE_MAX_COUNT, 0)
            putExtra(EXTRA_SNOOZE_USED_COUNT, 0)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_IS_SNOOZE, false)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            TIMER_REQ_OFFSET + timer.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrFallback(context, endAt, pendingIntent)
    }

    fun cancelTimer(context: Context, timerId: Long) {
        cancelBroadcast(context, TIMER_REQ_OFFSET + timerId.toInt())
    }

    // --- Test Alarm ---
    fun scheduleTestAlarm(context: Context, habitName: String, delaySeconds: Int = 5) {
        val triggerAt = System.currentTimeMillis() + delaySeconds * 1000L
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            putExtra(EXTRA_ALERT_KIND, ClockAlertKind.HABIT_REMINDER.name)
            putExtra(EXTRA_REMINDER_ID, -1L)
            putExtra(EXTRA_HABIT_ID, -1L)
            putExtra(EXTRA_HABIT_NAME, habitName)
            putExtra(EXTRA_SOUND_TYPE, AlarmSoundType.SYSTEM.name)
            putExtra(EXTRA_VIBRATE, true)
            putExtra(EXTRA_GRADUAL_VOLUME, false)
            putExtra(EXTRA_SNOOZE_MINUTES, 5)
            putExtra(EXTRA_IS_TEST, true)
            putExtra(EXTRA_IS_SNOOZE, false)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            TEST_ALARM_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrFallback(context, triggerAt, pendingIntent)
    }

    suspend fun rescheduleAllEnabled(context: Context) = withContext(Dispatchers.IO) {
        val db = AdatyDatabase.getInstance(context)

        // 1. Habit Reminders
        val enabledReminders = db.reminderDao().getEnabled()
        for (reminder in enabledReminders) {
            val habit = db.habitDao().getById(reminder.habitId)
            if (habit != null && habit.active) {
                scheduleReminder(context, reminder, habit.name)
            } else {
                cancelReminder(context, reminder.id)
            }
        }

        // 2. Standalone Clock Alarms
        val enabledClockAlarms = db.clockAlarmDao().getEnabled()
        for (alarm in enabledClockAlarms) {
            scheduleClockAlarm(context, alarm)
        }

        // 3. Running Countdown Timers
        val now = System.currentTimeMillis()
        val runningTimers = db.timerDao().getRunning()
        for (timer in runningTimers) {
            val endAt = timer.endAtEpochMs
            if (endAt != null && endAt > now) {
                scheduleTimer(context, timer)
            } else {
                db.timerDao().update(timer.copy(isRunning = false, remainingMs = 0L, endAtEpochMs = null))
                cancelTimer(context, timer.id)
            }
        }
    }

    fun scheduleNightlySummary(context: Context, enabled: Boolean, timeMinutes: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NightlySummaryReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            NIGHTLY_SUMMARY_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (!enabled) {
            am.cancel(pi)
            return
        }
        val triggerAt = computeNextTriggerMillis(timeMinutes, ReminderEntity.ALL_DAYS_MASK) ?: return
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } catch (_: SecurityException) {
            am.set(AlarmManager.RTC, triggerAt, pi)
        }
    }

    private fun cancelBroadcast(context: Context, requestCode: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmTriggerReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) am.cancel(pi)
    }

    private fun scheduleExactOrFallback(
        context: Context,
        triggerAtMillis: Long,
        operation: PendingIntent
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            if (canScheduleExact(context)) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
                am.setAlarmClock(info, operation)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
        }
    }

    fun computeNextTriggerMillis(
        timeMinutes: Int,
        daysMask: Int,
        nowMillis: Long = System.currentTimeMillis(),
        minAdvanceMillis: Long = 1500L
    ): Long? {
        if (daysMask == 0) return null
        val hour = (timeMinutes / 60).coerceIn(0, 23)
        val minute = (timeMinutes % 60).coerceIn(0, 59)

        val candidate = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        for (dayOffset in 0..7) {
            val testCal = (candidate.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            if (testCal.timeInMillis <= nowMillis + minAdvanceMillis) continue
            val isoDay = calendarToIsoDay(testCal.get(Calendar.DAY_OF_WEEK))
            val bit = 1 shl (isoDay - 1)
            if ((daysMask and bit) != 0) {
                return testCal.timeInMillis
            }
        }
        return null
    }

    private fun calendarToIsoDay(calDayOfWeek: Int): Int = when (calDayOfWeek) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 1
    }
}
