package com.habitwork.app.account.ui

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
import com.habitwork.app.domain.social.PrivacySettings
import com.habitwork.app.domain.social.PublicUser
import com.habitwork.app.domain.social.ReactionType
import com.habitwork.app.domain.social.ReportReason
import com.habitwork.app.domain.social.SentRequest
import com.habitwork.app.domain.social.SocialApiException
import com.habitwork.app.domain.social.SocialSession
import com.habitwork.app.domain.social.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private class FakeSocialRepository : SocialRepository {
        val calls = mutableListOf<String>()
        var failure: SocialApiException? = null
        override val session = MutableStateFlow<SocialSession?>(null)
        override val baseUrl = "https://habitwork.test"

        override suspend fun requestPasswordReset(email: String) {
            calls.add("forgot:$email")
            failure?.let { throw it }
        }

        override suspend fun resetPassword(email: String, code: String, newPassword: String) {
            calls.add("reset:$email:$code:$newPassword")
            failure?.let { throw it }
        }

        override suspend fun register(
            email: String,
            password: String,
            username: String,
            displayName: String,
        ): UserProfile = error("unused")

        override suspend fun login(email: String, password: String): UserProfile = error("unused")
        override suspend fun logout() { error("unused") }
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

        override suspend fun deleteAccount(password: String, confirm: String) { error("unused") }
        override suspend fun searchUsers(query: String): List<PublicUser> = error("unused")
        override suspend fun getUser(username: String): PublicUser = error("unused")
        override suspend fun listFriends(): List<FriendSummary> = error("unused")
        override suspend fun listRequests(): FriendRequests = error("unused")
        override suspend fun sendRequest(username: String): SentRequest = error("unused")
        override suspend fun acceptRequest(requestId: String): FriendSummary = error("unused")
        override suspend fun rejectRequest(requestId: String) { error("unused") }
        override suspend fun cancelRequest(requestId: String) { error("unused") }
        override suspend fun removeFriend(userId: String) { error("unused") }
        override suspend fun listBlocks(): List<BlockedUser> = error("unused")
        override suspend fun blockUser(userId: String) { error("unused") }
        override suspend fun unblockUser(userId: String) { error("unused") }
        override suspend fun reportUser(userId: String, reason: ReportReason, note: String?) { error("unused") }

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
        override suspend fun leaveChallenge(challengeId: String) { error("unused") }
        override suspend fun deleteChallenge(challengeId: String) { error("unused") }
        override suspend fun inviteToChallenge(challengeId: String, username: String): ChallengeInvite = error("unused")
        override suspend fun acceptChallengeInvite(inviteId: String): ChallengeDetail = error("unused")
        override suspend fun declineChallengeInvite(inviteId: String) { error("unused") }
        override suspend fun cancelChallengeInvite(inviteId: String) { error("unused") }
        override suspend fun checkIn(challengeId: String, dayKey: String): CheckInResult = error("unused")
        override suspend fun nudgeMember(challengeId: String, toUserId: String): Nudge = error("unused")
        override suspend fun getFeed(limit: Int, before: String?): List<FeedEvent> = error("unused")
        override suspend fun setReaction(eventId: String, reaction: ReactionType): FeedEvent = error("unused")
        override suspend fun removeReaction(eventId: String) { error("unused") }
        override suspend fun listNudges(): NudgeInbox = error("unused")
        override suspend fun markNudgeRead(nudgeId: String) { error("unused") }
        override suspend fun markAllNudgesRead() { error("unused") }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun requestCodeMovesToCodeStepAndStartsResendCooldown() {
        val repository = FakeSocialRepository()
        val vm = AccountViewModel(repository)

        vm.openPasswordReset(" User@Example.com ")
        assertEquals(PasswordResetStage.ENTER_EMAIL, vm.state.value.resetStage)
        assertEquals("User@Example.com", vm.state.value.resetEmail)

        vm.requestResetCode(" User@Example.com ")
        assertEquals(listOf("forgot:User@Example.com"), repository.calls)
        assertEquals(PasswordResetStage.ENTER_CODE, vm.state.value.resetStage)
        assertEquals("Check your email for a 6-digit code.", vm.state.value.message)
        assertNull(vm.state.value.error)
        assertEquals(60, vm.state.value.resendCooldownSeconds)

        // Resend is blocked during the cooldown.
        vm.resendResetCode()
        vm.requestResetCode("User@Example.com")
        assertEquals(1, repository.calls.size)

        dispatcher.scheduler.advanceTimeBy(60_000)
        dispatcher.scheduler.runCurrent()
        assertEquals(0, vm.state.value.resendCooldownSeconds)

        vm.resendResetCode()
        assertEquals(2, repository.calls.size)
    }

    @Test
    fun submitValidatesInputsThenResetsPassword() {
        val repository = FakeSocialRepository()
        val vm = AccountViewModel(repository)
        vm.openPasswordReset("user@example.com")
        vm.requestResetCode("user@example.com")
        repository.calls.clear()

        vm.submitPasswordReset("12ab", "password123", "password123")
        assertEquals("Enter the 6-digit code from your email.", vm.state.value.error)
        assertEquals("code", vm.state.value.errorField)
        assertTrue(repository.calls.isEmpty())

        vm.submitPasswordReset("123456", "short", "short")
        assertEquals("Password must be at least 8 characters.", vm.state.value.error)
        assertEquals("newPassword", vm.state.value.errorField)
        assertTrue(repository.calls.isEmpty())

        vm.submitPasswordReset("123456", "password123", "password456")
        assertEquals("Passwords do not match.", vm.state.value.error)
        assertEquals("confirmPassword", vm.state.value.errorField)
        assertTrue(repository.calls.isEmpty())

        vm.submitPasswordReset(" 123456 ", "password123", "password123")
        assertEquals(listOf("reset:user@example.com:123456:password123"), repository.calls)
        assertEquals(PasswordResetStage.NONE, vm.state.value.resetStage)
        assertEquals(0, vm.state.value.resendCooldownSeconds)
        assertEquals("Password updated. Sign in with your new password.", vm.state.value.message)
        assertNull(vm.state.value.error)
        // The sign-in form keeps this email filled in.
        assertEquals("user@example.com", vm.state.value.resetEmail)
    }

    @Test
    fun invalidCodeShowsServerErrorAndStaysOnCodeStep() {
        val repository = FakeSocialRepository()
        val vm = AccountViewModel(repository)
        vm.openPasswordReset("user@example.com")
        vm.requestResetCode("user@example.com")
        repository.failure = SocialApiException(
            "INVALID_RESET_CODE",
            "That reset code is not valid. Request a new code.",
            "code",
            400,
        )

        vm.submitPasswordReset("000000", "password123", "password123")

        assertEquals(PasswordResetStage.ENTER_CODE, vm.state.value.resetStage)
        assertEquals("That reset code is not valid. Request a new code.", vm.state.value.error)
        assertEquals("code", vm.state.value.errorField)
        assertNull(vm.state.value.message)
    }

    @Test
    fun offlineShowsErrorAndKeepsEmailStep() {
        val repository = FakeSocialRepository()
        val vm = AccountViewModel(repository)
        vm.openPasswordReset("user@example.com")
        repository.failure = SocialApiException(
            "OFFLINE",
            "You are offline. Check your connection and try again.",
        )

        vm.requestResetCode("user@example.com")

        assertEquals(PasswordResetStage.ENTER_EMAIL, vm.state.value.resetStage)
        assertEquals("You are offline. Check your connection and try again.", vm.state.value.error)
        assertNull(vm.state.value.errorField)
        assertEquals(0, vm.state.value.resendCooldownSeconds)
    }

    @Test
    fun invalidEmailIsRejectedBeforeCallingServer() {
        val repository = FakeSocialRepository()
        val vm = AccountViewModel(repository)
        vm.openPasswordReset()

        vm.requestResetCode("bad-email")

        assertEquals("Enter a valid email address.", vm.state.value.error)
        assertEquals("email", vm.state.value.errorField)
        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun closeReturnsToSignInAndStopsCooldown() {
        val repository = FakeSocialRepository()
        val vm = AccountViewModel(repository)
        vm.openPasswordReset("user@example.com")
        vm.requestResetCode("user@example.com")

        vm.closePasswordReset()

        assertEquals(PasswordResetStage.NONE, vm.state.value.resetStage)
        assertEquals(0, vm.state.value.resendCooldownSeconds)
        assertNull(vm.state.value.error)
        dispatcher.scheduler.advanceTimeBy(60_000)
        dispatcher.scheduler.runCurrent()
        assertEquals(0, vm.state.value.resendCooldownSeconds)
    }
}
