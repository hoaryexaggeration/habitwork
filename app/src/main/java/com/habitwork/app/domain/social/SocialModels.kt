package com.habitwork.app.domain.social

/** Signed-in account session. Tokens never appear in logs or UI. */
data class SocialSession(
    val userId: String,
    val email: String,
    val username: String,
    val displayName: String,
    val accessToken: String,
    val refreshToken: String,
)

/** Full private profile of the signed-in user. */
data class UserProfile(
    val id: String,
    val email: String,
    val username: String,
    val displayName: String,
    val bio: String?,
    val avatarInitials: String,
)

data class PrivacySettings(
    val discoverable: Boolean = true,
    val showBio: Boolean = false,
    val allowRequests: Boolean = true,
)

data class AccountSnapshot(
    val user: UserProfile,
    val privacy: PrivacySettings,
)

enum class UserRelation {
    NONE,
    REQUEST_SENT,
    REQUEST_RECEIVED,
    FRIEND,
    BLOCKED_BY_ME,
}

/** Public view of another user. Bio is null unless that user allows it. */
data class PublicUser(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarInitials: String,
    val bio: String? = null,
    val relation: UserRelation = UserRelation.NONE,
)

data class FriendSummary(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarInitials: String,
    val friendsSince: String,
)

data class FriendRequestItem(
    val id: String,
    val user: PublicUser,
    val createdAt: String,
)

data class FriendRequests(
    val incoming: List<FriendRequestItem> = emptyList(),
    val outgoing: List<FriendRequestItem> = emptyList(),
)

data class SentRequest(
    val id: String,
    val user: PublicUser,
)

data class BlockedUser(
    val id: String,
    val username: String,
    val displayName: String,
    val blockedAt: String,
)

enum class ReportReason(val apiValue: String, val label: String) {
    HARASSMENT("HARASSMENT", "Harassment"),
    SPAM("SPAM", "Spam"),
    IMPERSONATION("IMPERSONATION", "Impersonation"),
    OTHER("OTHER", "Other"),
}

/** Error from the social layer. [code] is the server error code or a local code. */
class SocialApiException(
    val code: String,
    override val message: String,
    val field: String? = null,
    val httpStatus: Int = 0,
) : Exception(message)
