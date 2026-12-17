package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.HabitCompletionEntity
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitRecurrenceEntity
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.domain.habit.FakeHabitHistoryRepository
import com.habitwork.app.domain.habit.FreezeReason
import com.habitwork.app.domain.habit.ScheduleKind
import com.habitwork.app.domain.habit.toHabitSchedule
import com.habitwork.app.domain.repository.HabitRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class HistoryRulesUseCasesTest {

    private val utc = ZoneId.of("UTC")
    private val nowInstant = Instant.parse("2026-05-10T09:00:00Z")
    private val nowMillis = nowInstant.toEpochMilli()
    private val time = FixedTimeProvider(nowInstant, utc)

    private class FakeHabitRepository : HabitRepository {
        val habits = linkedMapOf<Long, HabitEntity>()
        override val allHabits: Flow<List<HabitEntity>> = MutableStateFlow(emptyList())
        override val allRecurrences: Flow<List<HabitRecurrenceEntity>> = MutableStateFlow(emptyList())
        override suspend fun getHabit(id: Long): HabitEntity? = habits[id]
        override suspend fun insertHabit(habit: HabitEntity): Long {
            habits[habit.id] = habit
            return habit.id
        }
        override suspend fun updateHabit(habit: HabitEntity) {
            habits[habit.id] = habit
        }
        override suspend fun deleteHabit(id: Long) {
            habits.remove(id)
        }
        override suspend fun insertRecurrence(recurrence: HabitRecurrenceEntity) = Unit
        override suspend fun getRecurrencesForHabit(habitId: Long): List<HabitRecurrenceEntity> = emptyList()
        override suspend fun getAllHabitsSnapshot(): List<HabitEntity> = habits.values.toList()
        override suspend fun getAllRecurrencesSnapshot(): List<HabitRecurrenceEntity> = emptyList()
    }

    private fun habit(id: Long = 1L, kind: HabitKind = HabitKind.ROUTINE) = HabitEntity(
        id = id,
        name = "Read daily",
        kind = kind,
        state = HabitState.ACTIVE,
        streakStartEpochMillis = nowMillis - 3L * 24 * 60 * 60 * 1000,
        currentStreakMillis = nowMillis - 3L * 24 * 60 * 60 * 1000,
        longestStreakMillis = 5L * 24 * 60 * 60 * 1000,
    )

    private fun schedule(
        habitId: Long = 1L,
        kind: ScheduleKind = ScheduleKind.DAILY,
        intervalDays: Int = 1,
        weekdays: String = "",
        effectiveFrom: LocalDate = LocalDate.of(2026, 5, 1),
        effectiveUntil: LocalDate? = null,
        timezoneId: String = "UTC",
        id: Long = 0L,
    ) = HabitScheduleEntity(
        id = id,
        habitId = habitId,
        kind = kind,
        intervalDays = intervalDays,
        weekdays = weekdays,
        timezoneId = timezoneId,
        effectiveFrom = effectiveFrom,
        effectiveUntil = effectiveUntil,
        createdAtEpochMillis = nowMillis,
    )

    private suspend fun setup(
        habit: HabitEntity = habit(),
        schedules: List<HabitScheduleEntity> = listOf(schedule()),
    ): Triple<FakeHabitRepository, FakeHabitHistoryRepository, FixedTimeProvider> {
        val habits = FakeHabitRepository().apply { this.habits[habit.id] = habit }
        val history = FakeHabitHistoryRepository()
        schedules.forEach { history.insertSchedule(it) }
        return Triple(habits, history, time)
    }

    @Test
    fun freezePastScheduledDayRecordsOneManualFreezeAndDuplicateReturnsExisting() = runTest {
        val (habits, history, clock) = setup()
        val useCase = FreezeHabitDayUseCase(habits, history, clock)
        val date = LocalDate.of(2026, 5, 8)

        val first = useCase(1L, date, FreezeReason.ILLNESS, "Sick") as FreezeDayOutcome.Recorded
        val second = useCase(1L, date) as FreezeDayOutcome.Recorded

        assertTrue(first.created)
        assertFalse(second.created)
        assertEquals(first.freeze.id, second.freeze.id)
        assertEquals(FreezeReason.ILLNESS, first.freeze.reason)
        assertEquals("Sick", first.freeze.note)
        assertEquals(1, history.getFreezesForHabit(1L).size)
    }

    @Test
    fun freezeDefaultsToTodayAndRejectsInvalidTargets() = runTest {
        val (habits, history, clock) = setup(
            habit = habit(),
            schedules = listOf(
                schedule(kind = ScheduleKind.WEEKDAYS, weekdays = "1,2,3,4,5")
            )
        )
        val useCase = FreezeHabitDayUseCase(habits, history, clock)
        history.insertCompletion(
            HabitCompletionEntity(
                habitId = 1L,
                scheduledLocalDate = LocalDate.of(2026, 5, 10),
                completedAtEpochMillis = nowMillis,
                timezoneId = "UTC",
            )
        )

        // 2026-05-10 is Sunday, not scheduled.
        assertEquals(
            FreezeDayOutcome.Rejected(FreezeDayRejection.NOT_SCHEDULED),
            useCase(1L),
        )
        // Completed day cannot be frozen.
        assertEquals(
            FreezeDayOutcome.Rejected(FreezeDayRejection.NOT_SCHEDULED),
            useCase(1L, LocalDate.of(2026, 5, 10)),
        )
        // Future day cannot be frozen.
        assertEquals(
            FreezeDayOutcome.Rejected(FreezeDayRejection.FUTURE_DATE),
            useCase(1L, LocalDate.of(2026, 5, 11)),
        )
        // Missing habit and missing schedule are rejected.
        assertEquals(
            FreezeDayOutcome.Rejected(FreezeDayRejection.HABIT_NOT_FOUND),
            useCase(99L),
        )
        habits.habits[2L] = habit(id = 2L)
        assertEquals(
            FreezeDayOutcome.Rejected(FreezeDayRejection.NO_SCHEDULE),
            useCase(2L),
        )
    }

    @Test
    fun freezeRejectsAbstinenceAndCompletedDay() = runTest {
        val (habits, history, clock) = setup(habit = habit(kind = HabitKind.ABSTINENCE))
        val useCase = FreezeHabitDayUseCase(habits, history, clock)

        assertEquals(
            FreezeDayOutcome.Rejected(FreezeDayRejection.NOT_ROUTINE),
            useCase(1L),
        )

        val routine = habit(id = 3L, kind = HabitKind.ROUTINE)
        habits.habits[3L] = routine
        history.insertSchedule(schedule(habitId = 3L))
        history.insertCompletion(
            HabitCompletionEntity(
                habitId = 3L,
                scheduledLocalDate = LocalDate.of(2026, 5, 9),
                completedAtEpochMillis = nowMillis,
                timezoneId = "UTC",
            )
        )
        assertEquals(
            FreezeDayOutcome.Rejected(FreezeDayRejection.ALREADY_COMPLETED),
            useCase(3L, LocalDate.of(2026, 5, 9)),
        )
    }

    @Test
    fun undoFreezeRemovesOnlyOneDay() = runTest {
        val (_, history, _) = setup()
        history.insertFreeze(
            com.habitwork.app.data.db.StreakFreezeEntity(
                habitId = 1L,
                localDate = LocalDate.of(2026, 5, 8),
                createdAtEpochMillis = nowMillis,
            )
        )
        history.insertFreeze(
            com.habitwork.app.data.db.StreakFreezeEntity(
                habitId = 1L,
                localDate = LocalDate.of(2026, 5, 9),
                createdAtEpochMillis = nowMillis,
            )
        )
        val useCase = UndoHabitFreezeUseCase(history)

        assertTrue(useCase(1L, LocalDate.of(2026, 5, 8)))
        assertFalse(useCase(1L, LocalDate.of(2026, 5, 8)))
        assertEquals(
            listOf(LocalDate.of(2026, 5, 9)),
            history.getFreezesForHabit(1L).map { it.localDate },
        )
    }

    @Test
    fun scheduleUpdateClosesOldScheduleAtYesterdayAndInsertsNewRule() = runTest {
        val (habits, history, clock) = setup()
        val useCase = UpdateHabitScheduleUseCase(habits, history, clock)

        val outcome = useCase(
            habitId = 1L,
            kind = ScheduleKind.WEEKDAYS,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        ) as ScheduleUpdateOutcome.Updated

        val schedules = history.getSchedulesForHabit(1L)
        assertEquals(2, schedules.size)
        val old = schedules.first { it.effectiveFrom == LocalDate.of(2026, 5, 1) }
        assertEquals(LocalDate.of(2026, 5, 9), old.effectiveUntil)
        assertEquals(ScheduleKind.DAILY, old.kind)

        val new = outcome.schedule
        assertEquals(LocalDate.of(2026, 5, 10), new.effectiveFrom)
        assertNull(new.effectiveUntil)
        assertEquals(ScheduleKind.WEEKDAYS, new.kind)
        assertEquals("1,3,5", new.weekdays)
        assertEquals("UTC", new.timezoneId)
        assertEquals(new, history.getSchedule(new.id))
    }

    @Test
    fun scheduleUpdateSameDayUpdatesRowInPlace() = runTest {
        val (habits, history, clock) = setup()
        val useCase = UpdateHabitScheduleUseCase(habits, history, clock)

        val first = useCase(
            habitId = 1L,
            kind = ScheduleKind.WEEKDAYS,
            weekdays = setOf(DayOfWeek.MONDAY),
        ) as ScheduleUpdateOutcome.Updated
        val second = useCase(
            habitId = 1L,
            kind = ScheduleKind.EVERY_N_DAYS,
            intervalDays = 2,
        ) as ScheduleUpdateOutcome.Updated

        assertEquals(first.schedule.id, second.schedule.id)
        assertEquals(2, history.getSchedulesForHabit(1L).size)
        val todaySchedule = history.getSchedulesForHabit(1L)
            .first { it.effectiveFrom == LocalDate.of(2026, 5, 10) }
        assertEquals(ScheduleKind.EVERY_N_DAYS, todaySchedule.kind)
        assertEquals(2, todaySchedule.intervalDays)
        assertEquals("", todaySchedule.weekdays)
    }

    @Test
    fun scheduleUpdateRejectsPastDateInvalidRuleNonRoutineAndMissingHabit() = runTest {
        val (habits, history, clock) = setup()
        val useCase = UpdateHabitScheduleUseCase(habits, history, clock)

        assertEquals(
            ScheduleUpdateOutcome.Rejected(ScheduleUpdateRejection.PAST_EFFECTIVE_DATE),
            useCase(1L, ScheduleKind.DAILY, effectiveFrom = LocalDate.of(2026, 5, 9)),
        )
        assertEquals(
            ScheduleUpdateOutcome.Rejected(ScheduleUpdateRejection.INVALID_RULE),
            useCase(1L, ScheduleKind.WEEKDAYS, weekdays = emptySet()),
        )
        assertEquals(
            ScheduleUpdateOutcome.Rejected(ScheduleUpdateRejection.INVALID_RULE),
            useCase(1L, ScheduleKind.EVERY_N_DAYS, intervalDays = 0),
        )
        assertEquals(
            ScheduleUpdateOutcome.Rejected(ScheduleUpdateRejection.HABIT_NOT_FOUND),
            useCase(99L, ScheduleKind.DAILY),
        )
        habits.habits[2L] = habit(id = 2L, kind = HabitKind.ABSTINENCE)
        assertEquals(
            ScheduleUpdateOutcome.Rejected(ScheduleUpdateRejection.NOT_ROUTINE),
            useCase(2L, ScheduleKind.DAILY),
        )
        assertEquals(1, history.getSchedulesForHabit(1L).size)
    }

    @Test
    fun refreshSnapshotStoresRoutineStreakAndAbstinenceDays() = runTest {
        val routine = habit(id = 1L)
        val abstinence = habit(id = 2L, kind = HabitKind.ABSTINENCE)
        val habits = FakeHabitRepository().apply {
            this.habits[1L] = routine
            this.habits[2L] = abstinence
        }
        val history = FakeHabitHistoryRepository()
        history.insertSchedule(schedule(habitId = 1L))
        history.insertCompletion(
            HabitCompletionEntity(
                habitId = 1L,
                scheduledLocalDate = LocalDate.of(2026, 5, 9),
                completedAtEpochMillis = nowMillis,
                timezoneId = "UTC",
            )
        )
        history.insertFreeze(
            com.habitwork.app.data.db.StreakFreezeEntity(
                habitId = 1L,
                localDate = LocalDate.of(2026, 5, 10),
                createdAtEpochMillis = nowMillis,
            )
        )
        val useCase = RefreshHabitStreakUseCase(habits, history, time)

        val routineSnapshot = useCase(1L)!!
        assertEquals(1, routineSnapshot.currentStreakDays)
        assertEquals(1, routineSnapshot.longestStreakDays)
        assertEquals(LocalDate.of(2026, 5, 10), routineSnapshot.lastComputedForDay)
        assertEquals(nowMillis, routineSnapshot.computedAtEpochMillis)
        assertEquals(routineSnapshot, history.getSnapshot(1L))

        val abstinenceSnapshot = useCase(2L)!!
        assertEquals(4, abstinenceSnapshot.currentStreakDays)
        assertEquals(5, abstinenceSnapshot.longestStreakDays)
        assertEquals(LocalDate.of(2026, 5, 10), abstinenceSnapshot.lastComputedForDay)
        assertNull(useCase(99L))
    }

    @Test
    fun historyMappingUsesScheduleEntityFields() {
        val scheduled = listOf(
            schedule(
                kind = ScheduleKind.WEEKDAYS,
                weekdays = "1,5",
                effectiveUntil = LocalDate.of(2026, 6, 30),
                timezoneId = "Europe/Berlin",
                id = 4L,
            )
        ).single()
        val mapped = scheduled.toHabitSchedule()
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), mapped.rule.weekdays)
        assertEquals("Europe/Berlin", mapped.timezoneId)
    }
}
