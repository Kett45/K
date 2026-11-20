package com.example.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AdatyDatabase
import com.example.data.AdatyRepository
import com.example.data.AppSettings
import com.example.data.SettingsStore
import com.example.localization.stringsFor
import com.example.util.DateKey
import com.example.widget.WidgetDeepLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class NightlySummaryReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appCtx = context.applicationContext
                val settingsStore = SettingsStore(appCtx)
                val settings = runCatching { settingsStore.settingsFlow.first() }
                    .getOrDefault(AppSettings())

                if (!settings.nightlySummaryEnabled) return@launch

                // Reschedule for tomorrow first
                AlarmScheduler.scheduleNightlySummary(
                    context = appCtx,
                    enabled = true,
                    timeMinutes = settings.nightlySummaryMinutes
                )

                // Check notification permission on Android 13+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        appCtx,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) return@launch
                }

                val db = AdatyDatabase.getInstance(appCtx)
                val todayIso = DateKey.today().toIsoString()
                val habits = db.habitDao().getAll()
                val entries = db.dayEntryDao().observeForDate(todayIso).first().associateBy { it.habitId }
                val summary = AdatyRepository.computeDaySummary(todayIso, habits, entries)
                val strings = stringsFor(settings.language)

                val body = if (summary.totalHabits > 0) {
                    val pct = (summary.score * 100).roundToInt()
                    "${strings.nightlyNotifBodyPrefix} ${summary.completedHabits}/${summary.totalHabits} ($pct%)"
                } else {
                    strings.nightlyNotifEmptyBody
                }

                val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        strings.nightlySummarySection,
                        NotificationManager.IMPORTANCE_DEFAULT
                    )
                    nm.createNotificationChannel(channel)
                }

                val openDayIntent = WidgetDeepLink.buildOpenMainIntent(
                    context = appCtx,
                    target = WidgetDeepLink.TARGET_DAY,
                    dateIso = todayIso
                )
                val openPi = PendingIntent.getActivity(
                    appCtx,
                    NOTIF_ID,
                    openDayIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notif = NotificationCompat.Builder(appCtx, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle(strings.nightlyNotifTitle)
                    .setContentText(body)
                    .setAutoCancel(true)
                    .setContentIntent(openPi)
                    .build()

                nm.notify(NOTIF_ID, notif)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "adaty_nightly_summary"
        private const val NOTIF_ID = 7742
    }
}
