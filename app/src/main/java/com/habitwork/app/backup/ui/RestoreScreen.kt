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
import androidx.compose.runtime.getValue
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

private val RestoreBlue = Color(0xFF4D8BFF)
private val RestoreGreen = Color(0xFF22C55E)
private val RestoreRed = Color(0xFFEF4444)

@Composable
fun RestoreScreen(
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    onTurnOnBackup: () -> Unit,
    onDone: () -> Unit,
    viewModel: RestoreViewModel = viewModel(factory = RestoreViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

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
                IconButton(onClick = onBack, enabled = state.step != RestoreStep.RESTORING) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "Restore backup",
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
                            CircularProgressIndicator(color = RestoreBlue)
                            Text("Checking the cloud backup...", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                    text = "Backup from ${formatDateTimeIso(metadata?.updatedAt.orEmpty())}",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Size: ${formatBytes(metadata?.sizeBytes ?: 0)}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Device: ${metadata?.deviceLabel ?: "Unknown"}",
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
                                text = "This replaces the habits, tasks, journal, reviews, calendar, focus history and " +
                                    "reminders on this phone with the cloud copy. Local Allies contacts stay. " +
                                    "This cannot be undone.",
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
                                label = { Text("Type RESTORE to replace this phone's data") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onBack,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Cancel", fontWeight = FontWeight.Bold) }
                            Button(
                                onClick = { viewModel.restore() },
                                enabled = viewModel.canConfirm(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Replace and restore", fontWeight = FontWeight.Bold) }
                        }
                    }

                    RestoreStep.RESTORING -> {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = RestoreRed)
                        Text(
                            text = "Downloading backup... Checking backup... Restoring data...",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Do not close this screen. Nothing changes on this phone unless the restore succeeds.",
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
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = RestoreGreen,
                                modifier = Modifier.size(56.dp),
                            )
                            Text(
                                text = "Restore complete.",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${formatRestoreCounts(state.counts)} restored.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Reminders are set again. Cloud backup is still off on this phone.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            DuolingoButton(
                                text = "Turn on cloud backup",
                                onClick = onTurnOnBackup,
                                containerColor = RestoreBlue,
                                contentColor = Color.White,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                onClick = onDone,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Done", fontWeight = FontWeight.Bold) }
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
                                    text = state.errorMessage ?: "Could not download the backup. Nothing changed on this phone.",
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
                                        ) { Text("Sign in") }
                                    }
                                    BackupErrorKind.NOT_FOUND, BackupErrorKind.TOO_LARGE -> {
                                        OutlinedButton(
                                            onClick = onBack,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("Back") }
                                    }
                                    BackupErrorKind.INVALID -> {
                                        OutlinedButton(
                                            onClick = onBack,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("Close") }
                                    }
                                    else -> {
                                        Button(
                                            onClick = viewModel::checkCloud,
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
}
