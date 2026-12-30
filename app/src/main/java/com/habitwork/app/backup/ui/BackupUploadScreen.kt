package com.habitwork.app.backup.ui

import androidx.compose.ui.res.pluralStringResource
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
fun BackupUploadScreen(
    overwrite: Boolean,
    onBack: () -> Unit,
    onOpenRestore: () -> Unit,
    onOpenAccount: () -> Unit,
    onDone: () -> Unit,
    viewModel: BackupUploadViewModel = viewModel(key = "backup-upload-$overwrite", factory = BackupUploadViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberAppHaptics()
    var showOverwriteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(overwrite) {
        if (state.attempts == 0 && state.phase == UploadPhase.PREPARING) {
            viewModel.start(forceOverwrite = overwrite)
        }
    }
    LaunchedEffect(state.phase) {
        if (state.phase == UploadPhase.DONE) haptics.confirm()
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
                IconButton(onClick = onBack, enabled = state.phase != UploadPhase.UPLOADING) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.streaks_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = stringResource(R.string.backup_upload_back_up_to_cloud),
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
                when (state.phase) {
                    UploadPhase.PREPARING, UploadPhase.UPLOADING -> {
                        val summary = if (state.counts.isEmpty()) {
                            stringResource(R.string.backup_upload_counting_data)
                        } else {
                            formatRestoreCounts(state.counts)
                        }
                        Text(
                            text = summary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.backup_upload_this_uploads_all_data_shown_above_it_replace),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = HabitAccents.Blue,
                        )
                        Text(
                            text = stringResource(R.string.backup_upload_uploading_your_backup_you_can_leave_this_scr),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    UploadPhase.DONE -> {
                        val metadata = state.metadata
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BounceOnTrigger(trigger = if (state.phase == UploadPhase.DONE) 1 else 0) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = HabitAccents.Green,
                                    modifier = Modifier.size(56.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.backup_upload_backup_complete),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (metadata != null) {
                                Text(
                                    text = stringResource(
                            R.string.backup_upload_meta_line,
                            formatBytes(metadata.sizeBytes),
                            formatDateTimeIso(metadata.updatedAt),
                            metadata.revision,
                        ),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            DuolingoButton(
                                text = stringResource(R.string.streaks_done),
                                onClick = onDone,
                                containerColor = HabitAccents.Blue,
                                contentColor = HabitAccents.OnAccent,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    UploadPhase.ERROR -> {
                        val kind = state.errorKind
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = state.errorMessage
                            ?: stringResource(R.string.backup_upload_failed_fallback),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                when (kind) {
                                    BackupErrorKind.CONFLICT -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = onOpenRestore,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f),
                                            ) { Text(stringResource(R.string.backup_restore_cloud_copy)) }
                                            OutlinedButton(
                                                onClick = { showOverwriteConfirm = true },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f),
                                            ) { Text(stringResource(R.string.backup_overwrite_cloud_copy_2), color = HabitAccents.Red) }
                                        }
                                    }
                                    BackupErrorKind.SESSION_EXPIRED -> {
                                        Button(
                                            onClick = onOpenAccount,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text(stringResource(R.string.account_sign_in)) }
                                    }
                                    BackupErrorKind.TOO_LARGE, BackupErrorKind.INVALID -> {
                                        OutlinedButton(
                                            onClick = onBack,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text(stringResource(R.string.streaks_close)) }
                                    }
                                    else -> {
                                        Button(
                                            onClick = viewModel::retry,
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

    if (showOverwriteConfirm) {
        AlertDialog(
            onDismissRequest = { showOverwriteConfirm = false },
            title = { Text(stringResource(R.string.backup_overwrite_cloud_copy), fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(stringResource(R.string.backup_replace_the_cloud_copy_with_this_phone_s_dat))
            },
            confirmButton = {
                TextButton(onClick = {
                    showOverwriteConfirm = false
                    viewModel.overwriteCloud()
                }) { Text(stringResource(R.string.backup_overwrite_cloud_copy_2), color = HabitAccents.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showOverwriteConfirm = false }) { Text(stringResource(R.string.streaks_cancel)) }
            },
        )
    }
}

@Composable
internal fun formatRestoreCounts(counts: Map<String, Int>): String {
    val habits = counts["habits"] ?: 0
    val tasks = counts["tasks"] ?: 0
    val journal = counts["journal_entries"] ?: 0
    val reviews = counts["day_reviews"] ?: 0
    val focus = counts["focus_sessions"] ?: 0
    val calendar = counts["calendar_events"] ?: 0
    return stringResource(
        R.string.backup_counts_summary,
        pluralStringResource(R.plurals.backup_count_habits, habits, habits),
        pluralStringResource(R.plurals.backup_count_tasks, tasks, tasks),
        pluralStringResource(R.plurals.backup_count_journal, journal, journal),
        pluralStringResource(R.plurals.backup_count_reviews, reviews, reviews),
        pluralStringResource(R.plurals.backup_count_focus, focus, focus),
        pluralStringResource(R.plurals.backup_count_calendar, calendar, calendar),
    )
}
