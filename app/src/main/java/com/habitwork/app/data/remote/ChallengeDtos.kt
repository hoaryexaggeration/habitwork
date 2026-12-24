package com.habitwork.app.data.remote

import com.habitwork.app.domain.social.ChallengeDetail
import com.habitwork.app.domain.social.ChallengeInvite
import com.habitwork.app.domain.social.ChallengeMember
import com.habitwork.app.domain.social.ChallengeMembership
import com.habitwork.app.domain.social.ChallengeSummary
import com.habitwork.app.domain.social.ChallengeVisibility
import com.habitwork.app.domain.social.CheckInResult
import com.habitwork.app.domain.social.FeedChallenge
import com.habitwork.app.domain.social.FeedEvent
import com.habitwork.app.domain.social.FeedEventType
import com.habitwork.app.domain.social.Nudge
import com.habitwork.app.domain.social.NudgeInbox
import com.habitwork.app.domain.social.ReactionCount
import com.habitwork.app.domain.social.ReactionType
import com.habitwork.app.domain.social.SocialUserRef
import kotlinx.serialization.Serializable

@Serializable
data class UserRefDto(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarInitials: String = "",
)

@Serializable
data class ChallengeSummaryDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val visibility: String = "PUBLIC",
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

@Serializable
data class ChallengeListResponseDto(val items: List<ChallengeSummaryDto> = emptyList())

@Serializable
data class MyInviteDto(val id: String, val status: String = "PENDING", val createdAt: String = "")

@Serializable
data class ChallengeMemberDto(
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

@Serializable
data class ChallengeDetailDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val visibility: String = "PUBLIC",
    val durationDays: Int = 0,
    val startDay: String = "",
    val endDay: String = "",
    val memberCount: Int = 0,
    val groupStreak: Int = 0,
    val myPersonalStreak: Int = 0,
    val myCheckedDays: List<String> = emptyList(),
    val isCreator: Boolean = false,
    val isActive: Boolean = true,
    val members: List<ChallengeMemberDto> = emptyList(),
    val bestGroupStreak: Int = 0,
    val myMembership: String = "NONE",
    val myInvite: MyInviteDto? = null,
    val todayUtc: String = "",
    val yesterdayUtc: String = "",
    val canCheckInToday: Boolean = false,
    val canCheckInYesterday: Boolean = false,
)

@Serializable
data class ChallengeInviteDto(
    val id: String,
    val status: String = "PENDING",
    val createdAt: String = "",
    val from: UserRefDto,
    val challenge: ChallengeSummaryDto,
)

@Serializable
data class ChallengeInviteListDto(val items: List<ChallengeInviteDto> = emptyList())

@Serializable
data class CheckInResponseDto(
    val created: Boolean,
    val checkIn: CheckInDto,
    val challenge: ChallengeDetailDto,
)

@Serializable
data class CheckInDto(val dayKey: String, val createdAt: String = "")

@Serializable
data class NudgeChallengeDto(val id: String, val title: String)

@Serializable
data class NudgeDto(
    val id: String,
    val challenge: NudgeChallengeDto,
    val from: UserRefDto,
    val createdAt: String = "",
    val readAt: String? = null,
)

@Serializable
data class NudgeInboxDto(
    val items: List<NudgeDto> = emptyList(),
    val unreadCount: Int = 0,
)

@Serializable
data class FeedChallengeDto(
    val id: String,
    val title: String,
    val visibility: String = "PUBLIC",
)

@Serializable
data class ReactionCountDto(
    val reaction: String,
    val count: Int = 0,
    val mine: Boolean = false,
)

@Serializable
data class FeedEventDto(
    val id: String,
    val type: String,
    val createdAt: String = "",
    val actor: UserRefDto,
    val challenge: FeedChallengeDto,
    val dayKey: String? = null,
    val streakDays: Int? = null,
    val targetUser: UserRefDto? = null,
    val reactions: List<ReactionCountDto> = emptyList(),
    val myReaction: String? = null,
)

@Serializable
data class FeedResponseDto(val items: List<FeedEventDto> = emptyList())

@Serializable
data class CreateChallengeRequest(
    val title: String,
    val description: String? = null,
    val durationDays: Int,
    val visibility: String,
)

@Serializable
data class InviteChallengeRequest(val username: String)

@Serializable
data class CheckInRequest(val dayKey: String)

@Serializable
data class NudgeRequest(val toUserId: String)

@Serializable
data class ReactionRequest(val reaction: String)

private fun visibilityFromApi(value: String): ChallengeVisibility =
    ChallengeVisibility.entries.firstOrNull { it.apiValue == value } ?: ChallengeVisibility.PUBLIC

private fun membershipFromApi(value: String): ChallengeMembership =
    ChallengeMembership.entries.firstOrNull { it.name == value } ?: ChallengeMembership.NONE

private fun reactionFromApi(value: String?): ReactionType? =
    ReactionType.entries.firstOrNull { it.apiValue == value }

fun UserRefDto.toDomain(): SocialUserRef = SocialUserRef(
    id = id,
    username = username,
    displayName = displayName,
    avatarInitials = avatarInitials,
)

fun ChallengeSummaryDto.toDomain(): ChallengeSummary = ChallengeSummary(
    id = id,
    title = title,
    description = description,
    visibility = visibilityFromApi(visibility),
    durationDays = durationDays,
    startDay = startDay,
    endDay = endDay,
    memberCount = memberCount,
    groupStreak = groupStreak,
    myPersonalStreak = myPersonalStreak,
    myCheckedDays = myCheckedDays,
    isCreator = isCreator,
    isActive = isActive,
)

fun ChallengeDetailDto.toDomain(): ChallengeDetail = ChallengeDetail(
    summary = ChallengeSummary(
        id = id,
        title = title,
        description = description,
        visibility = visibilityFromApi(visibility),
        durationDays = durationDays,
        startDay = startDay,
        endDay = endDay,
        memberCount = memberCount,
        groupStreak = groupStreak,
        myPersonalStreak = myPersonalStreak,
        myCheckedDays = myCheckedDays,
        isCreator = isCreator,
        isActive = isActive,
    ),
    members = members.map {
        ChallengeMember(
            userId = it.userId,
            username = it.username,
            displayName = it.displayName,
            avatarInitials = it.avatarInitials,
            isCreator = it.isCreator,
            joinedDay = it.joinedDay,
            personalStreak = it.personalStreak,
            bestPersonalStreak = it.bestPersonalStreak,
            checkedToday = it.checkedToday,
            checkedYesterday = it.checkedYesterday,
        )
    },
    bestGroupStreak = bestGroupStreak,
    myMembership = membershipFromApi(myMembership),
    myInviteId = myInvite?.id,
    todayUtc = todayUtc,
    yesterdayUtc = yesterdayUtc,
    canCheckInToday = canCheckInToday,
    canCheckInYesterday = canCheckInYesterday,
)

fun ChallengeInviteDto.toDomain(): ChallengeInvite = ChallengeInvite(
    id = id,
    status = status,
    createdAt = createdAt,
    from = from.toDomain(),
    challenge = challenge.toDomain(),
)

fun CheckInResponseDto.toDomain(): CheckInResult = CheckInResult(
    created = created,
    dayKey = checkIn.dayKey,
    challenge = challenge.toDomain(),
)

fun NudgeDto.toDomain(): Nudge = Nudge(
    id = id,
    challengeId = challenge.id,
    challengeTitle = challenge.title,
    from = from.toDomain(),
    createdAt = createdAt,
    readAt = readAt,
)

fun NudgeInboxDto.toDomain(): NudgeInbox = NudgeInbox(
    items = items.map { it.toDomain() },
    unreadCount = unreadCount,
)

fun FeedEventDto.toDomain(): FeedEvent = FeedEvent(
    id = id,
    type = FeedEventType.fromApi(type),
    createdAt = createdAt,
    actor = actor.toDomain(),
    challenge = FeedChallenge(
        id = challenge.id,
        title = challenge.title,
        visibility = visibilityFromApi(challenge.visibility),
    ),
    dayKey = dayKey,
    streakDays = streakDays,
    targetUser = targetUser?.toDomain(),
    reactions = reactions.mapNotNull { dto ->
        reactionFromApi(dto.reaction)?.let { type ->
            ReactionCount(reaction = type, count = dto.count, mine = dto.mine)
        }
    },
    myReaction = reactionFromApi(myReaction),
)
