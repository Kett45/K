package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.AdatyApplication
import com.example.cloud.RemoteAlarmSyncPolicy
import com.example.cloud.RemoteAlertStatus
import com.example.data.AdatyDatabase
import com.example.data.AdatyRepository
import com.example.data.ClockAlertKind
import com.example.data.SettingsStore
import com.example.data.SyncEntityType
import com.example.util.DateKey
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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
        val followUpType = intent.getStringExtra(AlarmScheduler.EXTRA_FOLLOW_UP_TYPE) ?: "NONE"
        val followUpUri = intent.getStringExtra(AlarmScheduler.EXTRA_FOLLOW_UP_URI)
        val followUpLabel = intent.getStringExtra(AlarmScheduler.EXTRA_FOLLOW_UP_LABEL)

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
            putExtra(AlarmScheduler.EXTRA_IS_SNOOZE, isSnooze)
            putExtra(AlarmScheduler.EXTRA_FOLLOW_UP_TYPE, followUpType)
            putExtra(AlarmScheduler.EXTRA_FOLLOW_UP_URI, followUpUri)
            putExtra(AlarmScheduler.EXTRA_FOLLOW_UP_LABEL, followUpLabel)
        }

        fun startRinging() {
            runCatching {
                ContextCompat.startForegroundService(context, serviceIntent)
            }
        }

        if (isTest) {
            startRinging()
            return
        }

        val todayIso = DateKey.today().toIsoString()
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AdatyDatabase.getInstance(context)
                val settingsStore = SettingsStore(context)

                when (alertKind) {
                    ClockAlertKind.HABIT_REMINDER -> {
                        val habit = if (habitId > 0L) db.habitDao().getById(habitId) else null
                        val allowLocal = if (habitId > 0L) {
                            HabitAlarmGuardPolicy.shouldRingForHabit(habit, todayIso, isTest = false)
                        } else {
                            true
                        }
                        if (allowLocal) {
                            val suppressed = checkAndMirrorRemoteSuppression(
                                context = context,
                                db = db,
                                settingsStore = settingsStore,
                                alertKind = alertKind,
                                localEntityId = reminderId,
                                reminderId = reminderId,
                                clockAlarmId = -1L,
                                habitId = habitId,
                                habitName = habitName,
                                emoji = emoji,
                                soundType = soundType,
                                soundUri = soundUri,
                                bgImageUri = bgImageUri,
                                vibrate = vibrate,
                                gradualVolume = gradualVolume,
                                snoozeMinutes = snoozeMinutes,
                                snoozeMaxCount = snoozeMaxCount,
                                snoozeUsedCount = snoozeUsedCount,
                                isSnooze = isSnooze,
                                todayIso = todayIso
                            )
                            if (!suppressed) startRinging()
                        }
                        if (!isSnooze && reminderId > 0L) {
                            val reminder = db.reminderDao().getById(reminderId)
                            if (reminder != null && reminder.enabled && habit != null && habit.active) {
                                AlarmScheduler.scheduleReminder(
                                    context = context,
                                    reminder = reminder,
                                    habitName = habit.name,
                                    minAdvanceMillis = 60_000L
                                )
                            }
                        }
                    }

                    ClockAlertKind.CLOCK_ALARM -> {
                        val alarm = if (clockAlarmId > 0L) db.clockAlarmDao().getById(clockAlarmId) else null
                        val effectiveHabitId = alarm?.linkedHabitId?.takeIf { it > 0L } ?: habitId
                        val allowLocal = if (effectiveHabitId > 0L) {
                            val habit = db.habitDao().getById(effectiveHabitId)
                            HabitAlarmGuardPolicy.shouldRingForHabit(habit, todayIso, isTest = false)
                        } else {
                            true
                        }
                        if (allowLocal) {
                            val suppressed = checkAndMirrorRemoteSuppression(
                                context = context,
                                db = db,
                                settingsStore = settingsStore,
                                alertKind = alertKind,
                                localEntityId = clockAlarmId,
                                reminderId = -1L,
                                clockAlarmId = clockAlarmId,
                                habitId = effectiveHabitId,
                                habitName = habitName,
                                emoji = emoji,
                                soundType = soundType,
                                soundUri = soundUri,
                                bgImageUri = bgImageUri,
                                vibrate = vibrate,
                                gradualVolume = gradualVolume,
                                snoozeMinutes = snoozeMinutes,
                                snoozeMaxCount = snoozeMaxCount,
                                snoozeUsedCount = snoozeUsedCount,
                                isSnooze = isSnooze,
                                todayIso = todayIso
                            )
                            if (!suppressed) startRinging()
                        }
                        if (!isSnooze && alarm != null) {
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
                        }
                    }

                    ClockAlertKind.TIMER -> {
                        val suppressed = checkAndMirrorRemoteSuppression(
                            context = context,
                            db = db,
                            settingsStore = settingsStore,
                            alertKind = alertKind,
                            localEntityId = timerId,
                            reminderId = -1L,
                            clockAlarmId = -1L,
                            habitId = -1L,
                            habitName = habitName,
                            emoji = emoji,
                            soundType = soundType,
                            soundUri = soundUri,
                            bgImageUri = bgImageUri,
                            vibrate = vibrate,
                            gradualVolume = gradualVolume,
                            snoozeMinutes = snoozeMinutes,
                            snoozeMaxCount = snoozeMaxCount,
                            snoozeUsedCount = snoozeUsedCount,
                            isSnooze = false,
                            todayIso = todayIso
                        )
                        if (!suppressed) {
                            startRinging()
                        }
                        if (timerId > 0L) {
                            TimerNotificationHelper.cancel(context, timerId)
                            val timer = db.timerDao().getById(timerId)
                            if (timer != null) {
                                db.timerDao().update(
                                    timer.copy(
                                        isRunning = false,
                                        remainingMs = 0L,
                                        endAtEpochMs = null
                                    )
                                )
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    /**
     * Performs a fast fail-open check (1.8s timeout) against the shared Firestore alert occurrence
     * before playing any sound. Returns true if the other device already Dismissed/Done/Snoozed
     * this occurrence within the 10-minute suppression window, mirroring the same outcome locally.
     */
    private suspend fun checkAndMirrorRemoteSuppression(
        context: Context,
        db: AdatyDatabase,
        settingsStore: SettingsStore,
        alertKind: ClockAlertKind,
        localEntityId: Long,
        reminderId: Long,
        clockAlarmId: Long,
        habitId: Long,
        habitName: String,
        emoji: String,
        soundType: String,
        soundUri: String?,
        bgImageUri: String?,
        vibrate: Boolean,
        gradualVolume: Boolean,
        snoozeMinutes: Int,
        snoozeMaxCount: Int,
        snoozeUsedCount: Int,
        isSnooze: Boolean,
        todayIso: String
    ): Boolean {
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return false
        if (uid.isBlank()) return false
        val remoteEnabled = runCatching {
            settingsStore.settingsFlow.first().cloudRemoteAlarmEnabled
        }.getOrDefault(true)
        if (!remoteEnabled) return false

        val app = context.applicationContext as? AdatyApplication ?: return false
        val syncType = when (alertKind) {
            ClockAlertKind.HABIT_REMINDER -> SyncEntityType.REMINDER
            ClockAlertKind.CLOCK_ALARM -> SyncEntityType.CLOCK_ALARM
            ClockAlertKind.TIMER -> SyncEntityType.TIMER
        }
        val entitySyncId = if (localEntityId > 0L) {
            runCatching { db.syncMetadataDao().getByLocal(syncType, localEntityId.toString())?.syncId }.getOrNull()
        } else null
        val sharedAlertId = app.cloudSyncEngine.remoteAlarmController.buildSharedAlertId(
            kind = alertKind,
            entitySyncId = entitySyncId,
            fallbackLabel = habitName
        )

        val snap = app.cloudSyncEngine.remoteAlarmController.fetchAlertSnapshot(
            alertId = sharedAlertId,
            timeoutMs = RemoteAlarmSyncPolicy.PRE_RING_CHECK_TIMEOUT_MS
        ) ?: return false

        val suppressedStatus = RemoteAlarmSyncPolicy.shouldSuppressBeforeRing(
            snapshot = snap,
            isSnoozeAttempt = isSnooze,
            currentSnoozeUsedCount = snoozeUsedCount,
            nowMs = System.currentTimeMillis()
        ) ?: return false

        val resolvedHabitId = habitId.takeIf { it > 0L }
            ?: snap.habitSyncId.takeIf { it.isNotBlank() }?.let { hSync ->
                runCatching { db.syncMetadataDao().getBySyncId(hSync)?.localKey?.toLongOrNull() }.getOrNull()
            } ?: -1L

        val repo = AdatyRepository(context, db, settingsStore)
        when (suppressedStatus) {
            RemoteAlertStatus.DISMISSED -> {
                if (resolvedHabitId > 0L && (alertKind == ClockAlertKind.HABIT_REMINDER || alertKind == ClockAlertKind.CLOCK_ALARM)) {
                    runCatching {
                        repo.markHabitMissed(todayIso, resolvedHabitId, missed = true, refreshWidgets = true)
                    }
                }
            }
            RemoteAlertStatus.DONE -> {
                if (resolvedHabitId > 0L) {
                    runCatching { repo.markHabitDoneFromAlarm(resolvedHabitId) }
                }
            }
            RemoteAlertStatus.SNOOZED -> {
                val remoteSnoozeMin = snap.snoozeMinutes.coerceIn(1, 180)
                val remoteUsed = snap.snoozeUsedCount.coerceAtLeast(AlarmRepeatPolicy.nextUsedCount(snoozeUsedCount))
                if (alertKind == ClockAlertKind.CLOCK_ALARM && clockAlarmId > 0L) {
                    if (snoozeMaxCount == 0 || snoozeUsedCount < snoozeMaxCount) {
                        AlarmScheduler.scheduleClockAlarmSnooze(
                            context = context,
                            clockAlarmId = clockAlarmId,
                            linkedHabitId = resolvedHabitId,
                            label = habitName,
                            emoji = emoji,
                            soundType = soundType,
                            soundUri = soundUri,
                            bgImageUri = bgImageUri,
                            vibrate = vibrate,
                            gradualVolume = gradualVolume,
                            snoozeMinutes = remoteSnoozeMin,
                            snoozeMaxCount = snoozeMaxCount,
                            snoozeUsedCount = remoteUsed
                        )
                    }
                } else if (alertKind == ClockAlertKind.HABIT_REMINDER && reminderId > 0L) {
                    if (snoozeMaxCount == 0 || snoozeUsedCount < snoozeMaxCount) {
                        AlarmScheduler.scheduleSnooze(
                            context = context,
                            reminderId = reminderId,
                            habitId = resolvedHabitId,
                            habitName = habitName,
                            soundType = soundType,
                            soundUri = soundUri,
                            bgImageUri = bgImageUri,
                            snoozeMinutes = remoteSnoozeMin,
                            snoozeMaxCount = snoozeMaxCount,
                            snoozeUsedCount = remoteUsed,
                            vibrate = vibrate
                        )
                    }
                }
            }
            RemoteAlertStatus.RINGING -> return false
        }
        return true
    }
}
