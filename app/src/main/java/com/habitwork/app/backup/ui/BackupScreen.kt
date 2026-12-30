package com.habitwork.app.backup.ui

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.habitwork.app.R
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.domain.backup.BackupLocalState
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.domain.backup.SyncQueueStatus
import com.habitwork.app.ui.components.DuolingoButton
import com.habitwork.app.ui.components.SuccessFlashBadge
import com.habitwork.app.ui.components.isSuccessFeedbackMessage
import com.habitwork.app.ui.components.rememberAppHaptics
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.habitwork.app.ui.theme.HabitAccents
import com.habitwork.app.ui.theme.HabitTints


@Composable
fun BackupScreen(
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenUpload: (overwrite: Boolean) -> Unit,
    onOpenRestore: () -> Unit,
    viewModel: BackupViewModel = viewModel(factory = BackupViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberAppHaptics()
    val context = LocalContext.current
    var showConsent by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showOverwriteConfirm by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportFile(context.contentResolver, uri)
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.chooseImportFile(context.contentResolver, uri)
    }
    val onExportFile = {
        exportLauncher.launch("habitwork-backup-${LocalDate.now()}.json")
    }
    val onImportFile = {
        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }
    val fileActionsEnabled = !state.busy && !state.exportBusy && !state.importing

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }
    LaunchedEffect(state.message) {
        if (isSuccessFeedbackMessage(state.message)) haptics.confirm()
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
                        text = stringResource(R.string.account_cloud_backup),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.backup_opt_in_backup_of_this_phone_s_data_to_your_a),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.signedIn) {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.backup_refresh_backup_status),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            when {
                state.isLoading && !state.signedIn -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) }

                !state.signedIn -> SignedOutBackupContent(
                    message = state.message,
                    error = state.error,
                    onOpenAccount = onOpenAccount,
                    onExportFile = onExportFile,
                    onImportFile = onImportFile,
                    fileActionsEnabled = fileActionsEnabled,
                    onClearError = viewModel::clearError,
                    onClearMessage = viewModel::clearMessage,
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.offline) {
                        item {
                            BackupBanner(
                                text = stringResource(R.string.backup_no_internet_you_can_keep_using_the_app_back),
                                color = HabitAccents.Purple,
                            )
                        }
                    }
                    state.error?.let { error ->
                        item { BackupBanner(error, HabitAccents.Red, viewModel::clearError) }
                    }
                    state.message?.let { message ->
                        item { BackupBanner(message, HabitAccents.Blue, viewModel::clearMessage) }
                    }

                    item { AccountRow(state) }

                    val local = state.local
                    val cloud = state.cloud
                    if (local != null) {
                        item {
                            BackupSwitchCard(
                                local = local,
                                offline = state.offline,
                                busy = state.busy,
                                onToggle = { enabled ->
                                    if (enabled) showConsent = true else viewModel.disableBackup()
                                },
                            )
                        }
                        item {
                            StatusCard(
                                local = local,
                                cloud = cloud,
                                offline = state.offline,
                                sessionMessage = state.message,
                                pendingChanges = state.pendingChanges,
                                queueStatus = state.queueStatus,
                                queueRetryAtMillis = state.queueRetryAtMillis,
                                queueAttempts = state.queueAttempts,
                            )
                        }

                        if (local.enabled) {
                            if (local.conflict) {
                                item {
                                    ConflictCard(
                                        cloud = cloud,
                                        onRestore = onOpenRestore,
                                        onOverwrite = { showOverwriteConfirm = true },
                                    )
                                }
                            } else {
                                item {
                                    DuolingoButton(
                                        text = stringResource(R.string.backup_back_up_now),
                                        onClick = { onOpenUpload(false) },
                                        enabled = !state.offline && !state.busy,
                                        leadingIcon = Icons.Default.Cloud,
                                        containerColor = HabitAccents.Blue,
                                        contentColor = HabitAccents.OnAccent,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }

                        item {
                            OutlinedButton(
                                onClick = onOpenRestore,
                                enabled = cloud != null && !state.offline && !state.busy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (cloud == null) {
                                        stringResource(R.string.backup_restore_no_copy_button)
                                    } else {
                                        stringResource(R.string.backup_restore_button)
                                    },
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        if (cloud != null) {
                            item { CloudCopyCard(cloud) }
                            if (local.enabled) {
                                item {
                                    TextButton(
                                        onClick = { showDeleteDialog = true },
                                        enabled = !state.busy,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteForever,
                                            contentDescription = null,
                                            tint = HabitAccents.Red,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.backup_delete_cloud_copy), color = HabitAccents.Red, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        item {
                            BackupFileCard(
                                onExport = onExportFile,
                                onImport = onImportFile,
                                enabled = fileActionsEnabled,
                            )
                        }
                        item { WhatIsBackedUpCard() }
                        item {
                            TextButton(
                                onClick = onOpenAccount,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.backup_manage_account), fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
        SuccessFlashBadge(
            trigger = state.message?.takeIf { isSuccessFeedbackMessage(it) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp),
        )
    }

    if (showConsent) {
        AlertDialog(
            onDismissRequest = { showConsent = false },
            title = { Text(stringResource(R.string.backup_turn_on_cloud_backup), fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    stringResource(R.string.backup_habitwork_will_upload_this_phone_s_habits_ta) +
                        stringResource(R.string.backup_consent_tail)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConsent = false
                    showOverwriteConfirm = false
                    viewModel.enableBackup()
                    onOpenUpload(false)
                }) { Text(stringResource(R.string.backup_turn_on_and_back_up), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showConsent = false }) { Text(stringResource(R.string.streaks_cancel)) }
            },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.backup_delete_the_cloud_copy), fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(stringResource(R.string.backup_your_data_on_this_phone_stays_you_cannot_res))
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deleteCloudCopy()
                }) { Text(stringResource(R.string.backup_delete_cloud_copy), color = HabitAccents.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.streaks_cancel)) }
            },
        )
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
                    onOpenUpload(true)
                }) { Text(stringResource(R.string.backup_overwrite_cloud_copy_2), color = HabitAccents.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showOverwriteConfirm = false }) { Text(stringResource(R.string.streaks_cancel)) }
            },
        )
    }

    if (state.importConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::dismissImport,
            title = { Text(stringResource(R.string.backup_import_backup_file), fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    stringResource(R.string.backup_this_replaces_the_habits_tasks_journal_revie) +
                        stringResource(R.string.backup_import_warning_tail)
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmImport) {
                    Text(stringResource(R.string.backup_replace_and_restore), color = HabitAccents.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissImport) { Text(stringResource(R.string.streaks_cancel)) }
            },
        )
    }
}

@Composable
private fun SignedOutBackupContent(
    message: String?,
    error: String?,
    onOpenAccount: () -> Unit,
    onExportFile: () -> Unit,
    onImportFile: () -> Unit,
    fileActionsEnabled: Boolean,
    onClearError: () -> Unit,
    onClearMessage: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        message?.let { item { BackupBanner(it, HabitAccents.Blue, onClearMessage) } }
        error?.let { item { BackupBanner(it, HabitAccents.Red, onClearError) } }
        item {
            Text(
                text = stringResource(R.string.backup_cloud_backup_saves_your_habits_tasks_journal),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        item {
            DuolingoButton(
                text = stringResource(R.string.backup_sign_in_to_set_up_backup),
                onClick = onOpenAccount,
                leadingIcon = Icons.Default.Cloud,
                containerColor = HabitAccents.Blue,
                contentColor = HabitAccents.OnAccent,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            BackupFileCard(
                onExport = onExportFile,
                onImport = onImportFile,
                enabled = fileActionsEnabled,
            )
        }
        item { WhatIsBackedUpCard() }
        item {
            Text(
                text = stringResource(R.string.backup_your_data_stays_on_this_phone_unless_you_tur),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AccountRow(state: BackupUiState) {
    val initials = state.displayName.trim().split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.take(1).uppercase() }
        .ifEmpty { "?" }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(HabitAccents.Purple, HabitAccents.Pink))),
                contentAlignment = Alignment.Center,
            ) {
                Text(initials, fontWeight = FontWeight.ExtraBold, color = HabitAccents.OnAccent)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = state.displayName,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.common_handle, state.username),
                    fontSize = 12.sp,
                    color = HabitAccents.Blue,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun BackupSwitchCard(
    local: BackupLocalState,
    offline: Boolean,
    busy: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.account_cloud_backup),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (local.enabled) {
                        if (offline) stringResource(R.string.backup_status_on_waiting)
                        else stringResource(R.string.backup_status_on_active)
                    } else {
                        stringResource(R.string.backup_status_off)
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = local.enabled,
                enabled = !busy,
                onCheckedChange = onToggle,
            )
        }
    }
}

@Composable
private fun StatusCard(
    local: BackupLocalState,
    cloud: BackupMetadata?,
    offline: Boolean,
    sessionMessage: String?,
    pendingChanges: Int,
    queueStatus: SyncQueueStatus?,
    queueRetryAtMillis: Long?,
    queueAttempts: Int,
) {
    val pendingText = pluralStringResource(R.plurals.backup_changes, pendingChanges, pendingChanges)
    val status = when {
        local.conflict || queueStatus == SyncQueueStatus.CONFLICT ->
            stringResource(R.string.backup_status_conflict)
        sessionMessage?.contains("Session ended", ignoreCase = true) == true ||
            queueStatus == SyncQueueStatus.SESSION_EXPIRED ->
            stringResource(R.string.backup_status_session_expired)
        !local.enabled && cloud != null -> {
            val whenText = cloud.updatedAt.takeIf { it.length >= 10 }?.substring(0, 10) ?: cloud.updatedAt
            stringResource(R.string.backup_status_off_with_copy, whenText)
        }
        !local.enabled -> stringResource(R.string.backup_status_off)
        queueStatus == SyncQueueStatus.RETRY -> {
            val suffix = queueRetryAtMillis?.let {
                stringResource(R.string.backup_status_next_try_suffix, formatDateTime(it))
            } ?: ""
            stringResource(R.string.backup_status_retry, pendingText, queueAttempts, suffix)
        }
        offline -> stringResource(R.string.backup_status_offline, pendingText)
        queueStatus == SyncQueueStatus.PENDING && pendingChanges > 0 ->
            stringResource(R.string.backup_status_uploading, pendingText)
        pendingChanges > 0 -> stringResource(R.string.backup_status_pending_waiting, pendingText)
        local.lastBackupAtMillis == null -> stringResource(R.string.backup_status_never)
        local.dirty -> stringResource(R.string.backup_status_pending_changes)
        else -> stringResource(R.string.backup_status_last_backup, formatDateTime(local.lastBackupAtMillis!!)) +
            (cloud?.let { stringResource(R.string.backup_status_last_backup_size, formatBytes(it.sizeBytes)) } ?: "")
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Text(
            text = status,
            fontSize = 13.sp,
            color = if (local.conflict) HabitAccents.Red else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (local.conflict) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun ConflictCard(
    cloud: BackupMetadata?,
    onRestore: () -> Unit,
    onOverwrite: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.backup_the_cloud_copy_is_newer),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            cloud?.let {
                Text(
                    text = stringResource(
                        R.string.backup_from_device_on,
                        it.deviceLabel ?: stringResource(R.string.profile_another_device),
                        formatDateTimeIso(it.updatedAt),
                    ),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRestore,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.backup_restore_cloud_copy)) }
                OutlinedButton(
                    onClick = onOverwrite,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.backup_overwrite_cloud_copy_2), color = HabitAccents.Red) }
            }
        }
    }
}

@Composable
private fun CloudCopyCard(cloud: BackupMetadata) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, HabitAccents.Green.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.backup_cloud_copy),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    R.string.backup_revision_line,
                    cloud.revision,
                    formatBytes(cloud.sizeBytes),
                    formatDateTimeIso(cloud.updatedAt),
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.backup_device,
                    cloud.deviceLabel ?: stringResource(R.string.restore_unknown),
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BackupFileCard(
    onExport: () -> Unit,
    onImport: () -> Unit,
    enabled: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.backup_backup_file),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.backup_export_this_phone_s_progress_to_a_file_or_re) +
                    stringResource(R.string.backup_file_not_encrypted_note),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onExport,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.backup_export_file), fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = onImport,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.backup_import_file), fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun WhatIsBackedUpCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.backup_what_is_backed_up),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.backup_habits_and_routines_schedules_completions_re) +
                    stringResource(R.string.backup_what_included_tail),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.backup_stays_on_this_phone_local_allies_contacts_re) +
                    stringResource(R.string.backup_what_local_tail),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BackupBanner(text: String, color: Color, onDismiss: (() -> Unit)? = null) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.16f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (onDismiss != null) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.account_ok)) }
            }
        }
    }
}

internal fun formatBytes(size: Int): String = when {
    size >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", size / (1024.0 * 1024.0))
    size >= 1024 -> String.format(Locale.US, "%.1f KB", size / 1024.0)
    else -> "$size B"
}

internal fun formatDateTime(millis: Long): String {
    val formatter = DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm", Locale.getDefault())
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(formatter)
}

internal fun formatDateTimeIso(iso: String): String = try {
    val formatter = DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm", Locale.getDefault())
    Instant.parse(iso).atZone(ZoneId.systemDefault()).format(formatter)
} catch (_: Throwable) {
    iso
}
