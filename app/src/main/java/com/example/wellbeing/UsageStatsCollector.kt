package com.example.wellbeing

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.example.util.DateKey
import java.util.Calendar

/**
 * Wraps Android UsageStatsManager and PackageManager strictly on demand (no background polling,
 * no AccessibilityService, no QUERY_ALL_PACKAGES).
 */
object UsageStatsCollector {

    private const val PRE_DAY_WARMUP_MS = 6L * 60L * 60L * 1000L // capture active app before midnight
    private val iconCache = LruCache<String, ImageBitmap>(72)

    fun hasUsageAccessPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    fun openUsageAccessSettings(context: Context) {
        val packageIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val genericIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(packageIntent)
        } catch (_: Exception) {
            try {
                context.startActivity(genericIntent)
            } catch (_: Exception) {
                runCatching { context.startActivity(fallbackIntent) }
            }
        }
    }

    /**
     * Queries only user-launchable apps via the MAIN+LAUNCHER intent declared in <queries>.
     * Excludes background-only system services automatically.
     */
    fun queryUserLaunchableApps(context: Context): Map<String, String> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        } catch (_: Exception) {
            emptyList()
        }
        val result = LinkedHashMap<String, String>(resolved.size)
        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg in result) continue
            val label = runCatching { info.loadLabel(pm).toString() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: pkg
            result[pkg] = label
        }
        return result
    }

    fun loadAppIcon(context: Context, packageName: String): ImageBitmap? {
        if (packageName.isBlank()) return null
        iconCache.get(packageName)?.let { return it }
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bitmap = drawable.toBitmap(width = 96, height = 96).asImageBitmap()
            iconCache.put(packageName, bitmap)
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    fun buildDayBounds(date: DateKey): DayBounds {
        val cal = Calendar.getInstance().apply {
            clear()
            set(date.year, date.month - 1, date.day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val boundaries = LongArray(25)
        boundaries[0] = cal.timeInMillis
        for (h in 1..24) {
            cal.add(Calendar.HOUR_OF_DAY, 1)
            boundaries[h] = cal.timeInMillis
        }
        return DayBounds(
            dateIso = date.toIsoString(),
            startMs = boundaries[0],
            endMs = boundaries[24],
            hourBoundariesMs = boundaries
        )
    }

    /**
     * Collects recent event-backed daily snapshots in a single UsageEvents scan,
     * plus optional INTERVAL_DAILY fallback for older missing dates still cached by Android.
     */
    fun collectDailyBundles(
        context: Context,
        startDate: DateKey,
        endDate: DateKey,
        existingPopulatedDates: Set<String>,
        allowFallbackFrom: DateKey? = null
    ): List<AggregatedDayBundle> {
        if (!hasUsageAccessPermission(context)) return emptyList()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyList()

        val nowMs = System.currentTimeMillis()
        val userApps = queryUserLaunchableApps(context)
        if (userApps.isEmpty()) return emptyList()
        val userPkgs = userApps.keys

        val range = UsageDateRange.normalized(startDate, endDate)
        val firstBounds = buildDayBounds(range.startDate)
        val lastBounds = buildDayBounds(range.endDate)
        val queryStartMs = (firstBounds.startMs - PRE_DAY_WARMUP_MS).coerceAtLeast(0L)
        val queryEndMs = minOf(lastBounds.endMs, nowMs).coerceAtLeast(queryStartMs)

        val rawEvents = ArrayList<RawUsageEvent>(1024)
        try {
            val usageEvents = usm.queryEvents(queryStartMs, queryEndMs)
            val eventObj = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(eventObj)
                val type = eventObj.eventType
                if (
                    type == UsageEventAggregator.EVENT_ACTIVITY_RESUMED ||
                    type == UsageEventAggregator.EVENT_ACTIVITY_PAUSED ||
                    type == UsageEventAggregator.EVENT_ACTIVITY_STOPPED ||
                    type == UsageEventAggregator.EVENT_SCREEN_INTERACTIVE ||
                    type == UsageEventAggregator.EVENT_SCREEN_NON_INTERACTIVE ||
                    type == UsageEventAggregator.EVENT_KEYGUARD_SHOWN ||
                    type == UsageEventAggregator.EVENT_KEYGUARD_HIDDEN ||
                    type == UsageEventAggregator.EVENT_DEVICE_SHUTDOWN
                ) {
                    rawEvents.add(
                        RawUsageEvent(
                            timestampMs = eventObj.timeStamp,
                            eventType = type,
                            packageName = eventObj.packageName
                        )
                    )
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }

        val bundles = mutableListOf<AggregatedDayBundle>()
        val today = DateKey.today()

        for (date in range.toDateList()) {
            if (date > today) continue
            val bounds = buildDayBounds(date)
            val dayEvents = rawEvents.filter {
                it.timestampMs in (bounds.startMs - PRE_DAY_WARMUP_MS)..bounds.endMs
            }
            val hasDayActivity = dayEvents.any { it.timestampMs in bounds.startMs..bounds.endMs }
            if (hasDayActivity || date == today) {
                bundles.add(
                    UsageEventAggregator.aggregateDay(
                        events = dayEvents,
                        dayBounds = bounds,
                        userLaunchablePackages = userPkgs,
                        appLabels = userApps,
                        nowMs = nowMs
                    )
                )
            }
        }

        // Fill older days that aren't stored locally yet if OS INTERVAL_DAILY still retains them
        if (allowFallbackFrom != null && allowFallbackFrom < range.startDate) {
            val populated = existingPopulatedDates + bundles.map { it.summary.dateIso }
            val fallbackEnd = range.startDate.plusDays(-1)
            val fallbackDates = UsageDateRange.normalized(allowFallbackFrom, fallbackEnd)
                .toDateList()
                .filter { it <= today && it.toIsoString() !in populated }

            for (date in fallbackDates) {
                val bounds = buildDayBounds(date)
                val dailyStats = try {
                    usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, bounds.startMs, bounds.endMs)
                } catch (_: Exception) {
                    emptyList()
                }
                val mapped = dailyStats
                    .filter { it.totalTimeInForeground > 0L && it.lastTimeStamp >= bounds.startMs && it.firstTimeStamp <= bounds.endMs }
                    .map {
                        FallbackAppStat(
                            packageName = it.packageName,
                            foregroundMs = it.totalTimeInForeground,
                            lastUsedAtMs = it.lastTimeUsed
                        )
                    }
                if (mapped.isNotEmpty()) {
                    bundles.add(
                        UsageEventAggregator.buildFallbackDayBundle(
                            dateIso = bounds.dateIso,
                            stats = mapped,
                            userLaunchablePackages = userPkgs,
                            appLabels = userApps,
                            nowMs = nowMs
                        )
                    )
                }
            }
        }

        return bundles
    }
}
