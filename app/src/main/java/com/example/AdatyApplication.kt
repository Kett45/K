package com.example

import android.app.Application
import com.example.alarm.AlarmScheduler
import com.example.data.AdatyDatabase
import com.example.data.AdatyRepository
import com.example.data.SettingsStore
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AdatyApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AdatyDatabase
        private set

    lateinit var settingsStore: SettingsStore
        private set

    lateinit var repository: AdatyRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AdatyDatabase.getInstance(this)
        settingsStore = SettingsStore(this)
        repository = AdatyRepository(this, database, settingsStore)

        appScope.launch {
            repository.ensureDefaultSlots()
            repository.ensureDefaultTimerPresets()
            // Let first UI frame draw cleanly before scanning full history & scheduling alarms
            delay(850L)
            val settings = runCatching {
                settingsStore.settingsFlow.first()
            }.getOrNull()
            repository.applyAutoFreezesIfNeeded(prefetchedSettings = settings)
            AlarmScheduler.rescheduleAllEnabled(this@AdatyApplication)
            if (settings != null) {
                AlarmScheduler.scheduleNightlySummary(
                    this@AdatyApplication,
                    settings.nightlySummaryEnabled,
                    settings.nightlySummaryMinutes
                )
            }
            WidgetUpdater.scheduleMidnightRefresh(this@AdatyApplication)
        }
    }
}
