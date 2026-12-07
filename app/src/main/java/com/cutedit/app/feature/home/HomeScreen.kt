package com.cutedit.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.cutedit.app.core.common.formatRelativeDate
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.AmbientGlow
import com.cutedit.app.core.designsystem.ConfirmDialog
import com.cutedit.app.core.designsystem.CutEditSnackbarHost
import com.cutedit.app.core.designsystem.CutEditTextField
import com.cutedit.app.core.designsystem.CutEditWordmark
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.Danger
import com.cutedit.app.core.designsystem.EmptyState
import com.cutedit.app.core.designsystem.Hairline
import com.cutedit.app.core.designsystem.IconAction
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SurfaceOne
import com.cutedit.app.core.designsystem.SurfaceThree
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.core.designsystem.Timecode
import com.cutedit.app.domain.model.ProjectSummary
import java.io.File

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    onNewProject: () -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        onNewProject = onNewProject,
        onOpenProject = onOpenProject,
        onOpenSettings = onOpenSettings,
        onQueryChange = viewModel::setQuery,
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
fun HomeScreen(
    state: HomeUiState,
    onNewProject: () -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onQueryChange: (String) -> Unit,
    onRequestRename: (ProjectSummary) -> Unit,
    onRequestDelete: (ProjectSummary) -> Unit,
    onConfirmRename: (String) -> Unit,
    onConfirmDelete: () -> Unit,
    onDuplicate: (ProjectSummary) -> Unit,
    onDismissDialogs: () -> Unit,
    onDismissError: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissError()
        }
    }

    Scaffold(
        containerColor = Ink,
        snackbarHost = { CutEditSnackbarHost(snackbarHostState) },
    ) { padding ->
        AmbientGlow(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                HomeHeader(onOpenSettings = onOpenSettings)

                if (state.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 60.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = Signal, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (state.projects.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                SearchField(query = state.query, onQueryChange = onQueryChange)
                            }
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                DraftsHeader(count = state.projects.size)
                            }
                        }

                        if (state.projects.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                NewProjectTile(
                                    wide = true,
                                    onClick = onNewProject,
                                    modifier = Modifier.testTag("new_project_button"),
                                )
                            }
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp, bottom = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = "No drafts yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                    )
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = "Your edits stay on this device. Import a clip and pick up " +
                                            "right where you left off, any time.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextTertiary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(0.86f),
                                    )
                                }
                            }
                        } else {
                            if (state.query.isBlank()) {
                                item {
                                    NewProjectTile(
                                        wide = false,
                                        onClick = onNewProject,
                                        modifier = Modifier.testTag("new_project_button"),
                                    )
                                }
                            }
                            if (state.filteredProjects.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    EmptyState(
                                        icon = Icons.Filled.Search,
                                        title = "No matches",
                                        message = "No project named \"${state.query}\". Try a different search.",
                                        actionLabel = "Clear search",
                                        onAction = { onQueryChange("") },
                                    )
                                }
                            } else {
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
                            }
                        }
                    }
                }
            }
        }
    }

    val renameTarget = state.renameTarget
    if (renameTarget != null) {
        var name by remember(renameTarget.id) { mutableStateOf(renameTarget.name) }
        AlertDialog(
            onDismissRequest = onDismissDialogs,
            containerColor = SurfaceTwo,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Rename project", color = TextPrimary) },
            text = {
                CutEditTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    placeholder = "Project name",
                )
            },
            confirmButton = {
                TextButton(onClick = { onConfirmRename(name) }) {
                    Text("Save", color = Signal, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDialogs) { Text("Cancel", color = TextSecondary) }
            },
        )
    }

    state.deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Delete project?",
            message = "\"${target.name}\" and its imported media will be removed from this device. " +
                "This can't be undone.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = onConfirmDelete,
            onDismiss = onDismissDialogs,
        )
    }
}

@Composable
private fun HomeHeader(onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CutEditWordmark(modifier = Modifier.weight(1f), iconSize = 28)
        IconAction(
            icon = Icons.Filled.Settings,
            contentDescription = "Settings",
            onClick = onOpenSettings,
            modifier = Modifier.testTag("settings_button"),
            tint = TextSecondary,
            size = 38,
        )
    }
}

@Composable
private fun DraftsHeader(count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Drafts",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
        )
    }
}

/**
 * The create entry. In a full grid it is the same size as a draft card; with an
 * empty library it becomes a wide start card so the screen never looks bare.
 */
@Composable
private fun NewProjectTile(
    wide: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    if (wide) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(16f / 7f)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(Signal.copy(alpha = 0.10f), SurfaceOne),
                    ),
                )
                .dashedOutline(Hairline, 16.dp)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Signal),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Ink, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.height(11.dp))
                Text(
                    text = "New project",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Import clips and start cutting",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
        }
    } else {
        Column(modifier = modifier.clickable(onClick = onClick)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceOne)
                    .dashedOutline(Hairline, 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Signal),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Ink, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = "New project",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Start a draft",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ProjectCard(
    project: ProjectSummary,
    busy: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .clickable(onClick = onOpen)
            .testTag("project_card_${project.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceTwo),
        ) {
            val thumb = project.thumbnailPath
            if (thumb != null && File(thumb).exists()) {
                AsyncImage(
                    model = File(thumb),
                    contentDescription = "${project.name} preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(SurfaceThree),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(CutIcons.Movie, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(18.dp))
                }
            }

            // Readability scrim for the duration stamp and the overflow button.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.62f),
                        ),
                    ),
            )

            Box(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                IconAction(
                    icon = Icons.Filled.MoreVert,
                    contentDescription = "Project options",
                    onClick = { menuOpen = true },
                    container = Color.Black.copy(alpha = 0.42f),
                    tint = TextPrimary,
                    size = 36,
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = SurfaceThree,
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename", color = TextPrimary) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate", color = TextPrimary) },
                        onClick = {
                            menuOpen = false
                            onDuplicate()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = Danger) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }

            if (project.durationMs > 0) {
                Timecode(
                    text = formatTimecode(project.durationMs),
                    color = TextPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }

            if (busy) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = Signal,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = project.name,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (project.durationMs > 0) {
                "${project.clipCount} clip${if (project.clipCount == 1) "" else "s"} · " +
                    formatTimecode(project.durationMs)
            } else {
                formatRelativeDate(project.updatedAt)
            },
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(SurfaceTwo)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                cursorBrush = SolidColor(Signal),
                modifier = Modifier.fillMaxWidth(),
            )
            if (query.isBlank()) {
                Text("Search drafts", style = MaterialTheme.typography.bodyMedium, color = TextTertiary)
            }
        }
        if (query.isNotBlank()) {
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Filled.Close,
                contentDescription = "Clear search",
                tint = TextSecondary,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { onQueryChange("") },
            )
        }
    }
}

/** 1dp dashed outline, the "drop something here" affordance on the create tile. */
private fun Modifier.dashedOutline(color: Color, cornerRadius: Dp): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(cornerRadius.toPx()),
        style = Stroke(
            width = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 7.dp.toPx()), 0f),
        ),
    )
}
