package com.habitwork.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.data.db.ReminderStateEntity
import com.habitwork.app.domain.reminder.HabitReminder
import com.habitwork.app.domain.reminder.NextOccurrenceCalculator
import com.habitwork.app.domain.reminder.ReminderScheduler
import com.habitwork.app.domain.reminder.toHabitReminder
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.ReminderRepository
import java.util.concurrent.TimeUnit

class AndroidReminderScheduler(
    context: Context,
    private val reminderRepository: ReminderRepository,
    private val habitRepository: HabitRepository,
    private val timeProvider: TimeProvider,
) : ReminderScheduler {

    private val appContext = context.applicationContext

    private fun alarmManager(): AlarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override suspend fun schedule(reminder: HabitReminder, habitName: String) {
        if (!reminder.enabled) {
            cancel(reminder.id)
            return
        }
        cancelMainPendingIntent(reminder.id)
        val triggerAtMillis = NextOccurrenceCalculator.nextOccurrence(
            after = timeProvider.nowInstant(),
            hour = reminder.hour,
            minute = reminder.minute,
            weekdays = reminder.weekdays,
            zone = timeProvider.zoneId(),
        ).toEpochMilli()
        val pendingIntent = mainPendingIntent(
            reminderId = reminder.id,
            habitName = habitName,
            flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )!!
        setExactAlarm(triggerAtMillis, pendingIntent)
    }

    override suspend fun cancel(reminderId: Long) {
        cancelMainPendingIntent(reminderId)
        cancelSnoozePendingIntent(reminderId)
        reminderRepository.deleteState(reminderId)
    }

    override suspend fun cancelOrphan(reminderId: Long) {
        cancel(reminderId)
    }

    override suspend fun snooze(reminder: HabitReminder, habitName: String, minutes: Int) {
        require(minutes in 1..240) { "Snooze minutes must be 1 to 240" }
        cancelSnoozePendingIntent(reminder.id)
        val triggerAtMillis = timeProvider.nowMillis() + TimeUnit.MINUTES.toMillis(minutes.toLong())
        val existing = reminderRepository.getState(reminder.id)
        reminderRepository.upsertState(
            ReminderStateEntity(
                reminderId = reminder.id,
                snoozeUntilEpochMillis = triggerAtMillis,
                lastTriggeredAtEpochMillis = existing?.lastTriggeredAtEpochMillis ?: timeProvider.nowMillis(),
            )
        )
        val pendingIntent = snoozePendingIntent(
            reminderId = reminder.id,
            habitName = habitName,
            flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )!!
        setExactAlarm(triggerAtMillis, pendingIntent)
    }

    override suspend fun dismiss(reminder: HabitReminder, habitName: String) {
        cancelSnoozePendingIntent(reminder.id)
        reminderRepository.deleteState(reminder.id)
        schedule(reminder, habitName)
    }

    override suspend fun rescheduleAll() {
        val habits = habitRepository.getAllHabitsSnapshot().associateBy { it.id }
        val reminders = reminderRepository.getAllRemindersSnapshot()
        val states = reminderRepository.getAllStates().associateBy { it.reminderId }
        val validReminderIds = reminders.map { it.id }.toSet()

        for (entity in reminders) {
            val reminder = entity.toHabitReminder()
            val habit = habits[reminder.habitId]
            val active = habit != null && habit.state == HabitState.ACTIVE && !habit.archived && reminder.enabled
            cancelMainPendingIntent(reminder.id)
            if (active) {
                schedule(reminder, habit!!.name)
                val state = states[reminder.id]
                val snoozeUntil = state?.snoozeUntilEpochMillis
                if (snoozeUntil != null && snoozeUntil > timeProvider.nowMillis()) {
                    cancelSnoozePendingIntent(reminder.id)
                    val pendingIntent = snoozePendingIntent(
                        reminderId = reminder.id,
                        habitName = habit.name,
                        flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    )!!
                    setExactAlarm(snoozeUntil, pendingIntent)
                } else if (state != null && snoozeUntil != null) {
                    cancelSnoozePendingIntent(reminder.id)
                    reminderRepository.upsertState(state.copy(snoozeUntilEpochMillis = null))
                }
            } else {
                cancelSnoozePendingIntent(reminder.id)
                reminderRepository.deleteState(reminder.id)
            }
        }

        for (state in reminderRepository.getAllStates()) {
            if (state.reminderId !in validReminderIds) {
                cancelOrphan(state.reminderId)
            }
        }
        reminderRepository.deleteOrphanStates()
    }

    private fun mainIntent(reminderId: Long, habitName: String?): Intent =
        Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.REMINDER_ACTION
            data = Uri.parse("habitwork://reminder/$reminderId/main")
            putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
            if (habitName != null) putExtra(AlarmReceiver.EXTRA_HABIT_NAME, habitName)
        }

    private fun snoozeIntent(reminderId: Long, habitName: String?): Intent =
        Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.REMINDER_SNOOZE_ACTION
            data = Uri.parse("habitwork://reminder/$reminderId/snooze")
            putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
            if (habitName != null) putExtra(AlarmReceiver.EXTRA_HABIT_NAME, habitName)
        }

    private fun mainPendingIntent(reminderId: Long, habitName: String?, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            appContext,
            requestCode(reminderId, snooze = false),
            mainIntent(reminderId, habitName),
            flags,
        )

    private fun snoozePendingIntent(reminderId: Long, habitName: String?, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            appContext,
            requestCode(reminderId, snooze = true),
            snoozeIntent(reminderId, habitName),
            flags,
        )

    private fun cancelMainPendingIntent(reminderId: Long) {
        val pi = mainPendingIntent(reminderId, null, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)
        if (pi != null) {
            alarmManager().cancel(pi)
            pi.cancel()
        }
    }

    private fun cancelSnoozePendingIntent(reminderId: Long) {
        val pi = snoozePendingIntent(reminderId, null, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)
        if (pi != null) {
            alarmManager().cancel(pi)
            pi.cancel()
        }
    }

    private fun requestCode(reminderId: Long, snooze: Boolean): Int {
        val base = (reminderId and 0x3FFFFFFFL).toInt()
        return if (snooze) base or 0x40000000 else base
    }

    private fun setExactAlarm(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        val manager = alarmManager()
        val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager.canScheduleExactAlarms()
        if (canUseExact) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }
}
