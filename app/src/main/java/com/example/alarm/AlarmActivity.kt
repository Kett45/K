package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppLanguage
import com.example.data.AppSettings
import com.example.data.ClockAlertKind
import com.example.data.FollowUpHelper
import com.example.data.FollowUpLaunchResult
import com.example.data.FollowUpSpec
import com.example.data.FollowUpType
import com.example.data.SettingsStore
import com.example.localization.LocalAppStrings
import com.example.localization.stringsFor
import com.example.ui.theme.AdatyTheme
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NavyPrimaryLight
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmActivity : ComponentActivity() {

    private data class AlarmPayload(
        val alertKind: ClockAlertKind = ClockAlertKind.HABIT_REMINDER,
        val reminderId: Long = -1L,
        val clockAlarmId: Long = -1L,
        val timerId: Long = -1L,
        val habitId: Long = -1L,
        val habitName: String = "",
        val emoji: String = "⏰",
        val soundType: String = "SYSTEM",
        val soundUri: String? = null,
        val bgImageUri: String? = null,
        val vibrate: Boolean = true,
        val gradualVolume: Boolean = false,
        val snoozeMinutes: Int = 10,
        val snoozeMaxCount: Int = 0,
        val snoozeUsedCount: Int = 0,
        val isTest: Boolean = false,
        val ringSessionId: Long = -1L,
        val followUpType: String = FollowUpType.NONE.name,
        val followUpUri: String? = null,
        val followUpLabel: String? = null
    ) {
        fun followUpSpec(): FollowUpSpec = FollowUpSpec(
            type = FollowUpType.fromName(followUpType),
            uri = followUpUri,
            label = followUpLabel
        )
    }

    private var payloadState by mutableStateOf(AlarmPayload())

    private fun extractPayload(src: Intent?): AlarmPayload = AlarmPayload(
        alertKind = ClockAlertKind.fromName(src?.getStringExtra(AlarmScheduler.EXTRA_ALERT_KIND)),
        reminderId = src?.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L) ?: -1L,
        clockAlarmId = src?.getLongExtra(AlarmScheduler.EXTRA_CLOCK_ALARM_ID, -1L) ?: -1L,
        timerId = src?.getLongExtra(AlarmScheduler.EXTRA_TIMER_ID, -1L) ?: -1L,
        habitId = src?.getLongExtra(AlarmScheduler.EXTRA_HABIT_ID, -1L) ?: -1L,
        habitName = src?.getStringExtra(AlarmScheduler.EXTRA_HABIT_NAME).orEmpty(),
        emoji = src?.getStringExtra(AlarmScheduler.EXTRA_EMOJI).orEmpty(),
        soundType = src?.getStringExtra(AlarmScheduler.EXTRA_SOUND_TYPE) ?: "SYSTEM",
        soundUri = src?.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI),
        bgImageUri = src?.getStringExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI),
        vibrate = src?.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true) ?: true,
        gradualVolume = src?.getBooleanExtra(AlarmScheduler.EXTRA_GRADUAL_VOLUME, false) ?: false,
        snoozeMinutes = src?.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 10) ?: 10,
        snoozeMaxCount = src?.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MAX_COUNT, 0) ?: 0,
        snoozeUsedCount = src?.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_USED_COUNT, 0) ?: 0,
        isTest = src?.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false) ?: false,
        ringSessionId = src?.getLongExtra(AlarmScheduler.EXTRA_RING_SESSION_ID, -1L) ?: -1L,
        followUpType = src?.getStringExtra(AlarmScheduler.EXTRA_FOLLOW_UP_TYPE) ?: FollowUpType.NONE.name,
        followUpUri = src?.getStringExtra(AlarmScheduler.EXTRA_FOLLOW_UP_URI),
        followUpLabel = src?.getStringExtra(AlarmScheduler.EXTRA_FOLLOW_UP_LABEL)
    )

    private fun closeAndClearScreen() {
        runCatching { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        finish()
    }

    private val closeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val endedSession = intent?.getLongExtra(AlarmScheduler.EXTRA_RING_SESSION_ID, -1L) ?: -1L
            if (endedSession <= 0L || payloadState.ringSessionId <= 0L || endedSession == payloadState.ringSessionId) {
                closeAndClearScreen()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        payloadState = extractPayload(intent)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onResume() {
        super.onResume()
        val sessionId = payloadState.ringSessionId
        if (sessionId > 0L && AlarmRingingService.activeSessionId != sessionId) {
            closeAndClearScreen()
        }
    }

    private fun dismissAlarmAndClose() {
        val payload = payloadState
        runCatching {
            startService(Intent(this, AlarmRingingService::class.java).apply {
                action = AlarmRingingService.ACTION_DISMISS
                putExtra(AlarmScheduler.EXTRA_ALERT_KIND, payload.alertKind.name)
                putExtra(AlarmScheduler.EXTRA_TIMER_ID, payload.timerId)
                putExtra(AlarmScheduler.EXTRA_CLOCK_ALARM_ID, payload.clockAlarmId)
                putExtra(AlarmScheduler.EXTRA_REMINDER_ID, payload.reminderId)
                putExtra(AlarmScheduler.EXTRA_HABIT_ID, payload.habitId)
                putExtra(AlarmScheduler.EXTRA_IS_TEST, payload.isTest)
            })
        }
        // Launch follow-up URL/video/audio immediately from foreground AlarmActivity right on Dismiss
        val followUp = payload.followUpSpec()
        if (followUp.isActive) {
            val result = FollowUpHelper.launch(this, followUp)
            if (result is FollowUpLaunchResult.Failed) {
                android.widget.Toast.makeText(
                    applicationContext,
                    result.messageAr,
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
        closeAndClearScreen()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        ContextCompat.registerReceiver(
            this,
            closeReceiver,
            IntentFilter(AlarmRingingService.ACTION_CLOSE_ALARM_UI),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        payloadState = extractPayload(intent)
        val settingsStore = SettingsStore(applicationContext)

        setContent {
            val settings by settingsStore.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
            val strings = stringsFor(settings.language)
            val direction = if (settings.language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
            val payload = payloadState

            BackHandler(enabled = true) {
                dismissAlarmAndClose()
            }

            CompositionLocalProvider(
                LocalAppStrings provides strings,
                LocalLayoutDirection provides direction
            ) {
                AdatyTheme(themeMode = settings.themeMode) {
                    val title = when (payload.alertKind) {
                        ClockAlertKind.TIMER -> payload.habitName.ifBlank { strings.clockTimerFinishedTitle }
                        ClockAlertKind.CLOCK_ALARM -> payload.habitName.ifBlank { strings.clockTabAlarms }
                        ClockAlertKind.HABIT_REMINDER -> payload.habitName.ifBlank { strings.alarmTitleFallback }
                    }
                    val canSnooze = payload.alertKind != ClockAlertKind.TIMER &&
                        (payload.snoozeMaxCount == 0 || payload.snoozeUsedCount < payload.snoozeMaxCount)
                    val showHabitDone = payload.alertKind == ClockAlertKind.HABIT_REMINDER ||
                        (payload.alertKind == ClockAlertKind.CLOCK_ALARM && payload.habitId > 0L)

                    AlarmFullScreenContent(
                        alertKind = payload.alertKind,
                        title = title,
                        emoji = payload.emoji,
                        bgImageUri = payload.bgImageUri,
                        snoozeMinutes = payload.snoozeMinutes,
                        canSnooze = canSnooze,
                        showHabitDone = showHabitDone,
                        followUpSpec = payload.followUpSpec(),
                        onDone = {
                            runCatching {
                                startService(Intent(this, AlarmRingingService::class.java).apply {
                                    action = AlarmRingingService.ACTION_DONE
                                    putExtra(AlarmScheduler.EXTRA_HABIT_ID, payload.habitId)
                                    putExtra(AlarmScheduler.EXTRA_IS_TEST, payload.isTest)
                                })
                            }
                            closeAndClearScreen()
                        },
                        onSnooze = { minutes ->
                            runCatching {
                                startService(Intent(this, AlarmRingingService::class.java).apply {
                                    action = AlarmRingingService.ACTION_SNOOZE
                                    putExtra(AlarmScheduler.EXTRA_ALERT_KIND, payload.alertKind.name)
                                    putExtra(AlarmScheduler.EXTRA_REMINDER_ID, payload.reminderId)
                                    putExtra(AlarmScheduler.EXTRA_CLOCK_ALARM_ID, payload.clockAlarmId)
                                    putExtra(AlarmScheduler.EXTRA_HABIT_ID, payload.habitId)
                                    putExtra(AlarmScheduler.EXTRA_HABIT_NAME, payload.habitName)
                                    putExtra(AlarmScheduler.EXTRA_EMOJI, payload.emoji)
                                    putExtra(AlarmScheduler.EXTRA_SOUND_TYPE, payload.soundType)
                                    putExtra(AlarmScheduler.EXTRA_SOUND_URI, payload.soundUri)
                                    putExtra(AlarmScheduler.EXTRA_BG_IMAGE_URI, payload.bgImageUri)
                                    putExtra(AlarmScheduler.EXTRA_VIBRATE, payload.vibrate)
                                    putExtra(AlarmScheduler.EXTRA_GRADUAL_VOLUME, payload.gradualVolume)
                                    putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, minutes)
                                    putExtra(AlarmScheduler.EXTRA_SNOOZE_MAX_COUNT, payload.snoozeMaxCount)
                                    putExtra(AlarmScheduler.EXTRA_SNOOZE_USED_COUNT, payload.snoozeUsedCount)
                                    putExtra(AlarmScheduler.EXTRA_FOLLOW_UP_TYPE, payload.followUpType)
                                    putExtra(AlarmScheduler.EXTRA_FOLLOW_UP_URI, payload.followUpUri)
                                    putExtra(AlarmScheduler.EXTRA_FOLLOW_UP_LABEL, payload.followUpLabel)
                                })
                            }
                            closeAndClearScreen()
                        },
                        onTimerPlusOne = {
                            runCatching {
                                startService(Intent(this, AlarmRingingService::class.java).apply {
                                    action = AlarmRingingService.ACTION_TIMER_PLUS_ONE
                                    putExtra(AlarmScheduler.EXTRA_TIMER_ID, payload.timerId)
                                })
                            }
                            closeAndClearScreen()
                        },
                        onDismiss = { dismissAlarmAndClose() }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        runCatching { unregisterReceiver(closeReceiver) }
        super.onDestroy()
    }
}

@Composable
private fun AlarmFullScreenContent(
    alertKind: ClockAlertKind,
    title: String,
    emoji: String,
    bgImageUri: String?,
    snoozeMinutes: Int,
    canSnooze: Boolean,
    showHabitDone: Boolean,
    followUpSpec: FollowUpSpec = FollowUpSpec(),
    onDone: () -> Unit,
    onSnooze: (Int) -> Unit,
    onTimerPlusOne: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var currentClock by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val formatter = SimpleDateFormat("HH:mm", Locale.US)
        while (true) {
            currentClock = formatter.format(Date())
            delay(15_000L)
        }
    }

    val pulse = rememberInfiniteTransition(label = "alarm_pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "scale"
    )

    val customFile = remember(bgImageUri) {
        bgImageUri?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    val subtitleText = when (alertKind) {
        ClockAlertKind.TIMER -> strings.clockTabTimer
        ClockAlertKind.CLOCK_ALARM -> strings.clockTabAlarms
        ClockAlertKind.HABIT_REMINDER -> strings.alarmRingingSubtitle
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (customFile != null) {
            AsyncImage(
                model = customFile,
                contentDescription = strings.alarmBackgroundLabel,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.img_alarm_sunrise_1795128096533),
                contentDescription = strings.alarmBackgroundLabel,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.55f),
                            Color.Black.copy(alpha = 0.35f),
                            Color.Black.copy(alpha = 0.78f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = subtitleText,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                if (followUpSpec.isActive) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF0EA5E9).copy(alpha = 0.28f)
                    ) {
                        val iconText = when (followUpSpec.type) {
                            FollowUpType.URL -> "🔗"
                            FollowUpType.LOCAL_VIDEO -> "🎬"
                            FollowUpType.LOCAL_AUDIO -> "🎧"
                            FollowUpType.NONE -> ""
                        }
                        Text(
                            text = "$iconText سيُفتح بعد الإغلاق: ${followUpSpec.displayTitle(isArabic = true)}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = currentClock,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 68.sp,
                    color = Color.White
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .scale(ringScale)
                        .clip(CircleShape)
                        .background(NavyPrimaryLight.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        alertKind == ClockAlertKind.CLOCK_ALARM && emoji.isNotBlank() -> {
                            Text(text = emoji, fontSize = 42.sp)
                        }
                        alertKind == ClockAlertKind.TIMER -> {
                            Icon(
                                imageVector = Icons.Filled.HourglassBottom,
                                contentDescription = subtitleText,
                                tint = Color.White,
                                modifier = Modifier.size(46.dp)
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Filled.Alarm,
                                contentDescription = subtitleText,
                                tint = Color.White,
                                modifier = Modifier.size(46.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (alertKind == ClockAlertKind.TIMER) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("alarm_dismiss_button"),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MintSuccess,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = strings.alarmActionDismiss,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    FilledTonalButton(
                        onClick = onTimerPlusOne,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("timer_plus_one_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color.White.copy(alpha = 0.22f),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = strings.clockTimerPlusOneMin,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    if (showHabitDone) {
                        Button(
                            onClick = onDone,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .testTag("alarm_done_button"),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MintSuccess,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = strings.alarmActionDone,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (canSnooze) {
                        val snoozeChoices = remember(snoozeMinutes) {
                            listOf(5, 10, snoozeMinutes).filter { it > 0 }.distinct().sorted()
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            snoozeChoices.forEach { mins ->
                                FilledTonalButton(
                                    onClick = { onSnooze(mins) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("alarm_snooze_${mins}_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = Color.White.copy(alpha = 0.22f),
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Snooze,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(5.dp))
                                    Text(
                                        text = "${mins}${strings.minutesShort}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (showHabitDone) {
                            OutlinedButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("alarm_dismiss_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = strings.alarmActionDismiss,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        } else {
                            Button(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("alarm_dismiss_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MintSuccess,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = strings.alarmActionDismiss,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (showHabitDone) {
                        Text(
                            text = strings.alarmHabitActionHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.82f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("alarm_habit_action_hint")
                        )
                    }
                }
            }
        }
    }
}
