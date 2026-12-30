package com.habitwork.app.profile.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.ui.components.DuolingoButton
import com.habitwork.app.ui.theme.HabitAccents
import com.habitwork.app.ui.theme.HabitTints
import com.habitwork.app.ui.theme.HabitGradients


@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onAddAlly: () -> Unit,
    onManageAllies: () -> Unit,
    onOpenAnalytics: () -> Unit = {},
    onOpenAccount: () -> Unit = {},
    onOpenFriends: () -> Unit = {},
    onOpenReview: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenRestore: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshCloudRestore()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        HabitTints.Plum,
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
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.streaks_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = stringResource(R.string.profile_your_profile),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            if (state.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(HabitAccents.Purple, HabitAccents.Pink))),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = stringResource(R.string.profile_avatar),
                                    tint = HabitAccents.OnAccent,
                                    modifier = Modifier.size(54.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.profile_habitwork_user),
                                fontSize = 25.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = stringResource(R.string.profile_your_progress_saved_on_this_phone),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.profile_about_you),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                InfoLine(
                                    icon = Icons.Default.DateRange,
                                    label = stringResource(R.string.profile_member_since),
                                    value = state.memberSinceLabel ?: stringResource(R.string.profile_just_getting_started),
                                    accent = HabitAccents.Gold,
                                )
                                InfoLine(
                                    icon = Icons.Default.CheckCircle,
                                    label = stringResource(R.string.home_habits),
                                    value = stringResource(
                        R.string.profile_habit_counts,
                        state.routineCount,
                        state.abstinenceCount,
                    ),
                                    accent = HabitAccents.Green,
                                )
                                InfoLine(
                                    icon = Icons.Default.LocalFireDepartment,
                                    label = stringResource(R.string.profile_best_current_streak),
                                    value = pluralStringResource(
                        R.plurals.profile_best_streak_days,
                        state.bestStreakDays.toInt(),
                        state.bestStreakDays,
                    ),
                                    accent = HabitAccents.Gold,
                                )
                                InfoLine(
                                    icon = Icons.Default.Lock,
                                    label = stringResource(R.string.account_privacy),
                                    value = stringResource(R.string.profile_local_data_note),
                                    accent = HabitAccents.Purple,
                                )
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(R.string.profile_your_snapshot),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ProfileStatTile(
                                    icon = Icons.Default.Checklist,
                                    label = stringResource(R.string.profile_tasks_done),
                                    value = state.tasksDone.toString(),
                                    colors = HabitGradients.BlueCyan,
                                    modifier = Modifier.weight(1f),
                                )
                                ProfileStatTile(
                                    icon = Icons.Default.PlayArrow,
                                    label = stringResource(R.string.profile_focus_sessions),
                                    value = state.focusSessionsCompleted.toString(),
                                    colors = listOf(HabitAccents.Purple, HabitAccents.Pink),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ProfileStatTile(
                                    icon = Icons.Default.Checklist,
                                    label = stringResource(R.string.profile_open_tasks),
                                    value = state.tasksPending.toString(),
                                    colors = HabitGradients.GoldYellow,
                                    modifier = Modifier.weight(1f),
                                )
                                ProfileStatTile(
                                    icon = Icons.Default.LocalFireDepartment,
                                    label = stringResource(R.string.profile_focus_minutes),
                                    value = state.focusMinutesTotal.toString(),
                                    colors = HabitGradients.GreenLime,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    if (state.cloudRestoreAvailable) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                border = BorderStroke(1.dp, HabitAccents.Blue.copy(alpha = 0.5f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.profile_cloud_backup_found),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.profile_cloud_restore_note,
                                            state.cloudRestoreLabel
                                                ?: stringResource(R.string.profile_another_device),
                                        ),
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    DuolingoButton(
                                        text = stringResource(R.string.profile_restore_your_progress),
                                        onClick = onOpenRestore,
                                        leadingIcon = Icons.Default.Cloud,
                                        containerColor = HabitAccents.Blue,
                                        contentColor = HabitAccents.OnAccent,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    item {
                        DuolingoButton(
                            text = stringResource(R.string.account_cloud_backup),
                            onClick = onOpenBackup,
                            leadingIcon = Icons.Default.Cloud,
                            containerColor = HabitAccents.Blue,
                            contentColor = HabitAccents.OnAccent,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    item {
                        DuolingoButton(
                            text = stringResource(R.string.profile_settings),
                            onClick = onOpenSettings,
                            leadingIcon = Icons.Default.Settings,
                            containerColor = HabitAccents.Purple,
                            contentColor = HabitAccents.OnAccent,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    item {
                        DuolingoButton(
                            text = stringResource(R.string.profile_open_day_review),
                            onClick = onOpenReview,
                            leadingIcon = Icons.Default.Checklist,
                            containerColor = HabitAccents.Pink,
                            contentColor = HabitAccents.OnAccent,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    item {
                        DuolingoButton(
                            text = stringResource(R.string.profile_open_insights_achievements),
                            onClick = onOpenAnalytics,
                            leadingIcon = Icons.Default.BarChart,
                            containerColor = HabitAccents.Purple,
                            contentColor = HabitAccents.OnAccent,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = null,
                                        tint = HabitAccents.Blue,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.profile_account_friends),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Text(
                                    text = state.accountUsername?.let {
                                        stringResource(R.string.profile_signed_in_note, it)
                                    } ?: stringResource(R.string.profile_signed_out_note),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    DuolingoButton(
                                        text = stringResource(R.string.account_account),
                                        onClick = onOpenAccount,
                                        leadingIcon = Icons.Default.Settings,
                                        containerColor = HabitAccents.Blue,
                                        contentColor = HabitAccents.OnAccent,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedButton(
                                        onClick = onOpenFriends,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.GroupAdd,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(text = stringResource(R.string.account_friends), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Group,
                                        contentDescription = null,
                                        tint = HabitAccents.Pink,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.contacts_allies),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = HabitAccents.Pink.copy(alpha = 0.18f),
                                    ) {
                                        Text(
                                            text = state.allies.size.toString(),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = HabitAccents.Pink,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = if (state.allies.isEmpty()) {
                                        stringResource(R.string.profile_no_allies_title)
                                    } else {
                                        stringResource(R.string.profile_no_allies_subtitle)
                                    },
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                state.allies.take(4).forEach { ally ->
                                    AllyRow(ally = ally)
                                }
                                if (state.allies.size > 4) {
                                    Text(
                                        text = stringResource(R.string.profile_more_allies, state.allies.size - 4),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HabitAccents.Pink,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    DuolingoButton(
                                        text = stringResource(R.string.contacts_add_ally),
                                        onClick = onAddAlly,
                                        leadingIcon = Icons.Default.PersonAdd,
                                        containerColor = HabitAccents.Pink,
                                        contentColor = HabitAccents.OnAccent,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (state.allies.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = onManageAllies,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text(text = stringResource(R.string.review_manage), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = stringResource(R.string.profile_habitwork_keeps_your_routines_tasks_and_focu),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoLine(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(accent.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ProfileStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    colors: List<Color>,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(colors))
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = HabitAccents.OnAccent.copy(alpha = 0.92f),
                modifier = Modifier.size(21.dp),
            )
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HabitAccents.OnAccent,
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = HabitAccents.OnAccent.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AllyRow(ally: AllySummaryUi) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(HabitAccents.Purple.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = ally.name.trim().take(1).uppercase().ifEmpty { "?" },
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HabitAccents.Purple,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ally.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = ally.phone,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = if (ally.sendDaily) {
                stringResource(R.string.profile_daily_check_in_on)
            } else {
                stringResource(R.string.profile_check_in_off)
            },
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (ally.sendDaily) HabitAccents.Green else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
