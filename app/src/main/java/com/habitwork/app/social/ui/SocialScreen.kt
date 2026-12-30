package com.habitwork.app.social.ui

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.habitwork.app.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.MainActivity
import com.habitwork.app.domain.social.ChallengeInvite
import com.habitwork.app.domain.social.ChallengeSummary
import com.habitwork.app.domain.social.ChallengeVisibility
import com.habitwork.app.domain.social.FeedEvent
import com.habitwork.app.domain.social.FeedEventType
import com.habitwork.app.domain.social.Nudge
import com.habitwork.app.domain.social.ReactionType
import com.habitwork.app.ui.components.DuolingoButton
import com.habitwork.app.ui.theme.HabitAccents
import com.habitwork.app.ui.theme.HabitTints



@Composable
fun SocialScreen(
    onOpenAccount: () -> Unit,
    onOpenChallenge: (String) -> Unit,
    viewModel: SocialViewModel = viewModel(factory = SocialViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    val openNudges by MainActivity.pendingOpenSocialNudges
    LaunchedEffect(openNudges) {
        if (openNudges) {
            selectedSection = 2
            MainActivity.pendingOpenSocialNudges.value = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        HabitTints.Indigo,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.social_social),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.social_challenges_shared_streaks_and_friendly_nudge),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.signedIn) {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.social_refresh_social),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
                IconButton(onClick = onOpenAccount) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.account_account),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            when {
                state.isLoading && !state.loadedOnce -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                !state.signedIn -> SignedOutSocialCard(
                    message = state.message,
                    onOpenAccount = onOpenAccount,
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                stringResource(R.string.social_tab_challenges),
                                stringResource(R.string.social_tab_feed),
                                stringResource(R.string.social_tab_nudges),
                            ).forEachIndexed { index, title ->
                                FilterChip(
                                    selected = selectedSection == index,
                                    onClick = { selectedSection = index },
                                    label = {
                                        Text(
                                            text = if (index == 2 && state.unreadNudges > 0) {
                                                stringResource(R.string.social_tab_with_unread, title, state.unreadNudges)
                                            } else {
                                                title
                                            },
                                            fontWeight = FontWeight.Bold,
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    state.error?.let { error ->
                        item {
                            MessageCard(
                                text = error,
                                isError = true,
                                actionLabel = stringResource(R.string.challenge_dismiss),
                                onAction = viewModel::clearError,
                            )
                        }
                    }
                    state.message?.let { message ->
                        item {
                            MessageCard(
                                text = message,
                                isError = false,
                                actionLabel = stringResource(R.string.challenge_dismiss),
                                onAction = viewModel::clearMessage,
                            )
                        }
                    }

                    if (state.isLoading) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    when (selectedSection) {
                        0 -> {
                            val joinedIds = state.challenges.map { it.id }.toSet()
                            item {
                                DuolingoButton(
                                    text = stringResource(R.string.social_create_challenge),
                                    onClick = { showCreateDialog = true },
                                    leadingIcon = Icons.Default.Add,
                                    containerColor = HabitAccents.Blue,
                                    contentColor = HabitAccents.OnAccent,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (state.invites.isNotEmpty()) {
                                item { SectionTitle(stringResource(R.string.social_section_invites), state.invites.size) }
                                items(state.invites, key = { "invite-${it.id}" }) { invite ->
                                    InviteCard(
                                        invite = invite,
                                        busy = state.isBusy && state.busyId == invite.id,
                                        onAccept = { viewModel.acceptInvite(invite.id) },
                                        onDecline = { viewModel.declineInvite(invite.id) },
                                    )
                                }
                            }
                            item { SectionTitle(stringResource(R.string.social_section_my_challenges), state.challenges.size) }
                            if (state.challenges.isEmpty()) {
                                item {
                                    HintCard(stringResource(R.string.social_no_challenges_hint))
                                }
                            } else {
                                items(state.challenges, key = { "mine-${it.id}" }) { challenge ->
                                    ChallengeCard(
                                        challenge = challenge,
                                        onClick = { onOpenChallenge(challenge.id) },
                                    )
                                }
                            }
                            item { SectionTitle(stringResource(R.string.social_section_discover), null) }
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedTextField(
                                        value = state.discoverQuery,
                                        onValueChange = viewModel::onDiscoverQueryChange,
                                        modifier = Modifier.weight(1f),
                                        label = { Text(stringResource(R.string.social_search_public_challenges)) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    Button(
                                        onClick = { viewModel.discover() },
                                        enabled = !state.isDiscovering,
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.friends_search))
                                    }
                                }
                            }
                            if (state.isDiscovering) {
                                item {
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(26.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            } else if (state.hasDiscovered) {
                                if (state.discoverResults.isEmpty()) {
                                    item { HintCard(stringResource(R.string.social_no_public_hint)) }
                                } else {
                                    items(
                                        state.discoverResults.filter { it.id !in joinedIds },
                                        key = { "discover-${it.id}" },
                                    ) { challenge ->
                                        DiscoverChallengeCard(
                                            challenge = challenge,
                                            busy = state.isBusy && state.busyId == challenge.id,
                                            onOpen = { onOpenChallenge(challenge.id) },
                                            onJoin = { viewModel.joinChallenge(challenge.id) },
                                        )
                                    }
                                }
                            }
                        }

                        1 -> {
                            if (state.feed.isEmpty()) {
                                item {
                                    HintCard(stringResource(R.string.social_no_activity_hint))
                                }
                            } else {
                                items(state.feed, key = { "feed-${it.id}" }) { event ->
                                    FeedEventCard(
                                        event = event,
                                        myUserId = state.myUserId,
                                        busyNudge = state.isBusy && state.busyId == event.actor.id,
                                        onReact = { reaction -> viewModel.toggleReaction(event.id, reaction) },
                                        onNudge = {
                                            viewModel.nudge(event.challenge.id, event.actor.id, event.actor.username)
                                        },
                                    )
                                }
                            }
                        }

                        else -> {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (state.unreadNudges > 0) {
                                            pluralStringResource(
                                                R.plurals.social_unread_nudges,
                                                state.unreadNudges,
                                                state.unreadNudges,
                                            )
                                        } else {
                                            stringResource(R.string.social_no_unread_nudges)
                                        },
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (state.unreadNudges > 0) {
                                        TextButton(onClick = viewModel::markAllNudgesRead) {
                                            Text(stringResource(R.string.social_mark_all_read), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            if (state.nudges.isEmpty()) {
                                item {
                                    HintCard(stringResource(R.string.social_no_nudges_hint))
                                }
                            } else {
                                items(state.nudges, key = { "nudge-${it.id}" }) { nudge ->
                                    NudgeCard(
                                        nudge = nudge,
                                        onMarkRead = { viewModel.markNudgeRead(nudge.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateChallengeDialog(
            busy = state.isBusy,
            onDismiss = { if (!state.isBusy) showCreateDialog = false },
            onCreate = { title, description, days, visibility ->
                viewModel.createChallenge(title, description, days, visibility) { id ->
                    showCreateDialog = false
                    onOpenChallenge(id)
                }
            },
        )
    }
}

@Composable
private fun SignedOutSocialCard(message: String?, onOpenAccount: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Default.Group,
                    contentDescription = null,
                    tint = HabitAccents.Blue,
                    modifier = Modifier.size(40.dp),
                )
                Text(
                    text = stringResource(R.string.social_join_challenges_with_friends),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = message ?: stringResource(R.string.social_signed_out_note),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DuolingoButton(
                    text = stringResource(R.string.social_account_sign_in),
                    onClick = onOpenAccount,
                    leadingIcon = Icons.Default.Settings,
                    containerColor = HabitAccents.Blue,
                    contentColor = HabitAccents.OnAccent,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, count: Int?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (count != null) {
            Text(
                text = count.toString(),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MessageCard(
    text: String,
    isError: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.secondaryContainer
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                fontSize = 13.sp,
                color = if (isError) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onAction) {
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun HintCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp),
        )
    }
}

@Composable
private fun AvatarBadge(initials: String, color: Color) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.25f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials.ifBlank { "?" },
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = color,
        )
    }
}

@Composable
private fun ChallengeCard(
    challenge: ChallengeSummary,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = if (challenge.isActive) HabitAccents.Gold else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = challenge.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(
                    if (challenge.isActive) stringResource(R.string.common_active)
                    else stringResource(R.string.common_ended)
                )
            }
            Text(
                text = stringResource(
                    R.string.social_my_challenge_meta,
                    challenge.visibility.label,
                    pluralStringResource(
                        R.plurals.social_members,
                        challenge.memberCount,
                        challenge.memberCount,
                    ),
                    challenge.startDay,
                    challenge.endDay,
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!challenge.description.isNullOrBlank()) {
                Text(
                    text = challenge.description,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatPill(stringResource(R.string.challenge_group_streak), "${challenge.groupStreak}d")
                StatPill(stringResource(R.string.challenge_your_streak), "${challenge.myPersonalStreak}d")
            }
        }
    }
}

@Composable
private fun DiscoverChallengeCard(
    challenge: ChallengeSummary,
    busy: Boolean,
    onOpen: () -> Unit,
    onJoin: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = challenge.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(
                    if (challenge.isActive) stringResource(R.string.common_active)
                    else stringResource(R.string.common_ended)
                )
            }
            Text(
                text = stringResource(
                    R.string.social_discover_meta,
                    pluralStringResource(
                        R.plurals.social_members,
                        challenge.memberCount,
                        challenge.memberCount,
                    ),
                    challenge.startDay,
                    challenge.endDay,
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!challenge.description.isNullOrBlank()) {
                Text(
                    text = challenge.description,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpen,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.social_view)) }
                Button(
                    onClick = onJoin,
                    enabled = !busy && challenge.isActive,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        if (busy) stringResource(R.string.social_joining)
                        else stringResource(R.string.social_join)
                    )
                }
            }
        }
    }
}

@Composable
private fun InviteCard(
    invite: ChallengeInvite,
    busy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, HabitAccents.Purple.copy(alpha = 0.6f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = invite.challenge.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    R.string.social_invite_line,
                    invite.from.username,
                    invite.challenge.visibility.label.lowercase(),
                ),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAccept,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        if (busy) stringResource(R.string.social_working)
                        else stringResource(R.string.social_accept)
                    )
                }
                OutlinedButton(
                    onClick = onDecline,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.challenge_decline)) }
            }
        }
    }
}

@Composable
private fun FeedEventCard(
    event: FeedEvent,
    myUserId: String?,
    busyNudge: Boolean,
    onReact: (ReactionType) -> Unit,
    onNudge: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarBadge(event.actor.avatarInitials, HabitAccents.Blue)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = event.actor.displayName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.social_user_time,
                            event.actor.username,
                            dayLabel(event.createdAt),
                        ),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (event.type != FeedEventType.NUDGE && event.actor.id != myUserId) {
                    TextButton(onClick = onNudge, enabled = !busyNudge) {
                        Text(
                            if (busyNudge) stringResource(R.string.social_sending)
                            else stringResource(R.string.common_nudge),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Text(
                text = feedActionText(event),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (event.type != FeedEventType.NUDGE) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReactionType.entries.forEach { reaction ->
                        val info = event.reactions.firstOrNull { it.reaction == reaction }
                        FilterChip(
                            selected = event.myReaction == reaction,
                            onClick = { onReact(reaction) },
                            label = {
                                Text(
                                    text = if ((info?.count ?: 0) > 0) {
                                        stringResource(R.string.social_reaction_count, reaction.symbol, info?.count ?: 0)
                                    } else {
                                        reaction.symbol
                                    },
                                    fontSize = 12.sp,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NudgeCard(
    nudge: Nudge,
    onMarkRead: () -> Unit,
) {
    val unread = nudge.readAt == null
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (unread) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (unread) HabitAccents.Gold.copy(alpha = 0.8f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AvatarBadge(nudge.from.avatarInitials, HabitAccents.Gold)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.social_nudged_you, nudge.from.username),
                    fontSize = 14.sp,
                    fontWeight = if (unread) FontWeight.ExtraBold else FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.social_challenge_time,
                        nudge.challengeTitle,
                        dayLabel(nudge.createdAt),
                    ),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (unread) {
                OutlinedButton(
                    onClick = onMarkRead,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) { Text(stringResource(R.string.social_read), fontSize = 12.sp) }
            } else {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = stringResource(R.string.social_read),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun StatusPill(text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun CreateChallengeDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String?, Int, ChallengeVisibility) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var durationDays by rememberSaveable { mutableIntStateOf(7) }
    var visibility by remember { mutableStateOf(ChallengeVisibility.PUBLIC) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.social_new_challenge), fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.calendar_title)) },
                    placeholder = { Text(stringResource(R.string.social_7_day_walk)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.social_description_optional)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.social_length), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 14, 21, 30).forEach { days ->
                        FilterChip(
                            selected = durationDays == days,
                            onClick = { durationDays = days },
                            label = { Text(stringResource(R.string.social_days_short, days)) },
                        )
                    }
                }
                Text(stringResource(R.string.social_visibility), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChallengeVisibility.entries.forEach { option ->
                        FilterChip(
                            selected = visibility == option,
                            onClick = { visibility = option },
                            label = { Text(option.label) },
                        )
                    }
                }
                Text(
                    text = if (visibility == ChallengeVisibility.PUBLIC) {
                        stringResource(R.string.social_visibility_public_note)
                    } else {
                        stringResource(R.string.social_visibility_private_note)
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(title, description, durationDays, visibility) },
                enabled = !busy,
            ) {
                Text(
                    if (busy) stringResource(R.string.social_creating)
                    else stringResource(R.string.social_create),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.streaks_cancel)) }
        },
    )
}

@Composable
private fun feedActionText(event: FeedEvent): String = when (event.type) {
    FeedEventType.CHALLENGE_CREATED ->
        stringResource(R.string.social_feed_started, event.challenge.title)
    FeedEventType.CHALLENGE_JOINED ->
        stringResource(R.string.social_feed_joined, event.challenge.title)
    FeedEventType.CHECK_IN -> {
        val streak = event.streakDays ?: 0
        val day = event.dayKey
        if (day != null) {
            stringResource(R.string.social_feed_checked_in_day, day, event.challenge.title, streak)
        } else {
            stringResource(R.string.social_feed_checked_in, event.challenge.title, streak)
        }
    }
    FeedEventType.STREAK_MILESTONE ->
        stringResource(R.string.social_feed_milestone, event.streakDays ?: 0, event.challenge.title)
    FeedEventType.NUDGE ->
        stringResource(
            R.string.social_feed_nudged,
            event.targetUser?.displayName ?: stringResource(R.string.social_a_teammate),
            event.challenge.title,
        )
    FeedEventType.UNKNOWN ->
        stringResource(R.string.social_feed_updated, event.challenge.title)
}

internal fun dayLabel(iso: String): String =
    if (iso.length >= 10) iso.substring(0, 10) else iso
