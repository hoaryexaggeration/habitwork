package com.habitwork.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.R
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.data.db.ReminderStateEntity
import com.habitwork.app.domain.reminder.ReminderDeliveryMode
import com.habitwork.app.domain.reminder.ReminderDeliveryPolicy
import com.habitwork.app.domain.reminder.toHabitReminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val REMINDER_ACTION = "com.habitwork.app.REMINDER"
        const val REMINDER_SNOOZE_ACTION = "com.habitwork.app.REMINDER_SNOOZE"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_HABIT_NAME = "habit_name"

        // Old Phase 02 actions. The receiver cancels stale alarms after an update.
        const val LEGACY_ALARM_ACTION = "com.habitwork.app.ALARM"
        const val LEGACY_SNOOZE_ACTION = "com.habitwork.app.SNOOZE"
        const val LEGACY_EXTRA_HABIT_ID = "habit_id"
        const val ALARM_ACTION = LEGACY_ALARM_ACTION
        const val SNOOZE_ACTION = LEGACY_SNOOZE_ACTION
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == LEGACY_ALARM_ACTION || action == LEGACY_SNOOZE_ACTION) {
            val legacyHabitId = intent.getLongExtra(LEGACY_EXTRA_HABIT_ID, -1)
            if (legacyHabitId > 0) {
                AlarmManagerHelper.cancelHabitAlarm(context, legacyHabitId)
                AlarmManagerHelper.cancelSnooze(context, legacyHabitId)
            }
            return
        }
        if (action != REMINDER_ACTION && action != REMINDER_SNOOZE_ACTION) return
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1)
        if (reminderId <= 0) return
        val fallbackName = intent.getStringExtra(EXTRA_HABIT_NAME)
            ?: context.getString(R.string.alarm_habit_fallback)
        val isSnooze = action == REMINDER_SNOOZE_ACTION

        val pendingResult = goAsync()
        val app = context.applicationContext as HabitWorkApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = app.container
                val reminderEntity = container.reminderRepository.getReminder(reminderId)
                if (reminderEntity == null) {
                    container.reminderScheduler.cancelOrphan(reminderId)
                    return@launch
                }
                val reminder = reminderEntity.toHabitReminder()
                val habit = container.habitRepository.getHabit(reminder.habitId)
                if (habit == null || habit.state != HabitState.ACTIVE || !reminder.enabled) {
                    container.reminderScheduler.cancel(reminder.id)
                    return@launch
                }
                val habitName = habit.name.ifBlank { fallbackName }
                val now = container.timeProvider.nowMillis()

                if (isSnooze) {
                    container.reminderRepository.upsertState(
                        ReminderStateEntity(
                            reminderId = reminder.id,
                            snoozeUntilEpochMillis = null,
                            lastTriggeredAtEpochMillis = now,
                        )
                    )
                } else {
                    // Set the next occurrence before delivery so ignored alarms still repeat.
                    container.reminderScheduler.schedule(reminder, habitName)
                    val existing = container.reminderRepository.getState(reminder.id)
                    container.reminderRepository.upsertState(
                        ReminderStateEntity(
                            reminderId = reminder.id,
                            snoozeUntilEpochMillis = existing?.snoozeUntilEpochMillis,
                            lastTriggeredAtEpochMillis = now,
                        )
                    )
                }

                val settings = container.reminderSettingsRepository.get()
                val mode = ReminderDeliveryPolicy.mode(
                    reminder = reminder,
                    quietHours = settings,
                    localTime = container.timeProvider.nowLocalDateTime().toLocalTime(),
                )
                when (mode) {
                    ReminderDeliveryMode.URGENT_RING -> startUrgentAlarm(context, reminder.id, habitName, reminder.soundUri, reminder.vibration.name)
                    ReminderDeliveryMode.URGENT_SILENT,
                    ReminderDeliveryMode.INFORMATIONAL_SILENT -> ReminderNotifications.showInformationalNotification(
                        context = context,
                        reminderId = reminder.id,
                        habitName = habitName,
                        silent = true,
                    )
                    ReminderDeliveryMode.INFORMATIONAL_NORMAL -> ReminderNotifications.showInformationalNotification(
                        context = context,
                        reminderId = reminder.id,
                        habitName = habitName,
                        silent = false,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun startUrgentAlarm(
        context: Context,
        reminderId: Long,
        habitName: String,
        soundUri: String?,
        vibration: String,
    ) {
        val serviceIntent = Intent(context, AlarmRingService::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_HABIT_NAME, habitName)
            putExtra(AlarmRingService.EXTRA_SOUND_URI, soundUri)
            putExtra(AlarmRingService.EXTRA_VIBRATION, vibration)
        }
        context.startForegroundService(serviceIntent)
    }
}
