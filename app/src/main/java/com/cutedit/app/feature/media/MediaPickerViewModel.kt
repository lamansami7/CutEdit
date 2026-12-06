package com.cutedit.app.feature.media

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cutedit.app.core.common.newId
import com.cutedit.app.domain.model.AppSettings
import com.cutedit.app.domain.model.DeviceMedia
import com.cutedit.app.domain.model.ExportSettings
import com.cutedit.app.domain.model.MediaAsset
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.ProjectAspect
import com.cutedit.app.domain.repository.MediaRepository
import com.cutedit.app.domain.repository.ProjectRepository
import com.cutedit.app.domain.repository.SettingsRepository
import com.cutedit.app.domain.timeline.TimelineCalculator
import com.cutedit.app.domain.usecase.EditProjectUseCases
import com.cutedit.app.domain.usecase.ProjectFactory
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SelectedMedia(
    val uri: String,
    val displayName: String,
    val isVideo: Boolean,
    val durationMs: Long,
    val width: Int,
    val height: Int,
) {
    val timelineDurationMs: Long
        get() = if (isVideo && durationMs > 0) durationMs else TimelineCalculator.DEFAULT_IMAGE_DURATION_MS
}

data class MediaPickerUiState(
    val isLoadingProject: Boolean = false,
    val isLoadingLibrary: Boolean = true,
    val hasPermission: Boolean = false,
    val videos: List<DeviceMedia> = emptyList(),
    val photos: List<DeviceMedia> = emptyList(),
    val tab: Int = 0,
    val selected: List<SelectedMedia> = emptyList(),
    val isAddingPicked: Boolean = false,
    val isImporting: Boolean = false,
    val importLabel: String = "",
    val error: String? = null,
    val notice: String? = null,
    val projectName: String = "",
    val isAddMode: Boolean = false,
    val doneProjectId: String? = null,
    val partialFailure: String? = null,
) {
    val selectedDurationMs: Long get() = selected.sumOf { it.timelineDurationMs }
    val canImport: Boolean
        get() = selected.isNotEmpty() && !isImporting && !isAddingPicked && !isLoadingProject
}

class MediaPickerViewModel(
    private val existingProjectId: String?,
    private val projectRepository: ProjectRepository,
    private val mediaRepository: MediaRepository,
    private val settingsRepository: SettingsRepository,
    private val editUseCases: EditProjectUseCases,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MediaPickerUiState(
            isAddMode = existingProjectId != null,
            isLoadingProject = existingProjectId != null,
        ),
    )
    val uiState: StateFlow<MediaPickerUiState> = _uiState.asStateFlow()

    private var baseProject: Project? = null
    private var permissionRefreshRequested = false

    init {
        if (existingProjectId != null) {
            viewModelScope.launch {
                val project = runCatching { projectRepository.getProject(existingProjectId) }.getOrNull()
                baseProject = project
                _uiState.update {
                    it.copy(
                        isLoadingProject = false,
                        projectName = project?.name ?: "",
                        error = if (project == null) "This project could not be opened." else it.error,
                    )
                }
            }
        }
    }

    fun refreshLibrary(canRead: Boolean) {
        permissionRefreshRequested = true
        if (!canRead) {
            _uiState.update { it.copy(hasPermission = false, isLoadingLibrary = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(hasPermission = true, isLoadingLibrary = true) }
            val (videos, photos) = coroutineScope {
                val videoDeferred = async { runCatching { mediaRepository.queryVideos() }.getOrDefault(emptyList()) }
                val photoDeferred = async { runCatching { mediaRepository.queryImages() }.getOrDefault(emptyList()) }
                videoDeferred.await() to photoDeferred.await()
            }
            _uiState.update {
                it.copy(
                    videos = videos,
                    photos = photos,
                    isLoadingLibrary = false,
                )
            }
        }
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(tab = index.coerceIn(0, 1)) }
    }

    fun toggleSelection(media: DeviceMedia) {
        val selected = _uiState.value.selected
        val existing = selected.firstOrNull { it.uri == media.uri }
        if (existing != null) {
            _uiState.update { state -> state.copy(selected = state.selected.filterNot { it.uri == media.uri }) }
            return
        }
        if (selected.size >= MAX_SELECTION) {
            _uiState.update { it.copy(error = "You can add up to $MAX_SELECTION items at once.") }
            return
        }
        val item = SelectedMedia(
            uri = media.uri,
            displayName = media.displayName,
            isVideo = media.isVideo,
            durationMs = media.durationMs,
            width = media.width,
            height = media.height,
        )
        _uiState.update { state -> state.copy(selected = state.selected + item, error = null) }
    }

    fun addPickedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAddingPicked = true, error = null) }
            val additions = mutableListOf<SelectedMedia>()
            val failures = mutableListOf<String>()
            uris.take(MAX_SELECTION).forEach { uri ->
                val probe = runCatching { mediaRepository.probe(uri) }.getOrNull()
                if (probe == null || probe.kind == com.cutedit.app.domain.model.MediaKind.AUDIO) {
                    failures += probe?.displayName ?: "One picked file"
                    return@forEach
                }
                val key = uri.toString()
                if (_uiState.value.selected.any { it.uri == key } || additions.any { it.uri == key }) return@forEach
                additions += SelectedMedia(
                    uri = key,
                    displayName = probe.displayName,
                    isVideo = probe.kind == com.cutedit.app.domain.model.MediaKind.VIDEO,
                    durationMs = probe.durationMs,
                    width = probe.width,
                    height = probe.height,
                )
            }
            val available = (MAX_SELECTION - _uiState.value.selected.size).coerceAtLeast(0)
            _uiState.update {
                it.copy(
                    selected = it.selected + additions.take(available),
                    isAddingPicked = false,
                    error = if (failures.isNotEmpty()) {
                        "Couldn't read: ${failures.distinct().joinToString(", ").take(120)}"
                    } else null,
                )
            }
        }
    }

    fun removeSelection(uri: String) {
        _uiState.update { state -> state.copy(selected = state.selected.filterNot { it.uri == uri }) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selected = emptyList()) }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(notice = null) }
    }

    fun consumeNavigation() {
        _uiState.update { it.copy(doneProjectId = null, partialFailure = null) }
    }

    fun startImport() {
        val state = _uiState.value
        if (state.isImporting || state.selected.isEmpty()) return
        if (state.isLoadingProject) {
            _uiState.update { it.copy(error = "This project is still opening. Try again in a moment.") }
            return
        }
        if (existingProjectId != null && baseProject == null) {
            _uiState.update {
                it.copy(error = "This project could not be opened, so new media was not imported.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isImporting = true, importLabel = "Preparing project…", error = null)
            }
            try {
                val settings = runCatching { settingsRepository.settings.first() }
                    .getOrDefault(AppSettings())
                // Import into the id that will actually own the project row. Using a different
                // placeholder id would orphan the copied media folder when the project is deleted.
                val targetProjectId = baseProject?.id ?: newId()
                val imported = mutableListOf<MediaAsset>()
                val failures = mutableListOf<String>()
                state.selected.forEachIndexed { index, item ->
                    _uiState.update {
                        it.copy(importLabel = "Importing ${index + 1} of ${state.selected.size}…")
                    }
                    mediaRepository.importVisualMedia(Uri.parse(item.uri), targetProjectId)
                        .onSuccess { imported += it }
                        .onFailure { failures += item.displayName }
                }
                if (imported.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            error = "No media could be imported. " +
                                "Check the files are still available and try again.",
                        )
                    }
                    return@launch
                }
                val projectId = if (baseProject == null) {
                    val aspect = if (imported.first().height > imported.first().width) {
                        ProjectAspect.PORTRAIT_9_16
                    } else {
                        ProjectAspect.LANDSCAPE_16_9
                    }
                    val clips = imported.map { asset ->
                        TimelineCalculator.clipForAsset(asset.id, asset.kind, asset.durationMs, newId())
                    }
                    val project = ProjectFactory.empty(
                        name = ProjectFactory.defaultName(),
                        aspect = aspect,
                        exportSettings = ExportSettings(
                            resolution = settings.defaultResolution,
                            fps = settings.defaultFps,
                        ),
                    ).copy(id = targetProjectId, assets = imported, clips = clips)
                    projectRepository.createProject(project)
                    project.id
                } else {
                    val current = baseProject ?: throw IOException("Project is no longer available.")
                    val updated = editUseCases.addAssets(current, imported)
                    projectRepository.saveProject(updated)
                    baseProject = updated
                    current.id
                }
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        importLabel = "",
                        doneProjectId = projectId,
                        partialFailure = if (failures.isNotEmpty()) {
                            "${failures.size} file${if (failures.size == 1) "" else "s"} couldn't be read and " +
                                "will be skipped."
                        } else null,
                    )
                }
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        error = error.message ?: "The import failed. Please try again.",
                    )
                }
            }
        }
    }

    fun canReadLibrary(): Boolean = permissionRefreshRequested

    private companion object {
        const val MAX_SELECTION = 30
    }
}
