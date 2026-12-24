package com.habitwork.app.backup.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.domain.backup.BackupException
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.domain.repository.BackupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RestoreStep { CHECKING, CONFIRM, RESTORING, DONE, ERROR }

data class RestoreUiState(
    val step: RestoreStep = RestoreStep.CHECKING,
    val metadata: BackupMetadata? = null,
    val requiresTyping: Boolean = false,
    val confirmText: String = "",
    val counts: Map<String, Int> = emptyMap(),
    val revision: Int = 0,
    val errorKind: BackupErrorKind? = null,
    val errorMessage: String? = null,
    val signedOut: Boolean = false,
)

class RestoreViewModel(
    private val backupRepository: BackupRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(RestoreUiState())
    val state: StateFlow<RestoreUiState> = _state

    init {
        checkCloud()
    }

    fun checkCloud() {
        _state.update {
            it.copy(
                step = RestoreStep.CHECKING,
                errorKind = null,
                errorMessage = null,
                signedOut = false,
            )
        }
        if (backupRepository.session.value == null) {
            _state.update {
                it.copy(
                    step = RestoreStep.ERROR,
                    signedOut = true,
                    errorKind = BackupErrorKind.SESSION_EXPIRED,
                    errorMessage = "Sign in again to restore.",
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                val metadata = backupRepository.getCloudMetadata()
                if (metadata == null) {
                    _state.update {
                        it.copy(
                            step = RestoreStep.ERROR,
                            errorKind = BackupErrorKind.NOT_FOUND,
                            errorMessage = "No cloud backup found for this account.",
                            metadata = null,
                        )
                    }
                    return@launch
                }
                val hasLocal = backupRepository.hasLocalData()
                _state.update {
                    it.copy(
                        step = RestoreStep.CONFIRM,
                        metadata = metadata,
                        requiresTyping = hasLocal,
                        confirmText = "",
                        errorKind = null,
                        errorMessage = null,
                    )
                }
            } catch (e: BackupException) {
                _state.update {
                    it.copy(
                        step = RestoreStep.ERROR,
                        signedOut = e.kind == BackupErrorKind.SESSION_EXPIRED,
                        errorKind = e.kind,
                        errorMessage = if (e.kind == BackupErrorKind.OFFLINE) {
                            "No internet. Connect and try again."
                        } else {
                            e.message
                        },
                    )
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(
                        step = RestoreStep.ERROR,
                        errorKind = BackupErrorKind.SERVER,
                        errorMessage = "Could not download the backup. Nothing changed on this phone.",
                    )
                }
            }
        }
    }

    fun onConfirmTextChange(value: String) {
        _state.update { it.copy(confirmText = value) }
    }

    fun canConfirm(): Boolean {
        val state = _state.value
        return state.step == RestoreStep.CONFIRM && (!state.requiresTyping || state.confirmText == "RESTORE")
    }

    fun restore() {
        if (!canConfirm()) return
        _state.update { it.copy(step = RestoreStep.RESTORING, errorKind = null, errorMessage = null) }
        viewModelScope.launch {
            try {
                val result = backupRepository.restoreFromCloud()
                _state.update {
                    it.copy(
                        step = RestoreStep.DONE,
                        counts = result.counts,
                        revision = result.revision,
                    )
                }
            } catch (e: BackupException) {
                _state.update {
                    it.copy(
                        step = RestoreStep.ERROR,
                        signedOut = e.kind == BackupErrorKind.SESSION_EXPIRED,
                        errorKind = e.kind,
                        errorMessage = when (e.kind) {
                            BackupErrorKind.OFFLINE -> "No internet. Connect and try again."
                            BackupErrorKind.NOT_FOUND -> "The cloud backup was deleted. Nothing changed on this phone."
                            BackupErrorKind.SESSION_EXPIRED -> "Sign in again to restore."
                            else -> e.message
                        },
                    )
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(
                        step = RestoreStep.ERROR,
                        errorKind = BackupErrorKind.SERVER,
                        errorMessage = "Could not download the backup. Nothing changed on this phone.",
                    )
                }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                RestoreViewModel(app.container.backupRepository)
            }
        }
    }
}
