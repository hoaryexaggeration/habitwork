package com.habitwork.app.domain.task

import com.habitwork.app.data.db.TaskEntity

interface TaskReminderScheduler {
    suspend fun schedule(task: TaskEntity)
    suspend fun cancel(taskId: Long)
    suspend fun rescheduleAll()
}
