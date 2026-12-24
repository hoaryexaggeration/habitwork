package com.habitwork.app.domain.usecase.focus

import com.habitwork.app.domain.focus.FocusPreset
import com.habitwork.app.domain.focus.FocusSessionConfig
import com.habitwork.app.domain.repository.FocusPresetRepository

class SaveFocusPresetUseCase(
    private val repository: FocusPresetRepository,
) {
    suspend operator fun invoke(title: String, config: FocusSessionConfig): FocusPreset {
        require(title.isNotBlank()) { "Preset name is required" }
        return repository.save(title.trim(), config)
    }
}

class DeleteFocusPresetUseCase(
    private val repository: FocusPresetRepository,
) {
    suspend operator fun invoke(presetId: String) {
        repository.delete(presetId)
    }
}