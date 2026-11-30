package com.example.clock

import com.example.data.AppLanguage
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

data class WorldCitySpec(
    val cityKey: String,
    val nameAr: String,
    val nameDe: String,
    val countryAr: String,
    val countryDe: String,
    val timeZoneId: String
)

data class WorldCitySnapshot(
    val time24h: String,
    val isDaytime: Boolean,
    val dayDelta: Int, // -1 = yesterday, 0 = today, 1 = tomorrow
    val relativeHoursLabel: String, // e.g. "+2h", "-5h", "+5.5h", "0h"
    val utcOffsetLabel: String // e.g. "UTC+2", "UTC+5:30"
)

object WorldCityCatalog {

    val cities: List<WorldCitySpec> = listOf(
        // Arab World & Middle East
        WorldCitySpec("cairo", "القاهرة", "Kairo", "مصر", "Ägypten", "Africa/Cairo"),
        WorldCitySpec("alexandria", "الإسكندرية", "Alexandria", "مصر", "Ägypten", "Africa/Cairo"),
        WorldCitySpec("riyadh", "الرياض", "Riad", "السعودية", "Saudi-Arabien", "Asia/Riyadh"),
        WorldCitySpec("makkah", "مكة المكرمة", "Mekka", "السعودية", "Saudi-Arabien", "Asia/Riyadh"),
        WorldCitySpec("madinah", "المدينة المنورة", "Medina", "السعودية", "Saudi-Arabien", "Asia/Riyadh"),
        WorldCitySpec("jeddah", "جدة", "Dschidda", "السعودية", "Saudi-Arabien", "Asia/Riyadh"),
        WorldCitySpec("dubai", "دبي", "Dubai", "الإمارات", "VAE", "Asia/Dubai"),
        WorldCitySpec("abudhabi", "أبوظبي", "Abu Dhabi", "الإمارات", "VAE", "Asia/Dubai"),
        WorldCitySpec("doha", "الدوحة", "Doha", "قطر", "Katar", "Asia/Qatar"),
        WorldCitySpec("kuwait", "الكويت", "Kuwait-Stadt", "الكويت", "Kuwait", "Asia/Kuwait"),
        WorldCitySpec("manama", "المنامة", "Manama", "البحرين", "Bahrain", "Asia/Bahrain"),
        WorldCitySpec("muscat", "مسقط", "Maskat", "عُمان", "Oman", "Asia/Muscat"),
        WorldCitySpec("amman", "عمّان", "Amman", "الأردن", "Jordanien", "Asia/Amman"),
        WorldCitySpec("jerusalem", "القدس", "Jerusalem", "فلسطين", "Palästina", "Asia/Jerusalem"),
        WorldCitySpec("beirut", "بيروت", "Beirut", "لبنان", "Libanon", "Asia/Beirut"),
        WorldCitySpec("damascus", "دمشق", "Damaskus", "سوريا", "Syrien", "Asia/Damascus"),
        WorldCitySpec("baghdad", "بغداد", "Bagdad", "العراق", "Irak", "Asia/Baghdad"),
        WorldCitySpec("sanaa", "صنعاء", "Sanaa", "اليمن", "Jemen", "Asia/Aden"),
        WorldCitySpec("khartoum", "الخرطوم", "Khartum", "السودان", "Sudan", "Africa/Khartoum"),
        WorldCitySpec("tripoli", "طرابلس", "Tripolis", "ليبيا", "Libyen", "Africa/Tripoli"),
        WorldCitySpec("tunis", "تونس", "Tunis", "تونس", "Tunesien", "Africa/Tunis"),
        WorldCitySpec("algiers", "الجزائر", "Algier", "الجزائر", "Algerien", "Africa/Algiers"),
        WorldCitySpec("casablanca", "الدار البيضاء", "Casablanca", "المغرب", "Marokko", "Africa/Casablanca"),
        WorldCitySpec("rabat", "الرباط", "Rabat", "المغرب", "Marokko", "Africa/Casablanca"),
        WorldCitySpec("istanbul", "إسطنبول", "Istanbul", "تركيا", "Türkei", "Europe/Istanbul"),
        WorldCitySpec("ankara", "أنقرة", "Ankara", "تركيا", "Türkei", "Europe/Istanbul"),

        // Germany, DACH & Europe
        WorldCitySpec("berlin", "برلين", "Berlin", "ألمانيا", "Deutschland", "Europe/Berlin"),
        WorldCitySpec("munich", "ميونخ", "München", "ألمانيا", "Deutschland", "Europe/Berlin"),
        WorldCitySpec("frankfurt", "فرانكفورت", "Frankfurt", "ألمانيا", "Deutschland", "Europe/Berlin"),
        WorldCitySpec("hamburg", "هامبورغ", "Hamburg", "ألمانيا", "Deutschland", "Europe/Berlin"),
        WorldCitySpec("cologne", "كولونيا", "Köln", "ألمانيا", "Deutschland", "Europe/Berlin"),
        WorldCitySpec("vienna", "فيينا", "Wien", "النمسا", "Österreich", "Europe/Vienna"),
        WorldCitySpec("zurich", "زيورخ", "Zürich", "سويسرا", "Schweiz", "Europe/Zurich"),
        WorldCitySpec("geneva", "جنيف", "Genf", "سويسرا", "Schweiz", "Europe/Zurich"),
        WorldCitySpec("london", "لندن", "London", "المملكة المتحدة", "Großbritannien", "Europe/London"),
        WorldCitySpec("paris", "باريس", "Paris", "فرنسا", "Frankreich", "Europe/Paris"),
        WorldCitySpec("madrid", "مدريد", "Madrid", "إسبانيا", "Spanien", "Europe/Madrid"),
        WorldCitySpec("barcelona", "برشلونة", "Barcelona", "إسبانيا", "Spanien", "Europe/Madrid"),
        WorldCitySpec("rome", "روما", "Rom", "إيطاليا", "Italien", "Europe/Rome"),
        WorldCitySpec("milan", "ميلانو", "Mailand", "إيطاليا", "Italien", "Europe/Rome"),
        WorldCitySpec("amsterdam", "أمستردام", "Amsterdam", "هولندا", "Niederlande", "Europe/Amsterdam"),
        WorldCitySpec("brussels", "بروكسل", "Brüssel", "بلجيكا", "Belgien", "Europe/Brussels"),
        WorldCitySpec("stockholm", "ستوكهولم", "Stockholm", "السويد", "Schweden", "Europe/Stockholm"),
        WorldCitySpec("oslo", "أوسلو", "Oslo", "النرويج", "Norwegen", "Europe/Oslo"),
        WorldCitySpec("copenhagen", "كوبنهاغن", "Kopenhagen", "الدنمارك", "Dänemark", "Europe/Copenhagen"),
        WorldCitySpec("warsaw", "وارسو", "Warschau", "بولندا", "Polen", "Europe/Warsaw"),
        WorldCitySpec("prague", "براغ", "Prag", "التشيك", "Tschechien", "Europe/Prague"),
        WorldCitySpec("athens", "أثينا", "Athen", "اليونان", "Griechenland", "Europe/Athens"),
        WorldCitySpec("lisbon", "لشبونة", "Lissabon", "البرتغال", "Portugal", "Europe/Lisbon"),
        WorldCitySpec("dublin", "دبلن", "Dublin", "أيرلندا", "Irland", "Europe/Dublin"),
        WorldCitySpec("helsinki", "هلسنكي", "Helsinki", "فنلندا", "Finnland", "Europe/Helsinki"),
        WorldCitySpec("moscow", "موسكو", "Moskau", "روسيا", "Russland", "Europe/Moscow"),

        // Americas
        WorldCitySpec("new_york", "نيويورك", "New York", "الولايات المتحدة", "USA", "America/New_York"),
        WorldCitySpec("washington", "واشنطن", "Washington, D.C.", "الولايات المتحدة", "USA", "America/New_York"),
        WorldCitySpec("miami", "ميامي", "Miami", "الولايات المتحدة", "USA", "America/New_York"),
        WorldCitySpec("chicago", "شيكاغو", "Chicago", "الولايات المتحدة", "USA", "America/Chicago"),
        WorldCitySpec("dallas", "دالاس", "Dallas", "الولايات المتحدة", "USA", "America/Chicago"),
        WorldCitySpec("denver", "دنفر", "Denver", "الولايات المتحدة", "USA", "America/Denver"),
        WorldCitySpec("los_angeles", "لوس أنجلوس", "Los Angeles", "الولايات المتحدة", "USA", "America/Los_Angeles"),
        WorldCitySpec("san_francisco", "سان فرانسيسكو", "San Francisco", "الولايات المتحدة", "USA", "America/Los_Angeles"),
        WorldCitySpec("toronto", "تورنتو", "Toronto", "كندا", "Kanada", "America/Toronto"),
        WorldCitySpec("montreal", "مونتريال", "Montreal", "كندا", "Kanada", "America/Toronto"),
        WorldCitySpec("vancouver", "فانكوفر", "Vancouver", "كندا", "Kanada", "America/Vancouver"),
        WorldCitySpec("mexico_city", "مكسيكو سيتي", "Mexiko-Stadt", "المكسيك", "Mexiko", "America/Mexico_City"),
        WorldCitySpec("sao_paulo", "ساو باولو", "São Paulo", "البرازيل", "Brasilien", "America/Sao_Paulo"),
        WorldCitySpec("buenos_aires", "بوينس آيرس", "Buenos Aires", "الأرجنتين", "Argentinien", "America/Argentina/Buenos_Aires"),
        WorldCitySpec("bogota", "بوغوتا", "Bogotá", "كولومبيا", "Kolumbien", "America/Bogota"),

        // Asia & Oceania
        WorldCitySpec("tokyo", "طوكيو", "Tokio", "اليابان", "Japan", "Asia/Tokyo"),
        WorldCitySpec("osaka", "أوساكا", "Osaka", "اليابان", "Japan", "Asia/Tokyo"),
        WorldCitySpec("seoul", "سول", "Seoul", "كوريا الجنوبية", "Südkorea", "Asia/Seoul"),
        WorldCitySpec("beijing", "بكين", "Peking", "الصين", "China", "Asia/Shanghai"),
        WorldCitySpec("shanghai", "شنغهاي", "Shanghai", "الصين", "China", "Asia/Shanghai"),
        WorldCitySpec("hong_kong", "هونغ كونغ", "Hongkong", "الصين", "China", "Asia/Hong_Kong"),
        WorldCitySpec("singapore", "سنغافورة", "Singapur", "سنغافورة", "Singapur", "Asia/Singapore"),
        WorldCitySpec("kuala_lumpur", "كوالالمبور", "Kuala Lumpur", "ماليزيا", "Malaysia", "Asia/Kuala_Lumpur"),
        WorldCitySpec("jakarta", "جاكرتا", "Jakarta", "إندونيسيا", "Indonesien", "Asia/Jakarta"),
        WorldCitySpec("bangkok", "بانكوك", "Bangkok", "تايلاند", "Thailand", "Asia/Bangkok"),
        WorldCitySpec("manila", "مانيلا", "Manila", "الفلبين", "Philippinen", "Asia/Manila"),
        WorldCitySpec("delhi", "نيودلهي", "Neu-Delhi", "الهند", "Indien", "Asia/Kolkata"),
        WorldCitySpec("mumbai", "مومباي", "Mumbai", "الهند", "Indien", "Asia/Kolkata"),
        WorldCitySpec("karachi", "كراتشي", "Karatschi", "باكستان", "Pakistan", "Asia/Karachi"),
        WorldCitySpec("dhaka", "دكا", "Dhaka", "بنغلاديش", "Bangladesch", "Asia/Dhaka"),
        WorldCitySpec("sydney", "سيدني", "Sydney", "أستراليا", "Australien", "Australia/Sydney"),
        WorldCitySpec("melbourne", "ملبورن", "Melbourne", "أستراليا", "Australien", "Australia/Melbourne"),
        WorldCitySpec("auckland", "أوكلاند", "Auckland", "نيوزيلندا", "Neuseeland", "Pacific/Auckland"),

        // Africa
        WorldCitySpec("johannesburg", "جوهانسبرغ", "Johannesburg", "جنوب أفريقيا", "Südafrika", "Africa/Johannesburg"),
        WorldCitySpec("lagos", "لاغوس", "Lagos", "نيجيريا", "Nigeria", "Africa/Lagos"),
        WorldCitySpec("nairobi", "نيروبي", "Nairobi", "كينيا", "Kenia", "Africa/Nairobi")
    )

    fun search(query: String): List<WorldCitySpec> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return cities
        return cities.filter { c ->
            c.nameAr.lowercase(Locale.ROOT).contains(q) ||
                c.nameDe.lowercase(Locale.ROOT).contains(q) ||
                c.countryAr.lowercase(Locale.ROOT).contains(q) ||
                c.countryDe.lowercase(Locale.ROOT).contains(q) ||
                c.cityKey.lowercase(Locale.ROOT).contains(q) ||
                c.timeZoneId.lowercase(Locale.ROOT).contains(q)
        }
    }

    fun computeSnapshot(
        timeZoneId: String,
        nowMillis: Long = System.currentTimeMillis(),
        localTimeZone: TimeZone = TimeZone.getDefault()
    ): WorldCitySnapshot {
        val targetTz = TimeZone.getTimeZone(timeZoneId)
        val targetCal = Calendar.getInstance(targetTz).apply { timeInMillis = nowMillis }
        val localCal = Calendar.getInstance(localTimeZone).apply { timeInMillis = nowMillis }

        val hour = targetCal.get(Calendar.HOUR_OF_DAY)
        val minute = targetCal.get(Calendar.MINUTE)
        val time24h = String.format(Locale.US, "%02d:%02d", hour, minute)
        val isDaytime = hour in 6..18

        // Day delta relative to local device date (-1, 0, +1)
        val localDaySerial = daySerial(localCal)
        val targetDaySerial = daySerial(targetCal)
        val dayDelta = (targetDaySerial - localDaySerial).coerceIn(-1, 1)

        // Relative hour offset compared to device timezone
        val diffMinutes = (targetTz.getOffset(nowMillis) - localTimeZone.getOffset(nowMillis)) / 60_000
        val relativeLabel = formatSignedOffsetHours(diffMinutes)

        // UTC offset string
        val utcMinutes = targetTz.getOffset(nowMillis) / 60_000
        val utcLabel = "UTC${formatSignedUtcOffset(utcMinutes)}"

        return WorldCitySnapshot(
            time24h = time24h,
            isDaytime = isDaytime,
            dayDelta = dayDelta,
            relativeHoursLabel = relativeLabel,
            utcOffsetLabel = utcLabel
        )
    }

    fun displayCityName(spec: WorldCitySpec, language: AppLanguage): String =
        if (language == AppLanguage.AR) spec.nameAr else spec.nameDe

    fun displayCountryName(spec: WorldCitySpec, language: AppLanguage): String =
        if (language == AppLanguage.AR) spec.countryAr else spec.countryDe

    private fun daySerial(cal: Calendar): Int {
        val y = cal.get(Calendar.YEAR)
        val doy = cal.get(Calendar.DAY_OF_YEAR)
        return y * 366 + doy
    }

    private fun formatSignedOffsetHours(diffMinutes: Int): String {
        if (diffMinutes == 0) return "0h"
        val sign = if (diffMinutes > 0) "+" else "-"
        val absMin = abs(diffMinutes)
        val hours = absMin / 60
        val remMin = absMin % 60
        return if (remMin == 0) {
            "$sign${hours}h"
        } else {
            val decimal = (remMin * 10) / 60
            "$sign$hours.${decimal}h"
        }
    }

    private fun formatSignedUtcOffset(utcMinutes: Int): String {
        if (utcMinutes == 0) return "+0"
        val sign = if (utcMinutes > 0) "+" else "-"
        val absMin = abs(utcMinutes)
        val hours = absMin / 60
        val remMin = absMin % 60
        return if (remMin == 0) {
            "$sign$hours"
        } else {
            String.format(Locale.US, "%s%d:%02d", sign, hours, remMin)
        }
    }
}
