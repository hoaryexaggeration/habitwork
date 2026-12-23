package com.habitwork.app.domain.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarRecurrenceTest {

    private fun day(value: String): LocalDate = CalendarEvent.parseDay(value)

    @Test
    fun dailyRecurrenceListsEveryDayInRange() {
        val dates = CalendarRecurrenceCalculator.occurrenceStartDates(
            startDate = day("2026-12-18"),
            kind = CalendarRecurrenceKind.DAILY,
            fromDate = day("2026-12-17"),
            toDate = day("2026-12-21"),
        )
        assertEquals(
            listOf("2026-12-18", "2026-12-19", "2026-12-20", "2026-12-21"),
            dates.map { it.toString() },
        )
    }

    @Test
    fun weekdaysSkipsWeekendByDefault() {
        // 2026-12-18 is Friday, 2026-12-21 is Monday, 2026-12-20 is Sunday.
        val dates = CalendarRecurrenceCalculator.occurrenceStartDates(
            startDate = day("2026-12-18"),
            kind = CalendarRecurrenceKind.WEEKDAYS,
            fromDate = day("2026-12-18"),
            toDate = day("2026-12-22"),
        )
        assertEquals(
            listOf("2026-12-18", "2026-12-21", "2026-12-22"),
            dates.map { it.toString() },
        )
    }

    @Test
    fun weekdaysUsesCustomWeekdaySetWhenGiven() {
        val dates = CalendarRecurrenceCalculator.occurrenceStartDates(
            startDate = day("2026-12-18"),
            kind = CalendarRecurrenceKind.WEEKDAYS,
            fromDate = day("2026-12-18"),
            toDate = day("2026-12-23"),
            weekdays = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
        )
        assertEquals(
            listOf("2026-12-19", "2026-12-20"),
            dates.map { it.toString() },
        )
    }

    @Test
    fun everyNDaysStepsFromStart() {
        val dates = CalendarRecurrenceCalculator.occurrenceStartDates(
            startDate = day("2026-12-18"),
            kind = CalendarRecurrenceKind.EVERY_N_DAYS,
            fromDate = day("2026-12-18"),
            toDate = day("2026-12-31"),
            intervalDays = 3,
        )
        assertEquals(
            listOf("2026-12-18", "2026-12-21", "2026-12-24", "2026-12-27", "2026-12-30"),
            dates.map { it.toString() },
        )
    }

    @Test
    fun monthlyClampsToMonthEnd() {
        val dates = CalendarRecurrenceCalculator.occurrenceStartDates(
            startDate = day("2026-01-31"),
            kind = CalendarRecurrenceKind.MONTHLY,
            fromDate = day("2026-01-01"),
            toDate = day("2026-04-30"),
        )
        assertEquals(
            listOf("2026-01-31", "2026-02-28", "2026-03-31", "2026-04-30"),
            dates.map { it.toString() },
        )
    }

    @Test
    fun monthlyUsesLeapDayInLeapMonth() {
        val dates = CalendarRecurrenceCalculator.occurrenceStartDates(
            startDate = day("2024-01-31"),
            kind = CalendarRecurrenceKind.MONTHLY,
            fromDate = day("2024-01-01"),
            toDate = day("2024-03-31"),
        )
        assertEquals(
            listOf("2024-01-31", "2024-02-29", "2024-03-31"),
            dates.map { it.toString() },
        )
    }

    @Test
    fun untilDateStopsRecurrence() {
        val dates = CalendarRecurrenceCalculator.occurrenceStartDates(
            startDate = day("2026-12-18"),
            kind = CalendarRecurrenceKind.DAILY,
            fromDate = day("2026-12-18"),
            toDate = day("2026-12-31"),
            untilDate = day("2026-12-20"),
        )
        assertEquals(
            listOf("2026-12-18", "2026-12-19", "2026-12-20"),
            dates.map { it.toString() },
        )
    }

    @Test
    fun noneKindOnlyMatchesStartDate() {
        val dates = CalendarRecurrenceCalculator.occurrenceStartDates(
            startDate = day("2026-12-18"),
            kind = CalendarRecurrenceKind.NONE,
            fromDate = day("2026-12-17"),
            toDate = day("2026-12-21"),
        )
        assertEquals(listOf("2026-12-18"), dates.map { it.toString() })
    }

    @Test
    fun nextReminderTriggerUsesMinutesBeforeStart() {
        val event = CalendarEvent(
            id = 1,
            title = "Standup",
            startDayKey = "2026-12-20",
            startHour = 9,
            startMinute = 0,
            endDayKey = "2026-12-20",
            endHour = 10,
            endMinute = 0,
            timezoneId = "UTC",
            reminderMinutesBefore = 15,
        )
        val after = java.time.Instant.parse("2026-12-19T12:00:00Z").toEpochMilli()
        val trigger = CalendarRecurrenceCalculator.nextReminderTriggerMillis(event, after)
        assertEquals(
            java.time.Instant.parse("2026-12-20T08:45:00Z").toEpochMilli(),
            trigger,
        )
    }

    @Test
    fun nextReminderTriggerReturnsNullWhenPast() {
        val event = CalendarEvent(
            id = 1,
            title = "Standup",
            startDayKey = "2026-12-18",
            startHour = 9,
            startMinute = 0,
            endDayKey = "2026-12-18",
            endHour = 10,
            endMinute = 0,
            timezoneId = "UTC",
            reminderMinutesBefore = 10,
        )
        val after = java.time.Instant.parse("2026-12-19T12:00:00Z").toEpochMilli()
        assertNull(CalendarRecurrenceCalculator.nextReminderTriggerMillis(event, after))
    }

    @Test
    fun nextReminderTriggerFindsNextRecurringOccurrence() {
        val event = CalendarEvent(
            id = 2,
            title = "Daily review",
            startDayKey = "2026-12-18",
            startHour = 20,
            startMinute = 0,
            endDayKey = "2026-12-18",
            endHour = 20,
            endMinute = 30,
            timezoneId = "UTC",
            recurrenceKind = CalendarRecurrenceKind.DAILY,
            reminderMinutesBefore = 30,
        )
        val after = java.time.Instant.parse("2026-12-19T12:00:00Z").toEpochMilli()
        val trigger = CalendarRecurrenceCalculator.nextReminderTriggerMillis(event, after)
        assertEquals(
            java.time.Instant.parse("2026-12-19T19:30:00Z").toEpochMilli(),
            trigger,
        )
    }

    @Test
    fun nextReminderTriggerUsesEventTimezone() {
        val event = CalendarEvent(
            id = 3,
            title = "Call",
            startDayKey = "2026-12-20",
            startHour = 9,
            startMinute = 0,
            endDayKey = "2026-12-20",
            endHour = 9,
            endMinute = 30,
            timezoneId = ZoneId.of("Europe/Berlin").id,
            reminderMinutesBefore = 0,
        )
        val after = java.time.Instant.parse("2026-12-19T12:00:00Z").toEpochMilli()
        val trigger = CalendarRecurrenceCalculator.nextReminderTriggerMillis(event, after)
        assertEquals(
            java.time.Instant.parse("2026-12-20T08:00:00Z").toEpochMilli(),
            trigger,
        )
    }
}
