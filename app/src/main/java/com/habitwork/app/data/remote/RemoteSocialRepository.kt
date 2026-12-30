package com.habitwork.app.data.remote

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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.encodeToString
import java.net.URLEncoder

/** Remote implementation of [SocialRepository] on top of [SocialApiClient]. */
class RemoteSocialRepository(
    private val api: SocialApiClient,
    private val tokenStore: TokenStore,
    override val baseUrl: String,
) : SocialRepository {

    override val session: StateFlow<SocialSession?> = tokenStore.session

    private fun encodeAuth(dto: AuthResponseDto): UserProfile {
        val profile = dto.user.toProfile()
        tokenStore.save(
            SocialSession(
                userId = profile.id,
                email = profile.email,
                username = profile.username,
                displayName = profile.displayName,
                accessToken = dto.accessToken,
                refreshToken = dto.refreshToken,
            )
        )
        return profile
    }

    override suspend fun register(
        email: String,
        password: String,
        username: String,
        displayName: String,
    ): UserProfile {
        val body = api.json.encodeToString(RegisterRequest(email, password, username, displayName))
        val raw = api.post("/auth/register", body, auth = false)
        val dto = api.json.decodeFromString<AuthResponseDto>(raw)
        return encodeAuth(dto)
    }

    override suspend fun login(email: String, password: String): UserProfile {
        val body = api.json.encodeToString(LoginRequest(email, password))
        val raw = api.post("/auth/login", body, auth = false)
        val dto = api.json.decodeFromString<AuthResponseDto>(raw)
        return encodeAuth(dto)
    }

    override suspend fun logout() {
        val current = tokenStore.session.value
        try {
            if (current != null) {
                val body = api.json.encodeToString(LogoutRequest(current.refreshToken))
                api.post("/auth/logout", body, auth = false)
            }
        } catch (_: Throwable) {
            // Sign-out still works offline; the local session is cleared below.
        } finally {
            tokenStore.clear()
        }
    }

    override suspend fun requestPasswordReset(email: String) {
        val body = api.json.encodeToString(ForgotPasswordRequest(email.trim().lowercase()))
        api.post("/auth/password/forgot", body, auth = false)
    }

    override suspend fun resetPassword(email: String, code: String, newPassword: String) {
        val body = api.json.encodeToString(
            ResetPasswordRequest(email.trim().lowercase(), code.trim(), newPassword)
        )
        api.post("/auth/password/reset", body, auth = false)
    }

    override suspend fun getMe(): AccountSnapshot {
        val raw = api.get("/me")
        return api.json.decodeFromString<MeResponseDto>(raw).toSnapshot()
    }

    override suspend fun updateProfile(
        displayName: String?,
        bio: String?,
        username: String?,
        avatarInitials: String?,
    ): UserProfile {
        val body = api.json.encodeToString(
            UpdateProfileRequest(displayName, bio, username, avatarInitials)
        )
        val raw = api.patch("/me", body)
        val dto = api.json.decodeFromString<UserResponseDto>(raw)
        val profile = dto.user.toProfile()
        tokenStore.session.value?.let { current ->
            tokenStore.save(
                current.copy(
                    username = profile.username,
                    displayName = profile.displayName,
                    email = profile.email,
                )
            )
        }
        return profile
    }

    override suspend fun updatePrivacy(
        discoverable: Boolean?,
        showBio: Boolean?,
        allowRequests: Boolean?,
    ): PrivacySettings {
        val body = api.json.encodeToString(
            UpdatePrivacyRequest(discoverable, showBio, allowRequests)
        )
        val raw = api.patch("/me/privacy", body)
        return api.json.decodeFromString<PrivacyResponseDto>(raw).privacy.toSettings()
    }

    override suspend fun deleteAccount(password: String, confirm: String) {
        val body = api.json.encodeToString(DeleteAccountRequest(password, confirm))
        api.delete("/me", body)
        tokenStore.clear()
    }

    override suspend fun searchUsers(query: String): List<PublicUser> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val raw = api.get("/users/search?q=$encoded")
        return api.json.decodeFromString<SearchResponseDto>(raw).items.map { it.toDomain() }
    }

    override suspend fun getUser(username: String): PublicUser {
        val encoded = URLEncoder.encode(username.trim().lowercase(), "UTF-8")
        val raw = api.get("/users/$encoded")
        return api.json.decodeFromString<PublicUserDto>(raw).toDomain()
    }

    override suspend fun listFriends(): List<FriendSummary> {
        val raw = api.get("/friends")
        return api.json.decodeFromString<FriendsResponseDto>(raw).items.map { it.toSummary() }
    }

    override suspend fun listRequests(): FriendRequests {
        val raw = api.get("/friends/requests")
        return api.json.decodeFromString<RequestsResponseDto>(raw).toDomain()
    }

    override suspend fun sendRequest(username: String): SentRequest {
        val body = api.json.encodeToString(SendRequestBody(username.trim().lowercase()))
        val raw = api.post("/friends/requests", body)
        return api.json.decodeFromString<SentRequestDto>(raw).toDomain()
    }

    override suspend fun acceptRequest(requestId: String): FriendSummary {
        val raw = api.post("/friends/requests/${encodeId(requestId)}/accept")
        return api.json.decodeFromString<FriendDto>(raw).toSummary()
    }

    override suspend fun rejectRequest(requestId: String) {
        api.post("/friends/requests/${encodeId(requestId)}/reject")
    }

    override suspend fun cancelRequest(requestId: String) {
        api.delete("/friends/requests/${encodeId(requestId)}")
    }

    override suspend fun removeFriend(userId: String) {
        api.delete("/friends/${encodeId(userId)}")
    }

    override suspend fun listBlocks(): List<BlockedUser> {
        val raw = api.get("/blocks")
        return api.json.decodeFromString<BlocksResponseDto>(raw).items.map { it.toDomain() }
    }

    override suspend fun blockUser(userId: String) {
        val body = api.json.encodeToString(BlockRequest(userId))
        api.post("/blocks", body)
    }

    override suspend fun unblockUser(userId: String) {
        api.delete("/blocks/${encodeId(userId)}")
    }

    override suspend fun reportUser(userId: String, reason: ReportReason, note: String?) {
        val body = api.json.encodeToString(
            ReportRequest(userId, reason.apiValue, note?.trim()?.takeIf { it.isNotEmpty() })
        )
        api.post("/reports", body)
    }

    override suspend fun createChallenge(
        title: String,
        description: String?,
        durationDays: Int,
        visibility: ChallengeVisibility,
    ): ChallengeDetail {
        val body = api.json.encodeToString(
            CreateChallengeRequest(
                title = title.trim(),
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                durationDays = durationDays,
                visibility = visibility.apiValue,
            )
        )
        val raw = api.post("/challenges", body)
        return api.json.decodeFromString<ChallengeDetailDto>(raw).toDomain()
    }

    override suspend fun listMyChallenges(): List<ChallengeSummary> {
        val raw = api.get("/challenges/mine")
        return api.json.decodeFromString<ChallengeListResponseDto>(raw).items.map { it.toDomain() }
    }

    override suspend fun discoverChallenges(query: String?): List<ChallengeSummary> {
        val q = query?.trim().orEmpty()
        val path = if (q.isEmpty()) {
            "/challenges/discover"
        } else {
            "/challenges/discover?q=${URLEncoder.encode(q, "UTF-8")}"
        }
        val raw = api.get(path)
        return api.json.decodeFromString<ChallengeListResponseDto>(raw).items.map { it.toDomain() }
    }

    override suspend fun listChallengeInvites(): List<ChallengeInvite> {
        val raw = api.get("/challenges/invites")
        return api.json.decodeFromString<ChallengeInviteListDto>(raw).items.map { it.toDomain() }
    }

    override suspend fun getChallenge(challengeId: String): ChallengeDetail {
        val raw = api.get("/challenges/${encodeId(challengeId)}")
        return api.json.decodeFromString<ChallengeDetailDto>(raw).toDomain()
    }

    override suspend fun joinChallenge(challengeId: String): ChallengeDetail {
        val raw = api.post("/challenges/${encodeId(challengeId)}/join")
        return api.json.decodeFromString<ChallengeDetailDto>(raw).toDomain()
    }

    override suspend fun leaveChallenge(challengeId: String) {
        api.delete("/challenges/${encodeId(challengeId)}/membership")
    }

    override suspend fun deleteChallenge(challengeId: String) {
        api.delete("/challenges/${encodeId(challengeId)}")
    }

    override suspend fun inviteToChallenge(challengeId: String, username: String): ChallengeInvite {
        val body = api.json.encodeToString(InviteChallengeRequest(username.trim().lowercase()))
        val raw = api.post("/challenges/${encodeId(challengeId)}/invites", body)
        return api.json.decodeFromString<ChallengeInviteDto>(raw).toDomain()
    }

    override suspend fun acceptChallengeInvite(inviteId: String): ChallengeDetail {
        val raw = api.post("/challenges/invites/${encodeId(inviteId)}/accept")
        return api.json.decodeFromString<ChallengeDetailDto>(raw).toDomain()
    }

    override suspend fun declineChallengeInvite(inviteId: String) {
        api.post("/challenges/invites/${encodeId(inviteId)}/decline")
    }

    override suspend fun cancelChallengeInvite(inviteId: String) {
        api.delete("/challenges/invites/${encodeId(inviteId)}")
    }

    override suspend fun checkIn(challengeId: String, dayKey: String): CheckInResult {
        val body = api.json.encodeToString(CheckInRequest(dayKey))
        val raw = api.post("/challenges/${encodeId(challengeId)}/check-ins", body)
        return api.json.decodeFromString<CheckInResponseDto>(raw).toDomain()
    }

    override suspend fun nudgeMember(challengeId: String, toUserId: String): Nudge {
        val body = api.json.encodeToString(NudgeRequest(toUserId))
        val raw = api.post("/challenges/${encodeId(challengeId)}/nudges", body)
        return api.json.decodeFromString<NudgeDto>(raw).toDomain()
    }

    override suspend fun getFeed(limit: Int, before: String?): List<FeedEvent> {
        val query = buildString {
            append("/feed?limit=").append(limit.coerceIn(1, 50))
            if (!before.isNullOrBlank()) {
                append("&before=").append(URLEncoder.encode(before, "UTF-8"))
            }
        }
        val raw = api.get(query)
        return api.json.decodeFromString<FeedResponseDto>(raw).items.map { it.toDomain() }
    }

    override suspend fun setReaction(eventId: String, reaction: ReactionType): FeedEvent {
        val body = api.json.encodeToString(ReactionRequest(reaction.apiValue))
        val raw = api.put("/feed/${encodeId(eventId)}/reaction", body)
        return api.json.decodeFromString<FeedEventDto>(raw).toDomain()
    }

    override suspend fun removeReaction(eventId: String) {
        api.delete("/feed/${encodeId(eventId)}/reaction")
    }

    override suspend fun listNudges(): NudgeInbox {
        val raw = api.get("/nudges")
        return api.json.decodeFromString<NudgeInboxDto>(raw).toDomain()
    }

    override suspend fun markNudgeRead(nudgeId: String) {
        api.post("/nudges/${encodeId(nudgeId)}/read")
    }

    override suspend fun markAllNudgesRead() {
        api.post("/nudges/read-all")
    }

    private fun encodeId(id: String): String {
        if (id.isEmpty()) throw SocialApiException("VALIDATION_ERROR", "Missing id.")
        return URLEncoder.encode(id, "UTF-8")
    }
}
