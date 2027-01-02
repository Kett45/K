package com.example

import android.app.Application
import com.example.alarm.AlarmScheduler
import com.example.cloud.CloudSyncEngine
import com.example.data.AdatyDatabase
import com.example.data.AdatyRepository
import com.example.data.SettingsStore
import com.example.wellbeing.MovementAnalyticsRepository
import com.example.wellbeing.ProductivityRepository
import com.example.wellbeing.UsageAnalyticsRepository
import com.example.widget.WidgetUpdater
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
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

    lateinit var cloudSyncEngine: CloudSyncEngine
        private set

    lateinit var usageAnalyticsRepository: UsageAnalyticsRepository
        private set

    lateinit var movementAnalyticsRepository: MovementAnalyticsRepository
        private set

    lateinit var productivityRepository: ProductivityRepository
        private set

    private var lastAuthUid: String? = null

    override fun onCreate() {
        super.onCreate()
        database = AdatyDatabase.getInstance(this)
        settingsStore = SettingsStore(this)
        repository = AdatyRepository(this, database, settingsStore)
        cloudSyncEngine = CloudSyncEngine(this, database, settingsStore)
        usageAnalyticsRepository = UsageAnalyticsRepository(this, database.usageAnalyticsDao())
        movementAnalyticsRepository = MovementAnalyticsRepository(this, database.movementAnalyticsDao())
        productivityRepository = ProductivityRepository(
            productivityDao = database.productivityDao(),
            habitDao = database.habitDao(),
            dayEntryDao = database.dayEntryDao()
        )
        movementAnalyticsRepository.ensureScreenTrackerRegistered()

        runCatching {
            val auth = Firebase.auth
            lastAuthUid = auth.currentUser?.uid
            auth.addAuthStateListener(FirebaseAuth.AuthStateListener { firebaseAuth ->
                val newUid = firebaseAuth.currentUser?.uid
                if (newUid == null) {
                    cloudSyncEngine.stopSync()
                    appScope.launch { settingsStore.clearDeviceLinkInfo() }
                } else if (newUid != lastAuthUid) {
                    cloudSyncEngine.resetAndTriggerFullResync()
                }
                lastAuthUid = newUid
            })
        }

        appScope.launch {
            repository.ensureDefaultSlots()
            repository.ensureDefaultTimerPresets()
            // Clean up any pre-existing duplicates safely before alarms/sync run
            runCatching {
                com.example.cloud.CloudDeduplicator.deduplicateLocalDatabase(database)
            }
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
            cleanStaleCacheFiles()
            if (runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)) {
                cloudSyncEngine.triggerAutoSync()
            }
        }
    }

    private fun cleanStaleCacheFiles() {
        runCatching {
            val cutoffMs = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            listOf(
                java.io.File(cacheDir, "exports") to ".zip",
                java.io.File(cacheDir, "sync_tmp") to ".part"
            ).forEach { (dir, ext) ->
                if (dir.isDirectory) {
                    dir.listFiles()?.forEach { file ->
                        if (file.isFile && file.name.endsWith(ext) && file.lastModified() < cutoffMs) {
                            file.delete()
                        }
                    }
                }
            }
        }
    }
}
