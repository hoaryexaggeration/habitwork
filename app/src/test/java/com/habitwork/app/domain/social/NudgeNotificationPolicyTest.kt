package com.habitwork.app.domain.social

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NudgeNotificationPolicyTest {

    private fun nudge(
        id: String,
        username: String = "bob_2",
        challengeTitle: String = "7-day walk",
        readAt: String? = null,
    ) = Nudge(
        id = id,
        challengeId = "c1",
        challengeTitle = challengeTitle,
        from = SocialUserRef(
            id = "u2",
            username = username,
            displayName = "Bob B",
            avatarInitials = "BB",
        ),
        createdAt = "2026-12-28T10:00:00Z",
        readAt = readAt,
    )

    @Test
    fun singleUnreadNudgeProducesPlan() {
        val inbox = NudgeInbox(items = listOf(nudge("n1")), unreadCount = 1)

        val plan = NudgeNotificationPolicy.plan(inbox, emptySet())

        assertEquals("@bob_2 nudged you", plan?.title)
        assertEquals("7-day walk", plan?.text)
        assertEquals(listOf("n1"), plan?.nudgeIds)
    }

    @Test
    fun multipleUnreadNudgesProduceSummary() {
        val inbox = NudgeInbox(
            items = listOf(
                nudge("n1", username = "bob_2", challengeTitle = "7-day walk"),
                nudge("n2", username = "cara_3", challengeTitle = "Read daily"),
            ),
            unreadCount = 2,
        )

        val plan = NudgeNotificationPolicy.plan(inbox, emptySet())

        assertEquals("You have 2 new nudges", plan?.title)
        assertEquals("7-day walk and 1 more", plan?.text)
        assertEquals(listOf("n1", "n2"), plan?.nudgeIds)
    }

    @Test
    fun readNudgesAreIgnored() {
        val inbox = NudgeInbox(
            items = listOf(nudge("n1", readAt = "2026-12-28T11:00:00Z")),
            unreadCount = 0,
        )

        assertNull(NudgeNotificationPolicy.plan(inbox, emptySet()))
    }

    @Test
    fun alreadyNotifiedNudgesAreIgnored() {
        val inbox = NudgeInbox(items = listOf(nudge("n1")), unreadCount = 1)

        assertNull(NudgeNotificationPolicy.plan(inbox, setOf("n1")))
    }

    @Test
    fun onlyNewUnreadNudgesAreIncluded() {
        val inbox = NudgeInbox(
            items = listOf(nudge("n1"), nudge("n2")),
            unreadCount = 2,
        )

        val plan = NudgeNotificationPolicy.plan(inbox, setOf("n1"))

        assertEquals("@bob_2 nudged you", plan?.title)
        assertEquals(listOf("n2"), plan?.nudgeIds)
    }

    @Test
    fun emptyInboxProducesNoPlan() {
        assertNull(NudgeNotificationPolicy.plan(NudgeInbox(), emptySet()))
    }
}
