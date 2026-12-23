package com.habitwork.app.domain.repository

import com.habitwork.app.domain.social.AccountSnapshot
import com.habitwork.app.domain.social.BlockedUser
import com.habitwork.app.domain.social.FriendRequests
import com.habitwork.app.domain.social.FriendSummary
import com.habitwork.app.domain.social.PrivacySettings
import com.habitwork.app.domain.social.PublicUser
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
}
