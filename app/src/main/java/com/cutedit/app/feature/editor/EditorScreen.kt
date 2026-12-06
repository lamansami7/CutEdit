package com.cutedit.app.feature.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.CutEditCard
import com.cutedit.app.core.designsystem.CutEditSnackbarHost
import com.cutedit.app.core.designsystem.CutEditTextField
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.Danger
import com.cutedit.app.core.designsystem.DangerSoft
import com.cutedit.app.core.designsystem.EmptyState
import com.cutedit.app.core.designsystem.Hairline
import com.cutedit.app.core.designsystem.HairlineSoft
import com.cutedit.app.core.designsystem.IconAction
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.InkElevated
import com.cutedit.app.core.designsystem.LoadingOverlay
import com.cutedit.app.core.designsystem.Mint
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SurfaceOne
import com.cutedit.app.core.designsystem.SurfaceThree
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.core.designsystem.ToolTile
import com.cutedit.app.core.designsystem.Violet
import com.cutedit.app.domain.model.Project
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun EditorRoute(
    viewModel: EditorViewModel,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onAddMedia: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showRename by remember { mutableStateOf(false) }
    var preparingExport by remember { mutableStateOf(false) }
    var preparingAddMedia by remember { mutableStateOf(false) }
    var zoom by rememberSaveable { mutableStateOf(1f) }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importAudio(uri)
    }

    DisposableEffect(view, state.keepScreenOn) {
        view.keepScreenOn = state.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.pauseForBackground()
                viewModel.flushOnStop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.dismissMessage()
    }

    val leaveEditor: () -> Unit = {
        scope.launch {
            if (viewModel.saveBeforeExit()) {
                onBack()
            } else {
                viewModel.showMessage("Project could not be saved. Try again before leaving.", true)
            }
        }
    }

    BackHandler {
        if (state.tool != EditorTool.NONE) viewModel.closeTool() else leaveEditor()
    }

    val project = state.project
    if (project == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Ink)
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center,
        ) {
            if (state.isLoading) {
                LoadingOverlay("Opening project…")
            } else {
                EmptyState(
                    icon = CutIcons.Movie,
                    title = "Project unavailable",
                    message = state.message ?: "This project could not be opened. It may have been deleted.",
                    actionLabel = "Back to projects",
                    onAction = onBack,
                )
            }
        }
        return
    }

    Scaffold(
        containerColor = Ink,
        snackbarHost = { CutEditSnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                EditorTopBar(
                    project = project,
                    state = state,
                    onBack = leaveEditor,
                    onRename = { showRename = true },
                    onSave = {
                        scope.launch {
                            val saved = viewModel.saveBeforeExit(updateThumbnail = false)
                            if (saved) viewModel.showMessage("Project saved", isError = false)
                        }
                    },
                    onExport = export@{
                        if (preparingExport) return@export
                        preparingExport = true
                        scope.launch {
                            val saved = viewModel.saveForExport()
                            preparingExport = false
                            if (saved) {
                                onExport()
                            } else {
                                viewModel.showMessage(
                                    "Project could not be saved. Export was not started.",
                                    isError = true,
                                )
                            }
                        }
                    },
                )
                EditorBody(
                    state = state,
                    viewModel = viewModel,
                    zoom = zoom,
                    onZoomChange = { zoom = it },
                    onAddMedia = {
                        if (!preparingAddMedia) {
                            preparingAddMedia = true
                            scope.launch {
                                val saved = viewModel.saveBeforeExit(updateThumbnail = false)
                                preparingAddMedia = false
                                if (saved) {
                                    onAddMedia()
                                } else {
                                    viewModel.showMessage("Project could not be saved before adding media.", true)
                                }
                            }
                        }
                    },
                    onPickAudio = {
                        runCatching { audioPicker.launch(arrayOf("audio/*")) }
                            .onFailure { viewModel.showMessage("No audio picker is available on this device.", true) }
                    },
                )
            }

            val configuration = LocalConfiguration.current
            val landscape = configuration.screenWidthDp > configuration.screenHeightDp
            val toolbarInset = if (landscape) 0.dp else 78.dp
            AnimatedVisibility(
                visible = state.tool != EditorTool.NONE,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = toolbarInset)
                        .background(Color.Black.copy(alpha = 0.58f))
                        .clickable(onClick = viewModel::closeTool),
                )
            }

            AnimatedVisibility(
                visible = state.tool != EditorTool.NONE,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = toolbarInset),
                enter = slideInVertically(initialOffsetY = { it }),
                exit = ExitTransition.None,
            ) {
                val panelMaxHeight = (configuration.screenHeightDp.dp * 0.68f).coerceIn(280.dp, 560.dp)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = panelMaxHeight),
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                    color = SurfaceOne,
                    tonalElevation = 0.dp,
                ) {
                    EditorToolPanel(
                        state = state,
                        viewModel = viewModel,
                        onClose = viewModel::closeTool,
                        onPickAudio = {
                            runCatching { audioPicker.launch(arrayOf("audio/*")) }
                                .onFailure {
                                    viewModel.showMessage("No audio picker is available on this device.", true)
                                }
                        },
                    )
                }
            }

            if (preparingExport) {
                LoadingOverlay("Preparing export…")
            }
            if (preparingAddMedia) {
                LoadingOverlay("Saving project…")
            }
        }
    }

    if (showRename) {
        RenameDialog(
            currentName = project.name,
            onDismiss = { showRename = false },
            onConfirm = { name ->
                viewModel.renameProject(name)
                showRename = false
            },
        )
    }
}

@Composable
private fun EditorTopBar(
    project: Project,
    state: EditorUiState,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onSave: () -> Unit,
    onExport: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .height(50.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            container = SurfaceTwo,
            size = 38,
        )
        Spacer(Modifier.width(10.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onRename)
                .padding(vertical = 2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    project.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "Rename project",
                    tint = TextTertiary,
                    modifier = Modifier
                        .padding(start = 5.dp)
                        .size(12.dp),
                )
            }
            Text(
                text = saveLabel(state),
                style = MaterialTheme.typography.labelSmall,
                color = if (state.missingAssetCount > 0) Danger else TextTertiary,
                maxLines = 1,
            )
        }
        IconAction(
            icon = Icons.Filled.Check,
            contentDescription = "Save project",
            onClick = onSave,
            enabled = !state.isSaving,
            tint = if (state.savedAt != null) Mint else TextSecondary,
            container = SurfaceTwo,
            size = 36,
        )
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .height(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Signal)
                .clickable(enabled = !state.isSaving, onClick = onExport)
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                CutIcons.Download,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(16.dp),
            )
            Text(
                "Export",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Ink,
            )
        }
    }
}

private fun saveLabel(state: EditorUiState): String {
    val base = when {
        state.isSaving -> "Saving…"
        state.isDirty -> "Unsaved changes"
        state.savedAt != null -> "Saved"
        else -> "All changes saved"
    }
    return if (state.missingAssetCount > 0) "$base · ${state.missingAssetCount} missing" else base
}

@Composable
private fun EditorBody(
    state: EditorUiState,
    viewModel: EditorViewModel,
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    onAddMedia: () -> Unit,
    onPickAudio: () -> Unit,
) {
    val project = state.project ?: return
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        if (landscape) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        PreviewPane(
                            state = state,
                            player = viewModel.previewPlayer.videoPlayer,
                            onTogglePlayback = viewModel::togglePlayback,
                            onSelectText = viewModel::selectText,
                            onMoveText = { id, x, y ->
                                if (state.selectedTextId != id) viewModel.selectText(id)
                                viewModel.moveText(x, y)
                            },
                        )
                    }
                    TransportRow(state, viewModel)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .padding(end = 8.dp),
                ) {
                    if (state.missingAssetCount > 0) {
                        MissingMediaBanner(state.missingAssetCount, viewModel::removeMissingClips)
                    }
                    TimelineSection(
                        state = state,
                        zoom = zoom,
                        onZoomChange = onZoomChange,
                        onSeek = viewModel::seekTo,
                        onSelectClip = viewModel::selectClip,
                        onSelectText = viewModel::selectText,
                        onSelectAudio = viewModel::selectAudio,
                        onTrim = { id, start, end -> viewModel.trimClip(start, end, id) },
                        onReorderClip = { id, steps -> repeat(abs(steps)) { viewModel.moveClip(id, if (steps > 0) 1 else -1) } },
                        onMoveAudio = { id, start -> viewModel.moveAudioTo(start, id) },
                        onMoveText = { id, start, end -> viewModel.setTextTiming(start, end, id) },
                        onOpenText = { viewModel.openTool(EditorTool.TEXT) },
                        onOpenAudio = { viewModel.openTool(EditorTool.AUDIO) },
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    EditorToolbar(state, viewModel, onAddMedia)
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    PreviewPane(
                        state = state,
                        player = viewModel.previewPlayer.videoPlayer,
                        onTogglePlayback = viewModel::togglePlayback,
                        onSelectText = viewModel::selectText,
                        onMoveText = { id, x, y ->
                            if (state.selectedTextId != id) viewModel.selectText(id)
                            viewModel.moveText(x, y)
                        },
                    )
                }
                TransportRow(state, viewModel)
                if (state.missingAssetCount > 0) {
                    MissingMediaBanner(state.missingAssetCount, viewModel::removeMissingClips)
                }
                TimelineSection(
                    state = state,
                    zoom = zoom,
                    onZoomChange = onZoomChange,
                    onSeek = viewModel::seekTo,
                    onSelectClip = viewModel::selectClip,
                    onSelectText = viewModel::selectText,
                    onSelectAudio = viewModel::selectAudio,
                    onTrim = { id, start, end -> viewModel.trimClip(start, end, id) },
                    onReorderClip = { id, steps -> repeat(abs(steps)) { viewModel.moveClip(id, if (steps > 0) 1 else -1) } },
                    onMoveAudio = { id, start -> viewModel.moveAudioTo(start, id) },
                    onMoveText = { id, start, end -> viewModel.setTextTiming(start, end, id) },
                    onOpenText = { viewModel.openTool(EditorTool.TEXT) },
                    onOpenAudio = { viewModel.openTool(EditorTool.AUDIO) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                EditorToolbar(state, viewModel, onAddMedia)
            }
        }
    }
}

@Composable
private fun TransportRow(state: EditorUiState, viewModel: EditorViewModel) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = formatTimecode(state.playheadMs),
            style = MaterialTheme.typography.labelMedium,
            color = Signal,
            fontFamily = FontFamily.Monospace,
        )
        Text(
            text = " / ${formatTimecode(state.durationMs)}",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        IconAction(
            icon = CutIcons.Undo,
            contentDescription = "Undo",
            onClick = viewModel::undo,
            enabled = state.canUndo,
            tint = TextSecondary,
            container = Color.Transparent,
            size = 32,
        )
        IconAction(
            icon = CutIcons.Redo,
            contentDescription = "Redo",
            onClick = viewModel::redo,
            enabled = state.canRedo,
            tint = TextSecondary,
            container = Color.Transparent,
            size = 32,
        )
        Spacer(Modifier.width(2.dp))
        IconAction(
            icon = CutIcons.Rewind,
            contentDescription = "Back one second",
            onClick = { viewModel.seekTo((state.playheadMs - 1_000L).coerceAtLeast(0L)) },
            tint = TextPrimary,
            container = SurfaceTwo,
            size = 34,
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Signal)
                .clickable(onClick = viewModel::togglePlayback),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (state.isPlaying) CutIcons.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (state.isPlaying) "Pause" else "Play",
                tint = Ink,
                modifier = Modifier.size(25.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        IconAction(
            icon = CutIcons.Forward,
            contentDescription = "Forward one second",
            onClick = { viewModel.seekTo((state.playheadMs + 1_000L).coerceAtMost(state.durationMs)) },
            tint = TextPrimary,
            container = SurfaceTwo,
            size = 34,
        )
    }
}

@Composable
private fun EditorToolbar(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onAddMedia: () -> Unit,
) {
    val hasClips = state.project?.clips?.isNotEmpty() == true
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(InkElevated)
            .border(1.dp, HairlineSoft)
            .padding(vertical = 7.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ToolTile(
                icon = CutIcons.Scissors,
                label = "Split",
                enabled = hasClips,
                onClick = viewModel::splitAtPlayhead,
            )
            ToolTile(
                icon = CutIcons.AddTrack,
                label = "Media",
                onClick = onAddMedia,
            )
            val selectedKind = state.selectedClip?.kind
                ?: state.playheadPlacement?.clip?.kind
            val selectedIsPhoto = selectedKind == com.cutedit.app.domain.model.MediaKind.IMAGE
            listOf(
                EditorTool.TRIM to CutIcons.Trim,
                EditorTool.SPEED to CutIcons.Speed,
                EditorTool.VOLUME to CutIcons.Volume,
                EditorTool.FILTER to CutIcons.Filter,
                EditorTool.ADJUST to CutIcons.AutoAwesome,
                EditorTool.CROP to CutIcons.Crop,
                EditorTool.TRANSITION to CutIcons.Transition,
                EditorTool.TEXT to CutIcons.Text,
                EditorTool.AUDIO to CutIcons.Music,
            ).filterNot {
                selectedIsPhoto && (it.first == EditorTool.SPEED || it.first == EditorTool.VOLUME)
            }.forEach { (tool, icon) ->
                ToolTile(
                    icon = icon,
                    label = tool.label,
                    selected = state.tool == tool,
                    enabled = hasClips,
                    onClick = { viewModel.openTool(tool) },
                )
            }
        }
    }
}

@Composable
private fun MissingMediaBanner(count: Int, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(DangerSoft)
            .border(1.dp, Danger.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (count == 1) "1 media file is missing." else "$count media files are missing.",
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            "Remove",
            style = MaterialTheme.typography.labelSmall,
            color = Danger,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onRemove)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun RenameDialog(currentName: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceTwo,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Rename project", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column {
                CutEditTextField(
                    value = name,
                    onValueChange = { name = it.take(48) },
                    placeholder = "Project name",
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "The name is shown on the home screen and when you share the export.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
            ) {
                Text("Rename", color = Signal, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        },
    )
}
