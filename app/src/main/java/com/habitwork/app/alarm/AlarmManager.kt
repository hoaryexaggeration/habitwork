package com.habitwork.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.habitwork.app.core.time.AppClock
import java.util.concurrent.TimeUnit

object AlarmManagerHelper {

    private const val SNOOZE_REQUEST_OFFSET = 10000

    fun cancelHabitAlarm(context: Context, habitId: Long) {
        if (habitId <= 0) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        existingMainPendingIntent(context, habitId)?.let { alarmManager.cancel(it) }
    }

    fun scheduleSnooze(context: Context, habitId: Long, habitName: String, minutes: Int) {
        if (habitId <= 0) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAtMillis = AppClock.provider.nowMillis() + TimeUnit.MINUTES.toMillis(minutes.toLong())
        val pendingIntent = snoozePendingIntent(context, habitId, habitName)

        setExactAlarm(alarmManager, triggerAtMillis, pendingIntent)
    }

    fun cancelSnooze(context: Context, habitId: Long) {
        if (habitId <= 0) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        existingSnoozePendingIntent(context, habitId)?.let { alarmManager.cancel(it) }
    }

    private fun mainIntent(context: Context, habitId: Long, habitName: String?): Intent {
        return Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ALARM_ACTION
            putExtra("habit_id", habitId)
            if (habitName != null) {
                putExtra("habit_name", habitName)
            }
        }
    }

    private fun snoozeIntent(context: Context, habitId: Long, habitName: String?): Intent {
        return Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.SNOOZE_ACTION
            putExtra("habit_id", habitId)
            if (habitName != null) {
                putExtra("habit_name", habitName)
            }
        }
    }

    private fun mainPendingIntent(context: Context, habitId: Long, habitName: String?): PendingIntent {
        return PendingIntent.getBroadcast(
            context,
            habitId.toInt(),
            mainIntent(context, habitId, habitName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun snoozePendingIntent(context: Context, habitId: Long, habitName: String?): PendingIntent {
        return PendingIntent.getBroadcast(
            context,
            habitId.toInt() + SNOOZE_REQUEST_OFFSET,
            snoozeIntent(context, habitId, habitName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun existingMainPendingIntent(context: Context, habitId: Long): PendingIntent? {
        return PendingIntent.getBroadcast(
            context,
            habitId.toInt(),
            mainIntent(context, habitId, null),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
        ) ?: return null
    }

    private fun existingSnoozePendingIntent(context: Context, habitId: Long): PendingIntent? {
        return PendingIntent.getBroadcast(
            context,
            habitId.toInt() + SNOOZE_REQUEST_OFFSET,
            snoozeIntent(context, habitId, null),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
        ) ?: return null
    }

    private fun setExactAlarm(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        if (canUseExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }
}
