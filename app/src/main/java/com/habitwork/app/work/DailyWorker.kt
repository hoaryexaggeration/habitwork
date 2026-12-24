package com.habitwork.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.ReviewItemStatus
import com.habitwork.app.data.repository.ReviewRepository
import com.habitwork.app.util.DateUtils

class DailyWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val db = AppDatabase.getInstance(applicationContext)
            val reviewRepository = ReviewRepository(db)

            val todayKey = DateUtils.todayKey()
            val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val lastKey = prefs.getString(KEY_LAST_PROCESSED, null)

            val days = DailyCatchUp.daysToProcess(lastKey, todayKey)
            for (day in days) {
                reviewRepository.getItemsForDay(day)
                    .filter { it.status == ReviewItemStatus.PENDING }
                    .forEach { item ->
                        reviewRepository.updateItem(item.copy(status = ReviewItemStatus.MISSED))
                    }
            }

            val yesterdayKey = DateUtils.parseDayKey(todayKey)
                .minusDays(1)
                .format(DateUtils.DAY_FORMATTER)
            prefs.edit().putString(KEY_LAST_PROCESSED, yesterdayKey).apply()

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
        const val PREFS_NAME = "daily_worker_state"
        const val KEY_LAST_PROCESSED = "last_processed_day_key"
    }
}