package com.habitwork.app.data.remote

import com.habitwork.app.domain.social.AccountSnapshot
import com.habitwork.app.domain.social.BlockedUser
import com.habitwork.app.domain.social.FriendRequestItem
import com.habitwork.app.domain.social.FriendRequests
import com.habitwork.app.domain.social.FriendSummary
import com.habitwork.app.domain.social.PrivacySettings
import com.habitwork.app.domain.social.PublicUser
import com.habitwork.app.domain.social.SentRequest
import com.habitwork.app.domain.social.UserProfile
import com.habitwork.app.domain.social.UserRelation
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ErrorEnvelopeDto(val error: ErrorBodyDto)

@Serializable
data class ErrorBodyDto(
    val code: String = "UNKNOWN",
    val message: String = "Something went wrong.",
    val field: String? = null,
)

@Serializable
data class UserDto(
    val id: String,
    val email: String? = null,
    val username: String,
    val displayName: String,
    val bio: String? = null,
    val avatarInitials: String = "",
    val createdAt: String? = null,
)

@Serializable
data class PrivacyDto(
    val discoverable: Boolean = true,
    val showBio: Boolean = false,
    val allowRequests: Boolean = true,
)

@Serializable
data class AuthResponseDto(
    val user: UserDto,
    val accessToken: String,
    val refreshToken: String,
)

@Serializable
data class MeResponseDto(val user: UserDto, val privacy: PrivacyDto)

@Serializable
data class UserResponseDto(val user: UserDto)

@Serializable
data class PrivacyResponseDto(val privacy: PrivacyDto)

@Serializable
data class PublicUserDto(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarInitials: String = "",
    val bio: String? = null,
    val relation: String? = null,
)

@Serializable
data class SearchResponseDto(val items: List<PublicUserDto> = emptyList())

@Serializable
data class FriendDto(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarInitials: String = "",
    val friendsSince: String = "",
)

@Serializable
data class FriendsResponseDto(val items: List<FriendDto> = emptyList())

@Serializable
data class RequestItemDto(
    val id: String,
    val user: PublicUserDto,
    val createdAt: String = "",
)

@Serializable
data class RequestsResponseDto(
    val incoming: List<RequestItemDto> = emptyList(),
    val outgoing: List<RequestItemDto> = emptyList(),
)

@Serializable
data class SentRequestDto(
    val id: String,
    val status: String = "PENDING",
    val user: PublicUserDto,
    val createdAt: String = "",
)

@Serializable
data class StatusResponseDto(val id: String, val status: String = "")

@Serializable
data class BlockedUserDto(
    val id: String,
    val username: String,
    val displayName: String,
    val blockedAt: String = "",
)

@Serializable
data class BlocksResponseDto(val items: List<BlockedUserDto> = emptyList())

@Serializable
data class ReportResponseDto(val id: String, val status: String = "OPEN")

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val username: String,
    @SerialName("displayName") val displayName: String,
)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class LogoutRequest(val refreshToken: String)

@Serializable
data class UpdateProfileRequest(
    val displayName: String? = null,
    val bio: String? = null,
    val username: String? = null,
    val avatarInitials: String? = null,
)

@Serializable
data class UpdatePrivacyRequest(
    val discoverable: Boolean? = null,
    val showBio: Boolean? = null,
    val allowRequests: Boolean? = null,
)

@Serializable
data class DeleteAccountRequest(val password: String, val confirm: String)

@Serializable
data class ForgotPasswordRequest(val email: String)

@Serializable
data class ResetPasswordRequest(
    val email: String,
    val code: String,
    val newPassword: String,
)

@Serializable
data class SendRequestBody(val username: String)

@Serializable
data class BlockRequest(val userId: String)

@Serializable
data class ReportRequest(val userId: String, val reason: String, val note: String? = null)

fun UserDto.toProfile(): UserProfile = UserProfile(
    id = id,
    email = email.orEmpty(),
    username = username,
    displayName = displayName,
    bio = bio,
    avatarInitials = avatarInitials,
)

fun PrivacyDto.toSettings(): PrivacySettings =
    PrivacySettings(discoverable = discoverable, showBio = showBio, allowRequests = allowRequests)

fun PublicUserDto.toDomain(): PublicUser = PublicUser(
    id = id,
    username = username,
    displayName = displayName,
    avatarInitials = avatarInitials,
    bio = bio,
    relation = runCatching { UserRelation.valueOf(relation.orEmpty()) }.getOrDefault(UserRelation.NONE),
)

fun MeResponseDto.toSnapshot(): AccountSnapshot =
    AccountSnapshot(user = user.toProfile(), privacy = privacy.toSettings())

fun FriendDto.toSummary(): FriendSummary = FriendSummary(
    id = id,
    username = username,
    displayName = displayName,
    avatarInitials = avatarInitials,
    friendsSince = friendsSince,
)

fun RequestItemDto.toDomain(): FriendRequestItem = FriendRequestItem(
    id = id,
    user = user.toDomain(),
    createdAt = createdAt,
)

fun RequestsResponseDto.toDomain(): FriendRequests = FriendRequests(
    incoming = incoming.map { it.toDomain() },
    outgoing = outgoing.map { it.toDomain() },
)

fun SentRequestDto.toDomain(): SentRequest = SentRequest(id = id, user = user.toDomain())

fun BlockedUserDto.toDomain(): BlockedUser = BlockedUser(
    id = id,
    username = username,
    displayName = displayName,
    blockedAt = blockedAt,
)
