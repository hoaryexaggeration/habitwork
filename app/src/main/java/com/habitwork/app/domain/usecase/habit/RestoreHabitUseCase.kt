package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.domain.reminder.ReminderScheduler
import com.habitwork.app.domain.reminder.syncHabitReminders
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.ReminderRepository

/** Brings an archived habit back to active lists and schedules its enabled reminders. */
class RestoreHabitUseCase(
    private val repository: HabitRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend operator fun invoke(habitId: Long) {
        val habit = repository.getHabit(habitId) ?: return
        if (!habit.archived) return
        val restored = habit.copy(archived = false, archivedAtEpochMillis = null)
        repository.updateHabit(restored)
        val reminders = reminderRepository.getRemindersForHabit(habitId)
        syncHabitReminders(restored, reminders, reminderScheduler)
    }
}
