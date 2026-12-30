package com.habitwork.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Durable transactional outbox. Rows are inserted by SQLite triggers in the
 * same transaction as local changes to synced tables.
 */
@Entity(
    tableName = "sync_outbox",
    indices = [
        Index(value = ["eventId"], unique = true),
        Index("occurredAtEpochMillis"),
    ],
)
data class SyncOutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: String,
    val tableName: String,
    val rowKey: String,
    val operation: String,
    val occurredAtEpochMillis: Long,
)

/**
 * One coalesced snapshot upload job. The idempotency key stays the same for
 * every retry of that job until it succeeds or is cleared.
 */
@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey val id: Int = 1,
    val userId: String,
    val idempotencyKey: String,
    val baseRevision: Int,
    val payloadSha256: String? = null,
    val attempts: Int = 0,
    val nextAttemptAtEpochMillis: Long = 0,
    val lastError: String? = null,
    val status: String = "PENDING",
    val createdAtEpochMillis: Long = 0,
    val updatedAtEpochMillis: Long = 0,
)

/** Deletion tombstones for synced tables. */
@Entity(tableName = "sync_tombstones", primaryKeys = ["tableName", "rowKey"])
data class SyncTombstoneEntity(
    val tableName: String,
    val rowKey: String,
    val deletedAtEpochMillis: Long,
)

/** Single-row switch that enables trigger capture while sync is ON. */
@Entity(tableName = "sync_control")
data class SyncControlEntity(
    @PrimaryKey val id: Int = 1,
    val captureEnabled: Boolean = false,
)
