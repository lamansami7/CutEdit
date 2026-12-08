package com.cutedit.app.feature.export

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.cutedit.app.core.common.formatBytes
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.CapCutDivider
import com.cutedit.app.core.designsystem.ConfirmDialog
import com.cutedit.app.core.designsystem.CutEditSnackbarHost
import com.cutedit.app.core.designsystem.CutEditTopBar
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.EmptyState
import com.cutedit.app.core.designsystem.ErrorBanner
import com.cutedit.app.core.designsystem.HairlineSoft
import com.cutedit.app.core.designsystem.Ink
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
import com.cutedit.app.core.designsystem.TimecodeTypography
import com.cutedit.app.domain.model.ExportQuality
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.timeline.TimelineCalculator
import java.io.File
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun ExportRoute(
    viewModel: ExportViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCancelDialog by remember { mutableStateOf(false) }
    var notificationAsked by remember { mutableStateOf(false) }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.startExport() }
    val requestExport: () -> Unit = {
        val needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsNotificationPermission && !notificationAsked) {
            notificationAsked = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startExport()
        }
    }

    DisposableEffect(view, state.isExporting) {
        view.keepScreenOn = state.isExporting
        onDispose { view.keepScreenOn = false }
    }

    val attemptBack: () -> Unit = {
        if (state.isExporting) showCancelDialog = true else onBack()
    }

    BackHandler(onBack = attemptBack)

    LaunchedEffect(state.settingsSaveError) {
        val message = state.settingsSaveError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.dismissSettingsError()
    }

    Scaffold(
        containerColor = Ink,
        // The top bar owns the status-bar inset; letting the Scaffold add it too left a tall
        // empty band above the title.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { CutEditSnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
        ) {
            CutEditTopBar(
                title = "Export",
                subtitle = "H.264 · AAC · MP4",
                onBack = attemptBack,
            )
            val project = state.project
            when {
                state.isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Signal, strokeWidth = 3.dp)
                }

                project == null -> EmptyState(
                    icon = CutIcons.Download,
                    title = "Nothing to export",
                    message = state.error ?: "The project could not be loaded.",
                    modifier = Modifier.weight(1f),
                    actionLabel = "Go back",
                    onAction = onBack,
                )

                else -> {
                    val durationMs = TimelineCalculator.totalDurationMs(project)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 560.dp)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 18.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                ExportSummary(
                                    projectName = project.name,
                                    aspectLabel = project.aspect.label,
                                    durationMs = durationMs,
                                    clipCount = project.clips.size,
                                    thumbnailPath = project.thumbnailPath,
                                )
                                state.error?.let { message ->
                                    ErrorBanner(message = message, onDismiss = viewModel::dismissError)
                                }
                                val result = state.result
                                if (result != null) {
                                    ExportSuccessCard(
                                        result = result,
                                        onOpen = {
                                            openVideo(context, result.shareUri) { message ->
                                                scope.launch { snackbarHostState.showSnackbar(message) }
                                            }
                                        },
                                        onShare = {
                                            shareVideo(context, result.shareUri) { message ->
                                                scope.launch { snackbarHostState.showSnackbar(message) }
                                            }
                                        },
                                    )
                                } else {
                                    if (state.isExporting) {
                                        ExportBackgroundNote(state.status)
                                    } else {
                                        ExportOptionsCard(state = state, viewModel = viewModel)
                                    }
                                    if (state.status == "Export cancelled") {
                                        Text(
                                            "Export cancelled. No file was saved.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextTertiary,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(SurfaceTwo)
                                                .padding(12.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                        ExportBottomBar(
                            state = state,
                            estimatedBytes = viewModel.estimateBytes(),
                            freeBytes = state.freeBytes,
                            onExport = requestExport,
                            onCancelExport = { showCancelDialog = true },
                            onBack = onBack,
                            onExportAgain = viewModel::exportAgain,
                        )
                    }
                }
            }
        }
    }

    if (showCancelDialog) {
        ConfirmDialog(
            title = "Cancel export?",
            message = "The encoder will stop and the unfinished file will be deleted.",
            confirmLabel = "Cancel export",
            destructive = true,
            onConfirm = {
                showCancelDialog = false
                viewModel.cancelExport()
            },
            onDismiss = { showCancelDialog = false },
        )
    }
}

/**
 * Project summary: a 16:9 still, the project name, and the three facts that
 * matter before rendering. Deliberately compact so the settings stay above the
 * fold on small phones.
 */
@Composable
private fun ExportSummary(
    projectName: String,
    aspectLabel: String,
    durationMs: Long,
    clipCount: Int,
    thumbnailPath: String?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceOne)
            .border(1.dp, HairlineSoft, RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 96.dp, height = 60.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(SurfaceThree, SurfaceTwo))),
            contentAlignment = Alignment.Center,
        ) {
            if (thumbnailPath != null) {
                AsyncImage(
                    model = File(thumbnailPath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    CutIcons.Movie,
                    contentDescription = null,
                    tint = TextTertiary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = projectName,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetaPill(aspectLabel, mono = false)
                MetaPill(formatTimecode(durationMs), mono = true)
                MetaPill("$clipCount ${if (clipCount == 1) "clip" else "clips"}", mono = false)
            }
        }
    }
}

@Composable
private fun MetaPill(text: String, mono: Boolean) {
    Text(
        text = text,
        style = if (mono) {
            TimecodeTypography.copy(fontSize = 10.sp, lineHeight = 13.sp)
        } else {
            MaterialTheme.typography.labelSmall
        },
        color = TextSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(SurfaceTwo)
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
}

@Composable
private fun ExportOptionsCard(state: ExportUiState, viewModel: ExportViewModel) {
    val project = state.project ?: return
    val settings = state.settings
    val (width, height) = settings.outputSize(project.aspect)
    Column {
        Text(
            "EXPORT SETTINGS",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.1.sp,
            modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceOne)
                .border(1.dp, HairlineSoft, RoundedCornerShape(16.dp))
                .padding(14.dp),
        ) {
            OptionRow(label = "Resolution") {
                SegmentedRows(
                    options = listOf("720p", "1080p"),
                    selectedIndex = if (settings.resolution == ExportResolution.HD_720) 0 else 1,
                    onSelect = {
                        viewModel.setResolution(
                            if (it == 0) ExportResolution.HD_720 else ExportResolution.FULL_HD_1080,
                        )
                    },
                )
            }
            CapCutDivider(Modifier.padding(vertical = 13.dp))
            OptionRow(label = "Frame rate") {
                SegmentedRows(
                    options = listOf("30 fps", "60 fps"),
                    selectedIndex = if (settings.fps >= 60) 1 else 0,
                    onSelect = { viewModel.setFps(if (it == 0) 30 else 60) },
                )
            }
            CapCutDivider(Modifier.padding(vertical = 13.dp))
            OptionRow(label = "Quality") {
                SegmentedRows(
                    options = ExportQuality.entries.map { it.label },
                    selectedIndex = ExportQuality.entries.indexOf(settings.quality),
                    onSelect = { viewModel.setQuality(ExportQuality.entries[it]) },
                )
            }
            CapCutDivider(Modifier.padding(vertical = 13.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Free space",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    formatBytes(state.freeBytes),
                    style = TimecodeTypography.copy(fontSize = 12.sp, lineHeight = 15.sp),
                    color = TextSecondary,
                )
            }
            CapCutDivider(Modifier.padding(vertical = 13.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "$width × $height",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "H.264 video · AAC audio · ${settings.fps} fps",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
                Text(
                    "~${formatBytes(viewModel.estimateBytes())}",
                    style = TimecodeTypography.copy(fontSize = 13.sp, lineHeight = 16.sp),
                    color = Signal,
                )
            }
        }
        Text(
            "Size is an estimate. Video is encoded on this device and stays private; " +
                "keep CutEdit in your recent apps until the export finishes.",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 8.dp),
        )
    }
}

@Composable
private fun OptionRow(label: String, control: @Composable () -> Unit) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
        )
        Spacer(Modifier.height(8.dp))
        control()
    }
}

@Composable
private fun ExportBackgroundNote(status: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceOne)
            .border(1.dp, HairlineSoft, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Text(
            "Rendering on this device",
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            status.ifBlank { "Preparing export…" },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Keep CutEdit open in your recent apps. Leaving the app can stop the encoder.",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
        )
    }
}

/**
 * Bottom action dock. Exactly one cyan action is ever visible: the export pill
 * before a render, replaced in place by the progress block while rendering.
 * After a successful render the card above owns the cyan share button, so this
 * dock only offers quiet follow-ups.
 */
@Composable
private fun ExportBottomBar(
    state: ExportUiState,
    estimatedBytes: Long,
    freeBytes: Long,
    onExport: () -> Unit,
    onCancelExport: () -> Unit,
    onBack: () -> Unit,
    onExportAgain: () -> Unit,
) {
    val animatedProgress by animateFloatAsState(targetValue = state.progress, label = "exportProgress")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Ink)
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        when {
            state.result != null -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = "Export again",
                    modifier = Modifier.weight(1f),
                    onClick = onExportAgain,
                )
                SecondaryButton(
                    text = "Done",
                    modifier = Modifier.weight(1f),
                    onClick = onBack,
                )
            }

            state.isExporting -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "EXPORTING",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${(animatedProgress * 100).toInt()}%",
                            style = TimecodeTypography.copy(
                                fontSize = 26.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = TextPrimary,
                        )
                    }
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onCancelExport)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = Signal,
                    trackColor = SurfaceThree,
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    state.status.ifBlank { "Preparing export…" },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            else -> {
                val settings = state.settings
                val usable = (freeBytes - 16L * 1024L * 1024L).coerceAtLeast(0L)
                val notEnoughRoom = freeBytes > 0L && estimatedBytes > usable
                if (state.canExport) {
                    Text(
                        "${settings.resolution.label} · ${settings.fps} fps · ~${formatBytes(estimatedBytes)}",
                        style = TimecodeTypography.copy(fontSize = 11.sp, lineHeight = 14.sp),
                        color = if (notEnoughRoom) com.cutedit.app.core.designsystem.Danger else TextTertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    )
                }
                if (notEnoughRoom) {
                    Text(
                        "Not enough free storage. Free some space, or export at 720p.",
                        style = MaterialTheme.typography.labelSmall,
                        color = com.cutedit.app.core.designsystem.Danger,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    )
                }
                PrimaryButton(
                    text = "Export video",
                    icon = CutIcons.Download,
                    enabled = state.canExport && !notEnoughRoom,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onExport,
                )
            }
        }
    }
}

@Composable
private fun ExportSuccessCard(
    result: ExportResultUi,
    onOpen: () -> Unit,
    onShare: () -> Unit,
) {
    var previewOpen by remember(result.shareUri) { mutableStateOf(false) }
    if (previewOpen) {
        ExportPreviewDialog(uri = result.shareUri, onDismiss = { previewOpen = false })
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceOne)
            .border(1.dp, HairlineSoft, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Signal),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Ink, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Exported",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    if (result.addedToGallery) "Saved to Gallery › Movies › CutEdit" else "Saved in CutEdit's app storage",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(SurfaceTwo)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetaPill(formatTimecode(result.durationMs), mono = true)
            MetaPill(formatBytes(result.sizeBytes), mono = true)
            MetaPill(result.displayName.substringAfterLast('.', "mp4").uppercase(Locale.US), mono = false)
        }
        Text(
            result.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        result.warnings.forEach { warning ->
            Text(
                "• $warning",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
        }
        SecondaryButton(
            text = "Preview in app",
            icon = CutIcons.Movie,
            modifier = Modifier.fillMaxWidth(),
            onClick = { previewOpen = true },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(
                text = "Open",
                icon = Icons.Filled.PlayArrow,
                modifier = Modifier.weight(1f),
                onClick = onOpen,
            )
            PrimaryButton(
                text = "Share",
                icon = Icons.Filled.Share,
                modifier = Modifier.weight(1f),
                onClick = onShare,
            )
        }
    }
}

/** Plays the encoded file itself, so the result can be checked before leaving CutEdit. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun ExportPreviewDialog(uri: Uri, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            val context = LocalContext.current
            val player = remember(uri) {
                ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(uri))
                    repeatMode = Player.REPEAT_MODE_ONE
                    prepare()
                    playWhenReady = true
                }
            }
            DisposableEffect(player) {
                onDispose { player.release() }
            }
            AndroidView(
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        this.player = player
                        useController = true
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape),
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Close preview",
                    tint = Color.White,
                )
            }
        }
    }
}

private fun openVideo(context: Context, uri: Uri, onError: (String) -> Unit) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "video/mp4")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        clipData = ClipData.newRawUri("CutEdit export", uri)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Open export")) }
        .onFailure { onError("No app on this device can open the exported video.") }
}

private fun shareVideo(context: Context, uri: Uri, onError: (String) -> Unit) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        clipData = ClipData.newRawUri("CutEdit export", uri)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Share export")) }
        .onFailure { onError("No app on this device can share the exported video.") }
}
