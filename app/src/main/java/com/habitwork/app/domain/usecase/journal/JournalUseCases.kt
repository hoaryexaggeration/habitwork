package com.habitwork.app.domain.usecase.journal

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.ReviewItemEntity
import com.habitwork.app.domain.journal.JournalEntry
import com.habitwork.app.domain.journal.JournalPrivacy
import com.habitwork.app.domain.journal.ReviewTemplate
import com.habitwork.app.domain.repository.JournalRepository
import com.habitwork.app.domain.repository.ReviewRepository
import java.time.LocalDate

private fun normalizeDayKey(dayKey: String): String {
    val date = try {
        LocalDate.parse(dayKey.trim(), TimeProvider.DAY_FORMATTER)
    } catch (e: Exception) {
        throw IllegalArgumentException("Day key must use yyyy-MM-dd")
    }
    return date.format(TimeProvider.DAY_FORMATTER)
}

private fun cleanText(value: String, field: String, maxLength: Int, allowEmpty: Boolean): String {
    val clean = value.trim()
    if (!allowEmpty) {
        require(clean.isNotEmpty()) { "$field must not be blank" }
    }
    require(clean.length <= maxLength) { "$field must be at most $maxLength characters" }
    return clean
}

class AddJournalEntryUseCase(
    private val repository: JournalRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(dayKey: String, title: String, body: String): Long {
        val cleanDay = normalizeDayKey(dayKey)
        val cleanTitle = cleanText(title, "Title", JournalPrivacy.MAX_TITLE_LENGTH, allowEmpty = true)
        val cleanBody = cleanText(body, "Journal text", JournalPrivacy.MAX_BODY_LENGTH, allowEmpty = false)
        val now = timeProvider.nowMillis()
        return repository.insertEntry(
            JournalEntry(
                dayKey = cleanDay,
                title = cleanTitle,
                body = cleanBody,
                createdAtEpochMillis = now,
                updatedAtEpochMillis = now,
                timezoneId = timeProvider.zoneId().id,
            )
        )
    }
}

class UpdateJournalEntryUseCase(
    private val repository: JournalRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(id: Long, title: String, body: String): JournalEntry {
        require(id > 0) { "Journal id must be positive" }
        val existing = repository.getEntry(id)
            ?: throw IllegalArgumentException("Journal entry not found")
        val cleanTitle = cleanText(title, "Title", JournalPrivacy.MAX_TITLE_LENGTH, allowEmpty = true)
        val cleanBody = cleanText(body, "Journal text", JournalPrivacy.MAX_BODY_LENGTH, allowEmpty = false)
        val updated = existing.copy(
            title = cleanTitle,
            body = cleanBody,
            updatedAtEpochMillis = maxOf(timeProvider.nowMillis(), existing.updatedAtEpochMillis),
        )
        repository.updateEntry(updated)
        return updated
    }
}

class DeleteJournalEntryUseCase(
    private val repository: JournalRepository,
) {
    suspend operator fun invoke(id: Long) {
        require(id > 0) { "Journal id must be positive" }
        repository.deleteEntry(id)
    }
}

/**
 * Puts a just-deleted entry back with its old id and timestamps (Undo).
 * Insert uses REPLACE, so this is safe if the id was reused.
 */
class RestoreJournalEntryUseCase(
    private val repository: JournalRepository,
) {
    suspend operator fun invoke(entry: JournalEntry): Long {
        require(entry.id > 0) { "Journal id must be positive" }
        return repository.insertEntry(entry)
    }
}

class SaveReviewTemplateUseCase(
    private val repository: JournalRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(id: Long?, name: String, prompts: List<String>): Long {
        val cleanName = cleanText(
            name,
            "Template name",
            JournalPrivacy.MAX_TEMPLATE_NAME_LENGTH,
            allowEmpty = false,
        )
        val cleanPrompts = prompts
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        require(cleanPrompts.isNotEmpty()) { "Add at least one prompt" }
        require(cleanPrompts.size <= JournalPrivacy.MAX_TEMPLATE_PROMPTS) {
            "A template can have at most ${JournalPrivacy.MAX_TEMPLATE_PROMPTS} prompts"
        }
        cleanPrompts.forEach { prompt ->
            require(!prompt.contains('\n')) { "A prompt must be one line" }
            require(prompt.length <= JournalPrivacy.MAX_PROMPT_LENGTH) {
                "A prompt must be at most ${JournalPrivacy.MAX_PROMPT_LENGTH} characters"
            }
        }
        val now = timeProvider.nowMillis()
        if (id == null) {
            return repository.insertTemplate(
                ReviewTemplate(
                    name = cleanName,
                    prompts = cleanPrompts,
                    createdAtEpochMillis = now,
                    updatedAtEpochMillis = now,
                )
            )
        }
        require(id > 0) { "Template id must be positive" }
        val existing = repository.getTemplate(id)
            ?: throw IllegalArgumentException("Template not found")
        val updated = existing.copy(
            name = cleanName,
            prompts = cleanPrompts,
            updatedAtEpochMillis = maxOf(now, existing.updatedAtEpochMillis),
        )
        repository.updateTemplate(updated)
        return existing.id
    }
}

class DeleteReviewTemplateUseCase(
    private val repository: JournalRepository,
) {
    suspend operator fun invoke(id: Long) {
        require(id > 0) { "Template id must be positive" }
        repository.deleteTemplate(id)
    }
}

class ApplyReviewTemplateUseCase(
    private val reviewRepository: ReviewRepository,
    private val journalRepository: JournalRepository,
) {
    suspend operator fun invoke(dayKey: String, templateId: Long) {
        val cleanDay = normalizeDayKey(dayKey)
        require(templateId > 0) { "Template id must be positive" }
        val template = journalRepository.getTemplate(templateId)
            ?: throw IllegalArgumentException("Template not found")
        require(template.prompts.isNotEmpty()) { "Template has no prompts" }
        reviewRepository.replaceStandardItems(cleanDay, template.prompts)
    }
}

class EnsureDefaultTemplatesUseCase(
    private val repository: JournalRepository,
) {
    suspend operator fun invoke() {
        repository.ensureDefaultTemplates()
    }
}

data class HistorySearchResults(
    val entries: List<JournalEntry> = emptyList(),
    val reviewItems: List<ReviewItemEntity> = emptyList(),
) {
    val isEmpty: Boolean
        get() = entries.isEmpty() && reviewItems.isEmpty()

    val totalCount: Int
        get() = entries.size + reviewItems.size
}

class SearchJournalHistoryUseCase(
    private val journalRepository: JournalRepository,
    private val reviewRepository: ReviewRepository,
) {
    suspend operator fun invoke(query: String, limit: Int = 50): HistorySearchResults {
        val clean = query.trim()
        if (clean.isEmpty()) return HistorySearchResults()
        require(limit in 1..200) { "Search limit must be 1 to 200" }
        return HistorySearchResults(
            entries = journalRepository.searchEntries(clean, limit),
            reviewItems = reviewRepository.searchItems(clean, limit),
        )
    }
}
