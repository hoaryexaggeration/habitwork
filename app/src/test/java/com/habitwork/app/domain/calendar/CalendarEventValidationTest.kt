package com.habitwork.app.domain.calendar

import org.junit.Assert.assertThrows
import org.junit.Test

class CalendarEventValidationTest {

    private fun timedEvent(
        title: String = "Event",
        startHour: Int? = 9,
        startMinute: Int? = 0,
        endDayKey: String = "2026-12-20",
        endHour: Int? = 10,
        endMinute: Int? = 0,
        allDay: Boolean = false,
        timezoneId: String = "UTC",
        recurrenceIntervalDays: Int = 1,
        recurrenceUntilDayKey: String? = null,
        reminderMinutesBefore: Int? = null,
    ): CalendarEvent = CalendarEvent(
        title = title,
        startDayKey = "2026-12-20",
        startHour = startHour,
        startMinute = startMinute,
        endDayKey = endDayKey,
        endHour = endHour,
        endMinute = endMinute,
        allDay = allDay,
        timezoneId = timezoneId,
        recurrenceIntervalDays = recurrenceIntervalDays,
        recurrenceUntilDayKey = recurrenceUntilDayKey,
        reminderMinutesBefore = reminderMinutesBefore,
    )

    @Test
    fun validTimedEventIsAccepted() {
        timedEvent()
    }

    @Test
    fun blankTitleIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { timedEvent(title = "  ") }
    }

    @Test
    fun endBeforeStartIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            timedEvent(endDayKey = "2026-12-19")
        }
        assertThrows(IllegalArgumentException::class.java) {
            timedEvent(startHour = 10, startMinute = 0, endHour = 9, endMinute = 0)
        }
    }

    @Test
    fun timedEventWithoutTimesIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            timedEvent(startHour = null, startMinute = null)
        }
    }

    @Test
    fun allDayEventWithTimesIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            timedEvent(allDay = true)
        }
    }

    @Test
    fun allDayEventWithReminderIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            CalendarEvent(
                title = "All day",
                startDayKey = "2026-12-20",
                endDayKey = "2026-12-20",
                allDay = true,
                timezoneId = "UTC",
                reminderMinutesBefore = 10,
            )
        }
    }

    @Test
    fun badIntervalAndTimezoneAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            timedEvent(recurrenceIntervalDays = 0)
        }
        assertThrows(java.time.zone.ZoneRulesException::class.java) {
            timedEvent(timezoneId = "Not/AZone")
        }
    }

    @Test
    fun reminderTooFarBeforeStartIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            timedEvent(reminderMinutesBefore = 61)
        }
    }

    @Test
    fun recurrenceEndBeforeStartIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            timedEvent(recurrenceUntilDayKey = "2026-12-19")
        }
    }
}
