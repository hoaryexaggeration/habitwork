package com.habitwork.app.domain.reminder

import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.db.HabitState

/** Schedules enabled reminders for an active habit and cancels all others. */
suspend fun syncHabitReminders(
    habit: HabitEntity,
    reminders: List<HabitReminderEntity>,
    scheduler: ReminderScheduler,
) {
    reminders.forEach { entity ->
        val reminder = entity.toHabitReminder()
        if (habit.state == HabitState.ACTIVE && !habit.archived && reminder.enabled) {
            scheduler.schedule(reminder, habit.name)
        } else {
            scheduler.cancel(reminder.id)
        }
    }
}
