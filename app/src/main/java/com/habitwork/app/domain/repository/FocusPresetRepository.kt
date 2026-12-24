package com.habitwork.app.domain.repository

import com.habitwork.app.domain.focus.FocusPreset
import com.habitwork.app.domain.focus.FocusSessionConfig
import kotlinx.coroutines.flow.Flow

interface FocusPresetRepository {
    fun observeAll(): Flow<List<FocusPreset>>
    suspend fun save(title: String, config: FocusSessionConfig): FocusPreset
    suspend fun delete(savedPresetId: String)
}
