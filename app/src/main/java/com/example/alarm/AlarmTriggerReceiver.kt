package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.AdatyDatabase
import com.example.data.ClockAlertKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmTriggerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alertKind = ClockAlertKind.fromName(intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_KIND))
        val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L)
        val clockAlarmId = intent.getLongExtra(AlarmScheduler.EXTRA_CLOCK_ALARM_ID, -1L)
        val timerId = intent.getLongExtra(AlarmScheduler.EXTRA_TIMER_ID, -1L)
        val habitId = intent.getLongExtra(AlarmScheduler.EXTRA_HABIT_ID, -1L)
        val habitName = intent.getStringExtra(AlarmScheduler.EXTRA_HABIT_NAME).orEmpty()
        val emoji = intent.getStringExtra(AlarmScheduler.EXTRA_EMOJI).orEmpty()
        val soundType = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_TYPE) ?: "SYSTEM"
        val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
        val bgImageUri = intent.getStringExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI)
        val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
        val gradualVolume = intent.getBooleanExtra(AlarmScheduler.EXTRA_GRADUAL_VOLUME, false)
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 10)
        val snoozeMaxCount = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MAX_COUNT, 0)
        val snoozeUsedCount = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_USED_COUNT, 0)
        val isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false)
        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)

        val serviceIntent = Intent(context, AlarmRingingService::class.java).apply {
            action = AlarmRingingService.ACTION_START_RINGING
            putExtra(AlarmScheduler.EXTRA_ALERT_KIND, alertKind.name)
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
            putExtra(AlarmScheduler.EXTRA_CLOCK_ALARM_ID, clockAlarmId)
            putExtra(AlarmScheduler.EXTRA_TIMER_ID, timerId)
            putExtra(AlarmScheduler.EXTRA_HABIT_ID, habitId)
            putExtra(AlarmScheduler.EXTRA_HABIT_NAME, habitName)
            putExtra(AlarmScheduler.EXTRA_EMOJI, emoji)
            putExtra(AlarmScheduler.EXTRA_SOUND_TYPE, soundType)
            putExtra(AlarmScheduler.EXTRA_SOUND_URI, soundUri)
            putExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI, bgImageUri)
            putExtra(AlarmScheduler.EXTRA_VIBRATE, vibrate)
            putExtra(AlarmScheduler.EXTRA_GRADUAL_VOLUME, gradualVolume)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MAX_COUNT, snoozeMaxCount)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_USED_COUNT, snoozeUsedCount)
            putExtra(AlarmScheduler.EXTRA_IS_TEST, isTest)
        }
        runCatching {
            ContextCompat.startForegroundService(context, serviceIntent)
        }

        if (isTest) return

        when (alertKind) {
            ClockAlertKind.HABIT_REMINDER -> {
                if (!isSnooze && reminderId > 0L) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val db = AdatyDatabase.getInstance(context)
                            val reminder = db.reminderDao().getById(reminderId)
                            val habit = db.habitDao().getById(habitId)
                            if (reminder != null && reminder.enabled && habit != null && habit.active) {
                                AlarmScheduler.scheduleReminder(
                                    context = context,
                                    reminder = reminder,
                                    habitName = habit.name,
                                    minAdvanceMillis = 60_000L
                                )
                            }
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }

            ClockAlertKind.CLOCK_ALARM -> {
                if (!isSnooze && clockAlarmId > 0L) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val db = AdatyDatabase.getInstance(context)
                            val alarm = db.clockAlarmDao().getById(clockAlarmId) ?: return@launch
                            if (alarm.isOneTime()) {
                                db.clockAlarmDao().update(alarm.copy(enabled = false, skipNext = false))
                            } else if (alarm.enabled) {
                                val updated = if (alarm.skipNext) alarm.copy(skipNext = false) else alarm
                                if (alarm.skipNext) db.clockAlarmDao().update(updated)
                                AlarmScheduler.scheduleClockAlarm(
                                    context = context,
                                    alarm = updated,
                                    minAdvanceMillis = 60_000L
                                )
                            }
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }

            ClockAlertKind.TIMER -> {
                if (timerId > 0L) {
                    TimerNotificationHelper.cancel(context, timerId)
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val db = AdatyDatabase.getInstance(context)
                            val timer = db.timerDao().getById(timerId) ?: return@launch
                            db.timerDao().update(
                                timer.copy(
                                    isRunning = false,
                                    remainingMs = 0L,
                                    endAtEpochMs = null
                                )
                            )
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
        }
    }
}
