package com.habitwork.app.domain.backup

enum class BackupErrorKind {
    OFFLINE,
    SESSION_EXPIRED,
    RATE_LIMITED,
    TOO_LARGE,
    INVALID,
    CONFLICT,
    IDEMPOTENCY_CONFLICT,
    NOT_FOUND,
    SERVER,
    UNKNOWN,
}

/** User-facing backup failure with a stable kind for screen states. */
class BackupException(
    val kind: BackupErrorKind,
    message: String,
    val retryAfterSeconds: Int? = null,
    val cloudSha256: String? = null,
) : Exception(message)

data class BackupMetadata(
    val revision: Int,
    val schemaVersion: Int,
    val appVersion: String?,
    val sizeBytes: Int,
    val updatedAt: String,
    val deviceLabel: String?,
)

data class BackupLocalState(
    val userId: String,
    val enabled: Boolean = false,
    val lastRevision: Int = 0,
    val lastBackupAtMillis: Long? = null,
    val dirty: Boolean = false,
    val conflict: Boolean = false,
    val restoring: Boolean = false,
)

data class BackupDownload(
    val payload: ByteArray,
    val revision: Int,
    val sha256: String,
    val updatedAt: String,
    val deviceLabel: String?,
)

data class BackupTombstone(
    val tableName: String,
    val rowKey: String,
    val deletedAtEpochMillis: Long,
)

enum class SyncQueueStatus {
    PENDING,
    RETRY,
    CONFLICT,
    SESSION_EXPIRED,
}

/** Durable upload job state. One queue row per phone. */
data class SyncQueueState(
    val userId: String,
    val idempotencyKey: String,
    val baseRevision: Int,
    val attempts: Int = 0,
    val nextAttemptAtMillis: Long = 0L,
    val lastError: String? = null,
    val status: SyncQueueStatus = SyncQueueStatus.PENDING,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

/** Exponential retry delay for failed sync uploads. */
object SyncBackoff {
    const val BASE_DELAY_MILLIS = 15_000L
    const val MAX_DELAY_MILLIS = 300_000L

    fun delayMillis(attempt: Int): Long {
        var delay = BASE_DELAY_MILLIS
        repeat((attempt - 1).coerceAtLeast(0)) {
            delay = (delay * 2).coerceAtMost(MAX_DELAY_MILLIS)
        }
        return delay
    }
}

data class BackupRestoreResult(
    val revision: Int,
    val counts: Map<String, Int>,
)

enum class BackupRunOutcome {
    SUCCESS,
    SKIPPED_OFF,
    SKIPPED_SIGNED_OUT,
    SKIPPED_RESTORING,
    CONFLICT,
    SESSION_EXPIRED,
    RETRY,
}
