package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.alarm.AlarmReadinessHelper

@Composable
fun AlarmReadinessCard(
    modifier: Modifier = Modifier,
    compactWhenAllReady: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var status by remember(context) { mutableStateOf(AlarmReadinessHelper.check(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = AlarmReadinessHelper.check(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (compactWhenAllReady && status.allReady) return

    val accentColor = if (status.allReady) {
        MaterialTheme.colorScheme.primary
    } else {
        Color(0xFFF59E0B)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (status.allReady) 0.35f else 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("alarm_readiness_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (status.allReady) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (status.allReady) "جاهزية المنبه الفوري: ممتازة"
                        else "تحسين ظهور المنبه على الشاشة (${status.pendingCount})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (status.allReady) "سيظهر المنبه مباشرة على شاشة القفل فور بدء الرنين."
                        else "على أندرويد 14+ وSamsung One UI، فعّل النقاط التالية ليظهر المنبه فوراً بدون تأخير.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ReadinessRow(
                icon = Icons.Filled.Fullscreen,
                title = "الظهور بملء الشاشة",
                subtitle = if (status.fullScreenIntentAllowed) "مفعّل" else "اضغط للتفعيل الفوري",
                ok = status.fullScreenIntentAllowed,
                tag = "alarm_readiness_fullscreen",
                onClick = { AlarmReadinessHelper.openFullScreenIntentSettings(context) }
            )
            ReadinessRow(
                icon = Icons.Filled.BatteryAlert,
                title = "استثناء توفير البطارية (غير مقيّد)",
                subtitle = if (status.batteryUnrestricted) "مفعّل" else "يمنع تأخر الخدمة في الخلفية",
                ok = status.batteryUnrestricted,
                tag = "alarm_readiness_battery",
                onClick = { AlarmReadinessHelper.openBatteryOptimizationSettings(context) }
            )
            ReadinessRow(
                icon = Icons.Filled.Schedule,
                title = "المنبهات الدقيقة",
                subtitle = if (status.exactAlarmsAllowed) "مفعّل" else "مطلوب للدقة في الموعد",
                ok = status.exactAlarmsAllowed,
                tag = "alarm_readiness_exact",
                onClick = { AlarmReadinessHelper.openExactAlarmSettings(context) }
            )
            ReadinessRow(
                icon = Icons.Filled.NotificationsActive,
                title = "الإشعارات",
                subtitle = if (status.notificationsAllowed) "مفعّل" else "مطلوب لعرض التنبيه",
                ok = status.notificationsAllowed,
                tag = "alarm_readiness_notifications",
                onClick = { AlarmReadinessHelper.openNotificationSettings(context) }
            )
        }
    }
}

@Composable
private fun ReadinessRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    ok: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (ok) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
        } else {
            Color(0xFFF59E0B).copy(alpha = 0.12f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (ok) MaterialTheme.colorScheme.primary else Color(0xFFD97706),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (ok) "جاهز" else "ضبط",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (ok) MaterialTheme.colorScheme.primary else Color(0xFFD97706)
            )
        }
    }
}
