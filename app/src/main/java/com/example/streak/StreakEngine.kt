package com.example.streak

import androidx.compose.runtime.Immutable
import com.example.data.AdatyRepository
import com.example.data.AppSettings
import com.example.data.DayEntryEntity
import com.example.data.FreezeMode
import com.example.data.HabitEntity
import com.example.data.StreakFreezeEntity
import com.example.localization.AppStrings
import com.example.util.DateKey
import com.example.util.MonthKey

enum class FlameLevel {
    NONE,
    EMBER,     // Restarting after a break (1-2 days) or 1-2 day fresh start
    SPARK,     // 3-6 days
    NORMAL,    // 7-13 days
    BIG,       // 14-29 days
    BLAZING,   // 30-59 days
    LEGENDARY  // 60-100+ days
}

enum class FlameStatus {
    NONE,
    ACTIVE,
    AT_RISK,
    FROZEN,
    MELTING,
    EMBER_RESTART
}

enum class MascotMood {
    HIDDEN,
    HAPPY,
    PROUD,
    SLEEPY,
    WORRIED,
    FROZEN,
    MELTING,
    CELEBRATING
}

@Immutable
data class HabitStreakInfo(
    val habitId: Long,
    val currentStreak: Int,
    val longestStreak: Int,
    val level: FlameLevel,
    val status: FlameStatus,
    val milestoneToday: Int? = null,
    val isFrozenToday: Boolean = false,
    val isFrozenYesterday: Boolean = false
)

@Immutable
data class FreezeBudget(
    val totalAllowed: Int,
    val usedThisMonth: Int,
    val remaining: Int,
    val perfectDaysThisMonth: Int,
    val earnedFromPerfectDays: Int
)

@Immutable
data class MascotState(
    val mood: MascotMood,
    val message: String,
    val highlightMilestone: Int? = null,
    val topStreak: Int = 0
)

object StreakEngine {

    val MILESTONES = listOf(3, 7, 14, 30, 60, 100)

    fun flameLevelFor(streak: Int, isEmberRestart: Boolean = false): FlameLevel = when {
        streak <= 0 -> FlameLevel.NONE
        isEmberRestart && streak < 3 -> FlameLevel.EMBER
        streak < 3 -> FlameLevel.EMBER
        streak < 7 -> FlameLevel.SPARK
        streak < 14 -> FlameLevel.NORMAL
        streak < 30 -> FlameLevel.BIG
        streak < 60 -> FlameLevel.BLAZING
        else -> FlameLevel.LEGENDARY
    }

    fun computeFreezeBudget(
        monthKey: MonthKey,
        habits: List<HabitEntity>,
        entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
        freezes: List<StreakFreezeEntity>,
        freezeMode: FreezeMode
    ): FreezeBudget {
        val monthPrefix = monthKey.toIsoString()
        val today = DateKey.today()
        var perfectDays = 0
        if (monthKey.firstDate() <= today) {
            for (d in monthKey.allDates()) {
                if (d > today) break
                val iso = d.toIsoString()
                if (AdatyRepository.isDayPerfect(iso, habits, entriesByDate[iso].orEmpty())) {
                    perfectDays++
                }
            }
        }
        val earned = perfectDays / 3
        val used = freezes.count { it.date.startsWith(monthPrefix) }
        val totalAllowed = when (freezeMode) {
            FreezeMode.HYBRID -> 2 + earned
            FreezeMode.MONTHLY_LIMIT -> 3
            FreezeMode.MANUAL_ONLY -> 2 + earned
        }
        return FreezeBudget(
            totalAllowed = totalAllowed,
            usedThisMonth = used,
            remaining = (totalAllowed - used).coerceAtLeast(0),
            perfectDaysThisMonth = perfectDays,
            earnedFromPerfectDays = earned
        )
    }

    fun computeHabitStreaksBatch(
        habits: List<HabitEntity>,
        entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
        freezes: List<StreakFreezeEntity>,
        referenceDate: DateKey = DateKey.today(),
        nowMinutesOfDay: Int = currentMinutesOfDay(),
        sleepMinutes: Int = 23 * 60
    ): Map<Long, HabitStreakInfo> {
        if (habits.isEmpty()) return emptyMap()
        val realToday = DateKey.today()
        val isRealToday = referenceDate == realToday
        val epochByIso = HashMap<String, Int>(entriesByDate.size * 2 + 8)
        for (dateIso in entriesByDate.keys) {
            val dk = DateKey.parseOrNull(dateIso) ?: continue
            epochByIso[dateIso] = dk.epochDay
        }
        val freezesByHabit = HashMap<Long, HashSet<String>>(habits.size * 2 + 4)
        for (freeze in freezes) {
            freezesByHabit.getOrPut(freeze.habitId) { HashSet() }.add(freeze.date)
        }

        val result = HashMap<Long, HabitStreakInfo>(habits.size * 2)
        for (habit in habits) {
            result[habit.id] = computeHabitStreakInfoInternal(
                habit = habit,
                entriesByDate = entriesByDate,
                freezeDates = freezesByHabit[habit.id].orEmpty(),
                referenceDate = referenceDate,
                isRealToday = isRealToday,
                nowMinutesOfDay = nowMinutesOfDay,
                sleepMinutes = sleepMinutes,
                epochByIso = epochByIso
            )
        }
        return result
    }

    fun computeHabitStreakInfo(
        habit: HabitEntity,
        entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
        freezes: List<StreakFreezeEntity>,
        referenceDate: DateKey = DateKey.today(),
        nowMinutesOfDay: Int = currentMinutesOfDay(),
        sleepMinutes: Int = 23 * 60
    ): HabitStreakInfo {
        val freezeDates = HashSet<String>()
        for (freeze in freezes) {
            if (freeze.habitId == habit.id) {
                freezeDates.add(freeze.date)
            }
        }
        return computeHabitStreakInfoInternal(
            habit = habit,
            entriesByDate = entriesByDate,
            freezeDates = freezeDates,
            referenceDate = referenceDate,
            isRealToday = referenceDate == DateKey.today(),
            nowMinutesOfDay = nowMinutesOfDay,
            sleepMinutes = sleepMinutes,
            epochByIso = null
        )
    }

    private fun computeCurrentStreakCount(
        habit: HabitEntity,
        entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
        freezeDates: Set<String>,
        referenceDate: DateKey
    ): Int {
        val todayIso = referenceDate.toIsoString()
        val doneToday = AdatyRepository.isEntryCompleted(habit, entriesByDate[todayIso]?.get(habit.id))
        val frozenToday = freezeDates.isNotEmpty() && todayIso in freezeDates
        var streak = 0
        var cursor = if (!doneToday && !frozenToday) referenceDate.plusDays(-1) else referenceDate
        for (i in 0 until 400) {
            val iso = cursor.toIsoString()
            val done = AdatyRepository.isEntryCompleted(habit, entriesByDate[iso]?.get(habit.id))
            if (done) {
                streak++
                cursor = cursor.plusDays(-1)
            } else if (freezeDates.isNotEmpty() && iso in freezeDates) {
                cursor = cursor.plusDays(-1)
            } else {
                break
            }
        }
        return streak
    }

    private fun computeHabitStreakInfoInternal(
        habit: HabitEntity,
        entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
        freezeDates: Set<String>,
        referenceDate: DateKey,
        isRealToday: Boolean,
        nowMinutesOfDay: Int,
        sleepMinutes: Int,
        epochByIso: MutableMap<String, Int>?
    ): HabitStreakInfo {
        val todayIso = referenceDate.toIsoString()
        val yesterdayDate = referenceDate.plusDays(-1)
        val yesterdayIso = yesterdayDate.toIsoString()
        val twoDaysAgoIso = referenceDate.plusDays(-2).toIsoString()

        val doneToday = AdatyRepository.isEntryCompleted(habit, entriesByDate[todayIso]?.get(habit.id))
        val frozenToday = freezeDates.isNotEmpty() && todayIso in freezeDates
        val doneYesterday = AdatyRepository.isEntryCompleted(habit, entriesByDate[yesterdayIso]?.get(habit.id))
        val frozenYesterday = freezeDates.isNotEmpty() && yesterdayIso in freezeDates

        // Walk backward to compute current streak
        var streak = 0
        var cursor = referenceDate
        if (!doneToday && !frozenToday) {
            cursor = yesterdayDate
        }
        for (i in 0 until 400) {
            val iso = cursor.toIsoString()
            val done = AdatyRepository.isEntryCompleted(habit, entriesByDate[iso]?.get(habit.id))
            if (done) {
                streak++
                cursor = cursor.plusDays(-1)
            } else if (freezeDates.isNotEmpty() && iso in freezeDates) {
                // Freeze bridges the gap without adding a fake completed day
                cursor = cursor.plusDays(-1)
            } else {
                break
            }
        }

        // Longest streak across all recorded history
        val longest = computeLongestStreak(habit, entriesByDate, freezeDates, epochByIso).coerceAtLeast(streak)

        // Detect ember restart with early-exit direct scan (zero lambda allocation)
        var isEmberRestart = false
        if (doneToday && !doneYesterday && !frozenYesterday && streak == 1) {
            for ((date, map) in entriesByDate) {
                if (date <= twoDaysAgoIso && AdatyRepository.isEntryCompleted(habit, map[habit.id])) {
                    isEmberRestart = true
                    break
                }
            }
        }

        // Detect at-risk (today is real today, habit applies, not done yet, streak >= 2, within 4 hours of bedtime or after 17:00)
        val riskStart = (sleepMinutes - 240).coerceAtLeast(17 * 60)
        val isLateInDay = isRealToday && nowMinutesOfDay >= riskStart

        val status = when {
            streak == 0 && !frozenToday -> FlameStatus.NONE
            frozenToday && !doneToday -> FlameStatus.FROZEN
            doneToday && frozenYesterday -> FlameStatus.MELTING
            !doneToday && frozenYesterday && streak > 0 -> FlameStatus.FROZEN
            isEmberRestart -> FlameStatus.EMBER_RESTART
            !doneToday && streak >= 2 && isLateInDay -> FlameStatus.AT_RISK
            streak > 0 -> FlameStatus.ACTIVE
            else -> FlameStatus.NONE
        }

        val milestoneToday = if (doneToday && streak in MILESTONES) streak else null
        val level = flameLevelFor(streak, isEmberRestart)

        return HabitStreakInfo(
            habitId = habit.id,
            currentStreak = streak,
            longestStreak = longest,
            level = level,
            status = status,
            milestoneToday = milestoneToday,
            isFrozenToday = frozenToday,
            isFrozenYesterday = frozenYesterday
        )
    }

    fun computeLongestStreak(
        habit: HabitEntity,
        entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
        freezeDates: Set<String>,
        epochByIso: MutableMap<String, Int>? = null
    ): Int {
        val completedEpochs = IntArray(entriesByDate.size)
        var completedCount = 0
        for ((dateIso, map) in entriesByDate) {
            if (AdatyRepository.isEntryCompleted(habit, map[habit.id])) {
                val epoch = epochByIso?.get(dateIso)
                    ?: DateKey.parseOrNull(dateIso)?.epochDay?.also { e -> epochByIso?.put(dateIso, e) }
                    ?: continue
                completedEpochs[completedCount++] = epoch
            }
        }
        if (completedCount == 0) return 0
        completedEpochs.sort(0, completedCount)

        val freezeEpochSet = if (freezeDates.isEmpty()) {
            null
        } else {
            HashSet<Int>(freezeDates.size * 2).apply {
                for (fIso in freezeDates) {
                    val epoch = epochByIso?.get(fIso)
                        ?: DateKey.parseOrNull(fIso)?.epochDay?.also { e -> epochByIso?.put(fIso, e) }
                        ?: continue
                    add(epoch)
                }
            }
        }

        var best = 1
        var run = 1
        var prevEpoch = completedEpochs[0]
        for (i in 1 until completedCount) {
            val curEpoch = completedEpochs[i]
            val gap = curEpoch - prevEpoch
            when {
                gap == 0 -> Unit // Duplicate date guard
                gap == 1 -> {
                    run++
                    if (run > best) best = run
                }
                freezeEpochSet != null && (gap - 1) <= freezeEpochSet.size -> {
                    var allBridged = true
                    for (missing in (prevEpoch + 1) until curEpoch) {
                        if (!freezeEpochSet.contains(missing)) {
                            allBridged = false
                            break
                        }
                    }
                    if (allBridged) {
                        run++
                        if (run > best) best = run
                    } else {
                        run = 1
                    }
                }
                else -> {
                    run = 1
                }
            }
            prevEpoch = curEpoch
        }
        return best
    }

    /**
     * Finds habits whose streak (>= 2 days before yesterday) was missed yesterday,
     * eligible for automatic freeze protection in HYBRID / MONTHLY_LIMIT modes.
     */
    fun findAutoFreezeCandidates(
        habits: List<HabitEntity>,
        entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
        freezes: List<StreakFreezeEntity>,
        settings: AppSettings,
        today: DateKey = DateKey.today()
    ): List<StreakFreezeEntity> {
        if (settings.freezeMode == FreezeMode.MANUAL_ONLY) return emptyList()

        val yesterday = today.plusDays(-1)
        val yesterdayIso = yesterday.toIsoString()
        val monthKey = MonthKey(yesterday.year, yesterday.month)
        val budget = computeFreezeBudget(monthKey, habits, entriesByDate, freezes, settings.freezeMode)
        if (budget.remaining <= 0) return emptyList()

        val existingForYesterday = HashSet<Long>()
        val freezesByHabit = HashMap<Long, HashSet<String>>(habits.size * 2 + 4)
        for (freeze in freezes) {
            if (freeze.date == yesterdayIso) {
                existingForYesterday.add(freeze.habitId)
            }
            freezesByHabit.getOrPut(freeze.habitId) { HashSet() }.add(freeze.date)
        }

        val twoDaysAgo = yesterday.plusDays(-1)
        // Sort by highest prior streak so the most valuable streak gets protected first
        val candidates = mutableListOf<Pair<HabitEntity, Int>>()
        for (habit in habits) {
            if (!habit.appliesToDate(yesterdayIso)) continue
            if (habit.id in existingForYesterday) continue
            val doneYesterday = AdatyRepository.isEntryCompleted(
                habit,
                entriesByDate[yesterdayIso]?.get(habit.id)
            )
            if (doneYesterday) continue

            // Fast path: check current streak ending two days ago without computing full longest-streak history
            val priorStreak = computeCurrentStreakCount(
                habit = habit,
                entriesByDate = entriesByDate,
                freezeDates = freezesByHabit[habit.id].orEmpty(),
                referenceDate = twoDaysAgo
            )
            if (priorStreak >= 2) {
                candidates.add(habit to priorStreak)
            }
        }

        return candidates
            .sortedByDescending { it.second }
            .take(budget.remaining)
            .map { (habit, _) ->
                StreakFreezeEntity(
                    date = yesterdayIso,
                    habitId = habit.id,
                    createdAt = System.currentTimeMillis()
                )
            }
    }

    /**
     * Computes mascot visibility and mood.
     * Per PRD: mascot disappears completely when nothing notable is happening,
     * and pops in for celebration, progress, sleepiness near bedtime, worry, or freeze.
     */
    fun computeMascotState(
        dateKey: DateKey,
        dayTotalHabits: Int,
        dayCompletedHabits: Int,
        streakInfos: Map<Long, HabitStreakInfo>,
        settings: AppSettings,
        strings: AppStrings,
        nowMinutesOfDay: Int = currentMinutesOfDay()
    ): MascotState {
        if (dayTotalHabits == 0) {
            return MascotState(MascotMood.HIDDEN, "")
        }

        val isToday = dateKey == DateKey.today()
        var topStreak = 0
        var milestoneHit: Int? = null
        var anyFrozen = false
        var anyMelting = false
        var anyAtRisk = false
        for (info in streakInfos.values) {
            if (info.currentStreak > topStreak) topStreak = info.currentStreak
            val ms = info.milestoneToday
            if (ms != null && (milestoneHit == null || ms > milestoneHit)) milestoneHit = ms
            when (info.status) {
                FlameStatus.FROZEN -> anyFrozen = true
                FlameStatus.MELTING -> anyMelting = true
                FlameStatus.AT_RISK -> anyAtRisk = true
                else -> Unit
            }
        }
        val score = dayCompletedHabits.toFloat() / dayTotalHabits.toFloat()

        // Sleep time check (within 90 mins before bedtime)
        val isoDow = dateKey.isoDayOfWeek()
        val sleepMin = if (settings.differentSleepPerDay) {
            settings.perDaySleep[isoDow]?.sleepMinutes ?: settings.defaultSleepMinutes
        } else {
            settings.defaultSleepMinutes
        }
        val nearBedtime = isToday && nowMinutesOfDay in (sleepMin - 90)..sleepMin

        return when {
            milestoneHit != null -> MascotState(
                mood = MascotMood.CELEBRATING,
                message = "${strings.streakMilestoneTitle} ($milestoneHit ${strings.streakDaysUnit}) 🔥",
                highlightMilestone = milestoneHit,
                topStreak = topStreak
            )
            score >= 1f -> MascotState(
                mood = MascotMood.CELEBRATING,
                message = strings.mascotMsgPerfectDay,
                topStreak = topStreak
            )
            anyMelting -> MascotState(
                mood = MascotMood.MELTING,
                message = strings.mascotMsgMelting,
                topStreak = topStreak
            )
            anyFrozen -> MascotState(
                mood = MascotMood.FROZEN,
                message = strings.mascotMsgFrozen,
                topStreak = topStreak
            )
            anyAtRisk -> MascotState(
                mood = MascotMood.WORRIED,
                message = strings.mascotMsgWorried,
                topStreak = topStreak
            )
            nearBedtime -> MascotState(
                mood = MascotMood.SLEEPY,
                message = strings.mascotMsgSleepy,
                topStreak = topStreak
            )
            score >= 0.75f -> MascotState(
                mood = MascotMood.PROUD,
                message = strings.mascotMsgProud,
                topStreak = topStreak
            )
            dayCompletedHabits > 0 && isToday -> MascotState(
                mood = MascotMood.HAPPY,
                message = strings.mascotMsgHappy,
                topStreak = topStreak
            )
            else -> MascotState(MascotMood.HIDDEN, "", topStreak = topStreak)
        }
    }

    private val localCalendar = object : ThreadLocal<java.util.Calendar>() {
        override fun initialValue(): java.util.Calendar = java.util.Calendar.getInstance()
    }

    private fun currentMinutesOfDay(): Int {
        val cal = localCalendar.get() ?: java.util.Calendar.getInstance()
        cal.timeInMillis = System.currentTimeMillis()
        return cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
    }
}
