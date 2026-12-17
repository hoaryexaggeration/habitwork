package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.StreakFreezeEntity
import com.habitwork.app.domain.habit.FreezeReason
import com.habitwork.app.domain.habit.StreakEngine
import com.habitwork.app.domain.habit.toHabitSchedule
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import java.time.LocalDate

sealed class FreezeDayOutcome {
    data class Recorded(
        val freeze: StreakFreezeEntity,
        val created: Boolean,
    ) : FreezeDayOutcome()

    data class Rejected(val reason: FreezeDayRejection) : FreezeDayOutcome()
}

enum class FreezeDayRejection {
    HABIT_NOT_FOUND,
    NOT_ROUTINE,
    NO_SCHEDULE,
    NOT_SCHEDULED,
    FUTURE_DATE,
    ALREADY_COMPLETED,
}

/**
 * Freezes one scheduled day for a routine habit. A freeze protects the streak
 * and does not count as a completion. Duplicate freezes return the existing row.
 */
class FreezeHabitDayUseCase(
    private val habitRepository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        habitId: Long,
        date: LocalDate? = null,
        reason: FreezeReason = FreezeReason.MANUAL,
        note: String? = null,
    ): FreezeDayOutcome {
        val habit = habitRepository.getHabit(habitId)
            ?: return FreezeDayOutcome.Rejected(FreezeDayRejection.HABIT_NOT_FOUND)
        if (habit.kind != HabitKind.ROUTINE) {
            return FreezeDayOutcome.Rejected(FreezeDayRejection.NOT_ROUTINE)
        }
        val scheduleEntities = historyRepository.getSchedulesForHabit(habitId)
        if (scheduleEntities.isEmpty()) {
            return FreezeDayOutcome.Rejected(FreezeDayRejection.NO_SCHEDULE)
        }
        val schedules = scheduleEntities.map { it.toHabitSchedule() }
        val today = StreakEngine.todayFor(schedules, timeProvider.nowInstant(), timeProvider.zoneId().id)
        val targetDate = date ?: today
        if (targetDate.isAfter(today)) {
            return FreezeDayOutcome.Rejected(FreezeDayRejection.FUTURE_DATE)
        }
        val scheduled = schedules.any { it.rule.isScheduledOn(targetDate) }
        if (!scheduled) {
            return FreezeDayOutcome.Rejected(FreezeDayRejection.NOT_SCHEDULED)
        }
        if (historyRepository.getCompletion(habitId, targetDate) != null) {
            return FreezeDayOutcome.Rejected(FreezeDayRejection.ALREADY_COMPLETED)
        }
        val existing = historyRepository.getFreeze(habitId, targetDate)
        if (existing != null) {
            return FreezeDayOutcome.Recorded(existing, created = false)
        }
        val freeze = StreakFreezeEntity(
            habitId = habitId,
            localDate = targetDate,
            reason = reason,
            note = note,
            createdAtEpochMillis = timeProvider.nowMillis(),
        )
        val id = historyRepository.insertFreeze(freeze)
        return FreezeDayOutcome.Recorded(freeze.copy(id = id), created = true)
    }
}
