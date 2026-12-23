package com.habitwork.app.data.remote

import com.habitwork.app.domain.repository.SocialRepository
import com.habitwork.app.domain.social.AccountSnapshot
import com.habitwork.app.domain.social.BlockedUser
import com.habitwork.app.domain.social.FriendRequests
import com.habitwork.app.domain.social.FriendSummary
import com.habitwork.app.domain.social.PrivacySettings
import com.habitwork.app.domain.social.PublicUser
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

    private fun encodeId(id: String): String {
        if (id.isEmpty()) throw SocialApiException("VALIDATION_ERROR", "Missing id.")
        return URLEncoder.encode(id, "UTF-8")
    }
}
