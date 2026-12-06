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
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.ConfirmDialog
import com.cutedit.app.core.designsystem.CutEditSnackbarHost
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.Danger
import com.cutedit.app.core.designsystem.EmptyState
import com.cutedit.app.core.designsystem.ErrorBanner
import com.cutedit.app.core.designsystem.Hairline
import com.cutedit.app.core.designsystem.HairlineSoft
import com.cutedit.app.core.designsystem.IconAction
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.Mint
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
import com.cutedit.app.domain.model.ExportQuality
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.model.ProjectAspect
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
        snackbarHost = { CutEditSnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            ExportTopBar(onBack = attemptBack)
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
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            ProjectHeader(
                                projectName = project.name,
                                aspect = project.aspect,
                                durationMs = com.cutedit.app.domain.timeline.TimelineCalculator.totalDurationMs(project),
                                clipCount = project.clips.size,
                                thumbnailPath = project.thumbnailPath,
                            )
                            state.error?.let { message ->
                                ErrorBanner(message = message, onDismiss = viewModel::dismissError)
                            }
                            state.result?.let { result ->
                                ExportSuccessCard(
                                    result = result,
                                    onOpen = { openVideo(context, result.shareUri) { message -> scope.launch { snackbarHostState.showSnackbar(message) } } },
                                    onShare = { shareVideo(context, result.shareUri) { message -> scope.launch { snackbarHostState.showSnackbar(message) } } },
                                )
                            }
                            if (state.result == null) {
                                if (state.isExporting) {
                                    ExportingCard(state, onCancel = { showCancelDialog = true })
                                } else {
                                    ExportSettingsCard(state, viewModel)
                                    if (state.status == "Export cancelled") {
                                        Text(
                                            "Export cancelled. No file was saved.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextTertiary,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(SurfaceTwo)
                                                .padding(12.dp),
                                        )
                                    }
                                    PrimaryButton(
                                        text = "Export video",
                                        icon = CutIcons.Download,
                                        enabled = state.canExport,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = requestExport,
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                    if (state.result != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Ink)
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SecondaryButton(
                                text = "Export again",
                                modifier = Modifier.weight(1f),
                                onClick = viewModel::exportAgain,
                            )
                            PrimaryButton(
                                text = "Done",
                                modifier = Modifier.weight(1f),
                                onClick = onBack,
                            )
                        }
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

@Composable
private fun ExportTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .height(52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            container = SurfaceTwo,
            size = 38,
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text("Export", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Text(
                "H.264 · AAC · MP4",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
    }
}

@Composable
private fun ProjectHeader(
    projectName: String,
    aspect: ProjectAspect,
    durationMs: Long,
    clipCount: Int,
    thumbnailPath: String?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceOne)
            .border(1.dp, HairlineSoft, RoundedCornerShape(18.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 104.dp, height = 68.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        listOf(SurfaceThree, SurfaceTwo),
                    ),
                ),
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
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                projectName,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetaPill(aspect.label)
                MetaPill(formatTimecode(durationMs))
                MetaPill("$clipCount ${if (clipCount == 1) "clip" else "clips"}")
            }
        }
    }
}

@Composable
private fun MetaPill(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(SurfaceTwo)
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
}

@Composable
private fun ExportSettingsCard(state: ExportUiState, viewModel: ExportViewModel) {
    val project = state.project ?: return
    val settings = state.settings
    val (width, height) = settings.outputSize(project.aspect)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceOne)
            .border(1.dp, HairlineSoft, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Resolution", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        SegmentedRows(
            options = listOf("720p", "1080p"),
            selectedIndex = if (settings.resolution == ExportResolution.HD_720) 0 else 1,
            onSelect = {
                viewModel.setResolution(if (it == 0) ExportResolution.HD_720 else ExportResolution.FULL_HD_1080)
            },
        )
        Text("Frame rate", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        SegmentedRows(
            options = listOf("30 fps", "60 fps"),
            selectedIndex = if (settings.fps >= 60) 1 else 0,
            onSelect = { viewModel.setFps(if (it == 0) 30 else 60) },
        )
        if (settings.fps >= 60) {
            Text(
                "60 fps is used when the source clips and device encoder support it.",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
        Text("Quality", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        SegmentedRows(
            options = listOf("Standard", "High", "Maximum"),
            selectedIndex = ExportQuality.entries.indexOf(settings.quality),
            onSelect = { viewModel.setQuality(ExportQuality.entries[it]) },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceTwo)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "$width × $height · ${settings.fps} fps",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                )
                Text(
                    "H.264 video + AAC audio",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
            Text(
                "~${formatBytes(viewModel.estimateBytes())}",
                style = MaterialTheme.typography.labelMedium,
                color = Mint,
            )
        }
        Text(
            "The final size can differ from this estimate. Export keeps running in the background; keep CutEdit in your recent apps until it finishes.",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
        )
    }
}

@Composable
private fun ExportingCard(state: ExportUiState, onCancel: () -> Unit) {
    val animatedProgress by animateFloatAsState(
        targetValue = state.progress,
        label = "exportProgress",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceOne)
            .border(1.dp, Signal.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "${(animatedProgress * 100).toInt()}%",
            style = MaterialTheme.typography.displaySmall,
            color = Signal,
            fontWeight = FontWeight.Bold,
        )
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = Signal,
            trackColor = SurfaceThree,
        )
        Text(
            state.status.ifBlank { "Preparing export…" },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
        SecondaryButton(
            text = "Cancel export",
            icon = Icons.Filled.Close,
            contentColor = Danger,
            modifier = Modifier.fillMaxWidth(),
            onClick = onCancel,
        )
    }
}

@Composable
private fun ExportSuccessCard(
    result: ExportResultUi,
    onOpen: () -> Unit,
    onShare: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceOne)
            .border(1.dp, Mint.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Mint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Mint, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Export complete", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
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
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceTwo)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetaPill(formatTimecode(result.durationMs))
            MetaPill(formatBytes(result.sizeBytes))
            MetaPill(result.displayName.substringAfterLast('.', "mp4").uppercase(Locale.US))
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

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val megabytes = bytes / (1024.0 * 1024.0)
    return if (megabytes >= 1000) {
        String.format(Locale.US, "%.1f GB", megabytes / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", megabytes)
    }
}
