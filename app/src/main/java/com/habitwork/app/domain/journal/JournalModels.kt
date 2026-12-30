package com.habitwork.app.domain.journal

/** A private local journal entry. Several entries may exist for one day. */
data class JournalEntry(
    val id: Long = 0,
    val dayKey: String,
    val title: String = "",
    val body: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val timezoneId: String,
) {
    init {
        require(id >= 0) { "Journal id must not be negative" }
        require(dayKey.isNotBlank()) { "Journal day key must not be blank" }
        require(body.isNotBlank()) { "Journal text must not be blank" }
        require(timezoneId.isNotBlank()) { "Journal timezone must not be blank" }
        require(createdAtEpochMillis >= 0) { "Journal created time must not be negative" }
        require(updatedAtEpochMillis >= 0) { "Journal updated time must not be negative" }
    }
}

/** Editable review prompt template. Prompts are stored as a newline separated list. */
data class ReviewTemplate(
    val id: Long = 0,
    val name: String,
    val prompts: List<String>,
    val createdAtEpochMillis: Long = 0,
    val updatedAtEpochMillis: Long = 0,
) {
    init {
        require(id >= 0) { "Template id must not be negative" }
        require(name.isNotBlank()) { "Template name must not be blank" }
        require(prompts.isNotEmpty()) { "Template needs at least one prompt" }
        require(prompts.all { it.isNotBlank() }) { "Template prompts must not be blank" }
    }
}

/** Built-in prompt sets. Used to seed editable templates once. */
data class DefaultReviewTemplate(
    val name: String,
    val prompts: List<String>,
)

object DefaultReviewTemplates {
    val all: List<DefaultReviewTemplate> = listOf(
        DefaultReviewTemplate(
            name = "Daily review",
            prompts = listOf(
                "Did I stick to my habits?",
                "Did I complete my tasks?",
                "What went well?",
                "What can I improve?",
            ),
        ),
        DefaultReviewTemplate(
            name = "Evening wind-down",
            prompts = listOf(
                "What am I grateful for?",
                "What was my best moment today?",
                "What will I do better tomorrow?",
                "How do I feel right now?",
            ),
        ),
        DefaultReviewTemplate(
            name = "Weekly reset",
            prompts = listOf(
                "What did I finish this week?",
                "What blocked me?",
                "What will I focus on next week?",
                "Which habit needs attention?",
            ),
        ),
    )
}

/** Journal privacy rules and limits. */
object JournalPrivacy {
    const val PRIVATE_NOTE =
        "Journal entries stay on this phone. They are never added to tasks, " +
            "calendar events or ally messages."

    const val UNDECRYPTABLE_NOTE = "This journal entry cannot be read on this device."

    const val DEFAULT_HIDE_PREVIEWS = true
    const val DEFAULT_TEMPLATES_SEEDED = false

    const val MAX_TITLE_LENGTH = 200
    const val MAX_BODY_LENGTH = 20_000
    const val MAX_TEMPLATE_NAME_LENGTH = 80
    const val MAX_TEMPLATE_PROMPTS = 20
    const val MAX_PROMPT_LENGTH = 300
}
