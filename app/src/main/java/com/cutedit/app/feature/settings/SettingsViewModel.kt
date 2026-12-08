package com.cutedit.app.feature.settings

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cutedit.app.core.common.StorageSnapshot
import com.cutedit.app.core.common.clearAppCache
import com.cutedit.app.core.common.readStorageSnapshot
import com.cutedit.app.domain.model.AppSettings
import com.cutedit.app.domain.model.ExportQuality
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.model.ProjectAspect
import com.cutedit.app.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val isLoading: Boolean = true,
    val storage: StorageSnapshot = StorageSnapshot(),
    val isMeasuringStorage: Boolean = true,
    val message: String? = null,
)

private data class StorageState(
    val snapshot: StorageSnapshot = StorageSnapshot(),
    val measuring: Boolean = true,
    val message: String? = null,
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val application: Application,
) : ViewModel() {

    private val storage = MutableStateFlow(StorageState())

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        storage,
    ) { settings, storageState ->
        SettingsUiState(
            settings = settings,
            isLoading = false,
            storage = storageState.snapshot,
            isMeasuringStorage = storageState.measuring,
            message = storageState.message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    init {
        refreshStorage()
    }

    fun setKeepScreenOn(enabled: Boolean) = update { it.copy(keepScreenOn = enabled) }

    fun setAutoSave(enabled: Boolean) = update { it.copy(autoSave = enabled) }

    fun setShowClipBadges(enabled: Boolean) = update { it.copy(showClipBadges = enabled) }

    fun setDefaultResolution(resolution: ExportResolution) = update {
        it.copy(defaultResolution = resolution)
    }

    fun setDefaultFps(fps: Int) = update { it.copy(defaultFps = if (fps >= 60) 60 else 30) }

    fun setDefaultQuality(quality: ExportQuality) = update { it.copy(defaultQuality = quality) }

    fun setDefaultAspect(aspect: ProjectAspect) = update { it.copy(defaultAspect = aspect) }

    fun refreshStorage() {
        viewModelScope.launch {
            storage.value = storage.value.copy(measuring = true)
            val snapshot = withContext(Dispatchers.IO) { readStorageSnapshot(application) }
            storage.value = storage.value.copy(snapshot = snapshot, measuring = false)
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) { clearAppCache(application) }
            val snapshot = withContext(Dispatchers.IO) { readStorageSnapshot(application) }
            storage.value = StorageState(
                snapshot = snapshot,
                measuring = false,
                message = if (freed > 0) {
                    "Cleared ${com.cutedit.app.core.common.formatBytes(freed)} of cache. Your projects and media were not touched."
                } else {
                    "Cache is already empty. Your projects and media were not touched."
                },
            )
        }
    }

    fun dismissMessage() {
        storage.value = storage.value.copy(message = null)
    }

    /** Keeps the first-run intro dismissed; everything else returns to defaults. */
    fun resetPreferences() = update {
        AppSettings(hasCompletedOnboarding = it.hasCompletedOnboarding)
    }

    private fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }
}
