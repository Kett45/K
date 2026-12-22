package com.example.util

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import java.io.File
import java.util.Calendar
import java.util.Locale

@Immutable
data class DateKey(val year: Int, val month: Int, val day: Int) : Comparable<DateKey> {

    @Transient
    val isoString: String = formatIsoDate(year, month, day)

    @Transient
    val monthKeyString: String = formatIsoMonth(year, month)

    @Transient
    val epochDay: Int = toEpochDay(year, month, day)

    fun toIsoString(): String = isoString

    fun toMonthKey(): String = monthKeyString

    fun quarterNumber(): Int = ((month - 1) / 3) + 1

    fun toQuarterKey(): String = "$year-Q${quarterNumber()}"

    fun toYearKey(): String = year.toString().padStart(4, '0')

    fun daysUntil(other: DateKey): Int = other.epochDay - this.epochDay

    /** ISO day of week: 1 = Monday ... 5 = Friday, 6 = Saturday, 7 = Sunday */
    fun isoDayOfWeek(): Int {
        // 1970-01-01 (epochDay 0) was a Thursday (ISO 4)
        return Math.floorMod(epochDay + 3, 7) + 1
    }

    fun isFriday(): Boolean = isoDayOfWeek() == 5

    fun plusDays(days: Int): DateKey {
        if (days == 0) return this
        return fromEpochDay(epochDay + days)
    }

    fun toIsoWeekKey(): String {
        // ISO 8601 week calculation using Thursday of the same ISO week (pure integer math, zero Calendar!)
        val thursdayEpoch = epochDay + (4 - isoDayOfWeek())
        val thursdayDate = fromEpochDay(thursdayEpoch)
        val weekYear = thursdayDate.year
        val jan1Epoch = toEpochDay(weekYear, 1, 1)
        val week = ((thursdayEpoch - jan1Epoch) / 7) + 1
        return formatIsoWeek(weekYear, week)
    }

    override fun compareTo(other: DateKey): Int {
        if (year != other.year) return year - other.year
        if (month != other.month) return month - other.month
        return day - other.day
    }

    companion object {
        private val localCalendar = object : ThreadLocal<Calendar>() {
            override fun initialValue(): Calendar = Calendar.getInstance()
        }

        fun today(): DateKey {
            val cal = localCalendar.get() ?: Calendar.getInstance()
            cal.timeInMillis = System.currentTimeMillis()
            return fromCalendar(cal)
        }

        fun fromCalendar(cal: Calendar): DateKey = DateKey(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )

        private val parseCache = object : LinkedHashMap<String, DateKey>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DateKey>?): Boolean =
                size > 512
        }

        private fun daysInMonth(year: Int, month: Int): Int = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if ((year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)) 29 else 28
            else -> 30
        }

        fun parseOrNull(iso: String): DateKey? {
            if (iso.isBlank()) return null
            synchronized(parseCache) {
                parseCache[iso]?.let { return it }
            }
            val parsed = if (iso.length == 10 && iso[4] == '-' && iso[7] == '-') {
                val y = parseFourDigits(iso, 0)
                val m = parseTwoDigits(iso, 5)
                val d = parseTwoDigits(iso, 8)
                if (y in 1..9999 && m in 1..12 && d in 1..31) {
                    val safeDay = d.coerceAtMost(daysInMonth(y, m))
                    DateKey(y, m, safeDay)
                } else {
                    null
                }
            } else {
                val parts = iso.split("-")
                if (parts.size != 3) {
                    null
                } else {
                    val y = parts[0].toIntOrNull()?.takeIf { it in 1..9999 }
                    val m = parts[1].toIntOrNull()?.coerceIn(1, 12)
                    val d = parts[2].toIntOrNull()?.coerceIn(1, 31)
                    if (y != null && m != null && d != null) {
                        DateKey(y, m, d.coerceAtMost(daysInMonth(y, m)))
                    } else {
                        null
                    }
                }
            } ?: return null
            synchronized(parseCache) {
                parseCache[iso] = parsed
            }
            return parsed
        }

        fun parse(iso: String): DateKey = parseOrNull(iso) ?: today()

        internal fun parseFourDigits(s: String, offset: Int): Int {
            val d0 = s[offset] - '0'
            val d1 = s[offset + 1] - '0'
            val d2 = s[offset + 2] - '0'
            val d3 = s[offset + 3] - '0'
            if (d0 !in 0..9 || d1 !in 0..9 || d2 !in 0..9 || d3 !in 0..9) return -1
            return d0 * 1000 + d1 * 100 + d2 * 10 + d3
        }

        internal fun parseTwoDigits(s: String, offset: Int): Int {
            val d0 = s[offset] - '0'
            val d1 = s[offset + 1] - '0'
            if (d0 !in 0..9 || d1 !in 0..9) return -1
            return d0 * 10 + d1
        }

        fun formatIsoDate(year: Int, month: Int, day: Int): String {
            val chars = CharArray(10)
            val y = year.coerceIn(0, 9999)
            chars[0] = ('0' + (y / 1000))
            chars[1] = ('0' + ((y / 100) % 10))
            chars[2] = ('0' + ((y / 10) % 10))
            chars[3] = ('0' + (y % 10))
            chars[4] = '-'
            val m = month.coerceIn(1, 12)
            chars[5] = ('0' + (m / 10))
            chars[6] = ('0' + (m % 10))
            chars[7] = '-'
            val d = day.coerceIn(1, 31)
            chars[8] = ('0' + (d / 10))
            chars[9] = ('0' + (d % 10))
            return String(chars)
        }

        fun formatIsoMonth(year: Int, month: Int): String {
            val chars = CharArray(7)
            val y = year.coerceIn(0, 9999)
            chars[0] = ('0' + (y / 1000))
            chars[1] = ('0' + ((y / 100) % 10))
            chars[2] = ('0' + ((y / 10) % 10))
            chars[3] = ('0' + (y % 10))
            chars[4] = '-'
            val m = month.coerceIn(1, 12)
            chars[5] = ('0' + (m / 10))
            chars[6] = ('0' + (m % 10))
            return String(chars)
        }

        private fun formatIsoWeek(weekYear: Int, week: Int): String {
            val chars = CharArray(8)
            val y = weekYear.coerceIn(0, 9999)
            chars[0] = ('0' + (y / 1000))
            chars[1] = ('0' + ((y / 100) % 10))
            chars[2] = ('0' + ((y / 10) % 10))
            chars[3] = ('0' + (y % 10))
            chars[4] = '-'
            chars[5] = 'W'
            val w = week.coerceIn(1, 53)
            chars[6] = ('0' + (w / 10))
            chars[7] = ('0' + (w % 10))
            return String(chars)
        }

        /** Howard Hinnant's O(1) civil-to-days algorithm (days since 1970-01-01). */
        fun toEpochDay(year: Int, month: Int, day: Int): Int {
            var y = year
            val m = month
            if (m <= 2) y -= 1
            val era = if (y >= 0) y / 400 else (y - 399) / 400
            val yoe = y - era * 400
            val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + day - 1
            val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
            return era * 146097 + doe - 719468
        }

        /** Howard Hinnant's O(1) days-to-civil algorithm. */
        fun fromEpochDay(epochDay: Int): DateKey {
            val z = epochDay + 719468
            val era = if (z >= 0) z / 146097 else (z - 146096) / 146097
            val doe = z - era * 146097
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
            var y = yoe + era * 400
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
            val mp = (5 * doy + 2) / 153
            val d = doy - (153 * mp + 2) / 5 + 1
            val m = mp + (if (mp < 10) 3 else -9)
            if (m <= 2) y += 1
            return DateKey(y, m, d)
        }
    }
}

@Immutable
data class MonthKey(val year: Int, val month: Int) : Comparable<MonthKey> {
    @Transient
    val isoString: String = DateKey.formatIsoMonth(year, month)

    fun toIsoString(): String = isoString

    fun plusMonths(delta: Int): MonthKey {
        if (delta == 0) return this
        val total = year * 12 + (month - 1) + delta
        val newYear = Math.floorDiv(total, 12)
        val newMonth = Math.floorMod(total, 12) + 1
        return MonthKey(newYear, newMonth)
    }

    fun daysInMonth(): Int {
        return when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if ((year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)) 29 else 28
            else -> 30
        }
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

        fun parseOrNull(iso: String): MonthKey? {
            if (iso.isBlank()) return null
            if (iso.length == 7 && iso[4] == '-') {
                val y = DateKey.parseFourDigits(iso, 0)
                val m = DateKey.parseTwoDigits(iso, 5)
                if (y in 1..9999 && m in 1..12) {
                    return MonthKey(y, m)
                }
            }
            val parts = iso.split("-")
            if (parts.size != 2) return null
            val y = parts[0].toIntOrNull()?.takeIf { it in 1..9999 } ?: return null
            val m = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
            return MonthKey(year = y, month = m)
        }

        fun parse(iso: String): MonthKey = parseOrNull(iso) ?: current()
    }
}

@Immutable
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

        val rows = ArrayList<CalendarWeekRow>(6)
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
        return "$newYear-Q$newQuarter"
    }

    fun shiftYearKey(yearKey: String, deltaYears: Int): String {
        val y = yearKey.toIntOrNull() ?: DateKey.today().year
        return (y + deltaYears).toString().padStart(4, '0')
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
    val chars = CharArray(5)
    chars[0] = ('0' + (h / 10))
    chars[1] = ('0' + (h % 10))
    chars[2] = ':'
    chars[3] = ('0' + (m / 10))
    chars[4] = ('0' + (m % 10))
    return String(chars)
}

/**
 * Formats minutes-of-day according to the device's system 12-hour / 24-hour clock preference.
 */
fun formatTimeMinutesForSystem(context: Context, minutes: Int, isArabic: Boolean): String {
    val safe = ((minutes % 1440) + 1440) % 1440
    val h24 = safe / 60
    val m = safe % 60
    if (android.text.format.DateFormat.is24HourFormat(context)) {
        return formatTimeMinutes(safe)
    }
    val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
    }
    val period = if (isArabic) {
        if (h24 < 12) "ص" else "م"
    } else {
        if (h24 < 12) "AM" else "PM"
    }
    return String.format(Locale.US, "%d:%02d %s", h12, m, period)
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
