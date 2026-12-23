package com.habitwork.app.domain.analytics

import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionKind
import com.habitwork.app.domain.focus.FocusSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class FocusAnalyticsCalculatorTest {

    private val range = AnalyticsRange(LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 11))

    private fun session(
        id: Long = 1,
        status: FocusSessionStatus = FocusSessionStatus.COMPLETED,
        focusMillis: Long = 25 * 60_000L,
        interruptions: Int = 0,
        timezoneId: String = "UTC",
        startedAt: String = "2026-06-10T09:00:00Z",
        endedAt: String? = "2026-06-10T09:25:00Z",
    ) = FocusSession(
        id = id,
        kind = FocusSessionKind.COUNTDOWN,
        status = status,
        focusSeconds = 1500,
        breakSeconds = 0,
        rounds = 1,
        focusElapsedMillis = focusMillis,
        interruptionCount = interruptions,
        timezoneId = timezoneId,
        startedAtEpochMillis = Instant.parse(startedAt).toEpochMilli(),
        endedAtEpochMillis = endedAt?.let { Instant.parse(it).toEpochMilli() },
    )

    @Test
    fun emptyHistoryHasNoFocusData() {
        val totals = FocusAnalyticsCalculator.calculate(emptyList(), range)
        assertFalse(totals.hasFocusData)
        assertEquals(0, totals.completedSessions)
        assertEquals(0L, totals.totalFocusMillis)
        assertEquals(0L, totals.averageFocusMillis)
        assertEquals(2, totals.dailyFocusMillis.size)
    }

    @Test
    fun onlyCompletedSessionsWithEndTimeCount() {
        val totals = FocusAnalyticsCalculator.calculate(
            listOf(
                session(id = 1, status = FocusSessionStatus.COMPLETED, focusMillis = 1500_000L),
                session(id = 2, status = FocusSessionStatus.CANCELLED, focusMillis = 999_000L),
                session(id = 3, status = FocusSessionStatus.PAUSED, focusMillis = 500_000L),
                session(id = 4, status = FocusSessionStatus.RUNNING, focusMillis = 500_000L),
                session(id = 5, status = FocusSessionStatus.COMPLETED, endedAt = null, focusMillis = 700_000L),
            ),
            range,
        )
        assertEquals(1, totals.completedSessions)
        assertEquals(1500_000L, totals.totalFocusMillis)
        assertEquals(1500_000L, totals.averageFocusMillis)
        assertTrue(totals.hasFocusData)
    }

    @Test
    fun sessionsAreBucketedByTheirSavedTimezone() {
        // 2026-06-10 23:30 UTC is June 11 01:30 in Berlin.
        val berlin = session(
            id = 1,
            timezoneId = "Europe/Berlin",
            startedAt = "2026-06-10T23:05:00Z",
            endedAt = "2026-06-10T23:30:00Z",
            focusMillis = 100_000L,
        )
        // Same instant in New York is June 10 19:30.
        val newYork = session(
            id = 2,
            timezoneId = "America/New_York",
            startedAt = "2026-06-10T23:05:00Z",
            endedAt = "2026-06-10T23:30:00Z",
            focusMillis = 200_000L,
        )
        val totals = FocusAnalyticsCalculator.calculate(listOf(berlin, newYork), range)
        assertEquals(2, totals.completedSessions)
        assertEquals(100_000L, totals.dailyFocusMillis.first { it.date == LocalDate.of(2026, 6, 11) }.millis)
        assertEquals(200_000L, totals.dailyFocusMillis.first { it.date == LocalDate.of(2026, 6, 10) }.millis)
    }

    @Test
    fun sessionsOutsideRangeAreIgnored() {
        val totals = FocusAnalyticsCalculator.calculate(
            listOf(
                session(id = 1, startedAt = "2026-06-09T09:00:00Z", endedAt = "2026-06-09T09:25:00Z"),
                session(id = 2, startedAt = "2026-06-12T09:00:00Z", endedAt = "2026-06-12T09:25:00Z"),
            ),
            range,
        )
        assertEquals(0, totals.completedSessions)
        assertEquals(0L, totals.totalFocusMillis)
        assertFalse(totals.hasFocusData)
    }

    @Test
    fun averageAndInterruptionsUseInRangeCompletedSessions() {
        val totals = FocusAnalyticsCalculator.calculate(
            listOf(
                session(id = 1, focusMillis = 600_000L, interruptions = 2),
                session(id = 2, focusMillis = 1_200_000L, interruptions = 1),
                session(id = 3, focusMillis = 4_000_000L, interruptions = 5, endedAt = "2026-06-01T09:00:00Z"),
            ),
            range,
        )
        assertEquals(2, totals.completedSessions)
        assertEquals(1_800_000L, totals.totalFocusMillis)
        assertEquals(900_000L, totals.averageFocusMillis)
        assertEquals(3, totals.totalInterruptions)
    }
}
