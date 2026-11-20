package com.example.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.SettingsStore
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlarmBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val relevant = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED

        if (!relevant) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appCtx = context.applicationContext
                AlarmScheduler.rescheduleAllEnabled(appCtx)
                val settings = runCatching {
                    SettingsStore(appCtx).settingsFlow.first()
                }.getOrNull()
                if (settings != null) {
                    AlarmScheduler.scheduleNightlySummary(
                        appCtx,
                        settings.nightlySummaryEnabled,
                        settings.nightlySummaryMinutes
                    )
                }
                WidgetUpdater.refreshAll(appCtx)
                WidgetUpdater.scheduleMidnightRefresh(appCtx)
            } catch (_: Exception) {
                // Ignore if device is still in direct-boot encrypted state before user unlock
            } finally {
                pendingResult.finish()
            }
        }
    }
}
