package com.cutedit.app.feature.media

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.cutedit.app.core.common.formatDurationShort
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.CutEditSnackbarHost
import com.cutedit.app.core.designsystem.CutEditTopBar
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.EmptyState
import com.cutedit.app.core.designsystem.HairlineSoft
import com.cutedit.app.core.designsystem.IconAction
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.InkElevated
import com.cutedit.app.core.designsystem.LoadingOverlay
import com.cutedit.app.core.designsystem.PrimaryButton
import com.cutedit.app.core.designsystem.SecondaryButton
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SignalSoft
import com.cutedit.app.core.designsystem.SurfaceOne
import com.cutedit.app.core.designsystem.SurfaceThree
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.core.designsystem.Timecode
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
    val currentList = if (hasAccess) {
        if (state.tab == 0) state.videos else state.photos
    } else {
        emptyList()
    }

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
                subtitle = if (state.isAddMode) {
                    state.projectName.ifBlank { "Choose more clips" }
                } else {
                    "Choose clips for your timeline"
                },
                onBack = onBack,
                actions = {
                    if (state.selected.isNotEmpty()) {
                        Text(
                            text = "${state.selected.size} selected",
                            style = MaterialTheme.typography.labelMedium,
                            color = Signal,
                        )
                        Spacer(Modifier.width(2.dp))
                    }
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
            if (!hasAccess) {
                PermissionPanel(
                    modifier = Modifier.fillMaxSize(),
                    onRequestPermission = onRequestPermission,
                    onOpenSystemPicker = onOpenSystemPicker,
                )
            } else {
                PickerTabs(
                    selectedTab = state.tab,
                    videoCount = state.videos.size,
                    photoCount = state.photos.size,
                    onTabSelected = onTabSelected,
                )
                Box(modifier = Modifier.weight(1f)) {
                    when {
                        state.isLoadingLibrary -> LibraryLoading()
                        currentList.isEmpty() -> EmptyState(
                            icon = if (state.tab == 0) CutIcons.Movie else CutIcons.Image,
                            title = if (state.tab == 0) "No videos found" else "No photos found",
                            message = if (state.tab == 0) {
                                "Your library is empty, or CutEdit can't read it. " +
                                    "You can also pick files with the system picker."
                            } else {
                                "No photos on this device yet. Use the system picker to add one " +
                                    "from cloud storage."
                            },
                            actionLabel = "Use system picker",
                            onAction = onOpenSystemPicker,
                        )
                        else -> MediaGrid(
                            items = currentList,
                            selectedUris = state.selected.map { it.uri },
                            onToggleSelection = onToggleSelection,
                            onPreview = { previewMedia = it },
                            onOpenSystemPicker = onOpenSystemPicker,
                        )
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
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Some files were skipped", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    state.partialFailure,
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

/** CapCut-style tabs: label, item count, and a cyan underline on the active one. */
@Composable
private fun PickerTabs(
    selectedTab: Int,
    videoCount: Int,
    photoCount: Int,
    onTabSelected: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 6.dp)
            .testTag("media_tabs"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PickerTab(
            label = "Videos",
            count = videoCount,
            selected = selectedTab == 0,
            onClick = { onTabSelected(0) },
        )
        Spacer(Modifier.width(22.dp))
        PickerTab(
            label = "Photos",
            count = photoCount,
            selected = selectedTab == 1,
            onClick = { onTabSelected(1) },
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "${videoCount + photoCount} items",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
        )
    }
}

@Composable
private fun PickerTab(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) TextPrimary else TextSecondary,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = count.toString(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = if (selected) Signal else TextTertiary,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(if (selected) Signal else Color.Transparent),
        )
    }
}

@Composable
private fun LibraryLoading() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = Signal, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Reading your library…",
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary,
        )
    }
}

/**
 * Edge-to-edge 3-column grid, the layout CapCut's clip picker uses: square
 * crops, one cyan badge per selected clip, duration in the corner and a
 * "system picker" cell leading the grid.
 */
@Composable
private fun MediaGrid(
    items: List<DeviceMedia>,
    selectedUris: List<String>,
    onToggleSelection: (DeviceMedia) -> Unit,
    onPreview: (DeviceMedia) -> Unit,
    onOpenSystemPicker: () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("media_grid"),
    ) {
        item(key = "system-picker") {
            SystemPickerTile(onClick = onOpenSystemPicker)
        }
        items(items, key = { it.uri }) { item ->
            MediaTile(
                media = item,
                selected = selectedUris.contains(item.uri),
                selectionIndex = selectedUris.indexOf(item.uri) + 1,
                onClick = { onToggleSelection(item) },
                onPreview = { onPreview(item) },
            )
        }
    }
}

@Composable
private fun SystemPickerTile(onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(SurfaceTwo)
            .border(1.dp, HairlineSoft, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(SignalSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = Signal,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "System",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaTile(
    media: DeviceMedia,
    selected: Boolean,
    selectionIndex: Int,
    onClick: () -> Unit,
    onPreview: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(SurfaceTwo)
            .combinedClickable(onClick = onClick, onLongClick = onPreview),
    ) {
        AsyncImage(
            model = media.uri,
            contentDescription = media.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        if (media.isVideo) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                        ),
                    )
                    .padding(horizontal = 5.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(11.dp),
                )
                Spacer(Modifier.width(2.dp))
                Timecode(text = formatTimecode(media.durationMs), color = TextPrimary)
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(5.dp)
                .size(21.dp)
                .clip(CircleShape)
                .background(if (selected) Signal else Color.Black.copy(alpha = 0.30f))
                .border(
                    width = 1.5.dp,
                    color = if (selected) Color.Transparent else Color.White.copy(alpha = 0.85f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Text(
                    text = selectionIndex.toString(),
                    color = Ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Signal.copy(alpha = 0.16f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(2.dp, Signal, shape),
            )
        }
    }
}

/** Permission gate styled like a CapCut onboarding card rather than a dialog. */
@Composable
private fun PermissionPanel(
    modifier: Modifier = Modifier,
    onRequestPermission: () -> Unit,
    onOpenSystemPicker: () -> Unit,
) {
    Column(
        modifier = modifier.padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(SurfaceOne)
                .border(1.dp, HairlineSoft, RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CutIcons.Image,
                contentDescription = null,
                tint = Signal,
                modifier = Modifier.size(36.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = "See your photo & video library",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "CutEdit only reads the clips you pick. Nothing leaves your device.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        PrimaryButton(
            text = "Allow access",
            onClick = onRequestPermission,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        SecondaryButton(
            text = "Use system picker",
            onClick = onOpenSystemPicker,
            modifier = Modifier.fillMaxWidth(),
        )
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
            .background(InkElevated)
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(HairlineSoft),
        )
        if (state.selected.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.selected, key = { it.uri }) { item ->
                    SelectedThumb(
                        media = item,
                        onRemove = { onRemoveSelection(item.uri) },
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 14.dp, top = 10.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (state.selected.isEmpty()) {
                        "Select clips to begin"
                    } else {
                        "${state.selected.size} selected"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(2.dp))
                if (state.selected.isEmpty()) {
                    Text(
                        text = "Tap a clip · hold to preview",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Timecode(
                            text = formatTimecode(state.selectedDurationMs),
                            color = Signal,
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "≈ ${formatDurationShort(state.selectedDurationMs)} · hold to preview",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            PrimaryButton(
                text = if (state.selected.isEmpty()) {
                    "Add"
                } else if (state.isAddMode) {
                    "Add ${state.selected.size} clips"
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

@Composable
private fun SelectedThumb(media: SelectedMedia, onRemove: () -> Unit) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(SurfaceThree)
            .border(1.dp, Signal.copy(alpha = 0.55f), RoundedCornerShape(7.dp)),
    ) {
        AsyncImage(
            model = media.uri,
            contentDescription = media.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.70f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove selection",
                tint = TextPrimary,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}
