package com.habitwork.app.util

import com.habitwork.app.core.time.FixedTimeProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class DateUtilsTest {

    private lateinit var originalLocale: Locale

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun dayKeyUsesProviderZone() {
        val berlin = ZoneId.of("Europe/Berlin")
        // 2026-03-29T00:30Z is 01:30 CET on the DST spring-forward day.
        val time = FixedTimeProvider(Instant.parse("2026-03-29T00:30:00Z"), berlin)

        assertEquals("2026-03-29", DateUtils.todayKey(time))
        assertEquals("2026-03-30", DateUtils.tomorrowKey(time))
        assertTrue(DateUtils.isToday("2026-03-29", time))
        assertTrue(DateUtils.isPast("2026-03-28", time))
        assertFalse(DateUtils.isPast("2026-03-29", time))
        assertTrue(DateUtils.isFuture("2026-03-30", time))
        assertFalse(DateUtils.isFuture("2026-03-29", time))
    }

    @Test
    fun sameInstantCanBeDifferentDaysInDifferentZones() {
        val instant = Instant.parse("2026-05-10T23:30:00Z")

        val tokyo = FixedTimeProvider(instant, ZoneId.of("Asia/Tokyo"))
        val losAngeles = FixedTimeProvider(instant, ZoneId.of("America/Los_Angeles"))

        assertEquals("2026-05-11", DateUtils.todayKey(tokyo))
        assertEquals("2026-05-10", DateUtils.todayKey(losAngeles))
    }

    @Test
    fun dayKeyChangesAtLocalMidnightAcrossDst() {
        val newYork = ZoneId.of("America/New_York")
        val beforeMidnight = FixedTimeProvider(Instant.parse("2026-03-08T04:30:00Z"), newYork)
        val afterMidnight = FixedTimeProvider(Instant.parse("2026-03-08T05:30:00Z"), newYork)

        assertEquals("2026-03-07", DateUtils.todayKey(beforeMidnight))
        assertEquals("2026-03-08", DateUtils.todayKey(afterMidnight))
    }

    @Test
    fun epochMillisToDateUsesGivenZone() {
        val instant = Instant.parse("2026-05-10T23:30:00Z")
        val millis = instant.toEpochMilli()

        assertEquals(LocalDate.of(2026, 5, 11), DateUtils.epochMillisToDate(millis, ZoneId.of("Asia/Tokyo")))
        assertEquals(LocalDate.of(2026, 5, 10), DateUtils.epochMillisToDate(millis, ZoneId.of("America/Los_Angeles")))
    }

    @Test
    fun streakDaysCountsCalendarDaysAcrossDst() {
        val newYork = ZoneId.of("America/New_York")
        val start = LocalDateTime.of(2026, 3, 7, 12, 0)
            .atZone(newYork).toInstant().toEpochMilli()
        val end = LocalDateTime.of(2026, 3, 9, 12, 0)
            .atZone(newYork).toInstant().toEpochMilli()
        val time = FixedTimeProvider(Instant.ofEpochMilli(end), newYork)

        // 47 real hours elapsed, but 3 calendar dates are involved.
        assertEquals(3L, DateUtils.streakDays(start, end, time))
    }

    @Test
    fun daysSinceCountsCalendarDays() {
        val utc = ZoneId.of("UTC")
        val time = FixedTimeProvider(Instant.parse("2026-05-10T09:00:00Z"), utc)
        val threeDaysAgo = Instant.parse("2026-05-07T23:00:00Z").toEpochMilli()

        assertEquals(3L, DateUtils.daysSince(threeDaysAgo, time))
    }

    @Test
    fun parseAndFormatHelpersKeepExistingFormats() {
        assertEquals(LocalDate.of(2026, 12, 15), DateUtils.parseDayKey("2026-12-15"))
        assertEquals("Tue, Dec 15", DateUtils.formatDayKey("2026-12-15"))
        assertEquals("08:05", DateUtils.formatTime(8, 5))
        assertEquals(Pair(8, 5), DateUtils.parseTime("08:05"))
        assertEquals(null, DateUtils.parseTime("bad"))
        assertEquals(5L, DateUtils.daysBetween(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 6)))
    }

    @Test
    fun defaultProviderReadsSwappedAppClock() {
        val original = com.habitwork.app.core.time.AppClock.provider
        try {
            com.habitwork.app.core.time.AppClock.provider =
                FixedTimeProvider(Instant.parse("2026-07-04T12:00:00Z"), ZoneId.of("UTC"))
            assertEquals("2026-07-04", DateUtils.todayKey())
            assertEquals("2026-07-05", DateUtils.tomorrowKey())
        } finally {
            com.habitwork.app.core.time.AppClock.provider = original
        }
    }
}
