package com.example.alarm

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

data class AlarmReadinessStatus(
    val fullScreenIntentAllowed: Boolean,
    val batteryUnrestricted: Boolean,
    val exactAlarmsAllowed: Boolean,
    val notificationsAllowed: Boolean
) {
    val allReady: Boolean
        get() = fullScreenIntentAllowed && batteryUnrestricted && exactAlarmsAllowed && notificationsAllowed

    val pendingCount: Int
        get() = listOf(
            fullScreenIntentAllowed,
            batteryUnrestricted,
            exactAlarmsAllowed,
            notificationsAllowed
        ).count { !it }
}

object AlarmReadinessHelper {

    fun check(context: Context): AlarmReadinessStatus {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

        val fullScreenOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching { nm?.canUseFullScreenIntent() ?: true }.getOrDefault(true)
        } else {
            true
        }

        val batteryOk = runCatching {
            pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
        }.getOrDefault(true)

        val exactOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { am?.canScheduleExactAlarms() ?: true }.getOrDefault(true)
        } else {
            true
        }

        val notifOk = runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(true)

        return AlarmReadinessStatus(
            fullScreenIntentAllowed = fullScreenOk,
            batteryUnrestricted = batteryOk,
            exactAlarmsAllowed = exactOk,
            notificationsAllowed = notifOk
        )
    }

    fun openFullScreenIntentSettings(context: Context) {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkgUri)
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
        launchSafely(context, intent)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri)
        if (!launchSafely(context, directIntent)) {
            val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            if (!launchSafely(context, fallback)) {
                launchSafely(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri))
            }
        }
    }

    fun openExactAlarmSettings(context: Context) {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkgUri)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
        }
        launchSafely(context, intent)
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        launchSafely(context, intent)
    }

    private fun launchSafely(context: Context, intent: Intent): Boolean {
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
