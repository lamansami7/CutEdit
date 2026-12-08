package com.cutedit.app.feature.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cutedit.app.core.common.formatRelativeDate
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.ConfirmDialog
import com.cutedit.app.core.designsystem.CutEditTextField
import com.cutedit.app.core.designsystem.HairlineSoft
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.Danger
import com.cutedit.app.core.designsystem.IconAction
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SurfaceThree
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.core.designsystem.Timecode
import com.cutedit.app.core.designsystem.clickablePress
import com.cutedit.app.domain.model.ProjectSummary
import java.io.File

/** The 2-column draft card used on Home and in the Projects grid. */
@Composable
fun ProjectCard(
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
            .clickablePress(onClick = onOpen)
            .testTag("project_card_${project.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // Vertical-first studio: a 4:5 card shows most of a 9:16 project instead of a
                // narrow centre strip. Landscape projects still crop safely.
                .aspectRatio(4f / 5f)
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceTwo)
                .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(16.dp)),
        ) {
            ProjectThumbnail(project, Modifier.fillMaxSize())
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
                ProjectMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    onRename = onRename,
                    onDuplicate = onDuplicate,
                    onDelete = onDelete,
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${project.clipCount}${if (project.clipCount == 1) " clip" else " clips"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary.copy(alpha = 0.92f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Spacer(Modifier.weight(1f))
                if (project.durationMs > 0) {
                    Timecode(
                        text = formatTimecode(project.durationMs),
                        color = TextPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            if (busy) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Signal, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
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
            text = projectMeta(project),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Compact row for the Projects list view. */
@Composable
fun ProjectRow(
    project: ProjectSummary,
    busy: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(SurfaceTwo)
            .border(1.dp, HairlineSoft, RoundedCornerShape(15.dp))
            .clickablePress(onClick = onOpen)
            .testTag("project_card_${project.id}")
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 92.dp, height = 58.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(SurfaceThree),
        ) {
            ProjectThumbnail(project, Modifier.fillMaxSize())
            if (busy) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Signal, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                project.name,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                projectMeta(project),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconAction(
            icon = Icons.Filled.MoreVert,
            contentDescription = "Project options",
            onClick = { menuOpen = true },
            container = Color.Transparent,
            tint = TextSecondary,
            size = 36,
        )
        ProjectMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            onRename = onRename,
            onDuplicate = onDuplicate,
            onDelete = onDelete,
        )
    }
}

@Composable
private fun ProjectThumbnail(project: ProjectSummary, modifier: Modifier = Modifier) {
    val thumb = project.thumbnailPath
    if (thumb != null && File(thumb).exists()) {
        AsyncImage(
            model = File(thumb),
            contentDescription = "${project.name} preview",
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(SurfaceThree),
            contentAlignment = Alignment.Center,
        ) {
            Icon(CutIcons.Movie, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun ProjectMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = SurfaceThree,
    ) {
        DropdownMenuItem(
            text = { Text("Rename", color = TextPrimary) },
            onClick = {
                onDismiss()
                onRename()
            },
        )
        DropdownMenuItem(
            text = { Text("Duplicate", color = TextPrimary) },
            onClick = {
                onDismiss()
                onDuplicate()
            },
        )
        DropdownMenuItem(
            text = { Text("Delete", color = Danger) },
            onClick = {
                onDismiss()
                onDelete()
            },
        )
    }
}

@Composable
fun ProjectDialogs(
    renameTarget: ProjectSummary?,
    deleteTarget: ProjectSummary?,
    onConfirmRename: (String) -> Unit,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (renameTarget != null) {
        var name by remember(renameTarget.id) { mutableStateOf(renameTarget.name) }
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = SurfaceTwo,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Rename project", color = TextPrimary) },
            text = {
                CutEditTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    placeholder = "Project name",
                    label = "Project name",
                )
            },
            confirmButton = {
                TextButton(onClick = { onConfirmRename(name) }) {
                    Text("Save", color = Signal, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
            },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Delete project?",
            message = "\"${target.name}\" and its imported media will be removed from this device. " +
                "This can't be undone.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = onConfirmDelete,
            onDismiss = onDismiss,
        )
    }
}

private fun projectMeta(project: ProjectSummary): String =
    if (project.durationMs > 0) {
        "${project.clipCount} clip${if (project.clipCount == 1) "" else "s"} · " +
            "${formatTimecode(project.durationMs)} · ${formatRelativeDate(project.updatedAt)}"
    } else {
        formatRelativeDate(project.updatedAt)
    }
