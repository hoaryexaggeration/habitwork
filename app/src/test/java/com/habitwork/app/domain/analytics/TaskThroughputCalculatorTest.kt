package com.habitwork.app.domain.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TaskThroughputCalculatorTest {

    private val start = LocalDate.of(2026, 6, 1)
    private val end = LocalDate.of(2026, 6, 7)
    private val range = AnalyticsRange(start, end)

    private fun task(
        createdOn: LocalDate = LocalDate.of(2026, 5, 20),
        completedOn: LocalDate? = null,
        skippedOn: LocalDate? = null,
        isDone: Boolean = false,
    ) = TaskThroughputInput(createdOn, completedOn, skippedOn, isDone)

    @Test
    fun emptyHistoryHasNoThroughputData() {
        val result = TaskThroughputCalculator.calculate(emptyList(), range)
        assertFalse(result.hasThroughputData)
        assertEquals(0, result.completedInRange)
        assertEquals(0.0, result.completedPerWeek, 0.0001)
        assertEquals(0, result.undatedCompletedCount)
        assertEquals(7, result.dailyCompleted.size)
        assertTrue(result.dailyCompleted.all { it.count == 0 })
        assertEquals(7, result.rangeDays)
    }

    @Test
    fun completedTasksCountOnlyInsideRange() {
        val result = TaskThroughputCalculator.calculate(
            listOf(
                task(completedOn = LocalDate.of(2026, 6, 2), isDone = true),
                task(completedOn = LocalDate.of(2026, 6, 2), isDone = true),
                task(completedOn = LocalDate.of(2026, 6, 9), isDone = true),
                task(completedOn = LocalDate.of(2026, 5, 30), isDone = true),
            ),
            range,
        )
        assertEquals(2, result.completedInRange)
        assertEquals(2.0, result.completedPerWeek, 0.0001)
        assertEquals(2, result.dailyCompleted.first { it.date == LocalDate.of(2026, 6, 2) }.count)
        assertTrue(result.hasThroughputData)
    }

    @Test
    fun doneTaskWithoutCompletionDateIsCountedSeparately() {
        val result = TaskThroughputCalculator.calculate(
            listOf(
                task(completedOn = null, isDone = true),
                task(completedOn = null, isDone = true),
                task(completedOn = null, isDone = false),
            ),
            range,
        )
        assertEquals(0, result.completedInRange)
        assertEquals(2, result.undatedCompletedCount)
        assertTrue(result.hasThroughputData)
    }

    @Test
    fun createdAndSkippedTasksUseRangeBounds() {
        val result = TaskThroughputCalculator.calculate(
            listOf(
                task(createdOn = LocalDate.of(2026, 6, 1)),
                task(createdOn = LocalDate.of(2026, 6, 7)),
                task(createdOn = LocalDate.of(2026, 5, 31)),
                task(skippedOn = LocalDate.of(2026, 6, 3)),
                task(skippedOn = LocalDate.of(2026, 6, 8)),
            ),
            range,
        )
        assertEquals(2, result.createdInRange)
        assertEquals(1, result.skippedInRange)
        assertEquals(0, result.completedInRange)
    }

    @Test
    fun perWeekUsesRangeDayCount() {
        val monthRange = AnalyticsRange(LocalDate.of(2026, 5, 12), LocalDate.of(2026, 6, 10)) // 30 days
        val tasks = (1..3).map { task(completedOn = LocalDate.of(2026, 6, 1), isDone = true) }
        val result = TaskThroughputCalculator.calculate(tasks, monthRange)
        assertEquals(30, result.rangeDays)
        assertEquals(3, result.completedInRange)
        assertEquals(0.7, result.completedPerWeek, 0.0001)
    }

    @Test
    fun oneDayRangePerWeekIsSevenTimesCompleted() {
        val oneDay = AnalyticsRange(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 1))
        val result = TaskThroughputCalculator.calculate(
            listOf(task(completedOn = LocalDate.of(2026, 6, 1), isDone = true)),
            oneDay,
        )
        assertEquals(1, result.completedInRange)
        assertEquals(7.0, result.completedPerWeek, 0.0001)
        assertEquals(1, result.dailyCompleted.size)
    }
}
