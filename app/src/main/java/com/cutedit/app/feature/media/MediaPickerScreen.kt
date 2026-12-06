package com.cutedit.app.feature.media

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.cutedit.app.core.common.formatDurationShort
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.CutEditCard
import com.cutedit.app.core.designsystem.CutEditSnackbarHost
import com.cutedit.app.core.designsystem.CutEditTopBar
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.EmptyState
import com.cutedit.app.core.designsystem.Hairline
import com.cutedit.app.core.designsystem.IconAction
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.LoadingOverlay
import com.cutedit.app.core.designsystem.PrimaryButton
import com.cutedit.app.core.designsystem.SecondaryButton
import com.cutedit.app.core.designsystem.SegmentedRows
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SurfaceOne
import com.cutedit.app.core.designsystem.SurfaceThree
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.core.media.MediaPermissions
import com.cutedit.app.domain.model.DeviceMedia

@Composable
fun MediaPickerRoute(
    viewModel: MediaPickerViewModel,
    onBack: () -> Unit,
    onComplete: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var hasAccess by remember { mutableStateOf(MediaPermissions.hasAnyVisualAccess(context)) }
    var permissionAsked by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        hasAccess = MediaPermissions.hasAnyVisualAccess(context)
        viewModel.refreshLibrary(hasAccess)
    }
    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(30),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addPickedUris(uris)
    }

    LaunchedEffect(Unit) {
        if (hasAccess) {
            viewModel.refreshLibrary(true)
        } else if (!permissionAsked) {
            permissionAsked = true
            permissionLauncher.launch(MediaPermissions.visualPermissions())
        }
    }

    LaunchedEffect(state.doneProjectId) {
        val id = state.doneProjectId
        if (id != null && state.partialFailure == null) {
            viewModel.consumeNavigation()
            onComplete(id)
        }
    }

    MediaPickerScreen(
        state = state,
        hasAccess = hasAccess,
        onBack = onBack,
        onRequestPermission = { permissionLauncher.launch(MediaPermissions.visualPermissions()) },
        onOpenSystemPicker = {
            runCatching {
                pickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                )
            }
        },
        onTabSelected = viewModel::selectTab,
        onToggleSelection = viewModel::toggleSelection,
        onRemoveSelection = viewModel::removeSelection,
        onImport = viewModel::startImport,
        onDismissError = viewModel::dismissError,
        onContinueAfterPartialFailure = {
            val id = state.doneProjectId
            viewModel.consumeNavigation()
            if (id != null) onComplete(id)
        },
    )
}

@Composable
fun MediaPickerScreen(
    state: MediaPickerUiState,
    hasAccess: Boolean,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSystemPicker: () -> Unit,
    onTabSelected: (Int) -> Unit,
    onToggleSelection: (DeviceMedia) -> Unit,
    onRemoveSelection: (String) -> Unit,
    onImport: () -> Unit,
    onDismissError: () -> Unit,
    onContinueAfterPartialFailure: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var previewMedia by remember { mutableStateOf<DeviceMedia?>(null) }
    val media = if (state.tab == 0) state.videos else state.photos
    val currentList = if (hasAccess) media else emptyList()

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            onDismissError()
        }
    }

    Scaffold(
        containerColor = Ink,
        snackbarHost = { CutEditSnackbarHost(snackbarHostState, Modifier.navigationBarsPadding()) },
        topBar = {
            CutEditTopBar(
                title = if (state.isAddMode) "Add media" else "New project",
                subtitle = if (state.isAddMode) state.projectName.ifBlank { "Choose more clips" }
                else "Choose clips for your timeline",
                onBack = onBack,
                actions = {
                    IconAction(
                        icon = CutIcons.Folder,
                        contentDescription = "Open system photo picker",
                        onClick = onOpenSystemPicker,
                    )
                },
            )
        },
        bottomBar = {
            SelectionBar(
                state = state,
                onImport = onImport,
                onRemoveSelection = onRemoveSelection,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                SegmentedRows(
                    options = listOf("Videos", "Photos"),
                    selectedIndex = state.tab,
                    onSelect = onTabSelected,
                    modifier = Modifier.testTag("media_tabs"),
                )
            }
            if (!hasAccess) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    PermissionCard(
                        onRequestPermission = onRequestPermission,
                        onOpenSystemPicker = onOpenSystemPicker,
                    )
                }
            }
            when {
                hasAccess && state.isLoadingLibrary -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Signal, strokeWidth = 2.5.dp)
                    }
                }
                hasAccess && currentList.isEmpty() -> {
                    EmptyState(
                        icon = if (state.tab == 0) CutIcons.Movie else CutIcons.Image,
                        title = if (state.tab == 0) "No videos found" else "No photos found",
                        message = if (state.tab == 0) {
                            "Your device library is empty, or CutEdit can't read it. " +
                                "You can also pick files with the system picker."
                        } else {
                            "No photos on this device yet. Use the system picker to add one from cloud storage."
                        },
                        actionLabel = "Use system picker",
                        onAction = onOpenSystemPicker,
                    )
                }
                hasAccess -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("media_grid"),
                    ) {
                        items(currentList, key = { it.uri }) { item ->
                            MediaTile(
                                media = item,
                                selected = state.selected.any { it.uri == item.uri },
                                onClick = { onToggleSelection(item) },
                                onPreview = { previewMedia = item },
                            )
                        }
                    }
                }
            }
        }
    }

    previewMedia?.let { mediaItem ->
        MediaPreviewDialog(media = mediaItem, onDismiss = { previewMedia = null })
    }

    if (state.isImporting || state.isAddingPicked) {
        LoadingOverlay(
            message = when {
                state.isAddingPicked -> "Reading selected files…"
                state.importLabel.isNotBlank() -> state.importLabel
                else -> "Importing media…"
            },
        )
    }

    if (state.partialFailure != null) {
        AlertDialog(
            onDismissRequest = onContinueAfterPartialFailure,
            containerColor = SurfaceTwo,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Some files were skipped", color = TextPrimary) },
            text = {
                Text(
                    state.partialFailure,
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = onContinueAfterPartialFailure) {
                    Text("Continue to editor", color = Signal, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }
}

@Composable
private fun PermissionCard(
    onRequestPermission: () -> Unit,
    onOpenSystemPicker: () -> Unit,
) {
    CutEditCard(modifier = Modifier.fillMaxWidth(), containerColor = SurfaceOne) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(SurfaceTwo),
                contentAlignment = Alignment.Center,
            ) {
                Icon(CutIcons.Image, contentDescription = null, tint = Signal, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    "See your photo & video library",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    "CutEdit reads only the clips you choose. Nothing is uploaded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(text = "Allow access", onClick = onRequestPermission, modifier = Modifier.weight(1f))
            SecondaryButton(text = "System picker", onClick = onOpenSystemPicker, modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaTile(
    media: DeviceMedia,
    selected: Boolean,
    onClick: () -> Unit,
    onPreview: () -> Unit,
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceTwo)
            .combinedClickable(onClick = onClick, onLongClick = onPreview),
    ) {
        AsyncImage(
            model = media.uri,
            contentDescription = media.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                        startY = 120f,
                    ),
                ),
        )
        if (media.isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(onClick = onPreview),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = "Preview video",
                    tint = TextPrimary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (selected) Signal else Color.Black.copy(alpha = 0.45f))
                .then(if (!selected) Modifier.clip(CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Ink, modifier = Modifier.size(14.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.75f)),
                )
            }
        }
        Text(
            text = if (media.isVideo) formatTimecode(media.durationMs) else "PHOTO",
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp),
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Signal.copy(alpha = 0.10f)),
            )
        }
    }
}

@Composable
private fun SelectionBar(
    state: MediaPickerUiState,
    onImport: () -> Unit,
    onRemoveSelection: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceOne)
            .navigationBarsPadding(),
    ) {
        if (state.selected.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(state.selected, key = { it.uri }) { item ->
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(SurfaceThree),
                        ) {
                            AsyncImage(
                                model = item.uri,
                                contentDescription = item.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .clickable { onRemoveSelection(item.uri) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove selection",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        state.selected.isEmpty() -> "Select clips to begin"
                        else -> "${state.selected.size} selected"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    text = if (state.selected.isEmpty()) {
                        "Tap a clip · hold to preview"
                    } else {
                        "≈ ${formatDurationShort(state.selectedDurationMs)} of timeline"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
            PrimaryButton(
                text = if (state.selected.isEmpty()) {
                    "Add"
                } else if (state.isAddMode) {
                    "Add ${state.selected.size} to project"
                } else {
                    "Add ${state.selected.size}"
                },
                icon = Icons.Filled.Add,
                enabled = state.canImport,
                onClick = onImport,
                modifier = Modifier.testTag("import_media_button"),
            )
        }
    }
}
