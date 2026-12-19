package com.example.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.clock.ClockMath
import com.example.data.TimerEntity
import com.example.widget.WidgetDeepLink

object TimerNotificationHelper {

    private const val CHANNEL_ID = "adaty_active_timers"
    private const val CHANNEL_NAME = "المؤقتات الجارية"
    private const val NOTIF_ID_OFFSET = 310_000

    private fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun ensureChannel(nm: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "إشعار العد التنازلي المباشر للمؤقت"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun showOrUpdate(context: Context, timer: TimerEntity) {
        val appCtx = context.applicationContext
        if (!canPostNotifications(appCtx)) return

        val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(nm)

        val openClockIntent = WidgetDeepLink.buildOpenMainIntent(
            context = appCtx,
            target = WidgetDeepLink.TARGET_CLOCK
        )
        val notifId = NOTIF_ID_OFFSET + timer.id.toInt()
        val openPi = PendingIntent.getActivity(
            appCtx,
            notifId,
            openClockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = timer.label.ifBlank { "المؤقت" }
        val isRunning = timer.isRunning && timer.endAtEpochMs != null
        val endAt = timer.endAtEpochMs ?: (System.currentTimeMillis() + timer.remainingMs)

        val subtitle = if (isRunning) {
            "جاري العد التنازلي • ينتهي عند ${ClockMath.formatEpochTimeForSystem(appCtx, endAt, isArabic = true)}"
        } else {
            "متوقف مؤقتاً • المتبقي ${ClockMath.formatTimerMs(timer.remainingMs)}"
        }

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_adaty)
            .setContentTitle("⏳ $title")
            .setContentText(subtitle)
            .setContentIntent(openPi)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(isRunning)
            .setAutoCancel(!isRunning)

        if (isRunning) {
            builder
                .setWhen(endAt)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else {
            builder
                .setShowWhen(false)
                .setUsesChronometer(false)
        }

        runCatching {
            nm.notify(notifId, builder.build())
        }
    }

    fun cancel(context: Context, timerId: Long) {
        val appCtx = context.applicationContext
        val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching {
            nm.cancel(NOTIF_ID_OFFSET + timerId.toInt())
        }
    }
}
