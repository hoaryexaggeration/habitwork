package com.habitwork.app.account.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.domain.repository.SocialRepository
import com.habitwork.app.domain.social.PrivacySettings
import com.habitwork.app.domain.social.SocialApiException
import com.habitwork.app.domain.social.UserProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PasswordResetStage { NONE, ENTER_EMAIL, ENTER_CODE }

data class AccountUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val signedIn: Boolean = false,
    val profile: UserProfile? = null,
    val privacy: PrivacySettings = PrivacySettings(),
    val baseUrl: String = "",
    val error: String? = null,
    val errorField: String? = null,
    val message: String? = null,
    val resetStage: PasswordResetStage = PasswordResetStage.NONE,
    val resetEmail: String = "",
    val resendCooldownSeconds: Int = 0,
)

class AccountViewModel(
    private val socialRepository: SocialRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AccountUiState(baseUrl = socialRepository.baseUrl))
    val state: StateFlow<AccountUiState> = _state
    private var cooldownJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        val session = socialRepository.session.value
        if (session == null) {
            _state.update {
                it.copy(isLoading = false, signedIn = false, profile = null, error = null)
            }
            return
        }
        _state.update { it.copy(isLoading = true, signedIn = true, error = null) }
        viewModelScope.launch {
            try {
                val snapshot = socialRepository.getMe()
                _state.update {
                    it.copy(
                        isLoading = false,
                        signedIn = true,
                        profile = snapshot.user,
                        privacy = snapshot.privacy,
                    )
                }
            } catch (e: SocialApiException) {
                if (e.code == "SESSION_EXPIRED" || e.code == "NOT_SIGNED_IN") {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            signedIn = false,
                            profile = null,
                            error = null,
                            message = "Your session ended. Sign in again."
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            signedIn = true,
                            error = e.message,
                            errorField = null,
                        )
                    }
                }
            } catch (_: Throwable) {
                _state.update { it.copy(isLoading = false, error = "Something went wrong. Try again.") }
            }
        }
    }

    fun login(email: String, password: String) {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || !trimmedEmail.contains("@")) {
            fail("Enter a valid email address.", "email")
            return
        }
        if (password.isEmpty()) {
            fail("Enter your password.", "password")
            return
        }
        runBusy {
            val profile = socialRepository.login(trimmedEmail, password)
            _state.update {
                it.copy(
                    signedIn = true,
                    profile = profile,
                    error = null,
                    errorField = null,
                    message = "Signed in as @${profile.username}.",
                )
            }
            reloadAccount()
        }
    }

    fun register(email: String, password: String, username: String, displayName: String) {
        val trimmedEmail = email.trim()
        val cleanUsername = username.trim().lowercase()
        val cleanName = displayName.trim()
        if (trimmedEmail.isEmpty() || !trimmedEmail.contains("@")) {
            fail("Enter a valid email address.", "email")
            return
        }
        if (password.length < 8) {
            fail("Password must be at least 8 characters.", "password")
            return
        }
        if (!Regex("^[a-z0-9_]{3,20}$").matches(cleanUsername)) {
            fail("Username must be 3 to 20 characters: lowercase letters, numbers or underscore.", "username")
            return
        }
        if (cleanName.isEmpty() || cleanName.length > 50) {
            fail("Display name must be 1 to 50 characters.", "displayName")
            return
        }
        runBusy {
            val profile = socialRepository.register(
                email = trimmedEmail,
                password = password,
                username = cleanUsername,
                displayName = cleanName,
            )
            _state.update {
                it.copy(
                    signedIn = true,
                    profile = profile,
                    error = null,
                    errorField = null,
                    message = "Account created. Welcome @${profile.username}!",
                )
            }
            reloadAccount()
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, error = null) }
            socialRepository.logout()
            _state.update {
                it.copy(
                    isBusy = false,
                    signedIn = false,
                    profile = null,
                    privacy = PrivacySettings(),
                    error = null,
                    errorField = null,
                    message = "Signed out. Local features still work.",
                )
            }
        }
    }

    fun saveProfile(displayName: String, bio: String, username: String, avatarInitials: String) {
        val cleanName = displayName.trim()
        val cleanUsername = username.trim().lowercase()
        val cleanInitials = avatarInitials.trim().uppercase()
        if (cleanName.isEmpty() || cleanName.length > 50) {
            fail("Display name must be 1 to 50 characters.", "displayName")
            return
        }
        if (!Regex("^[a-z0-9_]{3,20}$").matches(cleanUsername)) {
            fail("Username must be 3 to 20 characters: lowercase letters, numbers or underscore.", "username")
            return
        }
        if (bio.trim().length > 200) {
            fail("Bio must be 200 characters or less.", "bio")
            return
        }
        if (cleanInitials.isNotEmpty() && !Regex("^[A-Z0-9]{1,2}$").matches(cleanInitials)) {
            fail("Avatar initials must be 1 or 2 letters or digits.", "avatarInitials")
            return
        }
        runBusy {
            val profile = socialRepository.updateProfile(
                displayName = cleanName,
                bio = bio.trim(),
                username = cleanUsername,
                avatarInitials = cleanInitials.ifEmpty { null },
            )
            _state.update {
                it.copy(
                    profile = profile,
                    error = null,
                    errorField = null,
                    message = "Profile saved.",
                )
            }
        }
    }

    fun updatePrivacy(discoverable: Boolean?, showBio: Boolean?, allowRequests: Boolean?) {
        runBusy {
            val privacy = socialRepository.updatePrivacy(
                discoverable = discoverable,
                showBio = showBio,
                allowRequests = allowRequests,
            )
            _state.update {
                it.copy(
                    privacy = privacy,
                    error = null,
                    errorField = null,
                    message = "Privacy saved.",
                )
            }
        }
    }

    fun deleteAccount(password: String, confirm: String) {
        if (password.isEmpty()) {
            fail("Enter your password.", "password")
            return
        }
        if (confirm != "DELETE") {
            fail("Type DELETE to confirm.", "confirm")
            return
        }
        runBusy {
            socialRepository.deleteAccount(password, confirm)
            _state.update {
                it.copy(
                    signedIn = false,
                    profile = null,
                    privacy = PrivacySettings(),
                    error = null,
                    errorField = null,
                    message = "Account deleted.",
                )
            }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null, error = null, errorField = null) }
    }

    fun openPasswordReset(email: String = "") {
        cooldownJob?.cancel()
        _state.update {
            it.copy(
                resetStage = PasswordResetStage.ENTER_EMAIL,
                resetEmail = email.trim(),
                resendCooldownSeconds = 0,
                error = null,
                errorField = null,
                message = null,
            )
        }
    }

    fun closePasswordReset() {
        cooldownJob?.cancel()
        _state.update {
            it.copy(
                resetStage = PasswordResetStage.NONE,
                resendCooldownSeconds = 0,
                error = null,
                errorField = null,
            )
        }
    }

    /** Sends the reset code. From the email step or from the resend button. */
    fun requestResetCode(email: String) {
        val trimmed = email.trim()
        if (trimmed.isEmpty() || !trimmed.contains("@")) {
            fail("Enter a valid email address.", "email")
            return
        }
        val current = _state.value
        if (current.resetStage == PasswordResetStage.ENTER_CODE && current.resendCooldownSeconds > 0) return
        runBusy {
            socialRepository.requestPasswordReset(trimmed)
            _state.update {
                it.copy(
                    resetStage = PasswordResetStage.ENTER_CODE,
                    resetEmail = trimmed,
                    error = null,
                    errorField = null,
                    message = "Check your email for a 6-digit code.",
                )
            }
            startResendCooldown()
        }
    }

    fun resendResetCode() {
        if (_state.value.resendCooldownSeconds > 0) return
        requestResetCode(_state.value.resetEmail)
    }

    fun submitPasswordReset(code: String, newPassword: String, confirmPassword: String) {
        val cleanCode = code.trim()
        if (!Regex("^\\d{6}$").matches(cleanCode)) {
            fail("Enter the 6-digit code from your email.", "code")
            return
        }
        if (newPassword.length < 8) {
            fail("Password must be at least 8 characters.", "newPassword")
            return
        }
        if (newPassword != confirmPassword) {
            fail("Passwords do not match.", "confirmPassword")
            return
        }
        val email = _state.value.resetEmail
        runBusy {
            socialRepository.resetPassword(email, cleanCode, newPassword)
            cooldownJob?.cancel()
            _state.update {
                it.copy(
                    resetStage = PasswordResetStage.NONE,
                    resendCooldownSeconds = 0,
                    error = null,
                    errorField = null,
                    message = "Password updated. Sign in with your new password.",
                )
            }
        }
    }

    private fun startResendCooldown() {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            for (seconds in 60 downTo 1) {
                _state.update { it.copy(resendCooldownSeconds = seconds) }
                delay(1_000)
            }
            _state.update { it.copy(resendCooldownSeconds = 0) }
        }
    }

    private fun fail(message: String, field: String?) {
        _state.update { it.copy(error = message, errorField = field, message = null) }
    }

    private fun runBusy(block: suspend () -> Unit) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, error = null, errorField = null, message = null) }
        viewModelScope.launch {
            try {
                block()
                _state.update { it.copy(isBusy = false) }
            } catch (e: SocialApiException) {
                _state.update {
                    it.copy(
                        isBusy = false,
                        error = e.message,
                        errorField = e.field,
                    )
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(isBusy = false, error = "Something went wrong. Try again.")
                }
            }
        }
    }

    private suspend fun reloadAccount() {
        try {
            val snapshot = socialRepository.getMe()
            _state.update {
                it.copy(profile = snapshot.user, privacy = snapshot.privacy, signedIn = true)
            }
        } catch (_: Throwable) {
            // Keep the session data from sign-in and let the user refresh.
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                AccountViewModel(app.container.socialRepository)
            }
        }
    }
}
