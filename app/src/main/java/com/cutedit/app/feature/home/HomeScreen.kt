package com.cutedit.app.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.cutedit.app.core.common.formatDurationShort
import com.cutedit.app.core.common.formatRelativeDate
import com.cutedit.app.core.designsystem.AmbientGlow
import com.cutedit.app.core.designsystem.CutEditCard
import com.cutedit.app.core.designsystem.CutEditSnackbarHost
import com.cutedit.app.core.designsystem.CutEditWordmark
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.Danger
import com.cutedit.app.core.designsystem.EmptyState
import com.cutedit.app.core.designsystem.HairlineSoft
import com.cutedit.app.core.designsystem.IconAction
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.PrimaryButton
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SignalSoft
import com.cutedit.app.core.designsystem.SurfaceOne
import com.cutedit.app.core.designsystem.SurfaceThree
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.domain.model.ProjectSummary
import java.io.File
import java.util.concurrent.TimeUnit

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
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissError()
        }
    }
    Scaffold(
        containerColor = Ink,
        snackbarHost = { CutEditSnackbarHost(snackbarHostState, Modifier.navigationBarsPadding()) },
    ) { padding ->
        AmbientGlow(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                item {
                    HomeHeader(onOpenSettings = onOpenSettings)
                }
                item {
                    HeroCard(projectCount = state.projects.size, onNewProject = onNewProject)
                }
                if (state.projects.isNotEmpty()) {
                    item {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                            SearchField(query = state.query, onQueryChange = onQueryChange)
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Recent projects",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "${state.projects.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextTertiary,
                            )
                        }
                    }
                    if (state.filteredProjects.isEmpty()) {
                        item {
                            EmptyState(
                                icon = CutIcons.Movie,
                                title = "No matches",
                                message = "No project named \"${state.query}\". Try a different search.",
                                actionLabel = "Clear search",
                                onAction = { onQueryChange("") },
                            )
                        }
                    } else {
                        items(
                            count = (state.filteredProjects.size + 1) / 2,
                            key = { row -> state.filteredProjects[row * 2].id },
                        ) { row ->
                            val first = state.filteredProjects.getOrNull(row * 2)
                            val second = state.filteredProjects.getOrNull(row * 2 + 1)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (first != null) {
                                    ProjectCard(
                                        project = first,
                                        busy = state.busyProjectId == first.id,
                                        onOpen = { onOpenProject(first.id) },
                                        onRename = { onRequestRename(first) },
                                        onDuplicate = { onDuplicate(first) },
                                        onDelete = { onRequestDelete(first) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (second != null) {
                                    ProjectCard(
                                        project = second,
                                        busy = state.busyProjectId == second.id,
                                        onOpen = { onOpenProject(second.id) },
                                        onRename = { onRequestRename(second) },
                                        onDuplicate = { onDuplicate(second) },
                                        onDelete = { onRequestDelete(second) },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    item {
                        CutEditCard(
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .fillMaxWidth(),
                            containerColor = SurfaceOne,
                        ) {
                            EmptyState(
                                icon = CutIcons.Movie,
                                title = "Your studio is waiting",
                                message = "Pick a video or photo to begin. CutEdit keeps your media safe " +
                                    "inside the project, so you can close and continue later.",
                                actionLabel = "Create your first project",
                                onAction = onNewProject,
                            )
                        }
                    }
                }
                item {
                    Text(
                        "CUTEDIT · MADE FOR THE CUT",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 26.dp, bottom = 12.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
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
                com.cutedit.app.core.designsystem.CutEditTextField(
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
        com.cutedit.app.core.designsystem.ConfirmDialog(
            title = "Delete project?",
            message = "\"${target.name}\" and its imported media will be removed from this device. This can't be undone.",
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
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CutEditWordmark(modifier = Modifier.weight(1f))
        IconAction(
            icon = Icons.Filled.Settings,
            contentDescription = "Settings",
            onClick = onOpenSettings,
            modifier = Modifier.testTag("settings_button"),
        )
    }
}

@Composable
private fun HeroCard(projectCount: Int, onNewProject: () -> Unit) {
    CutEditCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        containerColor = SurfaceOne,
        borderColor = Signal.copy(alpha = 0.28f),
        padding = 0,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Signal.copy(alpha = 0.14f), Color.Transparent),
                    ),
                )
                .padding(20.dp),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SignalSoft)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            "THE CUT ROOM",
                            style = MaterialTheme.typography.labelSmall,
                            color = Signal,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "From first frame\nto final cut.",
                    style = MaterialTheme.typography.displayMedium,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Trim, caption, score and colour-grade your story. Export it in crisp 1080p.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.fillMaxWidth(0.92f),
                )
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PrimaryButton(
                        text = "New project",
                        icon = Icons.Filled.Add,
                        onClick = onNewProject,
                        modifier = Modifier.testTag("new_project_button"),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (projectCount == 0) "Your first cut starts here"
                        else "$projectCount project${if (projectCount == 1) "" else "s"} ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
                Spacer(Modifier.height(20.dp))
                TimelineMotif()
            }
        }
    }
}

@Composable
private fun TimelineMotif() {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp),
    ) {
        val corner = CornerRadius(8.dp.toPx(), 8.dp.toPx())
        drawRoundRect(
            color = SurfaceTwo,
            cornerRadius = CornerRadius(12.dp.toPx()),
            size = size,
        )
        val top = 14.dp.toPx()
        val laneHeight = 14.dp.toPx()
        val clips = listOf(
            Triple(14.dp.toPx(), size.width * 0.26f, Signal.copy(alpha = 0.85f)),
            Triple(14.dp.toPx() + size.width * 0.27f, size.width * 0.2f, TextSecondary.copy(alpha = 0.55f)),
            Triple(14.dp.toPx() + size.width * 0.48f, size.width * 0.17f, Signal.copy(alpha = 0.55f)),
            Triple(14.dp.toPx() + size.width * 0.66f, size.width * 0.16f, TextSecondary.copy(alpha = 0.4f)),
        )
        clips.forEach { (x, w, color) ->
            drawRoundRect(
                color = color,
                topLeft = Offset(x, top),
                size = Size(w, laneHeight),
                cornerRadius = corner,
            )
        }
        val audioTop = top + laneHeight + 9.dp.toPx()
        drawRoundRect(
            color = SurfaceThree,
            topLeft = Offset(14.dp.toPx(), audioTop),
            size = Size(size.width * 0.7f, 7.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx()),
        )
        var tickX = 14.dp.toPx()
        var index = 0
        while (tickX < size.width - 14.dp.toPx()) {
            drawRoundRect(
                color = if (index % 2 == 0) SurfaceThree else HairlineSoft,
                topLeft = Offset(tickX, size.height - 10.dp.toPx()),
                size = Size(1.dp.toPx(), 5.dp.toPx()),
            )
            tickX += 18.dp.toPx()
            index++
        }
        val playheadX = 14.dp.toPx() + size.width * 0.55f
        drawRoundRect(
            color = Signal,
            topLeft = Offset(playheadX, 7.dp.toPx()),
            size = Size(2.dp.toPx(), size.height - 15.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
        drawCircle(
            color = Signal,
            radius = 3.5.dp.toPx(),
            center = Offset(playheadX + 1.dp.toPx(), 8.dp.toPx()),
        )
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceTwo)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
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
                Text("Search projects", style = MaterialTheme.typography.bodyMedium, color = TextTertiary)
            }
        }
        if (query.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Filled.Close,
                contentDescription = "Clear search",
                tint = TextSecondary,
                modifier = Modifier
                    .size(17.dp)
                    .clickable { onQueryChange("") },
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
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
            .testTag("project_card_${project.id}"),
        shape = RoundedCornerShape(20.dp),
        color = SurfaceOne,
        border = BorderStroke(1.dp, HairlineSoft),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(
                        Brush.linearGradient(listOf(SurfaceThree, SurfaceTwo)),
                    ),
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
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(SurfaceTwo),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(CutIcons.Movie, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(20.dp))
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    Box {
                        IconAction(
                            icon = Icons.Filled.MoreVert,
                            contentDescription = "Project options",
                            onClick = { menuOpen = true },
                            container = Color.Black.copy(alpha = 0.45f),
                            size = 30,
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
                }

                if (project.durationMs > 0) {
                    Text(
                        text = formatDurationShort(project.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.62f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
                if (busy) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = Signal, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)) {
                Text(
                    project.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        formatRelativeDate(project.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                    Text(
                        "${project.clipCount} clip${if (project.clipCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
            }
        }
    }
}
