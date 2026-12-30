package com.habitwork.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import androidx.core.app.NotificationCompat
import com.habitwork.app.R
import com.habitwork.app.alarm.ui.AlarmActivity

object ReminderNotifications {
    const val CHANNEL_LEGACY_ALARMS = "habit_alarms"
    const val CHANNEL_URGENT = "habit_alarms_v2"
    const val CHANNEL_REMINDERS = "habit_reminders_v1"
    const val CHANNEL_REMINDERS_SILENT = "habit_reminders_silent_v1"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val urgent = NotificationChannel(
            CHANNEL_URGENT,
            context.getString(R.string.reminder_channel_alarms_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.reminder_channel_alarms_desc)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(urgent)

        val reminders = NotificationChannel(
            CHANNEL_REMINDERS,
            context.getString(R.string.reminder_channel_reminders_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.reminder_channel_reminders_desc)
            enableVibration(true)
        }
        manager.createNotificationChannel(reminders)

        val silent = NotificationChannel(
            CHANNEL_REMINDERS_SILENT,
            context.getString(R.string.reminder_channel_silent_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.reminder_channel_silent_desc)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(silent)
    }

    fun notificationId(reminderId: Long): Int =
        3000 + (reminderId % 100000L).toInt()

    private fun alarmPendingIntent(context: Context, reminderId: Long, habitName: String): PendingIntent {
        val intent = Intent(context, AlarmActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
            putExtra(AlarmReceiver.EXTRA_HABIT_NAME, habitName)
        }
        return PendingIntent.getActivity(
            context,
            notificationId(reminderId),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return manager.canUseFullScreenIntent()
    }

    fun buildUrgentNotification(
        context: Context,
        reminderId: Long,
        habitName: String,
        soundFallbackUsed: Boolean = false,
        allowFullScreen: Boolean = true,
    ): Notification {
        val contentIntent = alarmPendingIntent(context, reminderId, habitName)
        val builder = NotificationCompat.Builder(context, CHANNEL_URGENT)
            .setSmallIcon(R.drawable.ic_stat_habitwork)
            .setContentTitle(context.getString(R.string.reminder_alarm_title))
            .setContentText(
                if (soundFallbackUsed) context.getString(R.string.reminder_alarm_sound_fallback, habitName)
                else context.getString(R.string.reminder_time_for, habitName)
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(!allowFullScreen)
            .setContentIntent(contentIntent)
        if (allowFullScreen && canUseFullScreenIntent(context)) {
            builder.setFullScreenIntent(contentIntent, true)
        }
        return builder.build()
    }

    fun showInformationalNotification(
        context: Context,
        reminderId: Long,
        habitName: String,
        silent: Boolean,
    ) {
        ensureChannels(context)
        val channel = if (silent) CHANNEL_REMINDERS_SILENT else CHANNEL_REMINDERS
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_habitwork)
            .setContentTitle(context.getString(R.string.reminder_info_title))
            .setContentText(context.getString(R.string.reminder_time_for, habitName))
            .setPriority(
                if (silent) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_DEFAULT
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(alarmPendingIntent(context, reminderId, habitName))
            .setSilent(silent)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId(reminderId), notification)
    }
}
