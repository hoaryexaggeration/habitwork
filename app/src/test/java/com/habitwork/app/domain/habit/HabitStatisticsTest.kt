package com.habitwork.app.domain.habit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class HabitStatisticsTest {

    private fun schedule(rule: ScheduleRule, timezoneId: String = "UTC") =
        HabitSchedule(habitId = 1L, rule = rule, timezoneId = timezoneId)

    private fun daily(from: String) = ScheduleRule(
        kind = ScheduleKind.DAILY,
        effectiveFrom = LocalDate.parse(from),
    )

    private fun date(value: String) = LocalDate.parse(value)

    @Test
    fun routineStatisticsExcludePendingTodayAndCountMissedFrozen() {
        val stats = HabitStatisticsEngine.calculateRoutine(
            schedules = listOf(schedule(daily("2026-05-01"))),
            completedDates = setOf(
                date("2026-05-01"), date("2026-05-02"), date("2026-05-03"),
                date("2026-05-04"), date("2026-05-07"), date("2026-05-08")
            ),
            frozenDates = setOf(date("2026-05-05")),
            today = date("2026-05-10"),
        )

        // Past scheduled days: May 1 to May 9 = 9. Today is pending, so not counted.
        assertEquals(9, stats.scheduledDays)
        assertEquals(6, stats.completedDays)
        assertEquals(1, stats.frozenDays)
        assertEquals(2, stats.missedDays)
        assertEquals(66, stats.completionRatePercent)
        assertEquals(0, stats.currentStreakDays)
        assertEquals(4, stats.longestStreakDays)
        assertEquals(7, stats.nextMilestoneDays)
    }

    @Test
    fun completedTodayIsCountedInRateAndStreak() {
        val stats = HabitStatisticsEngine.calculateRoutine(
            schedules = listOf(schedule(daily("2026-05-01"))),
            completedDates = setOf(
                date("2026-05-01"), date("2026-05-02"), date("2026-05-03"),
                date("2026-05-07"), date("2026-05-08"), date("2026-05-09"),
                date("2026-05-10")
            ),
            frozenDates = emptySet(),
            today = date("2026-05-10"),
        )

        assertEquals(10, stats.scheduledDays)
        assertEquals(7, stats.completedDays)
        assertEquals(70, stats.completionRatePercent)
        assertEquals(4, stats.currentStreakDays)
        assertEquals(4, stats.longestStreakDays)
    }

    @Test
    fun freezeStaysInDenominatorAndDoesNotRaiseCompletionRate() {
        val stats = HabitStatisticsEngine.calculateRoutine(
            schedules = listOf(schedule(daily("2026-05-01"))),
            completedDates = setOf(date("2026-05-01")),
            frozenDates = setOf(date("2026-05-02")),
            today = date("2026-05-03"),
        )

        assertEquals(2, stats.scheduledDays)
        assertEquals(1, stats.completedDays)
        assertEquals(1, stats.frozenDays)
        assertEquals(0, stats.missedDays)
        assertEquals(50, stats.completionRatePercent)
        assertEquals(1, stats.currentStreakDays)
        assertEquals(1, stats.longestStreakDays)
    }

    @Test
    fun scheduleStartAndEveryNDaysDefineScheduledDays() {
        val rule = ScheduleRule(
            kind = ScheduleKind.EVERY_N_DAYS,
            effectiveFrom = date("2024-02-28"),
            intervalDays = 2,
        )
        val stats = HabitStatisticsEngine.calculateRoutine(
            schedules = listOf(schedule(rule)),
            completedDates = setOf(date("2024-02-28"), date("2024-03-03")),
            frozenDates = emptySet(),
            today = date("2024-03-05"),
        )

        // Scheduled past dates: Feb 28, Mar 1, Mar 3. Today Mar 5 is pending.
        assertEquals(3, stats.scheduledDays)
        assertEquals(2, stats.completedDays)
        assertEquals(1, stats.missedDays)
        assertEquals(66, stats.completionRatePercent)
        assertEquals(1, stats.currentStreakDays)
        assertEquals(1, stats.longestStreakDays)
    }

    @Test
    fun weekdayScheduleCountsOnlyActiveWeekdays() {
        val rule = ScheduleRule(
            kind = ScheduleKind.WEEKDAYS,
            effectiveFrom = date("2026-05-04"),
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        )
        val stats = HabitStatisticsEngine.calculateRoutine(
            schedules = listOf(schedule(rule)),
            completedDates = setOf(date("2026-05-04"), date("2026-05-08")),
            frozenDates = emptySet(),
            today = date("2026-05-10"), // Sunday
        )

        // Past scheduled: May 4, 6, 8.
        assertEquals(3, stats.scheduledDays)
        assertEquals(2, stats.completedDays)
        assertEquals(1, stats.missedDays)
        assertEquals(66, stats.completionRatePercent)
        assertEquals(1, stats.currentStreakDays)
        assertEquals(1, stats.longestStreakDays)
    }

    @Test
    fun milestonesUseBestStreakAndReportNextMilestone() {
        val stats = HabitStatisticsEngine.calculateAbstinence(
            currentCleanDays = 10,
            longestCleanDays = 30,
        )

        assertEquals(30, stats.longestStreakDays)
        assertEquals(60, stats.nextMilestoneDays)
        val achieved = stats.milestones.filter { it.achieved }.map { it.days }
        assertEquals(listOf(7, 21, 30), achieved)
        val notAchieved = stats.milestones.filter { !it.achieved }.map { it.days }
        assertEquals(listOf(60, 100, 365), notAchieved)
        assertTrue(stats.milestones.first { it.days == 7 }.achieved)
        assertFalse(stats.milestones.first { it.days == 60 }.achieved)
    }

    @Test
    fun allMilestonesReachedHasNoNextMilestone() {
        val stats = HabitStatisticsEngine.calculateAbstinence(
            currentCleanDays = 400,
            longestCleanDays = 400,
        )
        assertEquals(null, stats.nextMilestoneDays)
        assertTrue(stats.milestones.all { it.achieved })
    }

    @Test
    fun emptyScheduleGivesZeroStatistics() {
        val stats = HabitStatisticsEngine.calculateRoutine(
            schedules = emptyList(),
            completedDates = emptySet(),
            frozenDates = emptySet(),
            today = date("2026-05-10"),
        )

        assertEquals(0, stats.scheduledDays)
        assertEquals(0, stats.completedDays)
        assertEquals(0, stats.completionRatePercent)
        assertEquals(0, stats.currentStreakDays)
        assertEquals(0, stats.longestStreakDays)
        assertEquals(7, stats.nextMilestoneDays)
    }
}
