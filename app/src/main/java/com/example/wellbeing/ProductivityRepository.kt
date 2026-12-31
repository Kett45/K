package com.example.wellbeing

import com.example.data.AdatyRepository
import com.example.data.DayEntryDao
import com.example.data.HabitDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Local-only repository for Phase 3 Productivity Analytics.
 * Reads real habit completion rates from Room using AdatyRepository.computeDayCounts
 * and stores user-defined app classifications strictly locally.
 */
class ProductivityRepository(
    private val productivityDao: ProductivityDao,
    private val habitDao: HabitDao,
    private val dayEntryDao: DayEntryDao
) {

    suspend fun getCategoryMap(): Map<String, AppProductivityCategory> =
        withContext(Dispatchers.IO) {
            productivityDao.getAll().associate { row ->
                row.packageName to AppProductivityCategory.fromStored(row.category)
            }
        }

    suspend fun setAppCategory(
        packageName: String,
        appLabel: String,
        category: AppProductivityCategory
    ) = withContext(Dispatchers.IO) {
        productivityDao.upsert(
            AppProductivityEntity(
                packageName = packageName,
                appLabel = appLabel,
                category = category.name,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    /**
     * Maps dateIso -> (totalApplicableHabits, completionScore 0..1) inside [range]
     * using the exact existing habit completion logic in AdatyRepository.
     */
    suspend fun getHabitCompletionByDate(range: UsageDateRange): Map<String, Pair<Int, Float>> =
        withContext(Dispatchers.IO) {
            val habits = habitDao.getAll()
            if (habits.isEmpty()) return@withContext emptyMap()

            val entriesByDate = dayEntryDao.getAll()
                .asSequence()
                .filter { it.date >= range.startIso && it.date <= range.endIso }
                .groupBy { it.date }
                .mapValues { (_, list) -> list.associateBy { it.habitId } }

            val out = LinkedHashMap<String, Pair<Int, Float>>()
            for (iso in range.toIsoList()) {
                val counts = AdatyRepository.computeDayCounts(
                    dateIso = iso,
                    allHabits = habits,
                    entriesForDate = entriesByDate[iso].orEmpty()
                )
                if (counts.totalHabits > 0) {
                    out[iso] = counts.totalHabits to counts.score
                }
            }
            out
        }
}
