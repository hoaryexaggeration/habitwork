package com.habitwork.app.review.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.data.db.DayReviewEntity
import com.habitwork.app.data.db.ReviewItemEntity
import com.habitwork.app.data.db.ReviewItemStatus
import com.habitwork.app.data.repository.ReviewRepository
import com.habitwork.app.util.DateUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class ReviewState(
    val review: DayReviewEntity? = null,
    val items: List<ReviewItemEntity> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val isCompleted: Boolean = false
)

class ReviewViewModel(private val repository: ReviewRepository) : ViewModel() {

    private val _state = MutableStateFlow(ReviewState(isLoading = true))
    val state = _state

    private var currentDayKey = DateUtils.todayKey()
    private var observeJob: Job? = null

    init {
        loadReview(currentDayKey)
    }

    private fun loadReview(dayKey: String) {
        currentDayKey = dayKey
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            repository.observeReviewForDay(dayKey)
                .combine(repository.observeItemsForDay(dayKey)) { review, items ->
                    ReviewState(
                        review = review,
                        items = items,
                        isLoading = false,
                        isCompleted = review?.completedAt != null
                    )
                }
                .collect { newState ->
                    _state.update { newState }
                }
        }
    }

    fun refresh() {
        loadReview(currentDayKey)
    }

    fun updateMood(mood: Int) {
        viewModelScope.launch {
            val review = _state.value.review ?: DayReviewEntity(dayKey = currentDayKey)
            repository.upsertReview(review.copy(mood = mood))
        }
    }

    fun toggleItem(item: ReviewItemEntity) {
        viewModelScope.launch {
            val newStatus = when (item.status) {
                ReviewItemStatus.PENDING -> ReviewItemStatus.DONE
                ReviewItemStatus.DONE -> ReviewItemStatus.PENDING
                ReviewItemStatus.MISSED -> ReviewItemStatus.PENDING
            }
            repository.updateItem(item.copy(status = newStatus))
        }
    }

    fun addCustomItem(title: String) {
        viewModelScope.launch {
            val position = _state.value.items.size
            repository.insertItem(
                ReviewItemEntity(
                    dayKey = currentDayKey,
                    title = title,
                    isCustom = true,
                    position = position
                )
            )
        }
    }

    fun deleteItem(itemId: Long) {
        viewModelScope.launch {
            repository.deleteItem(itemId)
        }
    }

    fun completeReview() {
        viewModelScope.launch {
            val review = _state.value.review ?: DayReviewEntity(dayKey = currentDayKey)
            repository.upsertReview(review.copy(completedAt = LocalDateTime.now()))
        }
    }

    fun initializeDefaults() {
        viewModelScope.launch {
            repository.initializeDefaultItems(currentDayKey)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                ReviewViewModel(ReviewRepository(app.getDatabase()))
            }
        }
    }
}
