package com.example.wellbeing

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import com.example.util.DateKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class UsageRefreshResult(
    val permissionGranted: Boolean,
    val refreshedDays: Int,
    val earliestStoredIso: String?
)

/**
 * Single local-only repository for Digital Wellbeing Analytics (Phase 1).
 * Persists daily summaries in Room for 365 days and never writes to Firestore.
 */
class UsageAnalyticsRepository(
    private val context: Context,
    private val dao: UsageAnalyticsDao
) {
    private val refreshMutex = Mutex()

    fun hasUsageAccess(): Boolean = UsageStatsCollector.hasUsageAccessPermission(context)

    fun openUsageAccessSettings() = UsageStatsCollector.openUsageAccessSettings(context)

    fun loadAppIcon(packageName: String): ImageBitmap? =
        UsageStatsCollector.loadAppIcon(context, packageName)

    fun observeSummaries(range: UsageDateRange): Flow<List<UsageDailySummaryEntity>> =
        dao.observeSummariesInRange(range.startIso, range.endIso)

    fun observeApps(range: UsageDateRange): Flow<List<UsageDailyAppEntity>> =
        dao.observeAppsInRange(range.startIso, range.endIso)

    suspend fun getSummaries(range: UsageDateRange): List<UsageDailySummaryEntity> =
        withContext(Dispatchers.IO) {
            dao.getSummariesInRange(range.startIso, range.endIso)
        }

    suspend fun getApps(range: UsageDateRange): List<UsageDailyAppEntity> =
        withContext(Dispatchers.IO) {
            dao.getAppsInRange(range.startIso, range.endIso)
        }

    suspend fun getAppHistory(packageName: String, range: UsageDateRange): List<UsageDailyAppEntity> =
        withContext(Dispatchers.IO) {
            dao.getAppHistory(packageName, range.startIso, range.endIso)
        }

    suspend fun getSessions(range: UsageDateRange, limit: Int = 500): List<UsageSessionEntity> =
        withContext(Dispatchers.IO) {
            dao.getSessionsInRange(range.startIso, range.endIso, limit)
        }

    suspend fun getSessionsForApp(
        packageName: String,
        range: UsageDateRange,
        limit: Int = 250
    ): List<UsageSessionEntity> = withContext(Dispatchers.IO) {
        dao.getSessionsForApp(packageName, range.startIso, range.endIso, limit)
    }

    suspend fun getEarliestSummaryDate(): String? = withContext(Dispatchers.IO) {
        dao.getEarliestSummaryDate()
    }

    suspend fun refreshRecentDays(
        daysBack: Int = DEFAULT_EVENT_REFRESH_DAYS,
        fallbackBackfillDays: Int = DEFAULT_FALLBACK_BACKFILL_DAYS
    ): UsageRefreshResult = withContext(Dispatchers.IO) {
        refreshMutex.withLock {
            val granted = hasUsageAccess()
            if (!granted) {
                return@withLock UsageRefreshResult(
                    permissionGranted = false,
                    refreshedDays = 0,
                    earliestStoredIso = dao.getEarliestSummaryDate()
                )
            }

            val today = DateKey.today()
            val eventStart = today.plusDays(-(daysBack - 1).coerceAtLeast(0))
            val fallbackStart = today.plusDays(-(fallbackBackfillDays - 1).coerceAtLeast(0))

            val existing = dao.getSummariesInRange(fallbackStart.toIsoString(), today.toIsoString())
                .filter { it.totalForegroundMs > 0L || it.unlockCount > 0 }
                .map { it.dateIso }
                .toSet()

            val bundles = UsageStatsCollector.collectDailyBundles(
                context = context,
                startDate = eventStart,
                endDate = today,
                existingPopulatedDates = existing,
                allowFallbackFrom = if (fallbackStart < eventStart) fallbackStart else null
            )

            bundles.forEach { bundle ->
                dao.replaceDaySnapshot(bundle.summary, bundle.apps, bundle.sessions)
            }

            // Retain the last 365 days of daily summaries locally
            val cutoffIso = today.plusDays(-(RETENTION_DAYS - 1)).toIsoString()
            dao.pruneOlderThan(cutoffIso)

            UsageRefreshResult(
                permissionGranted = true,
                refreshedDays = bundles.size,
                earliestStoredIso = dao.getEarliestSummaryDate()
            )
        }
    }

    companion object {
        const val RETENTION_DAYS = 365
        const val DEFAULT_EVENT_REFRESH_DAYS = 14
        const val DEFAULT_FALLBACK_BACKFILL_DAYS = 30
    }
}
