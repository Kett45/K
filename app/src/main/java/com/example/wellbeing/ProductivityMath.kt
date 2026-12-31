package com.example.wellbeing

import androidx.compose.runtime.Immutable
import com.example.util.DateKey
import com.example.util.MonthKey
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Immutable
data class ProductivityBreakdown(
    val productiveMs: Long,
    val neutralMs: Long,
    val distractingMs: Long
) {
    val totalMs: Long get() = (productiveMs + neutralMs + distractingMs).coerceAtLeast(0L)

    /** Transparent 0..100 score formula: 50 + 50 × ((productive - distracting) / total). */
    val scoreOrNull: Int?
        get() = ProductivityMath.computeScore(productiveMs, neutralMs, distractingMs)
}

@Immutable
data class ProductivityChartBucket(
    val label: String,
    val startIso: String,
    val endIso: String,
    val scoreOrNull: Int?,
    val productiveMs: Long,
    val distractingMs: Long
)

@Immutable
data class ProductivityHabitPoint(
    val dateIso: String,
    val productivityScore: Int,
    val habitCompletionPercent: Int
)

@Immutable
data class ProductivityHabitCorrelation(
    val pairedDays: Int,
    val pearsonR: Double?,
    val highProdDaysCount: Int,
    val highProdAvgHabitPct: Int?,
    val lowProdDaysCount: Int,
    val lowProdAvgHabitPct: Int?,
    val summaryArabic: String,
    val points: List<ProductivityHabitPoint>
)

@Immutable
data class ProductivityTip(
    val id: String,
    val titleArabic: String,
    val bodyArabic: String,
    val isPositive: Boolean
)

/**
 * Pure Kotlin scoring engine for Phase 3 Productivity Analytics.
 * Computes transparent 0..100 scores, habit correlations, and simple local Arabic tips.
 */
object ProductivityMath {
    const val FORMULA_ARABIC = "50 + 50 × ((وقت المنتج − وقت المشتّت) ÷ إجمالي وقت الشاشة)"
    const val HIGH_PRODUCTIVITY_THRESHOLD = 60
    const val LOW_PRODUCTIVITY_THRESHOLD = 45

    fun computeScore(productiveMs: Long, neutralMs: Long, distractingMs: Long): Int? {
        val p = productiveMs.coerceAtLeast(0L)
        val n = neutralMs.coerceAtLeast(0L)
        val d = distractingMs.coerceAtLeast(0L)
        val total = p + n + d
        if (total <= 0L) return null
        val ratio = (p - d).toDouble() / total.toDouble()
        return (50.0 + 50.0 * ratio).roundToInt().coerceIn(0, 100)
    }

    fun computeBreakdown(
        appRows: List<UsageDailyAppEntity>,
        categoryByPackage: Map<String, AppProductivityCategory>
    ): ProductivityBreakdown {
        var productive = 0L
        var neutral = 0L
        var distracting = 0L
        for (row in appRows) {
            when (categoryByPackage[row.packageName] ?: AppProductivityCategory.NEUTRAL) {
                AppProductivityCategory.PRODUCTIVE -> productive += row.foregroundMs
                AppProductivityCategory.NEUTRAL -> neutral += row.foregroundMs
                AppProductivityCategory.DISTRACTING -> distracting += row.foregroundMs
            }
        }
        return ProductivityBreakdown(productive, neutral, distracting)
    }

    fun computeDailyBreakdowns(
        appRows: List<UsageDailyAppEntity>,
        categoryByPackage: Map<String, AppProductivityCategory>
    ): Map<String, ProductivityBreakdown> {
        return appRows.groupBy { it.dateIso }
            .mapValues { (_, dayRows) -> computeBreakdown(dayRows, categoryByPackage) }
    }

    fun buildChartBuckets(
        range: UsageDateRange,
        dailyBreakdowns: Map<String, ProductivityBreakdown>
    ): List<ProductivityChartBucket> {
        val dates = range.toDateList()
        return when (UsageRangeMath.bucketGranularity(dates.size)) {
            UsageBucketGranularity.DAILY -> dates.map { date ->
                val iso = date.toIsoString()
                val bd = dailyBreakdowns[iso]
                val label = if (dates.size <= 7) {
                    "${UsageRangeMath.arabicDayShort(date.isoDayOfWeek())}\n${date.day}"
                } else {
                    "${date.day}"
                }
                ProductivityChartBucket(
                    label = label,
                    startIso = iso,
                    endIso = iso,
                    scoreOrNull = bd?.scoreOrNull,
                    productiveMs = bd?.productiveMs ?: 0L,
                    distractingMs = bd?.distractingMs ?: 0L
                )
            }

            UsageBucketGranularity.WEEKLY -> dates.chunked(7).map { chunk ->
                val start = chunk.first()
                val end = chunk.last()
                var p = 0L
                var n = 0L
                var d = 0L
                chunk.forEach { date ->
                    val bd = dailyBreakdowns[date.toIsoString()]
                    if (bd != null) {
                        p += bd.productiveMs
                        n += bd.neutralMs
                        d += bd.distractingMs
                    }
                }
                val label = if (start.month == end.month) {
                    "${start.day}–${end.day}\n${UsageRangeMath.arabicMonthName(start.month).take(3)}"
                } else {
                    "${start.day}/${start.month}"
                }
                ProductivityChartBucket(
                    label = label,
                    startIso = start.toIsoString(),
                    endIso = end.toIsoString(),
                    scoreOrNull = computeScore(p, n, d),
                    productiveMs = p,
                    distractingMs = d
                )
            }

            UsageBucketGranularity.MONTHLY -> {
                val grouped = linkedMapOf<MonthKey, MutableList<DateKey>>()
                dates.forEach { date ->
                    grouped.getOrPut(MonthKey(date.year, date.month)) { mutableListOf() }.add(date)
                }
                grouped.map { (mk, monthDates) ->
                    var p = 0L
                    var n = 0L
                    var d = 0L
                    monthDates.forEach { date ->
                        val bd = dailyBreakdowns[date.toIsoString()]
                        if (bd != null) {
                            p += bd.productiveMs
                            n += bd.neutralMs
                            d += bd.distractingMs
                        }
                    }
                    ProductivityChartBucket(
                        label = "${UsageRangeMath.arabicMonthName(mk.month)}\n${mk.year % 100}",
                        startIso = monthDates.first().toIsoString(),
                        endIso = monthDates.last().toIsoString(),
                        scoreOrNull = computeScore(p, n, d),
                        productiveMs = p,
                        distractingMs = d
                    )
                }
            }
        }
    }

    /**
     * Pairs days that have both a valid productivity score and at least 1 scheduled habit.
     * Calculates Pearson r and compares habit completion on high- vs low-productivity days.
     */
    fun computeHabitCorrelation(
        dailyBreakdowns: Map<String, ProductivityBreakdown>,
        habitCompletionByDate: Map<String, Pair<Int, Float>> // dateIso -> (totalHabits, score 0..1)
    ): ProductivityHabitCorrelation {
        val points = dailyBreakdowns.entries
            .sortedBy { it.key }
            .mapNotNull { (dateIso, bd) ->
                val prodScore = bd.scoreOrNull ?: return@mapNotNull null
                val habitPair = habitCompletionByDate[dateIso] ?: return@mapNotNull null
                if (habitPair.first <= 0) return@mapNotNull null
                val habitPct = (habitPair.second.coerceIn(0f, 1f) * 100f).roundToInt()
                ProductivityHabitPoint(
                    dateIso = dateIso,
                    productivityScore = prodScore,
                    habitCompletionPercent = habitPct
                )
            }

        val highDays = points.filter { it.productivityScore >= HIGH_PRODUCTIVITY_THRESHOLD }
        val lowDays = points.filter { it.productivityScore < LOW_PRODUCTIVITY_THRESHOLD }
        val highAvg = if (highDays.isNotEmpty()) highDays.map { it.habitCompletionPercent }.average().roundToInt() else null
        val lowAvg = if (lowDays.isNotEmpty()) lowDays.map { it.habitCompletionPercent }.average().roundToInt() else null

        val r = computePearson(
            xs = points.map { it.productivityScore.toDouble() },
            ys = points.map { it.habitCompletionPercent.toDouble() }
        )

        val summary = when {
            points.size < 3 ->
                "سجّل بيانات 3 أيام على الأقل (استخدام + عادات) لقياس الارتباط بدقة."
            highAvg != null && lowAvg != null && highAvg - lowAvg >= 10 ->
                "في الأيام عالية الإنتاجية (≥$HIGH_PRODUCTIVITY_THRESHOLD) يصل إنجاز عاداتك إلى $highAvg% مقابل $lowAvg% في الأيام المشتّتة."
            r != null && r >= 0.4 ->
                "علاقة إيجابية واضحة: كلما ارتفعت إنتاجية استخدامك للهاتف زاد التزامك بعاداتك."
            r != null && r <= -0.4 ->
                "علاقة عكسية في هذه الفترة: تحقق من تصنيف التطبيقات أو أوقات إنجاز عاداتك."
            else ->
                "الالتزام بالعادات متقارب بين أيامك المختلفة في هذه الفترة (${points.size} أيام مقارنة)."
        }

        return ProductivityHabitCorrelation(
            pairedDays = points.size,
            pearsonR = r,
            highProdDaysCount = highDays.size,
            highProdAvgHabitPct = highAvg,
            lowProdDaysCount = lowDays.size,
            lowProdAvgHabitPct = lowAvg,
            summaryArabic = summary,
            points = points
        )
    }

    private fun computePearson(xs: List<Double>, ys: List<Double>): Double? {
        if (xs.size < 3 || xs.size != ys.size) return null
        val meanX = xs.average()
        val meanY = ys.average()
        var cov = 0.0
        var varX = 0.0
        var varY = 0.0
        for (i in xs.indices) {
            val dx = xs[i] - meanX
            val dy = ys[i] - meanY
            cov += dx * dy
            varX += dx * dx
            varY += dy * dy
        }
        if (varX <= 1e-6 || varY <= 1e-6) return null
        return (cov / sqrt(varX * varY)).coerceIn(-1.0, 1.0)
    }

    fun generateArabicTips(
        breakdown: ProductivityBreakdown,
        appRows: List<UsageDailyAppEntity>,
        categoryByPackage: Map<String, AppProductivityCategory>,
        correlation: ProductivityHabitCorrelation,
        avgDailyUnlocks: Int
    ): List<ProductivityTip> {
        val tips = mutableListOf<ProductivityTip>()
        val total = breakdown.totalMs
        if (total <= 0L) {
            return listOf(
                ProductivityTip(
                    id = "no_data",
                    titleArabic = "ابدأ بتجميع بيانات الاستخدام",
                    bodyArabic = "بمجرد تسجيل استخدام التطبيقات وتصنيفها كـ منتج أو محايد أو مشتّت ستظهر لك نصائح أسبوعية مخصصة هنا.",
                    isPositive = true
                )
            )
        }

        // 1. Invite classifying if most usage is still neutral
        val neutralShare = breakdown.neutralMs.toDouble() / total.toDouble()
        if (neutralShare >= 0.60) {
            tips.add(
                ProductivityTip(
                    id = "classify_more",
                    titleArabic = "صنّف أهم تطبيقاتك أولاً",
                    bodyArabic = "${(neutralShare * 100.0).roundToInt()}% من وقتك ما زال مصنّفاً كمحايد. صنّف أكثر 3 تطبيقات استخداماً بالأسفل لتحصل على درجة إنتاجية أدق.",
                    isPositive = true
                )
            )
        }

        // 2. Top distracting app tip
        val distractingRows = appRows.filter {
            (categoryByPackage[it.packageName] ?: AppProductivityCategory.NEUTRAL) == AppProductivityCategory.DISTRACTING
        }
        if (distractingRows.isNotEmpty() && breakdown.distractingMs > 0L) {
            val topEntry = distractingRows.groupBy { it.packageName }
                .maxByOrNull { (_, list) -> list.sumOf { it.foregroundMs } }
            val topMs = topEntry?.value?.sumOf { it.foregroundMs } ?: 0L
            val topLabel = topEntry?.value?.firstOrNull()?.appLabel?.ifBlank { topEntry.key } ?: ""
            val shareOfDistracting = ((topMs.toDouble() / breakdown.distractingMs.toDouble()) * 100.0).roundToInt()
            if (topLabel.isNotBlank() && shareOfDistracting >= 25) {
                tips.add(
                    ProductivityTip(
                        id = "top_distractor",
                        titleArabic = "أكبر مصدر تشتيت: $topLabel",
                        bodyArabic = "يمثّل $shareOfDistracting% من وقتك المشتّت (${UsageRangeMath.formatDurationArabic(topMs)}). تقليل 15 دقيقة يومياً منه سيوفّر لك أكثر من ساعة ونصف أسبوعياً.",
                        isPositive = false
                    )
                )
            }

            // Peak distracting hour
            val hourlyDistracting = LongArray(24)
            distractingRows.forEach { row ->
                val arr = UsageRangeMath.parseHourlyLongs(row.hourlyForegroundMsCsv)
                for (h in 0 until 24) hourlyDistracting[h] += arr[h]
            }
            val peakHour = hourlyDistracting.indices.maxByOrNull { hourlyDistracting[it] } ?: -1
            if (peakHour >= 0 && hourlyDistracting[peakHour] >= 5 * 60_000L) {
                val period = if (peakHour < 12) "ص" else "م"
                val h12 = when {
                    peakHour == 0 -> 12
                    peakHour > 12 -> peakHour - 12
                    else -> peakHour
                }
                tips.add(
                    ProductivityTip(
                        id = "peak_distract_hour",
                        titleArabic = "ذروة التشتيت حول الساعة $h12 $period",
                        bodyArabic = "يتركّز معظم استخدامك للتطبيقات المشتّتة في هذه الساعة. حاول تفعيل وضع التركيز أو إبعاد الهاتف خلالها.",
                        isPositive = false
                    )
                )
            }
        }

        // 3. Habit link tip
        if (correlation.highProdAvgHabitPct != null && correlation.lowProdAvgHabitPct != null &&
            correlation.highProdAvgHabitPct - correlation.lowProdAvgHabitPct >= 10
        ) {
            val diff = correlation.highProdAvgHabitPct - correlation.lowProdAvgHabitPct
            tips.add(
                ProductivityTip(
                    id = "habit_boost",
                    titleArabic = "يوم الإنتاجية يرفع عاداتك +$diff%",
                    bodyArabic = "بياناتك الفعلية تُظهر التزاماً أعلى بعاداتك في الأيام التي تقل فيها المشتتات. حافظ على البداية الهادئة ليومك.",
                    isPositive = true
                )
            )
        }

        // 4. Positive praise when score is strong
        val score = breakdown.scoreOrNull
        if (score != null && score >= 65) {
            tips.add(
                ProductivityTip(
                    id = "strong_score",
                    titleArabic = "توازن ممتاز ($score / 100)",
                    bodyArabic = "وقت التطبيقات المنتجة يتفوق بوضوح على المشتتات في هذه الفترة. استمر على نفس الوتيرة!",
                    isPositive = true
                )
            )
        }

        // 5. High unlock frequency
        if (avgDailyUnlocks >= 60) {
            tips.add(
                ProductivityTip(
                    id = "high_unlocks",
                    titleArabic = "معدل فتح مرتفع ($avgDailyUnlocks مرة يومياً)",
                    bodyArabic = "تفقّد الهاتف المتكرر يقطع التركيز. جرّب كتم الإشعارات غير العاجلة لتجميع تصفّحك في أوقات محددة.",
                    isPositive = false
                )
            )
        }

        return tips.take(4)
    }

    fun formatCorrelationR(r: Double?): String {
        if (r == null) return "—"
        val sign = if (r > 0.005) "+" else if (r < -0.005) "-" else ""
        val mag = String.format(java.util.Locale.US, "%.2f", abs(r))
        return "$sign$mag"
    }
}
