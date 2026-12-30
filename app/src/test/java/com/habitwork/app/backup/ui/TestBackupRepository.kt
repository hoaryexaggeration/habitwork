package com.habitwork.app.backup.ui

import com.habitwork.app.domain.backup.BackupLocalState
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.domain.backup.BackupRestoreResult
import com.habitwork.app.domain.backup.BackupRunOutcome
import com.habitwork.app.domain.backup.SyncQueueState
import com.habitwork.app.domain.repository.BackupRepository
import com.habitwork.app.domain.social.SocialSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class TestBackupRepository : BackupRepository {
    private val sessionFlow = MutableStateFlow<SocialSession?>(null)
    private val localStateFlow = MutableStateFlow<BackupLocalState?>(null)

    override val session: StateFlow<SocialSession?> get() = sessionFlow
    override val localState: StateFlow<BackupLocalState?> get() = localStateFlow

    var metadata: BackupMetadata? = null
    var localData = false
    var pendingCount = 0
    var queue: SyncQueueState? = null
    var restoreResult = BackupRestoreResult(revision = 4, counts = mapOf("habits" to 2))
    var restoreCalls = 0

    fun setSession(value: SocialSession?) {
        sessionFlow.value = value
    }

    fun setLocalState(value: BackupLocalState?) {
        localStateFlow.value = value
    }

    override fun refreshLocalState() {
        // No-op for tests: the local state is already in the flow.
    }

    override fun localStateFor(userId: String): BackupLocalState =
        localStateFlow.value ?: BackupLocalState(userId = userId)

    override fun setEnabled(userId: String, enabled: Boolean) {
        localStateFlow.value =
            (localStateFlow.value ?: BackupLocalState(userId = userId)).copy(enabled = enabled)
    }

    override suspend fun getCloudMetadata(): BackupMetadata? = metadata

    override suspend fun localTableCounts(): Map<String, Int> = emptyMap()

    override suspend fun hasLocalData(): Boolean = localData

    override suspend fun uploadNow(forceOverwrite: Boolean): BackupMetadata =
        metadata ?: BackupMetadata(1, 1, "1.0.1", 1024, "2026-12-24T08:00:00Z", "Phone")

    override suspend fun deleteCloudCopy() {
        metadata = null
    }

    override suspend fun restoreFromCloud(): BackupRestoreResult {
        restoreCalls += 1
        return restoreResult
    }

    override suspend fun markDirtyAndSchedule() {}

    override suspend fun runScheduledUpload(): BackupRunOutcome = BackupRunOutcome.SUCCESS

    override fun cancelAutomaticUploads() {}

    override suspend fun pendingOutboxCount(): Int = pendingCount

    override suspend fun syncQueueState(): SyncQueueState? = queue

    override suspend fun exportSnapshot(): ByteArray = ByteArray(0)

    override suspend fun importSnapshot(raw: ByteArray): BackupRestoreResult = restoreResult

    companion object {
        fun signedIn(id: String = "u1"): SocialSession = SocialSession(
            userId = id,
            email = "u@example.com",
            username = "user_1",
            displayName = "User One",
            accessToken = "a",
            refreshToken = "r",
        )
    }
}
