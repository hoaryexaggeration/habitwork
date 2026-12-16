package com.habitwork.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.util.HabitUtils
import java.util.concurrent.TimeUnit

object AlarmManagerHelper {

    private const val SNOOZE_REQUEST_OFFSET = 10000

    fun scheduleHabitAlarms(context: Context, habits: List<HabitEntity>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        habits.forEach { habit ->
            if (habit.id > 0 && HabitUtils.shouldTriggerAlarm(habit)) {
                scheduleSingleAlarm(context, alarmManager, habit)
            }
        }
    }

    private fun scheduleSingleAlarm(context: Context, alarmManager: AlarmManager, habit: HabitEntity) {
        if (habit.id <= 0) return
        val alarmTime = HabitUtils.getNextAlarmTime(habit) ?: return
        val triggerAtMillis = alarmTime.atZone(AppClock.provider.zoneId()).toInstant().toEpochMilli()
        val pendingIntent = mainPendingIntent(context, habit.id, habit.name)

        setExactAlarm(alarmManager, triggerAtMillis, pendingIntent)
    }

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
