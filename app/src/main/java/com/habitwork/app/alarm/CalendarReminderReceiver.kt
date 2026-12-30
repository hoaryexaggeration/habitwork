package com.habitwork.app.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.MainActivity
import com.habitwork.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CalendarReminderReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_CALENDAR_REMINDER = "com.habitwork.app.CALENDAR_REMINDER"
        const val EXTRA_EVENT_ID = "event_id"

        fun notificationId(eventId: Long): Int = 8000 + (eventId % 100000L).toInt()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CALENDAR_REMINDER) return
        val eventId = intent.getLongExtra(EXTRA_EVENT_ID, -1L)
        if (eventId <= 0) return
        val pendingResult = goAsync()
        val app = context.applicationContext as HabitWorkApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val event = app.container.calendarRepository.getEvent(eventId)
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (event == null || event.reminderMinutesBefore == null || event.allDay) {
                    manager.cancel(notificationId(eventId))
                    return@launch
                }
                ReminderNotifications.ensureChannels(context)
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra(EXTRA_EVENT_ID, eventId)
                }
                val contentIntent = PendingIntent.getActivity(
                    context,
                    notificationId(eventId),
                    openIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val timeText = event.startHour?.let { hour ->
                    event.startMinute?.let { minute ->
                        String.format("%02d:%02d", hour, minute)
                    }
                } ?: ""
                val content = buildString {
                    append(event.title)
                    if (timeText.isNotBlank()) append(" · ").append(timeText)
                    if (event.location.isNotBlank()) append(" · ").append(event.location)
                }
                val notification = NotificationCompat.Builder(context, ReminderNotifications.CHANNEL_REMINDERS)
                    .setSmallIcon(R.drawable.ic_stat_habitwork)
                    .setContentTitle(context.getString(R.string.calendar_reminder_title))
                    .setContentText(content)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setAutoCancel(true)
                    .setContentIntent(contentIntent)
                    .build()
                manager.notify(notificationId(eventId), notification)
                app.container.calendarReminderScheduler.schedule(event)
            } finally {
                pendingResult.finish()
            }
        }
    }
}