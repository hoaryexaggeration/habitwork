package com.habitwork.app.domain.habit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ScheduleRuleTest {

    @Test
    fun dailyRuleSchedulesEveryDateInRange() {
        val rule = ScheduleRule(
            kind = ScheduleKind.DAILY,
            effectiveFrom = LocalDate.of(2026, 5, 1),
            effectiveUntil = LocalDate.of(2026, 5, 3),
        )

        assertFalse(rule.isScheduledOn(LocalDate.of(2026, 4, 30)))
        assertTrue(rule.isScheduledOn(LocalDate.of(2026, 5, 1)))
        assertTrue(rule.isScheduledOn(LocalDate.of(2026, 5, 2)))
        assertTrue(rule.isScheduledOn(LocalDate.of(2026, 5, 3)))
        assertFalse(rule.isScheduledOn(LocalDate.of(2026, 5, 4)))
    }

    @Test
    fun dailyRuleWithoutEndDateStaysOpen() {
        val rule = ScheduleRule(
            kind = ScheduleKind.DAILY,
            effectiveFrom = LocalDate.of(2026, 5, 1),
        )

        assertTrue(rule.isScheduledOn(LocalDate.of(2030, 1, 1)))
    }

    @Test
    fun weekdaysRuleSchedulesOnlySelectedDays() {
        val rule = ScheduleRule(
            kind = ScheduleKind.WEEKDAYS,
            effectiveFrom = LocalDate.of(2026, 5, 4), // Monday
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        )

        assertTrue(rule.isScheduledOn(LocalDate.of(2026, 5, 4)))
        assertFalse(rule.isScheduledOn(LocalDate.of(2026, 5, 5)))
        assertTrue(rule.isScheduledOn(LocalDate.of(2026, 5, 6)))
        assertFalse(rule.isScheduledOn(LocalDate.of(2026, 5, 7)))
        assertTrue(rule.isScheduledOn(LocalDate.of(2026, 5, 8)))
        assertFalse(rule.isScheduledOn(LocalDate.of(2026, 5, 9)))
    }

    @Test
    fun weekdaysRuleRespectsEffectiveRange() {
        val rule = ScheduleRule(
            kind = ScheduleKind.WEEKDAYS,
            effectiveFrom = LocalDate.of(2026, 5, 6), // Wednesday
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
            effectiveUntil = LocalDate.of(2026, 5, 13), // Wednesday
        )

        assertFalse(rule.isScheduledOn(LocalDate.of(2026, 5, 4)))
        assertTrue(rule.isScheduledOn(LocalDate.of(2026, 5, 6)))
        assertTrue(rule.isScheduledOn(LocalDate.of(2026, 5, 11)))
        assertTrue(rule.isScheduledOn(LocalDate.of(2026, 5, 13)))
        assertFalse(rule.isScheduledOn(LocalDate.of(2026, 5, 18)))
    }

    @Test
    fun everyNDaysRuleAnchorsAtEffectiveFrom() {
        val rule = ScheduleRule(
            kind = ScheduleKind.EVERY_N_DAYS,
            effectiveFrom = LocalDate.of(2026, 5, 1),
            intervalDays = 3,
        )

        assertFalse(rule.isScheduledOn(LocalDate.of(2026, 5, 2)))
        assertFalse(rule.isScheduledOn(LocalDate.of(2026, 5, 3)))
        assertTrue(rule.isScheduledOn(LocalDate.of(2026, 5, 4)))
        assertTrue(rule.isScheduledOn(LocalDate.of(2026, 5, 7)))
        assertFalse(rule.isScheduledOn(LocalDate.of(2026, 5, 8)))
    }

    @Test
    fun everyNDaysRuleHandlesLeapDayAndYearBoundary() {
        val rule = ScheduleRule(
            kind = ScheduleKind.EVERY_N_DAYS,
            effectiveFrom = LocalDate.of(2024, 2, 28),
            intervalDays = 2,
        )

        assertTrue(rule.isScheduledOn(LocalDate.of(2024, 2, 28)))
        assertFalse(rule.isScheduledOn(LocalDate.of(2024, 2, 29)))
        assertTrue(rule.isScheduledOn(LocalDate.of(2024, 3, 1)))
        assertFalse(rule.isScheduledOn(LocalDate.of(2024, 3, 2)))
    }

    @Test
    fun dailyRuleIncludesLeapDay() {
        val rule = ScheduleRule(
            kind = ScheduleKind.DAILY,
            effectiveFrom = LocalDate.of(2024, 2, 28),
            effectiveUntil = LocalDate.of(2024, 3, 1),
        )

        assertEquals(
            listOf(
                LocalDate.of(2024, 2, 28),
                LocalDate.of(2024, 2, 29),
                LocalDate.of(2024, 3, 1),
            ),
            rule.scheduledDatesBetween(LocalDate.of(2024, 2, 1), LocalDate.of(2024, 3, 31)),
        )
    }

    @Test
    fun scheduledDatesBetweenReturnsMatchingDatesInOrder() {
        val rule = ScheduleRule(
            kind = ScheduleKind.WEEKDAYS,
            effectiveFrom = LocalDate.of(2026, 5, 1),
            weekdays = setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY),
        )

        assertEquals(
            listOf(
                LocalDate.of(2026, 5, 5),
                LocalDate.of(2026, 5, 7),
                LocalDate.of(2026, 5, 12),
            ),
            rule.scheduledDatesBetween(LocalDate.of(2026, 5, 4), LocalDate.of(2026, 5, 13)),
        )
    }

    @Test
    fun scheduledDatesBetweenReturnsEmptyWhenEndBeforeStart() {
        val rule = ScheduleRule(
            kind = ScheduleKind.DAILY,
            effectiveFrom = LocalDate.of(2026, 5, 1),
        )

        assertTrue(
            rule.scheduledDatesBetween(LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 9))
                .isEmpty()
        )
    }

    @Test
    fun singleDayRangeSchedulesOnlyThatDay() {
        val rule = ScheduleRule(
            kind = ScheduleKind.DAILY,
            effectiveFrom = LocalDate.of(2026, 5, 1),
            effectiveUntil = LocalDate.of(2026, 5, 1),
        )

        assertTrue(rule.isScheduledOn(LocalDate.of(2026, 5, 1)))
        assertFalse(rule.isScheduledOn(LocalDate.of(2026, 5, 2)))
    }

    @Test
    fun invalidRuleShapesAreRejected() {
        val start = LocalDate.of(2026, 5, 1)

        assertThrows(IllegalArgumentException::class.java) {
            ScheduleRule(ScheduleKind.DAILY, start, intervalDays = 2)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleRule(ScheduleKind.DAILY, start, weekdays = setOf(DayOfWeek.MONDAY))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleRule(ScheduleKind.WEEKDAYS, start, weekdays = emptySet())
        }
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleRule(
                ScheduleKind.WEEKDAYS,
                start,
                intervalDays = 2,
                weekdays = setOf(DayOfWeek.MONDAY),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleRule(ScheduleKind.EVERY_N_DAYS, start, intervalDays = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleRule(
                ScheduleKind.EVERY_N_DAYS,
                start,
                weekdays = setOf(DayOfWeek.MONDAY),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleRule(
                ScheduleKind.DAILY,
                start,
                effectiveUntil = LocalDate.of(2026, 4, 30),
            )
        }
    }

    @Test
    fun domainModelsHoldTimezoneAndDateValues() {
        val schedule = HabitSchedule(
            habitId = 1L,
            rule = ScheduleRule(ScheduleKind.DAILY, LocalDate.of(2026, 5, 1)),
            timezoneId = "Europe/Berlin",
        )
        val completion = HabitCompletion(
            habitId = 1L,
            scheduledLocalDate = LocalDate.of(2026, 5, 1),
            completedAtEpochMillis = 1_780_000_000_000L,
            timezoneId = "Europe/Berlin",
        )
        val relapse = HabitRelapse(
            habitId = 1L,
            occurredAtEpochMillis = 1_780_000_000_000L,
            localDate = LocalDate.of(2026, 5, 1),
            timezoneId = "Europe/Berlin",
            recoveredAtEpochMillis = 1_780_100_000_000L,
        )
        val freeze = StreakFreeze(
            habitId = 1L,
            localDate = LocalDate.of(2026, 5, 2),
            createdAtEpochMillis = 1_780_000_000_000L,
        )
        val snapshot = HabitStreakSnapshot(
            habitId = 1L,
            currentStreakDays = 3,
            longestStreakDays = 5,
            lastComputedForDay = LocalDate.of(2026, 5, 3),
            computedAtEpochMillis = 1_780_000_000_000L,
        )

        assertEquals("Europe/Berlin", schedule.timezoneId)
        assertEquals(CompletionSource.MANUAL, completion.source)
        assertEquals(1_780_100_000_000L, relapse.recoveredAtEpochMillis)
        assertEquals(FreezeReason.MANUAL, freeze.reason)
        assertEquals(5, snapshot.longestStreakDays)
    }

    @Test
    fun invalidDomainRecordsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            HabitCompletion(
                habitId = 0L,
                scheduledLocalDate = LocalDate.of(2026, 5, 1),
                completedAtEpochMillis = 0L,
                timezoneId = "UTC",
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            HabitStreakSnapshot(
                habitId = 1L,
                currentStreakDays = -1,
                longestStreakDays = 0,
                lastComputedForDay = LocalDate.of(2026, 5, 1),
                computedAtEpochMillis = 0L,
            )
        }
    }
}
