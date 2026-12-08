@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.cutedit.app.feature.editor

import android.net.Uri
import android.view.LayoutInflater
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.cutedit.app.R
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.SecondaryButton
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.Violet
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.domain.model.FilterPreset
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.OverlayAlign
import com.cutedit.app.domain.model.OverlayFont
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.TextOverlay
import com.cutedit.app.domain.model.TransitionType
import com.cutedit.app.domain.model.VideoClip
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import androidx.media3.exoplayer.ExoPlayer

@Composable
fun PreviewPane(
    state: EditorUiState,
    player: ExoPlayer,
    onTogglePlayback: () -> Unit,
    onSelectText: (String) -> Unit,
    onMoveText: (String, Float, Float) -> Unit,
    onRetryPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val project = state.project ?: return
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            // The stage is almost always taller than a 16:9 frame. A low-key cyan and
            // violet wash gives that area depth instead of looking like dead space.
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Signal.copy(alpha = 0.075f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.46f),
                        radius = size.width * 0.75f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Violet.copy(alpha = 0.05f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.86f),
                        radius = size.width * 0.6f,
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val aspect = project.aspect.ratio
        val availableWidth = maxWidth
        val availableHeight = maxHeight
        var previewWidth = availableWidth
        var previewHeight = previewWidth / aspect
        if (previewHeight > availableHeight) {
            previewHeight = availableHeight
            previewWidth = previewHeight * aspect
        }
        val placement = state.playheadPlacement
        val clip = placement?.clip
        val asset = state.playheadAsset
        val missing = asset == null || asset.id in state.unavailableAssetIds
        val transition = state.transitionPreview

        val previewShape = RoundedCornerShape(15.dp)
        Box(
            modifier = Modifier
                .width(previewWidth)
                .height(previewHeight)
                .shadow(22.dp, previewShape)
                .clip(previewShape)
                .background(Color.Black)
                .border(1.dp, Color.White.copy(alpha = 0.10f), previewShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .graphicsLayer {
                        if (transition != null && clip != null) {
                            when (transition.type) {
                                TransitionType.SLIDE -> {
                                    translationX = (1f - transition.progress) * size.width
                                }
                                TransitionType.ZOOM -> {
                                    val scale = 1f + 0.28f * (1f - transition.progress)
                                    scaleX = scale
                                    scaleY = scale
                                }
                                else -> Unit
                            }
                        }
                    },
            ) {
                when {
                    missing || clip == null -> MissingPreview(message = "Media unavailable")
                    clip.kind == MediaKind.IMAGE -> {
                        val imageAsset = requireNotNull(asset)
                        AsyncImage(
                            model = imageAsset.localPath?.takeIf { it.isNotBlank() }?.let(::File)
                                ?: Uri.parse(imageAsset.uri),
                            contentDescription = imageAsset.displayName,
                            contentScale = ContentScale.Crop,
                            colorFilter = imageColorFilter(clip),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val scaleX = 1f / (1f - clip.cropLeft - clip.cropRight)
                                    val scaleY = 1f / (1f - clip.cropTop - clip.cropBottom)
                                    this.scaleX = scaleX
                                    this.scaleY = scaleY
                                    val centerX = (clip.cropLeft + 1f - clip.cropRight) / 2f
                                    val centerY = (clip.cropBottom + 1f - clip.cropTop) / 2f
                                    translationX = -(centerX - 0.5f) * size.width * scaleX
                                    translationY = -(centerY - 0.5f) * size.height * scaleY
                                    rotationZ = clip.rotationDegrees.toFloat()
                                },
                        )
                    }
                    else -> VideoSurface(player = player)
                }
            }

            if (!missing) {
                TextOverlays(
                    overlays = state.activeOverlays,
                    project = project,
                    selectedTextId = state.selectedTextId,
                    onSelect = onSelectText,
                    onMove = onMoveText,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (transition != null) {
                // Match the export alpha ramp exactly: both Fade and Dissolve go fully dark at
                // progress 0, with no 72% preview-only floor.
                val scrimAlpha = when (transition.type) {
                    TransitionType.FADE, TransitionType.DISSOLVE -> 1f - transition.progress
                    else -> 0f
                }
                if (scrimAlpha > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = scrimAlpha)),
                    )
                }
            }

            if (!state.isPlaying && !state.previewUnavailable) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .shadow(18.dp, CircleShape, ambientColor = Signal, spotColor = Signal)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF5CF5FF), Signal, Color(0xFF04A8BC))))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                        .clickable(onClick = onTogglePlayback),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Play",
                        tint = com.cutedit.app.core.designsystem.Ink,
                        modifier = Modifier.size(29.dp),
                    )
                }
            }

            // A hairline progress bar makes scrubbing state readable even when the badge
            // in the corner is unnoticed.
            val duration = state.durationMs.coerceAtLeast(1L)
            val progress = (state.playheadMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.14f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.5.dp)
                        .background(Signal),
                )
            }

            if (asset != null && clip != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PreviewBadge(
                        text = if (clip.kind == MediaKind.IMAGE) "Photo" else "Video",
                    )
                    if (clip.filter != FilterPreset.ORIGINAL) {
                        PreviewBadge(text = clip.filter.label)
                    }
                    if (clip.speed != 1f) {
                        PreviewBadge(text = "${formatSpeed(clip.speed)}×")
                    }
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                ) {
                    PreviewBadge(text = project.aspect.label)
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                ) {
                    PreviewBadge(text = formatTimecode(state.playheadMs))
                }
            }

            if (state.previewUnavailable) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            CutIcons.Image,
                            contentDescription = null,
                            tint = Signal,
                            modifier = Modifier.size(26.dp),
                        )
                        Text(
                            "Preview unavailable",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        Text(
                            "Your edit is safe. Try the preview again.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        SecondaryButton(
                            text = "Try again",
                            onClick = onRetryPreview,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun formatSpeed(speed: Float): String =
    if (speed == speed.toInt().toFloat()) speed.toInt().toString() else String.format(Locale.US, "%.2f", speed)

@Composable
private fun PreviewBadge(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = TextPrimary.copy(alpha = 0.94f),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.52f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun MissingPreview(message: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            CutIcons.Image,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(30.dp),
        )
        Text(message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun VideoSurface(player: ExoPlayer) {
    val context = LocalContext.current
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            LayoutInflater.from(ctx).inflate(R.layout.view_player, null) as PlayerView
        },
        update = { view ->
            if (view.player !== player) view.player = player
            view.useController = false
            view.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
        },
        onRelease = { view -> view.player = null },
    )
    // Pause rendering while the activity is not visible.
    DisposableEffect(player) {
        onDispose { player.pause() }
    }
}

@Composable
private fun TextOverlays(
    overlays: List<TextOverlay>,
    project: Project,
    selectedTextId: String?,
    onSelect: (String) -> Unit,
    onMove: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        overlays.forEach { overlay ->
            keyedOverlay(overlay, heightPx, project, selectedTextId, widthPx, onSelect, onMove, density)
        }
    }
}

@Composable
private fun keyedOverlay(
    overlay: TextOverlay,
    frameHeightPx: Float,
    project: Project,
    selectedTextId: String?,
    frameWidthPx: Float,
    onSelect: (String) -> Unit,
    onMove: (String, Float, Float) -> Unit,
    density: androidx.compose.ui.unit.Density,
) {
    val selected = overlay.id == selectedTextId
    val fontSizePx = frameHeightPx * overlay.fontSizeFraction.coerceIn(0.02f, 0.2f)
    val fontSize = (fontSizePx / (density.density * density.fontScale)).sp
    val paddingPx = fontSizePx * 0.38f
    val paddingDp = with(density) { paddingPx.toDp() }
    val latest = rememberUpdatedState(overlay)
    val textAlign = when (overlay.align) {
        OverlayAlign.START -> TextAlign.Start
        OverlayAlign.CENTER -> TextAlign.Center
        OverlayAlign.END -> TextAlign.End
    }
    val fontFamily = when (overlay.font) {
        OverlayFont.SANS -> FontFamily.SansSerif
        OverlayFont.SERIF -> FontFamily.Serif
        OverlayFont.MONO -> FontFamily.Monospace
        OverlayFont.DISPLAY -> FontFamily.SansSerif
    }
    Layout(
        content = {
            Box(
                modifier = Modifier
                    .then(
                        if (overlay.backgroundEnabled) {
                            Modifier
                                .background(
                                    Color(overlay.backgroundColorArgb),
                                    RoundedCornerShape((fontSizePx * 0.12f / density.density).dp),
                                )
                                .padding(horizontal = paddingDp, vertical = paddingDp * 0.6f)
                        } else {
                            Modifier
                        },
                    )
                    .then(
                        if (selected) {
                            Modifier
                                .border(1.dp, Signal.copy(alpha = 0.9f), RoundedCornerShape(6.dp))
                                .padding(2.dp)
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(overlay.id) }
                    .pointerInput(overlay.id, selected) {
                        if (!selected) return@pointerInput
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val current = latest.value
                            onMove(
                                current.id,
                                (current.xFraction + dragAmount.x / frameWidthPx).coerceIn(0.04f, 0.96f),
                                (current.yFraction + dragAmount.y / frameHeightPx).coerceIn(0.04f, 0.96f),
                            )
                        }
                    },
            ) {
                Text(
                    text = overlay.text.ifBlank { "Your text" },
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.12f,
                    color = Color(overlay.colorArgb),
                    textAlign = textAlign,
                    fontFamily = fontFamily,
                    fontWeight = if (overlay.font == OverlayFont.DISPLAY) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        shadow = if (!overlay.backgroundEnabled) {
                            Shadow(Color.Black.copy(alpha = 0.7f), offset = androidx.compose.ui.geometry.Offset(0f, 2f), blurRadius = 6f)
                        } else {
                            null
                        },
                    ),
                )
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val placeable = measurables.first().measure(
            Constraints(maxWidth = (constraints.maxWidth * 0.9f).toInt().coerceAtLeast(40)),
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            val centerX = (overlay.xFraction * constraints.maxWidth).roundToInt()
            val centerY = (overlay.yFraction * constraints.maxHeight).roundToInt()
            val maxX = (constraints.maxWidth - placeable.width).coerceAtLeast(0)
            val maxY = (constraints.maxHeight - placeable.height).coerceAtLeast(0)
            placeable.place(
                x = (centerX - placeable.width / 2).coerceIn(0, maxX),
                y = (centerY - placeable.height / 2).coerceIn(0, maxY),
            )
        }
    }
}

private fun imageColorFilter(clip: VideoClip): ColorFilter? {
    val androidMatrix = android.graphics.ColorMatrix()
    fun post(block: android.graphics.ColorMatrix.() -> Unit) {
        androidMatrix.postConcat(android.graphics.ColorMatrix().apply(block))
    }
    when (clip.filter) {
        FilterPreset.ORIGINAL -> Unit
        FilterPreset.WARM -> post { setScale(1.10f, 1.02f, 0.90f, 1f) }
        FilterPreset.COOL -> post { setScale(0.90f, 1.01f, 1.12f, 1f) }
        FilterPreset.VINTAGE -> {
            post { setScale(1.08f, 0.98f, 0.82f, 1f) }
            post { setSaturation(0.75f) }
        }
        FilterPreset.CINEMATIC -> {
            post { setScale(1.04f, 0.99f, 1.03f, 1f) }
            post {
                val c = 1.18f
                val translate = (1f - c) * 127.5f
                set(
                    floatArrayOf(
                        c, 0f, 0f, 0f, translate,
                        0f, c, 0f, 0f, translate,
                        0f, 0f, c, 0f, translate,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
            }
        }
        FilterPreset.MONOCHROME -> post { setSaturation(0f) }
    }
    if (clip.saturation != 0f) post { setSaturation(1f + clip.saturation) }
    if (clip.brightness != 0f) {
        post {
            val offset = clip.brightness * 100f
            set(
                floatArrayOf(
                    1f, 0f, 0f, 0f, offset,
                    0f, 1f, 0f, 0f, offset,
                    0f, 0f, 1f, 0f, offset,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
        }
    }
    if (clip.contrast != 0f) {
        post {
            val c = 1f + clip.contrast
            val translate = (1f - c) * 127.5f
            set(
                floatArrayOf(
                    c, 0f, 0f, 0f, translate,
                    0f, c, 0f, 0f, translate,
                    0f, 0f, c, 0f, translate,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
        }
    }
    val hasFilter = clip.filter != FilterPreset.ORIGINAL ||
        clip.saturation != 0f || clip.brightness != 0f || clip.contrast != 0f
    if (!hasFilter) return null
    return ColorFilter.colorMatrix(ColorMatrix(androidMatrix.array))
}
