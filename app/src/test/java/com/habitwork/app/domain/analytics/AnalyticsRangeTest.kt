package com.habitwork.app.domain.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AnalyticsRangeTest {

    private val today = LocalDate.of(2026, 6, 10)

    @Test
    fun lastDaysIncludesTodayAndCountsCorrectly() {
        val range = AnalyticsRange.lastDays(today, 7)
        assertEquals(LocalDate.of(2026, 6, 4), range.start)
        assertEquals(today, range.endInclusive)
        assertEquals(7, range.dayCount)
        assertEquals(7, range.dates().size)
        assertEquals(range.start, range.dates().first())
        assertEquals(today, range.dates().last())
    }

    @Test
    fun oneDayRangeStartsAndEndsOnToday() {
        val range = AnalyticsRange.lastDays(today, 1)
        assertEquals(today, range.start)
        assertEquals(today, range.endInclusive)
        assertEquals(1, range.dayCount)
    }

    @Test
    fun daysEndingBeforeEndsYesterday() {
        val range = AnalyticsRange.daysEndingBefore(today, 3)
        assertEquals(LocalDate.of(2026, 6, 7), range.start)
        assertEquals(LocalDate.of(2026, 6, 9), range.endInclusive)
        assertFalse(range.contains(today))
    }

    @Test
    fun containsRespectsBothBounds() {
        val range = AnalyticsRange(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5))
        assertTrue(range.contains(LocalDate.of(2026, 6, 1)))
        assertTrue(range.contains(LocalDate.of(2026, 6, 5)))
        assertTrue(range.contains(LocalDate.of(2026, 6, 3)))
        assertFalse(range.contains(LocalDate.of(2026, 5, 31)))
        assertFalse(range.contains(LocalDate.of(2026, 6, 6)))
    }

    @Test
    fun invalidRangeThrows() {
        assertThrows(IllegalArgumentException::class.java) {
            AnalyticsRange(LocalDate.of(2026, 6, 5), LocalDate.of(2026, 6, 4))
        }
    }

    @Test
    fun invalidDayCountThrows() {
        assertThrows(IllegalArgumentException::class.java) {
            AnalyticsRange.lastDays(today, 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AnalyticsRange.lastDays(today, AnalyticsRange.MAX_DAYS + 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AnalyticsRange.daysEndingBefore(today, 0)
        }
    }
}
