package com.habitwork.app.data.repository

import com.habitwork.app.data.backup.BackupLocalDataSource
import com.habitwork.app.data.backup.BackupPayloadCodec
import com.habitwork.app.data.backup.BackupPreferences
import com.habitwork.app.data.backup.BackupRemoteDataSource
import com.habitwork.app.data.remote.TokenStore
import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.domain.backup.BackupException
import com.habitwork.app.work.BackupWorkScheduler
import com.habitwork.app.work.WorkManagerBackupScheduler
import com.habitwork.app.domain.backup.BackupLocalState
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.domain.backup.BackupRestoreResult
import com.habitwork.app.domain.backup.BackupRunOutcome
import com.habitwork.app.domain.repository.BackupRepository
import com.habitwork.app.domain.social.SocialSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant

class RemoteBackupRepository(
    private val dataSource: BackupLocalDataSource,
    private val preferences: BackupPreferences,
    private val api: BackupRemoteDataSource,
    private val tokenStore: TokenStore,
    private val scheduler: BackupWorkScheduler = BackupsDisabledScheduler,
    private val appVersion: String = "1.0.1",
    private val deviceLabel: String? = null,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val onAfterRestore: suspend () -> Unit = {},
) : BackupRepository {

    override val session: StateFlow<SocialSession?> get() = tokenStore.session

    private val _localState = MutableStateFlow<BackupLocalState?>(null)
    override val localState: StateFlow<BackupLocalState?> = _localState

    init {
        refreshLocalState()
    }

    override fun refreshLocalState() {
        val userId = tokenStore.session.value?.userId
        _localState.value = userId?.let { localStateFor(it) }
    }

    override fun localStateFor(userId: String): BackupLocalState = preferences.localState(userId)

    override fun setEnabled(userId: String, enabled: Boolean) {
        preferences.setEnabled(userId, enabled)
        if (enabled) {
            preferences.setDirty(userId, true)
            scheduler.schedulePending(userId, WorkManagerBackupScheduler.DEFAULT_PENDING_DELAY_MILLIS)
            scheduler.scheduleDaily(userId)
        } else {
            preferences.setConflict(userId, false)
            scheduler.cancelAll()
        }
        refreshLocalState()
    }

    private fun requireSession(): SocialSession = tokenStore.session.value
        ?: throw BackupException(
            BackupErrorKind.SESSION_EXPIRED,
            "Your session ended. Sign in again to keep backing up.",
        )

    override suspend fun getCloudMetadata(): BackupMetadata? = api.metadata()

    override suspend fun localTableCounts(): Map<String, Int> = dataSource.tableCounts()

    override suspend fun hasLocalData(): Boolean = dataSource.hasAnyLocalData()

    override suspend fun uploadNow(forceOverwrite: Boolean): BackupMetadata {
        val current = requireSession()
        val userId = current.userId
        val raw = BackupPayloadCodec.encode(
            tables = dataSource.exportTables(),
            createdAt = Instant.ofEpochMilli(clock()).toString(),
            appVersion = appVersion,
        )
        val sha = BackupPayloadCodec.sha256Hex(raw)
        val baseRevision = if (forceOverwrite) {
            api.metadata()?.revision ?: 0
        } else {
            preferences.lastRevision(userId)
        }
        try {
            val metadata = api.upload(raw, baseRevision, deviceLabel)
            markUploadSuccess(userId, metadata.revision)
            return metadata
        } catch (e: BackupException) {
            if (e.kind == BackupErrorKind.CONFLICT) {
                // A lost response can look like a conflict. Same bytes means our upload won.
                if (!e.cloudSha256.isNullOrBlank() && e.cloudSha256.equals(sha, ignoreCase = true)) {
                    val metadata = api.metadata()
                    if (metadata != null) {
                        markUploadSuccess(userId, metadata.revision)
                        return metadata
                    }
                }
                preferences.setConflict(userId, true)
                scheduler.cancelAll()
                refreshLocalState()
                throw e
            }
            if (e.kind == BackupErrorKind.SESSION_EXPIRED) {
                scheduler.cancelAll()
            }
            throw e
        }
    }

    private fun markUploadSuccess(userId: String, revision: Int) {
        preferences.setLastRevision(userId, revision)
        preferences.setLastBackupAt(userId, clock())
        preferences.setDirty(userId, false)
        preferences.setConflict(userId, false)
        scheduler.cancelPending(userId)
        refreshLocalState()
    }

    override suspend fun deleteCloudCopy() {
        val current = requireSession()
        api.delete()
        preferences.setLastRevision(current.userId, 0)
        preferences.setConflict(current.userId, false)
        preferences.setDirty(current.userId, false)
        scheduler.cancelPending(current.userId)
        refreshLocalState()
    }

    override suspend fun restoreFromCloud(): BackupRestoreResult {
        val current = requireSession()
        val userId = current.userId
        scheduler.cancelAll()
        preferences.setRestoring(userId, true)
        refreshLocalState()
        try {
            val download = api.download()
            val payload = BackupPayloadCodec.decodeAndValidate(download.payload, download.sha256)
            val counts = dataSource.replaceTables(payload.tables)
            preferences.setLastRevision(userId, download.revision)
            preferences.setLastBackupAt(userId, clock())
            preferences.setDirty(userId, false)
            preferences.setConflict(userId, false)
            onAfterRestore()
            return BackupRestoreResult(revision = download.revision, counts = counts)
        } finally {
            preferences.setRestoring(userId, false)
            refreshLocalState()
        }
    }

    override suspend fun markDirtyAndSchedule() {
        val userId = tokenStore.session.value?.userId ?: return
        if (!preferences.isEnabled(userId)) return
        if (preferences.isRestoring(userId)) return
        preferences.setDirty(userId, true)
        scheduler.schedulePending(userId, WorkManagerBackupScheduler.DEFAULT_PENDING_DELAY_MILLIS)
        scheduler.scheduleDaily(userId)
        refreshLocalState()
    }

    override suspend fun runScheduledUpload(): BackupRunOutcome {
        val current = tokenStore.session.value
        if (current == null) {
            scheduler.cancelAll()
            refreshLocalState()
            return BackupRunOutcome.SKIPPED_SIGNED_OUT
        }
        val userId = current.userId
        if (!preferences.isEnabled(userId)) {
            scheduler.cancelAll()
            refreshLocalState()
            return BackupRunOutcome.SKIPPED_OFF
        }
        if (preferences.isRestoring(userId)) return BackupRunOutcome.SKIPPED_RESTORING
        if (preferences.isConflict(userId)) return BackupRunOutcome.CONFLICT
        return try {
            uploadNow()
            BackupRunOutcome.SUCCESS
        } catch (e: BackupException) {
            when (e.kind) {
                BackupErrorKind.CONFLICT -> BackupRunOutcome.CONFLICT
                BackupErrorKind.SESSION_EXPIRED -> BackupRunOutcome.SESSION_EXPIRED
                BackupErrorKind.OFFLINE, BackupErrorKind.RATE_LIMITED, BackupErrorKind.SERVER ->
                    BackupRunOutcome.RETRY
                else -> BackupRunOutcome.RETRY
            }
        }
    }

    override fun cancelAutomaticUploads() {
        scheduler.cancelAll()
        refreshLocalState()
    }
}

private object BackupsDisabledScheduler : BackupWorkScheduler {
    override fun schedulePending(userId: String, delayMillis: Long) = Unit
    override fun scheduleDaily(userId: String) = Unit
    override fun cancelPending(userId: String) = Unit
    override fun cancelAll() = Unit
}
