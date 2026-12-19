package com.habitwork.app.domain.task

import com.habitwork.app.data.db.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class TaskRecurrenceTest {

    @Test
    fun noneRecurrenceHasNoNextDay() {
        assertNull(
            TaskRecurrenceCalculator.nextDayKey(
                currentDayKey = "2026-05-10",
                kind = TaskRecurrenceKind.NONE,
            )
        )
    }

    @Test
    fun dailyRecurrenceMovesToNextDay() {
        assertEquals(
            "2026-05-11",
            TaskRecurrenceCalculator.nextDayKey("2026-05-10", TaskRecurrenceKind.DAILY)
        )
    }

    @Test
    fun weekdayRecurrenceSkipsWeekend() {
        // 2026-05-08 is Friday, 2026-05-09 is Saturday.
        assertEquals(
            "2026-05-11",
            TaskRecurrenceCalculator.nextDayKey("2026-05-08", TaskRecurrenceKind.WEEKDAYS)
        )
        assertEquals(
            "2026-05-11",
            TaskRecurrenceCalculator.nextDayKey("2026-05-09", TaskRecurrenceKind.WEEKDAYS)
        )
        assertEquals(
            "2026-05-12",
            TaskRecurrenceCalculator.nextDayKey("2026-05-11", TaskRecurrenceKind.WEEKDAYS)
        )
    }

    @Test
    fun everyNDaysRecurrenceHonorsInterval() {
        assertEquals(
            "2026-05-13",
            TaskRecurrenceCalculator.nextDayKey(
                currentDayKey = "2026-05-10",
                kind = TaskRecurrenceKind.EVERY_N_DAYS,
                intervalDays = 3,
            )
        )
    }

    @Test
    fun monthlyRecurrenceClampsToMonthEndAndHandlesLeapDay() {
        assertEquals(
            "2026-02-28",
            TaskRecurrenceCalculator.nextDayKey("2026-01-31", TaskRecurrenceKind.MONTHLY)
        )
        assertEquals(
            "2024-02-29",
            TaskRecurrenceCalculator.nextDayKey("2024-01-31", TaskRecurrenceKind.MONTHLY)
        )
        assertEquals(
            "2026-01-31",
            TaskRecurrenceCalculator.nextDayKey("2025-12-31", TaskRecurrenceKind.MONTHLY)
        )
    }

    @Test
    fun reminderTriggerUsesLocalTimeAndTimezone() {
        val utc = TaskRecurrenceCalculator.reminderTriggerMillis(
            dayKey = "2026-05-10",
            hour = 9,
            minute = 0,
            zone = ZoneId.of("UTC"),
        )
        val berlin = TaskRecurrenceCalculator.reminderTriggerMillis(
            dayKey = "2026-05-10",
            hour = 9,
            minute = 0,
            zone = ZoneId.of("Europe/Berlin"),
        )
        assertEquals(Instant.parse("2026-05-10T09:00:00Z").toEpochMilli(), utc)
        assertEquals(Instant.parse("2026-05-10T07:00:00Z").toEpochMilli(), berlin)
    }

    @Test
    fun reminderTriggerMovesForwardAcrossDstGap() {
        val trigger = TaskRecurrenceCalculator.reminderTriggerMillis(
            dayKey = "2026-03-29",
            hour = 2,
            minute = 30,
            zone = ZoneId.of("Europe/Berlin"),
        )
        assertEquals(Instant.parse("2026-03-29T01:30:00Z").toEpochMilli(), trigger)
    }

    @Test
    fun overdueIsDerivedOnlyForPendingActiveTasksBeforeToday() {
        val today = LocalDate.of(2026, 5, 10)
        assertTrue(
            TaskRecurrenceCalculator.isOverdue(
                "2026-05-09", TaskStatus.PENDING, archived = false, today = today
            )
        )
        assertFalse(
            TaskRecurrenceCalculator.isOverdue(
                "2026-05-10", TaskStatus.PENDING, archived = false, today = today
            )
        )
        assertFalse(
            TaskRecurrenceCalculator.isOverdue(
                "2026-05-09", TaskStatus.DONE, archived = false, today = today
            )
        )
        assertFalse(
            TaskRecurrenceCalculator.isOverdue(
                "2026-05-09", TaskStatus.PENDING, archived = true, today = today
            )
        )
    }
}
