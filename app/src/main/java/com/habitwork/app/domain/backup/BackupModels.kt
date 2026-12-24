package com.habitwork.app.domain.backup

enum class BackupErrorKind {
    OFFLINE,
    SESSION_EXPIRED,
    RATE_LIMITED,
    TOO_LARGE,
    INVALID,
    CONFLICT,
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
