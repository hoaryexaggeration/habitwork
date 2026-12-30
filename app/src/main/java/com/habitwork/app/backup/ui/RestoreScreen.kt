package com.habitwork.app.backup.ui

import androidx.compose.ui.res.stringResource
import com.habitwork.app.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.ui.components.BounceOnTrigger
import com.habitwork.app.ui.components.DuolingoButton
import com.habitwork.app.ui.components.rememberAppHaptics
import com.habitwork.app.ui.theme.HabitAccents
import com.habitwork.app.ui.theme.HabitTints


@Composable
fun RestoreScreen(
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    onTurnOnBackup: () -> Unit,
    onDone: () -> Unit,
    viewModel: RestoreViewModel = viewModel(factory = RestoreViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberAppHaptics()
    LaunchedEffect(state.step) {
        if (state.step == RestoreStep.DONE) haptics.confirm()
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
                    .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, enabled = state.step != RestoreStep.RESTORING) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.streaks_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = stringResource(R.string.restore_restore_backup),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (state.step) {
                    RestoreStep.CHECKING -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(color = HabitAccents.Blue)
                            Text(stringResource(R.string.restore_checking_the_cloud_backup), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    RestoreStep.CONFIRM -> {
                        val metadata = state.metadata
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.restore_backup_from,
                                        formatDateTimeIso(metadata?.updatedAt.orEmpty()),
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.restore_size,
                                        formatBytes(metadata?.sizeBytes ?: 0),
                                    ),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.restore_device,
                                        metadata?.deviceLabel ?: stringResource(R.string.restore_unknown),
                                    ),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.backup_this_replaces_the_habits_tasks_journal_revie) +
                                    stringResource(R.string.restore_warning_tail),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                        if (state.requiresTyping) {
                            OutlinedTextField(
                                value = state.confirmText,
                                onValueChange = viewModel::onConfirmTextChange,
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.restore_type_restore_to_replace_this_phone_s_data)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onBack,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text(stringResource(R.string.streaks_cancel), fontWeight = FontWeight.Bold) }
                            Button(
                                onClick = { viewModel.restore() },
                                enabled = viewModel.canConfirm(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text(stringResource(R.string.backup_replace_and_restore), fontWeight = FontWeight.Bold) }
                        }
                    }

                    RestoreStep.RESTORING -> {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = HabitAccents.Red)
                        Text(
                            text = stringResource(R.string.restore_downloading_backup_checking_backup_restoring),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.restore_do_not_close_this_screen_nothing_changes_on),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    RestoreStep.DONE -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BounceOnTrigger(trigger = if (state.step == RestoreStep.DONE) 1 else 0) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = HabitAccents.Green,
                                    modifier = Modifier.size(56.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.restore_restore_complete),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(
                                    R.string.restore_counts_restored,
                                    formatRestoreCounts(state.counts),
                                ),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.restore_reminders_are_set_again_cloud_backup_is_stil),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            DuolingoButton(
                                text = stringResource(R.string.restore_turn_on_cloud_backup),
                                onClick = onTurnOnBackup,
                                containerColor = HabitAccents.Blue,
                                contentColor = HabitAccents.OnAccent,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                onClick = onDone,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.streaks_done), fontWeight = FontWeight.Bold) }
                        }
                    }

                    RestoreStep.ERROR -> {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = state.errorMessage
                                        ?: stringResource(R.string.restore_download_failed_fallback),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                when (state.errorKind) {
                                    BackupErrorKind.SESSION_EXPIRED -> {
                                        Button(
                                            onClick = onOpenAccount,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text(stringResource(R.string.account_sign_in)) }
                                    }
                                    BackupErrorKind.NOT_FOUND, BackupErrorKind.TOO_LARGE -> {
                                        OutlinedButton(
                                            onClick = onBack,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text(stringResource(R.string.streaks_back)) }
                                    }
                                    BackupErrorKind.INVALID -> {
                                        OutlinedButton(
                                            onClick = onBack,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text(stringResource(R.string.streaks_close)) }
                                    }
                                    else -> {
                                        Button(
                                            onClick = viewModel::checkCloud,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text(stringResource(R.string.backup_upload_try_again)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
