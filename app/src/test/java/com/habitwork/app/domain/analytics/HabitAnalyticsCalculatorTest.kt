package com.habitwork.app.domain.analytics

import com.habitwork.app.domain.habit.HabitSchedule
import com.habitwork.app.domain.habit.ScheduleKind
import com.habitwork.app.domain.habit.ScheduleRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class HabitAnalyticsCalculatorTest {

    private val today = LocalDate.of(2026, 6, 10)
    private val range = AnalyticsRange.lastDays(today, 5) // June 6..10

    private fun dailySchedule(from: LocalDate) = HabitSchedule(
        id = 1,
        habitId = 1,
        rule = ScheduleRule(
            kind = ScheduleKind.DAILY,
            effectiveFrom = from,
        ),
        timezoneId = "UTC",
    )

    private fun routine(
        id: Long = 1,
        name: String = "Read",
        schedules: List<HabitSchedule> = listOf(dailySchedule(LocalDate.of(2026, 6, 1))),
        completed: Set<LocalDate> = emptySet(),
        frozen: Set<LocalDate> = emptySet(),
    ) = HabitAnalyticsFacts(
        habitId = id,
        name = name,
        isRoutine = true,
        schedules = schedules,
        completedDates = completed,
        frozenDates = frozen,
    )

    private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 6, dayOfMonth)

    @Test
    fun emptyHistoryHasNoCompletionData() {
        val analytics = HabitAnalyticsCalculator.calculate(emptyList(), range, today)
        assertFalse(analytics.hasCompletionData)
        assertEquals(0, analytics.completionRatePercent)
        assertEquals(0, analytics.completedDays)
        assertEquals(0, analytics.scheduledDays)
        assertEquals(5, analytics.dailyCompletions.size)
        assertTrue(analytics.dailyCompletions.all { it.count == 0 })
        assertTrue(analytics.streakTrends.isEmpty())
        assertEquals(0, analytics.bestCurrentStreakDays)
        assertEquals(0, analytics.bestLongestStreakDays)
    }

    @Test
    fun completionRateCountsPastScheduledDaysOnly() {
        val analytics = HabitAnalyticsCalculator.calculate(
            listOf(
                routine(
                    completed = setOf(day(6), day(7)),
                    frozen = setOf(day(9)),
                )
            ),
            range,
            today,
        )
        // Past days in range: 6, 7, 8, 9. Today is pending and not counted.
        assertEquals(4, analytics.scheduledDays)
        assertEquals(2, analytics.completedDays)
        assertEquals(1, analytics.frozenDays)
        assertEquals(50, analytics.completionRatePercent)
        assertTrue(analytics.hasCompletionData)
        assertEquals(1, analytics.dailyCompletions.first { it.date == day(6) }.count)
        assertEquals(1, analytics.dailyCompletions.first { it.date == day(7) }.count)
        assertEquals(0, analytics.dailyCompletions.first { it.date == day(8) }.count)
        assertEquals(0, analytics.dailyCompletions.first { it.date == day(10) }.count)
    }

    @Test
    fun completedTodayCountsInRate() {
        val analytics = HabitAnalyticsCalculator.calculate(
            listOf(routine(completed = setOf(day(6), day(8), today))),
            range,
            today,
        )
        // Past scheduled 6..9 = 4, plus completed today = 5.
        assertEquals(5, analytics.scheduledDays)
        assertEquals(3, analytics.completedDays)
        assertEquals(60, analytics.completionRatePercent)
        assertEquals(1, analytics.dailyCompletions.first { it.date == today }.count)
    }

    @Test
    fun unscheduledDaysDoNotCountOrBreakRate() {
        val schedule = HabitSchedule(
            id = 1,
            habitId = 1,
            rule = ScheduleRule(
                kind = ScheduleKind.WEEKDAYS,
                effectiveFrom = LocalDate.of(2026, 6, 1),
                weekdays = setOf(DayOfWeek.MONDAY),
            ),
            timezoneId = "UTC",
        )
        val analytics = HabitAnalyticsCalculator.calculate(
            listOf(routine(schedules = listOf(schedule), completed = setOf(day(8)))),
            range,
            today,
        )
        // Monday June 8 is the only scheduled day in the range.
        assertEquals(1, analytics.scheduledDays)
        assertEquals(1, analytics.completedDays)
        assertEquals(100, analytics.completionRatePercent)
    }

    @Test
    fun scheduleStartInsideRangeClipsEarlierDays() {
        val analytics = HabitAnalyticsCalculator.calculate(
            listOf(
                routine(
                    schedules = listOf(dailySchedule(LocalDate.of(2026, 6, 8))),
                    completed = setOf(day(8)),
                )
            ),
            range,
            today,
        )
        // Only June 8 and 9 are scheduled past days; today is pending.
        assertEquals(2, analytics.scheduledDays)
        assertEquals(1, analytics.completedDays)
        assertEquals(50, analytics.completionRatePercent)
        assertEquals(0, analytics.dailyCompletions.first { it.date == day(6) }.count)
    }

    @Test
    fun rangeEndingBeforeTodayIgnoresToday() {
        val pastRange = AnalyticsRange(LocalDate.of(2026, 6, 6), LocalDate.of(2026, 6, 10))
        val analytics = HabitAnalyticsCalculator.calculate(
            listOf(routine(completed = setOf(day(8), LocalDate.of(2026, 6, 20)))),
            AnalyticsRange(LocalDate.of(2026, 6, 6), LocalDate.of(2026, 6, 10)),
            LocalDate.of(2026, 6, 20),
        )
        assertEquals(5, analytics.scheduledDays)
        assertEquals(1, analytics.completedDays)
        assertEquals(20, analytics.completionRatePercent)
        assertEquals(5, pastRange.dayCount)
    }

    @Test
    fun completedFrozenDayCountsAsCompletedOnly() {
        val analytics = HabitAnalyticsCalculator.calculate(
            listOf(routine(completed = setOf(day(6)), frozen = setOf(day(6)))),
            range,
            today,
        )
        assertEquals(1, analytics.completedDays)
        assertEquals(0, analytics.frozenDays)
        assertEquals(25, analytics.completionRatePercent)
    }

    @Test
    fun multipleHabitsSumRatesAndKeepBestStreaks() {
        val analytics = HabitAnalyticsCalculator.calculate(
            listOf(
                routine(
                    id = 1,
                    name = "Read",
                    completed = setOf(day(6), day(7), day(8), day(9)),
                ),
                routine(
                    id = 2,
                    name = "Walk",
                    completed = setOf(day(9)),
                ),
            ),
            range,
            today,
        )
        // 8 scheduled days (4 past each), 5 completed.
        assertEquals(8, analytics.scheduledDays)
        assertEquals(5, analytics.completedDays)
        assertEquals(62, analytics.completionRatePercent)
        assertEquals(4, analytics.bestCurrentStreakDays)
        assertEquals(4, analytics.bestLongestStreakDays)
        assertEquals(2, analytics.dailyCompletions.first { it.date == day(9) }.count)
        assertEquals("Read", analytics.streakTrends.first().name)
        assertEquals(4, analytics.streakTrends.first().longestStreakDays)
    }

    @Test
    fun streakTrendComparesTodayWithSevenDaysAgo() {
        val analytics = HabitAnalyticsCalculator.calculate(
            listOf(
                routine(
                    // June 3..9 completed, today pending.
                    completed = (3..9).map { day(it) }.toSet(),
                )
            ),
            range,
            today,
        )
        val trend = analytics.streakTrends.single()
        assertEquals(7, trend.currentStreakDays)
        // On June 3 (seven days ago) the streak included that completed day.
        assertEquals(1, trend.sevenDaysAgoStreakDays)
        assertEquals(7, trend.longestStreakDays)
    }

    @Test
    fun longestStreakSurvivesLaterMissedDay() {
        val analytics = HabitAnalyticsCalculator.calculate(
            listOf(routine(completed = setOf(day(6), day(7), day(8)))),
            range,
            today,
        )
        val trend = analytics.streakTrends.single()
        assertEquals(0, trend.currentStreakDays)
        assertEquals(3, trend.longestStreakDays)
        assertNull(trend.sevenDaysAgoStreakDays?.takeIf { it < 0 })
    }

    @Test
    fun abstinenceTrendUsesRealCurrentAndLongestValues() {
        val analytics = HabitAnalyticsCalculator.calculate(
            listOf(
                HabitAnalyticsFacts(
                    habitId = 10,
                    name = "No sugar",
                    isRoutine = false,
                    currentAbstinenceDays = 10,
                    longestAbstinenceDays = 12,
                ),
                HabitAnalyticsFacts(
                    habitId = 11,
                    name = "No smoking",
                    isRoutine = false,
                    currentAbstinenceDays = 3,
                    longestAbstinenceDays = 40,
                ),
            ),
            range,
            today,
        )
        assertEquals(0, analytics.scheduledDays)
        assertEquals(0, analytics.completionRatePercent)
        assertFalse(analytics.hasCompletionData)
        val sugar = analytics.streakTrends.first { it.habitId == 10L }
        assertEquals(10, sugar.currentStreakDays)
        assertEquals(3, sugar.sevenDaysAgoStreakDays)
        assertEquals(12, sugar.longestStreakDays)
        val smoking = analytics.streakTrends.first { it.habitId == 11L }
        assertEquals(3, smoking.currentStreakDays)
        assertEquals(0, smoking.sevenDaysAgoStreakDays)
        assertEquals(40, smoking.longestStreakDays)
        assertEquals(10, analytics.bestCurrentStreakDays)
        assertEquals(40, analytics.bestLongestStreakDays)
    }
}
