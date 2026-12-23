package com.habitwork.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.habitwork.app.AppContainer
import com.habitwork.app.HabitWorkApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_EXACT_ALARM_PERMISSION_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"

        suspend fun rescheduleAll(container: AppContainer) {
            container.reminderScheduler.rescheduleAll()
            container.taskReminderScheduler.rescheduleAll()
            container.calendarReminderScheduler.rescheduleAll()
            container.recoverFocusSessionUseCase()
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            ACTION_EXACT_ALARM_PERMISSION_CHANGED -> {
                rescheduleAlarms(context)
            }
        }
    }

    private fun rescheduleAlarms(context: Context) {
        val pendingResult = goAsync()
        val app = context.applicationContext as HabitWorkApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                rescheduleAll(app.container)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
