package com.habitwork.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.util.HabitUtils
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object AlarmManagerHelper {

    private const val SNOOZE_REQUEST_OFFSET = 10000

    fun scheduleHabitAlarms(context: Context, habits: List<HabitEntity>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        habits.forEach { habit ->
            if (HabitUtils.shouldTriggerAlarm(habit)) {
                scheduleSingleAlarm(context, alarmManager, habit)
            }
        }
    }

    private fun scheduleSingleAlarm(context: Context, alarmManager: AlarmManager, habit: HabitEntity) {
        val alarmTime = HabitUtils.getNextAlarmTime(habit) ?: return
        val triggerAtMillis = alarmTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ALARM_ACTION
            putExtra("habit_id", habit.id)
            putExtra("habit_name", habit.name)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            habit.id.toInt(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        setExactAlarm(alarmManager, triggerAtMillis, pendingIntent)
    }

    fun cancelHabitAlarm(context: Context, habitId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ALARM_ACTION
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            habitId.toInt(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarmManager.cancel(pendingIntent)
    }

    fun scheduleSnooze(context: Context, habitId: Long, habitName: String, minutes: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAtMillis = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(minutes.toLong())

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.SNOOZE_ACTION
            putExtra("habit_id", habitId)
            putExtra("habit_name", habitName)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            habitId.toInt() + SNOOZE_REQUEST_OFFSET,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        setExactAlarm(alarmManager, triggerAtMillis, pendingIntent)
    }

    fun cancelSnooze(context: Context, habitId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.SNOOZE_ACTION
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            habitId.toInt() + SNOOZE_REQUEST_OFFSET,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarmManager.cancel(pendingIntent)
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
