package com.habitwork.app.social.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.domain.repository.SocialRepository
import com.habitwork.app.domain.social.ChallengeDetail
import com.habitwork.app.domain.social.SocialApiException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChallengeDetailUiState(
    val challengeId: String,
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val signedIn: Boolean = false,
    val myUserId: String? = null,
    val detail: ChallengeDetail? = null,
    val error: String? = null,
    val message: String? = null,
    val closed: Boolean = false,
    val busyMemberId: String? = null,
)

class ChallengeDetailViewModel(
    private val socialRepository: SocialRepository,
    private val challengeId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(
        ChallengeDetailUiState(
            challengeId = challengeId,
            signedIn = socialRepository.session.value != null,
            myUserId = socialRepository.session.value?.userId,
        )
    )
    val state: StateFlow<ChallengeDetailUiState> = _state

    init {
        load()
    }

    fun load() {
        if (socialRepository.session.value == null) {
            _state.update {
                it.copy(
                    isLoading = false,
                    signedIn = false,
                    error = "Sign in to see challenges.",
                )
            }
            return
        }
        _state.update { it.copy(isLoading = true, error = null, signedIn = true) }
        viewModelScope.launch {
            try {
                val detail = socialRepository.getChallenge(challengeId)
                _state.update {
                    it.copy(
                        isLoading = false,
                        detail = detail,
                        error = null,
                        myUserId = socialRepository.session.value?.userId,
                    )
                }
            } catch (e: SocialApiException) {
                _state.update { it.copy(isLoading = false, error = e.message ?: "Could not load challenge.") }
            } catch (_: Throwable) {
                _state.update { it.copy(isLoading = false, error = "Could not load challenge.") }
            }
        }
    }

    private fun runBusy(successMessage: String? = null, block: suspend () -> ChallengeDetail?) {
        _state.update { it.copy(isBusy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                val updated = block()
                _state.update { state ->
                    state.copy(
                        isBusy = false,
                        detail = updated ?: state.detail,
                        message = successMessage,
                        error = null,
                    )
                }
            } catch (e: SocialApiException) {
                _state.update {
                    it.copy(isBusy = false, error = e.message ?: "Something went wrong. Try again.")
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(isBusy = false, error = "Something went wrong. Try again.")
                }
            }
        }
    }

    fun join() {
        runBusy(successMessage = "You joined the challenge.") {
            socialRepository.joinChallenge(challengeId)
        }
    }

    fun leave() {
        _state.update { it.copy(isBusy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                socialRepository.leaveChallenge(challengeId)
                _state.update { it.copy(isBusy = false, closed = true) }
            } catch (e: SocialApiException) {
                _state.update { it.copy(isBusy = false, error = e.message ?: "Could not leave challenge.") }
            } catch (_: Throwable) {
                _state.update { it.copy(isBusy = false, error = "Could not leave challenge.") }
            }
        }
    }

    fun delete() {
        _state.update { it.copy(isBusy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                socialRepository.deleteChallenge(challengeId)
                _state.update { it.copy(isBusy = false, closed = true) }
            } catch (e: SocialApiException) {
                _state.update { it.copy(isBusy = false, error = e.message ?: "Could not delete challenge.") }
            } catch (_: Throwable) {
                _state.update { it.copy(isBusy = false, error = "Could not delete challenge.") }
            }
        }
    }

    fun checkIn(dayKey: String) {
        _state.update { it.copy(isBusy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                val result = socialRepository.checkIn(challengeId, dayKey)
                _state.update {
                    it.copy(
                        isBusy = false,
                        detail = result.challenge,
                        message = if (result.created) {
                            "Checked in for ${result.dayKey}."
                        } else {
                            "You already checked in for ${result.dayKey}."
                        },
                        error = null,
                    )
                }
            } catch (e: SocialApiException) {
                _state.update {
                    it.copy(isBusy = false, error = e.message ?: "Could not check in.")
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(isBusy = false, error = "Could not check in.")
                }
            }
        }
    }

    fun invite(username: String) {
        val trimmed = username.trim().removePrefix("@")
        if (trimmed.isEmpty()) {
            _state.update { it.copy(error = "Enter a friend's username.", message = null) }
            return
        }
        runBusy(successMessage = "Invite sent to @${trimmed.lowercase()}.") {
            socialRepository.inviteToChallenge(challengeId, trimmed)
            socialRepository.getChallenge(challengeId)
        }
    }

    fun nudge(memberUserId: String, username: String) {
        _state.update {
            it.copy(isBusy = true, busyMemberId = memberUserId, error = null, message = null)
        }
        viewModelScope.launch {
            try {
                socialRepository.nudgeMember(challengeId, memberUserId)
                _state.update {
                    it.copy(
                        isBusy = false,
                        busyMemberId = null,
                        message = "Nudged @$username.",
                        error = null,
                    )
                }
            } catch (e: SocialApiException) {
                _state.update {
                    it.copy(
                        isBusy = false,
                        busyMemberId = null,
                        error = e.message ?: "Could not send nudge.",
                    )
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(
                        isBusy = false,
                        busyMemberId = null,
                        error = "Could not send nudge.",
                    )
                }
            }
        }
    }

    fun acceptInvite(inviteId: String) {
        runBusy(successMessage = "Invite accepted.") {
            socialRepository.acceptChallengeInvite(inviteId)
        }
    }

    fun declineInvite(inviteId: String) {
        _state.update { it.copy(isBusy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                socialRepository.declineChallengeInvite(inviteId)
                _state.update { it.copy(isBusy = false, closed = true) }
            } catch (e: SocialApiException) {
                _state.update { it.copy(isBusy = false, error = e.message ?: "Could not decline invite.") }
            } catch (_: Throwable) {
                _state.update { it.copy(isBusy = false, error = "Could not decline invite.") }
            }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    companion object {
        fun factory(challengeId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                ChallengeDetailViewModel(app.container.socialRepository, challengeId)
            }
        }
    }
}
