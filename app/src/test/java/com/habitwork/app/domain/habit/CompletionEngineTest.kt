package com.habitwork.app.domain.habit

import com.habitwork.app.data.db.HabitScheduleEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CompletionEngineTest {

    private val utc = ZoneId.of("UTC")
    private val daily = ScheduleRule(
        kind = ScheduleKind.DAILY,
        effectiveFrom = LocalDate.of(2026, 5, 1),
    )
    private val weekdays = ScheduleRule(
        kind = ScheduleKind.WEEKDAYS,
        effectiveFrom = LocalDate.of(2026, 5, 1),
        weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
    )

    @Test
    fun dailyRoutineMarksMissedPastDueTodayAndFutureScheduled() {
        val today = LocalDate.of(2026, 5, 10)
        val records = CompletionEngine.historyFor(
            schedules = listOf(daily),
            completedDates = setOf(LocalDate.of(2026, 5, 8)),
            frozenDates = emptySet(),
            fromInclusive = LocalDate.of(2026, 5, 8),
            toInclusive = LocalDate.of(2026, 5, 12),
            today = today,
        )

        assertEquals(
            listOf(
                LocalDate.of(2026, 5, 8) to CompletionDayStatus.COMPLETED,
                LocalDate.of(2026, 5, 9) to CompletionDayStatus.MISSED,
                LocalDate.of(2026, 5, 10) to CompletionDayStatus.DUE_TODAY,
                LocalDate.of(2026, 5, 11) to CompletionDayStatus.SCHEDULED,
                LocalDate.of(2026, 5, 12) to CompletionDayStatus.SCHEDULED,
            ),
            records.map { it.date to it.status },
        )
    }

    @Test
    fun weekdayScheduleMarksNonScheduledDaysAsNotScheduled() {
        val today = LocalDate.of(2026, 5, 10) // Sunday
        val records = CompletionEngine.historyFor(
            schedules = listOf(weekdays),
            completedDates = emptySet(),
            frozenDates = emptySet(),
            fromInclusive = LocalDate.of(2026, 5, 8), // Friday
            toInclusive = LocalDate.of(2026, 5, 11), // Monday
            today = today,
        )

        assertEquals(
            listOf(
                LocalDate.of(2026, 5, 8) to CompletionDayStatus.MISSED,
                LocalDate.of(2026, 5, 9) to CompletionDayStatus.NOT_SCHEDULED,
                LocalDate.of(2026, 5, 10) to CompletionDayStatus.NOT_SCHEDULED,
                LocalDate.of(2026, 5, 11) to CompletionDayStatus.SCHEDULED,
            ),
            records.map { it.date to it.status },
        )
    }

    @Test
    fun frozenPastDayIsFrozenAndCompletionWinsOverSchedule() {
        val today = LocalDate.of(2026, 5, 10)

        assertEquals(
            CompletionDayStatus.FROZEN,
            CompletionEngine.statusFor(
                date = LocalDate.of(2026, 5, 9),
                today = today,
                isScheduled = true,
                isCompleted = false,
                isFrozen = true,
            ),
        )
        // A completion row stays visible even when the current schedule does not cover the date.
        assertEquals(
            CompletionDayStatus.COMPLETED,
            CompletionEngine.statusFor(
                date = LocalDate.of(2026, 4, 30),
                today = today,
                isScheduled = false,
                isCompleted = true,
                isFrozen = true,
            ),
        )
        assertEquals(
            CompletionDayStatus.NOT_SCHEDULED,
            CompletionEngine.statusFor(
                date = LocalDate.of(2026, 5, 10),
                today = today,
                isScheduled = false,
                isCompleted = false,
            ),
        )
    }

    @Test
    fun missedDatesExcludeTodayFrozenCompletedAndFuture() {
        val today = LocalDate.of(2026, 5, 10)
        val missed = CompletionEngine.missedDates(
            fromInclusive = LocalDate.of(2026, 5, 6),
            toInclusive = LocalDate.of(2026, 5, 12),
            today = today,
            schedules = listOf(daily),
            completedDates = setOf(LocalDate.of(2026, 5, 8)),
            frozenDates = setOf(LocalDate.of(2026, 5, 9)),
        )

        assertEquals(
            listOf(LocalDate.of(2026, 5, 6), LocalDate.of(2026, 5, 7)),
            missed,
        )
    }

    @Test
    fun missedDatesFollowEveryNDaysRuleAndLeapDay() {
        val rule = ScheduleRule(
            kind = ScheduleKind.EVERY_N_DAYS,
            effectiveFrom = LocalDate.of(2024, 2, 28),
            intervalDays = 2,
        )
        val missed = CompletionEngine.missedDates(
            fromInclusive = LocalDate.of(2024, 2, 28),
            toInclusive = LocalDate.of(2024, 3, 3),
            today = LocalDate.of(2024, 3, 3),
            schedules = listOf(rule),
            completedDates = emptySet(),
        )

        assertEquals(
            listOf(
                LocalDate.of(2024, 2, 28),
                LocalDate.of(2024, 3, 1),
            ),
            missed,
        )
    }

    @Test
    fun historyReturnsEmptyWhenEndBeforeStart() {
        assertTrue(
            CompletionEngine.historyFor(
                schedules = listOf(daily),
                completedDates = emptySet(),
                frozenDates = emptySet(),
                fromInclusive = LocalDate.of(2026, 5, 10),
                toInclusive = LocalDate.of(2026, 5, 9),
                today = LocalDate.of(2026, 5, 10),
            ).isEmpty()
        )
    }

    @Test
    fun projectorBuildsRoutineHistoryAndTodayStatus() {
        val schedule = HabitSchedule(
            habitId = 1L,
            rule = daily,
            timezoneId = "UTC",
        )
        val projection = HabitCompletionProjector.project(
            isRoutine = true,
            schedules = listOf(schedule),
            completedDates = setOf(LocalDate.of(2026, 5, 8)),
            frozenDates = emptySet(),
            nowInstant = Instant.parse("2026-05-10T09:00:00Z"),
            fallbackZoneId = "UTC",
            days = 5,
        )

        assertEquals(LocalDate.of(2026, 5, 10), projection.today)
        assertTrue(projection.todayScheduled)
        assertFalse(projection.completedToday)
        assertEquals(CompletionDayStatus.DUE_TODAY, projection.todayStatus)
        assertEquals(5, projection.recentDays.size)
        assertEquals(LocalDate.of(2026, 5, 6), projection.recentDays.first().date)
        assertEquals(LocalDate.of(2026, 5, 10), projection.recentDays.last().date)
        assertEquals(CompletionDayStatus.COMPLETED, projection.recentDays[2].status)
        assertEquals(CompletionDayStatus.MISSED, projection.recentDays[3].status)
    }

    @Test
    fun projectorReportsCompletedToday() {
        val schedule = HabitSchedule(habitId = 1L, rule = daily, timezoneId = "UTC")
        val projection = HabitCompletionProjector.project(
            isRoutine = true,
            schedules = listOf(schedule),
            completedDates = setOf(LocalDate.of(2026, 5, 10)),
            frozenDates = emptySet(),
            nowInstant = Instant.parse("2026-05-10T09:00:00Z"),
            fallbackZoneId = "UTC",
            days = 3,
        )

        assertTrue(projection.completedToday)
        assertEquals(CompletionDayStatus.COMPLETED, projection.todayStatus)
        assertEquals(CompletionDayStatus.COMPLETED, projection.recentDays.last().status)
    }

    @Test
    fun projectorReturnsNoDailyStatusForAbstinence() {
        val schedule = HabitSchedule(habitId = 1L, rule = daily, timezoneId = "UTC")
        val projection = HabitCompletionProjector.project(
            isRoutine = false,
            schedules = listOf(schedule),
            completedDates = setOf(LocalDate.of(2026, 5, 10)),
            frozenDates = emptySet(),
            nowInstant = Instant.parse("2026-05-10T09:00:00Z"),
            fallbackZoneId = "UTC",
            days = 5,
        )

        assertFalse(projection.todayScheduled)
        assertFalse(projection.completedToday)
        assertNull(projection.todayStatus)
        assertTrue(projection.recentDays.isEmpty())
    }

    @Test
    fun projectorUsesScheduleTimezoneForToday() {
        val auckland = HabitSchedule(
            habitId = 1L,
            rule = daily,
            timezoneId = "Pacific/Auckland",
        )
        val projection = HabitCompletionProjector.project(
            isRoutine = true,
            schedules = listOf(auckland),
            completedDates = emptySet(),
            frozenDates = setOf(LocalDate.of(2026, 5, 10)),
            nowInstant = Instant.parse("2026-05-10T20:00:00Z"),
            fallbackZoneId = "UTC",
            days = 3,
        )

        // 2026-05-10T20:00Z is 2026-05-11 in Pacific/Auckland.
        assertEquals(LocalDate.of(2026, 5, 11), projection.today)
        assertEquals(CompletionDayStatus.DUE_TODAY, projection.todayStatus)
        assertEquals(LocalDate.of(2026, 5, 11), projection.recentDays.last().date)
        assertEquals(CompletionDayStatus.FROZEN, projection.recentDays[1].status)
    }

    @Test
    fun projectorFallsBackToDeviceZoneWithoutSchedule() {
        val projection = HabitCompletionProjector.project(
            isRoutine = true,
            schedules = emptyList(),
            completedDates = emptySet(),
            frozenDates = emptySet(),
            nowInstant = Instant.parse("2026-05-10T20:00:00Z"),
            fallbackZoneId = "UTC",
            days = 3,
        )

        assertEquals(LocalDate.of(2026, 5, 10), projection.today)
        assertFalse(projection.todayScheduled)
        assertEquals(CompletionDayStatus.NOT_SCHEDULED, projection.todayStatus)
        assertTrue(projection.recentDays.all { it.status == CompletionDayStatus.NOT_SCHEDULED })
        assertThrows(IllegalArgumentException::class.java) {
            HabitCompletionProjector.project(
                isRoutine = true,
                schedules = emptyList(),
                completedDates = emptySet(),
                frozenDates = emptySet(),
                nowInstant = Instant.parse("2026-05-10T20:00:00Z"),
                fallbackZoneId = "UTC",
                days = 0,
            )
        }
    }

    @Test
    fun weekdayCodecRoundTripsAndRejectsInvalidValues() {
        val days = setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)
        assertEquals("1,3,5", WeekdayCodec.encode(days))
        assertEquals(days, WeekdayCodec.decode("1,3,5"))
        assertEquals(emptySet<DayOfWeek>(), WeekdayCodec.decode(""))

        assertThrows(IllegalArgumentException::class.java) { WeekdayCodec.decode("8") }
        assertThrows(IllegalArgumentException::class.java) { WeekdayCodec.decode("x") }
    }

    @Test
    fun scheduleEntityMapsToDomainSchedule() {
        val entity = HabitScheduleEntity(
            id = 4L,
            habitId = 2L,
            kind = ScheduleKind.WEEKDAYS,
            weekdays = "1,5",
            timezoneId = "Europe/Berlin",
            effectiveFrom = LocalDate.of(2026, 5, 1),
            effectiveUntil = LocalDate.of(2026, 6, 30),
            createdAtEpochMillis = 1000L,
        )

        val mapped = entity.toHabitSchedule()
        assertEquals(4L, mapped.id)
        assertEquals(2L, mapped.habitId)
        assertEquals(ScheduleKind.WEEKDAYS, mapped.rule.kind)
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), mapped.rule.weekdays)
        assertEquals(LocalDate.of(2026, 6, 30), mapped.rule.effectiveUntil)
        assertEquals("Europe/Berlin", mapped.timezoneId)
    }
}
