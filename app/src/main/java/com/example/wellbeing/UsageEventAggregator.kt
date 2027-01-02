package com.example.wellbeing

/**
 * Pure Kotlin aggregator converting raw Android UsageEvents into daily Room summaries,
 * per-app breakdowns, hourly matrices, and chronological phone sessions.
 * Free of Android framework imports so it is directly unit-testable on the JVM.
 */
data class RawUsageEvent(
    val timestampMs: Long,
    val eventType: Int,
    val packageName: String?
)

data class DayBounds(
    val dateIso: String,
    val startMs: Long,
    val endMs: Long,
    val hourBoundariesMs: LongArray // size 25: hour 0 start ... hour 24 end
)

data class FallbackAppStat(
    val packageName: String,
    val foregroundMs: Long,
    val lastUsedAtMs: Long
)

data class AggregatedDayBundle(
    val summary: UsageDailySummaryEntity,
    val apps: List<UsageDailyAppEntity>,
    val sessions: List<UsageSessionEntity>
)

object UsageEventAggregator {
    const val EVENT_ACTIVITY_RESUMED = 1       // UsageEvents.Event.ACTIVITY_RESUMED / MOVE_TO_FOREGROUND
    const val EVENT_ACTIVITY_PAUSED = 2        // UsageEvents.Event.ACTIVITY_PAUSED / MOVE_TO_BACKGROUND
    const val EVENT_SCREEN_INTERACTIVE = 15    // UsageEvents.Event.SCREEN_INTERACTIVE
    const val EVENT_SCREEN_NON_INTERACTIVE = 16 // UsageEvents.Event.SCREEN_NON_INTERACTIVE
    const val EVENT_KEYGUARD_SHOWN = 17        // UsageEvents.Event.KEYGUARD_SHOWN
    const val EVENT_KEYGUARD_HIDDEN = 18       // UsageEvents.Event.KEYGUARD_HIDDEN
    const val EVENT_ACTIVITY_STOPPED = 23      // UsageEvents.Event.ACTIVITY_STOPPED
    const val EVENT_DEVICE_SHUTDOWN = 26       // UsageEvents.Event.DEVICE_SHUTDOWN

    private const val MAX_SINGLE_APP_INTERVAL_MS = 4L * 60L * 60L * 1000L // 4 hours safety cap
    private const val MIN_SESSION_DURATION_MS = 5_000L
    private const val MIN_SCREEN_OFF_FOR_WAKE_MS = 10_000L
    private const val RELAUNCH_DEDUP_WINDOW_MS = 3_000L

    private class MutableAppAccumulator(val packageName: String, val label: String) {
        var foregroundMs: Long = 0L
        var launchCount: Int = 0
        var lastUsedAtMs: Long = 0L
        val hourlyMs = LongArray(24)
    }

    fun aggregateDay(
        events: List<RawUsageEvent>,
        dayBounds: DayBounds,
        userLaunchablePackages: Set<String>,
        appLabels: Map<String, String>,
        nowMs: Long
    ): AggregatedDayBundle {
        require(dayBounds.hourBoundariesMs.size == 25) {
            "hourBoundariesMs must contain 25 boundary timestamps"
        }
        val effectiveEndMs = minOf(dayBounds.endMs, nowMs).coerceAtLeast(dayBounds.startMs)
        val sorted = events.asSequence()
            .filter { it.timestampMs <= effectiveEndMs }
            .sortedBy { it.timestampMs }
            .toList()

        val appMap = HashMap<String, MutableAppAccumulator>()
        val hourlyKeyguardUnlocks = IntArray(24)
        val hourlyScreenWakes = IntArray(24)
        var keyguardUnlockCount = 0
        var screenWakeCount = 0
        var lastScreenOffMs = 0L

        val sessions = mutableListOf<UsageSessionEntity>()
        var longestSessionMs = 0L

        var currentAppPkg: String? = null
        var currentAppStartMs: Long = 0L
        var lastLaunchPkg: String? = null
        var lastLaunchMs: Long = -1L

        var sessionStartMs: Long? = null
        val sessionPkgDurations = HashMap<String, Long>()

        fun getAcc(pkg: String): MutableAppAccumulator {
            return appMap.getOrPut(pkg) {
                MutableAppAccumulator(pkg, appLabels[pkg] ?: pkg)
            }
        }

        fun recordAppInterval(pkg: String, rawStart: Long, rawEnd: Long) {
            if (pkg !in userLaunchablePackages) return
            val clampedStart = maxOf(rawStart, dayBounds.startMs)
            val clampedEnd = minOf(rawEnd, effectiveEndMs, rawStart + MAX_SINGLE_APP_INTERVAL_MS)
            if (clampedEnd <= clampedStart) return

            val duration = clampedEnd - clampedStart
            val acc = getAcc(pkg)
            acc.foregroundMs += duration
            if (clampedEnd > acc.lastUsedAtMs) acc.lastUsedAtMs = clampedEnd

            distributeAcrossHours(clampedStart, clampedEnd, dayBounds.hourBoundariesMs, acc.hourlyMs)

            if (sessionStartMs != null) {
                sessionPkgDurations[pkg] = (sessionPkgDurations[pkg] ?: 0L) + duration
            }
        }

        fun closeCurrentApp(atMs: Long) {
            val pkg = currentAppPkg ?: return
            recordAppInterval(pkg, currentAppStartMs, atMs)
            currentAppPkg = null
            currentAppStartMs = 0L
        }

        fun closeCurrentSession(atMs: Long) {
            val start = sessionStartMs ?: return
            val clampedStart = maxOf(start, dayBounds.startMs)
            val clampedEnd = minOf(atMs, effectiveEndMs)
            val duration = clampedEnd - clampedStart
            if (duration >= MIN_SESSION_DURATION_MS) {
                val primaryEntry = sessionPkgDurations.maxByOrNull { it.value }
                val primaryPkg = primaryEntry?.key.orEmpty()
                val primaryLabel = if (primaryPkg.isNotEmpty()) {
                    appLabels[primaryPkg] ?: primaryPkg
                } else {
                    "استخدام الشاشة"
                }
                sessions.add(
                    UsageSessionEntity(
                        dateIso = dayBounds.dateIso,
                        startTimeMs = clampedStart,
                        endTimeMs = clampedEnd,
                        durationMs = duration,
                        primaryPackageName = primaryPkg,
                        primaryAppLabel = primaryLabel
                    )
                )
                if (duration > longestSessionMs) longestSessionMs = duration
            }
            sessionStartMs = null
            sessionPkgDurations.clear()
        }

        for (event in sorted) {
            val ts = event.timestampMs
            when (event.eventType) {
                EVENT_SCREEN_INTERACTIVE -> {
                    val wasOffLongEnough = lastScreenOffMs == 0L || (ts - lastScreenOffMs) >= MIN_SCREEN_OFF_FOR_WAKE_MS
                    if (wasOffLongEnough && ts in dayBounds.startMs until effectiveEndMs) {
                        screenWakeCount++
                        val h = hourIndexFor(ts, dayBounds.hourBoundariesMs)
                        hourlyScreenWakes[h]++
                    }
                    if (sessionStartMs == null && ts < effectiveEndMs) {
                        sessionStartMs = ts
                    }
                }

                EVENT_KEYGUARD_HIDDEN -> {
                    if (ts in dayBounds.startMs until effectiveEndMs) {
                        keyguardUnlockCount++
                        val h = hourIndexFor(ts, dayBounds.hourBoundariesMs)
                        hourlyKeyguardUnlocks[h]++
                    }
                    if (sessionStartMs == null && ts < effectiveEndMs) {
                        sessionStartMs = ts
                    }
                }

                EVENT_SCREEN_NON_INTERACTIVE,
                EVENT_KEYGUARD_SHOWN,
                EVENT_DEVICE_SHUTDOWN -> {
                    if (event.eventType == EVENT_SCREEN_NON_INTERACTIVE || event.eventType == EVENT_DEVICE_SHUTDOWN) {
                        lastScreenOffMs = ts
                    }
                    closeCurrentApp(ts)
                    closeCurrentSession(ts)
                }

                EVENT_ACTIVITY_RESUMED -> {
                    val pkg = event.packageName ?: continue
                    if (pkg == currentAppPkg) {
                        // Ignore intra-app activity transitions to keep launch counts accurate
                        continue
                    }
                    closeCurrentApp(ts)
                    if (pkg in userLaunchablePackages) {
                        currentAppPkg = pkg
                        currentAppStartMs = ts
                        if (sessionStartMs == null && ts < effectiveEndMs) {
                            sessionStartMs = ts
                        }
                        if (ts in dayBounds.startMs until effectiveEndMs) {
                            val isDistinctLaunch =
                                pkg != lastLaunchPkg || (ts - lastLaunchMs) > RELAUNCH_DEDUP_WINDOW_MS
                            if (isDistinctLaunch) {
                                getAcc(pkg).launchCount++
                                lastLaunchPkg = pkg
                                lastLaunchMs = ts
                            }
                        }
                    }
                }

                EVENT_ACTIVITY_PAUSED,
                EVENT_ACTIVITY_STOPPED -> {
                    val pkg = event.packageName ?: continue
                    if (pkg == currentAppPkg) {
                        closeCurrentApp(ts)
                    }
                }
            }
        }

        // Safely close any dangling foreground interval or session at effective end of day
        closeCurrentApp(effectiveEndMs)
        closeCurrentSession(effectiveEndMs)

        val hourlyTotal = LongArray(24)
        val appEntities = appMap.values
            .filter { it.foregroundMs > 0L || it.launchCount > 0 }
            .sortedByDescending { it.foregroundMs }
            .map { acc ->
                for (h in 0 until 24) {
                    hourlyTotal[h] += acc.hourlyMs[h]
                }
                UsageDailyAppEntity(
                    dateIso = dayBounds.dateIso,
                    packageName = acc.packageName,
                    appLabel = acc.label,
                    foregroundMs = acc.foregroundMs,
                    launchCount = acc.launchCount,
                    lastUsedAtMs = acc.lastUsedAtMs,
                    hourlyForegroundMsCsv = UsageRangeMath.encodeLongsCsv(acc.hourlyMs)
                )
            }

        val totalForegroundMs = appEntities.sumOf { it.foregroundMs }
        val sortedSessions = sessions.sortedByDescending { it.startTimeMs }

        // On many OEM / biometric devices KEYGUARD_HIDDEN is omitted or heavily suppressed.
        // Fall back to deduplicated screen-wake counts (or session count if neither was emitted).
        val effectiveUnlocks: Int
        val effectiveHourlyUnlocks: IntArray
        when {
            keyguardUnlockCount > 0 && keyguardUnlockCount * 4 >= screenWakeCount -> {
                effectiveUnlocks = keyguardUnlockCount
                effectiveHourlyUnlocks = hourlyKeyguardUnlocks
            }
            screenWakeCount > 0 -> {
                effectiveUnlocks = screenWakeCount
                effectiveHourlyUnlocks = hourlyScreenWakes
            }
            else -> {
                effectiveUnlocks = sortedSessions.size
                effectiveHourlyUnlocks = hourlyScreenWakes
            }
        }

        val summary = UsageDailySummaryEntity(
            dateIso = dayBounds.dateIso,
            totalForegroundMs = totalForegroundMs,
            unlockCount = effectiveUnlocks,
            sessionCount = sortedSessions.size,
            longestSessionMs = longestSessionMs,
            uniqueAppsCount = appEntities.size,
            hourlyForegroundMsCsv = UsageRangeMath.encodeLongsCsv(hourlyTotal),
            hourlyUnlocksCsv = UsageRangeMath.encodeIntsCsv(effectiveHourlyUnlocks),
            lastUpdatedMs = nowMs
        )

        return AggregatedDayBundle(
            summary = summary,
            apps = appEntities,
            sessions = sortedSessions
        )
    }

    /**
     * Used only when raw UsageEvents have expired from the OS cache (>7–14 days)
     * while UsageStatsManager INTERVAL_DAILY still retains per-app totals.
     */
    fun buildFallbackDayBundle(
        dateIso: String,
        stats: List<FallbackAppStat>,
        userLaunchablePackages: Set<String>,
        appLabels: Map<String, String>,
        nowMs: Long
    ): AggregatedDayBundle {
        val zeroCsv = UsageRangeMath.encodeLongsCsv(LongArray(24))
        val apps = stats
            .filter { it.packageName in userLaunchablePackages && it.foregroundMs > 0L }
            .groupBy { it.packageName }
            .map { (pkg, entries) ->
                UsageDailyAppEntity(
                    dateIso = dateIso,
                    packageName = pkg,
                    appLabel = appLabels[pkg] ?: pkg,
                    foregroundMs = entries.sumOf { it.foregroundMs }.coerceAtLeast(0L),
                    launchCount = 0,
                    lastUsedAtMs = entries.maxOfOrNull { it.lastUsedAtMs } ?: 0L,
                    hourlyForegroundMsCsv = zeroCsv
                )
            }
            .sortedByDescending { it.foregroundMs }

        val summary = UsageDailySummaryEntity(
            dateIso = dateIso,
            totalForegroundMs = apps.sumOf { it.foregroundMs },
            unlockCount = 0,
            sessionCount = 0,
            longestSessionMs = 0L,
            uniqueAppsCount = apps.size,
            hourlyForegroundMsCsv = zeroCsv,
            hourlyUnlocksCsv = UsageRangeMath.encodeIntsCsv(IntArray(24)),
            lastUpdatedMs = nowMs
        )
        return AggregatedDayBundle(summary = summary, apps = apps, sessions = emptyList())
    }

    private fun distributeAcrossHours(
        startMs: Long,
        endMs: Long,
        boundaries: LongArray,
        hourlyOut: LongArray
    ) {
        var h = hourIndexFor(startMs, boundaries)
        while (h < 24) {
            val hStart = boundaries[h]
            val hEnd = boundaries[h + 1]
            if (startMs >= hEnd) {
                h++
                continue
            }
            if (endMs <= hStart) break
            val segStart = maxOf(startMs, hStart)
            val segEnd = minOf(endMs, hEnd)
            if (segEnd > segStart) {
                hourlyOut[h] += (segEnd - segStart)
            }
            if (endMs <= hEnd) break
            h++
        }
    }

    private fun hourIndexFor(timestampMs: Long, boundaries: LongArray): Int {
        for (h in 0 until 24) {
            if (timestampMs < boundaries[h + 1]) return h
        }
        return 23
    }
}
