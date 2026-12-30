package com.habitwork.app.data.repository

import com.habitwork.app.data.backup.BackupLocalDataSource
import com.habitwork.app.data.backup.BackupPayloadCodec
import com.habitwork.app.data.backup.BackupPreferences
import com.habitwork.app.data.backup.BackupRemoteDataSource
import com.habitwork.app.data.remote.TokenStore
import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.domain.backup.BackupException
import com.habitwork.app.domain.backup.BackupLocalState
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.domain.backup.BackupRestoreResult
import com.habitwork.app.domain.backup.BackupRunOutcome
import com.habitwork.app.domain.backup.SyncBackoff
import com.habitwork.app.domain.backup.SyncQueueState
import com.habitwork.app.domain.backup.SyncQueueStatus
import com.habitwork.app.domain.repository.BackupRepository
import com.habitwork.app.domain.social.SocialSession
import com.habitwork.app.work.BackupWorkScheduler
import com.habitwork.app.work.WorkManagerBackupScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.util.UUID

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
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) : BackupRepository {

    companion object {
        /** Tombstones stay locally for 30 days after upload as a safety margin. */
        const val TOMBSTONE_RETENTION_MILLIS: Long = 30L * 24 * 60 * 60 * 1000
    }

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
            runBlocking {
                dataSource.setCaptureEnabled(true)
                dataSource.clearSyncState()
            }
            preferences.setDirty(userId, true)
            preferences.setConflict(userId, false)
            val now = clock()
            val queue = SyncQueueState(
                userId = userId,
                idempotencyKey = idGenerator(),
                baseRevision = preferences.lastRevision(userId),
                createdAtMillis = now,
                updatedAtMillis = now,
            )
            runBlocking { dataSource.upsertQueueState(queue) }
            scheduler.schedulePending(userId, WorkManagerBackupScheduler.DEFAULT_PENDING_DELAY_MILLIS)
            scheduler.scheduleDaily(userId)
        } else {
            preferences.setConflict(userId, false)
            preferences.setDirty(userId, false)
            runBlocking {
                dataSource.setCaptureEnabled(false)
                dataSource.clearSyncState()
            }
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

    private suspend fun ensureQueue(
        userId: String,
        baseRevision: Int,
        now: Long,
    ): SyncQueueState {
        val existing = dataSource.queueState()
        if (existing != null && existing.userId == userId) return existing
        val created = SyncQueueState(
            userId = userId,
            idempotencyKey = idGenerator(),
            baseRevision = baseRevision,
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        dataSource.upsertQueueState(created)
        return created
    }

    override suspend fun uploadNow(forceOverwrite: Boolean): BackupMetadata {
        val current = requireSession()
        val userId = current.userId
        val now = clock()
        val existingQueue = dataSource.queueState()?.takeIf { it.userId == userId }
        val queue = existingQueue ?: ensureQueue(userId, preferences.lastRevision(userId), now)
        val maxOutboxId = dataSource.maxOutboxId()
        val raw = BackupPayloadCodec.encode(
            tables = dataSource.exportTables(),
            createdAt = Instant.ofEpochMilli(now).toString(),
            appVersion = appVersion,
            tombstones = dataSource.exportTombstones(),
        )
        val sha = BackupPayloadCodec.sha256Hex(raw)
        val baseRevision = if (forceOverwrite) {
            api.metadata()?.revision ?: 0
        } else {
            preferences.lastRevision(userId)
        }
        val uploadQueue = queue.copy(
            baseRevision = baseRevision,
            status = SyncQueueStatus.PENDING,
            updatedAtMillis = now,
        )
        dataSource.upsertQueueState(uploadQueue)
        try {
            val metadata = api.upload(raw, baseRevision, deviceLabel, uploadQueue.idempotencyKey)
            markUploadSuccess(userId, metadata.revision, maxOutboxId, now)
            return metadata
        } catch (e: BackupException) {
            preferences.setDirty(userId, true)
            if (e.kind == BackupErrorKind.CONFLICT) {
                // A lost response can look like a conflict. Same bytes means our upload won.
                if (!e.cloudSha256.isNullOrBlank() && e.cloudSha256.equals(sha, ignoreCase = true)) {
                    val metadata = api.metadata()
                    if (metadata != null) {
                        markUploadSuccess(userId, metadata.revision, maxOutboxId, now)
                        return metadata
                    }
                }
                preferences.setConflict(userId, true)
                dataSource.upsertQueueState(
                    uploadQueue.copy(
                        status = SyncQueueStatus.CONFLICT,
                        attempts = uploadQueue.attempts + 1,
                        lastError = e.message,
                        updatedAtMillis = now,
                    )
                )
                scheduler.cancelAll()
                refreshLocalState()
                throw e
            }
            val attempts = uploadQueue.attempts + 1
            val retryable = e.kind == BackupErrorKind.OFFLINE ||
                e.kind == BackupErrorKind.RATE_LIMITED ||
                e.kind == BackupErrorKind.SERVER ||
                e.kind == BackupErrorKind.UNKNOWN
            val status = if (e.kind == BackupErrorKind.SESSION_EXPIRED) {
                SyncQueueStatus.SESSION_EXPIRED
            } else {
                SyncQueueStatus.RETRY
            }
            val nextAttemptAt = if (retryable) {
                now + SyncBackoff.delayMillis(attempts)
            } else {
                uploadQueue.nextAttemptAtMillis
            }
            dataSource.upsertQueueState(
                uploadQueue.copy(
                    status = status,
                    attempts = attempts,
                    nextAttemptAtMillis = nextAttemptAt,
                    lastError = e.message,
                    updatedAtMillis = now,
                )
            )
            if (e.kind == BackupErrorKind.SESSION_EXPIRED) {
                scheduler.cancelAll()
            }
            throw e
        }
    }

    private suspend fun markUploadSuccess(
        userId: String,
        revision: Int,
        maxOutboxId: Long?,
        now: Long,
    ) {
        preferences.setLastRevision(userId, revision)
        preferences.setLastBackupAt(userId, now)
        preferences.setConflict(userId, false)
        if (maxOutboxId != null) {
            dataSource.drainOutboxUpTo(maxOutboxId)
        }
        dataSource.clearQueueState()
        // The uploaded snapshot already carries the deletions. Drop old tombstones.
        dataSource.pruneTombstones(now - TOMBSTONE_RETENTION_MILLIS)
        val remaining = dataSource.pendingOutboxCount()
        if (remaining > 0) {
            preferences.setDirty(userId, true)
            ensureQueue(userId, preferences.lastRevision(userId), now)
            scheduler.schedulePending(userId, WorkManagerBackupScheduler.DEFAULT_PENDING_DELAY_MILLIS)
        } else {
            preferences.setDirty(userId, false)
            scheduler.cancelPending(userId)
        }
        refreshLocalState()
    }

    override suspend fun deleteCloudCopy() {
        val current = requireSession()
        api.delete()
        preferences.setLastRevision(current.userId, 0)
        preferences.setConflict(current.userId, false)
        preferences.setDirty(current.userId, false)
        dataSource.clearQueueState()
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
            val counts = dataSource.replaceSnapshot(payload.tables, payload.tombstones)
            preferences.setLastRevision(userId, download.revision)
            preferences.setLastBackupAt(userId, clock())
            preferences.setDirty(userId, false)
            preferences.setConflict(userId, false)
            preferences.setEnabled(userId, false)
            dataSource.setCaptureEnabled(false)
            dataSource.clearSyncState()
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
        if (preferences.isConflict(userId)) {
            refreshLocalState()
            return
        }
        val queued = dataSource.queueState()
        if (queued != null && queued.userId != userId) {
            dataSource.clearSyncState()
            dataSource.setCaptureEnabled(false)
        }
        ensureQueue(userId, preferences.lastRevision(userId), clock())
        scheduler.schedulePending(userId, WorkManagerBackupScheduler.DEFAULT_PENDING_DELAY_MILLIS)
        scheduler.scheduleDaily(userId)
        refreshLocalState()
    }

    override suspend fun runScheduledUpload(): BackupRunOutcome {
        val current = tokenStore.session.value
        if (current == null) {
            scheduler.cancelAll()
            dataSource.setCaptureEnabled(false)
            dataSource.clearSyncState()
            refreshLocalState()
            return BackupRunOutcome.SKIPPED_SIGNED_OUT
        }
        val userId = current.userId
        if (!preferences.isEnabled(userId)) {
            scheduler.cancelAll()
            dataSource.setCaptureEnabled(false)
            refreshLocalState()
            return BackupRunOutcome.SKIPPED_OFF
        }
        if (preferences.isRestoring(userId)) return BackupRunOutcome.SKIPPED_RESTORING
        if (preferences.isConflict(userId)) return BackupRunOutcome.CONFLICT
        val queued = dataSource.queueState()
        if (queued != null && queued.userId != userId) {
            scheduler.cancelAll()
            dataSource.setCaptureEnabled(false)
            dataSource.clearSyncState()
            refreshLocalState()
            return BackupRunOutcome.SKIPPED_OFF
        }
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
        runBlocking {
            dataSource.setCaptureEnabled(false)
            dataSource.clearSyncState()
        }
        refreshLocalState()
    }

    override suspend fun pendingOutboxCount(): Int = dataSource.pendingOutboxCount()

    override suspend fun syncQueueState(): SyncQueueState? = dataSource.queueState()

    override suspend fun exportSnapshot(): ByteArray {
        val now = clock()
        return BackupPayloadCodec.encode(
            tables = dataSource.exportTables(),
            createdAt = Instant.ofEpochMilli(now).toString(),
            appVersion = appVersion,
            tombstones = dataSource.exportTombstones(),
        )
    }

    override suspend fun importSnapshot(raw: ByteArray): BackupRestoreResult {
        val payload = BackupPayloadCodec.decodeAndValidate(raw)
        val userId = tokenStore.session.value?.userId
        scheduler.cancelAll()
        if (userId != null) {
            preferences.setRestoring(userId, true)
            refreshLocalState()
        }
        try {
            val counts = dataSource.replaceSnapshot(payload.tables, payload.tombstones)
            if (userId != null) {
                preferences.setEnabled(userId, false)
                preferences.setConflict(userId, false)
                preferences.setDirty(userId, false)
            }
            dataSource.setCaptureEnabled(false)
            dataSource.clearSyncState()
            onAfterRestore()
            return BackupRestoreResult(revision = 0, counts = counts)
        } finally {
            if (userId != null) {
                preferences.setRestoring(userId, false)
                refreshLocalState()
            }
        }
    }
}

private object BackupsDisabledScheduler : BackupWorkScheduler {
    override fun schedulePending(userId: String, delayMillis: Long) = Unit
    override fun scheduleDaily(userId: String) = Unit
    override fun cancelPending(userId: String) = Unit
    override fun cancelAll() = Unit
}
