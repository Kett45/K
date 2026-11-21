package com.example.util

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.Calendar
import java.util.Locale

data class DateKey(val year: Int, val month: Int, val day: Int) : Comparable<DateKey> {
    fun toIsoString(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun toMonthKey(): String = String.format(Locale.US, "%04d-%02d", year, month)

    fun quarterNumber(): Int = ((month - 1) / 3) + 1

    fun toQuarterKey(): String = String.format(Locale.US, "%04d-Q%d", year, quarterNumber())

    fun toYearKey(): String = String.format(Locale.US, "%04d", year)

    fun daysUntil(other: DateKey): Int {
        val msPerDay = 86_400_000L
        val diff = other.toCalendar().timeInMillis - this.toCalendar().timeInMillis
        return kotlin.math.round(diff.toDouble() / msPerDay.toDouble()).toInt()
    }

    fun toCalendar(): Calendar = Calendar.getInstance().apply {
        clear()
        set(year, month - 1, day, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }

    /** ISO day of week: 1 = Monday ... 5 = Friday, 6 = Saturday, 7 = Sunday */
    fun isoDayOfWeek(): Int {
        val dow = toCalendar().get(Calendar.DAY_OF_WEEK)
        return when (dow) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    fun isFriday(): Boolean = isoDayOfWeek() == 5

    fun plusDays(days: Int): DateKey {
        val cal = toCalendar()
        cal.add(Calendar.DAY_OF_MONTH, days)
        return fromCalendar(cal)
    }

    fun toIsoWeekKey(): String {
        val cal = toCalendar()
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.minimalDaysInFirstWeek = 4
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        val weekYear = if (month == 1 && week >= 52) {
            year - 1
        } else if (month == 12 && week == 1) {
            year + 1
        } else {
            year
        }
        return String.format(Locale.US, "%04d-W%02d", weekYear, week)
    }

    override fun compareTo(other: DateKey): Int {
        if (year != other.year) return year - other.year
        if (month != other.month) return month - other.month
        return day - other.day
    }

    companion object {
        fun today(): DateKey = fromCalendar(Calendar.getInstance())

        fun fromCalendar(cal: Calendar): DateKey = DateKey(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )

        fun parse(iso: String): DateKey {
            val parts = iso.split("-")
            if (parts.size != 3) return today()
            return DateKey(
                year = parts[0].toIntOrNull() ?: 2026,
                month = (parts[1].toIntOrNull() ?: 1).coerceIn(1, 12),
                day = (parts[2].toIntOrNull() ?: 1).coerceIn(1, 31)
            )
        }
    }
}

data class MonthKey(val year: Int, val month: Int) : Comparable<MonthKey> {
    fun toIsoString(): String = String.format(Locale.US, "%04d-%02d", year, month)

    fun plusMonths(delta: Int): MonthKey {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
            add(Calendar.MONTH, delta)
        }
        return MonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun daysInMonth(): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun firstDate(): DateKey = DateKey(year, month, 1)

    fun lastDate(): DateKey = DateKey(year, month, daysInMonth())

    fun allDates(): List<DateKey> = (1..daysInMonth()).map { DateKey(year, month, it) }

    override fun compareTo(other: MonthKey): Int {
        if (year != other.year) return year - other.year
        return month - other.month
    }

    companion object {
        fun current(): MonthKey {
            val t = DateKey.today()
            return MonthKey(t.year, t.month)
        }

        fun parse(iso: String): MonthKey {
            val parts = iso.split("-")
            if (parts.size != 2) return current()
            return MonthKey(
                year = parts[0].toIntOrNull() ?: 2026,
                month = (parts[1].toIntOrNull() ?: 12).coerceIn(1, 12)
            )
        }
    }
}

data class CalendarWeekRow(
    val weekKey: String,
    val weekNumber: Int,
    val days: List<DateKey>
)

object DateGridHelper {
    /**
     * Generates a clean 5 or 6 week calendar grid for [monthKey].
     * [startIsoDay]: 6 for Saturday, 1 for Monday.
     */
    fun buildMonthGrid(monthKey: MonthKey, startIsoDay: Int): List<CalendarWeekRow> {
        val firstDay = monthKey.firstDate()
        val firstIso = firstDay.isoDayOfWeek()
        val offset = ((firstIso - startIsoDay) + 7) % 7
        var cursor = firstDay.plusDays(-offset)

        val rows = mutableListOf<CalendarWeekRow>()
        val lastDay = monthKey.lastDate()
        while (rows.size < 6) {
            val weekDays = (0 until 7).map { cursor.plusDays(it) }
            // Pick Thursday/middle day in the row for consistent ISO week number
            val representative = weekDays.firstOrNull { it.isoDayOfWeek() == 4 } ?: weekDays[3]
            val wk = representative.toIsoWeekKey()
            val wkNum = wk.substringAfter("W").toIntOrNull() ?: 1
            rows.add(CalendarWeekRow(weekKey = wk, weekNumber = wkNum, days = weekDays))
            cursor = cursor.plusDays(7)
            if (cursor > lastDay && rows.size >= 5) break
        }
        return rows
    }

    /** Returns ordered ISO day-of-week list (1..7) starting from [startIsoDay] (6 = Sat, 1 = Mon). */
    fun orderedIsoDays(startIsoDay: Int): List<Int> {
        return (0 until 7).map { ((startIsoDay - 1 + it) % 7) + 1 }
    }

    /** Returns the 7 dates belonging to an ISO week key like "2026-W49", ordered from [startIsoDay] or Monday. */
    fun datesForWeekKey(weekKey: String, startIsoDay: Int = 1): List<DateKey> {
        val parts = weekKey.split("-W")
        val weekYear = parts.getOrNull(0)?.toIntOrNull() ?: DateKey.today().year
        val weekNum = parts.getOrNull(1)?.toIntOrNull() ?: 1

        // Find Jan 4 of weekYear (always in ISO week 1)
        val jan4 = DateKey(weekYear, 1, 4)
        val jan4IsoDow = jan4.isoDayOfWeek()
        val week1Monday = jan4.plusDays(-(jan4IsoDow - 1))
        val targetMonday = week1Monday.plusDays((weekNum - 1) * 7)
        val start = if (startIsoDay == 6) {
            // Shift back 2 days to Saturday so Friday sits neatly at end of Arabic week
            targetMonday.plusDays(-2)
        } else {
            targetMonday
        }
        return (0 until 7).map { start.plusDays(it) }
    }

    fun shiftWeekKey(weekKey: String, deltaWeeks: Int): String {
        val days = datesForWeekKey(weekKey, startIsoDay = 1)
        val shifted = days[3].plusDays(deltaWeeks * 7)
        return shifted.toIsoWeekKey()
    }

    fun weekNumberFromKey(weekKey: String): Int =
        weekKey.substringAfter("-W").toIntOrNull() ?: 1

    fun weekYearFromKey(weekKey: String): Int =
        weekKey.substringBefore("-W").toIntOrNull() ?: DateKey.today().year

    fun shiftQuarterKey(quarterKey: String, deltaQuarters: Int): String {
        val parts = quarterKey.split("-Q")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: DateKey.today().year
        val q = (parts.getOrNull(1)?.toIntOrNull() ?: DateKey.today().quarterNumber()).coerceIn(1, 4)
        val total = y * 4 + (q - 1) + deltaQuarters
        val newYear = Math.floorDiv(total, 4)
        val newQuarter = Math.floorMod(total, 4) + 1
        return String.format(Locale.US, "%04d-Q%d", newYear, newQuarter)
    }

    fun shiftYearKey(yearKey: String, deltaYears: Int): String {
        val y = yearKey.toIntOrNull() ?: DateKey.today().year
        return String.format(Locale.US, "%04d", y + deltaYears)
    }

    fun quarterNumberFromKey(quarterKey: String): Int =
        quarterKey.substringAfter("-Q").toIntOrNull()?.coerceIn(1, 4) ?: DateKey.today().quarterNumber()

    fun quarterYearFromKey(quarterKey: String): Int =
        quarterKey.substringBefore("-Q").toIntOrNull() ?: DateKey.today().year
}

fun formatTimeMinutes(minutes: Int): String {
    val safe = ((minutes % 1440) + 1440) % 1440
    val h = safe / 60
    val m = safe % 60
    return String.format(Locale.US, "%02d:%02d", h, m)
}

fun formatNumberClean(value: Double): String {
    return if (value % 1.0 == 0.0) value.toLong().toString()
    else String.format(Locale.US, "%.1f", value)
}

object MediaStorageHelper {
    fun copyUriToInternalFile(
        context: Context,
        sourceUri: Uri,
        subDir: String,
        prefix: String,
        defaultExtension: String
    ): String? {
        return try {
            val dir = File(context.filesDir, subDir).apply { if (!exists()) mkdirs() }
            val ext = context.contentResolver.getType(sourceUri)?.let { mime ->
                when {
                    mime.contains("png") -> "png"
                    mime.contains("webp") -> "webp"
                    mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                    mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
                    mime.contains("ogg") -> "ogg"
                    mime.contains("wav") -> "wav"
                    mime.contains("mp4") || mime.contains("m4a") || mime.contains("aac") -> "m4a"
                    else -> defaultExtension
                }
            } ?: defaultExtension
            val dest = File(dir, "${prefix}_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }
}
