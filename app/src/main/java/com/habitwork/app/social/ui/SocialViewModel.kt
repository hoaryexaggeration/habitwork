package com.habitwork.app.social.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.domain.repository.SocialRepository
import com.habitwork.app.domain.social.ChallengeInvite
import com.habitwork.app.domain.social.ChallengeSummary
import com.habitwork.app.domain.social.ChallengeVisibility
import com.habitwork.app.domain.social.FeedEvent
import com.habitwork.app.domain.social.Nudge
import com.habitwork.app.domain.social.ReactionType
import com.habitwork.app.domain.social.SocialApiException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SocialUiState(
    val isLoading: Boolean = false,
    val loadedOnce: Boolean = false,
    val signedIn: Boolean = false,
    val myUserId: String? = null,
    val challenges: List<ChallengeSummary> = emptyList(),
    val invites: List<ChallengeInvite> = emptyList(),
    val discoverQuery: String = "",
    val discoverResults: List<ChallengeSummary> = emptyList(),
    val isDiscovering: Boolean = false,
    val hasDiscovered: Boolean = false,
    val feed: List<FeedEvent> = emptyList(),
    val nudges: List<Nudge> = emptyList(),
    val unreadNudges: Int = 0,
    val isBusy: Boolean = false,
    val busyId: String? = null,
    val message: String? = null,
    val error: String? = null,
)

class SocialViewModel(
    private val socialRepository: SocialRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SocialUiState())
    val state: StateFlow<SocialUiState> = _state

    init {
        refresh()
    }

    fun refresh() {
        val session = socialRepository.session.value
        if (session == null) {
            _state.update {
                it.copy(
                    isLoading = false,
                    loadedOnce = true,
                    signedIn = false,
                    myUserId = null,
                    challenges = emptyList(),
                    invites = emptyList(),
                    feed = emptyList(),
                    nudges = emptyList(),
                    unreadNudges = 0,
                    error = null,
                )
            }
            return
        }
        _state.update { it.copy(isLoading = true, signedIn = true, myUserId = session.userId, error = null) }
        viewModelScope.launch {
            try {
                val challenges = socialRepository.listMyChallenges()
                val invites = socialRepository.listChallengeInvites()
                val feed = socialRepository.getFeed()
                val nudges = socialRepository.listNudges()
                _state.update {
                    it.copy(
                        isLoading = false,
                        loadedOnce = true,
                        signedIn = true,
                        myUserId = session.userId,
                        challenges = challenges,
                        invites = invites,
                        feed = feed,
                        nudges = nudges.items,
                        unreadNudges = nudges.unreadCount,
                        error = null,
                    )
                }
            } catch (e: SocialApiException) {
                handleLoadError(e)
            } catch (_: Throwable) {
                _state.update {
                    it.copy(isLoading = false, loadedOnce = true, error = "Something went wrong. Try again.")
                }
            }
        }
    }

    private fun handleLoadError(e: SocialApiException) {
        if (e.code == "SESSION_EXPIRED" || e.code == "NOT_SIGNED_IN") {
            _state.update {
                it.copy(
                    isLoading = false,
                    loadedOnce = true,
                    signedIn = false,
                    myUserId = null,
                    challenges = emptyList(),
                    invites = emptyList(),
                    feed = emptyList(),
                    nudges = emptyList(),
                    unreadNudges = 0,
                    message = "Your session ended. Sign in again.",
                    error = null,
                )
            }
        } else {
            _state.update {
                it.copy(isLoading = false, loadedOnce = true, error = e.message ?: "Something went wrong. Try again.")
            }
        }
    }

    fun onDiscoverQueryChange(query: String) {
        _state.update { it.copy(discoverQuery = query) }
    }

    fun discover() {
        val query = _state.value.discoverQuery.trim()
        _state.update { it.copy(isDiscovering = true, error = null) }
        viewModelScope.launch {
            try {
                val results = socialRepository.discoverChallenges(query.takeIf { it.isNotEmpty() })
                _state.update {
                    it.copy(
                        discoverResults = results,
                        isDiscovering = false,
                        hasDiscovered = true,
                        error = null,
                    )
                }
            } catch (e: SocialApiException) {
                _state.update {
                    it.copy(isDiscovering = false, error = e.message ?: "Could not load public challenges.")
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(isDiscovering = false, error = "Could not load public challenges.")
                }
            }
        }
    }

    fun createChallenge(
        title: String,
        description: String?,
        durationDays: Int,
        visibility: ChallengeVisibility,
        onCreated: (String) -> Unit,
    ) {
        val trimmedTitle = title.trim()
        if (trimmedTitle.length < 3) {
            _state.update { it.copy(error = "Enter a challenge title.", message = null) }
            return
        }
        _state.update { it.copy(isBusy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                val detail = socialRepository.createChallenge(
                    title = trimmedTitle,
                    description = description?.trim()?.takeIf { it.isNotEmpty() },
                    durationDays = durationDays,
                    visibility = visibility,
                )
                _state.update {
                    it.copy(
                        isBusy = false,
                        message = "Challenge created.",
                        challenges = listOf(detail.summary) + it.challenges,
                    )
                }
                onCreated(detail.summary.id)
            } catch (e: SocialApiException) {
                _state.update { it.copy(isBusy = false, error = e.message ?: "Could not create challenge.") }
            } catch (_: Throwable) {
                _state.update { it.copy(isBusy = false, error = "Could not create challenge.") }
            }
        }
    }

    fun joinChallenge(challengeId: String) {
        _state.update { it.copy(isBusy = true, busyId = challengeId, error = null, message = null) }
        viewModelScope.launch {
            try {
                val detail = socialRepository.joinChallenge(challengeId)
                replaceChallenge(detail.summary)
                _state.update {
                    it.copy(isBusy = false, busyId = null, message = "You joined the challenge.")
                }
                refreshFeedAndNudges()
            } catch (e: SocialApiException) {
                _state.update {
                    it.copy(isBusy = false, busyId = null, error = e.message ?: "Could not join challenge.")
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(isBusy = false, busyId = null, error = "Could not join challenge.")
                }
            }
        }
    }

    private fun replaceChallenge(summary: ChallengeSummary) {
        _state.update { state ->
            val exists = state.challenges.any { it.id == summary.id }
            val updated = if (exists) {
                state.challenges.map { if (it.id == summary.id) summary else it }
            } else {
                listOf(summary) + state.challenges
            }
            state.copy(challenges = updated)
        }
    }

    fun acceptInvite(inviteId: String) {
        _state.update { it.copy(isBusy = true, busyId = inviteId, error = null, message = null) }
        viewModelScope.launch {
            try {
                val detail = socialRepository.acceptChallengeInvite(inviteId)
                replaceChallenge(detail.summary)
                _state.update { state ->
                    state.copy(
                        isBusy = false,
                        busyId = null,
                        invites = state.invites.filterNot { it.id == inviteId },
                        message = "Invite accepted.",
                    )
                }
                refreshFeedAndNudges()
            } catch (e: SocialApiException) {
                _state.update {
                    it.copy(isBusy = false, busyId = null, error = e.message ?: "Could not accept invite.")
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(isBusy = false, busyId = null, error = "Could not accept invite.")
                }
            }
        }
    }

    fun declineInvite(inviteId: String) {
        _state.update { it.copy(isBusy = true, busyId = inviteId, error = null, message = null) }
        viewModelScope.launch {
            try {
                socialRepository.declineChallengeInvite(inviteId)
                _state.update { state ->
                    state.copy(
                        isBusy = false,
                        busyId = null,
                        invites = state.invites.filterNot { it.id == inviteId },
                        message = "Invite declined.",
                    )
                }
            } catch (e: SocialApiException) {
                _state.update {
                    it.copy(isBusy = false, busyId = null, error = e.message ?: "Could not decline invite.")
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(isBusy = false, busyId = null, error = "Could not decline invite.")
                }
            }
        }
    }

    fun toggleReaction(eventId: String, reaction: ReactionType) {
        val event = _state.value.feed.firstOrNull { it.id == eventId } ?: return
        viewModelScope.launch {
            try {
                if (event.myReaction == reaction) {
                    socialRepository.removeReaction(eventId)
                    refreshFeed()
                } else {
                    val updated = socialRepository.setReaction(eventId, reaction)
                    _state.update { state ->
                        state.copy(
                            feed = state.feed.map { if (it.id == eventId) updated else it },
                            error = null,
                        )
                    }
                }
            } catch (e: SocialApiException) {
                _state.update { it.copy(error = e.message ?: "Could not update reaction.") }
            } catch (_: Throwable) {
                _state.update { it.copy(error = "Could not update reaction.") }
            }
        }
    }

    fun nudge(challengeId: String, toUserId: String, username: String) {
        _state.update { it.copy(isBusy = true, busyId = toUserId, error = null, message = null) }
        viewModelScope.launch {
            try {
                socialRepository.nudgeMember(challengeId, toUserId)
                _state.update {
                    it.copy(
                        isBusy = false,
                        busyId = null,
                        message = "Nudged @$username.",
                    )
                }
                refreshFeedAndNudges()
            } catch (e: SocialApiException) {
                _state.update {
                    it.copy(isBusy = false, busyId = null, error = e.message ?: "Could not send nudge.")
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(isBusy = false, busyId = null, error = "Could not send nudge.")
                }
            }
        }
    }

    fun markNudgeRead(nudgeId: String) {
        viewModelScope.launch {
            try {
                socialRepository.markNudgeRead(nudgeId)
                refreshNudges()
            } catch (e: SocialApiException) {
                _state.update { it.copy(error = e.message ?: "Could not mark nudge read.") }
            } catch (_: Throwable) {
                _state.update { it.copy(error = "Could not mark nudge read.") }
            }
        }
    }

    fun markAllNudgesRead() {
        viewModelScope.launch {
            try {
                socialRepository.markAllNudgesRead()
                refreshNudges()
            } catch (e: SocialApiException) {
                _state.update { it.copy(error = e.message ?: "Could not mark nudges read.") }
            } catch (_: Throwable) {
                _state.update { it.copy(error = "Could not mark nudges read.") }
            }
        }
    }

    private suspend fun refreshFeedAndNudges() {
        try {
            val feed = socialRepository.getFeed()
            _state.update { it.copy(feed = feed) }
        } catch (_: Throwable) {
            // Keep the existing feed if the refresh fails.
        }
        refreshNudges()
        try {
            val invites = socialRepository.listChallengeInvites()
            _state.update { it.copy(invites = invites) }
        } catch (_: Throwable) {
            // Keep the existing invites if the refresh fails.
        }
    }

    private suspend fun refreshFeed() {
        try {
            val feed = socialRepository.getFeed()
            _state.update { it.copy(feed = feed, error = null) }
        } catch (e: SocialApiException) {
            _state.update { it.copy(error = e.message ?: "Could not refresh feed.") }
        } catch (_: Throwable) {
            _state.update { it.copy(error = "Could not refresh feed.") }
        }
    }

    private suspend fun refreshNudges() {
        try {
            val inbox = socialRepository.listNudges()
            _state.update { it.copy(nudges = inbox.items, unreadNudges = inbox.unreadCount) }
        } catch (_: Throwable) {
            // Keep the existing nudges if the refresh fails.
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                SocialViewModel(app.container.socialRepository)
            }
        }
    }
}
