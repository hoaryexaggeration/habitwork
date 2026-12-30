package com.habitwork.app.account.ui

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.domain.social.SocialApiException
import com.habitwork.app.domain.social.UserProfile
import com.habitwork.app.ui.components.DuolingoButton
import com.habitwork.app.ui.theme.HabitAccents
import com.habitwork.app.ui.theme.HabitTints


@Composable
fun AccountScreen(
    onBack: () -> Unit,
    onOpenFriends: () -> Unit = {},
    fromBackup: Boolean = false,
    onOpenBackup: () -> Unit = {},
    viewModel: AccountViewModel = viewModel(factory = AccountViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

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
                    .padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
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
                        text = stringResource(R.string.account_account),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.account_optional_account_for_friends),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    state.message?.let { message ->
                        item {
                            BannerCard(
                                text = message,
                                color = HabitAccents.Blue,
                                onDismiss = viewModel::clearMessage,
                            )
                        }
                    }
                    state.error?.let { error ->
                        item {
                            BannerCard(
                                text = error,
                                color = HabitAccents.Red,
                                onDismiss = viewModel::clearMessage,
                            )
                        }
                    }

                    if (fromBackup && !state.signedIn) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = HabitAccents.Blue.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = stringResource(R.string.account_sign_in_to_turn_on_cloud_backup_only_this_ac),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    val profile = state.profile
                    if (state.signedIn && profile != null) {
                        item {
                            SignedInHeader(profile = profile)
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                DuolingoButton(
                                    text = stringResource(R.string.account_edit_profile),
                                    onClick = { showEditDialog = true },
                                    leadingIcon = Icons.Default.Edit,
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
                                        imageVector = Icons.Default.Group,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.account_friends), fontWeight = FontWeight.Bold)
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
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f),
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.PrivacyTip,
                                            contentDescription = null,
                                            tint = HabitAccents.Purple,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.account_privacy),
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    PrivacySwitchRow(
                                        title = stringResource(R.string.account_discoverable),
                                        subtitle = stringResource(R.string.account_other_people_can_find_you_by_username),
                                        checked = state.privacy.discoverable,
                                        enabled = !state.isBusy,
                                        onCheckedChange = { viewModel.updatePrivacy(discoverable = it, showBio = null, allowRequests = null) },
                                    )
                                    PrivacySwitchRow(
                                        title = stringResource(R.string.account_show_my_bio),
                                        subtitle = stringResource(R.string.account_bio_stays_hidden_when_this_is_off),
                                        checked = state.privacy.showBio,
                                        enabled = !state.isBusy,
                                        onCheckedChange = { viewModel.updatePrivacy(discoverable = null, showBio = it, allowRequests = null) },
                                    )
                                    PrivacySwitchRow(
                                        title = stringResource(R.string.account_allow_friend_requests),
                                        subtitle = stringResource(R.string.account_when_off_nobody_can_send_you_a_request),
                                        checked = state.privacy.allowRequests,
                                        enabled = !state.isBusy,
                                        onCheckedChange = { viewModel.updatePrivacy(discoverable = null, showBio = null, allowRequests = it) },
                                    )
                                    Text(
                                        text = stringResource(R.string.account_habitwork_does_not_upload_your_habits_tasks),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = onOpenBackup,
                                enabled = !state.isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cloud,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.account_cloud_backup), fontWeight = FontWeight.Bold)
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = { viewModel.signOut() },
                                enabled = !state.isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.account_sign_out), fontWeight = FontWeight.Bold)
                            }
                        }
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                border = BorderStroke(1.dp, HabitAccents.Red.copy(alpha = 0.45f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.account_delete_account),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = HabitAccents.Red,
                                    )
                                    Text(
                                        text = stringResource(R.string.account_your_sessions_end_pending_requests_friends_a),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(
                                        onClick = { showDeleteDialog = true },
                                        enabled = !state.isBusy,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteForever,
                                            contentDescription = null,
                                            tint = HabitAccents.Red,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.account_delete_account), fontWeight = FontWeight.Bold, color = HabitAccents.Red)
                                    }
                                }
                            }
                        }
                    } else if (state.resetStage == PasswordResetStage.NONE) {
                        item {
                            SignedOutForm(
                                isBusy = state.isBusy,
                                errorField = state.errorField,
                                baseUrl = state.baseUrl,
                                initialEmail = state.resetEmail,
                                onLogin = viewModel::login,
                                onRegister = viewModel::register,
                                onForgotPassword = viewModel::openPasswordReset,
                            )
                        }
                    } else {
                        item {
                            PasswordResetForm(
                                stage = state.resetStage,
                                email = state.resetEmail,
                                isBusy = state.isBusy,
                                errorField = state.errorField,
                                resendCooldownSeconds = state.resendCooldownSeconds,
                                onBack = viewModel::closePasswordReset,
                                onRequestCode = viewModel::requestResetCode,
                                onResend = viewModel::resendResetCode,
                                onSubmit = viewModel::submitPasswordReset,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog && state.profile != null) {
        EditProfileDialog(
            profile = state.profile!!,
            isBusy = state.isBusy,
            onDismiss = { showEditDialog = false },
            onSave = { displayName, bio, username, initials ->
                viewModel.saveProfile(displayName, bio, username, initials)
                showEditDialog = false
            },
        )
    }

    if (showDeleteDialog) {
        DeleteAccountDialog(
            isBusy = state.isBusy,
            onDismiss = { showDeleteDialog = false },
            onConfirm = { password, confirm ->
                viewModel.deleteAccount(password, confirm)
                showDeleteDialog = false
            },
        )
    }
}

@Composable
private fun BannerCard(text: String, color: Color, onDismiss: () -> Unit) {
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
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.account_ok)) }
        }
    }
}

@Composable
private fun SignedInHeader(profile: UserProfile) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(HabitAccents.Purple, HabitAccents.Pink))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = profile.avatarInitials.ifEmpty {
                        profile.displayName.trim().take(1).uppercase().ifEmpty { "?" }
                    },
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = HabitAccents.OnAccent,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = profile.displayName,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.common_handle, profile.username),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HabitAccents.Blue,
                )
                Text(
                    text = profile.email,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                profile.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                    Text(
                        text = bio,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivacySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun SignedOutForm(
    isBusy: Boolean,
    errorField: String?,
    baseUrl: String,
    initialEmail: String,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String, String) -> Unit,
    onForgotPassword: (String) -> Unit,
) {
    var createMode by remember { mutableStateOf(false) }
    var email by remember(initialEmail) { mutableStateOf(initialEmail) }
    var password by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }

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
                text = if (createMode) {
                    stringResource(R.string.account_create_an_account)
                } else {
                    stringResource(R.string.account_sign_in)
                },
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.account_an_account_is_optional_your_habits_tasks_jou),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModeChip(
                    label = stringResource(R.string.account_sign_in),
                    selected = !createMode,
                    onClick = { createMode = false },
                    modifier = Modifier.weight(1f),
                )
                ModeChip(
                    label = stringResource(R.string.account_create_account),
                    selected = createMode,
                    onClick = { createMode = true },
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(stringResource(R.string.account_email)) },
                singleLine = true,
                enabled = !isBusy,
                isError = errorField == "email",
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            if (createMode) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(stringResource(R.string.account_username_3_20_a_z_0_9)) },
                    singleLine = true,
                    enabled = !isBusy,
                    isError = errorField == "username",
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text(stringResource(R.string.account_display_name)) },
                    singleLine = true,
                    enabled = !isBusy,
                    isError = errorField == "displayName",
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = {
                    Text(
                        if (createMode) {
                            stringResource(R.string.account_password_min_length)
                        } else {
                            stringResource(R.string.account_password)
                        }
                    )
                },
                singleLine = true,
                enabled = !isBusy,
                isError = errorField == "password",
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            DuolingoButton(
                text = if (createMode) {
                    stringResource(R.string.account_create_account)
                } else {
                    stringResource(R.string.account_sign_in)
                },
                onClick = {
                    if (createMode) {
                        onRegister(email, password, username, displayName)
                    } else {
                        onLogin(email, password)
                    }
                },
                enabled = !isBusy,
                containerColor = HabitAccents.Blue,
                contentColor = HabitAccents.OnAccent,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!createMode) {
                TextButton(
                    onClick = { onForgotPassword(email) },
                    enabled = !isBusy,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = stringResource(R.string.account_forgot_password),
                        fontWeight = FontWeight.Bold,
                        color = HabitAccents.Blue,
                    )
                }
            }
            if (isBusy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = HabitAccents.Blue,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.account_please_wait),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = stringResource(R.string.account_server, baseUrl),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PasswordResetForm(
    stage: PasswordResetStage,
    email: String,
    isBusy: Boolean,
    errorField: String?,
    resendCooldownSeconds: Int,
    onBack: () -> Unit,
    onRequestCode: (String) -> Unit,
    onResend: () -> Unit,
    onSubmit: (String, String, String) -> Unit,
) {
    var emailInput by remember(email) { mutableStateOf(email) }
    var code by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }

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
                text = stringResource(R.string.account_reset_password),
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (stage == PasswordResetStage.ENTER_EMAIL) {
                    stringResource(R.string.account_reset_enter_email_hint)
                } else {
                    stringResource(R.string.account_reset_enter_code_hint)
                },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (stage == PasswordResetStage.ENTER_EMAIL) {
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text(stringResource(R.string.account_email)) },
                    singleLine = true,
                    enabled = !isBusy,
                    isError = errorField == "email",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                DuolingoButton(
                    text = stringResource(R.string.account_send_code),
                    onClick = { onRequestCode(emailInput) },
                    enabled = !isBusy,
                    containerColor = HabitAccents.Blue,
                    contentColor = HabitAccents.OnAccent,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                OutlinedTextField(
                    value = code,
                    onValueChange = { value -> code = value.filter { it.isDigit() }.take(6) },
                    label = { Text(stringResource(R.string.account_6_digit_code)) },
                    singleLine = true,
                    enabled = !isBusy,
                    isError = errorField == "code",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text(stringResource(R.string.account_new_password_at_least_8_characters)) },
                    singleLine = true,
                    enabled = !isBusy,
                    isError = errorField == "newPassword",
                    visualTransformation = if (showPasswords) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text(stringResource(R.string.account_confirm_new_password)) },
                    singleLine = true,
                    enabled = !isBusy,
                    isError = errorField == "confirmPassword",
                    visualTransformation = if (showPasswords) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = { showPasswords = !showPasswords },
                    enabled = !isBusy,
                ) {
                    Text(
                        text = if (showPasswords) {
                            stringResource(R.string.account_hide_passwords)
                        } else {
                            stringResource(R.string.account_show_passwords)
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = HabitAccents.Blue,
                    )
                }
                DuolingoButton(
                    text = stringResource(R.string.account_set_new_password),
                    onClick = { onSubmit(code, newPassword, confirmPassword) },
                    enabled = !isBusy,
                    containerColor = HabitAccents.Blue,
                    contentColor = HabitAccents.OnAccent,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = onResend,
                    enabled = !isBusy && resendCooldownSeconds == 0,
                ) {
                    Text(
                        text = if (resendCooldownSeconds > 0) {
                            stringResource(R.string.account_resend_code_in, resendCooldownSeconds)
                        } else {
                            stringResource(R.string.account_resend_code)
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (resendCooldownSeconds == 0 && !isBusy) {
                            HabitAccents.Blue
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            if (isBusy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = HabitAccents.Blue,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.account_please_wait),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TextButton(onClick = onBack, enabled = !isBusy) {
                Text(stringResource(R.string.account_back_to_sign_in), fontWeight = FontWeight.Bold, color = HabitAccents.Blue)
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) HabitAccents.Blue else MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) HabitAccents.OnAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var displayName by remember { mutableStateOf(profile.displayName) }
    var username by remember { mutableStateOf(profile.username) }
    var bio by remember { mutableStateOf(profile.bio.orEmpty()) }
    var initials by remember { mutableStateOf(profile.avatarInitials) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.account_edit_profile), fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text(stringResource(R.string.account_display_name)) },
                    singleLine = true,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(stringResource(R.string.account_username)) },
                    singleLine = true,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = initials,
                    onValueChange = { initials = it },
                    label = { Text(stringResource(R.string.account_avatar_initials_1_2)) },
                    singleLine = true,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text(stringResource(R.string.account_bio_optional_max_200)) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(displayName, bio, username, initials) },
                enabled = !isBusy,
            ) {
                Text(stringResource(R.string.streaks_save), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.streaks_cancel)) }
        },
    )
}

@Composable
private fun DeleteAccountDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.account_delete_account_2), fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.account_this_cannot_be_undone_your_cloud_backup_is_d),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.account_password)) },
                    singleLine = true,
                    enabled = !isBusy,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text(stringResource(R.string.account_type_delete)) },
                    singleLine = true,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(2.dp))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(password, confirm) },
                enabled = !isBusy && confirm == "DELETE" && password.isNotEmpty(),
            ) {
                Text(stringResource(R.string.account_delete_account), color = HabitAccents.Red, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.streaks_cancel)) }
        },
    )
}
