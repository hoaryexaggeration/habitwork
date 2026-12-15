package com.habitwork.app.data.repository

import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.DayReviewEntity
import com.habitwork.app.data.db.ReviewItemEntity
import kotlinx.coroutines.flow.Flow

class ReviewRepository(private val db: AppDatabase) {

    fun observeReviewForDay(dayKey: String): Flow<DayReviewEntity?> = db.reviewDao().observeForDay(dayKey)

    fun observeItemsForDay(dayKey: String): Flow<List<ReviewItemEntity>> = db.reviewDao().observeItemsForDay(dayKey)

    suspend fun getReviewForDay(dayKey: String): DayReviewEntity? = db.reviewDao().reviewForDay(dayKey)

    suspend fun getItemsForDay(dayKey: String): List<ReviewItemEntity> = db.reviewDao().itemsForDay(dayKey)

    suspend fun upsertReview(review: DayReviewEntity) = db.reviewDao().upsert(review)

    suspend fun insertItem(item: ReviewItemEntity): Long = db.reviewDao().insertItem(item)

    suspend fun updateItem(item: ReviewItemEntity) = db.reviewDao().updateItem(item)

    suspend fun deleteItem(id: Long) = db.reviewDao().deleteItem(id)

    suspend fun initializeDefaultItems(dayKey: String) {
        if (db.reviewDao().itemsForDay(dayKey).isNotEmpty()) return
        val defaultItems = listOf(
            "Did I stick to my habits?",
            "Did I complete my tasks?",
            "What went well?",
            "What can I improve?"
        )
        defaultItems.forEachIndexed { index, title ->
            val item = ReviewItemEntity(
                dayKey = dayKey,
                title = title,
                isCustom = false,
                position = index
            )
            db.reviewDao().insertItem(item)
        }
    }
}