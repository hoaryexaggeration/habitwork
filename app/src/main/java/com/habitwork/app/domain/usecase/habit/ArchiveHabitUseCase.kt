package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.domain.reminder.ReminderScheduler
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.ReminderRepository

/**
 * Hides a habit from active lists, keeps all history and cancels its reminders.
 * Restoring the habit brings it back and schedules its enabled reminders again.
 */
class ArchiveHabitUseCase(
    private val repository: HabitRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(habitId: Long) {
        val habit = repository.getHabit(habitId) ?: return
        if (habit.archived) return
        repository.updateHabit(
            habit.copy(
                archived = true,
                archivedAtEpochMillis = timeProvider.nowMillis(),
            )
        )
        reminderRepository.getRemindersForHabit(habitId).forEach { reminder ->
            reminderScheduler.cancel(reminder.id)
        }
    }
}
