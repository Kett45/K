package com.example.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AdatyDatabase
import com.example.data.AppLanguage
import com.example.data.SettingsStore
import com.example.data.VoiceNoteEntity
import com.example.localization.stringsFor
import com.example.util.DateKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class VoiceRecordingState(
    val isRecording: Boolean = false,
    val isLocked: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitudes: List<Float> = emptyList(),
    val targetDateIso: String = DateKey.today().toIsoString()
)

class VoiceRecordingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startedAtMs: Long = 0L
    private var isRecorderStarted: Boolean = false
    private var targetDateIso: String = DateKey.today().toIsoString()
    private var tickerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val dateIso = intent.getStringExtra(EXTRA_DATE_ISO) ?: DateKey.today().toIsoString()
                val startLocked = intent.getBooleanExtra(EXTRA_START_LOCKED, false)
                startRecordingInternal(dateIso, startLocked)
            }
            ACTION_LOCK -> {
                if (_state.value.isRecording) {
                    _state.value = _state.value.copy(isLocked = true)
                }
            }
            ACTION_STOP_AND_SAVE -> {
                stopRecordingAndSave()
            }
            ACTION_CANCEL -> {
                cancelAndDiscard()
            }
        }
        return START_NOT_STICKY
    }

    private fun startRecordingInternal(dateIso: String, startLocked: Boolean = false) {
        if (_state.value.isRecording) return
        targetDateIso = dateIso
        createChannelIfNeeded()

        val notification = buildRecordingNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        } catch (_: Exception) {
            stopSelf()
            return
        }

        try {
            val dir = File(filesDir, "voice_notes").apply { if (!exists()) mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(dir, "voice_${dateIso}_$timestamp.m4a")
            currentFile = file

            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            startedAtMs = System.currentTimeMillis()
            isRecorderStarted = true
            _state.value = VoiceRecordingState(
                isRecording = true,
                isLocked = startLocked,
                elapsedMs = 0L,
                amplitudes = listOf(0.15f),
                targetDateIso = dateIso
            )

            tickerJob?.cancel()
            tickerJob = serviceScope.launch {
                while (isActive && _state.value.isRecording) {
                    delay(120L)
                    val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    val normalized = (amp / 22000f).coerceIn(0.08f, 1f)
                    val prev = _state.value
                    if (!prev.isRecording) break
                    val nextAmps = (prev.amplitudes + normalized).takeLast(28)
                    _state.value = prev.copy(
                        elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L),
                        amplitudes = nextAmps
                    )
                }
            }
        } catch (_: Exception) {
            cleanupRecorder(deleteFile = true)
            stopForegroundAndSelf()
        }
    }

    private fun stopRecordingAndSave() {
        tickerJob?.cancel()
        val file = currentFile
        val rec = recorder
        val wasStarted = isRecorderStarted
        val duration = if (startedAtMs > 0L) {
            (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val dateIso = targetDateIso

        recorder = null
        currentFile = null
        startedAtMs = 0L
        isRecorderStarted = false
        _state.value = VoiceRecordingState(isRecording = false)

        if (!wasStarted || rec == null) {
            runCatching { file?.delete() }
            stopForegroundAndSelf()
            return
        }

        // Calling MediaRecorder.stop() too soon after start() triggers native error -1007.
        if (duration < MIN_VALID_RECORD_MS) {
            runCatching { rec.reset() }
            runCatching { rec.release() }
            runCatching { file?.delete() }
            stopForegroundAndSelf()
            return
        }

        val stoppedCleanly = try {
            rec.stop()
            true
        } catch (_: Exception) {
            runCatching { rec.reset() }
            false
        } finally {
            runCatching { rec.release() }
        }

        if (stoppedCleanly && file != null && file.exists() && file.length() > 500L) {
            serviceScope.launch {
                runCatching {
                    val lang = withTimeoutOrNull(600L) {
                        runCatching { SettingsStore(applicationContext).settingsFlow.first().language }.getOrNull()
                    } ?: AppLanguage.AR
                    val strings = stringsFor(lang)
                    val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date())
                    val defaultTitle = "${strings.voiceDefaultTitlePrefix} $timeStr"
                    val db = AdatyDatabase.getInstance(applicationContext)
                    db.voiceNoteDao().insert(
                        VoiceNoteEntity(
                            date = dateIso,
                            title = defaultTitle,
                            filePath = file.absolutePath,
                            durationMs = duration,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                    runCatching {
                        com.example.util.DeviceMediaExporter.exportAudioToDevice(
                            context = applicationContext,
                            sourceFile = file
                        )
                    }
                }
                withContext(Dispatchers.Main) {
                    stopForegroundAndSelf()
                }
            }
        } else {
            runCatching { file?.delete() }
            stopForegroundAndSelf()
        }
    }

    private fun cancelAndDiscard() {
        tickerJob?.cancel()
        cleanupRecorder(deleteFile = true)
        _state.value = VoiceRecordingState(isRecording = false)
        stopForegroundAndSelf()
    }

    private fun cleanupRecorder(deleteFile: Boolean) {
        val rec = recorder
        recorder = null
        isRecorderStarted = false
        startedAtMs = 0L
        if (rec != null) {
            // Reset/release directly without calling stop() to avoid native MediaRecorder error -1007
            runCatching { rec.reset() }
            runCatching { rec.release() }
        }
        if (deleteFile) {
            runCatching { currentFile?.delete() }
        }
        currentFile = null
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildRecordingNotification(): Notification {
        val strings = runBlocking(Dispatchers.IO) {
            val lang = withTimeoutOrNull(600L) {
                runCatching { SettingsStore(applicationContext).settingsFlow.first().language }.getOrNull()
            } ?: AppLanguage.AR
            stringsFor(lang)
        }

        val openAppPi = PendingIntent.getActivity(
            this,
            201,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPi = PendingIntent.getService(
            this,
            202,
            Intent(this, VoiceRecordingService::class.java).apply { action = ACTION_STOP_AND_SAVE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelPi = PendingIntent.getService(
            this,
            203,
            Intent(this, VoiceRecordingService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_adaty)
            .setContentTitle(strings.voiceNotificationTitle)
            .setContentText(strings.voiceNotificationBody)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppPi)
            .addAction(0, strings.voiceStopAndSave, stopPi)
            .addAction(0, strings.voiceCancelRecording, cancelPi)
            .build()
    }

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Voice Notes Recording",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Shown only while recording a daily voice note"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        if (_state.value.isRecording) {
            cleanupRecorder(deleteFile = false)
            _state.value = VoiceRecordingState(isRecording = false)
        }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "adaty_voice_recording_channel"
        private const val NOTIFICATION_ID = 7002
        private const val MIN_VALID_RECORD_MS = 450L
        const val ACTION_START = "com.example.voice.START"
        const val ACTION_LOCK = "com.example.voice.LOCK"
        const val ACTION_STOP_AND_SAVE = "com.example.voice.STOP_SAVE"
        const val ACTION_CANCEL = "com.example.voice.CANCEL"
        const val EXTRA_DATE_ISO = "extra_date_iso"
        const val EXTRA_START_LOCKED = "extra_start_locked"

        private val _state = MutableStateFlow(VoiceRecordingState())
        val state: StateFlow<VoiceRecordingState> = _state.asStateFlow()

        fun start(context: Context, dateIso: String, startLocked: Boolean = false) {
            val intent = Intent(context, VoiceRecordingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DATE_ISO, dateIso)
                putExtra(EXTRA_START_LOCKED, startLocked)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun lock(context: Context) {
            if (_state.value.isRecording && !_state.value.isLocked) {
                _state.value = _state.value.copy(isLocked = true)
            }
            runCatching {
                context.startService(Intent(context, VoiceRecordingService::class.java).apply {
                    action = ACTION_LOCK
                })
            }
        }

        fun stopAndSave(context: Context) {
            runCatching {
                context.startService(Intent(context, VoiceRecordingService::class.java).apply {
                    action = ACTION_STOP_AND_SAVE
                })
            }
        }

        fun cancel(context: Context) {
            runCatching {
                context.startService(Intent(context, VoiceRecordingService::class.java).apply {
                    action = ACTION_CANCEL
                })
            }
        }
    }
}
