package com.example.wellbeing

import androidx.compose.runtime.Immutable
import com.example.util.DateKey
import com.example.util.MonthKey
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class UsageBucketGranularity {
    DAILY,
    WEEKLY,
    MONTHLY
}

@Immutable
data class UsageDateRange(
    val startDate: DateKey,
    val endDate: DateKey
) {
    val dayCount: Int
        get() = (startDate.daysUntil(endDate) + 1).coerceAtLeast(1)

    val startIso: String get() = startDate.toIsoString()
    val endIso: String get() = endDate.toIsoString()

    fun contains(date: DateKey): Boolean = date >= startDate && date <= endDate

    /** Immediately preceding contiguous range with the exact same number of days. */
    fun previousEqualPeriod(): UsageDateRange {
        val len = dayCount
        val prevEnd = startDate.plusDays(-1)
        val prevStart = prevEnd.plusDays(-(len - 1))
        return UsageDateRange(prevStart, prevEnd)
    }

    /** Shifts the range backward (-1) or forward (+1) by its own length. */
    fun shiftByPeriod(direction: Int): UsageDateRange {
        val delta = dayCount * direction
        return UsageDateRange(startDate.plusDays(delta), endDate.plusDays(delta))
    }

    fun toDateList(): List<DateKey> {
        val count = dayCount
        return List(count) { idx -> startDate.plusDays(idx) }
    }

    fun toIsoList(): List<String> = toDateList().map { it.toIsoString() }

    /** Human-readable Arabic label describing exact selected dates or full month(s). */
    fun labelArabic(): String {
        if (startDate == endDate) {
            return "${startDate.day} ${UsageRangeMath.arabicMonthName(startDate.month)} ${startDate.year}"
        }
        val startsAtFirst = startDate.day == 1
        val endMonth = MonthKey(endDate.year, endDate.month)
        val endsAtLast = endDate.day == endMonth.daysInMonth()

        if (startsAtFirst && endsAtLast) {
            return if (startDate.year == endDate.year && startDate.month == endDate.month) {
                "${UsageRangeMath.arabicMonthName(startDate.month)} ${startDate.year}"
            } else if (startDate.year == endDate.year) {
                "${UsageRangeMath.arabicMonthName(startDate.month)} – ${UsageRangeMath.arabicMonthName(endDate.month)} ${startDate.year}"
            } else {
                "${UsageRangeMath.arabicMonthName(startDate.month)} ${startDate.year} – ${UsageRangeMath.arabicMonthName(endDate.month)} ${endDate.year}"
            }
        }
        return if (startDate.year == endDate.year && startDate.month == endDate.month) {
            "${startDate.day}–${endDate.day} ${UsageRangeMath.arabicMonthName(startDate.month)} ${startDate.year}"
        } else if (startDate.year == endDate.year) {
            "${startDate.day} ${UsageRangeMath.arabicMonthName(startDate.month)} – ${endDate.day} ${UsageRangeMath.arabicMonthName(endDate.month)} ${startDate.year}"
        } else {
            "${startDate.day} ${UsageRangeMath.arabicMonthName(startDate.month)} ${startDate.year} – ${endDate.day} ${UsageRangeMath.arabicMonthName(endDate.month)} ${endDate.year}"
        }
    }

    companion object {
        fun normalized(a: DateKey, b: DateKey): UsageDateRange {
            return if (a <= b) UsageDateRange(a, b) else UsageDateRange(b, a)
        }

        fun singleDay(date: DateKey): UsageDateRange = UsageDateRange(date, date)

        fun forMonth(monthKey: MonthKey): UsageDateRange =
            UsageDateRange(monthKey.firstDate(), monthKey.lastDate())

        fun forMonths(months: Collection<MonthKey>): UsageDateRange? {
            if (months.isEmpty()) return null
            val sorted = months.sorted()
            return UsageDateRange(sorted.first().firstDate(), sorted.last().lastDate())
        }

        fun defaultRecentDays(today: DateKey = DateKey.today(), days: Int = 7): UsageDateRange {
            val safeDays = days.coerceAtLeast(1)
            return UsageDateRange(today.plusDays(-(safeDays - 1)), today)
        }
    }
}

@Immutable
data class MonthWeekSlice(
    val weekIndexInMonth: Int,
    val labelArabic: String,
    val range: UsageDateRange
)

@Immutable
data class UsageChartBucket(
    val label: String,
    val startIso: String,
    val endIso: String,
    val totalForegroundMs: Long,
    val unlockCount: Int,
    val sessionCount: Int,
    val daysCovered: Int
)

@Immutable
data class UsageDelta(
    val diff: Long,
    val percentChange: Int?,
    val isIncrease: Boolean
)

object UsageRangeMath {

    private val ARABIC_MONTHS = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    private val ARABIC_DAYS_SHORT = arrayOf(
        "إث", "ثل", "أر", "خم", "جم", "سب", "أح"
    )

    private val ARABIC_DAYS_FULL = arrayOf(
        "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد"
    )

    fun arabicMonthName(month: Int): String =
        ARABIC_MONTHS[(month - 1).coerceIn(0, 11)]

    /** ISO day of week: 1 = Monday ... 7 = Sunday. */
    fun arabicDayShort(isoDow: Int): String =
        ARABIC_DAYS_SHORT[(isoDow - 1).coerceIn(0, 6)]

    fun arabicWeekdayFull(isoDow: Int): String =
        ARABIC_DAYS_FULL[(isoDow - 1).coerceIn(0, 6)]

    /**
     * Slices any month into selectable Arabic weeks (starting Saturday by default)
     * strictly clamped inside the chosen month so users can inspect e.g. "Week 2 of March".
     */
    fun weeksInMonth(monthKey: MonthKey, startIsoDay: Int = 6): List<MonthWeekSlice> {
        val monthFirst = monthKey.firstDate()
        val monthLast = monthKey.lastDate()
        val firstIso = monthFirst.isoDayOfWeek()
        val offset = ((firstIso - startIsoDay) + 7) % 7
        var cursor = monthFirst.plusDays(-offset)
        val result = mutableListOf<MonthWeekSlice>()
        var index = 1
        while (cursor <= monthLast) {
            val rawEnd = cursor.plusDays(6)
            val clampedStart = if (cursor < monthFirst) monthFirst else cursor
            val clampedEnd = if (rawEnd > monthLast) monthLast else rawEnd
            val range = UsageDateRange(clampedStart, clampedEnd)
            val label = "الأسبوع $index (${clampedStart.day}–${clampedEnd.day} ${arabicMonthName(monthKey.month)})"
            result.add(MonthWeekSlice(index, label, range))
            cursor = cursor.plusDays(7)
            index++
        }
        return result
    }

    fun bucketGranularity(dayCount: Int): UsageBucketGranularity = when {
        dayCount <= 35 -> UsageBucketGranularity.DAILY
        dayCount <= 120 -> UsageBucketGranularity.WEEKLY
        else -> UsageBucketGranularity.MONTHLY
    }

    /** Builds auto-bucketed chart data for any flexible range (days, weeks, or multi-month). */
    fun buildChartBuckets(
        range: UsageDateRange,
        summariesByDate: Map<String, UsageDailySummaryEntity>
    ): List<UsageChartBucket> {
        val dates = range.toDateList()
        return when (bucketGranularity(dates.size)) {
            UsageBucketGranularity.DAILY -> dates.map { date ->
                val iso = date.toIsoString()
                val s = summariesByDate[iso]
                val label = if (dates.size <= 7) {
                    "${arabicDayShort(date.isoDayOfWeek())}\n${date.day}"
                } else {
                    "${date.day}"
                }
                UsageChartBucket(
                    label = label,
                    startIso = iso,
                    endIso = iso,
                    totalForegroundMs = s?.totalForegroundMs ?: 0L,
                    unlockCount = s?.unlockCount ?: 0,
                    sessionCount = s?.sessionCount ?: 0,
                    daysCovered = if (s != null) 1 else 0
                )
            }

            UsageBucketGranularity.WEEKLY -> {
                dates.chunked(7).map { chunk ->
                    val start = chunk.first()
                    val end = chunk.last()
                    var totalMs = 0L
                    var unlocks = 0
                    var sessions = 0
                    var covered = 0
                    chunk.forEach { d ->
                        val s = summariesByDate[d.toIsoString()]
                        if (s != null) {
                            totalMs += s.totalForegroundMs
                            unlocks += s.unlockCount
                            sessions += s.sessionCount
                            covered++
                        }
                    }
                    val label = if (start.month == end.month) {
                        "${start.day}–${end.day}\n${arabicMonthName(start.month).take(3)}"
                    } else {
                        "${start.day}/${start.month}"
                    }
                    UsageChartBucket(
                        label = label,
                        startIso = start.toIsoString(),
                        endIso = end.toIsoString(),
                        totalForegroundMs = totalMs,
                        unlockCount = unlocks,
                        sessionCount = sessions,
                        daysCovered = covered
                    )
                }
            }

            UsageBucketGranularity.MONTHLY -> {
                val grouped = linkedMapOf<MonthKey, MutableList<DateKey>>()
                dates.forEach { d ->
                    val mk = MonthKey(d.year, d.month)
                    grouped.getOrPut(mk) { mutableListOf() }.add(d)
                }
                grouped.map { (mk, monthDates) ->
                    var totalMs = 0L
                    var unlocks = 0
                    var sessions = 0
                    var covered = 0
                    monthDates.forEach { d ->
                        val s = summariesByDate[d.toIsoString()]
                        if (s != null) {
                            totalMs += s.totalForegroundMs
                            unlocks += s.unlockCount
                            sessions += s.sessionCount
                            covered++
                        }
                    }
                    UsageChartBucket(
                        label = "${arabicMonthName(mk.month)}\n${mk.year % 100}",
                        startIso = monthDates.first().toIsoString(),
                        endIso = monthDates.last().toIsoString(),
                        totalForegroundMs = totalMs,
                        unlockCount = unlocks,
                        sessionCount = sessions,
                        daysCovered = covered
                    )
                }
            }
        }
    }

    fun calculateDelta(current: Long, previous: Long): UsageDelta {
        val diff = current - previous
        val percent = if (previous <= 0L) {
            null
        } else {
            (((diff.toDouble()) / previous.toDouble()) * 100.0).roundToInt()
        }
        return UsageDelta(
            diff = diff,
            percentChange = percent,
            isIncrease = diff >= 0L
        )
    }

    fun parseHourlyLongs(csv: String): LongArray {
        val out = LongArray(24)
        if (csv.isBlank()) return out
        val parts = csv.split(',')
        for (i in 0 until minOf(24, parts.size)) {
            out[i] = parts[i].trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        }
        return out
    }

    fun parseHourlyInts(csv: String): IntArray {
        val out = IntArray(24)
        if (csv.isBlank()) return out
        val parts = csv.split(',')
        for (i in 0 until minOf(24, parts.size)) {
            out[i] = parts[i].trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
        }
        return out
    }

    fun encodeLongsCsv(values: LongArray): String {
        val sb = StringBuilder(96)
        for (i in 0 until 24) {
            if (i > 0) sb.append(',')
            sb.append(values.getOrElse(i) { 0L }.coerceAtLeast(0L))
        }
        return sb.toString()
    }

    fun encodeIntsCsv(values: IntArray): String {
        val sb = StringBuilder(64)
        for (i in 0 until 24) {
            if (i > 0) sb.append(',')
            sb.append(values.getOrElse(i) { 0 }.coerceAtLeast(0))
        }
        return sb.toString()
    }

    fun formatDurationArabic(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
        val totalMinutes = totalSeconds / 60L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes > 0L -> "${hours} س ${minutes} د"
            hours > 0L -> "${hours} س"
            totalMinutes > 0L -> "${totalMinutes} د"
            totalSeconds > 0L -> "${totalSeconds} ث"
            else -> "0 د"
        }
    }

    fun formatDurationCompact(ms: Long): String {
        val absMs = abs(ms)
        val totalMinutes = absMs / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours >= 10L -> "${hours}س"
            hours > 0L && minutes > 0L -> "${hours}س ${minutes}د"
            hours > 0L -> "${hours}س"
            totalMinutes > 0L -> "${totalMinutes}د"
            absMs >= 1000L -> "${absMs / 1000L}ث"
            else -> "0د"
        }
    }

    fun formatClockArabic(timestampMs: Long): String {
        if (timestampMs <= 0L) return "—"
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        val period = if (h24 < 12) "ص" else "م"
        return String.format(Locale.US, "%d:%02d %s", h12, m, period)
    }

    fun formatRelativeTimeArabic(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return "غير معروف"
        val diffMs = (nowMs - timestampMs).coerceAtLeast(0L)
        val mins = diffMs / 60_000L
        val hours = mins / 60L
        val days = hours / 24L
        return when {
            mins < 1L -> "الآن"
            mins < 60L -> "منذ $mins د"
            hours < 24L -> "منذ $hours س"
            days == 1L -> "أمس"
            days < 30L -> "منذ $days يوم"
            else -> formatClockDateArabic(timestampMs)
        }
    }

    fun formatClockDateArabic(timestampMs: Long): String {
        if (timestampMs <= 0L) return "—"
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = cal.get(Calendar.MONTH) + 1
        return "$day ${arabicMonthName(month)}"
    }
}
