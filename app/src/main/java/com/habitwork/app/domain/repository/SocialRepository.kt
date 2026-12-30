package com.habitwork.app.domain.repository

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
import com.habitwork.app.domain.social.SocialSession
import com.habitwork.app.domain.social.UserProfile
import kotlinx.coroutines.flow.StateFlow

/**
 * Remote social features. Every call needs an account and network, except
 * observing [session]. Local features and local Allies never use this.
 */
interface SocialRepository {
    val session: StateFlow<SocialSession?>
    val baseUrl: String

    suspend fun register(
        email: String,
        password: String,
        username: String,
        displayName: String,
    ): UserProfile

    suspend fun login(email: String, password: String): UserProfile
    suspend fun logout()

    /** Sends a 6-digit reset code if the account exists. Never reveals whether it exists. */
    suspend fun requestPasswordReset(email: String)

    /** Sets a new password with the emailed code. The server revokes all sessions. */
    suspend fun resetPassword(email: String, code: String, newPassword: String)

    suspend fun getMe(): AccountSnapshot
    suspend fun updateProfile(
        displayName: String? = null,
        bio: String? = null,
        username: String? = null,
        avatarInitials: String? = null,
    ): UserProfile

    suspend fun updatePrivacy(
        discoverable: Boolean? = null,
        showBio: Boolean? = null,
        allowRequests: Boolean? = null,
    ): PrivacySettings

    suspend fun deleteAccount(password: String, confirm: String)

    suspend fun searchUsers(query: String): List<PublicUser>
    suspend fun getUser(username: String): PublicUser

    suspend fun listFriends(): List<FriendSummary>
    suspend fun listRequests(): FriendRequests
    suspend fun sendRequest(username: String): SentRequest
    suspend fun acceptRequest(requestId: String): FriendSummary
    suspend fun rejectRequest(requestId: String)
    suspend fun cancelRequest(requestId: String)
    suspend fun removeFriend(userId: String)

    suspend fun listBlocks(): List<BlockedUser>
    suspend fun blockUser(userId: String)
    suspend fun unblockUser(userId: String)
    suspend fun reportUser(userId: String, reason: ReportReason, note: String?)

    // Phase 09 challenges, feed and nudges.
    suspend fun createChallenge(
        title: String,
        description: String?,
        durationDays: Int,
        visibility: ChallengeVisibility,
    ): ChallengeDetail

    suspend fun listMyChallenges(): List<ChallengeSummary>
    suspend fun discoverChallenges(query: String? = null): List<ChallengeSummary>
    suspend fun listChallengeInvites(): List<ChallengeInvite>
    suspend fun getChallenge(challengeId: String): ChallengeDetail
    suspend fun joinChallenge(challengeId: String): ChallengeDetail
    suspend fun leaveChallenge(challengeId: String)
    suspend fun deleteChallenge(challengeId: String)
    suspend fun inviteToChallenge(challengeId: String, username: String): ChallengeInvite
    suspend fun acceptChallengeInvite(inviteId: String): ChallengeDetail
    suspend fun declineChallengeInvite(inviteId: String)
    suspend fun cancelChallengeInvite(inviteId: String)
    suspend fun checkIn(challengeId: String, dayKey: String): CheckInResult
    suspend fun nudgeMember(challengeId: String, toUserId: String): Nudge
    suspend fun getFeed(limit: Int = 50, before: String? = null): List<FeedEvent>
    suspend fun setReaction(eventId: String, reaction: ReactionType): FeedEvent
    suspend fun removeReaction(eventId: String)
    suspend fun listNudges(): NudgeInbox
    suspend fun markNudgeRead(nudgeId: String)
    suspend fun markAllNudgesRead()
}
