package com.habitwork.app.domain.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

class NextOccurrenceTest {

    private val utc = ZoneId.of("UTC")

    @Test
    fun dailyLaterTodayReturnsSameDay() {
        val after = Instant.parse("2026-05-10T08:00:00Z")
        val next = NextOccurrenceCalculator.nextOccurrence(after, 9, 0, emptySet(), utc)
        assertEquals(Instant.parse("2026-05-10T09:00:00Z"), next)
    }

    @Test
    fun dailyPassedTimeReturnsTomorrow() {
        val after = Instant.parse("2026-05-10T10:00:00Z")
        val next = NextOccurrenceCalculator.nextOccurrence(after, 9, 0, emptySet(), utc)
        assertEquals(Instant.parse("2026-05-11T09:00:00Z"), next)
    }

    @Test
    fun exactCurrentTimeReturnsNextDay() {
        val after = Instant.parse("2026-05-10T09:00:00Z")
        val next = NextOccurrenceCalculator.nextOccurrence(after, 9, 0, emptySet(), utc)
        assertEquals(Instant.parse("2026-05-11T09:00:00Z"), next)
    }

    @Test
    fun weekdayReminderSkipsToNextSelectedDay() {
        // 2026-05-15 is Friday. Next Monday is 2026-05-18.
        val after = Instant.parse("2026-05-15T10:00:00Z")
        val next = NextOccurrenceCalculator.nextOccurrence(
            after,
            9,
            0,
            setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
            utc,
        )
        assertEquals(Instant.parse("2026-05-18T09:00:00Z"), next)
    }

    @Test
    fun weekdayReminderCanFireLaterToday() {
        // 2026-05-11 is Monday.
        val after = Instant.parse("2026-05-11T08:00:00Z")
        val next = NextOccurrenceCalculator.nextOccurrence(
            after,
            9,
            0,
            setOf(DayOfWeek.MONDAY),
            utc,
        )
        assertEquals(Instant.parse("2026-05-11T09:00:00Z"), next)
    }

    @Test
    fun leapDayIsIncludedForDailyRule() {
        val after = Instant.parse("2028-02-28T10:00:00Z")
        val next = NextOccurrenceCalculator.nextOccurrence(after, 9, 0, emptySet(), utc)
        assertEquals(Instant.parse("2028-02-29T09:00:00Z"), next)
    }

    @Test
    fun dstSpringGapShiftsTimeForward() {
        val newYork = ZoneId.of("America/New_York")
        // 2026-03-08 02:30 does not exist in New York. It becomes 03:30 EDT.
        val after = Instant.parse("2026-03-08T06:00:00Z")
        val next = NextOccurrenceCalculator.nextOccurrence(after, 2, 30, emptySet(), newYork)
        assertEquals(Instant.parse("2026-03-08T07:30:00Z"), next)
    }

    @Test
    fun dstAutumnOverlapPicksSecondOccurrenceAfterNow() {
        val newYork = ZoneId.of("America/New_York")
        // 2026-11-01 01:30 happens at 05:30Z (EDT) and 06:30Z (EST).
        val after = Instant.parse("2026-11-01T05:45:00Z")
        val next = NextOccurrenceCalculator.nextOccurrence(after, 1, 30, emptySet(), newYork)
        assertEquals(Instant.parse("2026-11-01T06:30:00Z"), next)
    }

    @Test
    fun timezoneSwitchUsesLocalWallClock() {
        val auckland = ZoneId.of("Pacific/Auckland")
        // 2026-05-10T20:00Z is 2026-05-11 08:00 NZST. 07:00 has passed.
        val after = Instant.parse("2026-05-10T20:00:00Z")
        val next = NextOccurrenceCalculator.nextOccurrence(after, 7, 0, emptySet(), auckland)
        assertEquals(Instant.parse("2026-05-11T19:00:00Z"), next)
    }

    @Test
    fun invalidTimeIsRejected() {
        val after = Instant.parse("2026-05-10T08:00:00Z")
        assertThrows(IllegalArgumentException::class.java) {
            NextOccurrenceCalculator.nextOccurrence(after, 24, 0, emptySet(), utc)
        }
        assertThrows(IllegalArgumentException::class.java) {
            NextOccurrenceCalculator.nextOccurrence(after, 8, 60, emptySet(), utc)
        }
    }
}
