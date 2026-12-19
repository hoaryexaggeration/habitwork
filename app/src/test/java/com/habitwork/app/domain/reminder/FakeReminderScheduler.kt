package com.habitwork.app.domain.reminder

class FakeReminderScheduler : ReminderScheduler {
    val scheduled = mutableListOf<Pair<HabitReminder, String>>()
    val cancelled = mutableListOf<Long>()
    val snoozed = mutableListOf<Triple<HabitReminder, String, Int>>()
    val dismissed = mutableListOf<Pair<HabitReminder, String>>()
    var rescheduleAllCount = 0
    val orphanCancelled = mutableListOf<Long>()

    override suspend fun schedule(reminder: HabitReminder, habitName: String) {
        scheduled += reminder to habitName
    }

    override suspend fun cancel(reminderId: Long) {
        cancelled += reminderId
    }

    override suspend fun snooze(reminder: HabitReminder, habitName: String, minutes: Int) {
        snoozed += Triple(reminder, habitName, minutes)
    }

    override suspend fun dismiss(reminder: HabitReminder, habitName: String) {
        dismissed += reminder to habitName
    }

    override suspend fun rescheduleAll() {
        rescheduleAllCount += 1
    }

    override suspend fun cancelOrphan(reminderId: Long) {
        orphanCancelled += reminderId
    }
}
