package com.habitwork.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startedAtEpochMillis DESC, id DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startedAtEpochMillis DESC, id DESC")
    suspend fun allSnapshot(): List<FocusSessionEntity>

    @Query(
        "SELECT * FROM focus_sessions " +
            "WHERE status IN ('RUNNING', 'PAUSED') " +
            "ORDER BY startedAtEpochMillis DESC, id DESC LIMIT 1"
    )
    fun observeActive(): Flow<FocusSessionEntity?>

    @Query(
        "SELECT * FROM focus_sessions " +
            "WHERE status IN ('RUNNING', 'PAUSED') " +
            "ORDER BY startedAtEpochMillis DESC, id DESC LIMIT 1"
    )
    suspend fun activeSnapshot(): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions WHERE id = :id")
    suspend fun byId(id: Long): FocusSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: FocusSessionEntity): Long

    @Update
    suspend fun update(session: FocusSessionEntity)

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun delete(id: Long)
}
