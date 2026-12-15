package com.habitwork.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.ReviewItemStatus
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.data.repository.ReviewRepository
import com.habitwork.app.data.repository.TaskRepository
import com.habitwork.app.util.DateUtils

class DailyWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val db = AppDatabase.getInstance(applicationContext)
            val taskRepository = TaskRepository(db)
            val reviewRepository = ReviewRepository(db)

            val yesterdayKey = DateUtils.parseDayKey(DateUtils.todayKey())
                .minusDays(1)
                .format(DateUtils.DAY_FORMATTER)

            // Mark missed tasks from yesterday as SKIPPED
            val yesterdayTasks = taskRepository.getTasksSnapshot(yesterdayKey)
            yesterdayTasks.filter { it.status == TaskStatus.PENDING }
                .forEach { task ->
                    taskRepository.updateTask(task.copy(status = TaskStatus.SKIPPED))
                }

            // Mark pending review items from yesterday as MISSED
            reviewRepository.getItemsForDay(yesterdayKey)
                .filter { it.status == ReviewItemStatus.PENDING }
                .forEach { item ->
                    reviewRepository.updateItem(item.copy(status = ReviewItemStatus.MISSED))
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
