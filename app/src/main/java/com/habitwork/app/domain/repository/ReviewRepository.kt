package com.habitwork.app.domain.repository

import com.habitwork.app.data.db.DayReviewEntity
import com.habitwork.app.data.db.ReviewItemEntity
import kotlinx.coroutines.flow.Flow

interface ReviewRepository {
    fun observeReviewForDay(dayKey: String): Flow<DayReviewEntity?>
    fun observeItemsForDay(dayKey: String): Flow<List<ReviewItemEntity>>
    fun observeAllReviews(): Flow<List<DayReviewEntity>>
    suspend fun getReviewForDay(dayKey: String): DayReviewEntity?
    suspend fun getItemsForDay(dayKey: String): List<ReviewItemEntity>
    suspend fun getReviewsForRange(fromDayKey: String, toDayKey: String): List<DayReviewEntity>
    suspend fun upsertReview(review: DayReviewEntity)
    suspend fun insertItem(item: ReviewItemEntity): Long
    suspend fun updateItem(item: ReviewItemEntity)
    suspend fun deleteItem(id: Long)
    suspend fun searchItems(query: String, limit: Int = 50): List<ReviewItemEntity>

    /**
     * Replaces non-custom review items for a day with [prompts]. Custom items
     * stay. A standard prompt with the same title keeps its status.
     */
    suspend fun replaceStandardItems(dayKey: String, prompts: List<String>)
    suspend fun initializeDefaultItems(dayKey: String)
}
