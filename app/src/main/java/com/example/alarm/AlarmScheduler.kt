package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.AdatyDatabase
import com.example.data.AlarmSoundType
import com.example.data.ReminderEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

object AlarmScheduler {

    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_HABIT_ID = "extra_habit_id"
    const val EXTRA_HABIT_NAME = "extra_habit_name"
    const val EXTRA_SOUND_TYPE = "extra_sound_type"
    const val EXTRA_SOUND_URI = "extra_sound_uri"
    const val EXTRA_BG_IMAGE_URI = "extra_bg_image_uri"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    const val EXTRA_IS_TEST = "extra_is_test"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"

    private const val SNOOZE_REQ_OFFSET = 500_000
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
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_HABIT_ID, reminder.habitId)
            putExtra(EXTRA_HABIT_NAME, habitName)
            putExtra(EXTRA_SOUND_TYPE, reminder.soundType)
            putExtra(EXTRA_SOUND_URI, reminder.soundUri)
            putExtra(EXTRA_BG_IMAGE_URI, reminder.backgroundImageUri)
            putExtra(EXTRA_SNOOZE_MINUTES, reminder.snoozeMinutes)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_IS_SNOOZE, false)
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
        snoozeMinutes: Int
    ) {
        val triggerAt = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_HABIT_ID, habitId)
            putExtra(EXTRA_HABIT_NAME, habitName)
            putExtra(EXTRA_SOUND_TYPE, soundType)
            putExtra(EXTRA_SOUND_URI, soundUri)
            putExtra(EXTRA_BG_IMAGE_URI, bgImageUri)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(EXTRA_IS_TEST, false)
            putExtra(EXTRA_IS_SNOOZE, true)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            SNOOZE_REQ_OFFSET + reminderId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrFallback(context, triggerAt, pendingIntent)
    }

    fun scheduleTestAlarm(context: Context, habitName: String, delaySeconds: Int = 5) {
        val triggerAt = System.currentTimeMillis() + delaySeconds * 1000L
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, -1L)
            putExtra(EXTRA_HABIT_ID, -1L)
            putExtra(EXTRA_HABIT_NAME, habitName)
            putExtra(EXTRA_SOUND_TYPE, AlarmSoundType.SYSTEM.name)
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

    fun cancelReminder(context: Context, reminderId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmTriggerReceiver::class.java)
        val mainPi = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (mainPi != null) am.cancel(mainPi)

        val snoozePi = PendingIntent.getBroadcast(
            context,
            SNOOZE_REQ_OFFSET + reminderId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (snoozePi != null) am.cancel(snoozePi)
    }

    suspend fun rescheduleAllEnabled(context: Context) = withContext(Dispatchers.IO) {
        val db = AdatyDatabase.getInstance(context)
        val enabled = db.reminderDao().getEnabled()
        for (reminder in enabled) {
            val habit = db.habitDao().getById(reminder.habitId)
            if (habit != null && habit.active) {
                scheduleReminder(context, reminder, habit.name)
            } else {
                cancelReminder(context, reminder.id)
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

        // Check today through next 7 days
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
