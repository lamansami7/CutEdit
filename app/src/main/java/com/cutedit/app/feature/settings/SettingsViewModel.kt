package com.cutedit.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cutedit.app.domain.model.AppSettings
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val isLoading: Boolean = true,
)

class SettingsViewModel(private val settingsRepository: SettingsRepository) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = settingsRepository.settings
        .map { SettingsUiState(settings = it, isLoading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState(),
        )

    fun setKeepScreenOn(enabled: Boolean) = update { it.copy(keepScreenOn = enabled) }

    fun setAutoSave(enabled: Boolean) = update { it.copy(autoSave = enabled) }

    fun setShowClipBadges(enabled: Boolean) = update { it.copy(showClipBadges = enabled) }

    fun setDefaultResolution(resolution: ExportResolution) = update {
        it.copy(defaultResolution = resolution)
    }

    fun setDefaultFps(fps: Int) = update { it.copy(defaultFps = if (fps >= 60) 60 else 30) }

    private fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }
}
