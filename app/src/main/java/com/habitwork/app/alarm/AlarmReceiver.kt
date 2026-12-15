package com.habitwork.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.repository.HabitRepository
import com.habitwork.app.util.HabitUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ALARM_ACTION = "com.habitwork.app.ALARM"
        const val SNOOZE_ACTION = "com.habitwork.app.SNOOZE"
        const val CHANNEL_ID = "habit_alarms"
        const val NOTIFICATION_ID_BASE = 1000
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ALARM_ACTION && action != SNOOZE_ACTION) return
        val habitId = intent.getLongExtra("habit_id", -1)
        if (habitId <= 0) return
        val fallbackName = intent.getStringExtra("habit_name") ?: "Habit"

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = HabitRepository(AppDatabase.getInstance(appContext))
                val habit = repository.getHabit(habitId)
                if (habit == null || !HabitUtils.shouldTriggerAlarm(habit)) {
                    AlarmManagerHelper.cancelHabitAlarm(appContext, habitId)
                    AlarmManagerHelper.cancelSnooze(appContext, habitId)
                    return@launch
                }

                if (action == ALARM_ACTION) {
                    // Schedule the next daily occurrence now so ignored alarms still repeat.
                    AlarmManagerHelper.scheduleHabitAlarms(appContext, listOf(habit))
                }

                showAlarm(appContext, habitId, habit.name.ifBlank { fallbackName })
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showAlarm(context: Context, habitId: Long, habitName: String) {
        val serviceIntent = Intent(context, AlarmRingService::class.java).apply {
            putExtra("habit_id", habitId)
            putExtra("habit_name", habitName)
        }
        context.startForegroundService(serviceIntent)
    }
}
