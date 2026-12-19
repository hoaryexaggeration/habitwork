package com.habitwork.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.domain.repository.TaskRepository
import com.habitwork.app.domain.task.TaskRecurrenceCalculator
import com.habitwork.app.domain.task.TaskReminderScheduler

class AndroidTaskReminderScheduler(
    context: Context,
    private val taskRepository: TaskRepository,
    private val timeProvider: TimeProvider,
) : TaskReminderScheduler {

    private val appContext = context.applicationContext

    private fun alarmManager(): AlarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override suspend fun schedule(task: TaskEntity) {
        if (task.id <= 0 || task.status != TaskStatus.PENDING || task.archived ||
            task.reminderHour == null || task.reminderMinute == null
        ) {
            cancel(task.id)
            return
        }
        val triggerAtMillis = TaskRecurrenceCalculator.reminderTriggerMillis(
            dayKey = task.dayKey,
            hour = task.reminderHour,
            minute = task.reminderMinute,
            zone = timeProvider.zoneId(),
        )
        cancel(task.id)
        if (triggerAtMillis <= timeProvider.nowMillis()) return
        val pendingIntent = pendingIntent(
            taskId = task.id,
            flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ) ?: return
        val manager = alarmManager()
        val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager.canScheduleExactAlarms()
        if (canUseExact) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    override suspend fun cancel(taskId: Long) {
        if (taskId <= 0) return
        val pendingIntent = pendingIntent(
            taskId = taskId,
            flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        )
        if (pendingIntent != null) {
            alarmManager().cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    override suspend fun rescheduleAll() {
        val pending = taskRepository.getPendingWithReminderSnapshot()
        val expected = pending.map { it.id }.toSet()
        // Cancel stale alarms for tasks that were completed, archived or deleted.
        for (task in taskRepository.getAllTasksSnapshot()) {
            if (task.id !in expected) cancel(task.id)
        }
        for (task in pending) {
            schedule(task)
        }
    }

    private fun intent(taskId: Long): Intent =
        Intent(appContext, TaskReminderReceiver::class.java).apply {
            action = TaskReminderReceiver.ACTION_TASK_REMINDER
            data = Uri.parse("habitwork://task/$taskId/reminder")
            putExtra(TaskReminderReceiver.EXTRA_TASK_ID, taskId)
        }

    private fun pendingIntent(taskId: Long, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            appContext,
            requestCode(taskId),
            intent(taskId),
            flags,
        )

    private fun requestCode(taskId: Long): Int =
        ((taskId and 0x1FFFFFFFL).toInt()) or 0x20000000
}
