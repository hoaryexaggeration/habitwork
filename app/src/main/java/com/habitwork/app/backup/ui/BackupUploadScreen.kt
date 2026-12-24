package com.habitwork.app.backup.ui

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.ui.components.DuolingoButton

private val UploadBlue = Color(0xFF4D8BFF)
private val UploadGreen = Color(0xFF22C55E)
private val UploadRed = Color(0xFFEF4444)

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
    var showOverwriteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(overwrite) {
        if (state.attempts == 0 && state.phase == UploadPhase.PREPARING) {
            viewModel.start(forceOverwrite = overwrite)
        }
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
                    .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, enabled = state.phase != UploadPhase.UPLOADING) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "Back up to cloud",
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
                            "Counting local data..."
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
                            text = "This uploads all data shown above. It replaces the previous cloud copy.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = UploadBlue,
                        )
                        Text(
                            text = "Uploading your backup... You can leave this screen. The upload continues in the background.",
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
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = UploadGreen,
                                modifier = Modifier.size(56.dp),
                            )
                            Text(
                                text = "Backup complete.",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (metadata != null) {
                                Text(
                                    text = "${formatBytes(metadata.sizeBytes)} · ${formatDateTimeIso(metadata.updatedAt)} · revision ${metadata.revision}",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            DuolingoButton(
                                text = "Done",
                                onClick = onDone,
                                containerColor = UploadBlue,
                                contentColor = Color.White,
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
                                    text = state.errorMessage ?: "The upload failed. The cloud copy did not change.",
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
                                            ) { Text("Restore cloud copy") }
                                            OutlinedButton(
                                                onClick = { showOverwriteConfirm = true },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f),
                                            ) { Text("Overwrite cloud copy", color = UploadRed) }
                                        }
                                    }
                                    BackupErrorKind.SESSION_EXPIRED -> {
                                        Button(
                                            onClick = onOpenAccount,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("Sign in") }
                                    }
                                    BackupErrorKind.TOO_LARGE, BackupErrorKind.INVALID -> {
                                        OutlinedButton(
                                            onClick = onBack,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("Close") }
                                    }
                                    else -> {
                                        Button(
                                            onClick = viewModel::retry,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("Try again") }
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
            title = { Text("Overwrite cloud copy?", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text("Replace the cloud copy with this phone's data? You will lose the newer cloud copy.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showOverwriteConfirm = false
                    viewModel.overwriteCloud()
                }) { Text("Overwrite cloud copy", color = UploadRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showOverwriteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

internal fun formatRestoreCounts(counts: Map<String, Int>): String {
    val habits = counts["habits"] ?: 0
    val tasks = counts["tasks"] ?: 0
    val journal = counts["journal_entries"] ?: 0
    val reviews = counts["day_reviews"] ?: 0
    val focus = counts["focus_sessions"] ?: 0
    val calendar = counts["calendar_events"] ?: 0
    return "$habits habits · $tasks tasks · $journal journal entries · $reviews review days · " +
        "$focus focus sessions · $calendar calendar events"
}
