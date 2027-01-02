package com.example.wellbeing

import androidx.compose.runtime.Immutable
import com.example.data.AppSettings
import com.example.util.DateKey
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class SleepNightStatus(val labelAr: String) {
    OPTIMAL("مثالي"),
    GOOD("مناسب"),
    SHORT("نوم قصير"),
    LATE_SCREEN("سهر")
}

@Immutable
data class SleepNightRecord(
    val wakeDateIso: String,
    val wakeDateLabel: String,
    val bedtimeMs: Long,
    val wakeTimeMs: Long,
    val bedtimeMinutesOfDay: Int,
    val wakeMinutesOfDay: Int,
    val estimatedDurationMs: Long,
    val targetDurationMs: Long,
    val targetBedtimeMinutes: Int,
    val targetWakeMinutes: Int,
    /** Positive = slept later than target, Negative = slept earlier than target */
    val bedtimeDeviationMinutes: Int,
    /** Screen usage between target bedtime and wake time */
    val lateNightScreenMs: Long,
    val qualityScore: Int,
    val status: SleepNightStatus,
    val isFromSessions: Boolean
)

@Immutable
data class SleepAnalyticsSummary(
    val nights: List<SleepNightRecord> = emptyList(),
    val averageDurationMs: Long = 0L,
    val previousAverageDurationMs: Long = 0L,
    val durationDelta: UsageDelta = UsageDelta(0L, null, true),
    val targetDurationMs: Long = 7L * 60L * 60L * 1000L + 30L * 60L * 1000L,
    val defaultBedtimeMinutes: Int = 23 * 60,
    val defaultWakeMinutes: Int = 6 * 60 + 30,
    val avgBedtimeMinutes: Int? = null,
    val avgWakeMinutes: Int? = null,
    val consistencyScore: Int = 0,
    val totalLateNightScreenMs: Long = 0L,
    val avgLateNightScreenMs: Long = 0L,
    val nightsOnSchedule: Int = 0,
    val longestSleepMs: Long = 0L,
    val shortestSleepMs: Long = 0L,
    val insightArabic: String = ""
)

/**
 * Pure Kotlin sleep analyzer inferring nightly rest windows strictly from real
 * chronological screen sessions (or hourly screen-activity fallback for older dates)
 * compared against the user's configured sleep/wake schedule in Settings.
 */
object SleepAnalyticsMath {

    private const val MIN_SLEEP_GAP_MS = 2L * 60L * 60L * 1000L  // 2 hours minimum rest gap
    private const val MAX_SLEEP_GAP_MS = 15L * 60L * 60L * 1000L // ignore multi-day powered-off gaps
    private const val MINUTE_MS = 60_000L
    private const val HOUR_MS = 3_600_000L

    fun targetDurationMinutes(sleepMin: Int, wakeMin: Int): Int {
        val s = ((sleepMin % 1440) + 1440) % 1440
        val w = ((wakeMin % 1440) + 1440) % 1440
        val diff = if (w > s) w - s else (1440 - s) + w
        return diff.coerceIn(180, 780)
    }

    fun analyzeRange(
        range: UsageDateRange,
        sessions: List<UsageSessionEntity>,
        summariesByDate: Map<String, UsageDailySummaryEntity>,
        settings: AppSettings,
        previousAverageMs: Long = 0L
    ): SleepAnalyticsSummary {
        val defaultSleep = settings.defaultSleepMinutes
        val defaultWake = settings.defaultWakeMinutes
        val defaultTargetMs = targetDurationMinutes(defaultSleep, defaultWake) * MINUTE_MS
        val today = DateKey.today()
        val nowMs = System.currentTimeMillis()

        val sortedSessions = sessions.sortedBy { it.startTimeMs }
        val nights = mutableListOf<SleepNightRecord>()

        for (wakeDate in range.toDateList()) {
            if (wakeDate > today) continue
            val prevDate = wakeDate.plusDays(-1)
            val isoDow = wakeDate.isoDayOfWeek()
            val sched = if (settings.differentSleepPerDay) settings.perDaySleep[isoDow] else null
            val targetSleepMin = sched?.sleepMinutes ?: defaultSleep
            val targetWakeMin = sched?.wakeMinutes ?: defaultWake
            val targetDurMs = targetDurationMinutes(targetSleepMin, targetWakeMin) * MINUTE_MS

            // Window: 18:00 previous evening -> 13:00 target morning
            val windowStartMs = millisAt(prevDate, 18, 0)
            val rawWindowEndMs = millisAt(wakeDate, 13, 0)
            val windowEndMs = minOf(rawWindowEndMs, nowMs)
            if (windowEndMs <= windowStartMs + MIN_SLEEP_GAP_MS) continue

            val nightSessions = sortedSessions.filter {
                it.endTimeMs > windowStartMs && it.startTimeMs < windowEndMs
            }

            // Compute late-night screen time (between configured target bedtime and wake time)
            val targetBedtimeMs = if (targetSleepMin >= 12 * 60) {
                millisAt(prevDate, targetSleepMin / 60, targetSleepMin % 60)
            } else {
                millisAt(wakeDate, targetSleepMin / 60, targetSleepMin % 60)
            }
            val targetWakeMs = millisAt(wakeDate, targetWakeMin / 60, targetWakeMin % 60)

            var bedtimeMs: Long? = null
            var wakeTimeMs: Long? = null
            var isFromSessions = false
            var lateScreenMs = 0L

            if (nightSessions.size >= 2) {
                // Find the longest continuous screen-off gap inside the overnight window
                var bestGapMs = 0L
                var bestBedMs = 0L
                var bestWakeMs = 0L
                for (i in 0 until nightSessions.size - 1) {
                    val endPrev = nightSessions[i].endTimeMs.coerceIn(windowStartMs, windowEndMs)
                    val startNext = nightSessions[i + 1].startTimeMs.coerceIn(windowStartMs, windowEndMs)
                    val gap = startNext - endPrev
                    if (gap in MIN_SLEEP_GAP_MS..MAX_SLEEP_GAP_MS && gap > bestGapMs) {
                        bestGapMs = gap
                        bestBedMs = endPrev
                        bestWakeMs = startNext
                    }
                }
                if (bestGapMs >= MIN_SLEEP_GAP_MS) {
                    bedtimeMs = bestBedMs
                    wakeTimeMs = bestWakeMs
                    isFromSessions = true
                }

                // Exact late-night screen usage past configured target bedtime
                for (s in nightSessions) {
                    val ovStart = maxOf(s.startTimeMs, targetBedtimeMs)
                    val ovEnd = minOf(s.endTimeMs, maxOf(targetWakeMs, targetBedtimeMs + HOUR_MS))
                    if (ovEnd > ovStart) {
                        lateScreenMs += (ovEnd - ovStart)
                    }
                }
            }

            // Graceful hourly fallback if sessions expired (>7–14 days) or sparse
            if (bedtimeMs == null || wakeTimeMs == null) {
                val prevSummary = summariesByDate[prevDate.toIsoString()]
                val wakeSummary = summariesByDate[wakeDate.toIsoString()]
                if (prevSummary != null || wakeSummary != null) {
                    val prevHours = UsageRangeMath.parseHourlyLongs(prevSummary?.hourlyForegroundMsCsv.orEmpty())
                    val wakeHours = UsageRangeMath.parseHourlyLongs(wakeSummary?.hourlyForegroundMsCsv.orEmpty())

                    // Timeline of 19 hours: prevDate 18..23 (idx 0..5), wakeDate 0..12 (idx 6..18)
                    val activeFlags = BooleanArray(19) { idx ->
                        val ms = if (idx < 6) prevHours[18 + idx] else wakeHours[idx - 6]
                        ms >= 60_000L // at least 1 minute of screen usage in that hour
                    }

                    // Compute late-night screen usage from hourly totals too
                    for (idx in 0 until 19) {
                        val slotStartMs = windowStartMs + idx * HOUR_MS
                        val slotEndMs = slotStartMs + HOUR_MS
                        if (slotEndMs > targetBedtimeMs && slotStartMs < targetWakeMs) {
                            val ms = if (idx < 6) prevHours[18 + idx] else wakeHours[idx - 6]
                            lateScreenMs += ms
                        }
                    }

                    var bestRunStart = -1
                    var bestRunLen = 0
                    var curStart = -1
                    var curLen = 0
                    for (idx in activeFlags.indices) {
                        if (!activeFlags[idx]) {
                            if (curStart == -1) {
                                curStart = idx
                                curLen = 1
                            } else {
                                curLen++
                            }
                            if (curLen > bestRunLen) {
                                bestRunLen = curLen
                                bestRunStart = curStart
                            }
                        } else {
                            curStart = -1
                            curLen = 0
                        }
                    }

                    val hasAnySignal = activeFlags.any { it }
                    if (hasAnySignal && bestRunLen in 3..14) {
                        bedtimeMs = windowStartMs + bestRunStart * HOUR_MS
                        wakeTimeMs = minOf(windowStartMs + (bestRunStart + bestRunLen) * HOUR_MS, nowMs)
                        isFromSessions = false
                    }
                }
            }

            if (bedtimeMs != null && wakeTimeMs != null && wakeTimeMs > bedtimeMs) {
                val estDuration = (wakeTimeMs - bedtimeMs).coerceAtMost(MAX_SLEEP_GAP_MS)
                val bedMin = minutesOfDay(bedtimeMs)
                val wakeMin = minutesOfDay(wakeTimeMs)
                val devMin = circularMinuteDiff(bedMin, targetSleepMin)
                val score = computeNightScore(estDuration, targetDurMs, devMin, lateScreenMs)
                val status = classifyNight(estDuration, targetDurMs, devMin, lateScreenMs)

                nights.add(
                    SleepNightRecord(
                        wakeDateIso = wakeDate.toIsoString(),
                        wakeDateLabel = "${UsageRangeMath.arabicWeekdayFull(isoDow)} ${wakeDate.day} ${UsageRangeMath.arabicMonthName(wakeDate.month)}",
                        bedtimeMs = bedtimeMs,
                        wakeTimeMs = wakeTimeMs,
                        bedtimeMinutesOfDay = bedMin,
                        wakeMinutesOfDay = wakeMin,
                        estimatedDurationMs = estDuration,
                        targetDurationMs = targetDurMs,
                        targetBedtimeMinutes = targetSleepMin,
                        targetWakeMinutes = targetWakeMin,
                        bedtimeDeviationMinutes = devMin,
                        lateNightScreenMs = lateScreenMs,
                        qualityScore = score,
                        status = status,
                        isFromSessions = isFromSessions
                    )
                )
            }
        }

        if (nights.isEmpty()) {
            return SleepAnalyticsSummary(
                nights = emptyList(),
                targetDurationMs = defaultTargetMs,
                defaultBedtimeMinutes = defaultSleep,
                defaultWakeMinutes = defaultWake,
                insightArabic = "لم تتوفر بيانات كافية لحساب النوم في هذه الفترة بعد. تأكد من تفعيل إذن الاستخدام وتحديث التحليلات."
            )
        }

        val avgDurationMs = nights.sumOf { it.estimatedDurationMs } / nights.size
        val delta = UsageRangeMath.calculateDelta(avgDurationMs, previousAverageMs)
        val avgBedMin = circularMeanMinutes(nights.map { it.bedtimeMinutesOfDay })
        val avgWakeMin = circularMeanMinutes(nights.map { it.wakeMinutesOfDay })
        val consistency = computeConsistencyScore(nights.map { it.bedtimeMinutesOfDay })
        val totalLate = nights.sumOf { it.lateNightScreenMs }
        val avgLate = totalLate / nights.size
        val onSchedule = nights.count { abs(it.bedtimeDeviationMinutes) <= 45 && it.estimatedDurationMs >= (it.targetDurationMs * 0.85).toLong() }
        val longest = nights.maxOf { it.estimatedDurationMs }
        val shortest = nights.minOf { it.estimatedDurationMs }

        val insight = buildInsightArabic(
            avgDurationMs = avgDurationMs,
            targetDurationMs = defaultTargetMs,
            consistency = consistency,
            avgLateMs = avgLate,
            nightsOnSchedule = onSchedule,
            totalNights = nights.size
        )

        return SleepAnalyticsSummary(
            nights = nights.sortedByDescending { it.wakeDateIso },
            averageDurationMs = avgDurationMs,
            previousAverageDurationMs = previousAverageMs,
            durationDelta = delta,
            targetDurationMs = defaultTargetMs,
            defaultBedtimeMinutes = defaultSleep,
            defaultWakeMinutes = defaultWake,
            avgBedtimeMinutes = avgBedMin,
            avgWakeMinutes = avgWakeMin,
            consistencyScore = consistency,
            totalLateNightScreenMs = totalLate,
            avgLateNightScreenMs = avgLate,
            nightsOnSchedule = onSchedule,
            longestSleepMs = longest,
            shortestSleepMs = shortest,
            insightArabic = insight
        )
    }

    private fun computeNightScore(
        estimatedMs: Long,
        targetMs: Long,
        bedtimeDevMin: Int,
        lateScreenMs: Long
    ): Int {
        val ratio = (estimatedMs.toDouble() / targetMs.coerceAtLeast(HOUR_MS).toDouble()).coerceIn(0.0, 1.35)
        val durationPts = when {
            ratio in 0.90..1.15 -> 50.0
            ratio < 0.90 -> (ratio / 0.90) * 50.0
            else -> (50.0 - (ratio - 1.15) * 60.0).coerceAtLeast(28.0)
        }
        val absDev = abs(bedtimeDevMin)
        val timingPts = (30.0 - (absDev / 6.0)).coerceIn(0.0, 30.0)
        val lateMins = lateScreenMs / MINUTE_MS
        val latePts = (20.0 - (lateMins / 4.0)).coerceIn(0.0, 20.0)
        return (durationPts + timingPts + latePts).roundToInt().coerceIn(0, 100)
    }

    private fun classifyNight(
        estimatedMs: Long,
        targetMs: Long,
        bedtimeDevMin: Int,
        lateScreenMs: Long
    ): SleepNightStatus {
        val lateMins = lateScreenMs / MINUTE_MS
        return when {
            lateMins >= 45 || bedtimeDevMin >= 75 -> SleepNightStatus.LATE_SCREEN
            estimatedMs < (targetMs * 0.78).toLong() -> SleepNightStatus.SHORT
            abs(bedtimeDevMin) <= 35 && estimatedMs >= (targetMs * 0.90).toLong() -> SleepNightStatus.OPTIMAL
            else -> SleepNightStatus.GOOD
        }
    }

    /** Shortest signed difference (actual - target) in minutes within [-720, +720]. */
    fun circularMinuteDiff(actualMin: Int, targetMin: Int): Int {
        var diff = ((actualMin - targetMin) % 1440 + 1440) % 1440
        if (diff > 720) diff -= 1440
        return diff
    }

    fun circularMeanMinutes(values: List<Int>): Int {
        if (values.isEmpty()) return 0
        var sumSin = 0.0
        var sumCos = 0.0
        for (m in values) {
            val angle = (m / 1440.0) * 2.0 * Math.PI
            sumSin += sin(angle)
            sumCos += cos(angle)
        }
        var avgAngle = atan2(sumSin / values.size, sumCos / values.size)
        if (avgAngle < 0) avgAngle += 2.0 * Math.PI
        return (((avgAngle / (2.0 * Math.PI)) * 1440.0).roundToInt()) % 1440
    }

    private fun computeConsistencyScore(bedtimes: List<Int>): Int {
        if (bedtimes.size <= 1) return 100
        val mean = circularMeanMinutes(bedtimes)
        val sqSum = bedtimes.sumOf {
            val d = circularMinuteDiff(it, mean).toDouble()
            d * d
        }
        val stdDevMin = sqrt(sqSum / bedtimes.size)
        // 0 min spread = 100%, 150 min spread = ~25%
        return (100.0 - stdDevMin * 0.5).roundToInt().coerceIn(15, 100)
    }

    private fun buildInsightArabic(
        avgDurationMs: Long,
        targetDurationMs: Long,
        consistency: Int,
        avgLateMs: Long,
        nightsOnSchedule: Int,
        totalNights: Int
    ): String {
        val lateMins = avgLateMs / MINUTE_MS
        return when {
            lateMins >= 40 ->
                "معدل استخدام الهاتف بعد موعد النوم مرتفع (${lateMins} د/ليلة). حاول تفعيل وضع الهدوء قبل النوم بـ 30 دقيقة."
            avgDurationMs < (targetDurationMs * 0.82).toLong() ->
                "متوسط نومك أقل من هدفك بـ ${UsageRangeMath.formatDurationArabic(targetDurationMs - avgDurationMs)}. تقليل الشاشة مساءً يساعد على نوم أعمق."
            consistency < 65 ->
                "أوقات نومك متقلبة هذا الأسبوع (انتظام $consistency%). تثبيت موعد النوم يحسّن التركيز صباحاً."
            nightsOnSchedule >= totalNights ->
                "أداء ممتاز! التزمت بموعد نومك في جميع الليالي المسجلة ($nightsOnSchedule/$totalNights)."
            else ->
                "توازن جيد — التزمت بجدول النوم في $nightsOnSchedule من أصل $totalNights ليالٍ بنسبة انتظام $consistency%."
        }
    }

    fun formatMinutesClockArabic(minutesOfDay: Int): String {
        val m = ((minutesOfDay % 1440) + 1440) % 1440
        val h24 = m / 60
        val min = m % 60
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        val period = if (h24 < 12) "ص" else "م"
        return String.format(Locale.US, "%d:%02d %s", h12, min, period)
    }

    fun formatDeviationArabic(devMinutes: Int): String = when {
        abs(devMinutes) <= 15 -> "في الموعد"
        devMinutes > 0 -> "متأخر ${formatShortMinutes(devMinutes)}"
        else -> "مبكر ${formatShortMinutes(-devMinutes)}"
    }

    private fun formatShortMinutes(mins: Int): String {
        val h = mins / 60
        val m = mins % 60
        return when {
            h > 0 && m > 0 -> "$h س $m د"
            h > 0 -> "$h س"
            else -> "$m د"
        }
    }

    private fun millisAt(date: DateKey, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance().apply {
            clear()
            set(date.year, date.month - 1, date.day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun minutesOfDay(timestampMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }
}
