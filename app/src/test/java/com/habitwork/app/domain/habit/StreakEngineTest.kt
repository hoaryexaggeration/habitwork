package com.habitwork.app.domain.habit

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class StreakEngineTest {

    private fun schedule(
        rule: ScheduleRule,
        timezoneId: String = "UTC",
        id: Long = 1L,
    ) = HabitSchedule(id = id, habitId = 1L, rule = rule, timezoneId = timezoneId)

    private fun daily(from: String, until: String? = null) = ScheduleRule(
        kind = ScheduleKind.DAILY,
        effectiveFrom = LocalDate.parse(from),
        effectiveUntil = until?.let { LocalDate.parse(it) },
    )

    private fun date(value: String) = LocalDate.parse(value)

    private fun calc(
        schedules: List<HabitSchedule>,
        completed: Set<String> = emptySet(),
        frozen: Set<String> = emptySet(),
        today: String,
    ) = StreakEngine.calculateRoutine(
        schedules = schedules,
        completedDates = completed.map { date(it) }.toSet(),
        frozenDates = frozen.map { date(it) }.toSet(),
        today = date(today),
    )

    @Test
    fun dailyRunIncludesCompletedTodayAndMissedPastResetsCurrent() {
        val result = calc(
            schedules = listOf(schedule(daily("2026-05-01"))),
            completed = setOf("2026-05-01", "2026-05-02", "2026-05-03", "2026-05-07", "2026-05-08", "2026-05-09"),
            today = "2026-05-10",
        )

        assertEquals(3, result.currentStreakDays)
        assertEquals(3, result.longestStreakDays)
        assertEquals(CompletionDayStatus.DUE_TODAY, result.todayStatus)
    }

    @Test
    fun todayDueDoesNotBreakRunAndMissedYesterdayDoesBreakIt() {
        val scheduled = listOf(schedule(daily("2026-05-01")))

        val dueToday = calc(
            schedules = scheduled,
            completed = setOf("2026-05-08", "2026-05-09"),
            today = "2026-05-10",
        )
        assertEquals(2, dueToday.currentStreakDays)
        assertEquals(CompletionDayStatus.DUE_TODAY, dueToday.todayStatus)

        val missedYesterday = calc(
            schedules = scheduled,
            completed = setOf("2026-05-08"),
            today = "2026-05-10",
        )
        assertEquals(0, missedYesterday.currentStreakDays)
        assertEquals(1, missedYesterday.longestStreakDays)
        assertEquals(CompletionDayStatus.DUE_TODAY, missedYesterday.todayStatus)
    }

    @Test
    fun completedTodayAfterMissedDayStartsNewRun() {
        val result = calc(
            schedules = listOf(schedule(daily("2026-05-01"))),
            completed = setOf("2026-05-08", "2026-05-10"),
            today = "2026-05-10",
        )

        assertEquals(1, result.currentStreakDays)
        assertEquals(1, result.longestStreakDays)
        assertEquals(CompletionDayStatus.COMPLETED, result.todayStatus)
    }

    @Test
    fun weekdayScheduleSkipsRestDaysAndMissedScheduledDayBreaksRun() {
        val weekdays = ScheduleRule(
            kind = ScheduleKind.WEEKDAYS,
            effectiveFrom = date("2026-05-04"),
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        )

        val completedAll = calc(
            schedules = listOf(schedule(weekdays)),
            completed = setOf("2026-05-04", "2026-05-06", "2026-05-08"),
            today = "2026-05-10", // Sunday, not scheduled
        )
        assertEquals(3, completedAll.currentStreakDays)
        assertEquals(3, completedAll.longestStreakDays)
        assertEquals(CompletionDayStatus.NOT_SCHEDULED, completedAll.todayStatus)

        val missedWednesday = calc(
            schedules = listOf(schedule(weekdays)),
            completed = setOf("2026-05-04", "2026-05-08"),
            today = "2026-05-10",
        )
        assertEquals(1, missedWednesday.currentStreakDays)
        assertEquals(1, missedWednesday.longestStreakDays)
    }

    @Test
    fun everyNDaysScheduleUsesIntervalAndCrossesLeapDay() {
        val everyTwo = ScheduleRule(
            kind = ScheduleKind.EVERY_N_DAYS,
            effectiveFrom = date("2024-02-28"),
            intervalDays = 2,
        )
        val result = calc(
            schedules = listOf(schedule(everyTwo)),
            completed = setOf("2024-02-28", "2024-03-01", "2024-03-03"),
            today = "2024-03-05",
        )

        assertEquals(3, result.currentStreakDays)
        assertEquals(3, result.longestStreakDays)
        assertEquals(CompletionDayStatus.DUE_TODAY, result.todayStatus)
    }

    @Test
    fun freezeProtectsStreakButDoesNotAddDay() {
        val result = calc(
            schedules = listOf(schedule(daily("2026-05-01"))),
            completed = setOf("2026-05-01", "2026-05-02", "2026-05-03"),
            frozen = setOf("2026-05-04"),
            today = "2026-05-05",
        )

        assertEquals(3, result.currentStreakDays)
        assertEquals(3, result.longestStreakDays)
        assertEquals(CompletionDayStatus.DUE_TODAY, result.todayStatus)
    }

    @Test
    fun frozenDayBridgesCompletedDaysWithoutCountingItself() {
        val result = calc(
            schedules = listOf(schedule(daily("2026-05-01"))),
            completed = setOf("2026-05-01", "2026-05-03"),
            frozen = setOf("2026-05-02"),
            today = "2026-05-04",
        )

        assertEquals(2, result.currentStreakDays)
        assertEquals(2, result.longestStreakDays)
    }

    @Test
    fun freezeAfterMissedDayDoesNotRestoreBrokenRun() {
        val result = calc(
            schedules = listOf(schedule(daily("2026-05-01"))),
            completed = setOf("2026-05-01", "2026-05-04"),
            frozen = setOf("2026-05-03"),
            today = "2026-05-05",
        )

        assertEquals(1, result.currentStreakDays)
        assertEquals(1, result.longestStreakDays)
    }

    @Test
    fun undoCompletionBreaksStreak() {
        val result = calc(
            schedules = listOf(schedule(daily("2026-05-01"))),
            completed = setOf("2026-05-07", "2026-05-08"),
            today = "2026-05-10",
        )

        assertEquals(0, result.currentStreakDays)
        assertEquals(2, result.longestStreakDays)
    }

    @Test
    fun scheduleChangeKeepsOldCompletionsAndNewRangeCanHaveGap() {
        val schedules = listOf(
            schedule(daily("2026-05-01", "2026-05-04"), id = 1L),
            schedule(daily("2026-05-06"), id = 2L),
        )
        val result = calc(
            schedules = schedules,
            completed = setOf("2026-05-04", "2026-05-06"),
            today = "2026-05-07",
        )

        // May 5 is not scheduled by either range, so it does not break the run.
        assertEquals(2, result.currentStreakDays)
        assertEquals(2, result.longestStreakDays)
    }

    @Test
    fun latestScheduleTimezoneDefinesToday() {
        val schedules = listOf(
            schedule(daily("2026-05-01", "2026-05-09"), timezoneId = "UTC", id = 1L),
            schedule(daily("2026-05-10"), timezoneId = "Pacific/Auckland", id = 2L),
        )
        val today = StreakEngine.todayFor(
            schedules = schedules,
            nowInstant = Instant.parse("2026-05-10T20:00:00Z"),
            fallbackZoneId = "UTC",
        )
        val result = StreakEngine.calculateRoutine(
            schedules = schedules,
            completedDates = setOf(date("2026-05-08"), date("2026-05-09"), date("2026-05-10")),
            frozenDates = emptySet(),
            today = today,
        )

        assertEquals(date("2026-05-11"), today)
        assertEquals(3, result.currentStreakDays)
        assertEquals(3, result.longestStreakDays)
        assertEquals(CompletionDayStatus.DUE_TODAY, result.todayStatus)
    }

    @Test
    fun noScheduleGivesZeroStreak() {
        val result = calc(schedules = emptyList(), today = "2026-05-10")
        assertEquals(0, result.currentStreakDays)
        assertEquals(0, result.longestStreakDays)
        assertEquals(CompletionDayStatus.NOT_SCHEDULED, result.todayStatus)
    }
}
