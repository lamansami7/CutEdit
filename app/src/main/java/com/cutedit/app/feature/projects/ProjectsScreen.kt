package com.cutedit.app.feature.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.ChipPill
import com.cutedit.app.core.designsystem.CutEditSearchField
import com.cutedit.app.core.designsystem.CutEditSnackbarHost
import com.cutedit.app.core.designsystem.CutEditTopBar
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.EmptyState
import com.cutedit.app.core.designsystem.HairlineSoft
import com.cutedit.app.core.designsystem.IconAction
import com.cutedit.app.core.designsystem.SurfaceOne
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SignalSoft
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.feature.home.HomeUiState
import com.cutedit.app.feature.home.HomeViewModel
import com.cutedit.app.feature.home.ProjectLayout
import com.cutedit.app.feature.home.ProjectSort
import com.cutedit.app.domain.model.ProjectSummary

@Composable
fun ProjectsRoute(
    viewModel: HomeViewModel,
    onOpenProject: (String) -> Unit,
    onNewProject: () -> Unit,
    searchFocusRequest: Int = 0,
    onSearchFocusHandled: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ProjectsScreen(
        state = state,
        onOpenProject = onOpenProject,
        onNewProject = onNewProject,
        searchFocusRequest = searchFocusRequest,
        onSearchFocusHandled = onSearchFocusHandled,
        onQueryChange = viewModel::setQuery,
        onSort = viewModel::setSort,
        onLayout = viewModel::setLayout,
        onRequestRename = viewModel::requestRename,
        onRequestDelete = viewModel::requestDelete,
        onConfirmRename = viewModel::confirmRename,
        onConfirmDelete = viewModel::confirmDelete,
        onDuplicate = viewModel::duplicate,
        onDismissDialogs = viewModel::dismissDialogs,
        onDismissError = viewModel::dismissError,
    )
}

@Composable
private fun ProjectsScreen(
    state: HomeUiState,
    onOpenProject: (String) -> Unit,
    onNewProject: () -> Unit,
    searchFocusRequest: Int,
    onSearchFocusHandled: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSort: (ProjectSort) -> Unit,
    onLayout: (ProjectLayout) -> Unit,
    onRequestRename: (com.cutedit.app.domain.model.ProjectSummary) -> Unit,
    onRequestDelete: (com.cutedit.app.domain.model.ProjectSummary) -> Unit,
    onConfirmRename: (String) -> Unit,
    onConfirmDelete: () -> Unit,
    onDuplicate: (com.cutedit.app.domain.model.ProjectSummary) -> Unit,
    onDismissDialogs: () -> Unit,
    onDismissError: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(searchFocusRequest, state.isLoading) {
        if (searchFocusRequest > 0 && !state.isLoading) {
            if (state.projects.isNotEmpty()) searchFocusRequester.requestFocus()
            onSearchFocusHandled()
        }
    }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissError()
        }
    }

    Scaffold(
        containerColor = Ink,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { CutEditSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            CutEditTopBar(
                title = "Projects",
                subtitle = "${state.projects.size} draft${if (state.projects.size == 1) "" else "s"} · stored on this device",
                actions = {
                    IconAction(
                        icon = if (state.layout == ProjectLayout.GRID) CutIcons.List else CutIcons.Grid,
                        contentDescription = if (state.layout == ProjectLayout.GRID) {
                            "Switch to list view"
                        } else {
                            "Switch to grid view"
                        },
                        onClick = {
                            onLayout(
                                if (state.layout == ProjectLayout.GRID) ProjectLayout.LIST else ProjectLayout.GRID,
                            )
                        },
                    )
                    IconAction(
                        icon = Icons.Filled.Add,
                        contentDescription = "New project",
                        onClick = onNewProject,
                        tint = Signal,
                    )
                },
            )

            if (state.projects.isNotEmpty()) {
                ProjectLibrarySummary(state.projects)
                Spacer(Modifier.height(10.dp))
                CutEditSearchField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    placeholder = "Search projects",
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .focusRequester(searchFocusRequester),
                )
                Spacer(Modifier.height(9.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "SORT",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        modifier = Modifier.padding(end = 2.dp),
                    )
                    ProjectSort.entries.forEach { sort ->
                        ChipPill(
                            label = sort.label,
                            selected = state.sort == sort,
                            onClick = { onSort(sort) },
                        )
                    }
                }
                Spacer(Modifier.height(9.dp))
            }

            when {
                state.isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Signal, strokeWidth = 2.5.dp)
                }

                state.projects.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = CutIcons.Movie,
                        title = "No drafts yet",
                        message = "Import a clip and CutEdit will keep every edit on this device, " +
                            "ready when you come back.",
                        actionLabel = "Start a project",
                        onAction = onNewProject,
                    )
                }

                state.filteredProjects.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = CutIcons.List,
                        title = "No matches",
                        message = "No project matches \"${state.query}\". Try a different word.",
                        actionLabel = "Clear search",
                        onAction = { onQueryChange("") },
                    )
                }

                state.layout == ProjectLayout.GRID -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(state.filteredProjects, key = { it.id }) { project ->
                        ProjectCard(
                            project = project,
                            busy = state.busyProjectId == project.id,
                            onOpen = { onOpenProject(project.id) },
                            onRename = { onRequestRename(project) },
                            onDuplicate = { onDuplicate(project) },
                            onDelete = { onRequestDelete(project) },
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        NewProjectBanner(onClick = onNewProject)
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.filteredProjects, key = { it.id }) { project ->
                        ProjectRow(
                            project = project,
                            busy = state.busyProjectId == project.id,
                            onOpen = { onOpenProject(project.id) },
                            onRename = { onRequestRename(project) },
                            onDuplicate = { onDuplicate(project) },
                            onDelete = { onRequestDelete(project) },
                        )
                    }
                    item { NewProjectBanner(onClick = onNewProject) }
                }
            }
        }
    }

    ProjectDialogs(
        renameTarget = state.renameTarget,
        deleteTarget = state.deleteTarget,
        onConfirmRename = onConfirmRename,
        onConfirmDelete = onConfirmDelete,
        onDismiss = onDismissDialogs,
    )
}

/**
 * A compact library summary. It answers "how much have I made?" without adding a
 * separate screen: draft count, clip count and total runtime.
 */
@Composable
private fun ProjectLibrarySummary(projects: List<ProjectSummary>) {
    val clips = projects.sumOf { it.clipCount }
    val runtime = projects.sumOf { it.durationMs }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceOne)
            .border(1.dp, HairlineSoft, RoundedCornerShape(16.dp))
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SummaryStat("Drafts", "${projects.size}", Modifier.weight(1f))
        SummaryDivider()
        SummaryStat("Clips", "$clips", Modifier.weight(1f))
        SummaryDivider()
        SummaryStat("Runtime", formatTimecode(runtime), Modifier.weight(1f))
    }
}

@Composable
private fun SummaryStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 1,
        )
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
        )
    }
}

@Composable
private fun SummaryDivider() {
    Box(
        modifier = Modifier
            .height(26.dp)
            .width(1.dp)
            .background(HairlineSoft),
    )
}

/** A quiet, dashed CTA closes the library without leaving a half-empty row. */
@Composable
private fun NewProjectBanner(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .drawBehind {
                drawRoundRect(
                    color = HairlineSoft,
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(10.dp.toPx(), 8.dp.toPx()),
                        ),
                    ),
                )
            }
            .clickable(onClick = onClick)
            .testTag("new_project_tile")
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(SignalSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = null,
                tint = Signal,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Start a new project",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Text(
                "Import video or photos",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(20.dp),
        )
    }
}
