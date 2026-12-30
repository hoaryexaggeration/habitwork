package com.habitwork.app.friends.ui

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.habitwork.app.domain.social.BlockedUser
import com.habitwork.app.domain.social.FriendRequestItem
import com.habitwork.app.domain.social.FriendSummary
import com.habitwork.app.domain.social.PublicUser
import com.habitwork.app.domain.social.ReportReason
import com.habitwork.app.domain.social.UserRelation
import com.habitwork.app.ui.components.DuolingoButton
import com.habitwork.app.ui.theme.HabitAccents
import com.habitwork.app.ui.theme.HabitTints


@Composable
fun FriendsScreen(
    onBack: () -> Unit,
    onOpenAccount: () -> Unit = {},
    viewModel: FriendsViewModel = viewModel(factory = FriendsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var reportTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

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
                    .padding(start = 8.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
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
                        text = stringResource(R.string.account_friends),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.friends_in_app_accounts_separate_from_local_allies),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.signedIn) {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.friends_refresh),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            if (state.isLoading && !state.loadedOnce) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (!state.signedIn) {
                SignedOutFriendsNote(
                    message = state.message,
                    onOpenAccount = onOpenAccount,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    state.message?.let { message ->
                        item { FriendsBanner(message, HabitAccents.Blue, viewModel::clearMessage) }
                    }
                    state.error?.let { error ->
                        item { FriendsBanner(error, HabitAccents.Red, viewModel::clearMessage) }
                    }
                    if (state.isLoading) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = HabitAccents.Blue,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.friends_loading_friends),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    item {
                        SearchCard(
                            query = state.searchQuery,
                            results = state.searchResults,
                            hasSearched = state.hasSearched,
                            isBusy = state.isBusy,
                            onQueryChange = viewModel::onSearchQueryChange,
                            onSearch = viewModel::search,
                            onSendRequest = viewModel::sendRequest,
                            onReport = { user -> reportTarget = user.id to user.username },
                        )
                    }

                    if (state.incoming.isNotEmpty()) {
                        item { SectionTitle(stringResource(R.string.friends_section_incoming), state.incoming.size) }
                        items(state.incoming.size) { index ->
                            val request = state.incoming[index]
                            IncomingRequestCard(
                                request = request,
                                isBusy = state.isBusy,
                                onAccept = { viewModel.acceptRequest(request.id) },
                                onReject = { viewModel.rejectRequest(request.id) },
                            )
                        }
                    }

                    if (state.outgoing.isNotEmpty()) {
                        item { SectionTitle(stringResource(R.string.friends_section_sent), state.outgoing.size) }
                        items(state.outgoing.size) { index ->
                            val request = state.outgoing[index]
                            OutgoingRequestCard(
                                request = request,
                                isBusy = state.isBusy,
                                onCancel = { viewModel.cancelRequest(request.id) },
                            )
                        }
                    }

                    item { SectionTitle(stringResource(R.string.friends_section_friends), state.friends.size) }
                    if (state.friends.isEmpty()) {
                        item {
                            EmptyNote(stringResource(R.string.friends_empty_note))
                        }
                    } else {
                        items(state.friends.size) { index ->
                            val friend = state.friends[index]
                            FriendCard(
                                friend = friend,
                                isBusy = state.isBusy,
                                onRemove = { viewModel.removeFriend(friend.id, friend.username) },
                                onBlock = { viewModel.blockUser(friend.id, friend.username) },
                                onReport = { reportTarget = friend.id to friend.username },
                            )
                        }
                    }

                    if (state.blocks.isNotEmpty()) {
                        item { SectionTitle(stringResource(R.string.friends_section_blocked), state.blocks.size) }
                        items(state.blocks.size) { index ->
                            val blocked = state.blocks[index]
                            BlockedCard(
                                blocked = blocked,
                                isBusy = state.isBusy,
                                onUnblock = { viewModel.unblockUser(blocked.id, blocked.username) },
                            )
                        }
                    }
                }
            }
        }
    }

    reportTarget?.let { (userId, username) ->
        ReportDialog(
            username = username,
            onDismiss = { reportTarget = null },
            onSend = { reason, note ->
                viewModel.reportUser(userId, username, reason, note)
                reportTarget = null
            },
        )
    }
}

@Composable
private fun SignedOutFriendsNote(message: String?, onOpenAccount: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(HabitAccents.Purple, HabitAccents.Pink))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Group,
                    contentDescription = null,
                    tint = HabitAccents.OnAccent,
                    modifier = Modifier.size(40.dp),
                )
            }
            Text(
                text = stringResource(R.string.friends_friends_need_an_account),
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = message ?: stringResource(R.string.friends_signed_out_note),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DuolingoButton(
                text = stringResource(R.string.friends_open_account),
                onClick = onOpenAccount,
                containerColor = HabitAccents.Blue,
                contentColor = HabitAccents.OnAccent,
            )
        }
    }
}

@Composable
private fun FriendsBanner(text: String, color: Color, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.16f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.account_ok)) }
        }
    }
}

@Composable
private fun SectionTitle(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        Surface(shape = CircleShape, color = HabitAccents.Blue.copy(alpha = 0.18f)) {
            Text(
                text = count.toString(),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HabitAccents.Blue,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun EmptyNote(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
private fun SearchCard(
    query: String,
    results: List<PublicUser>,
    hasSearched: Boolean,
    isBusy: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSendRequest: (String) -> Unit,
    onReport: (PublicUser) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.PersonSearch,
                    contentDescription = null,
                    tint = HabitAccents.Blue,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.friends_find_people),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text(stringResource(R.string.friends_search_by_username)) },
                singleLine = true,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            DuolingoButton(
                text = stringResource(R.string.friends_search),
                onClick = onSearch,
                enabled = !isBusy,
                containerColor = HabitAccents.Blue,
                contentColor = HabitAccents.OnAccent,
                horizontalPadding = 14.dp,
                verticalPadding = 10.dp,
                modifier = Modifier.fillMaxWidth(),
            )
            if (hasSearched && results.isEmpty()) {
                Text(
                    text = stringResource(R.string.friends_no_users_found_usernames_are_3_to_20_charact),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            results.forEach { user ->
                SearchResultRow(
                    user = user,
                    isBusy = isBusy,
                    onSendRequest = { onSendRequest(user.username) },
                    onReport = { onReport(user) },
                )
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    user: PublicUser,
    isBusy: Boolean,
    onSendRequest: () -> Unit,
    onReport: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        InitialAvatar(
            initials = user.avatarInitials,
            name = user.displayName,
            color = HabitAccents.Purple,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = user.displayName,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.common_handle, user.username),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            user.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                Text(
                    text = bio,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        when (user.relation) {
            UserRelation.NONE -> {
                TextButton(onClick = onSendRequest, enabled = !isBusy) {
                    Text(stringResource(R.string.friends_add_friend), fontWeight = FontWeight.Bold)
                }
            }
            UserRelation.REQUEST_SENT -> LabelPill(stringResource(R.string.friends_request_sent), HabitAccents.Blue)
            UserRelation.REQUEST_RECEIVED -> LabelPill(stringResource(R.string.friends_wants_to_add), HabitAccents.Pink)
            UserRelation.FRIEND -> LabelPill(stringResource(R.string.friends_section_friends), HabitAccents.Green)
            UserRelation.BLOCKED_BY_ME -> LabelPill(stringResource(R.string.friends_section_blocked), HabitAccents.Red)
        }
        IconButton(onClick = onReport, enabled = !isBusy) {
            Icon(
                imageVector = Icons.Default.Flag,
                contentDescription = stringResource(R.string.friends_report_user, user.username),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun IncomingRequestCard(
    request: FriendRequestItem,
    isBusy: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    PersonCard(
        initials = request.user.avatarInitials,
        name = request.user.displayName,
        username = request.user.username,
        accent = HabitAccents.Pink,
    ) {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onAccept, enabled = !isBusy) {
                Text(stringResource(R.string.challenge_accept), fontWeight = FontWeight.Bold, color = HabitAccents.Green)
            }
            TextButton(onClick = onReject, enabled = !isBusy) {
                Text(stringResource(R.string.challenge_decline), fontWeight = FontWeight.Bold, color = HabitAccents.Red)
            }
        }
    }
}

@Composable
private fun OutgoingRequestCard(
    request: FriendRequestItem,
    isBusy: Boolean,
    onCancel: () -> Unit,
) {
    PersonCard(
        initials = request.user.avatarInitials,
        name = request.user.displayName,
        username = request.user.username,
        accent = HabitAccents.Blue,
        trailingLabel = stringResource(R.string.friends_request_sent),
    ) {
        TextButton(onClick = onCancel, enabled = !isBusy) {
            Text(stringResource(R.string.streaks_cancel), fontWeight = FontWeight.Bold, color = HabitAccents.Red)
        }
    }
}

@Composable
private fun FriendCard(
    friend: FriendSummary,
    isBusy: Boolean,
    onRemove: () -> Unit,
    onBlock: () -> Unit,
    onReport: () -> Unit,
) {
    PersonCard(
        initials = friend.avatarInitials,
        name = friend.displayName,
        username = friend.username,
        accent = HabitAccents.Green,
    ) {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            TextButton(onClick = onRemove, enabled = !isBusy) {
                Text(stringResource(R.string.friends_remove), fontWeight = FontWeight.Bold, color = HabitAccents.Red)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onBlock, enabled = !isBusy) {
                    Text(stringResource(R.string.friends_block), fontSize = 12.sp, color = HabitAccents.Red)
                }
                TextButton(onClick = onReport, enabled = !isBusy) {
                    Text(stringResource(R.string.friends_report), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun BlockedCard(
    blocked: BlockedUser,
    isBusy: Boolean,
    onUnblock: () -> Unit,
) {
    PersonCard(
        initials = blocked.displayName.take(1).uppercase(),
        name = blocked.displayName,
        username = blocked.username,
        accent = HabitAccents.Red,
    ) {
        OutlinedButton(onClick = onUnblock, enabled = !isBusy, shape = RoundedCornerShape(12.dp)) {
            Text(stringResource(R.string.friends_unblock), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PersonCard(
    initials: String,
    name: String,
    username: String,
    accent: Color,
    trailingLabel: String? = null,
    actions: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InitialAvatar(initials = initials, name = name, color = accent)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.common_handle, username),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                trailingLabel?.let { label -> LabelPill(label, HabitAccents.Blue) }
            }
            actions()
        }
    }
}

@Composable
private fun InitialAvatar(initials: String, name: String, color: Color) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials.ifEmpty { name.trim().take(1).uppercase().ifEmpty { "?" } },
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = color,
        )
    }
}

@Composable
private fun LabelPill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.16f),
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun ReportDialog(
    username: String,
    onDismiss: () -> Unit,
    onSend: (ReportReason, String) -> Unit,
) {
    var reason by remember { mutableStateOf(ReportReason.HARASSMENT) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.friends_report_user, username), fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.friends_reports_are_private_the_other_user_is_not_to),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ReportReason.values().forEach { option ->
                    FilterChip(
                        selected = reason == option,
                        onClick = { reason = option },
                        label = { Text(option.label) },
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.friends_note_optional)) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSend(reason, note) }) {
                Text(stringResource(R.string.friends_send_report), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.streaks_cancel)) }
        },
    )
}
