package com.habitwork.app.domain.reminder

/** Platform scheduler boundary for reminders. Tests use a fake implementation. */
interface ReminderScheduler {
    /** Cancel the same main alarm first, then set one next occurrence. */
    suspend fun schedule(reminder: HabitReminder, habitName: String)

    /** Cancel the main alarm, the snooze alarm and clear the snooze state. */
    suspend fun cancel(reminderId: Long)

    /** Set one snooze alarm and save the snooze state. */
    suspend fun snooze(reminder: HabitReminder, habitName: String, minutes: Int)

    /** Cancel snooze, clear state and schedule the next main occurrence. */
    suspend fun dismiss(reminder: HabitReminder, habitName: String)

    /** Cancel and rebuild all reminder alarms from the database. */
    suspend fun rescheduleAll()

    /** Cancel all alarms and state for a missing or removed reminder. */
    suspend fun cancelOrphan(reminderId: Long)
}
