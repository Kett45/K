package com.example

import com.example.util.DateKey
import com.example.wellbeing.AppProductivityCategory
import com.example.wellbeing.ProductivityBreakdown
import com.example.wellbeing.ProductivityMath
import com.example.wellbeing.UsageDailyAppEntity
import com.example.wellbeing.UsageDateRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductivityAnalyticsTest {

    @Test
    fun computeScore_followsTransparentFormula() {
        assertNull(ProductivityMath.computeScore(0L, 0L, 0L))
        assertEquals(100, ProductivityMath.computeScore(100L, 0L, 0L))
        assertEquals(0, ProductivityMath.computeScore(0L, 0L, 100L))
        assertEquals(50, ProductivityMath.computeScore(0L, 100L, 0L))
        assertEquals(50, ProductivityMath.computeScore(40L, 20L, 40L))
        assertEquals(70, ProductivityMath.computeScore(60L, 20L, 20L))
        assertEquals(30, ProductivityMath.computeScore(20L, 20L, 60L))
    }

    @Test
    fun computeBreakdown_defaultsUnclassifiedAppsToNeutral() {
        val rows = listOf(
            UsageDailyAppEntity("2026-03-01", "com.prod", "إنتاجي", 3_600_000L, 3, 1L, ""),
            UsageDailyAppEntity("2026-03-01", "com.unknown", "مجهول", 1_800_000L, 1, 2L, ""),
            UsageDailyAppEntity("2026-03-01", "com.dist", "تشتيت", 1_800_000L, 5, 3L, "")
        )
        val cats = mapOf(
            "com.prod" to AppProductivityCategory.PRODUCTIVE,
            "com.dist" to AppProductivityCategory.DISTRACTING
        )
        val bd = ProductivityMath.computeBreakdown(rows, cats)
        assertEquals(3_600_000L, bd.productiveMs)
        assertEquals(1_800_000L, bd.neutralMs)
        assertEquals(1_800_000L, bd.distractingMs)
        // (3600 - 1800) / 7200 = 0.25 -> 50 + 12.5 = 63
        assertEquals(63, bd.scoreOrNull)
    }

    @Test
    fun computeHabitCorrelation_detectsPositiveLinkAndHandlesInsufficientDays() {
        // Fewer than 3 days -> pearsonR is null
        val fewDays = mapOf(
            "2026-03-01" to ProductivityBreakdown(80L, 10L, 10L),
            "2026-03-02" to ProductivityBreakdown(20L, 20L, 60L)
        )
        val fewHabits = mapOf(
            "2026-03-01" to (5 to 0.8f),
            "2026-03-02" to (5 to 0.2f)
        )
        val fewCorr = ProductivityMath.computeHabitCorrelation(fewDays, fewHabits)
        assertEquals(2, fewCorr.pairedDays)
        assertNull(fewCorr.pearsonR)

        // Strong positive correlation across 4 days
        val days = mapOf(
            "2026-03-01" to ProductivityBreakdown(90L, 10L, 0L),   // score 95
            "2026-03-02" to ProductivityBreakdown(70L, 20L, 10L),  // score 80
            "2026-03-03" to ProductivityBreakdown(20L, 20L, 60L),  // score 30
            "2026-03-04" to ProductivityBreakdown(10L, 10L, 80L)   // score 15
        )
        val habits = mapOf(
            "2026-03-01" to (4 to 1.0f),
            "2026-03-02" to (4 to 0.75f),
            "2026-03-03" to (4 to 0.25f),
            "2026-03-04" to (4 to 0.0f)
        )
        val corr = ProductivityMath.computeHabitCorrelation(days, habits)
        assertEquals(4, corr.pairedDays)
        assertNotNull(corr.pearsonR)
        assertTrue(corr.pearsonR!! > 0.95)
        assertEquals(88, corr.highProdAvgHabitPct)
        assertEquals(13, corr.lowProdAvgHabitPct)
    }

    @Test
    fun generateArabicTips_producesActionableTipsForTopDistractorAndUnlocks() {
        val rows = listOf(
            UsageDailyAppEntity("2026-03-01", "com.social", "التواصل", 2 * 3_600_000L, 15, 1L, "")
        )
        val cats = mapOf("com.social" to AppProductivityCategory.DISTRACTING)
        val bd = ProductivityBreakdown(0L, 0L, 2 * 3_600_000L)
        val corr = ProductivityMath.computeHabitCorrelation(emptyMap(), emptyMap())

        val tips = ProductivityMath.generateArabicTips(
            breakdown = bd,
            appRows = rows,
            categoryByPackage = cats,
            correlation = corr,
            avgDailyUnlocks = 80
        )
        assertTrue(tips.any { it.id == "top_distractor" })
        assertTrue(tips.any { it.id == "high_unlocks" })
    }

    @Test
    fun buildChartBuckets_aggregatesMultiMonthRangeMonthly() {
        val range = UsageDateRange(DateKey(2026, 1, 1), DateKey(2026, 5, 31))
        val daily = mapOf(
            "2026-01-10" to ProductivityBreakdown(100L, 0L, 0L),
            "2026-04-02" to ProductivityBreakdown(0L, 0L, 100L)
        )
        val buckets = ProductivityMath.buildChartBuckets(range, daily)
        assertEquals(5, buckets.size)
        assertEquals(100, buckets[0].scoreOrNull)
        assertNull(buckets[1].scoreOrNull)
        assertEquals(0, buckets[3].scoreOrNull)
    }
}
