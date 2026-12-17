package com.habitwork.app.domain.habit

import java.time.LocalDate

data class Milestone(
    val days: Int,
    val achieved: Boolean,
)

data class HabitStatistics(
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val completedDays: Int,
    val scheduledDays: Int,
    val frozenDays: Int,
    val missedDays: Int,
    val completionRatePercent: Int,
    val milestones: List<Milestone>,
    val nextMilestoneDays: Int?,
)

/**
 * Pure progress statistics and milestones.
 *
 * Completion rate uses scheduled days that have ended, plus today only when
 * today is already completed. A frozen day stays in the denominator and never
 * counts as completed, so a freeze protects the streak but not the rate.
 */
object HabitStatisticsEngine {
    val MILESTONES = listOf(7, 21, 30, 60, 100, 365)

    fun milestonesFor(bestStreakDays: Int): List<Milestone> =
        MILESTONES.map { Milestone(days = it, achieved = bestStreakDays >= it) }

    fun nextMilestoneFor(bestStreakDays: Int): Int? =
        MILESTONES.firstOrNull { it > bestStreakDays }

    fun calculateRoutine(
        schedules: List<HabitSchedule>,
        completedDates: Set<LocalDate>,
        frozenDates: Set<LocalDate>,
        today: LocalDate,
    ): HabitStatistics {
        val rules = schedules.map { it.rule }
        val streak = StreakEngine.calculateRoutine(schedules, completedDates, frozenDates, today)
        if (rules.isEmpty()) {
            return HabitStatistics(
                currentStreakDays = 0,
                longestStreakDays = 0,
                completedDays = 0,
                scheduledDays = 0,
                frozenDays = 0,
                missedDays = 0,
                completionRatePercent = 0,
                milestones = milestonesFor(0),
                nextMilestoneDays = nextMilestoneFor(0),
            )
        }

        val start = rules.minOf { it.effectiveFrom }
        val pastScheduled = mutableListOf<LocalDate>()
        var date = start
        while (date.isBefore(today)) {
            if (rules.any { it.isScheduledOn(date) }) pastScheduled += date
            date = date.plusDays(1)
        }
        val todayScheduled = rules.any { it.isScheduledOn(today) }
        val counted = pastScheduled.toMutableList()
        if (todayScheduled && today in completedDates) counted += today

        val completed = counted.count { it in completedDates }
        val frozen = counted.count { it in frozenDates && it !in completedDates }
        val missed = counted.count { it !in completedDates && it !in frozenDates }
        val rate = if (counted.isEmpty()) 0 else completed * 100 / counted.size
        val best = maxOf(streak.currentStreakDays, streak.longestStreakDays)
        return HabitStatistics(
            currentStreakDays = streak.currentStreakDays,
            longestStreakDays = streak.longestStreakDays,
            completedDays = completed,
            scheduledDays = counted.size,
            frozenDays = frozen,
            missedDays = missed,
            completionRatePercent = rate,
            milestones = milestonesFor(best),
            nextMilestoneDays = nextMilestoneFor(best),
        )
    }

    fun calculateAbstinence(
        currentCleanDays: Int,
        longestCleanDays: Int,
    ): HabitStatistics {
        val best = maxOf(currentCleanDays, longestCleanDays)
        return HabitStatistics(
            currentStreakDays = currentCleanDays,
            longestStreakDays = longestCleanDays,
            completedDays = 0,
            scheduledDays = 0,
            frozenDays = 0,
            missedDays = 0,
            completionRatePercent = 0,
            milestones = milestonesFor(best),
            nextMilestoneDays = nextMilestoneFor(best),
        )
    }
}
