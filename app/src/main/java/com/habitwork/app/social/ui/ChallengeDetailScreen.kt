package com.habitwork.app.social.ui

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

private val DetailBlue = Color(0xFF4D8BFF)
private val DetailGreen = Color(0xFF22C55E)
private val DetailOrange = Color(0xFFFF9F1C)
private val DetailPink = Color(0xFFFF5C8A)
private val DetailRed = Color(0xFFEF4444)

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
                        Color(0xFF1B2238),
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
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Challenge",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "UTC days · check in for today or yesterday",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.signedIn) {
                    IconButton(onClick = { viewModel.load() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh challenge",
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
                        text = state.error ?: "Could not load this challenge.",
                        isError = true,
                        onDismiss = viewModel::clearError,
                    )
                    DuolingoButton(
                        text = "Try again",
                        onClick = { viewModel.load() },
                        leadingIcon = Icons.Default.Refresh,
                        containerColor = DetailBlue,
                        contentColor = Color.White,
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
                                border = BorderStroke(1.dp, DetailOrange.copy(alpha = 0.7f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "You were invited to this challenge.",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { viewModel.acceptInvite(inviteId) },
                                            enabled = !state.isBusy,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Accept") }
                                        OutlinedButton(
                                            onClick = { viewModel.declineInvite(inviteId) },
                                            enabled = !state.isBusy,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Decline") }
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
                                    text = "Join challenge",
                                    onClick = { viewModel.join() },
                                    leadingIcon = Icons.Default.PersonAdd,
                                    containerColor = DetailBlue,
                                    contentColor = Color.White,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                DetailMessageCard(
                                    text = "This challenge has ended.",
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
                                        text = "Invite a friend",
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Only friends can be invited. Enter their username.",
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
                                            label = { Text("Username") },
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
                                        ) { Text("Invite") }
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
                                text = "Members",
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
                                    border = BorderStroke(1.dp, DetailRed.copy(alpha = 0.7f)),
                                ) { Text("Delete challenge", color = DetailRed, fontWeight = FontWeight.Bold) }
                            } else {
                                OutlinedButton(
                                    onClick = { confirmLeave = true },
                                    enabled = !state.isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Leave challenge", fontWeight = FontWeight.Bold) }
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
            title = { Text("Leave challenge?", fontWeight = FontWeight.ExtraBold) },
            text = { Text("Your check-ins and activity in this challenge will be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLeave = false
                        viewModel.leave()
                    },
                    enabled = !state.isBusy,
                ) { Text("Leave", color = DetailRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }, enabled = !state.isBusy) { Text("Cancel") }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!state.isBusy) confirmDelete = false },
            title = { Text("Delete challenge?", fontWeight = FontWeight.ExtraBold) },
            text = { Text("This removes the challenge, all members and all check-ins.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        viewModel.delete()
                    },
                    enabled = !state.isBusy,
                ) { Text("Delete", color = DetailRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }, enabled = !state.isBusy) { Text("Cancel") }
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
                TextButton(onClick = onDismiss) { Text("Dismiss", fontWeight = FontWeight.Bold) }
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
        border = BorderStroke(1.dp, DetailOrange.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = DetailOrange,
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
                    text = if (summary.isActive) "Active" else "Ended",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (summary.isActive) DetailGreen else MaterialTheme.colorScheme.onSurfaceVariant,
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
                text = "${summary.visibility.label} · ${summary.startDay} to ${summary.endDay} " +
                    "(${summary.durationDays} days, UTC)",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryStat("Group streak", "${summary.groupStreak}d", DetailOrange)
                SummaryStat("Best group", "${detail.bestGroupStreak}d", DetailBlue)
                SummaryStat("Your streak", "${summary.myPersonalStreak}d", DetailGreen)
            }
            if (detail.myMembership == ChallengeMembership.ACTIVE) {
                Text(
                    text = "Checked in ${summary.myCheckedDays.size} of ${summary.durationDays} days.",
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
        border = BorderStroke(1.dp, DetailGreen.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Daily check-in",
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Check in for today or yesterday in UTC. You can check in once per day. " +
                    "The server calculates streaks.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (canToday) {
                DuolingoButton(
                    text = "Check in for today ($today)",
                    onClick = { onCheckIn(today) },
                    containerColor = DetailGreen,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                )
            } else if (checkedToday) {
                Text(
                    text = "Checked in for today ($today).",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = DetailGreen,
                )
            }
            if (canYesterday) {
                OutlinedButton(
                    onClick = { onCheckIn(yesterday) },
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Check in for yesterday ($yesterday)", fontWeight = FontWeight.Bold) }
            } else if (checkedYesterday) {
                Text(
                    text = "Checked in for yesterday ($yesterday).",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!summary.isActive) {
                Text(
                    text = "This challenge has ended.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (!canToday && !canYesterday && !checkedToday && !checkedYesterday) {
                Text(
                    text = "No check-in is open right now.",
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
                    .background(if (member.isCreator) DetailOrange.copy(alpha = 0.25f) else DetailBlue.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = member.avatarInitials.ifBlank { "?" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (member.isCreator) DetailOrange else DetailBlue,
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
                            text = "Creator",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = DetailOrange,
                        )
                    }
                }
                Text(
                    text = "@${member.username}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Personal streak ${member.personalStreak}d · Best ${member.bestPersonalStreak}d" +
                        if (member.checkedToday) " · Checked in today" else "",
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
                ) { Text(if (busy) "..." else "Nudge", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
