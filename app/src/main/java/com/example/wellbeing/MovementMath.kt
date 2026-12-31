package com.example.wellbeing

import androidx.compose.runtime.Immutable
import com.example.util.DateKey
import com.example.util.MonthKey
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
data class MovementStepDeltaResult(
    val deltaSteps: Int,
    val didReboot: Boolean,
    val isFirstSample: Boolean
)

@Immutable
data class WalkingPhoneSessionResult(
    val steps: Int,
    val durationMs: Long,
    val distanceMeters: Double
)

@Immutable
data class MovementChartBucket(
    val label: String,
    val startIso: String,
    val endIso: String,
    val steps: Int,
    val distanceMeters: Double,
    val walkingDurationMs: Long,
    val phoneWhileWalkingMs: Long,
    val daysCovered: Int
)

/**
 * Pure Kotlin math utilities for Phase 2 Movement Analytics.
 * Free of Android framework imports so it is directly unit-testable on the JVM.
 */
object MovementMath {
    const val DEFAULT_STRIDE_METERS = 0.76f
    const val MIN_STRIDE_METERS = 0.45f
    const val MAX_STRIDE_METERS = 1.15f
    const val DEFAULT_CADENCE_STEPS_PER_MIN = 100.0
    const val MAX_REASONABLE_DELTA_STEPS = 100_000
    const val MIN_WALKING_PHONE_STEPS = 8
    const val MIN_INTERMITTENT_WALKING_STEPS = 12
    const val MIN_WALKING_PHONE_SESSION_MS = 10_000L
    const val MAX_WALKING_PHONE_SESSION_MS = 2L * 60L * 60L * 1000L // 2 hours safety cap

    /**
     * Computes real step delta between two TYPE_STEP_COUNTER readings since device boot.
     * - First snapshot establishes a clean baseline (returns 0 steps so pre-install steps aren't faked).
     * - Device reboot (current < previous) counts new steps accumulated since reboot.
     */
    fun computeStepDelta(previousRawCounter: Long?, currentRawCounter: Long): MovementStepDeltaResult {
        val safeCurrent = currentRawCounter.coerceAtLeast(0L)
        if (previousRawCounter == null || previousRawCounter < 0L) {
            return MovementStepDeltaResult(
                deltaSteps = 0,
                didReboot = false,
                isFirstSample = true
            )
        }
        return if (safeCurrent < previousRawCounter) {
            val rebootSteps = safeCurrent.coerceAtMost(MAX_REASONABLE_DELTA_STEPS.toLong()).toInt()
            MovementStepDeltaResult(
                deltaSteps = rebootSteps,
                didReboot = true,
                isFirstSample = false
            )
        } else {
            val rawDelta = safeCurrent - previousRawCounter
            val guarded = rawDelta.coerceIn(0L, MAX_REASONABLE_DELTA_STEPS.toLong()).toInt()
            MovementStepDeltaResult(
                deltaSteps = guarded,
                didReboot = false,
                isFirstSample = false
            )
        }
    }

    fun clampStrideMeters(strideMeters: Float): Float =
        strideMeters.coerceIn(MIN_STRIDE_METERS, MAX_STRIDE_METERS)

    fun estimateDistanceMeters(steps: Int, strideMeters: Float): Double {
        if (steps <= 0) return 0.0
        return steps.toDouble() * clampStrideMeters(strideMeters).toDouble()
    }

    fun estimateWalkingDurationMs(
        steps: Int,
        cadenceStepsPerMin: Double = DEFAULT_CADENCE_STEPS_PER_MIN
    ): Long {
        if (steps <= 0 || cadenceStepsPerMin <= 0.0) return 0L
        val minutes = steps.toDouble() / cadenceStepsPerMin
        return (minutes * 60_000.0).toLong().coerceAtLeast(0L)
    }

    /**
     * Evaluates a screen-on -> screen-off interval using hardware step snapshots.
     * Filters out fidgeting and avoids counting long stationary reading sessions as walking time.
     */
    fun evaluateScreenSessionWalking(
        startBootCounter: Long,
        endBootCounter: Long,
        startTimeMs: Long,
        endTimeMs: Long,
        strideMeters: Float
    ): WalkingPhoneSessionResult? {
        if (startBootCounter < 0L || endBootCounter < startBootCounter) return null
        val durationMs = endTimeMs - startTimeMs
        if (durationMs < MIN_WALKING_PHONE_SESSION_MS || durationMs > MAX_WALKING_PHONE_SESSION_MS) {
            return null
        }
        val deltaLong = endBootCounter - startBootCounter
        if (deltaLong < MIN_WALKING_PHONE_STEPS || deltaLong > MAX_REASONABLE_DELTA_STEPS) {
            return null
        }
        val steps = deltaLong.toInt()
        val durationMinutes = durationMs.toDouble() / 60_000.0
        val cadence = if (durationMinutes > 0.0) steps.toDouble() / durationMinutes else 0.0

        val effectiveDurationMs = when {
            cadence in 20.0..220.0 -> durationMs
            steps >= MIN_INTERMITTENT_WALKING_STEPS -> minOf(durationMs, estimateWalkingDurationMs(steps))
            else -> return null
        }

        if (effectiveDurationMs < 5_000L) return null
        return WalkingPhoneSessionResult(
            steps = steps,
            durationMs = effectiveDurationMs,
            distanceMeters = estimateDistanceMeters(steps, strideMeters)
        )
    }

    fun buildChartBuckets(
        range: UsageDateRange,
        summariesByDate: Map<String, MovementDailySummaryEntity>
    ): List<MovementChartBucket> {
        val dates = range.toDateList()
        return when (UsageRangeMath.bucketGranularity(dates.size)) {
            UsageBucketGranularity.DAILY -> dates.map { date ->
                val iso = date.toIsoString()
                val s = summariesByDate[iso]
                val label = if (dates.size <= 7) {
                    "${UsageRangeMath.arabicDayShort(date.isoDayOfWeek())}\n${date.day}"
                } else {
                    "${date.day}"
                }
                MovementChartBucket(
                    label = label,
                    startIso = iso,
                    endIso = iso,
                    steps = s?.steps ?: 0,
                    distanceMeters = s?.estimatedDistanceMeters ?: 0.0,
                    walkingDurationMs = s?.walkingDurationMs ?: 0L,
                    phoneWhileWalkingMs = s?.phoneWhileWalkingMs ?: 0L,
                    daysCovered = if (s != null) 1 else 0
                )
            }

            UsageBucketGranularity.WEEKLY -> dates.chunked(7).map { chunk ->
                val start = chunk.first()
                val end = chunk.last()
                var steps = 0
                var distance = 0.0
                var walkMs = 0L
                var phoneWalkMs = 0L
                var covered = 0
                chunk.forEach { d ->
                    val s = summariesByDate[d.toIsoString()]
                    if (s != null) {
                        steps += s.steps
                        distance += s.estimatedDistanceMeters
                        walkMs += s.walkingDurationMs
                        phoneWalkMs += s.phoneWhileWalkingMs
                        covered++
                    }
                }
                val label = if (start.month == end.month) {
                    "${start.day}–${end.day}\n${UsageRangeMath.arabicMonthName(start.month).take(3)}"
                } else {
                    "${start.day}/${start.month}"
                }
                MovementChartBucket(
                    label = label,
                    startIso = start.toIsoString(),
                    endIso = end.toIsoString(),
                    steps = steps,
                    distanceMeters = distance,
                    walkingDurationMs = walkMs,
                    phoneWhileWalkingMs = phoneWalkMs,
                    daysCovered = covered
                )
            }

            UsageBucketGranularity.MONTHLY -> {
                val grouped = linkedMapOf<MonthKey, MutableList<DateKey>>()
                dates.forEach { d ->
                    grouped.getOrPut(MonthKey(d.year, d.month)) { mutableListOf() }.add(d)
                }
                grouped.map { (mk, monthDates) ->
                    var steps = 0
                    var distance = 0.0
                    var walkMs = 0L
                    var phoneWalkMs = 0L
                    var covered = 0
                    monthDates.forEach { d ->
                        val s = summariesByDate[d.toIsoString()]
                        if (s != null) {
                            steps += s.steps
                            distance += s.estimatedDistanceMeters
                            walkMs += s.walkingDurationMs
                            phoneWalkMs += s.phoneWhileWalkingMs
                            covered++
                        }
                    }
                    MovementChartBucket(
                        label = "${UsageRangeMath.arabicMonthName(mk.month)}\n${mk.year % 100}",
                        startIso = monthDates.first().toIsoString(),
                        endIso = monthDates.last().toIsoString(),
                        steps = steps,
                        distanceMeters = distance,
                        walkingDurationMs = walkMs,
                        phoneWhileWalkingMs = phoneWalkMs,
                        daysCovered = covered
                    )
                }
            }
        }
    }

    fun formatStepsArabic(steps: Int): String {
        val safe = steps.coerceAtLeast(0)
        return String.format(Locale.US, "%,d", safe)
    }

    fun formatDistanceArabic(meters: Double): String {
        val safe = meters.coerceAtLeast(0.0)
        return if (safe >= 1000.0) {
            String.format(Locale.US, "%.2f كم", safe / 1000.0)
        } else {
            "${safe.roundToInt()} م"
        }
    }

    fun formatStrideCm(strideMeters: Float): String {
        val cm = (clampStrideMeters(strideMeters) * 100f).roundToInt()
        return "$cm سم"
    }
}
