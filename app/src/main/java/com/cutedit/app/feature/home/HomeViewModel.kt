package com.cutedit.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cutedit.app.domain.model.ProjectSummary
import com.cutedit.app.domain.repository.ProjectRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ProjectSort(val label: String) {
    RECENT("Recent"),
    NAME("Name"),
    LONGEST("Longest"),
}

enum class ProjectLayout { GRID, LIST }

data class HomeUiState(
    val isLoading: Boolean = true,
    val projects: List<ProjectSummary> = emptyList(),
    val query: String = "",
    val filteredProjects: List<ProjectSummary> = emptyList(),
    val sort: ProjectSort = ProjectSort.RECENT,
    val layout: ProjectLayout = ProjectLayout.GRID,
    val busyProjectId: String? = null,
    val errorMessage: String? = null,
    val renameTarget: ProjectSummary? = null,
    val deleteTarget: ProjectSummary? = null,
)

private data class HomeTransientState(
    val busyProjectId: String? = null,
    val errorMessage: String? = null,
    val renameTarget: ProjectSummary? = null,
    val deleteTarget: ProjectSummary? = null,
    val sort: ProjectSort = ProjectSort.RECENT,
    val layout: ProjectLayout = ProjectLayout.GRID,
)

class HomeViewModel(private val repository: ProjectRepository) : ViewModel() {

    private val query = MutableStateFlow("")
    private val transient = MutableStateFlow(HomeTransientState())

    // `null` means "the database has not answered yet". Using an empty list as the first
    // value made a cold start on a device with drafts flash "No drafts yet" for a frame.
    private val projects: StateFlow<List<ProjectSummary>?> = repository.observeProjects()
        .map<List<ProjectSummary>, List<ProjectSummary>?> { it }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    val uiState: StateFlow<HomeUiState> = combine(projects, query, transient) { loaded, search, state ->
        val list = loaded.orEmpty()
        val filtered = if (search.isBlank()) {
            list
        } else {
            list.filter { it.name.contains(search.trim(), ignoreCase = true) }
        }
        val sorted = when (state.sort) {
            ProjectSort.RECENT -> filtered.sortedByDescending { it.updatedAt }
            ProjectSort.NAME -> filtered.sortedBy { it.name.lowercase() }
            ProjectSort.LONGEST -> filtered.sortedByDescending { it.durationMs }
        }
        HomeUiState(
            isLoading = loaded == null,
            projects = list,
            query = search,
            filteredProjects = sorted,
            sort = state.sort,
            layout = state.layout,
            busyProjectId = state.busyProjectId,
            errorMessage = state.errorMessage,
            renameTarget = state.renameTarget,
            deleteTarget = state.deleteTarget,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun setQuery(value: String) {
        query.value = value.take(60)
    }

    fun setSort(value: ProjectSort) {
        transient.value = transient.value.copy(sort = value)
    }

    fun setLayout(value: ProjectLayout) {
        transient.value = transient.value.copy(layout = value)
    }

    fun dismissError() {
        transient.value = transient.value.copy(errorMessage = null)
    }

    fun requestRename(project: ProjectSummary) {
        transient.value = transient.value.copy(renameTarget = project)
    }

    fun requestDelete(project: ProjectSummary) {
        transient.value = transient.value.copy(deleteTarget = project)
    }

    fun dismissDialogs() {
        transient.value = transient.value.copy(renameTarget = null, deleteTarget = null)
    }

    fun confirmRename(name: String) {
        val target = transient.value.renameTarget ?: return
        transient.value = transient.value.copy(renameTarget = null, busyProjectId = target.id)
        viewModelScope.launch {
            runCatching { repository.renameProject(target.id, name) }
                .onFailure { error ->
                    transient.value = transient.value.copy(
                        busyProjectId = null,
                        errorMessage = error.message ?: "Could not rename the project.",
                    )
                }
                .onSuccess { transient.value = transient.value.copy(busyProjectId = null) }
        }
    }

    fun confirmDelete() {
        val target = transient.value.deleteTarget ?: return
        transient.value = transient.value.copy(deleteTarget = null, busyProjectId = target.id)
        viewModelScope.launch {
            runCatching { repository.deleteProject(target.id) }
                .onFailure { error ->
                    transient.value = transient.value.copy(
                        busyProjectId = null,
                        errorMessage = error.message ?: "Could not delete the project.",
                    )
                }
                .onSuccess { transient.value = transient.value.copy(busyProjectId = null) }
        }
    }

    fun duplicate(project: ProjectSummary) {
        if (transient.value.busyProjectId != null) return
        transient.value = transient.value.copy(busyProjectId = project.id, errorMessage = null)
        viewModelScope.launch {
            runCatching { repository.duplicateProject(project.id) }
                .onFailure { error ->
                    transient.value = transient.value.copy(
                        busyProjectId = null,
                        errorMessage = error.message ?: "Could not duplicate the project.",
                    )
                }
                .onSuccess {
                    transient.value = transient.value.copy(busyProjectId = null)
                }
        }
    }
}
