package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.domain.reminder.ReminderScheduler
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.ReminderRepository

class DeleteHabitUseCase(
    private val repository: HabitRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend operator fun invoke(habitId: Long) {
        val reminders = reminderRepository.getRemindersForHabit(habitId)
        reminders.forEach { reminderScheduler.cancel(it.id) }
        repository.deleteHabit(habitId)
    }
}
