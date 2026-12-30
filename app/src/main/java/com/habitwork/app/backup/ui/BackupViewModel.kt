package com.habitwork.app.backup.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.data.backup.BackupPayloadCodec
import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.domain.backup.BackupException
import com.habitwork.app.domain.backup.BackupLocalState
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.domain.backup.SyncQueueStatus
import com.habitwork.app.domain.repository.BackupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BackupUiState(
    val isLoading: Boolean = true,
    val signedIn: Boolean = false,
    val userId: String? = null,
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val local: BackupLocalState? = null,
    val cloud: BackupMetadata? = null,
    val checkingCloud: Boolean = false,
    val offline: Boolean = false,
    val busy: Boolean = false,
    val exportBusy: Boolean = false,
    val importConfirm: Boolean = false,
    val importing: Boolean = false,
    val importFileName: String? = null,
    val pendingChanges: Int = 0,
    val queueStatus: SyncQueueStatus? = null,
    val queueRetryAtMillis: Long? = null,
    val queueAttempts: Int = 0,
    val message: String? = null,
    val error: String? = null,
)

class BackupViewModel(
    private val backupRepository: BackupRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state
    private var pendingImportBytes: ByteArray? = null

    init {
        refresh()
    }

    fun refresh() {
        val session = backupRepository.session.value
        if (session == null) {
            _state.update {
                it.copy(
                    isLoading = false,
                    signedIn = false,
                    userId = null,
                    username = "",
                    displayName = "",
                    email = "",
                    local = null,
                    cloud = null,
                    checkingCloud = false,
                    pendingChanges = 0,
                    queueStatus = null,
                    queueRetryAtMillis = null,
                    queueAttempts = 0,
                )
            }
            return
        }
        backupRepository.refreshLocalState()
        _state.update {
            it.copy(
                isLoading = true,
                signedIn = true,
                userId = session.userId,
                username = session.username,
                displayName = session.displayName,
                email = session.email,
                local = backupRepository.localStateFor(session.userId),
            )
        }
        refreshSyncStatus()
        viewModelScope.launch {
            try {
                val metadata = backupRepository.getCloudMetadata()
                _state.update {
                    it.copy(
                        isLoading = false,
                        cloud = metadata,
                        checkingCloud = false,
                        offline = false,
                        error = null,
                        local = backupRepository.localStateFor(session.userId),
                    )
                }
            } catch (e: BackupException) {
                if (e.kind == BackupErrorKind.SESSION_EXPIRED) {
                    handleSessionExpired()
                } else {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            checkingCloud = false,
                            offline = e.kind == BackupErrorKind.OFFLINE,
                            error = if (e.kind == BackupErrorKind.OFFLINE) {
                                "No internet. You can keep using the app. Back up and restore need a connection."
                            } else {
                                null
                            },
                        )
                    }
                }
            } catch (_: Throwable) {
                _state.update { it.copy(isLoading = false, checkingCloud = false) }
            }
        }
    }

    private fun refreshSyncStatus() {
        viewModelScope.launch {
            val pending = runCatching { backupRepository.pendingOutboxCount() }.getOrDefault(0)
            val queue = runCatching { backupRepository.syncQueueState() }.getOrNull()
            _state.update {
                it.copy(
                    pendingChanges = pending,
                    queueStatus = queue?.status,
                    queueRetryAtMillis = queue?.nextAttemptAtMillis,
                    queueAttempts = queue?.attempts ?: 0,
                )
            }
        }
    }

    private fun handleSessionExpired() {
        backupRepository.cancelAutomaticUploads()
        _state.update {
            it.copy(
                isLoading = false,
                signedIn = false,
                local = null,
                cloud = null,
                pendingChanges = 0,
                queueStatus = SyncQueueStatus.SESSION_EXPIRED,
                queueRetryAtMillis = null,
                message = "Session ended. Sign in again.",
            )
        }
    }

    fun localStateNow(): BackupLocalState? {
        val userId = _state.value.userId ?: return null
        return backupRepository.localStateFor(userId)
    }

    fun enableBackup() {
        val userId = _state.value.userId ?: return
        backupRepository.setEnabled(userId, true)
        _state.update {
            it.copy(
                local = backupRepository.localStateFor(userId),
                message = null,
                error = null,
            )
        }
        refreshSyncStatus()
    }

    fun disableBackup() {
        val userId = _state.value.userId ?: return
        backupRepository.setEnabled(userId, false)
        _state.update {
            it.copy(
                local = backupRepository.localStateFor(userId),
                message = null,
                error = null,
            )
        }
        refreshSyncStatus()
    }

    fun deleteCloudCopy() {
        val userId = _state.value.userId ?: return
        _state.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                backupRepository.deleteCloudCopy()
                _state.update {
                    it.copy(
                        busy = false,
                        cloud = null,
                        local = backupRepository.localStateFor(userId),
                        message = "Cloud copy deleted.",
                    )
                }
            } catch (e: BackupException) {
                if (e.kind == BackupErrorKind.SESSION_EXPIRED) {
                    handleSessionExpired()
                } else {
                    _state.update {
                        it.copy(
                            busy = false,
                            offline = e.kind == BackupErrorKind.OFFLINE,
                            error = e.message,
                        )
                    }
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(busy = false, error = "Could not delete the cloud copy. Try again.")
                }
            }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun exportFile(resolver: ContentResolver, uri: Uri) {
        _state.update { it.copy(exportBusy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                val bytes = backupRepository.exportSnapshot()
                withContext(Dispatchers.IO) {
                    val stream = resolver.openOutputStream(uri, "wt")
                        ?: throw IllegalStateException("Could not open the file.")
                    stream.use { it.write(bytes) }
                }
                _state.update { it.copy(exportBusy = false, message = "Backup file exported.") }
            } catch (e: BackupException) {
                _state.update { it.copy(exportBusy = false, error = e.message) }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(exportBusy = false, error = "Could not export the backup file. Try again.")
                }
            }
        }
    }

    fun chooseImportFile(resolver: ContentResolver, uri: Uri) {
        _state.update { it.copy(error = null, message = null) }
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    val stream = resolver.openInputStream(uri)
                        ?: throw IllegalStateException("Could not open the file.")
                    stream.use { it.readBytes() }
                }
                BackupPayloadCodec.decodeAndValidate(bytes)
                pendingImportBytes = bytes
                _state.update {
                    it.copy(
                        importConfirm = true,
                        importFileName = uri.lastPathSegment,
                        error = null,
                    )
                }
            } catch (e: BackupException) {
                _state.update {
                    it.copy(
                        error = e.message
                            ?: "This backup file is damaged and cannot be restored. Nothing changed on this phone.",
                    )
                }
            } catch (_: Throwable) {
                _state.update { it.copy(error = "Could not read the backup file. Try again.") }
            }
        }
    }

    fun confirmImport() {
        val bytes = pendingImportBytes ?: return
        _state.update {
            it.copy(importConfirm = false, importing = true, error = null, message = null)
        }
        viewModelScope.launch {
            try {
                val result = backupRepository.importSnapshot(bytes)
                pendingImportBytes = null
                val total = result.counts.values.sum()
                _state.update {
                    it.copy(
                        importing = false,
                        importFileName = null,
                        message = "Backup file restored. $total records restored.",
                        local = it.userId?.let { uid -> backupRepository.localStateFor(uid) },
                    )
                }
                refresh()
            } catch (e: BackupException) {
                _state.update { it.copy(importing = false, error = e.message) }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(
                        importing = false,
                        error = "Could not restore the backup file. Nothing changed on this phone.",
                    )
                }
            }
        }
    }

    fun dismissImport() {
        pendingImportBytes = null
        _state.update { it.copy(importConfirm = false, importFileName = null) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                BackupViewModel(app.container.backupRepository)
            }
        }
    }
}

enum class UploadPhase { PREPARING, UPLOADING, DONE, ERROR }

data class UploadUiState(
    val phase: UploadPhase = UploadPhase.PREPARING,
    val counts: Map<String, Int> = emptyMap(),
    val metadata: BackupMetadata? = null,
    val errorKind: BackupErrorKind? = null,
    val errorMessage: String? = null,
    val retryAfterSeconds: Int? = null,
    val conflict: Boolean = false,
    val attempts: Int = 0,
)

class BackupUploadViewModel(
    private val backupRepository: BackupRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(UploadUiState())
    val state: StateFlow<UploadUiState> = _state
    private var lastForceOverwrite = false

    fun start(forceOverwrite: Boolean = false) {
        lastForceOverwrite = forceOverwrite
        if (_state.value.phase == UploadPhase.UPLOADING) return
        _state.update {
            it.copy(
                phase = UploadPhase.UPLOADING,
                errorKind = null,
                errorMessage = null,
                conflict = false,
            )
        }
        viewModelScope.launch {
            try {
                val counts = backupRepository.localTableCounts()
                _state.update { it.copy(counts = counts) }
                val metadata = backupRepository.uploadNow(forceOverwrite)
                _state.update {
                    it.copy(
                        phase = UploadPhase.DONE,
                        metadata = metadata,
                        attempts = it.attempts + 1,
                    )
                }
            } catch (e: BackupException) {
                _state.update {
                    it.copy(
                        phase = UploadPhase.ERROR,
                        errorKind = e.kind,
                        errorMessage = e.message,
                        retryAfterSeconds = e.retryAfterSeconds,
                        conflict = e.kind == BackupErrorKind.CONFLICT,
                        attempts = it.attempts + 1,
                    )
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(
                        phase = UploadPhase.ERROR,
                        errorKind = BackupErrorKind.SERVER,
                        errorMessage = "The server had a problem. The cloud copy did not change.",
                        attempts = it.attempts + 1,
                    )
                }
            }
        }
    }

    fun retry() = start(lastForceOverwrite)

    fun overwriteCloud() = start(forceOverwrite = true)

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                BackupUploadViewModel(app.container.backupRepository)
            }
        }
    }
}
