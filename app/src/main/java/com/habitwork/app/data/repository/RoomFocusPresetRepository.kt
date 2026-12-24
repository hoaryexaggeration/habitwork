package com.habitwork.app.data.repository

import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.FocusPresetEntity
import com.habitwork.app.domain.focus.FocusPreset
import com.habitwork.app.domain.focus.FocusSessionConfig
import com.habitwork.app.domain.focus.toFocusPreset
import com.habitwork.app.domain.repository.FocusPresetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomFocusPresetRepository(private val db: AppDatabase) : FocusPresetRepository {
    private val dao = db.focusPresetDao()

    override fun observeAll(): Flow<List<FocusPreset>> =
        dao.observeAll().map { rows -> rows.map { it.toFocusPreset() } }

    override suspend fun save(title: String, config: FocusSessionConfig): FocusPreset {
        val entity = FocusPresetEntity(
            title = title,
            kind = config.kind,
            focusSeconds = config.focusSeconds,
            breakSeconds = config.breakSeconds,
            rounds = config.rounds,
        )
        val id = dao.insert(entity)
        return entity.copy(id = id).toFocusPreset()
    }

    override suspend fun delete(savedPresetId: String) {
        val id = savedPresetId.removePrefix("saved_").toLongOrNull() ?: return
        dao.delete(id)
    }
}