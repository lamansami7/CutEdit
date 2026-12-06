package com.cutedit.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cutedit.app.domain.model.ProjectSummary
import com.cutedit.app.domain.repository.ProjectRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val projects: List<ProjectSummary> = emptyList(),
    val query: String = "",
    val filteredProjects: List<ProjectSummary> = emptyList(),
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
)

class HomeViewModel(private val repository: ProjectRepository) : ViewModel() {

    private val query = MutableStateFlow("")
    private val transient = MutableStateFlow(HomeTransientState())

    private val projects = repository.observeProjects().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val uiState: StateFlow<HomeUiState> = combine(projects, query, transient) { list, search, state ->
        val filtered = if (search.isBlank()) {
            list
        } else {
            list.filter { it.name.contains(search.trim(), ignoreCase = true) }
        }
        HomeUiState(
            isLoading = false,
            projects = list,
            query = search,
            filteredProjects = filtered,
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
