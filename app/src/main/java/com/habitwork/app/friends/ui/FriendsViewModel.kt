package com.habitwork.app.friends.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.domain.repository.SocialRepository
import com.habitwork.app.domain.social.BlockedUser
import com.habitwork.app.domain.social.FriendRequestItem
import com.habitwork.app.domain.social.FriendSummary
import com.habitwork.app.domain.social.PublicUser
import com.habitwork.app.domain.social.ReportReason
import com.habitwork.app.domain.social.SocialApiException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FriendsUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val signedIn: Boolean = false,
    val friends: List<FriendSummary> = emptyList(),
    val incoming: List<FriendRequestItem> = emptyList(),
    val outgoing: List<FriendRequestItem> = emptyList(),
    val blocks: List<BlockedUser> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<PublicUser> = emptyList(),
    val hasSearched: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val loadedOnce: Boolean = false,
)

class FriendsViewModel(
    private val socialRepository: SocialRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(FriendsUiState())
    val state: StateFlow<FriendsUiState> = _state

    init {
        refresh()
    }

    fun onSearchQueryChange(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun refresh() {
        if (socialRepository.session.value == null) {
            _state.update {
                it.copy(isLoading = false, signedIn = false, loadedOnce = true, error = null)
            }
            return
        }
        _state.update { it.copy(isLoading = true, signedIn = true, error = null) }
        viewModelScope.launch {
            try {
                loadAll()
                _state.update {
                    it.copy(isLoading = false, signedIn = true, loadedOnce = true, error = null)
                }
            } catch (e: SocialApiException) {
                if (e.code == "SESSION_EXPIRED" || e.code == "NOT_SIGNED_IN") {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            signedIn = false,
                            loadedOnce = true,
                            friends = emptyList(),
                            incoming = emptyList(),
                            outgoing = emptyList(),
                            blocks = emptyList(),
                            searchResults = emptyList(),
                            error = null,
                            message = "Your session ended. Sign in again.",
                        )
                    }
                } else {
                    _state.update {
                        it.copy(isLoading = false, loadedOnce = true, error = e.message)
                    }
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(isLoading = false, loadedOnce = true, error = "Something went wrong. Try again.")
                }
            }
        }
    }

    fun search() {
        val query = _state.value.searchQuery.trim().lowercase()
        if (query.length < 2) {
            _state.update {
                it.copy(
                    searchResults = emptyList(),
                    hasSearched = true,
                    error = "Enter at least 2 characters to search.",
                    message = null,
                )
            }
            return
        }
        runBusy(errorPrefix = null) {
            val results = socialRepository.searchUsers(query)
            _state.update {
                it.copy(
                    searchResults = results,
                    hasSearched = true,
                    error = null,
                    message = if (results.isEmpty()) "No users found for \"$query\"." else null,
                )
            }
        }
    }

    fun sendRequest(username: String) {
        runBusy {
            socialRepository.sendRequest(username)
            _state.update {
                it.copy(message = "Request sent to @$username.", error = null)
            }
            reloadListsAndSearch()
        }
    }

    fun acceptRequest(id: String) {
        runBusy {
            val friend = socialRepository.acceptRequest(id)
            _state.update {
                it.copy(message = "You and @${friend.username} are now friends.", error = null)
            }
            reloadListsAndSearch()
        }
    }

    fun rejectRequest(id: String) {
        runBusy {
            socialRepository.rejectRequest(id)
            _state.update { it.copy(message = "Request declined.", error = null) }
            reloadListsAndSearch()
        }
    }

    fun cancelRequest(id: String) {
        runBusy {
            socialRepository.cancelRequest(id)
            _state.update { it.copy(message = "Request cancelled.", error = null) }
            reloadListsAndSearch()
        }
    }

    fun removeFriend(userId: String, username: String) {
        runBusy {
            socialRepository.removeFriend(userId)
            _state.update { it.copy(message = "Removed @$username.", error = null) }
            reloadListsAndSearch()
        }
    }

    fun blockUser(userId: String, username: String) {
        runBusy {
            socialRepository.blockUser(userId)
            _state.update { it.copy(message = "Blocked @$username.", error = null) }
            reloadListsAndSearch()
        }
    }

    fun unblockUser(userId: String, username: String) {
        runBusy {
            socialRepository.unblockUser(userId)
            _state.update { it.copy(message = "Unblocked @$username.", error = null) }
            reloadListsAndSearch()
        }
    }

    fun reportUser(userId: String, username: String, reason: ReportReason, note: String) {
        runBusy {
            socialRepository.reportUser(userId, reason, note)
            _state.update {
                it.copy(message = "Report sent for review. Thank you.", error = null)
            }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null, error = null) }
    }

    private suspend fun loadAll() {
        val friends = socialRepository.listFriends()
        val requests = socialRepository.listRequests()
        val blocks = socialRepository.listBlocks()
        _state.update {
            it.copy(
                friends = friends,
                incoming = requests.incoming,
                outgoing = requests.outgoing,
                blocks = blocks,
            )
        }
    }

    private suspend fun reloadListsAndSearch() {
        loadAll()
        val query = _state.value.searchQuery.trim().lowercase()
        if (query.length >= 2) {
            val results = socialRepository.searchUsers(query)
            _state.update { it.copy(searchResults = results, hasSearched = true) }
        }
    }

    private fun runBusy(errorPrefix: String? = null, block: suspend () -> Unit) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                block()
                _state.update { it.copy(isBusy = false) }
            } catch (e: SocialApiException) {
                if (e.code == "SESSION_EXPIRED" || e.code == "NOT_SIGNED_IN") {
                    _state.update {
                        it.copy(
                            isBusy = false,
                            signedIn = false,
                            error = null,
                            message = "Your session ended. Sign in again.",
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            isBusy = false,
                            error = errorPrefix?.let { prefix -> "$prefix ${e.message}" } ?: e.message,
                        )
                    }
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(isBusy = false, error = "Something went wrong. Try again.")
                }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                FriendsViewModel(app.container.socialRepository)
            }
        }
    }
}
