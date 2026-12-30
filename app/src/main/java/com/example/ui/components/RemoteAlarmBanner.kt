package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AdatyApplication
import com.example.cloud.RemoteActiveAlert
import com.example.cloud.RemoteAlertStatus
import com.example.data.ClockAlertKind
import com.example.localization.LocalAppStrings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

/**
 * Displays a live top banner whenever another device signed into the same Google account
 * has an active ringing alarm, reminder, or timer — allowing remote Stop, Snooze, or Done.
 */
@Composable
fun RemoteAlarmBannerHost(
    deviceId: String,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as? AdatyApplication } ?: return
    var uid by remember { mutableStateOf(runCatching { Firebase.auth.currentUser?.uid }.getOrNull()) }

    DisposableEffect(Unit) {
        val auth = runCatching { Firebase.auth }.getOrNull()
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            uid = firebaseAuth.currentUser?.uid
        }
        auth?.addAuthStateListener(listener)
        onDispose { auth?.removeAuthStateListener(listener) }
    }

    if (uid.isNullOrBlank() || !enabled || deviceId.isBlank()) return

    val alertsFlow = remember(uid, deviceId) {
        app.cloudSyncEngine.remoteAlarmController.observeOtherDeviceAlerts(deviceId)
    }
    val alerts by alertsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val active = alerts.firstOrNull() ?: return

    var nowMs by remember(active.alertId) { mutableStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(active.alertId, active.startedAtMs) {
        while (true) {
            kotlinx.coroutines.delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    if (!com.example.cloud.RemoteAlarmSyncPolicy.isBannerAlertFresh(active.startedAtMs, nowMs)) return

    val scope = rememberCoroutineScope()
    var sending by remember(active.alertId) { mutableStateOf(false) }

    RemoteAlarmBannerCard(
        alert = active,
        isSending = sending,
        onSendCommand = { status ->
            if (!sending) {
                sending = true
                scope.launch {
                    app.cloudSyncEngine.remoteAlarmController.sendRemoteCommand(
                        alert = active,
                        myDeviceId = deviceId,
                        status = status
                    )
                    sending = false
                }
            }
        },
        modifier = modifier
    )
}

@Composable
private fun RemoteAlarmBannerCard(
    alert: RemoteActiveAlert,
    isSending: Boolean,
    onSendCommand: (RemoteAlertStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val displayTitle = alert.label.ifBlank {
        when (alert.alertKind) {
            ClockAlertKind.TIMER -> strings.clockTimerFinishedTitle
            ClockAlertKind.CLOCK_ALARM -> strings.clockTabAlarms
            ClockAlertKind.HABIT_REMINDER -> strings.alarmTitleFallback
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("remote_alarm_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AlarmOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = String.format(strings.remoteAlarmBannerTitleFormat, "${alert.emoji} $displayTitle"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onSendCommand(RemoteAlertStatus.DISMISSED) },
                    enabled = !isSending,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("remote_alarm_stop_btn")
                ) {
                    Icon(Icons.Filled.NotificationsOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.remoteAlarmStopBtn, maxLines = 1)
                }

                if (alert.alertKind != ClockAlertKind.TIMER) {
                    FilledTonalButton(
                        onClick = { onSendCommand(RemoteAlertStatus.SNOOZED) },
                        enabled = !isSending,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("remote_alarm_snooze_btn")
                    ) {
                        Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.remoteAlarmSnoozeBtn, maxLines = 1)
                    }
                }

                if (alert.habitIdLocal > 0L) {
                    OutlinedButton(
                        onClick = { onSendCommand(RemoteAlertStatus.DONE) },
                        enabled = !isSending,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("remote_alarm_done_btn")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.remoteAlarmDoneBtn, maxLines = 1)
                    }
                }
            }
        }
    }
}
