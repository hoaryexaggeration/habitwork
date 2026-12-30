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
import com.habitwork.app.data.db.TaskStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TaskReminderReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_TASK_REMINDER = "com.habitwork.app.TASK_REMINDER"
        const val EXTRA_TASK_ID = "task_id"

        fun notificationId(taskId: Long): Int = 6000 + (taskId % 100000L).toInt()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TASK_REMINDER) return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId <= 0) return
        val pendingResult = goAsync()
        val app = context.applicationContext as HabitWorkApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val task = app.container.taskRepository.getTask(taskId)
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (task == null || task.archived || task.status != TaskStatus.PENDING) {
                    manager.cancel(notificationId(taskId))
                    return@launch
                }
                ReminderNotifications.ensureChannels(context)
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra(EXTRA_TASK_ID, taskId)
                }
                val contentIntent = PendingIntent.getActivity(
                    context,
                    notificationId(taskId),
                    openIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val notification = NotificationCompat.Builder(context, ReminderNotifications.CHANNEL_REMINDERS)
                    .setSmallIcon(R.drawable.ic_stat_habitwork)
                    .setContentTitle(context.getString(R.string.task_reminder_title))
                    .setContentText(task.title)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setAutoCancel(true)
                    .setContentIntent(contentIntent)
                    .build()
                manager.notify(notificationId(taskId), notification)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
