package com.habitwork.app.work

import com.habitwork.app.domain.reminder.QuietHoursSettings
import com.habitwork.app.domain.repository.SocialRepository
import com.habitwork.app.domain.social.AccountSnapshot
import com.habitwork.app.domain.social.BlockedUser
import com.habitwork.app.domain.social.ChallengeDetail
import com.habitwork.app.domain.social.ChallengeInvite
import com.habitwork.app.domain.social.ChallengeSummary
import com.habitwork.app.domain.social.ChallengeVisibility
import com.habitwork.app.domain.social.CheckInResult
import com.habitwork.app.domain.social.FeedEvent
import com.habitwork.app.domain.social.FriendRequests
import com.habitwork.app.domain.social.FriendSummary
import com.habitwork.app.domain.social.Nudge
import com.habitwork.app.domain.social.NudgeInbox
import com.habitwork.app.domain.social.NudgeNotificationPlan
import com.habitwork.app.domain.social.PrivacySettings
import com.habitwork.app.domain.social.PublicUser
import com.habitwork.app.domain.social.ReactionType
import com.habitwork.app.domain.social.ReportReason
import com.habitwork.app.domain.social.SentRequest
import com.habitwork.app.domain.social.SocialSession
import com.habitwork.app.domain.social.SocialUserRef
import com.habitwork.app.domain.social.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class NudgeCheckerTest {

    private class FakeSocialRepository : SocialRepository {
        override val session = MutableStateFlow<SocialSession?>(null)
        override val baseUrl = "https://habitwork.test"
        var inbox = NudgeInbox()
        var listCalls = 0

        override suspend fun listNudges(): NudgeInbox {
            listCalls++
            return inbox
        }

        override suspend fun register(
            email: String,
            password: String,
            username: String,
            displayName: String,
        ): UserProfile = error("unused")

        override suspend fun login(email: String, password: String): UserProfile = error("unused")
        override suspend fun logout() = error("unused")
        override suspend fun requestPasswordReset(email: String) = error("unused")
        override suspend fun resetPassword(email: String, code: String, newPassword: String) = error("unused")
        override suspend fun getMe(): AccountSnapshot = error("unused")
        override suspend fun updateProfile(
            displayName: String?,
            bio: String?,
            username: String?,
            avatarInitials: String?,
        ): UserProfile = error("unused")

        override suspend fun updatePrivacy(
            discoverable: Boolean?,
            showBio: Boolean?,
            allowRequests: Boolean?,
        ): PrivacySettings = error("unused")

        override suspend fun deleteAccount(password: String, confirm: String) = error("unused")
        override suspend fun searchUsers(query: String): List<PublicUser> = error("unused")
        override suspend fun getUser(username: String): PublicUser = error("unused")
        override suspend fun listFriends(): List<FriendSummary> = error("unused")
        override suspend fun listRequests(): FriendRequests = error("unused")
        override suspend fun sendRequest(username: String): SentRequest = error("unused")
        override suspend fun acceptRequest(requestId: String): FriendSummary = error("unused")
        override suspend fun rejectRequest(requestId: String) = error("unused")
        override suspend fun cancelRequest(requestId: String) = error("unused")
        override suspend fun removeFriend(userId: String) = error("unused")
        override suspend fun listBlocks(): List<BlockedUser> = error("unused")
        override suspend fun blockUser(userId: String) = error("unused")
        override suspend fun unblockUser(userId: String) = error("unused")
        override suspend fun reportUser(userId: String, reason: ReportReason, note: String?) = error("unused")
        override suspend fun createChallenge(
            title: String,
            description: String?,
            durationDays: Int,
            visibility: ChallengeVisibility,
        ): ChallengeDetail = error("unused")

        override suspend fun listMyChallenges(): List<ChallengeSummary> = error("unused")
        override suspend fun discoverChallenges(query: String?): List<ChallengeSummary> = error("unused")
        override suspend fun listChallengeInvites(): List<ChallengeInvite> = error("unused")
        override suspend fun getChallenge(challengeId: String): ChallengeDetail = error("unused")
        override suspend fun joinChallenge(challengeId: String): ChallengeDetail = error("unused")
        override suspend fun leaveChallenge(challengeId: String) = error("unused")
        override suspend fun deleteChallenge(challengeId: String) = error("unused")
        override suspend fun inviteToChallenge(challengeId: String, username: String): ChallengeInvite = error("unused")
        override suspend fun acceptChallengeInvite(inviteId: String): ChallengeDetail = error("unused")
        override suspend fun declineChallengeInvite(inviteId: String) = error("unused")
        override suspend fun cancelChallengeInvite(inviteId: String) = error("unused")
        override suspend fun checkIn(challengeId: String, dayKey: String): CheckInResult = error("unused")
        override suspend fun nudgeMember(challengeId: String, toUserId: String): Nudge = error("unused")
        override suspend fun getFeed(limit: Int, before: String?): List<FeedEvent> = error("unused")
        override suspend fun setReaction(eventId: String, reaction: ReactionType): FeedEvent = error("unused")
        override suspend fun removeReaction(eventId: String) = error("unused")
        override suspend fun markNudgeRead(nudgeId: String) = error("unused")
        override suspend fun markAllNudgesRead() = error("unused")
    }

    private fun unreadNudge(id: String = "n1") = Nudge(
        id = id,
        challengeId = "c1",
        challengeTitle = "7-day walk",
        from = SocialUserRef(id = "u2", username = "bob_2", displayName = "Bob B"),
        createdAt = "2026-12-28T10:00:00Z",
        readAt = null,
    )

    private class Harness(
        signedIn: Boolean = true,
        notificationsAllowed: Boolean = true,
        quietHours: QuietHoursSettings = QuietHoursSettings(),
        localTime: LocalTime = LocalTime.of(12, 0),
        alreadyNotified: Set<String> = emptySet(),
    ) {
        val repository = FakeSocialRepository().apply {
            if (signedIn) session.value = SocialSession(
                userId = "u1",
                email = "alice@example.com",
                username = "alice_1",
                displayName = "Alice A",
                accessToken = "access",
                refreshToken = "refresh",
            )
        }
        val shown = mutableListOf<NudgeNotificationPlan>()
        val marked = mutableListOf<String>()
        val checker = NudgeChecker(
            socialRepository = repository,
            quietHours = { quietHours },
            notificationsAllowed = { notificationsAllowed },
            localTime = { localTime },
            notifiedIds = { alreadyNotified },
            markNotified = { marked.addAll(it) },
            show = { shown.add(it) },
        )
    }

    @Test
    fun signedOutSkipsCheckAndNotification() = runTest {
        val h = Harness(signedIn = false)
        h.repository.inbox = NudgeInbox(items = listOf(unreadNudge()), unreadCount = 1)

        val outcome = h.checker.check()

        assertEquals(NudgeCheckOutcome.NOT_SIGNED_IN, outcome)
        assertEquals(0, h.repository.listCalls)
        assertTrue(h.shown.isEmpty())
        assertTrue(h.marked.isEmpty())
    }

    @Test
    fun blockedNotificationsSkipCheck() = runTest {
        val h = Harness(notificationsAllowed = false)
        h.repository.inbox = NudgeInbox(items = listOf(unreadNudge()), unreadCount = 1)

        val outcome = h.checker.check()

        assertEquals(NudgeCheckOutcome.NOTIFICATIONS_BLOCKED, outcome)
        assertEquals(0, h.repository.listCalls)
        assertTrue(h.shown.isEmpty())
    }

    @Test
    fun quietHoursSkipNotificationAndKeepNudgeUnseen() = runTest {
        val h = Harness(
            quietHours = QuietHoursSettings(enabled = true, startMinuteOfDay = 22 * 60, endMinuteOfDay = 7 * 60),
            localTime = LocalTime.of(23, 30),
        )
        h.repository.inbox = NudgeInbox(items = listOf(unreadNudge()), unreadCount = 1)

        val outcome = h.checker.check()

        assertEquals(NudgeCheckOutcome.QUIET_HOURS, outcome)
        assertEquals(0, h.repository.listCalls)
        assertTrue(h.shown.isEmpty())
        assertTrue(h.marked.isEmpty())
    }

    @Test
    fun zeroUnreadProducesNoNotification() = runTest {
        val h = Harness()
        h.repository.inbox = NudgeInbox(items = emptyList(), unreadCount = 0)

        val outcome = h.checker.check()

        assertEquals(NudgeCheckOutcome.NO_UNREAD, outcome)
        assertTrue(h.shown.isEmpty())
        assertTrue(h.marked.isEmpty())
    }

    @Test
    fun readNudgeProducesNoNotification() = runTest {
        val h = Harness()
        h.repository.inbox = NudgeInbox(
            items = listOf(unreadNudge().copy(readAt = "2026-12-28T11:00:00Z")),
            unreadCount = 0,
        )

        val outcome = h.checker.check()

        assertEquals(NudgeCheckOutcome.NO_UNREAD, outcome)
        assertTrue(h.shown.isEmpty())
    }

    @Test
    fun unreadNudgeShowsNotificationAndMarksItSent() = runTest {
        val h = Harness()
        h.repository.inbox = NudgeInbox(items = listOf(unreadNudge()), unreadCount = 1)

        val outcome = h.checker.check()

        assertEquals(NudgeCheckOutcome.NOTIFIED, outcome)
        assertEquals(1, h.shown.size)
        assertEquals("@bob_2 nudged you", h.shown.single().title)
        assertEquals("7-day walk", h.shown.single().text)
        assertEquals(listOf("n1"), h.marked)
    }

    @Test
    fun alreadyNotifiedNudgeDoesNotRepeat() = runTest {
        val h = Harness(alreadyNotified = setOf("n1"))
        h.repository.inbox = NudgeInbox(items = listOf(unreadNudge()), unreadCount = 1)

        val outcome = h.checker.check()

        assertEquals(NudgeCheckOutcome.NO_UNREAD, outcome)
        assertTrue(h.shown.isEmpty())
        assertTrue(h.marked.isEmpty())
    }
}
