package com.habitwork.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.habitwork.app.R
import com.habitwork.app.alarm.ui.AlarmActivity

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ALARM_ACTION = "com.habitwork.app.ALARM"
        const val SNOOZE_ACTION = "com.habitwork.app.SNOOZE"
        const val CHANNEL_ID = "habit_alarms"
        const val NOTIFICATION_ID_BASE = 1000
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val habitId = intent.getLongExtra("habit_id", -1)
        val habitName = intent.getStringExtra("habit_name") ?: "Habit"

        when (action) {
            ALARM_ACTION -> {
                if (habitId != -1L) {
                    showFullScreenAlarm(context, habitId, habitName)
                }
            }
            SNOOZE_ACTION -> {
                if (habitId != -1L) {
                    showFullScreenAlarm(context, habitId, habitName)
                }
            }
        }
    }

    private fun showFullScreenAlarm(context: Context, habitId: Long, habitName: String) {
        // Start the full-screen alarm activity
        val alarmIntent = Intent(context, AlarmActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra("habit_id", habitId)
            putExtra("habit_name", habitName)
        }
        context.startActivity(alarmIntent)

        // Also start the ring service for sound/vibration
        val serviceIntent = Intent(context, AlarmRingService::class.java).apply {
            putExtra("habit_id", habitId)
            putExtra("habit_name", habitName)
        }
        context.startForegroundService(serviceIntent)
    }
}