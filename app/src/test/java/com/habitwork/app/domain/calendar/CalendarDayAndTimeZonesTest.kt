package com.habitwork.app.domain.calendar

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarDayAndTimeZonesTest {

    @Test
    fun calendarDayGroupsItemsByDay() {
        val items = listOf(
            CalendarItem(key = "a", itemType = CalendarItemType.EVENT, title = "A", startDayKey = "2026-12-20", startHour = 9, startMinute = 0),
            CalendarItem(key = "b", itemType = CalendarItemType.TASK, title = "B", startDayKey = "2026-12-20", allDay = true),
            CalendarItem(key = "c", itemType = CalendarItemType.HABIT, title = "C", startDayKey = "2026-12-21", startHour = 8, startMinute = 0),
        )
        val days = items.toCalendarDays()
        assertEquals(2, days.size)
        assertEquals("2026-12-20", days[0].dayKey)
        assertEquals(2, days[0].items.size)
        assertEquals(1, days[0].timedItems.size)
        assertEquals(1, days[0].allDayItems.size)
        assertEquals("2026-12-21", days[1].dayKey)
        assertTrue(!days[1].isEmpty)
    }

    @Test
    fun emptyDayListIsEmpty() {
        assertTrue(emptyList<CalendarItem>().toCalendarDays().isEmpty())
    }

    @Test
    fun timeZoneHelpersConvertInstantToDayKey() {
        val instant = Instant.parse("2026-01-15T03:00:00Z")
        val berlin = ZoneId.of("Europe/Berlin")
        val newYork = ZoneId.of("America/New_York")
        assertEquals("2026-01-15", CalendarTimeZones.dayKeyOf(instant, berlin))
        assertEquals("2026-01-14", CalendarTimeZones.dayKeyOf(instant, newYork))
    }

    @Test
    fun timeZoneHelpersDetectConversion() {
        val berlin = ZoneId.of("Europe/Berlin")
        val utc = ZoneId.of("UTC")
        assertTrue(CalendarTimeZones.isConverted(berlin, utc))
        assertTrue(!CalendarTimeZones.isConverted(berlin, berlin))
    }

    @Test
    fun resolveLocalDateTimeUsesLaterOffsetForGap() {
        // 2026-03-08 02:30 does not exist in New York (spring forward).
        val local = java.time.LocalDateTime.of(2026, 3, 8, 2, 30)
        val zone = ZoneId.of("America/New_York")
        val resolved = CalendarTimeZones.resolveLocalDateTime(local, zone)
        // Gap resolution shifts the local time forward and uses the later offset (EDT, UTC-4).
        assertEquals(3, resolved.hour)
        assertEquals(30, resolved.minute)
        assertEquals(java.time.ZoneOffset.ofHours(-4), resolved.offset)
    }
}
