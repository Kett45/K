package com.example.stats

import androidx.compose.runtime.Immutable
import com.example.data.AdatyRepository
import com.example.data.AppLanguage
import com.example.data.DayEntryEntity
import com.example.data.GoalEntity
import com.example.data.GoalScope
import com.example.data.HabitEntity
import com.example.data.SlotEntity
import com.example.data.StreakFreezeEntity
import com.example.data.VoiceNoteEntity
import com.example.localization.AppStrings
import com.example.localization.localizedSlotName
import com.example.streak.StreakEngine
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey
import kotlin.math.roundToInt

@Immutable
data class DayStatPoint(
    val dateKey: DateKey,
    val completed: Int,
    val total: Int,
    val rate: Float,         // 0f..1f
    val paperScore: Float,   // 2f..18f replacing the paper's 2-18 chart scale
    val note: String,
    val voiceCount: Int
)

@Immutable
data class HabitStatItem(
    val habit: HabitEntity,
    val completedDays: Int,
    val totalDays: Int,
    val rate: Float,
    val longestStreak: Int
)

@Immutable
data class SlotStatItem(
    val slot: SlotEntity,
    val displayName: String,
    val completed: Int,
    val total: Int,
    val rate: Float
)

@Immutable
data class WeekdayStatItem(
    val isoDay: Int,
    val label: String,
    val rate: Float,
    val activeDays: Int
)

@Immutable
data class GoalRingStat(
    val title: String,
    val done: Int,
    val total: Int
) {
    val rate: Float get() = if (total == 0) 0f else done.toFloat() / total.toFloat()
}

@Immutable
data class MonthlyStatsReport(
    val monthKey: MonthKey,
    val overallRate: Float,
    val totalCompletedChecks: Int,
    val totalScheduledChecks: Int,
    val activeDaysCount: Int,
    val perfectDaysCount: Int,
    val dailyPoints: List<DayStatPoint>,
    val bestDays: List<DayStatPoint>,
    val worstDays: List<DayStatPoint>,
    val bestHabits: List<HabitStatItem>,
    val weakHabits: List<HabitStatItem>,
    val longestStreakHabits: List<HabitStatItem>,
    val slotStats: List<SlotStatItem>,
    val weekdayStats: List<WeekdayStatItem>,
    val monthGoalRing: GoalRingStat,
    val weekGoalRings: List<GoalRingStat>,
    val conclusions: List<String>
)

object StatsEngine {

    fun computeMonthStats(
        monthKey: MonthKey,
        slots: List<SlotEntity>,
        habits: List<HabitEntity>,
        entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
        notesByDate: Map<String, String>,
        voiceNotesByDate: Map<String, List<VoiceNoteEntity>>,
        goals: List<GoalEntity>,
        freezes: List<StreakFreezeEntity>,
        startIsoDay: Int,
        strings: AppStrings
    ): MonthlyStatsReport {
        val today = DateKey.today()
        val allMonthDates = monthKey.allDates()
        // For current month only count days up to today; for past months count full month
        val evaluatedDates = if (monthKey == MonthKey.current()) {
            allMonthDates.filter { it <= today }
        } else if (monthKey > MonthKey.current()) {
            emptyList()
        } else {
            allMonthDates
        }

        var totalDone = 0
        var totalScheduled = 0
        var activeDays = 0
        var perfectDays = 0

        val dailyPoints = allMonthDates.map { d ->
            val iso = d.toIsoString()
            val summary = AdatyRepository.computeDaySummary(iso, habits, entriesByDate[iso].orEmpty())
            val isEvaluated = d in evaluatedDates
            if (isEvaluated && summary.totalHabits > 0) {
                totalDone += summary.completedHabits
                totalScheduled += summary.totalHabits
                activeDays++
                if (summary.completedHabits == summary.totalHabits) perfectDays++
            }
            val paperScore = if (summary.totalHabits > 0) {
                2f + summary.score * 16f // Maps 0%..100% smoothly onto paper scale 2..18
            } else {
                0f
            }
            DayStatPoint(
                dateKey = d,
                completed = summary.completedHabits,
                total = summary.totalHabits,
                rate = summary.score,
                paperScore = paperScore,
                note = notesByDate[iso].orEmpty(),
                voiceCount = voiceNotesByDate[iso]?.size ?: 0
            )
        }

        val evaluatedPointsWithHabits = dailyPoints.filter { it.dateKey in evaluatedDates && it.total > 0 }

        val bestDays = evaluatedPointsWithHabits
            .sortedWith(compareByDescending<DayStatPoint> { it.rate }.thenByDescending { it.completed })
            .take(3)

        val worstDays = evaluatedPointsWithHabits
            .filter { it.rate < 0.75f }
            .sortedWith(compareBy<DayStatPoint> { it.rate }.thenBy { it.completed })
            .take(4)

        // Per-habit stats
        val habitStats = habits.mapNotNull { habit ->
            var hDone = 0
            var hTotal = 0
            for (d in evaluatedDates) {
                val iso = d.toIsoString()
                if (!habit.appliesToDate(iso)) continue
                hTotal++
                if (AdatyRepository.isEntryCompleted(habit, entriesByDate[iso]?.get(habit.id))) {
                    hDone++
                }
            }
            if (hTotal == 0) return@mapNotNull null
            val freezeDates = freezes.filter { it.habitId == habit.id }.map { it.date }.toHashSet()
            val longest = StreakEngine.computeLongestStreak(habit, entriesByDate, freezeDates)
            HabitStatItem(
                habit = habit,
                completedDays = hDone,
                totalDays = hTotal,
                rate = hDone.toFloat() / hTotal.toFloat(),
                longestStreak = longest
            )
        }

        val bestHabits = habitStats.sortedByDescending { it.rate }.take(4)
        val weakHabits = habitStats.filter { it.rate < 0.7f }.sortedBy { it.rate }.take(4)
        val longestStreaks = habitStats.filter { it.longestStreak > 0 }
            .sortedByDescending { it.longestStreak }
            .take(5)

        // Slot performance (weak periods detection)
        val slotStats = slots.map { slot ->
            val slotHabits = habits.filter { it.slotId == slot.id }
            var sDone = 0
            var sTotal = 0
            for (d in evaluatedDates) {
                val iso = d.toIsoString()
                val dayEntries = entriesByDate[iso].orEmpty()
                for (h in slotHabits) {
                    if (!h.appliesToDate(iso)) continue
                    sTotal++
                    if (AdatyRepository.isEntryCompleted(h, dayEntries[h.id])) sDone++
                }
            }
            SlotStatItem(
                slot = slot,
                displayName = localizedSlotName(slot, strings),
                completed = sDone,
                total = sTotal,
                rate = if (sTotal == 0) 0f else sDone.toFloat() / sTotal.toFloat()
            )
        }

        // Weekday breakdown
        val orderedDays = DateGridHelper.orderedIsoDays(startIsoDay)
        val weekdayStats = orderedDays.map { isoDay ->
            val matching = evaluatedPointsWithHabits.filter { it.dateKey.isoDayOfWeek() == isoDay }
            val avg = if (matching.isEmpty()) 0f else matching.map { it.rate }.average().toFloat()
            WeekdayStatItem(
                isoDay = isoDay,
                label = strings.weekdayFull(isoDay),
                rate = avg,
                activeDays = matching.size
            )
        }

        // Goals rings (Month + each Week in this month)
        val monthIso = monthKey.toIsoString()
        val mGoals = goals.filter { it.scope == GoalScope.MONTH.name && it.periodKey == monthIso }
        val monthGoalRing = GoalRingStat(
            title = strings.monthGoals,
            done = mGoals.count { it.done },
            total = mGoals.size
        )

        val monthWeeks = DateGridHelper.buildMonthGrid(monthKey, startIsoDay)
        val weekGoalRings = monthWeeks.map { row ->
            val wGoals = goals.filter { it.scope == GoalScope.WEEK.name && it.periodKey == row.weekKey }
            GoalRingStat(
                title = "${strings.weekShort} ${row.weekNumber}",
                done = wGoals.count { it.done },
                total = wGoals.size
            )
        }

        val overallRate = if (totalScheduled == 0) 0f else totalDone.toFloat() / totalScheduled.toFloat()

        val conclusions = buildPlainConclusions(
            overallRate = overallRate,
            perfectDays = perfectDays,
            activeDays = activeDays,
            bestHabit = bestHabits.firstOrNull(),
            weakHabit = weakHabits.firstOrNull(),
            slotStats = slotStats.filter { it.total > 0 },
            weekdayStats = weekdayStats.filter { it.activeDays > 0 },
            monthGoalRing = monthGoalRing,
            strings = strings
        )

        return MonthlyStatsReport(
            monthKey = monthKey,
            overallRate = overallRate,
            totalCompletedChecks = totalDone,
            totalScheduledChecks = totalScheduled,
            activeDaysCount = activeDays,
            perfectDaysCount = perfectDays,
            dailyPoints = dailyPoints,
            bestDays = bestDays,
            worstDays = worstDays,
            bestHabits = bestHabits,
            weakHabits = weakHabits,
            longestStreakHabits = longestStreaks,
            slotStats = slotStats,
            weekdayStats = weekdayStats,
            monthGoalRing = monthGoalRing,
            weekGoalRings = weekGoalRings,
            conclusions = conclusions
        )
    }

    private fun buildPlainConclusions(
        overallRate: Float,
        perfectDays: Int,
        activeDays: Int,
        bestHabit: HabitStatItem?,
        weakHabit: HabitStatItem?,
        slotStats: List<SlotStatItem>,
        weekdayStats: List<WeekdayStatItem>,
        monthGoalRing: GoalRingStat,
        strings: AppStrings
    ): List<String> {
        if (activeDays == 0) return emptyList()
        val isAr = strings.language == AppLanguage.AR
        val pct = (overallRate * 100).roundToInt()
        val lines = mutableListOf<String>()

        // 1. Overall momentum
        lines.add(
            if (isAr) {
                when {
                    pct >= 80 -> "أداء ممتاز هذا الشهر ($pct%) مع $perfectDays يوم كامل 100% — إيقاعك ثابت وقوي!"
                    pct >= 55 -> "تقدم جيد ($pct%) — حققت $perfectDays يوم كامل، وخطوة صغيرة إضافية ترفعك لمستوى أعلى."
                    else -> "نسبة التزامك هذا الشهر $pct% — ركّز على عادة واحدة أو اثنتين يومياً لبناء الزخم من جديد."
                }
            } else {
                when {
                    pct >= 80 -> "Starke Monatsquote ($pct%) mit $perfectDays perfekten Tagen — dein Rhythmus sitzt!"
                    pct >= 55 -> "Solider Fortschritt ($pct%) mit $perfectDays perfekten Tagen — nur noch ein kleines Stück zur Spitze."
                    else -> "Aktuelle Quote: $pct% — konzentriere dich täglich auf 1–2 Kerngewohnheiten für neuen Schwung."
                }
            }
        )

        // 2. Weakest vs strongest slot
        val bestSlot = slotStats.maxByOrNull { it.rate }
        val worstSlot = slotStats.minByOrNull { it.rate }
        if (bestSlot != null && worstSlot != null && bestSlot.slot.id != worstSlot.slot.id) {
            val bPct = (bestSlot.rate * 100).roundToInt()
            val wPct = (worstSlot.rate * 100).roundToInt()
            lines.add(
                if (isAr) {
                    "أقوى فترة عندك هي «${bestSlot.displayName}» ($bPct%)، بينما «${worstSlot.displayName}» هي الأضعف ($wPct%) — جرّب تخفيف عاداتها أو ضبط منبه لها."
                } else {
                    "Am stärksten bist du bei „${bestSlot.displayName}“ ($bPct%), am schwächsten bei „${worstSlot.displayName}“ ($wPct%) — vielleicht hilft dort ein Wecker."
                }
            )
        }

        // 3. Strongest vs weakest weekday
        val bestDay = weekdayStats.maxByOrNull { it.rate }
        val worstDay = weekdayStats.minByOrNull { it.rate }
        if (bestDay != null && worstDay != null && bestDay.isoDay != worstDay.isoDay && weekdayStats.size >= 3) {
            val bPct = (bestDay.rate * 100).roundToInt()
            val wPct = (worstDay.rate * 100).roundToInt()
            lines.add(
                if (isAr) {
                    "أكثر يوم تلتزم فيه هو ${bestDay.label} ($bPct%)، وأكثر يوم يتراجع فيه الأداء هو ${worstDay.label} ($wPct%)."
                } else {
                    "Dein stärkster Wochentag ist ${bestDay.label} ($bPct%), am schwierigsten ist ${worstDay.label} ($wPct%)."
                }
            )
        }

        // 4. Best & weak habit
        if (bestHabit != null) {
            val bPct = (bestHabit.rate * 100).roundToInt()
            if (weakHabit != null && weakHabit.habit.id != bestHabit.habit.id) {
                val wPct = (weakHabit.rate * 100).roundToInt()
                lines.add(
                    if (isAr) {
                        "عادتك الأثبت هي «${bestHabit.habit.name}» ($bPct%)، بينما «${weakHabit.habit.name}» ($wPct%) تحتاج تبسيطاً أو وقتاً أنسب."
                    } else {
                        "Deine stabilste Gewohnheit ist „${bestHabit.habit.name}“ ($bPct%), während „${weakHabit.habit.name}“ ($wPct%) etwas Unterstützung braucht."
                    }
                )
            } else {
                lines.add(
                    if (isAr) "أكثر عادة حافظت عليها هي «${bestHabit.habit.name}» بنسبة $bPct%."
                    else "Deine konstanteste Gewohnheit ist „${bestHabit.habit.name}“ mit $bPct%."
                )
            }
        }

        // 5. Goals progress
        if (monthGoalRing.total > 0) {
            val gPct = (monthGoalRing.rate * 100).roundToInt()
            lines.add(
                if (isAr) "أهداف الشهر: أنجزت ${monthGoalRing.done} من ${monthGoalRing.total} ($gPct%)."
                else "Monatsziele: ${monthGoalRing.done} von ${monthGoalRing.total} erreicht ($gPct%)."
            )
        }

        return lines
    }
}
