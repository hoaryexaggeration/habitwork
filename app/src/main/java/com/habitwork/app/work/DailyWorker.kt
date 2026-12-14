package com.habitwork.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.repository.HabitRepository
import com.habitwork.app.data.repository.ReviewRepository
import com.habitwork.app.data.repository.TaskRepository
import com.habitwork.app.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DailyWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val db = AppDatabase.getInstance(applicationContext)
            val habitRepository = HabitRepository(db)
            val taskRepository = TaskRepository(db)
            val reviewRepository = ReviewRepository(db)
            
            val yesterdayKey = DateUtils.parseDayKey(DateUtils.todayKey()).minusDays(1).format(DateUtils.DAY_FORMATTER)
            
            // Mark missed tasks from yesterday as SKIPPED
            val yesterdayTasks = taskRepository.getTasksSnapshot(yesterdayKey)
            yesterdayTasks.filter { it.status == com.habitwork.app.data.db.TaskStatus.PENDING }
                .forEach { task ->
                    taskRepository.updateTask(task.copy(status = com.habitwork.app.data.db.TaskStatus.SKIPPED))
                }
            
            // Initialize review items for today if not exists
            val todayKey = DateUtils.todayKey()
            val todayReview = reviewRepository.getReviewForDay(todayKey)
            if (todayReview == null) {
                reviewRepository.initializeDefaultItems(todayKey)
            }
            
            Result.success()
        } catch (e: Exception) {
            Result.failure()
        }
    }

    companion object {
        const val WORK_NAME = "daily_work"
    }
}