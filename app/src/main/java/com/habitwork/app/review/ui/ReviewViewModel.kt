package com.habitwork.app.review.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.BuildConfig
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.DayReviewEntity
import com.habitwork.app.data.db.ReviewItemEntity
import com.habitwork.app.data.db.ReviewItemStatus
import com.habitwork.app.domain.journal.JournalEntry
import com.habitwork.app.domain.journal.JournalExportReview
import com.habitwork.app.domain.journal.JournalExportSerializer
import com.habitwork.app.domain.journal.ReviewTemplate
import com.habitwork.app.domain.repository.JournalRepository
import com.habitwork.app.domain.repository.JournalSettingsRepository
import com.habitwork.app.domain.repository.ReviewRepository
import com.habitwork.app.domain.usecase.journal.AddJournalEntryUseCase
import com.habitwork.app.domain.usecase.journal.ApplyReviewTemplateUseCase
import com.habitwork.app.domain.usecase.journal.DeleteJournalEntryUseCase
import com.habitwork.app.domain.usecase.journal.DeleteReviewTemplateUseCase
import com.habitwork.app.domain.usecase.journal.EnsureDefaultTemplatesUseCase
import com.habitwork.app.domain.usecase.journal.HistorySearchResults
import com.habitwork.app.domain.usecase.journal.RestoreJournalEntryUseCase
import com.habitwork.app.domain.usecase.journal.SaveReviewTemplateUseCase
import com.habitwork.app.domain.usecase.journal.SearchJournalHistoryUseCase
import com.habitwork.app.domain.usecase.journal.UpdateJournalEntryUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class JournalExportPayload(
    val bytes: ByteArray,
    val fileName: String,
)

data class ReviewState(
    val selectedDay: LocalDate,
    val today: LocalDate,
    val review: DayReviewEntity? = null,
    val items: List<ReviewItemEntity> = emptyList(),
    val journalEntries: List<JournalEntry> = emptyList(),
    val templates: List<ReviewTemplate> = emptyList(),
    val previewsHidden: Boolean = true,
    val revealedEntryIds: Set<Long> = emptySet(),
    val searchQuery: String = "",
    val searchResults: HistorySearchResults? = null,
    val isSearchLoading: Boolean = false,
    val isLoading: Boolean = true,
    val message: String? = null,
    val deletedJournalEntry: JournalEntry? = null,
    val exportPayload: JournalExportPayload? = null,
) {
    val selectedDayKey: String
        get() = selectedDay.format(TimeProvider.DAY_FORMATTER)

    val isToday: Boolean
        get() = selectedDay == today

    val isCompleted: Boolean
        get() = review?.completedAt != null
}

private data class DayBundle(
    val review: DayReviewEntity?,
    val items: List<ReviewItemEntity>,
    val entries: List<JournalEntry>,
    val templates: List<ReviewTemplate>,
)

class ReviewViewModel(
    private val reviewRepository: ReviewRepository,
    private val journalRepository: JournalRepository,
    private val journalSettingsRepository: JournalSettingsRepository,
    private val addJournalEntryUseCase: AddJournalEntryUseCase,
    private val updateJournalEntryUseCase: UpdateJournalEntryUseCase,
    private val deleteJournalEntryUseCase: DeleteJournalEntryUseCase,
    private val restoreJournalEntryUseCase: RestoreJournalEntryUseCase,
    private val saveReviewTemplateUseCase: SaveReviewTemplateUseCase,
    private val deleteReviewTemplateUseCase: DeleteReviewTemplateUseCase,
    private val applyReviewTemplateUseCase: ApplyReviewTemplateUseCase,
    private val ensureDefaultTemplatesUseCase: EnsureDefaultTemplatesUseCase,
    private val searchJournalHistoryUseCase: SearchJournalHistoryUseCase,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val today: LocalDate = timeProvider.today()

    private val _state = MutableStateFlow(
        ReviewState(
            selectedDay = today,
            today = today,
            previewsHidden = journalSettingsRepository.arePreviewsHidden(),
        )
    )
    val state = _state

    private var observeJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            runCatching { ensureDefaultTemplatesUseCase() }
        }
        loadReview(today)
    }

    private fun loadReview(day: LocalDate) {
        observeJob?.cancel()
        val dayKey = day.format(TimeProvider.DAY_FORMATTER)
        _state.update { it.copy(selectedDay = day, isLoading = true) }
        observeJob = viewModelScope.launch {
            combine(
                reviewRepository.observeReviewForDay(dayKey),
                reviewRepository.observeItemsForDay(dayKey),
                journalRepository.observeEntriesForDay(dayKey),
                journalRepository.observeTemplates(),
            ) { review, items, entries, templates ->
                DayBundle(review, items, entries, templates)
            }.collect { bundle ->
                _state.update { current ->
                    if (current.selectedDay != day) {
                        current
                    } else {
                        current.copy(
                            review = bundle.review,
                            items = bundle.items,
                            journalEntries = bundle.entries,
                            templates = bundle.templates,
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun selectDay(day: LocalDate) {
        if (day.isAfter(today)) return
        if (day == _state.value.selectedDay) return
        clearSearch()
        loadReview(day)
    }

    fun previousDay() {
        selectDay(_state.value.selectedDay.minusDays(1))
    }

    fun nextDay() {
        val next = _state.value.selectedDay.plusDays(1)
        if (!next.isAfter(today)) selectDay(next)
    }

    fun goToToday() {
        selectDay(today)
    }

    fun updateMood(mood: Int) {
        viewModelScope.launch {
            val clamped = mood.coerceIn(1, 10)
            val review = _state.value.review ?: DayReviewEntity(dayKey = _state.value.selectedDayKey)
            runCatching { reviewRepository.upsertReview(review.copy(mood = clamped)) }
                .onFailure { showError(it) }
        }
    }

    fun toggleItem(item: ReviewItemEntity) {
        viewModelScope.launch {
            val newStatus = when (item.status) {
                ReviewItemStatus.PENDING -> ReviewItemStatus.DONE
                ReviewItemStatus.DONE -> ReviewItemStatus.PENDING
                ReviewItemStatus.MISSED -> ReviewItemStatus.PENDING
            }
            runCatching { reviewRepository.updateItem(item.copy(status = newStatus)) }
                .onFailure { showError(it) }
        }
    }

    fun addCustomItem(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val position = _state.value.items.size
            runCatching {
                reviewRepository.insertItem(
                    ReviewItemEntity(
                        dayKey = _state.value.selectedDayKey,
                        title = clean,
                        isCustom = true,
                        position = position,
                    )
                )
            }.onFailure { showError(it) }
        }
    }

    fun deleteItem(itemId: Long) {
        viewModelScope.launch {
            runCatching { reviewRepository.deleteItem(itemId) }
                .onFailure { showError(it) }
        }
    }

    fun completeReview() {
        viewModelScope.launch {
            val review = _state.value.review ?: DayReviewEntity(dayKey = _state.value.selectedDayKey)
            runCatching {
                reviewRepository.upsertReview(
                    review.copy(completedAt = timeProvider.nowLocalDateTime())
                )
            }.onFailure { showError(it) }
        }
    }

    fun initializeDefaults() {
        viewModelScope.launch {
            runCatching { reviewRepository.initializeDefaultItems(_state.value.selectedDayKey) }
                .onFailure { showError(it) }
        }
    }

    fun addJournalEntry(title: String, body: String) {
        viewModelScope.launch {
            runCatching {
                addJournalEntryUseCase(_state.value.selectedDayKey, title, body)
            }.onSuccess { id ->
                _state.update {
                    it.copy(
                        revealedEntryIds = it.revealedEntryIds + id,
                        message = "Journal entry saved",
                    )
                }
            }.onFailure { showError(it) }
        }
    }

    fun updateJournalEntry(id: Long, title: String, body: String) {
        viewModelScope.launch {
            runCatching {
                updateJournalEntryUseCase(id, title, body)
            }.onSuccess {
                _state.update {
                    it.copy(
                        revealedEntryIds = it.revealedEntryIds + id,
                        message = "Journal entry updated",
                    )
                }
            }.onFailure { showError(it) }
        }
    }

    fun deleteJournalEntry(id: Long) {
        viewModelScope.launch {
            val existing = journalRepository.getEntry(id)
            runCatching {
                deleteJournalEntryUseCase(id)
            }.onSuccess {
                _state.update {
                    it.copy(
                        revealedEntryIds = it.revealedEntryIds - id,
                        deletedJournalEntry = existing,
                        message = if (existing == null) "Journal entry deleted" else it.message,
                    )
                }
            }.onFailure { showError(it) }
        }
    }

    /** Puts back the last deleted journal entry with its old id and timestamps. */
    fun undoDeleteJournalEntry() {
        val entry = _state.value.deletedJournalEntry ?: return
        viewModelScope.launch {
            runCatching { restoreJournalEntryUseCase(entry) }
                .onSuccess {
                    _state.update {
                        it.copy(
                            deletedJournalEntry = null,
                            message = "Journal entry restored",
                        )
                    }
                }
                .onFailure {
                    _state.update { it.copy(deletedJournalEntry = null) }
                    showError(it)
                }
        }
    }

    fun dismissDeletedJournalEntry() {
        _state.update { it.copy(deletedJournalEntry = null) }
    }

    /** Builds plain JSON export bytes for all journal entries and day reviews. */
    fun prepareJournalExport() {
        viewModelScope.launch {
            runCatching {
                val entries = journalRepository.getAllEntriesSnapshot()
                val reviews = reviewRepository.observeAllReviews().first().map { review ->
                    JournalExportReview(
                        dayKey = review.dayKey,
                        mood = review.mood,
                        completedAt = review.completedAt,
                    )
                }
                JournalExportSerializer.encode(
                    entries = entries,
                    reviews = reviews,
                    exportedAtEpochMillis = timeProvider.nowMillis(),
                    appVersion = BuildConfig.VERSION_NAME,
                )
            }.onSuccess { bytes ->
                _state.update {
                    it.copy(
                        exportPayload = JournalExportPayload(
                            bytes = bytes,
                            fileName = JournalExportSerializer.fileName(timeProvider.todayKey()),
                        )
                    )
                }
            }.onFailure { showError(it) }
        }
    }

    fun clearExportPayload() {
        _state.update { it.copy(exportPayload = null) }
    }

    fun onExportResult(success: Boolean) {
        _state.update {
            it.copy(
                exportPayload = null,
                message = if (success) "Journal exported" else "Could not save the export file",
            )
        }
    }

    fun toggleEntryRevealed(id: Long) {
        _state.update { current ->
            val revealed = current.revealedEntryIds
            current.copy(
                revealedEntryIds = if (id in revealed) revealed - id else revealed + id
            )
        }
    }

    fun setPreviewsHidden(hidden: Boolean) {
        journalSettingsRepository.setPreviewsHidden(hidden)
        _state.update { current ->
            current.copy(
                previewsHidden = hidden,
                revealedEntryIds = if (hidden) emptySet() else current.revealedEntryIds,
                message = if (hidden) "Journal previews hidden" else "Journal previews shown",
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _state.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        val clean = query.trim()
        if (clean.isEmpty()) {
            _state.update { it.copy(searchResults = null, isSearchLoading = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(250)
            _state.update { it.copy(isSearchLoading = true) }
            runCatching { searchJournalHistoryUseCase(clean) }
                .onSuccess { results ->
                    _state.update { current ->
                        if (current.searchQuery.trim() != clean) {
                            current
                        } else {
                            current.copy(searchResults = results, isSearchLoading = false)
                        }
                    }
                }
                .onFailure { error ->
                    _state.update { current ->
                        if (current.searchQuery.trim() != clean) {
                            current
                        } else {
                            current.copy(
                                searchResults = HistorySearchResults(),
                                isSearchLoading = false,
                                message = messageFor(error),
                            )
                        }
                    }
                }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _state.update {
            it.copy(searchQuery = "", searchResults = null, isSearchLoading = false)
        }
    }

    fun applyTemplate(templateId: Long) {
        viewModelScope.launch {
            runCatching {
                applyReviewTemplateUseCase(_state.value.selectedDayKey, templateId)
            }.onSuccess {
                _state.update { it.copy(message = "Template applied") }
            }.onFailure { showError(it) }
        }
    }

    fun saveTemplate(id: Long?, name: String, prompts: List<String>) {
        viewModelScope.launch {
            runCatching {
                saveReviewTemplateUseCase(id, name, prompts)
            }.onSuccess {
                _state.update { it.copy(message = "Template saved") }
            }.onFailure { showError(it) }
        }
    }

    fun deleteTemplate(id: Long) {
        viewModelScope.launch {
            runCatching {
                deleteReviewTemplateUseCase(id)
            }.onSuccess {
                _state.update { it.copy(message = "Template deleted") }
            }.onFailure { showError(it) }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    fun refresh() {
        loadReview(_state.value.selectedDay)
    }

    private fun showError(error: Throwable) {
        _state.update { it.copy(message = messageFor(error)) }
    }

    private fun messageFor(error: Throwable): String? =
        error.message?.takeIf { it.isNotBlank() } ?: "Something went wrong"

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                val container = app.container
                ReviewViewModel(
                    reviewRepository = container.reviewRepository,
                    journalRepository = container.journalRepository,
                    journalSettingsRepository = container.journalSettingsRepository,
                    addJournalEntryUseCase = container.addJournalEntryUseCase,
                    updateJournalEntryUseCase = container.updateJournalEntryUseCase,
                    deleteJournalEntryUseCase = container.deleteJournalEntryUseCase,
                    restoreJournalEntryUseCase = container.restoreJournalEntryUseCase,
                    saveReviewTemplateUseCase = container.saveReviewTemplateUseCase,
                    deleteReviewTemplateUseCase = container.deleteReviewTemplateUseCase,
                    applyReviewTemplateUseCase = container.applyReviewTemplateUseCase,
                    ensureDefaultTemplatesUseCase = container.ensureDefaultTemplatesUseCase,
                    searchJournalHistoryUseCase = container.searchJournalHistoryUseCase,
                    timeProvider = container.timeProvider,
                )
            }
        }
    }
}
