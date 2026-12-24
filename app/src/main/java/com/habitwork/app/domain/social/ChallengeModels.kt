package com.habitwork.app.domain.social

/** Small public user reference used in challenges, feed and nudges. */
data class SocialUserRef(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarInitials: String = "",
)

enum class ChallengeVisibility(val apiValue: String, val label: String) {
    PUBLIC("PUBLIC", "Public"),
    PRIVATE("PRIVATE", "Private"),
}

enum class ChallengeMembership {
    ACTIVE,
    INVITED,
    NONE,
}

enum class ReactionType(val apiValue: String, val label: String, val symbol: String) {
    THUMBS_UP("THUMBS_UP", "Like", "\uD83D\uDC4D"),
    HEART("HEART", "Love", "\u2764\uFE0F"),
    FLEX("FLEX", "Strong", "\uD83D\uDCAA"),
    CELEBRATE("CELEBRATE", "Celebrate", "\uD83C\uDF89"),
}

enum class FeedEventType {
    CHALLENGE_CREATED,
    CHALLENGE_JOINED,
    CHECK_IN,
    STREAK_MILESTONE,
    NUDGE,
    UNKNOWN;

    companion object {
        fun fromApi(value: String): FeedEventType =
            entries.firstOrNull { it.name == value } ?: UNKNOWN
    }
}

data class ChallengeSummary(
    val id: String,
    val title: String,
    val description: String? = null,
    val visibility: ChallengeVisibility = ChallengeVisibility.PUBLIC,
    val durationDays: Int = 0,
    val startDay: String = "",
    val endDay: String = "",
    val memberCount: Int = 0,
    val groupStreak: Int = 0,
    val myPersonalStreak: Int = 0,
    val myCheckedDays: List<String> = emptyList(),
    val isCreator: Boolean = false,
    val isActive: Boolean = true,
)

data class ChallengeMember(
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarInitials: String = "",
    val isCreator: Boolean = false,
    val joinedDay: String = "",
    val personalStreak: Int = 0,
    val bestPersonalStreak: Int = 0,
    val checkedToday: Boolean = false,
    val checkedYesterday: Boolean = false,
)

data class ChallengeDetail(
    val summary: ChallengeSummary,
    val members: List<ChallengeMember> = emptyList(),
    val bestGroupStreak: Int = 0,
    val myMembership: ChallengeMembership = ChallengeMembership.NONE,
    val myInviteId: String? = null,
    val todayUtc: String = "",
    val yesterdayUtc: String = "",
    val canCheckInToday: Boolean = false,
    val canCheckInYesterday: Boolean = false,
)

data class ChallengeInvite(
    val id: String,
    val status: String,
    val createdAt: String,
    val from: SocialUserRef,
    val challenge: ChallengeSummary,
)

data class CheckInResult(
    val created: Boolean,
    val dayKey: String,
    val challenge: ChallengeDetail,
)

data class ReactionCount(
    val reaction: ReactionType,
    val count: Int,
    val mine: Boolean,
)

data class FeedChallenge(val id: String, val title: String, val visibility: ChallengeVisibility)

data class FeedEvent(
    val id: String,
    val type: FeedEventType,
    val createdAt: String,
    val actor: SocialUserRef,
    val challenge: FeedChallenge,
    val dayKey: String? = null,
    val streakDays: Int? = null,
    val targetUser: SocialUserRef? = null,
    val reactions: List<ReactionCount> = emptyList(),
    val myReaction: ReactionType? = null,
)

data class Nudge(
    val id: String,
    val challengeId: String,
    val challengeTitle: String,
    val from: SocialUserRef,
    val createdAt: String,
    val readAt: String? = null,
)

data class NudgeInbox(
    val items: List<Nudge> = emptyList(),
    val unreadCount: Int = 0,
)
