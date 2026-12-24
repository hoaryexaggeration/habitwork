package com.habitwork.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusPresetDao {
    @Query("SELECT * FROM focus_presets ORDER BY createdAtEpochMillis DESC, id DESC")
    fun observeAll(): Flow<List<FocusPresetEntity>>

    @Query("SELECT * FROM focus_presets ORDER BY createdAtEpochMillis DESC, id DESC")
    suspend fun allSnapshot(): List<FocusPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(preset: FocusPresetEntity): Long

    @Query("DELETE FROM focus_presets WHERE id = :id")
    suspend fun delete(id: Long)
}
