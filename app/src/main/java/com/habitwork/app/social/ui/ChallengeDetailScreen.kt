package com.habitwork.app.social.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.habitwork.app.domain.social.ChallengeDetail
import com.habitwork.app.domain.social.ChallengeMember
import com.habitwork.app.domain.social.ChallengeMembership
import com.habitwork.app.domain.social.ChallengeVisibility
import com.habitwork.app.ui.components.DuolingoButton
import com.habitwork.app.ui.theme.HabitAccents
import com.habitwork.app.ui.theme.HabitTints


@Composable
fun ChallengeDetailScreen(
    challengeId: String,
    onBack: () -> Unit,
    viewModel: ChallengeDetailViewModel = viewModel(
        key = "challenge-$challengeId",
        factory = ChallengeDetailViewModel.factory(challengeId),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var inviteUsername by rememberSaveable { mutableStateOf("") }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.closed) {
        if (state.closed) onBack()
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
                    .padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.streaks_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.challenge_challenge),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.challenge_utc_days_check_in_for_today_or_yesterday),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.signedIn) {
                    IconButton(onClick = { viewModel.load() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.challenge_refresh_challenge),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            val detail = state.detail
            when {
                state.isLoading && detail == null -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) }

                detail == null -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DetailMessageCard(
                        text = state.error ?: stringResource(R.string.challenge_load_failed),
                        isError = true,
                        onDismiss = viewModel::clearError,
                    )
                    DuolingoButton(
                        text = stringResource(R.string.backup_upload_try_again),
                        onClick = { viewModel.load() },
                        leadingIcon = Icons.Default.Refresh,
                        containerColor = HabitAccents.Blue,
                        contentColor = HabitAccents.OnAccent,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    state.error?.let { error ->
                        item {
                            DetailMessageCard(
                                text = error,
                                isError = true,
                                onDismiss = viewModel::clearError,
                            )
                        }
                    }
                    state.message?.let { message ->
                        item {
                            DetailMessageCard(
                                text = message,
                                isError = false,
                                onDismiss = viewModel::clearMessage,
                            )
                        }
                    }

                    item { ChallengeSummaryCard(detail) }

                    if (detail.myMembership == ChallengeMembership.ACTIVE) {
                        item {
                            CheckInCard(
                                detail = detail,
                                busy = state.isBusy,
                                onCheckIn = { dayKey -> viewModel.checkIn(dayKey) },
                            )
                        }
                    }

                    val inviteId = detail.myInviteId
                    if (detail.myMembership == ChallengeMembership.INVITED && inviteId != null) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                border = BorderStroke(1.dp, HabitAccents.Gold.copy(alpha = 0.7f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.challenge_you_were_invited_to_this_challenge),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { viewModel.acceptInvite(inviteId) },
                                            enabled = !state.isBusy,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f),
                                        ) { Text(stringResource(R.string.challenge_accept)) }
                                        OutlinedButton(
                                            onClick = { viewModel.declineInvite(inviteId) },
                                            enabled = !state.isBusy,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f),
                                        ) { Text(stringResource(R.string.challenge_decline)) }
                                    }
                                }
                            }
                        }
                    }

                    if (detail.myMembership == ChallengeMembership.NONE &&
                        detail.summary.visibility == ChallengeVisibility.PUBLIC
                    ) {
                        item {
                            if (detail.summary.isActive) {
                                DuolingoButton(
                                    text = stringResource(R.string.challenge_join_challenge),
                                    onClick = { viewModel.join() },
                                    leadingIcon = Icons.Default.PersonAdd,
                                    containerColor = HabitAccents.Blue,
                                    contentColor = HabitAccents.OnAccent,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                DetailMessageCard(
                                    text = stringResource(R.string.challenge_this_challenge_has_ended),
                                    isError = false,
                                    onDismiss = null,
                                )
                            }
                        }
                    }

                    if (detail.summary.isCreator && detail.summary.isActive) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.challenge_invite_a_friend),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(R.string.challenge_only_friends_can_be_invited_enter_their_user),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = inviteUsername,
                                            onValueChange = { inviteUsername = it },
                                            modifier = Modifier.weight(1f),
                                            label = { Text(stringResource(R.string.account_username)) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        Button(
                                            onClick = {
                                                viewModel.invite(inviteUsername)
                                                inviteUsername = ""
                                            },
                                            enabled = !state.isBusy && inviteUsername.isNotBlank(),
                                            shape = RoundedCornerShape(14.dp),
                                        ) { Text(stringResource(R.string.challenge_invite)) }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.challenge_members),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = detail.summary.memberCount.toString(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(detail.members, key = { "member-${it.userId}" }) { member ->
                        MemberCard(
                            member = member,
                            canNudge = detail.myMembership == ChallengeMembership.ACTIVE &&
                                detail.summary.isActive &&
                                member.userId != state.myUserId,
                            busy = state.isBusy && state.busyMemberId == member.userId,
                            onNudge = { viewModel.nudge(member.userId, member.username) },
                        )
                    }

                    if (detail.myMembership == ChallengeMembership.ACTIVE) {
                        item {
                            if (detail.summary.isCreator) {
                                OutlinedButton(
                                    onClick = { confirmDelete = true },
                                    enabled = !state.isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                    border = BorderStroke(1.dp, HabitAccents.Red.copy(alpha = 0.7f)),
                                ) { Text(stringResource(R.string.challenge_delete_challenge), color = HabitAccents.Red, fontWeight = FontWeight.Bold) }
                            } else {
                                OutlinedButton(
                                    onClick = { confirmLeave = true },
                                    enabled = !state.isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text(stringResource(R.string.challenge_leave_challenge), fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { if (!state.isBusy) confirmLeave = false },
            title = { Text(stringResource(R.string.challenge_leave_challenge_2), fontWeight = FontWeight.ExtraBold) },
            text = { Text(stringResource(R.string.challenge_your_check_ins_and_activity_in_this_challeng)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLeave = false
                        viewModel.leave()
                    },
                    enabled = !state.isBusy,
                ) { Text(stringResource(R.string.challenge_leave), color = HabitAccents.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }, enabled = !state.isBusy) { Text(stringResource(R.string.streaks_cancel)) }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!state.isBusy) confirmDelete = false },
            title = { Text(stringResource(R.string.challenge_delete_challenge_2), fontWeight = FontWeight.ExtraBold) },
            text = { Text(stringResource(R.string.challenge_this_removes_the_challenge_all_members_and_a)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        viewModel.delete()
                    },
                    enabled = !state.isBusy,
                ) { Text(stringResource(R.string.streaks_delete), color = HabitAccents.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }, enabled = !state.isBusy) { Text(stringResource(R.string.streaks_cancel)) }
            },
        )
    }
}

@Composable
private fun DetailMessageCard(text: String, isError: Boolean, onDismiss: (() -> Unit)?) {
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
            if (onDismiss != null) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.challenge_dismiss), fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun ChallengeSummaryCard(detail: ChallengeDetail) {
    val summary = detail.summary
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, HabitAccents.Gold.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = HabitAccents.Gold,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = summary.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (summary.isActive) {
                        stringResource(R.string.common_active)
                    } else {
                        stringResource(R.string.common_ended)
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (summary.isActive) HabitAccents.Green else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!summary.description.isNullOrBlank()) {
                Text(
                    text = summary.description,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(
                    R.string.challenge_meta_line,
                    summary.visibility.label,
                    summary.startDay,
                    summary.endDay,
                    summary.durationDays,
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryStat(stringResource(R.string.challenge_group_streak), "${summary.groupStreak}d", HabitAccents.Gold)
                SummaryStat(stringResource(R.string.challenge_best_group), "${detail.bestGroupStreak}d", HabitAccents.Blue)
                SummaryStat(stringResource(R.string.challenge_your_streak), "${summary.myPersonalStreak}d", HabitAccents.Green)
            }
            if (detail.myMembership == ChallengeMembership.ACTIVE) {
                Text(
                    text = stringResource(
                        R.string.challenge_checked_in_of_days,
                        summary.myCheckedDays.size,
                        summary.durationDays,
                    ),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, color: Color) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = color,
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CheckInCard(
    detail: ChallengeDetail,
    busy: Boolean,
    onCheckIn: (String) -> Unit,
) {
    val summary = detail.summary
    val today = detail.todayUtc
    val yesterday = detail.yesterdayUtc
    val canToday = summary.isActive && detail.canCheckInToday && today.isNotBlank()
    val canYesterday = summary.isActive && detail.canCheckInYesterday && yesterday.isNotBlank()
    val checkedToday = summary.myCheckedDays.contains(today)
    val checkedYesterday = summary.myCheckedDays.contains(yesterday)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, HabitAccents.Green.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.challenge_daily_check_in),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.challenge_check_in_for_today_or_yesterday_in_utc_you_c) +
                    stringResource(R.string.challenge_server_streaks_note),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (canToday) {
                DuolingoButton(
                    text = stringResource(R.string.challenge_check_in_today, today),
                    onClick = { onCheckIn(today) },
                    containerColor = HabitAccents.Green,
                    contentColor = HabitAccents.OnAccent,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                )
            } else if (checkedToday) {
                Text(
                    text = stringResource(R.string.challenge_checked_in_today, today),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = HabitAccents.Green,
                )
            }
            if (canYesterday) {
                OutlinedButton(
                    onClick = { onCheckIn(yesterday) },
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.challenge_check_in_yesterday, yesterday), fontWeight = FontWeight.Bold) }
            } else if (checkedYesterday) {
                Text(
                    text = stringResource(R.string.challenge_checked_in_yesterday, yesterday),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!summary.isActive) {
                Text(
                    text = stringResource(R.string.challenge_this_challenge_has_ended),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (!canToday && !canYesterday && !checkedToday && !checkedYesterday) {
                Text(
                    text = stringResource(R.string.challenge_no_check_in_is_open_right_now),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MemberCard(
    member: ChallengeMember,
    canNudge: Boolean,
    busy: Boolean,
    onNudge: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (member.isCreator) HabitAccents.Gold.copy(alpha = 0.25f) else HabitAccents.Blue.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = member.avatarInitials.ifBlank { "?" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (member.isCreator) HabitAccents.Gold else HabitAccents.Blue,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = member.displayName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (member.isCreator) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.challenge_creator),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = HabitAccents.Gold,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.common_handle, member.username),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        R.string.challenge_member_streak_line,
                        member.personalStreak,
                        member.bestPersonalStreak,
                        if (member.checkedToday) stringResource(R.string.challenge_checked_in_today_suffix) else "",
                    ),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (canNudge) {
                OutlinedButton(
                    onClick = onNudge,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) { Text(if (busy) "..." else stringResource(R.string.common_nudge), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
