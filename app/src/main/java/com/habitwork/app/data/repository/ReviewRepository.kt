package com.habitwork.app.data.repository

import androidx.room.withTransaction
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.DayReviewEntity
import com.habitwork.app.data.db.ReviewItemEntity
import com.habitwork.app.data.db.ReviewItemStatus
import com.habitwork.app.domain.journal.DefaultReviewTemplates
import com.habitwork.app.domain.journal.ReviewTemplateCodec
import com.habitwork.app.domain.journal.SearchPattern
import kotlinx.coroutines.flow.Flow

class ReviewRepository(private val db: AppDatabase) : com.habitwork.app.domain.repository.ReviewRepository {

    private val dao = db.reviewDao()

    override fun observeReviewForDay(dayKey: String): Flow<DayReviewEntity?> = dao.observeForDay(dayKey)

    override fun observeItemsForDay(dayKey: String): Flow<List<ReviewItemEntity>> = dao.observeItemsForDay(dayKey)

    override fun observeAllReviews(): Flow<List<DayReviewEntity>> = dao.observeAllReviews()

    override suspend fun getReviewForDay(dayKey: String): DayReviewEntity? = dao.reviewForDay(dayKey)

    override suspend fun getItemsForDay(dayKey: String): List<ReviewItemEntity> = dao.itemsForDay(dayKey)

    override suspend fun getReviewsForRange(fromDayKey: String, toDayKey: String): List<DayReviewEntity> =
        dao.reviewsBetween(fromDayKey, toDayKey)

    override suspend fun upsertReview(review: DayReviewEntity) = dao.upsert(review)

    override suspend fun insertItem(item: ReviewItemEntity): Long = dao.insertItem(item)

    override suspend fun updateItem(item: ReviewItemEntity) = dao.updateItem(item)

    override suspend fun deleteItem(id: Long) = dao.deleteItem(id)

    override suspend fun searchItems(query: String, limit: Int): List<ReviewItemEntity> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        return dao.searchItems(SearchPattern.like(clean), limit.coerceIn(1, MAX_SEARCH_LIMIT))
    }

    override suspend fun replaceStandardItems(dayKey: String, prompts: List<String>) {
        val cleanPrompts = prompts
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        db.withTransaction {
            val existing = dao.itemsForDay(dayKey)
            val standardByTitle = existing.filter { !it.isCustom }.associateBy { it.title }
            val keptStandardIds = cleanPrompts.mapNotNull { standardByTitle[it]?.id }.toSet()
            existing
                .filter { !it.isCustom && it.id !in keptStandardIds }
                .forEach { dao.deleteItem(it.id) }

            cleanPrompts.forEachIndexed { index, title ->
                val match = standardByTitle[title]
                if (match != null) {
                    if (match.position != index) dao.updateItem(match.copy(position = index))
                } else {
                    dao.insertItem(
                        ReviewItemEntity(
                            dayKey = dayKey,
                            title = title,
                            isCustom = false,
                            status = ReviewItemStatus.PENDING,
                            position = index,
                        )
                    )
                }
            }

            val custom = existing.filter { it.isCustom }
            custom.forEachIndexed { index, item ->
                val newPosition = cleanPrompts.size + index
                if (item.position != newPosition) dao.updateItem(item.copy(position = newPosition))
            }
        }
    }

    override suspend fun initializeDefaultItems(dayKey: String) {
        if (dao.itemsForDay(dayKey).isNotEmpty()) return
        val firstTemplate = db.journalDao().templatesSnapshot().firstOrNull()
        val defaultTitles = firstTemplate
            ?.let { ReviewTemplateCodec.decode(it.prompts) }
            ?.takeIf { it.isNotEmpty() }
            ?: DefaultReviewTemplates.all.first().prompts
        defaultTitles.forEachIndexed { index, title ->
            val item = ReviewItemEntity(
                dayKey = dayKey,
                title = title,
                isCustom = false,
                position = index,
            )
            dao.insertItem(item)
        }
    }

    private companion object {
        const val MAX_SEARCH_LIMIT = 200
    }
}
