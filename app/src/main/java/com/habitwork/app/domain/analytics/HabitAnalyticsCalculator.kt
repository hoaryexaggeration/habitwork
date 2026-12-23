package com.habitwork.app.domain.analytics

import com.habitwork.app.domain.habit.HabitSchedule
import com.habitwork.app.domain.habit.StreakEngine
import java.time.LocalDate

data class HabitAnalyticsFacts(
    val habitId: Long,
    val name: String,
    val isRoutine: Boolean,
    val schedules: List<HabitSchedule> = emptyList(),
    val completedDates: Set<LocalDate> = emptySet(),
    val frozenDates: Set<LocalDate> = emptySet(),
    val currentAbstinenceDays: Int = 0,
    val longestAbstinenceDays: Int = 0,
)

data class HabitStreakTrend(
    val habitId: Long,
    val name: String,
    val currentStreakDays: Int,
    val sevenDaysAgoStreakDays: Int?,
    val longestStreakDays: Int,
)

data class HabitAnalytics(
    val completionRatePercent: Int = 0,
    val completedDays: Int = 0,
    val scheduledDays: Int = 0,
    val frozenDays: Int = 0,
    val dailyCompletions: List<DailyCount> = emptyList(),
    val streakTrends: List<HabitStreakTrend> = emptyList(),
    val bestCurrentStreakDays: Int = 0,
    val bestLongestStreakDays: Int = 0,
) {
    val hasCompletionData: Boolean
        get() = scheduledDays > 0
}

/**
 * Habit completion rate and streak trend formulas.
 *
 * Completion rate: completed scheduled routine days divided by scheduled
 * routine days in the range, rounded down. Past days count through yesterday.
 * Today counts only when it is scheduled and already completed. Frozen days
 * stay in the denominator and are not completed. Days before a schedule
 * started are not counted. Days without any scheduled routine are not counted.
 *
 * Streak trend: routine streaks come from [StreakEngine] at today and at
 * today minus 7 days. Abstinence trend uses the current clean streak; the
 * value 7 days ago is current minus 7 when the current streak is at least 7,
 * else 0. No history is invented.
 */
object HabitAnalyticsCalculator {

    fun calculate(
        facts: List<HabitAnalyticsFacts>,
        range: AnalyticsRange,
        today: LocalDate,
    ): HabitAnalytics {
        val counts = range.dates().associateWith { 0 }.toMutableMap()
        var completed = 0
        var scheduled = 0
        var frozen = 0
        val trends = mutableListOf<HabitStreakTrend>()

        for (fact in facts) {
            if (fact.isRoutine) {
                val rules = fact.schedules.map { it.rule }
                if (rules.isNotEmpty()) {
                    val start = maxOf(range.start, rules.minOf { it.effectiveFrom })
                    val lastCountable = minOf(range.endInclusive, today.minusDays(1))
                    if (!lastCountable.isBefore(start)) {
                        var date = start
                        while (!date.isAfter(lastCountable)) {
                            if (rules.any { it.isScheduledOn(date) }) {
                                scheduled++
                                when {
                                    date in fact.completedDates -> completed++
                                    date in fact.frozenDates -> frozen++
                                }
                            }
                            date = date.plusDays(1)
                        }
                    }
                    if (range.contains(today) &&
                        rules.any { it.isScheduledOn(today) } &&
                        today in fact.completedDates
                    ) {
                        scheduled++
                        completed++
                    }
                }
                fact.completedDates.forEach { date ->
                    if (range.contains(date)) {
                        counts[date] = (counts[date] ?: 0) + 1
                    }
                }
                val now = StreakEngine.calculateRoutine(
                    schedules = fact.schedules,
                    completedDates = fact.completedDates,
                    frozenDates = fact.frozenDates,
                    today = today,
                )
                val weekAgo = StreakEngine.calculateRoutine(
                    schedules = fact.schedules,
                    completedDates = fact.completedDates,
                    frozenDates = fact.frozenDates,
                    today = today.minusDays(7),
                )
                trends += HabitStreakTrend(
                    habitId = fact.habitId,
                    name = fact.name,
                    currentStreakDays = now.currentStreakDays,
                    sevenDaysAgoStreakDays = weekAgo.currentStreakDays,
                    longestStreakDays = now.longestStreakDays,
                )
            } else {
                val current = fact.currentAbstinenceDays.coerceAtLeast(0)
                val longest = maxOf(current, fact.longestAbstinenceDays)
                trends += HabitStreakTrend(
                    habitId = fact.habitId,
                    name = fact.name,
                    currentStreakDays = current,
                    sevenDaysAgoStreakDays = if (current >= 7) current - 7 else 0,
                    longestStreakDays = longest,
                )
            }
        }

        val rate = if (scheduled == 0) 0 else completed * 100 / scheduled
        return HabitAnalytics(
            completionRatePercent = rate,
            completedDays = completed,
            scheduledDays = scheduled,
            frozenDays = frozen,
            dailyCompletions = counts.entries
                .sortedBy { it.key }
                .map { DailyCount(date = it.key, count = it.value) },
            streakTrends = trends.sortedWith(
                compareBy<HabitStreakTrend> { -it.currentStreakDays }
                    .thenBy { it.name.lowercase() }
            ),
            bestCurrentStreakDays = trends.maxOfOrNull { it.currentStreakDays } ?: 0,
            bestLongestStreakDays = trends.maxOfOrNull { it.longestStreakDays } ?: 0,
        )
    }
}
