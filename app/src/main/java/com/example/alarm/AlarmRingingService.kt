package com.example.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.AdatyApplication
import com.example.R
import com.example.cloud.RemoteAlarmController
import com.example.cloud.RemoteAlarmSyncPolicy
import com.example.cloud.RemoteAlertStatus
import com.example.data.AdatyDatabase
import com.example.data.AdatyRepository
import com.example.data.AlarmSoundType
import com.example.data.AppLanguage
import com.example.data.ClockAlertKind
import com.example.data.SettingsStore
import com.example.data.SyncEntityType
import com.example.localization.stringsFor
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.atomic.AtomicLong

object AlarmRepeatPolicy {
    const val RING_CYCLE_DURATION_MS = 60_000L
    const val WAKE_LOCK_TIMEOUT_MS = RING_CYCLE_DURATION_MS + 15_000L
    const val MAX_UNATTENDED_UNLIMITED_REPEATS = 10

    /**
     * Determines whether an unattended alarm that finished its ring cycle
     * should schedule another repeat ring after snoozeMinutes.
     */
    fun shouldScheduleNextRepeat(
        alertKind: ClockAlertKind,
        snoozeMaxCount: Int,
        snoozeUsedCount: Int,
        isTest: Boolean
    ): Boolean {
        if (isTest) return false
        return when (alertKind) {
            ClockAlertKind.TIMER -> false
            ClockAlertKind.CLOCK_ALARM,
            ClockAlertKind.HABIT_REMINDER -> {
                if (snoozeMaxCount > 0) snoozeUsedCount < snoozeMaxCount
                else snoozeUsedCount < MAX_UNATTENDED_UNLIMITED_REPEATS
            }
        }
    }

    fun nextUsedCount(currentUsedCount: Int): Int = (currentUsedCount + 1).coerceAtLeast(1)
}

class AlarmRingingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var screenWakeLock: PowerManager.WakeLock? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val autoStopRunnable = Runnable { handleAutoStopTimeout() }
    private var currentSessionId: Long = -1L
    private var volumeRampStep = 0
    private val volumeRampRunnable = object : Runnable {
        override fun run() {
            val mp = mediaPlayer ?: return
            volumeRampStep++
            val progress = (volumeRampStep / 20f).coerceIn(0f, 1f)
            val vol = 0.15f + 0.85f * progress
            runCatching { mp.setVolume(vol, vol) }
            if (volumeRampStep < 20) {
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    private var currentAlertKind: ClockAlertKind = ClockAlertKind.HABIT_REMINDER
    private var currentReminderId: Long = -1L
    private var currentClockAlarmId: Long = -1L
    private var currentTimerId: Long = -1L
    private var currentHabitId: Long = -1L
    private var currentHabitName: String = ""
    private var currentEmoji: String = "⏰"
    private var currentSoundType: String = AlarmSoundType.SYSTEM.name
    private var currentSoundUri: String? = null
    private var currentBgImageUri: String? = null
    private var currentVibrate: Boolean = true
    private var currentGradualVolume: Boolean = false
    private var currentSnoozeMinutes: Int = 10
    private var currentSnoozeMaxCount: Int = 0
    private var currentSnoozeUsedCount: Int = 0
    private var currentIsTest: Boolean = false
    private var currentIsSnoozeAttempt: Boolean = false
    private var currentRingStartedAtMs: Long = 0L
    private var currentFollowUpType: String = "NONE"
    private var currentFollowUpUri: String? = null
    private var currentFollowUpLabel: String? = null
    private var activeRemoteAlertId: String? = null
    private var currentEntitySyncId: String = ""
    private var currentHabitSyncId: String = ""
    private var remoteWatchJob: Job? = null
    private val remoteController: RemoteAlarmController? by lazy {
        runCatching { RemoteAlarmController(applicationContext) }.getOrNull()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISMISS -> {
                val kind = ClockAlertKind.fromName(
                    intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_KIND) ?: currentAlertKind.name
                )
                val tId = intent.getLongExtra(AlarmScheduler.EXTRA_TIMER_ID, currentTimerId)
                val cId = intent.getLongExtra(AlarmScheduler.EXTRA_CLOCK_ALARM_ID, currentClockAlarmId)
                val rId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, currentReminderId)
                val habitId = intent.getLongExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
                val isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, currentIsTest)
                val isFromRemote = intent.getBooleanExtra(EXTRA_IS_FROM_REMOTE, false)
                val remoteHabitSyncId = intent.getStringExtra(EXTRA_REMOTE_HABIT_SYNC_ID).orEmpty()

                if (RemoteAlarmSyncPolicy.shouldPublishDecision(isFromRemote, isTest)) {
                    publishLocalDecisionToCloud(
                        status = RemoteAlertStatus.DISMISSED,
                        kind = kind,
                        tId = tId,
                        cId = cId,
                        rId = rId,
                        habitId = habitId,
                        snoozeMinutes = currentSnoozeMinutes,
                        snoozeUsedCount = currentSnoozeUsedCount,
                        isSnoozeAttempt = currentIsSnoozeAttempt
                    )
                } else if (isFromRemote) {
                    showRemoteActionToast(RemoteAlertStatus.DISMISSED)
                }

                cancelPendingSnooze(kind, cId, rId)
                stopPlaybackOnly()
                broadcastCloseAlarmUi()
                when {
                    kind == ClockAlertKind.TIMER && tId > 0L -> {
                        serviceScope.launch {
                            runCatching {
                                val db = AdatyDatabase.getInstance(applicationContext)
                                val timer = db.timerDao().getById(tId)
                                if (timer != null) {
                                    db.timerDao().update(
                                        timer.copy(
                                            isRunning = false,
                                            remainingMs = timer.totalDurationMs,
                                            endAtEpochMs = null
                                        )
                                    )
                                }
                                com.example.alarm.TimerNotificationHelper.cancel(applicationContext, tId)
                            }
                            withContext(Dispatchers.Main) {
                                stopAlarmAndSelf()
                            }
                        }
                    }
                    !isTest && (kind == ClockAlertKind.HABIT_REMINDER || kind == ClockAlertKind.CLOCK_ALARM) -> {
                        serviceScope.launch {
                            runCatching {
                                val db = AdatyDatabase.getInstance(applicationContext)
                                val resolvedHabitId = habitId.takeIf { it > 0L }
                                    ?: remoteHabitSyncId.takeIf { it.isNotBlank() }?.let {
                                        db.syncMetadataDao().getBySyncId(it)?.localKey?.toLongOrNull()
                                    } ?: -1L
                                if (resolvedHabitId > 0L) {
                                    val repo = AdatyRepository(applicationContext, db, SettingsStore(applicationContext))
                                    val todayIso = com.example.util.DateKey.today().toIsoString()
                                    repo.markHabitMissed(
                                        dateIso = todayIso,
                                        habitId = resolvedHabitId,
                                        missed = true,
                                        refreshWidgets = true
                                    )
                                }
                            }
                            withContext(Dispatchers.Main) {
                                stopAlarmAndSelf()
                            }
                        }
                    }
                    else -> {
                        stopAlarmAndSelf()
                    }
                }
                return START_NOT_STICKY
            }
            ACTION_DONE -> {
                val habitId = intent.getLongExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
                val isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, currentIsTest)
                val isFromRemote = intent.getBooleanExtra(EXTRA_IS_FROM_REMOTE, false)
                val remoteHabitSyncId = intent.getStringExtra(EXTRA_REMOTE_HABIT_SYNC_ID).orEmpty()

                if (RemoteAlarmSyncPolicy.shouldPublishDecision(isFromRemote, isTest)) {
                    publishLocalDecisionToCloud(
                        status = RemoteAlertStatus.DONE,
                        kind = currentAlertKind,
                        tId = currentTimerId,
                        cId = currentClockAlarmId,
                        rId = currentReminderId,
                        habitId = habitId,
                        snoozeMinutes = currentSnoozeMinutes,
                        snoozeUsedCount = currentSnoozeUsedCount,
                        isSnoozeAttempt = currentIsSnoozeAttempt
                    )
                } else if (isFromRemote) {
                    showRemoteActionToast(RemoteAlertStatus.DONE)
                }

                cancelPendingSnooze(currentAlertKind, currentClockAlarmId, currentReminderId)
                stopPlaybackOnly()
                broadcastCloseAlarmUi()
                if (!isTest) {
                    serviceScope.launch {
                        runCatching {
                            val db = AdatyDatabase.getInstance(applicationContext)
                            val resolvedHabitId = habitId.takeIf { it > 0L }
                                ?: remoteHabitSyncId.takeIf { it.isNotBlank() }?.let {
                                    db.syncMetadataDao().getBySyncId(it)?.localKey?.toLongOrNull()
                                } ?: -1L
                            if (resolvedHabitId > 0L) {
                                val repo = AdatyRepository(applicationContext, db, SettingsStore(applicationContext))
                                repo.markHabitDoneFromAlarm(resolvedHabitId)
                            }
                        }
                        withContext(Dispatchers.Main) {
                            stopAlarmAndSelf()
                        }
                    }
                } else {
                    stopAlarmAndSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_SNOOZE -> {
                val kind = ClockAlertKind.fromName(
                    intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_KIND) ?: currentAlertKind.name
                )
                val rId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, currentReminderId)
                val cId = intent.getLongExtra(AlarmScheduler.EXTRA_CLOCK_ALARM_ID, currentClockAlarmId)
                val hId = intent.getLongExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
                val hName = intent.getStringExtra(AlarmScheduler.EXTRA_HABIT_NAME) ?: currentHabitName
                val emoji = intent.getStringExtra(AlarmScheduler.EXTRA_EMOJI) ?: currentEmoji
                val sType = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_TYPE) ?: currentSoundType
                val sUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI) ?: currentSoundUri
                val bgUri = intent.getStringExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI) ?: currentBgImageUri
                val vib = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, currentVibrate)
                val grad = intent.getBooleanExtra(AlarmScheduler.EXTRA_GRADUAL_VOLUME, currentGradualVolume)
                val snooze = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, currentSnoozeMinutes)
                val maxCnt = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MAX_COUNT, currentSnoozeMaxCount)
                val usedCnt = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_USED_COUNT, currentSnoozeUsedCount)
                val isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, currentIsTest)
                val isFromRemote = intent.getBooleanExtra(EXTRA_IS_FROM_REMOTE, false)
                val nextUsedCount = if (isFromRemote) {
                    maxOf(usedCnt, AlarmRepeatPolicy.nextUsedCount(currentSnoozeUsedCount))
                } else {
                    AlarmRepeatPolicy.nextUsedCount(usedCnt)
                }

                if (RemoteAlarmSyncPolicy.shouldPublishDecision(isFromRemote, isTest)) {
                    publishLocalDecisionToCloud(
                        status = RemoteAlertStatus.SNOOZED,
                        kind = kind,
                        tId = currentTimerId,
                        cId = cId,
                        rId = rId,
                        habitId = hId,
                        snoozeMinutes = snooze,
                        snoozeUsedCount = nextUsedCount,
                        isSnoozeAttempt = currentIsSnoozeAttempt
                    )
                } else if (isFromRemote) {
                    showRemoteActionToast(RemoteAlertStatus.SNOOZED)
                }

                if (kind == ClockAlertKind.CLOCK_ALARM) {
                    if (maxCnt == 0 || usedCnt < maxCnt || isFromRemote) {
                        AlarmScheduler.scheduleClockAlarmSnooze(
                            context = applicationContext,
                            clockAlarmId = cId,
                            linkedHabitId = hId,
                            label = hName,
                            emoji = emoji,
                            soundType = sType,
                            soundUri = sUri,
                            bgImageUri = bgUri,
                            vibrate = vib,
                            gradualVolume = grad,
                            snoozeMinutes = snooze.coerceIn(1, 180),
                            snoozeMaxCount = maxCnt,
                            snoozeUsedCount = nextUsedCount
                        )
                    }
                } else if (kind == ClockAlertKind.HABIT_REMINDER) {
                    if (maxCnt == 0 || usedCnt < maxCnt || isFromRemote) {
                        AlarmScheduler.scheduleSnooze(
                            context = applicationContext,
                            reminderId = rId,
                            habitId = hId,
                            habitName = hName,
                            soundType = sType,
                            soundUri = sUri,
                            bgImageUri = bgUri,
                            snoozeMinutes = snooze.coerceIn(1, 180),
                            snoozeMaxCount = maxCnt,
                            snoozeUsedCount = nextUsedCount,
                            vibrate = vib
                        )
                    }
                }
                broadcastCloseAlarmUi()
                stopAlarmAndSelf()
                return START_NOT_STICKY
            }
            ACTION_TIMER_PLUS_ONE -> {
                val tId = intent.getLongExtra(AlarmScheduler.EXTRA_TIMER_ID, currentTimerId)
                stopPlaybackOnly()
                sendBroadcast(Intent(ACTION_CLOSE_ALARM_UI).setPackage(packageName))
                if (tId > 0L) {
                    serviceScope.launch {
                        runCatching {
                            val db = AdatyDatabase.getInstance(applicationContext)
                            val timer = db.timerDao().getById(tId)
                            if (timer != null) {
                                val endAt = System.currentTimeMillis() + 60_000L
                                val updated = timer.copy(
                                    totalDurationMs = maxOf(timer.totalDurationMs, 60_000L),
                                    remainingMs = 60_000L,
                                    endAtEpochMs = endAt,
                                    isRunning = true
                                )
                                db.timerDao().update(updated)
                                AlarmScheduler.scheduleTimer(applicationContext, updated)
                            }
                        }
                        withContext(Dispatchers.Main) {
                            stopAlarmAndSelf()
                        }
                    }
                } else {
                    stopAlarmAndSelf()
                }
                return START_NOT_STICKY
            }
            else -> {
                startRinging(intent)
            }
        }
        return START_NOT_STICKY
    }

    private fun startRinging(intent: Intent?) {
        stopPlaybackOnly()

        currentAlertKind = ClockAlertKind.fromName(intent?.getStringExtra(AlarmScheduler.EXTRA_ALERT_KIND))
        currentReminderId = intent?.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L) ?: -1L
        currentClockAlarmId = intent?.getLongExtra(AlarmScheduler.EXTRA_CLOCK_ALARM_ID, -1L) ?: -1L
        currentTimerId = intent?.getLongExtra(AlarmScheduler.EXTRA_TIMER_ID, -1L) ?: -1L
        currentHabitId = intent?.getLongExtra(AlarmScheduler.EXTRA_HABIT_ID, -1L) ?: -1L
        currentHabitName = intent?.getStringExtra(AlarmScheduler.EXTRA_HABIT_NAME).orEmpty()
        currentEmoji = intent?.getStringExtra(AlarmScheduler.EXTRA_EMOJI).orEmpty().ifBlank {
            if (currentAlertKind == ClockAlertKind.TIMER) "⏳" else "⏰"
        }
        currentSoundType = intent?.getStringExtra(AlarmScheduler.EXTRA_SOUND_TYPE) ?: AlarmSoundType.SYSTEM.name
        currentSoundUri = intent?.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
        currentBgImageUri = intent?.getStringExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI)
        currentVibrate = intent?.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true) ?: true
        currentGradualVolume = intent?.getBooleanExtra(AlarmScheduler.EXTRA_GRADUAL_VOLUME, false) ?: false
        currentSnoozeMinutes = intent?.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 10) ?: 10
        currentSnoozeMaxCount = intent?.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MAX_COUNT, 0) ?: 0
        currentSnoozeUsedCount = intent?.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_USED_COUNT, 0) ?: 0
        currentIsTest = intent?.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false) ?: false
        currentIsSnoozeAttempt = intent?.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false) ?: false
        currentFollowUpType = intent?.getStringExtra(AlarmScheduler.EXTRA_FOLLOW_UP_TYPE) ?: "NONE"
        currentFollowUpUri = intent?.getStringExtra(AlarmScheduler.EXTRA_FOLLOW_UP_URI)
        currentFollowUpLabel = intent?.getStringExtra(AlarmScheduler.EXTRA_FOLLOW_UP_LABEL)
        currentRingStartedAtMs = System.currentTimeMillis()

        currentSessionId = sessionCounter.getAndIncrement()
        activeSessionId = currentSessionId

        acquireWakeLock()
        createChannelIfNeeded()

        val notification = buildAlarmNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        } catch (_: Exception) {
            runCatching {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, notification)
            }
        }

        try {
            val activityIntent = buildAlarmActivityIntent()
            startActivity(activityIntent)
        } catch (_: Exception) {
            // Rely on full-screen notification intent if background launch is restricted
        }

        startSound(currentSoundType, currentSoundUri, currentGradualVolume)
        if (currentVibrate) {
            startVibration()
        }

        mainHandler.removeCallbacks(autoStopRunnable)
        mainHandler.postDelayed(autoStopRunnable, AlarmRepeatPolicy.RING_CYCLE_DURATION_MS)

        startRemoteAlertSync()
    }

    private fun handleAutoStopTimeout() {
        stopPlaybackOnly()
        val shouldRepeat = AlarmRepeatPolicy.shouldScheduleNextRepeat(
            alertKind = currentAlertKind,
            snoozeMaxCount = currentSnoozeMaxCount,
            snoozeUsedCount = currentSnoozeUsedCount,
            isTest = currentIsTest
        )
        if (shouldRepeat) {
            val nextUsed = AlarmRepeatPolicy.nextUsedCount(currentSnoozeUsedCount)
            when (currentAlertKind) {
                ClockAlertKind.CLOCK_ALARM -> {
                    if (currentClockAlarmId > 0L) {
                        AlarmScheduler.scheduleClockAlarmSnooze(
                            context = applicationContext,
                            clockAlarmId = currentClockAlarmId,
                            linkedHabitId = currentHabitId,
                            label = currentHabitName,
                            emoji = currentEmoji,
                            soundType = currentSoundType,
                            soundUri = currentSoundUri,
                            bgImageUri = currentBgImageUri,
                            vibrate = currentVibrate,
                            gradualVolume = currentGradualVolume,
                            snoozeMinutes = currentSnoozeMinutes,
                            snoozeMaxCount = currentSnoozeMaxCount,
                            snoozeUsedCount = nextUsed,
                            followUpType = currentFollowUpType,
                            followUpUri = currentFollowUpUri,
                            followUpLabel = currentFollowUpLabel
                        )
                    }
                }
                ClockAlertKind.HABIT_REMINDER -> {
                    if (currentReminderId > 0L) {
                        AlarmScheduler.scheduleSnooze(
                            context = applicationContext,
                            reminderId = currentReminderId,
                            habitId = currentHabitId,
                            habitName = currentHabitName,
                            soundType = currentSoundType,
                            soundUri = currentSoundUri,
                            bgImageUri = currentBgImageUri,
                            snoozeMinutes = currentSnoozeMinutes,
                            snoozeMaxCount = currentSnoozeMaxCount,
                            snoozeUsedCount = nextUsed,
                            vibrate = currentVibrate,
                            followUpType = currentFollowUpType,
                            followUpUri = currentFollowUpUri,
                            followUpLabel = currentFollowUpLabel
                        )
                    }
                }
                ClockAlertKind.TIMER -> Unit
            }
        }
        broadcastCloseAlarmUi()
        stopAlarmAndSelf()
    }

    private fun cancelPendingSnooze(kind: ClockAlertKind, clockAlarmId: Long, reminderId: Long) {
        when (kind) {
            ClockAlertKind.CLOCK_ALARM -> AlarmScheduler.cancelClockAlarmSnooze(applicationContext, clockAlarmId)
            ClockAlertKind.HABIT_REMINDER -> AlarmScheduler.cancelReminderSnooze(applicationContext, reminderId)
            ClockAlertKind.TIMER -> Unit
        }
    }

    private fun broadcastCloseAlarmUi() {
        val endedSession = currentSessionId
        activeSessionId = -1L
        sendBroadcast(
            Intent(ACTION_CLOSE_ALARM_UI)
                .setPackage(packageName)
                .putExtra(AlarmScheduler.EXTRA_RING_SESSION_ID, endedSession)
        )
    }

    private fun startRemoteAlertSync() {
        remoteWatchJob?.cancel()
        remoteWatchJob = null
        activeRemoteAlertId = null
        currentEntitySyncId = ""
        currentHabitSyncId = ""
        if (currentIsTest) return
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (uid.isNullOrBlank()) return
        val ctrl = remoteController ?: return

        val entityId = when (currentAlertKind) {
            ClockAlertKind.TIMER -> currentTimerId
            ClockAlertKind.CLOCK_ALARM -> currentClockAlarmId
            ClockAlertKind.HABIT_REMINDER -> currentReminderId
        }
        val syncType = when (currentAlertKind) {
            ClockAlertKind.TIMER -> SyncEntityType.TIMER
            ClockAlertKind.CLOCK_ALARM -> SyncEntityType.CLOCK_ALARM
            ClockAlertKind.HABIT_REMINDER -> SyncEntityType.REMINDER
        }
        val myDeviceId = SettingsStore.getOrCreateDeviceId(applicationContext)
        val capturedKind = currentAlertKind
        val capturedHabitId = currentHabitId
        val capturedLabel = currentHabitName
        val capturedEmoji = currentEmoji
        val capturedSnoozeMin = currentSnoozeMinutes
        val capturedSnoozeUsed = currentSnoozeUsedCount
        val capturedIsSnooze = currentIsSnoozeAttempt
        val capturedStartedAt = currentRingStartedAtMs

        remoteWatchJob = serviceScope.launch {
            val enabled = runCatching {
                SettingsStore(applicationContext).settingsFlow.first().cloudRemoteAlarmEnabled
            }.getOrDefault(true)
            if (!enabled) return@launch

            val db = AdatyDatabase.getInstance(applicationContext)
            val entitySyncId = if (entityId > 0L) {
                runCatching { db.syncMetadataDao().getByLocal(syncType, entityId.toString())?.syncId }.getOrNull().orEmpty()
            } else ""
            val habitSyncId = if (capturedHabitId > 0L) {
                runCatching { db.syncMetadataDao().getByLocal(SyncEntityType.HABIT, capturedHabitId.toString())?.syncId }.getOrNull().orEmpty()
            } else ""
            val sharedAlertId = ctrl.buildSharedAlertId(
                kind = capturedKind,
                entitySyncId = entitySyncId.ifBlank { null },
                fallbackLabel = capturedLabel
            )
            currentEntitySyncId = entitySyncId
            currentHabitSyncId = habitSyncId
            activeRemoteAlertId = sharedAlertId

            // Activate or join without overwriting a recent decision or duplicating RINGING writes
            val suppressedResult = ctrl.activateOrJoinRingingAlert(
                alertId = sharedAlertId,
                deviceId = myDeviceId,
                alertKind = capturedKind,
                entitySyncId = entitySyncId,
                habitSyncId = habitSyncId,
                label = capturedLabel,
                emoji = capturedEmoji,
                habitIdLocal = capturedHabitId,
                snoozeMinutes = capturedSnoozeMin,
                snoozeUsedCount = capturedSnoozeUsed,
                isSnoozeAttempt = capturedIsSnooze
            ).getOrNull()

            if (suppressedResult != null && suppressedResult.status != RemoteAlertStatus.RINGING) {
                dispatchRemoteDecision(suppressedResult)
                return@launch
            }

            ctrl.observeAlertRemoteCommand(
                alertId = sharedAlertId,
                myDeviceId = myDeviceId,
                localRingStartedAtMs = capturedStartedAt,
                isSnoozeAttempt = capturedIsSnooze,
                currentSnoozeUsedCount = capturedSnoozeUsed
            ).collect { decision ->
                dispatchRemoteDecision(decision)
            }
        }
    }

    private suspend fun dispatchRemoteDecision(decision: com.example.cloud.RemoteAlertDecision) {
        val action = when (decision.status) {
            RemoteAlertStatus.DISMISSED -> ACTION_DISMISS
            RemoteAlertStatus.SNOOZED -> ACTION_SNOOZE
            RemoteAlertStatus.DONE -> ACTION_DONE
            RemoteAlertStatus.RINGING -> return
        }
        withContext(Dispatchers.Main) {
            val cmdIntent = Intent(applicationContext, AlarmRingingService::class.java).apply {
                this.action = action
                putExtra(EXTRA_IS_FROM_REMOTE, true)
                putExtra(EXTRA_REMOTE_HABIT_SYNC_ID, decision.habitSyncId)
                putExtra(AlarmScheduler.EXTRA_ALERT_KIND, currentAlertKind.name)
                putExtra(AlarmScheduler.EXTRA_REMINDER_ID, currentReminderId)
                putExtra(AlarmScheduler.EXTRA_CLOCK_ALARM_ID, currentClockAlarmId)
                putExtra(AlarmScheduler.EXTRA_TIMER_ID, currentTimerId)
                putExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
                putExtra(AlarmScheduler.EXTRA_HABIT_NAME, currentHabitName)
                putExtra(AlarmScheduler.EXTRA_EMOJI, currentEmoji)
                putExtra(AlarmScheduler.EXTRA_SOUND_TYPE, currentSoundType)
                putExtra(AlarmScheduler.EXTRA_SOUND_URI, currentSoundUri)
                putExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI, currentBgImageUri)
                putExtra(AlarmScheduler.EXTRA_VIBRATE, currentVibrate)
                putExtra(AlarmScheduler.EXTRA_GRADUAL_VOLUME, currentGradualVolume)
                putExtra(
                    AlarmScheduler.EXTRA_SNOOZE_MINUTES,
                    if (decision.status == RemoteAlertStatus.SNOOZED) decision.snoozeMinutes else currentSnoozeMinutes
                )
                putExtra(AlarmScheduler.EXTRA_SNOOZE_MAX_COUNT, currentSnoozeMaxCount)
                putExtra(
                    AlarmScheduler.EXTRA_SNOOZE_USED_COUNT,
                    if (decision.status == RemoteAlertStatus.SNOOZED) decision.snoozeUsedCount else currentSnoozeUsedCount
                )
                putExtra(AlarmScheduler.EXTRA_IS_TEST, currentIsTest)
            }
            onStartCommand(cmdIntent, 0, 0)
        }
    }

    private fun publishLocalDecisionToCloud(
        status: RemoteAlertStatus,
        kind: ClockAlertKind,
        tId: Long,
        cId: Long,
        rId: Long,
        habitId: Long,
        snoozeMinutes: Int,
        snoozeUsedCount: Int,
        isSnoozeAttempt: Boolean
    ) {
        val app = applicationContext as? AdatyApplication ?: return
        val myDeviceId = SettingsStore.getOrCreateDeviceId(applicationContext)
        val cachedAlertId = activeRemoteAlertId
        val cachedEntitySync = currentEntitySyncId
        val cachedHabitSync = currentHabitSyncId
        val capturedLabel = currentHabitName
        val capturedEmoji = currentEmoji

        if (!cachedAlertId.isNullOrBlank()) {
            app.cloudSyncEngine.publishAlarmDecision(
                alertId = cachedAlertId,
                myDeviceId = myDeviceId,
                status = status,
                alertKind = kind,
                entitySyncId = cachedEntitySync,
                habitSyncId = cachedHabitSync,
                label = capturedLabel,
                emoji = capturedEmoji,
                habitIdLocal = habitId,
                snoozeMinutes = snoozeMinutes,
                snoozeUsedCount = snoozeUsedCount,
                isSnoozeAttempt = isSnoozeAttempt
            )
            return
        }

        // Fallback if user tapped Dismiss/Snooze/Done before startRemoteAlertSync finished lookup
        val entityId = when (kind) {
            ClockAlertKind.TIMER -> tId
            ClockAlertKind.CLOCK_ALARM -> cId
            ClockAlertKind.HABIT_REMINDER -> rId
        }
        val syncType = when (kind) {
            ClockAlertKind.TIMER -> SyncEntityType.TIMER
            ClockAlertKind.CLOCK_ALARM -> SyncEntityType.CLOCK_ALARM
            ClockAlertKind.HABIT_REMINDER -> SyncEntityType.REMINDER
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val db = AdatyDatabase.getInstance(applicationContext)
            val entitySyncId = if (entityId > 0L) {
                runCatching { db.syncMetadataDao().getByLocal(syncType, entityId.toString())?.syncId }.getOrNull().orEmpty()
            } else ""
            val habitSyncId = if (habitId > 0L) {
                runCatching { db.syncMetadataDao().getByLocal(SyncEntityType.HABIT, habitId.toString())?.syncId }.getOrNull().orEmpty()
            } else ""
            val alertId = app.cloudSyncEngine.remoteAlarmController.buildSharedAlertId(
                kind = kind,
                entitySyncId = entitySyncId.ifBlank { null },
                fallbackLabel = capturedLabel
            )
            app.cloudSyncEngine.publishAlarmDecision(
                alertId = alertId,
                myDeviceId = myDeviceId,
                status = status,
                alertKind = kind,
                entitySyncId = entitySyncId,
                habitSyncId = habitSyncId,
                label = capturedLabel,
                emoji = capturedEmoji,
                habitIdLocal = habitId,
                snoozeMinutes = snoozeMinutes,
                snoozeUsedCount = snoozeUsedCount,
                isSnoozeAttempt = isSnoozeAttempt
            )
        }
    }

    private fun showRemoteActionToast(status: RemoteAlertStatus) {
        serviceScope.launch {
            val lang = withTimeoutOrNull(400L) {
                runCatching { SettingsStore(applicationContext).settingsFlow.first().language }.getOrNull()
            } ?: AppLanguage.AR
            val strings = stringsFor(lang)
            val msg = when (status) {
                RemoteAlertStatus.DISMISSED -> strings.remoteAlarmStoppedFromOther
                RemoteAlertStatus.SNOOZED -> strings.remoteAlarmSnoozedFromOther
                RemoteAlertStatus.DONE -> strings.remoteAlarmDoneFromOther
                RemoteAlertStatus.RINGING -> return@launch
            }
            withContext(Dispatchers.Main) {
                runCatching {
                    Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun clearRemoteAlertIfNeeded() {
        // Cancel listener only — NEVER delete the shared occurrence doc so late-waking devices
        // honor the 10-minute suppression window and next-day rings re-arm with 0 deletes.
        remoteWatchJob?.cancel()
        remoteWatchJob = null
        activeRemoteAlertId = null
    }

    private fun buildAlarmActivityIntent(): Intent =
        Intent(this, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AlarmScheduler.EXTRA_ALERT_KIND, currentAlertKind.name)
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, currentReminderId)
            putExtra(AlarmScheduler.EXTRA_CLOCK_ALARM_ID, currentClockAlarmId)
            putExtra(AlarmScheduler.EXTRA_TIMER_ID, currentTimerId)
            putExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
            putExtra(AlarmScheduler.EXTRA_HABIT_NAME, currentHabitName)
            putExtra(AlarmScheduler.EXTRA_EMOJI, currentEmoji)
            putExtra(AlarmScheduler.EXTRA_SOUND_TYPE, currentSoundType)
            putExtra(AlarmScheduler.EXTRA_SOUND_URI, currentSoundUri)
            putExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI, currentBgImageUri)
            putExtra(AlarmScheduler.EXTRA_VIBRATE, currentVibrate)
            putExtra(AlarmScheduler.EXTRA_GRADUAL_VOLUME, currentGradualVolume)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, currentSnoozeMinutes)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MAX_COUNT, currentSnoozeMaxCount)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_USED_COUNT, currentSnoozeUsedCount)
            putExtra(AlarmScheduler.EXTRA_IS_TEST, currentIsTest)
            putExtra(AlarmScheduler.EXTRA_RING_SESSION_ID, currentSessionId)
            putExtra(AlarmScheduler.EXTRA_FOLLOW_UP_TYPE, currentFollowUpType)
            putExtra(AlarmScheduler.EXTRA_FOLLOW_UP_URI, currentFollowUpUri)
            putExtra(AlarmScheduler.EXTRA_FOLLOW_UP_LABEL, currentFollowUpLabel)
        }

    private fun buildAlarmNotification(): Notification {
        // Avoid blocking the main thread on DataStore before launching AlarmActivity!
        val strings = stringsFor(AppLanguage.AR)
        val title = when (currentAlertKind) {
            ClockAlertKind.TIMER -> currentHabitName.ifBlank { strings.clockTimerFinishedTitle }
            ClockAlertKind.CLOCK_ALARM -> currentHabitName.ifBlank { strings.clockTabAlarms }
            ClockAlertKind.HABIT_REMINDER -> currentHabitName.ifBlank { strings.alarmTitleFallback }
        }
        val subtitle = when (currentAlertKind) {
            ClockAlertKind.TIMER -> strings.clockTabTimer
            else -> strings.alarmRingingSubtitle
        }

        val fullScreenPi = PendingIntent.getActivity(
            this,
            101,
            buildAlarmActivityIntent(),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissPi = PendingIntent.getService(
            this,
            104,
            Intent(this, AlarmRingingService::class.java).apply {
                action = ACTION_DISMISS
                putExtra(AlarmScheduler.EXTRA_ALERT_KIND, currentAlertKind.name)
                putExtra(AlarmScheduler.EXTRA_TIMER_ID, currentTimerId)
                putExtra(AlarmScheduler.EXTRA_CLOCK_ALARM_ID, currentClockAlarmId)
                putExtra(AlarmScheduler.EXTRA_REMINDER_ID, currentReminderId)
                putExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
                putExtra(AlarmScheduler.EXTRA_IS_TEST, currentIsTest)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_adaty)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)

        // Provide a quick action fallback in notification shade when a follow-up media/link is attached
        val followUpSpec = com.example.data.FollowUpSpec(
            type = com.example.data.FollowUpType.fromName(currentFollowUpType),
            uri = currentFollowUpUri,
            label = currentFollowUpLabel
        )
        val followUpLaunchIntent = com.example.data.FollowUpHelper.buildLaunchIntent(followUpSpec)
        if (followUpLaunchIntent != null) {
            val followUpPi = PendingIntent.getActivity(
                this,
                108,
                followUpLaunchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "فتح المرفق", followUpPi)
        }

        when (currentAlertKind) {
            ClockAlertKind.TIMER -> {
                val plusOnePi = PendingIntent.getService(
                    this,
                    105,
                    Intent(this, AlarmRingingService::class.java).apply {
                        action = ACTION_TIMER_PLUS_ONE
                        putExtra(AlarmScheduler.EXTRA_TIMER_ID, currentTimerId)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, strings.clockTimerPlusOneMin, plusOnePi)
                builder.addAction(0, strings.alarmActionDismiss, dismissPi)
            }

            ClockAlertKind.CLOCK_ALARM -> {
                if (currentHabitId > 0L) {
                    val donePi = PendingIntent.getService(
                        this,
                        102,
                        Intent(this, AlarmRingingService::class.java).apply {
                            action = ACTION_DONE
                            putExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
                            putExtra(AlarmScheduler.EXTRA_IS_TEST, false)
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    builder.addAction(0, strings.alarmActionDone, donePi)
                }
                val canSnooze = currentSnoozeMaxCount == 0 || currentSnoozeUsedCount < currentSnoozeMaxCount
                if (canSnooze) {
                    val snoozePi = buildSnoozePendingIntent()
                    builder.addAction(
                        0,
                        "${strings.alarmActionSnooze} (${currentSnoozeMinutes}${strings.minutesShort})",
                        snoozePi
                    )
                }
                builder.addAction(0, strings.alarmActionDismiss, dismissPi)
            }

            ClockAlertKind.HABIT_REMINDER -> {
                val donePi = PendingIntent.getService(
                    this,
                    102,
                    Intent(this, AlarmRingingService::class.java).apply {
                        action = ACTION_DONE
                        putExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
                        putExtra(AlarmScheduler.EXTRA_IS_TEST, currentIsTest)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val snoozePi = buildSnoozePendingIntent()
                builder.addAction(0, strings.alarmActionDone, donePi)
                builder.addAction(
                    0,
                    "${strings.alarmActionSnooze} (${currentSnoozeMinutes}${strings.minutesShort})",
                    snoozePi
                )
                builder.addAction(0, strings.alarmActionDismiss, dismissPi)
            }
        }

        return builder.build()
    }

    private fun buildSnoozePendingIntent(): PendingIntent = PendingIntent.getService(
        this,
        103,
        Intent(this, AlarmRingingService::class.java).apply {
            action = ACTION_SNOOZE
            putExtra(AlarmScheduler.EXTRA_ALERT_KIND, currentAlertKind.name)
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, currentReminderId)
            putExtra(AlarmScheduler.EXTRA_CLOCK_ALARM_ID, currentClockAlarmId)
            putExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
            putExtra(AlarmScheduler.EXTRA_HABIT_NAME, currentHabitName)
            putExtra(AlarmScheduler.EXTRA_EMOJI, currentEmoji)
            putExtra(AlarmScheduler.EXTRA_SOUND_TYPE, currentSoundType)
            putExtra(AlarmScheduler.EXTRA_SOUND_URI, currentSoundUri)
            putExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI, currentBgImageUri)
            putExtra(AlarmScheduler.EXTRA_VIBRATE, currentVibrate)
            putExtra(AlarmScheduler.EXTRA_GRADUAL_VOLUME, currentGradualVolume)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, currentSnoozeMinutes)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MAX_COUNT, currentSnoozeMaxCount)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_USED_COUNT, currentSnoozeUsedCount)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun startSound(soundType: String, soundUriStr: String?, gradualVolume: Boolean) {
        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val type = runCatching { AlarmSoundType.valueOf(soundType) }.getOrDefault(AlarmSoundType.SYSTEM)
        val primaryUri: Uri? = when (type) {
            AlarmSoundType.SYSTEM -> {
                if (!soundUriStr.isNullOrBlank()) Uri.parse(soundUriStr)
                else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            }
            AlarmSoundType.FILE, AlarmSoundType.RECORDING -> {
                if (!soundUriStr.isNullOrBlank()) {
                    val f = File(soundUriStr)
                    if (f.exists()) Uri.fromFile(f) else Uri.parse(soundUriStr)
                } else null
            }
        }

        val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        fun tryPlay(uri: Uri?, allowFallbackOnError: Boolean): Boolean {
            if (uri == null) return false
            return try {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(alarmAttrs)
                    setDataSource(applicationContext, uri)
                    isLooping = true
                    setOnErrorListener { failedPlayer, _, _ ->
                        runCatching { failedPlayer.release() }
                        if (mediaPlayer === failedPlayer) {
                            mediaPlayer = null
                        }
                        if (allowFallbackOnError) {
                            mainHandler.post { tryPlay(fallbackUri, allowFallbackOnError = false) }
                        }
                        true
                    }
                    prepare()
                    if (gradualVolume) {
                        setVolume(0.15f, 0.15f)
                    }
                    start()
                }
                mediaPlayer = mp
                if (gradualVolume) {
                    volumeRampStep = 0
                    mainHandler.removeCallbacks(volumeRampRunnable)
                    mainHandler.postDelayed(volumeRampRunnable, 1000L)
                }
                true
            } catch (_: Exception) {
                false
            }
        }

        if (!tryPlay(primaryUri, allowFallbackOnError = true)) {
            tryPlay(fallbackUri, allowFallbackOnError = false)
        }
    }

    private fun startVibration() {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator = vib
        val pattern = longArrayOf(0, 500, 400, 500, 800)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(pattern, 0)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ALARM)
                        .build()
                    vib.vibrate(effect, attrs)
                } else {
                    val audioAttrs = AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .build()
                    @Suppress("DEPRECATION")
                    vib.vibrate(effect, audioAttrs)
                }
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(pattern, 0)
            }
        } catch (_: Exception) {
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Adaty::AlarmRingingWakeLock"
        ).apply {
            acquire(AlarmRepeatPolicy.WAKE_LOCK_TIMEOUT_MS)
        }
        // Explicitly turn on the display immediately so full-screen alarm UI appears without waiting on One UI/Android 14 delay
        @Suppress("DEPRECATION")
        runCatching {
            if (!pm.isInteractive) {
                screenWakeLock = pm.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
                    "Adaty::AlarmScreenWakeLock"
                ).apply {
                    acquire(20_000L)
                }
            }
        }
    }

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Adaty Alarms",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Habit, clock alarm, and timer notifications"
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setBypassDnd(true)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun stopPlaybackOnly() {
        mainHandler.removeCallbacks(autoStopRunnable)
        mainHandler.removeCallbacks(volumeRampRunnable)
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        runCatching { vibrator?.cancel() }
        vibrator = null
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
        runCatching {
            if (screenWakeLock?.isHeld == true) screenWakeLock?.release()
        }
        screenWakeLock = null
    }

    private fun stopAlarmAndSelf() {
        clearRemoteAlertIfNeeded()
        if (activeSessionId == currentSessionId) {
            activeSessionId = -1L
        }
        stopPlaybackOnly()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        clearRemoteAlertIfNeeded()
        if (activeSessionId == currentSessionId) {
            activeSessionId = -1L
        }
        stopPlaybackOnly()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "adaty_alarm_channel_v1"
        const val NOTIFICATION_ID = 7001
        const val ACTION_START_RINGING = "com.example.alarm.START_RINGING"
        const val ACTION_DONE = "com.example.alarm.DONE"
        const val ACTION_SNOOZE = "com.example.alarm.SNOOZE"
        const val ACTION_DISMISS = "com.example.alarm.DISMISS"
        const val ACTION_TIMER_PLUS_ONE = "com.example.alarm.TIMER_PLUS_ONE"
        const val ACTION_CLOSE_ALARM_UI = "com.example.alarm.CLOSE_UI"
        const val EXTRA_IS_FROM_REMOTE = "com.example.alarm.IS_FROM_REMOTE"
        const val EXTRA_REMOTE_HABIT_SYNC_ID = "com.example.alarm.REMOTE_HABIT_SYNC_ID"

        private val sessionCounter = AtomicLong(1L)

        @Volatile
        var activeSessionId: Long = -1L
    }
}
