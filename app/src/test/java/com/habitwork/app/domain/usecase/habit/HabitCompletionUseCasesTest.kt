package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitRecurrenceEntity
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.domain.habit.CompletionSource
import com.habitwork.app.domain.habit.FakeHabitHistoryRepository
import com.habitwork.app.domain.habit.ScheduleKind
import com.habitwork.app.domain.repository.HabitRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class HabitCompletionUseCasesTest {

    private val utc = ZoneId.of("UTC")
    private val nowInstant = Instant.parse("2026-05-10T09:00:00Z")
    private val nowMillis = nowInstant.toEpochMilli()
    private val utcTime = FixedTimeProvider(nowInstant, utc)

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

    private fun habit(id: Long, kind: HabitKind = HabitKind.ROUTINE) = HabitEntity(
        id = id,
        name = "Read daily",
        kind = kind,
        state = HabitState.ACTIVE,
    )

    private fun schedule(
        habitId: Long,
        kind: ScheduleKind = ScheduleKind.DAILY,
        weekdays: String = "",
        timezoneId: String = "UTC",
        effectiveFrom: LocalDate = LocalDate.of(2026, 5, 1),
    ) = HabitScheduleEntity(
        habitId = habitId,
        kind = kind,
        intervalDays = 1,
        weekdays = weekdays,
        timezoneId = timezoneId,
        effectiveFrom = effectiveFrom,
        createdAtEpochMillis = nowMillis,
    )

    @Test
    fun completeRoutineRecordsOneManualCompletionForToday() = runTest {
        val habits = FakeHabitRepository().apply { this.habits[1L] = habit(1L) }
        val history = FakeHabitHistoryRepository()
        history.insertSchedule(schedule(1L))
        val useCase = CompleteHabitDayUseCase(habits, history, utcTime)

        val outcome = useCase(1L)

        assertTrue(outcome is CompleteDayOutcome.Recorded)
        val recorded = outcome as CompleteDayOutcome.Recorded
        assertTrue(recorded.created)
        assertTrue(recorded.completion.id > 0)
        assertEquals(1L, recorded.completion.habitId)
        assertEquals(LocalDate.of(2026, 5, 10), recorded.completion.scheduledLocalDate)
        assertEquals(nowMillis, recorded.completion.completedAtEpochMillis)
        assertEquals("UTC", recorded.completion.timezoneId)
        assertEquals(CompletionSource.MANUAL, recorded.completion.source)
        assertNull(recorded.completion.note)
        assertEquals(recorded.completion, history.getCompletion(1L, LocalDate.of(2026, 5, 10)))
    }

    @Test
    fun duplicateSameDayReturnsExistingCompletionWithoutSecondRow() = runTest {
        val habits = FakeHabitRepository().apply { this.habits[1L] = habit(1L) }
        val history = FakeHabitHistoryRepository()
        history.insertSchedule(schedule(1L))
        val useCase = CompleteHabitDayUseCase(habits, history, utcTime)

        val first = useCase(1L) as CompleteDayOutcome.Recorded
        val second = useCase(1L) as CompleteDayOutcome.Recorded

        assertTrue(first.created)
        assertFalse(second.created)
        assertEquals(first.completion.id, second.completion.id)
        assertEquals(1, history.getCompletionsForHabit(1L).size)
    }

    @Test
    fun completeRejectsAbstinenceHabit() = runTest {
        val habits = FakeHabitRepository().apply { this.habits[1L] = habit(1L, HabitKind.ABSTINENCE) }
        val history = FakeHabitHistoryRepository()
        history.insertSchedule(schedule(1L))
        val useCase = CompleteHabitDayUseCase(habits, history, utcTime)

        val outcome = useCase(1L)

        assertEquals(
            CompleteDayOutcome.Rejected(CompleteDayRejection.NOT_ROUTINE),
            outcome,
        )
        assertTrue(history.getCompletionsForHabit(1L).isEmpty())
    }

    @Test
    fun completeRejectsUnscheduledDate() = runTest {
        val habits = FakeHabitRepository().apply { this.habits[1L] = habit(1L) }
        val history = FakeHabitHistoryRepository()
        history.insertSchedule(
            schedule(1L, kind = ScheduleKind.WEEKDAYS, weekdays = "1,2,3,4,5")
        )
        val useCase = CompleteHabitDayUseCase(habits, history, utcTime)

        // 2026-05-10 is a Sunday.
        val outcome = useCase(1L)

        assertEquals(
            CompleteDayOutcome.Rejected(CompleteDayRejection.NOT_SCHEDULED),
            outcome,
        )
        assertTrue(history.getCompletionsForHabit(1L).isEmpty())
    }

    @Test
    fun completeRejectsFutureDate() = runTest {
        val habits = FakeHabitRepository().apply { this.habits[1L] = habit(1L) }
        val history = FakeHabitHistoryRepository()
        history.insertSchedule(schedule(1L))
        val useCase = CompleteHabitDayUseCase(habits, history, utcTime)

        val outcome = useCase(1L, LocalDate.of(2026, 5, 11))

        assertEquals(
            CompleteDayOutcome.Rejected(CompleteDayRejection.FUTURE_DATE),
            outcome,
        )
        assertNull(history.getCompletion(1L, LocalDate.of(2026, 5, 11)))
    }

    @Test
    fun completeAllowsPastScheduledDate() = runTest {
        val habits = FakeHabitRepository().apply { this.habits[1L] = habit(1L) }
        val history = FakeHabitHistoryRepository()
        history.insertSchedule(schedule(1L))
        val useCase = CompleteHabitDayUseCase(habits, history, utcTime)

        val pastDate = LocalDate.of(2026, 5, 8)
        val outcome = useCase(1L, pastDate) as CompleteDayOutcome.Recorded

        assertTrue(outcome.created)
        assertEquals(pastDate, outcome.completion.scheduledLocalDate)
        assertEquals(outcome.completion, history.getCompletion(1L, pastDate))
    }

    @Test
    fun completeRejectsMissingHabitAndMissingSchedule() = runTest {
        val habits = FakeHabitRepository().apply { this.habits[2L] = habit(2L) }
        val history = FakeHabitHistoryRepository()
        val useCase = CompleteHabitDayUseCase(habits, history, utcTime)

        assertEquals(
            CompleteDayOutcome.Rejected(CompleteDayRejection.HABIT_NOT_FOUND),
            useCase(99L),
        )
        assertEquals(
            CompleteDayOutcome.Rejected(CompleteDayRejection.NO_SCHEDULE),
            useCase(2L),
        )
    }

    @Test
    fun completeDefaultsToScheduleTimezoneToday() = runTest {
        val lateUtc = FixedTimeProvider(Instant.parse("2026-05-10T20:00:00Z"), utc)
        val habits = FakeHabitRepository().apply { this.habits[1L] = habit(1L) }
        val history = FakeHabitHistoryRepository()
        history.insertSchedule(schedule(1L, timezoneId = "Pacific/Auckland"))
        val useCase = CompleteHabitDayUseCase(habits, history, lateUtc)

        val recorded = useCase(1L) as CompleteDayOutcome.Recorded

        assertEquals(LocalDate.of(2026, 5, 11), recorded.completion.scheduledLocalDate)
        assertEquals("Pacific/Auckland", recorded.completion.timezoneId)
    }

    @Test
    fun completeRejectsDateBeforeScheduleStarts() = runTest {
        val habits = FakeHabitRepository().apply { this.habits[1L] = habit(1L) }
        val history = FakeHabitHistoryRepository()
        history.insertSchedule(schedule(1L, effectiveFrom = LocalDate.of(2026, 5, 10)))
        val useCase = CompleteHabitDayUseCase(habits, history, utcTime)

        assertEquals(
            CompleteDayOutcome.Rejected(CompleteDayRejection.NOT_SCHEDULED),
            useCase(1L, LocalDate.of(2026, 5, 9)),
        )
    }

    @Test
    fun undoDeletesCompletionAndReturnsFalseWhenMissing() = runTest {
        val history = FakeHabitHistoryRepository()
        val useCase = UndoHabitCompletionUseCase(history)
        history.insertCompletion(
            com.habitwork.app.data.db.HabitCompletionEntity(
                habitId = 1L,
                scheduledLocalDate = LocalDate.of(2026, 5, 10),
                completedAtEpochMillis = nowMillis,
                timezoneId = "UTC",
            )
        )

        assertTrue(useCase(1L, LocalDate.of(2026, 5, 10)))
        assertNull(history.getCompletion(1L, LocalDate.of(2026, 5, 10)))
        assertFalse(useCase(1L, LocalDate.of(2026, 5, 10)))
    }

    @Test
    fun undoOnOneDateKeepsOtherCompletions() = runTest {
        val history = FakeHabitHistoryRepository()
        val useCase = UndoHabitCompletionUseCase(history)
        listOf(LocalDate.of(2026, 5, 8), LocalDate.of(2026, 5, 9)).forEach { date ->
            history.insertCompletion(
                com.habitwork.app.data.db.HabitCompletionEntity(
                    habitId = 1L,
                    scheduledLocalDate = date,
                    completedAtEpochMillis = nowMillis,
                    timezoneId = "UTC",
                )
            )
        }

        assertTrue(useCase(1L, LocalDate.of(2026, 5, 8)))
        assertEquals(
            listOf(LocalDate.of(2026, 5, 9)),
            history.getCompletionsForHabit(1L).map { it.scheduledLocalDate },
        )
    }
}
