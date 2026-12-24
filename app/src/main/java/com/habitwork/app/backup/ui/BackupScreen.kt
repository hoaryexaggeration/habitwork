package com.habitwork.app.backup.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.domain.backup.BackupLocalState
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.ui.components.DuolingoButton
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BackupBlue = Color(0xFF4D8BFF)
private val BackupPurple = Color(0xFFA77BFF)
private val BackupPink = Color(0xFFFF5C8A)
private val BackupRed = Color(0xFFEF4444)
private val BackupGreen = Color(0xFF22C55E)

@Composable
fun BackupScreen(
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenUpload: (overwrite: Boolean) -> Unit,
    onOpenRestore: () -> Unit,
    viewModel: BackupViewModel = viewModel(factory = BackupViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showConsent by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showOverwriteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refresh()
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
                        text = "Cloud backup",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Opt-in backup of this phone's data to your account.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.signedIn) {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh backup status",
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
                    onOpenAccount = onOpenAccount,
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.offline) {
                        item {
                            BackupBanner(
                                text = "No internet. You can keep using the app. Back up and restore need a connection.",
                                color = BackupPurple,
                            )
                        }
                    }
                    state.error?.let { error ->
                        item { BackupBanner(error, BackupRed, viewModel::clearError) }
                    }
                    state.message?.let { message ->
                        item { BackupBanner(message, BackupBlue, viewModel::clearMessage) }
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
                        item { StatusCard(local, cloud, state.offline, state.message) }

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
                                        text = "Back up now",
                                        onClick = { onOpenUpload(false) },
                                        enabled = !state.offline && !state.busy,
                                        leadingIcon = Icons.Default.Cloud,
                                        containerColor = BackupBlue,
                                        contentColor = Color.White,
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
                                    text = if (cloud == null) "Restore from backup (No backup found)" else "Restore from backup",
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
                                            tint = BackupRed,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Delete cloud copy", color = BackupRed, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        item { WhatIsBackedUpCard() }
                        item {
                            TextButton(
                                onClick = onOpenAccount,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Manage account", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }

    if (showConsent) {
        AlertDialog(
            onDismissRequest = { showConsent = false },
            title = { Text("Turn on cloud backup?", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    "HabitWork will upload this phone's habits, tasks, journal, reviews, calendar and focus history " +
                        "to your account on the server. It will not upload your local Allies contacts. " +
                        "Only your account can restore this data. You can turn backup off and delete the cloud copy at any time."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConsent = false
                    showOverwriteConfirm = false
                    viewModel.enableBackup()
                    onOpenUpload(false)
                }) { Text("Turn on and back up", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showConsent = false }) { Text("Cancel") }
            },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete the cloud copy?", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text("Your data on this phone stays. You cannot restore this copy after it is deleted.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deleteCloudCopy()
                }) { Text("Delete cloud copy", color = BackupRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showOverwriteConfirm) {
        AlertDialog(
            onDismissRequest = { showOverwriteConfirm = false },
            title = { Text("Overwrite cloud copy?", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text("Replace the cloud copy with this phone's data? You will lose the newer cloud copy.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showOverwriteConfirm = false
                    onOpenUpload(true)
                }) { Text("Overwrite cloud copy", color = BackupRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showOverwriteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SignedOutBackupContent(message: String?, onOpenAccount: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        message?.let { item { BackupBanner(it, BackupBlue) } }
        item {
            Text(
                text = "Cloud backup saves your habits, tasks, journal and history to your account. It is off until you turn it on.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        item {
            DuolingoButton(
                text = "Sign in to set up backup",
                onClick = onOpenAccount,
                leadingIcon = Icons.Default.Cloud,
                containerColor = BackupBlue,
                contentColor = Color.White,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item { WhatIsBackedUpCard() }
        item {
            Text(
                text = "Your data stays on this phone unless you turn on cloud backup.",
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
                    .background(Brush.linearGradient(listOf(BackupPurple, BackupPink))),
                contentAlignment = Alignment.Center,
            ) {
                Text(initials, fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = state.displayName,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "@${state.username}",
                    fontSize = 12.sp,
                    color = BackupBlue,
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
                    text = "Cloud backup",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (local.enabled) {
                        if (offline) "On. Waiting for the internet." else "On. Automatic upload is active."
                    } else {
                        "Off. Your data stays on this phone."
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
) {
    val status = when {
        local.conflict -> "Paused — the cloud copy is newer. Restore it or overwrite it."
        sessionMessage?.contains("Session ended", ignoreCase = true) == true -> "Paused — sign in again"
        !local.enabled && cloud != null -> {
            val whenText = cloud.updatedAt.takeIf { it.length >= 10 }?.substring(0, 10) ?: cloud.updatedAt
            "Backup is off. Your last cloud copy from $whenText is still on the server. Delete it any time."
        }
        !local.enabled -> "Off. Your data stays on this phone."
        offline -> "Offline — changes will upload when the internet returns"
        local.lastBackupAtMillis == null -> "Never backed up"
        local.dirty -> "Pending changes — waiting to upload"
        else -> "Last backup: ${formatDateTime(local.lastBackupAtMillis!!)}" +
            (cloud?.let { " · ${formatBytes(it.sizeBytes)}" } ?: "")
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Text(
            text = status,
            fontSize = 13.sp,
            color = if (local.conflict) BackupRed else MaterialTheme.colorScheme.onSurfaceVariant,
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
                text = "The cloud copy is newer.",
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            cloud?.let {
                Text(
                    text = "It was backed up from ${it.deviceLabel ?: "another device"} on ${formatDateTimeIso(it.updatedAt)}.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRestore,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) { Text("Restore cloud copy") }
                OutlinedButton(
                    onClick = onOverwrite,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) { Text("Overwrite cloud copy", color = BackupRed) }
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
        border = BorderStroke(1.dp, BackupGreen.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Cloud copy",
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Revision ${cloud.revision} · ${formatBytes(cloud.sizeBytes)} · ${formatDateTimeIso(cloud.updatedAt)}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Device: ${cloud.deviceLabel ?: "Unknown"}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
                text = "What is backed up",
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Habits and routines, schedules, completions, relapses, streak freezes and snapshots, " +
                    "habit reminders, tasks, lists, subtasks, task history, day reviews, review items, " +
                    "review templates, calendar events, finished or cancelled focus sessions, and journal entries.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Stays on this phone: local Allies contacts, reminder snooze state, active focus timers, " +
                    "account tokens and app settings.",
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
                TextButton(onClick = onDismiss) { Text("OK") }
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
