package com.habitwork.app.domain.calendar

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarOccurrenceExpanderTest {

    private val utc: ZoneId = ZoneId.of("UTC")
    private val berlin: ZoneId = ZoneId.of("Europe/Berlin")
    private val newYork: ZoneId = ZoneId.of("America/New_York")

    @Test
    fun allDayEventStaysOnItsDay() {
        val event = CalendarEvent(
            id = 1,
            title = "Holiday",
            startDayKey = "2026-12-20",
            endDayKey = "2026-12-20",
            allDay = true,
            timezoneId = "Europe/Berlin",
        )
        val occurrences = CalendarOccurrenceExpander.expand(event, "2026-12-20", "2026-12-20", newYork)
        assertEquals(1, occurrences.size)
        assertEquals("2026-12-20", occurrences[0].startDayKey)
        assertEquals("2026-12-20", occurrences[0].endDayKey)
        assertTrue(occurrences[0].allDay)
        assertEquals(CalendarItemType.EVENT, occurrences[0].itemType)
        assertFalse(occurrences[0].convertedTimezone)
    }

    @Test
    fun multiDayAllDayEventAppearsWhenRangeOverlaps() {
        val event = CalendarEvent(
            id = 2,
            title = "Trip",
            startDayKey = "2026-12-18",
            endDayKey = "2026-12-21",
            allDay = true,
            timezoneId = "UTC",
        )
        val occurrences = CalendarOccurrenceExpander.expand(event, "2026-12-20", "2026-12-22", utc)
        assertEquals(1, occurrences.size)
        assertEquals("2026-12-18", occurrences[0].startDayKey)
        assertEquals("2026-12-21", occurrences[0].endDayKey)
    }

    @Test
    fun timedEventKeepsLocalTimeInSameZone() {
        val event = CalendarEvent(
            id = 3,
            title = "Dentist",
            eventType = CalendarEventType.TIME_BLOCK,
            startDayKey = "2026-12-20",
            startHour = 9,
            startMinute = 30,
            endDayKey = "2026-12-20",
            endHour = 10,
            endMinute = 15,
            timezoneId = berlin.id,
        )
        val occurrences = CalendarOccurrenceExpander.expand(event, "2026-12-20", "2026-12-20", berlin)
        assertEquals(1, occurrences.size)
        assertEquals(9, occurrences[0].startHour)
        assertEquals(30, occurrences[0].startMinute)
        assertEquals(10, occurrences[0].endHour)
        assertEquals(15, occurrences[0].endMinute)
        assertEquals(CalendarItemType.TIME_BLOCK, occurrences[0].itemType)
        assertFalse(occurrences[0].convertedTimezone)
    }

    @Test
    fun timedEventShiftsWhenDisplayZoneChanges() {
        // 2026-01-15: Berlin is UTC+1, New York is UTC-5.
        val event = CalendarEvent(
            id = 4,
            title = "Sync",
            startDayKey = "2026-01-15",
            startHour = 9,
            startMinute = 0,
            endDayKey = "2026-01-15",
            endHour = 10,
            endMinute = 0,
            timezoneId = berlin.id,
        )
        val occurrences = CalendarOccurrenceExpander.expand(event, "2026-01-15", "2026-01-15", newYork)
        assertEquals(1, occurrences.size)
        assertEquals("2026-01-15", occurrences[0].startDayKey)
        assertEquals(3, occurrences[0].startHour)
        assertEquals(0, occurrences[0].startMinute)
        assertEquals(4, occurrences[0].endHour)
        assertTrue(occurrences[0].convertedTimezone)
    }

    @Test
    fun timedEventCanMoveToPreviousDayAfterZoneChange() {
        // 03:00 Berlin on 2026-01-15 is 21:00 New York on 2026-01-14.
        val event = CalendarEvent(
            id = 5,
            title = "Early call",
            startDayKey = "2026-01-15",
            startHour = 3,
            startMinute = 0,
            endDayKey = "2026-01-15",
            endHour = 4,
            endMinute = 0,
            timezoneId = berlin.id,
        )
        val occurrences = CalendarOccurrenceExpander.expand(event, "2026-01-14", "2026-01-15", newYork)
        assertEquals(1, occurrences.size)
        assertEquals("2026-01-14", occurrences[0].startDayKey)
        assertEquals(21, occurrences[0].startHour)
    }

    @Test
    fun timedEventInDstGapMovesForward() {
        // 2026-03-08 02:30 does not exist in New York.
        val event = CalendarEvent(
            id = 6,
            title = "Gap",
            startDayKey = "2026-03-08",
            startHour = 2,
            startMinute = 30,
            endDayKey = "2026-03-08",
            endHour = 3,
            endMinute = 30,
            timezoneId = newYork.id,
        )
        val occurrences = CalendarOccurrenceExpander.expand(event, "2026-03-08", "2026-03-09", newYork)
        assertEquals(1, occurrences.size)
        assertEquals(3, occurrences[0].startHour)
        assertEquals(30, occurrences[0].startMinute)
    }

    @Test
    fun timedEventInDstOverlapUsesEarlierOffset() {
        // 2026-11-01 01:30 happens twice in New York; the earlier offset is UTC-4.
        val event = CalendarEvent(
            id = 7,
            title = "Overlap",
            startDayKey = "2026-11-01",
            startHour = 1,
            startMinute = 30,
            endDayKey = "2026-11-01",
            endHour = 2,
            endMinute = 0,
            timezoneId = newYork.id,
        )
        val occurrences = CalendarOccurrenceExpander.expand(event, "2026-11-01", "2026-11-01", utc)
        assertEquals(1, occurrences.size)
        assertEquals(5, occurrences[0].startHour)
        assertEquals(30, occurrences[0].startMinute)
    }

    @Test
    fun recurringEventExpandsWithinRangeOnly() {
        val event = CalendarEvent(
            id = 8,
            title = "Daily review",
            startDayKey = "2026-12-18",
            startHour = 20,
            startMinute = 0,
            endDayKey = "2026-12-18",
            endHour = 20,
            endMinute = 30,
            timezoneId = utc.id,
            recurrenceKind = CalendarRecurrenceKind.DAILY,
        )
        val occurrences = CalendarOccurrenceExpander.expand(event, "2026-12-19", "2026-12-21", utc)
        assertEquals(
            listOf("2026-12-19", "2026-12-20", "2026-12-21"),
            occurrences.map { it.startDayKey },
        )
    }

    @Test
    fun recurringEventHonorsUntilDay() {
        val event = CalendarEvent(
            id = 9,
            title = "Standup",
            startDayKey = "2026-12-18",
            startHour = 9,
            startMinute = 0,
            endDayKey = "2026-12-18",
            endHour = 9,
            endMinute = 15,
            timezoneId = utc.id,
            recurrenceKind = CalendarRecurrenceKind.WEEKDAYS,
            recurrenceUntilDayKey = "2026-12-21",
        )
        val occurrences = CalendarOccurrenceExpander.expand(event, "2026-12-18", "2026-12-25", utc)
        assertEquals(
            listOf("2026-12-18", "2026-12-21"),
            occurrences.map { it.startDayKey },
        )
    }

    @Test
    fun multiDayTimedEventOverlapsNextDayRange() {
        val event = CalendarEvent(
            id = 10,
            title = "Night shift",
            startDayKey = "2026-12-19",
            startHour = 22,
            startMinute = 0,
            endDayKey = "2026-12-20",
            endHour = 2,
            endMinute = 0,
            timezoneId = utc.id,
        )
        val occurrences = CalendarOccurrenceExpander.expand(event, "2026-12-20", "2026-12-20", utc)
        assertEquals(1, occurrences.size)
        assertEquals("2026-12-19", occurrences[0].startDayKey)
        assertEquals("2026-12-20", occurrences[0].endDayKey)
    }

    @Test
    fun eventOutsideRangeIsNotReturned() {
        val event = CalendarEvent(
            id = 11,
            title = "Old",
            startDayKey = "2026-12-10",
            startHour = 9,
            startMinute = 0,
            endDayKey = "2026-12-10",
            endHour = 10,
            endMinute = 0,
            timezoneId = utc.id,
        )
        assertTrue(CalendarOccurrenceExpander.expand(event, "2026-12-18", "2026-12-20", utc).isEmpty())
    }

    @Test
    fun expandAllSortsAllDayBeforeTimedItems() {
        val allDay = CalendarEvent(
            id = 1,
            title = "All day",
            startDayKey = "2026-12-20",
            endDayKey = "2026-12-20",
            allDay = true,
            timezoneId = utc.id,
        )
        val timed = CalendarEvent(
            id = 2,
            title = "Timed",
            startDayKey = "2026-12-20",
            startHour = 8,
            startMinute = 0,
            endDayKey = "2026-12-20",
            endHour = 9,
            endMinute = 0,
            timezoneId = utc.id,
        )
        val sorted = CalendarOccurrenceExpander.expandAll(listOf(timed, allDay), "2026-12-20", "2026-12-20", utc)
        assertEquals(listOf("All day", "Timed"), sorted.map { it.title })
    }
}
