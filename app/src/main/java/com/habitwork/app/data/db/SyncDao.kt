package com.habitwork.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncDao {
    @Query("SELECT COUNT(*) FROM sync_outbox")
    suspend fun outboxCount(): Int

    @Query("SELECT COUNT(*) FROM sync_outbox")
    fun observeOutboxCount(): Flow<Int>

    @Query("SELECT * FROM sync_outbox ORDER BY id ASC LIMIT :limit")
    suspend fun outboxBatch(limit: Int): List<SyncOutboxEntity>

    @Query("SELECT MAX(id) FROM sync_outbox")
    suspend fun maxOutboxId(): Long?

    @Query("DELETE FROM sync_outbox WHERE id <= :maxId")
    suspend fun deleteOutboxUpTo(maxId: Long)

    @Query("DELETE FROM sync_outbox")
    suspend fun clearOutbox()

    @Insert
    suspend fun insertOutbox(event: SyncOutboxEntity): Long

    @Query("SELECT * FROM sync_queue WHERE id = 1")
    suspend fun queue(): SyncQueueEntity?

    @Query("SELECT * FROM sync_queue WHERE id = 1")
    fun observeQueue(): Flow<SyncQueueEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQueue(queue: SyncQueueEntity)

    @Query("DELETE FROM sync_queue")
    suspend fun clearQueue()

    @Query("SELECT * FROM sync_tombstones ORDER BY deletedAtEpochMillis ASC")
    suspend fun tombstones(): List<SyncTombstoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTombstones(tombstones: List<SyncTombstoneEntity>)

    @Query("DELETE FROM sync_tombstones")
    suspend fun clearTombstones()

    @Query("DELETE FROM sync_tombstones WHERE deletedAtEpochMillis < :cutoff")
    suspend fun pruneTombstones(cutoff: Long)

    @Query("SELECT * FROM sync_control WHERE id = 1")
    suspend fun control(): SyncControlEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertControl(control: SyncControlEntity)
}
