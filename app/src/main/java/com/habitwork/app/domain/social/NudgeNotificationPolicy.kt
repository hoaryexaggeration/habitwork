package com.habitwork.app.domain.social

/** Content for a local notification about new nudges. */
data class NudgeNotificationPlan(
    val title: String,
    val text: String,
    val nudgeIds: List<String>,
)

object NudgeNotificationPolicy {
    /**
     * Builds a notification plan for unread nudges that were not notified before.
     * Returns null when there is nothing new to show.
     */
    fun plan(inbox: NudgeInbox, alreadyNotifiedIds: Set<String>): NudgeNotificationPlan? {
        val fresh = inbox.items.filter { it.readAt == null && it.id !in alreadyNotifiedIds }
        if (fresh.isEmpty()) return null
        val first = fresh.first()
        val title = if (fresh.size == 1) {
            "@${first.from.username} nudged you"
        } else {
            "You have ${fresh.size} new nudges"
        }
        val text = if (fresh.size == 1) {
            first.challengeTitle
        } else {
            "${first.challengeTitle} and ${fresh.size - 1} more"
        }
        return NudgeNotificationPlan(
            title = title,
            text = text,
            nudgeIds = fresh.map { it.id },
        )
    }
}
