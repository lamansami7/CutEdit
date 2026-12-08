package com.cutedit.app.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.cutedit.app.core.common.formatRelativeDate
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.AmbientGlow
import com.cutedit.app.core.designsystem.CutEditSnackbarHost
import com.cutedit.app.core.designsystem.CutEditWordmark
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.Gold
import com.cutedit.app.core.designsystem.HairlineSoft
import com.cutedit.app.core.designsystem.IconAction
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.Mint
import com.cutedit.app.core.designsystem.PrimaryButton
import com.cutedit.app.core.designsystem.SectionHeader
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SignalDeep
import com.cutedit.app.core.designsystem.SurfaceOne
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.core.designsystem.Violet
import com.cutedit.app.core.designsystem.clickablePress
import com.cutedit.app.domain.model.ProjectSummary
import com.cutedit.app.domain.template.TemplateCatalog
import com.cutedit.app.feature.projects.ProjectCard
import com.cutedit.app.feature.projects.ProjectDialogs
import com.cutedit.app.feature.templates.TemplateCoverArt
import java.io.File

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    onNewProject: (initialTab: Int) -> Unit,
    onPreviewTemplate: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenProjects: () -> Unit,
    onSearchProjects: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        onNewProject = onNewProject,
        onPreviewTemplate = onPreviewTemplate,
        onOpenProject = onOpenProject,
        onOpenProjects = onOpenProjects,
        onSearchProjects = onSearchProjects,
        onOpenTemplates = onOpenTemplates,
        onOpenSettings = onOpenSettings,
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
    onNewProject: (Int) -> Unit,
    onPreviewTemplate: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenProjects: () -> Unit,
    onSearchProjects: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenSettings: () -> Unit,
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
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { CutEditSnackbarHost(snackbarHostState) },
    ) { padding ->
        AmbientGlow(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                HomeHeader(
                    onOpenSettings = onOpenSettings,
                    onSearchProjects = onSearchProjects,
                )
                if (state.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = Signal,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                } else {
                    val latest = state.projects.firstOrNull()
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 30.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            if (latest != null) {
                                ContinueHero(
                                    project = latest,
                                    onOpen = { onOpenProject(latest.id) },
                                    onNewProject = { onNewProject(0) },
                                )
                            } else {
                                NewProjectHero(onNewProject = { onNewProject(0) })
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            QuickActions(
                                onPhotoVideo = { onNewProject(1) },
                                onTemplates = onOpenTemplates,
                                onProjects = onOpenProjects,
                            )
                        }
                        if (state.projects.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                SectionHeader(
                                    title = "Recent edits",
                                    count = state.projects.size,
                                    actionLabel = "See all",
                                    onAction = onOpenProjects,
                                )
                            }
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(end = 4.dp),
                                ) {
                                    items(state.projects.take(6), key = { it.id }) { project ->
                                        ProjectCard(
                                            project = project,
                                            busy = state.busyProjectId == project.id,
                                            onOpen = { onOpenProject(project.id) },
                                            onRename = { onRequestRename(project) },
                                            onDuplicate = { onDuplicate(project) },
                                            onDelete = { onRequestDelete(project) },
                                            modifier = Modifier.width(158.dp),
                                        )
                                    }
                                }
                            }
                        } else {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                FirstDraftNote()
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            SectionHeader(
                                title = "Made for you",
                                actionLabel = "All templates",
                                onAction = onOpenTemplates,
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            TemplateStrip(onPreviewTemplate = onPreviewTemplate)
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            PrivacyNote()
                        }
                    }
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

@Composable
private fun HomeHeader(onOpenSettings: () -> Unit, onSearchProjects: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CutEditWordmark(modifier = Modifier.weight(1f), iconSize = 28)
        IconAction(
            icon = Icons.Filled.Search,
            contentDescription = "Search projects",
            onClick = onSearchProjects,
            tint = TextSecondary,
            size = 38,
        )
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

/** Cinematic "continue" card: latest draft full-bleed with the essential facts on top of it. */
@Composable
private fun ContinueHero(
    project: ProjectSummary,
    onOpen: () -> Unit,
    onNewProject: () -> Unit,
) {
    val cardShape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10.4f)
            .shadow(18.dp, cardShape)
            .clip(cardShape)
            .background(SurfaceOne)
            .border(1.dp, Color.White.copy(alpha = 0.10f), cardShape)
            .clickablePress(onClick = onOpen),
    ) {
        val thumb = project.thumbnailPath
        if (thumb != null && File(thumb).exists()) {
            AsyncImage(
                model = File(thumb),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(Color(0xFF17343B), SurfaceOne))),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.18f),
                        0.42f to Color.Black.copy(alpha = 0.10f),
                        1f to Color.Black.copy(alpha = 0.92f),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeroTag(text = "CONTINUE EDITING", dot = true)
            if (project.durationMs > 0) {
                HeroTag(text = formatTimecode(project.durationMs))
            }
        }
        IconAction(
            icon = Icons.Filled.Add,
            contentDescription = "New project",
            onClick = onNewProject,
            container = Color.Black.copy(alpha = 0.42f),
            tint = TextPrimary,
            size = 36,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, bottom = 14.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (project.durationMs > 0) {
                        "${project.clipCount} clip${if (project.clipCount == 1) "" else "s"} · " +
                            "${formatTimecode(project.durationMs)} · ${formatRelativeDate(project.updatedAt)}"
                    } else {
                        "Edited ${formatRelativeDate(project.updatedAt)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .shadow(14.dp, CircleShape, ambientColor = Signal, spotColor = Signal)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF5CF5FF), Signal, SignalDeep)))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = "Resume editing",
                    tint = Ink,
                    modifier = Modifier.size(27.dp),
                )
            }
        }
    }
}

/** First-run / empty-home hero. One tap starts the whole project flow. */
@Composable
private fun NewProjectHero(onNewProject: () -> Unit) {
    val cardShape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10.4f)
            .shadow(18.dp, cardShape)
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0E3B45), Color(0xFF12242C), SurfaceOne),
                ),
            )
            .border(1.dp, Signal.copy(alpha = 0.26f), cardShape)
            .clickablePress(onClick = onNewProject)
            .testTag("new_project_button"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Two soft orbits and a row of ghost frames: enough art direction to feel
            // designed, still quieter than a stock hero photo.
            drawCircle(
                color = Signal.copy(alpha = 0.16f),
                radius = size.width * 0.34f,
                center = Offset(size.width * 0.94f, size.height * 0.18f),
                style = Stroke(width = 1.5.dp.toPx()),
            )
            drawCircle(
                color = Mint.copy(alpha = 0.10f),
                radius = size.width * 0.46f,
                center = Offset(size.width * 0.94f, size.height * 0.18f),
                style = Stroke(width = 1.dp.toPx()),
            )
            val frameWidth = size.width * 0.10f
            val frameHeight = size.height * 0.42f
            repeat(3) { index ->
                val left = size.width * 0.70f + index * (frameWidth + 6.dp.toPx())
                val top = size.height * 0.36f + index * 5.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.07f + index * 0.02f),
                    topLeft = Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(frameWidth, frameHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                )
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(18.dp)
                .fillMaxWidth(0.72f),
        ) {
            HeroTag(text = "FRESH CANVAS", dot = true)
            Spacer(Modifier.height(10.dp))
            Text(
                "Make something\nworth rewatching",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                "Pick clips, cut to the beat and export a real MP4.",
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary.copy(alpha = 0.66f),
                maxLines = 2,
            )
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = "New project",
                icon = Icons.Filled.Add,
                onClick = onNewProject,
            )
        }
    }
}

@Composable
private fun HeroTag(text: String, dot: Boolean = false) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color.Black.copy(alpha = 0.42f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(Signal),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
        )
    }
}

@Composable
private fun QuickActions(
    onPhotoVideo: () -> Unit,
    onTemplates: () -> Unit,
    onProjects: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeAction(
            icon = CutIcons.Image,
            label = "Photos",
            tint = Signal,
            modifier = Modifier.weight(1f),
            onClick = onPhotoVideo,
        )
        HomeAction(
            icon = CutIcons.AutoAwesome,
            label = "Templates",
            tint = Gold,
            modifier = Modifier.weight(1f),
            onClick = onTemplates,
        )
        HomeAction(
            icon = CutIcons.Folder,
            label = "Drafts",
            tint = Violet,
            modifier = Modifier.weight(1f),
            onClick = onProjects,
        )
    }
}

@Composable
private fun HomeAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(17.dp))
            .background(SurfaceOne)
            .border(1.dp, HairlineSoft, RoundedCornerShape(17.dp))
            .clickablePress(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.weight(1f))
            Icon(
                CutIcons.ChevronRight,
                contentDescription = null,
                tint = TextTertiary.copy(alpha = 0.7f),
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TemplateStrip(onPreviewTemplate: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(TemplateCatalog.templates.take(6), key = { it.id }) { template ->
            Column(
                modifier = Modifier
                    .width(144.dp)
                    .clickablePress { onPreviewTemplate(template.id) },
            ) {
                Box {
                    TemplateCoverArt(
                        template = template,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        compact = true,
                        corner = 15,
                    )
                    Text(
                        template.aspect.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.52f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    template.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${template.maxSlots} clips · ${template.slotSeconds}s slots",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FirstDraftNote() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(15.dp))
            .drawBehind {
                drawRoundRect(
                    color = HairlineSoft,
                    cornerRadius = CornerRadius(15.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(9.dp.toPx(), 7.dp.toPx()),
                        ),
                    ),
                )
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceOne)
                .border(1.dp, HairlineSoft, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(CutIcons.Movie, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text("No drafts yet", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(
                "Your first project appears here, ready when you return.",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
    }
}

@Composable
private fun PrivacyNote() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(SurfaceOne.copy(alpha = 0.55f))
            .border(1.dp, HairlineSoft, RoundedCornerShape(15.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Mint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(CutIcons.Shield, contentDescription = null, tint = Mint, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                "Private by design",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "No account, no upload. Everything is stored on this device.",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
    }
}
