package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.AdatyDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmTriggerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L)
        val habitId = intent.getLongExtra(AlarmScheduler.EXTRA_HABIT_ID, -1L)
        val habitName = intent.getStringExtra(AlarmScheduler.EXTRA_HABIT_NAME).orEmpty()
        val soundType = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_TYPE) ?: "SYSTEM"
        val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
        val bgImageUri = intent.getStringExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI)
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 10)
        val isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false)
        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)

        val serviceIntent = Intent(context, AlarmRingingService::class.java).apply {
            action = AlarmRingingService.ACTION_START_RINGING
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
            putExtra(AlarmScheduler.EXTRA_HABIT_ID, habitId)
            putExtra(AlarmScheduler.EXTRA_HABIT_NAME, habitName)
            putExtra(AlarmScheduler.EXTRA_SOUND_TYPE, soundType)
            putExtra(AlarmScheduler.EXTRA_SOUND_URI, soundUri)
            putExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI, bgImageUri)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(AlarmScheduler.EXTRA_IS_TEST, isTest)
        }
        runCatching {
            ContextCompat.startForegroundService(context, serviceIntent)
        }

        // Immediately schedule the next recurring occurrence for non-test, non-snooze alarms
        if (!isTest && !isSnooze && reminderId > 0L) {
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
}
