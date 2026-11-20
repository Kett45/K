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
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.R
import com.example.data.AdatyDatabase
import com.example.data.AdatyRepository
import com.example.data.AlarmSoundType
import com.example.data.SettingsStore
import com.example.localization.stringsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

class AlarmRingingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val autoStopHandler = Handler(Looper.getMainLooper())
    private val autoStopRunnable = Runnable { stopAlarmAndSelf() }

    private var currentReminderId: Long = -1L
    private var currentHabitId: Long = -1L
    private var currentHabitName: String = ""
    private var currentSoundType: String = AlarmSoundType.SYSTEM.name
    private var currentSoundUri: String? = null
    private var currentBgImageUri: String? = null
    private var currentSnoozeMinutes: Int = 10
    private var currentIsTest: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISMISS -> {
                stopAlarmAndSelf()
                return START_NOT_STICKY
            }
            ACTION_DONE -> {
                val habitId = intent.getLongExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
                val isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, currentIsTest)
                stopPlaybackOnly()
                sendBroadcast(Intent(ACTION_CLOSE_ALARM_UI).setPackage(packageName))
                if (!isTest && habitId > 0L) {
                    serviceScope.launch {
                        runCatching {
                            val db = AdatyDatabase.getInstance(applicationContext)
                            val repo = AdatyRepository(applicationContext, db, SettingsStore(applicationContext))
                            repo.markHabitDoneFromAlarm(habitId)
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
                val rId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, currentReminderId)
                val hId = intent.getLongExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
                val hName = intent.getStringExtra(AlarmScheduler.EXTRA_HABIT_NAME) ?: currentHabitName
                val sType = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_TYPE) ?: currentSoundType
                val sUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI) ?: currentSoundUri
                val bgUri = intent.getStringExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI) ?: currentBgImageUri
                val snooze = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, currentSnoozeMinutes)
                AlarmScheduler.scheduleSnooze(
                    context = applicationContext,
                    reminderId = rId,
                    habitId = hId,
                    habitName = hName,
                    soundType = sType,
                    soundUri = sUri,
                    bgImageUri = bgUri,
                    snoozeMinutes = snooze
                )
                sendBroadcast(Intent(ACTION_CLOSE_ALARM_UI).setPackage(packageName))
                stopAlarmAndSelf()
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

        currentReminderId = intent?.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L) ?: -1L
        currentHabitId = intent?.getLongExtra(AlarmScheduler.EXTRA_HABIT_ID, -1L) ?: -1L
        currentHabitName = intent?.getStringExtra(AlarmScheduler.EXTRA_HABIT_NAME).orEmpty()
        currentSoundType = intent?.getStringExtra(AlarmScheduler.EXTRA_SOUND_TYPE) ?: AlarmSoundType.SYSTEM.name
        currentSoundUri = intent?.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
        currentBgImageUri = intent?.getStringExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI)
        currentSnoozeMinutes = intent?.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 10) ?: 10
        currentIsTest = intent?.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false) ?: false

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
            // Fallback: post notification directly if foreground promotion is restricted
            runCatching {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, notification)
            }
        }

        // Launch full-screen AlarmActivity immediately as well (works smoothly alongside fullScreenIntent)
        try {
            val activityIntent = buildAlarmActivityIntent()
            startActivity(activityIntent)
        } catch (_: Exception) {
            // Rely on full-screen notification intent if background launch is restricted
        }

        startSound(currentSoundType, currentSoundUri)
        startVibration()

        // Safety auto-silence after 5 minutes to protect battery
        autoStopHandler.removeCallbacks(autoStopRunnable)
        autoStopHandler.postDelayed(autoStopRunnable, 5 * 60_000L)
    }

    private fun buildAlarmActivityIntent(): Intent =
        Intent(this, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, currentReminderId)
            putExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
            putExtra(AlarmScheduler.EXTRA_HABIT_NAME, currentHabitName)
            putExtra(AlarmScheduler.EXTRA_SOUND_TYPE, currentSoundType)
            putExtra(AlarmScheduler.EXTRA_SOUND_URI, currentSoundUri)
            putExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI, currentBgImageUri)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, currentSnoozeMinutes)
            putExtra(AlarmScheduler.EXTRA_IS_TEST, currentIsTest)
        }

    private fun buildAlarmNotification(): Notification {
        val strings = runBlocking(Dispatchers.IO) {
            val lang = withTimeoutOrNull(600L) {
                runCatching { SettingsStore(applicationContext).settingsFlow.first().language }.getOrNull()
            } ?: com.example.data.AppLanguage.AR
            stringsFor(lang)
        }
        val title = currentHabitName.ifBlank { strings.alarmTitleFallback }

        val fullScreenPi = PendingIntent.getActivity(
            this,
            101,
            buildAlarmActivityIntent(),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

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

        val snoozePi = PendingIntent.getService(
            this,
            103,
            Intent(this, AlarmRingingService::class.java).apply {
                action = ACTION_SNOOZE
                putExtra(AlarmScheduler.EXTRA_REMINDER_ID, currentReminderId)
                putExtra(AlarmScheduler.EXTRA_HABIT_ID, currentHabitId)
                putExtra(AlarmScheduler.EXTRA_HABIT_NAME, currentHabitName)
                putExtra(AlarmScheduler.EXTRA_SOUND_TYPE, currentSoundType)
                putExtra(AlarmScheduler.EXTRA_SOUND_URI, currentSoundUri)
                putExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI, currentBgImageUri)
                putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, currentSnoozeMinutes)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissPi = PendingIntent.getService(
            this,
            104,
            Intent(this, AlarmRingingService::class.java).apply { action = ACTION_DISMISS },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_adaty)
            .setContentTitle(title)
            .setContentText(strings.alarmRingingSubtitle)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)
            .addAction(0, strings.alarmActionDone, donePi)
            .addAction(0, "${strings.alarmActionSnooze} (${currentSnoozeMinutes}${strings.minutesShort})", snoozePi)
            .addAction(0, strings.alarmActionDismiss, dismissPi)
            .build()
    }

    private fun startSound(soundType: String, soundUriStr: String?) {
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

        fun tryPlay(uri: Uri?): Boolean {
            if (uri == null) return false
            return try {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(alarmAttrs)
                    setDataSource(applicationContext, uri)
                    isLooping = true
                    prepare()
                    start()
                }
                mediaPlayer = mp
                true
            } catch (_: Exception) {
                false
            }
        }

        if (!tryPlay(primaryUri)) {
            tryPlay(fallbackUri)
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
                vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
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
            acquire(60_000L)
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
                    description = "Habit alarm notifications"
                    setSound(null, null) // Sound handled directly by MediaPlayer on USAGE_ALARM
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setBypassDnd(true)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun stopPlaybackOnly() {
        autoStopHandler.removeCallbacks(autoStopRunnable)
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
    }

    private fun stopAlarmAndSelf() {
        stopPlaybackOnly()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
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
        const val ACTION_CLOSE_ALARM_UI = "com.example.alarm.CLOSE_UI"
    }
}
