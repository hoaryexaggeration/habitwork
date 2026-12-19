package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.domain.reminder.ReminderScheduler
import com.habitwork.app.domain.reminder.syncHabitReminders
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.ReminderRepository

class UpdateHabitUseCase(
    private val repository: HabitRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend operator fun invoke(habit: HabitEntity) {
        repository.updateHabit(habit)
        val reminders = reminderRepository.getRemindersForHabit(habit.id)
        syncHabitReminders(habit, reminders, reminderScheduler)
    }
}
