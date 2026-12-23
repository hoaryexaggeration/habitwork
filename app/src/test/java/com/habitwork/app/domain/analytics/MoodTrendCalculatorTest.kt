package com.habitwork.app.domain.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MoodTrendCalculatorTest {

    private val range = AnalyticsRange(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 7))

    @Test
    fun emptyHistoryGivesEmptyTrendWithoutAverage() {
        val trend = MoodTrendCalculator.calculate(emptyList(), range)
        assertFalse(trend.hasData)
        assertEquals(0, trend.ratedDays)
        assertNull(trend.averageMood)
        assertNull(trend.bestMood)
        assertNull(trend.lowestMood)
        assertTrue(trend.points.isEmpty())
    }

    @Test
    fun missingAndInvalidMoodsAreSkippedWithoutGuesses() {
        val trend = MoodTrendCalculator.calculate(
            listOf(
                MoodRecord(LocalDate.of(2026, 6, 1), 8),
                MoodRecord(LocalDate.of(2026, 6, 2), null),
                MoodRecord(LocalDate.of(2026, 6, 3), 0),
                MoodRecord(LocalDate.of(2026, 6, 4), 11),
                MoodRecord(LocalDate.of(2026, 6, 5), 6),
                MoodRecord(LocalDate.of(2026, 6, 8), 9),
                MoodRecord(LocalDate.of(2026, 5, 31), 2),
            ),
            range,
        )
        assertEquals(listOf(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5)), trend.points.map { it.date })
        assertEquals(2, trend.ratedDays)
        assertEquals(7.0, trend.averageMood!!, 0.0001)
        assertEquals(8, trend.bestMood)
        assertEquals(6, trend.lowestMood)
        assertTrue(trend.hasData)
    }

    @Test
    fun pointsAreSortedByDate() {
        val trend = MoodTrendCalculator.calculate(
            listOf(
                MoodRecord(LocalDate.of(2026, 6, 5), 9),
                MoodRecord(LocalDate.of(2026, 6, 2), 4),
                MoodRecord(LocalDate.of(2026, 6, 4), 7),
            ),
            range,
        )
        assertEquals(listOf(2, 4, 5), trend.points.map { it.date.dayOfMonth })
        assertEquals(listOf(4, 7, 9), trend.points.map { it.mood })
    }

    @Test
    fun duplicateDateUsesLatestRecord() {
        val day = LocalDate.of(2026, 6, 3)
        val trend = MoodTrendCalculator.calculate(
            listOf(
                MoodRecord(day, 3),
                MoodRecord(day, 7),
            ),
            range,
        )
        assertEquals(1, trend.ratedDays)
        assertEquals(7, trend.points.single().mood)
        assertEquals(7.0, trend.averageMood!!, 0.0001)
    }

    @Test
    fun singleRatedDayWorks() {
        val trend = MoodTrendCalculator.calculate(
            listOf(MoodRecord(LocalDate.of(2026, 6, 1), 1)),
            range,
        )
        assertEquals(1.0, trend.averageMood!!, 0.0001)
        assertEquals(1, trend.bestMood)
        assertEquals(1, trend.lowestMood)
    }
}
