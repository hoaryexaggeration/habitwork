package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitCompletionEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.domain.habit.CompletionSource
import com.habitwork.app.domain.habit.toHabitSchedule
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import java.time.LocalDate
import java.time.ZoneId

sealed class CompleteDayOutcome {
    data class Recorded(
        val completion: HabitCompletionEntity,
        val created: Boolean,
    ) : CompleteDayOutcome()

    data class Rejected(val reason: CompleteDayRejection) : CompleteDayOutcome()
}

enum class CompleteDayRejection {
    HABIT_NOT_FOUND,
    NOT_ROUTINE,
    NO_SCHEDULE,
    NOT_SCHEDULED,
    FUTURE_DATE,
}

/**
 * Records a routine habit completion for one scheduled local date.
 * Defaults to today in the schedule timezone. Past scheduled dates may be
 * filled in. A duplicate for the same habit and date returns the existing row.
 */
class CompleteHabitDayUseCase(
    private val habitRepository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        habitId: Long,
        date: LocalDate? = null,
    ): CompleteDayOutcome {
        val habit = habitRepository.getHabit(habitId)
            ?: return CompleteDayOutcome.Rejected(CompleteDayRejection.HABIT_NOT_FOUND)
        if (habit.kind != HabitKind.ROUTINE) {
            return CompleteDayOutcome.Rejected(CompleteDayRejection.NOT_ROUTINE)
        }

        val scheduleEntities = historyRepository.getSchedulesForHabit(habitId)
        if (scheduleEntities.isEmpty()) {
            return CompleteDayOutcome.Rejected(CompleteDayRejection.NO_SCHEDULE)
        }
        val schedules = scheduleEntities.map { it.toHabitSchedule() }

        val zone = ZoneId.of(schedules.first().timezoneId)
        val today = timeProvider.nowInstant().atZone(zone).toLocalDate()
        val targetDate = date ?: today
        if (targetDate.isAfter(today)) {
            return CompleteDayOutcome.Rejected(CompleteDayRejection.FUTURE_DATE)
        }

        val schedule = schedules.firstOrNull { it.rule.isScheduledOn(targetDate) }
            ?: return CompleteDayOutcome.Rejected(CompleteDayRejection.NOT_SCHEDULED)

        val existing = historyRepository.getCompletion(habitId, targetDate)
        if (existing != null) {
            return CompleteDayOutcome.Recorded(existing, created = false)
        }

        val completion = HabitCompletionEntity(
            habitId = habitId,
            scheduledLocalDate = targetDate,
            completedAtEpochMillis = timeProvider.nowMillis(),
            timezoneId = schedule.timezoneId,
            source = CompletionSource.MANUAL,
            note = null,
        )
        val id = historyRepository.insertCompletion(completion)
        return CompleteDayOutcome.Recorded(completion.copy(id = id), created = true)
    }
}
