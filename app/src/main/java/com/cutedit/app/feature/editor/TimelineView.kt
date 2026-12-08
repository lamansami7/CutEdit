package com.cutedit.app.feature.editor

import android.graphics.Paint
import android.text.TextPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.AudioClipColor
import com.cutedit.app.core.designsystem.AudioLaneAccent
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.Hairline
import com.cutedit.app.core.designsystem.HairlineSoft
import com.cutedit.app.core.designsystem.IconAction
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextClipColor
import com.cutedit.app.core.designsystem.TextLaneAccent
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.core.designsystem.TimecodeTypography
import com.cutedit.app.core.designsystem.TimelineBackground
import com.cutedit.app.core.designsystem.VideoClipColor
import com.cutedit.app.core.designsystem.VideoLaneAccent
import com.cutedit.app.domain.model.AudioClip
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.TextOverlay
import com.cutedit.app.domain.model.VideoClip
import com.cutedit.app.domain.timeline.ClipPlacement
import com.cutedit.app.domain.timeline.TimelineCalculator
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val RulerHeight = 24.dp
private val VideoLaneHeight = 54.dp
private val AudioLaneHeight = 30.dp
private val TextLaneHeight = 30.dp
private val LaneGap = 5.dp
private const val BASE_DP_PER_SECOND = 62f
private val StartPadding = 12.dp
private val TimelineBodyHeight = RulerHeight + VideoLaneHeight + LaneGap * 2 + AudioLaneHeight + TextLaneHeight + 6.dp

@Composable
fun TimelineSection(
    state: EditorUiState,
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    onSelectClip: (String) -> Unit,
    onSelectText: (String) -> Unit,
    onSelectAudio: (String) -> Unit,
    onTrim: (String, Long, Long) -> Unit,
    onReorderClip: (String, Int) -> Unit,
    onMoveAudio: (String, Long) -> Unit,
    onMoveText: (String, Long, Long) -> Unit,
    onOpenText: () -> Unit,
    onOpenAudio: () -> Unit,
    onAddMedia: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val project = state.project ?: return
    val duration = state.durationMs.coerceAtLeast(0L)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TimelineBackground)
            .border(1.dp, HairlineSoft, RoundedCornerShape(14.dp)),
    ) {
        TimelineHeader(
            durationMs = duration,
            zoom = zoom,
            onZoomChange = onZoomChange,
            onOpenText = onOpenText,
            onOpenAudio = onOpenAudio,
            hasClips = project.clips.isNotEmpty(),
        )
        Row(modifier = Modifier.fillMaxWidth().height(TimelineBodyHeight)) {
            LaneLabels()
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                val density = LocalDensity.current
                val viewportWidth = maxWidth
                val pxPerSecond = with(density) { (BASE_DP_PER_SECOND * zoom).dp.toPx() }
                val pxPerMs = pxPerSecond / 1000f
                val startPadPx = with(density) { StartPadding.toPx() }
                // Extra room at the end of the track for the add-media tile that
                // CapCut keeps after the last clip.
                val trailingRoomPx = with(density) { 56.dp.toPx() }
                val contentWidthPx = maxOf(
                    startPadPx * 2 + duration * pxPerMs + trailingRoomPx,
                    with(density) { viewportWidth.toPx() },
                )
                val contentWidth = with(density) { contentWidthPx.toDp() }
                val scrollState = rememberScrollState()

                LaunchedEffect(state.playheadMs, state.isPlaying, zoom, viewportWidth) {
                    if (!state.isPlaying) return@LaunchedEffect
                    val x = startPadPx + state.playheadMs * pxPerMs
                    val leftEdge = scrollState.value + startPadPx
                    val rightEdge = scrollState.value + contentWidthPx - startPadPx
                    if (x < leftEdge || x > rightEdge) {
                        val target = (x - contentWidthPx * 0.35f).roundToInt()
                            .coerceIn(0, scrollState.maxValue)
                        scrollState.scrollTo(target)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(scrollState),
                ) {
                    Box(modifier = Modifier.width(contentWidth)) {
                        Column {
                            TimelineRuler(
                                widthPx = contentWidthPx,
                                pxPerSecond = pxPerSecond,
                                startPadPx = startPadPx,
                                durationMs = duration,
                                onSeek = { position ->
                                    val snapped = TimelineCalculator.snapPosition(project, position)
                                    onSeek(snapped.coerceIn(0L, duration))
                                },
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(VideoLaneHeight)
                                    .background(TimelineBackground)
                                    .padding(start = StartPadding, end = StartPadding),
                            ) {
                                VideoLane(
                                    project = project,
                                    state = state,
                                    pxPerMs = pxPerMs,
                                    pxPerSecond = pxPerSecond,
                                    onSelectClip = onSelectClip,
                                    onTrim = onTrim,
                                    onReorderClip = onReorderClip,
                                    onAddMedia = onAddMedia,
                                )
                            }
                            Spacer(Modifier.height(LaneGap))
                            AudioLane(
                                project = project,
                                state = state,
                                pxPerMs = pxPerMs,
                                onSelectAudio = onSelectAudio,
                                onMoveAudio = onMoveAudio,
                                onOpenAudio = onOpenAudio,
                            )
                            Spacer(Modifier.height(LaneGap))
                            TextLane(
                                project = project,
                                state = state,
                                pxPerMs = pxPerMs,
                                onSelectText = onSelectText,
                                onMoveText = onMoveText,
                                onOpenText = onOpenText,
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                        PlayheadOverlay(
                            playheadMs = state.playheadMs,
                            pxPerMs = pxPerMs,
                            startPadPx = startPadPx,
                            contentHeight = RulerHeight + VideoLaneHeight + LaneGap * 2 +
                                AudioLaneHeight + TextLaneHeight + 6.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineHeader(
    durationMs: Long,
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    onOpenText: () -> Unit,
    onOpenAudio: () -> Unit,
    hasClips: Boolean,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .padding(start = 10.dp, end = 6.dp),
    ) {
        // The label is decoration. Drop it on narrow landscape columns so the
        // zoom controls never clip at large font scales.
        val showLabel = maxWidth >= 330.dp
        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            if (showLabel) {
                Text(
                    "TIMELINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                formatTimecode(durationMs),
                style = TimecodeTypography,
                color = TextSecondary,
            )
            Spacer(Modifier.weight(1f))
        IconAction(
            icon = CutIcons.Text,
            contentDescription = "Add text",
            onClick = onOpenText,
            enabled = hasClips,
            size = 34,
            container = Color.Transparent,
            tint = TextSecondary,
        )
        IconAction(
            icon = CutIcons.Music,
            contentDescription = "Add music",
            onClick = onOpenAudio,
            enabled = hasClips,
            size = 34,
            container = Color.Transparent,
            tint = TextSecondary,
        )
        IconAction(
            icon = CutIcons.ZoomOut,
            contentDescription = "Zoom out",
            onClick = { onZoomChange((zoom - 0.25f).coerceAtLeast(0.35f)) },
            enabled = zoom > 0.36f,
            size = 34,
            container = Color.Transparent,
            tint = TextSecondary,
        )
        IconAction(
            icon = CutIcons.ZoomIn,
            contentDescription = "Zoom in",
            onClick = { onZoomChange((zoom + 0.25f).coerceAtMost(4f)) },
            enabled = zoom < 3.99f,
            size = 34,
            container = Color.Transparent,
            tint = TextSecondary,
        )
        }
    }
}

@Composable
private fun LaneLabels() {
    Column(
        modifier = Modifier
            .width(30.dp)
            .background(TimelineBackground),
    ) {
        Spacer(Modifier.height(RulerHeight))
        LaneGlyph(CutIcons.Movie, VideoLaneHeight, VideoLaneAccent)
        Spacer(Modifier.height(LaneGap))
        LaneGlyph(CutIcons.GraphicEq, AudioLaneHeight, AudioLaneAccent)
        Spacer(Modifier.height(LaneGap))
        LaneGlyph(CutIcons.Text, TextLaneHeight, TextLaneAccent)
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun LaneGlyph(icon: androidx.compose.ui.graphics.vector.ImageVector, height: androidx.compose.ui.unit.Dp, tint: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint.copy(alpha = 0.8f), modifier = Modifier.size(13.dp))
    }
}

@Composable
private fun TimelineRuler(
    widthPx: Float,
    pxPerSecond: Float,
    startPadPx: Float,
    durationMs: Long,
    onSeek: (Long) -> Unit,
) {
    val density = LocalDensity.current
    val textPaint = remember(pxPerSecond, density) {
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(150, 169, 168, 184)
            textSize = with(density) { 9.sp.toPx() }
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        }
    }
    val majorInterval = remember(pxPerSecond, density) {
        val minSpacing = with(density) { 46.dp.toPx() }
        listOf(1, 2, 5, 10, 15, 30, 60, 120).firstOrNull { it * pxPerSecond >= minSpacing } ?: 300
    }
    Box(
        modifier = Modifier
            .width(with(density) { widthPx.toDp() })
            .height(RulerHeight)
            .background(TimelineBackground)
            .pointerInput(durationMs, pxPerSecond, startPadPx) {
                detectTapGestures { offset ->
                    val ms = ((offset.x - startPadPx) / pxPerSecond * 1000f).roundToLong()
                    onSeek(ms.coerceAtLeast(0L))
                }
            }
            .pointerInput(durationMs, pxPerSecond, startPadPx) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val ms = ((change.position.x - startPadPx) / pxPerSecond * 1000f).roundToLong()
                    onSeek(ms.coerceAtLeast(0L))
                }
            }
            .drawBehindRuler(
                durationMs = durationMs,
                pxPerSecond = pxPerSecond,
                startPadPx = startPadPx,
                majorInterval = majorInterval,
                textPaint = textPaint,
            ),
    )
}

private fun Modifier.drawBehindRuler(
    durationMs: Long,
    pxPerSecond: Float,
    startPadPx: Float,
    majorInterval: Int,
    textPaint: TextPaint,
): Modifier = this.then(
    Modifier.drawBehind {
        val totalSeconds = durationMs / 1000f
        var second = 0
        while (second <= totalSeconds + 0.01f) {
            val x = startPadPx + second * pxPerSecond
            val major = second % majorInterval == 0
            drawLine(
                color = if (major) Hairline else HairlineSoft,
                start = Offset(x, if (major) size.height * 0.48f else size.height * 0.7f),
                end = Offset(x, size.height),
                strokeWidth = if (major) 1.2f else 1f,
            )
            if (major) {
                drawContext.canvas.nativeCanvas.drawText(
                    formatTimecode(second * 1000L),
                    x + 3.dp.toPx(),
                    size.height * 0.52f,
                    textPaint,
                )
            }
            second += if (pxPerSecond > 160f) 1 else maxOf(1, majorInterval / 5)
        }
    },
)

@Composable
private fun VideoLane(
    project: Project,
    state: EditorUiState,
    pxPerMs: Float,
    pxPerSecond: Float,
    onSelectClip: (String) -> Unit,
    onTrim: (String, Long, Long) -> Unit,
    onReorderClip: (String, Int) -> Unit,
    onAddMedia: () -> Unit,
) {
    if (project.clips.isEmpty()) {
        LaneHint("Add a video or photo to start")
        return
    }
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(8.dp)),
    ) {
        TimelineCalculator.layOut(project).forEach { placement ->
            val width = (placement.durationMs * pxPerMs / 1f).coerceAtLeast(2f)
            ClipBlock(
                placement = placement,
                project = project,
                selected = state.selectedClipId == placement.clip.id,
                showBadges = state.showClipBadges,
                widthDp = with(LocalDensity.current) { width.toDp() },
                clipWidthPx = width,
                pxPerMs = pxPerMs,
                canTrim = true,
                onSelect = { onSelectClip(placement.clip.id) },
                onTrim = onTrim,
                onReorder = { steps -> onReorderClip(placement.clip.id, steps) },
                modifier = Modifier
                    .width(with(LocalDensity.current) { width.toDp() })
                    .fillMaxHeight(),
            )
        }
        AddClipTile(onClick = onAddMedia)
    }
}

/** The trailing add-clip tile CapCut keeps at the end of the main track. */
@Composable
private fun AddClipTile(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(34.dp)
            .fillMaxHeight()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(SurfaceTwo)
            .border(1.dp, Hairline, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Add,
            contentDescription = "Add media",
            tint = TextSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ClipBlock(
    placement: ClipPlacement,
    project: Project,
    selected: Boolean,
    showBadges: Boolean,
    widthDp: androidx.compose.ui.unit.Dp,
    clipWidthPx: Float,
    pxPerMs: Float,
    canTrim: Boolean,
    onSelect: () -> Unit,
    onTrim: (String, Long, Long) -> Unit,
    onReorder: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clip = placement.clip
    val asset = project.asset(clip.assetId)
    val latestClip by rememberUpdatedState(clip)
    var dragOffset by remember(clip.id) { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val widthPx = with(density) { widthDp.toPx() }
    Box(
        modifier = modifier
            .padding(1.dp)
            .graphicsLayer { translationX = dragOffset }
            .clip(RoundedCornerShape(6.dp))
            .background(VideoClipColor)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Signal else Hairline,
                shape = RoundedCornerShape(6.dp),
            )
            .draggable(
                state = rememberDraggableState { delta -> dragOffset += delta },
                orientation = androidx.compose.foundation.gestures.Orientation.Horizontal,
                onDragStopped = {
                    val steps = if (clipWidthPx > 1f) {
                        (dragOffset / clipWidthPx).roundToInt()
                    } else {
                        0
                    }
                    dragOffset = 0f
                    if (steps != 0) onReorder(steps)
                },
            )
            .clickable(onClick = onSelect),
    ) {
        if (asset != null && widthDp > 20.dp) {
            AsyncImage(
                model = asset.localPath?.let { File(it) } ?: asset.uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                alpha = 0.85f,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Black.copy(alpha = 0.18f), Color.Black.copy(alpha = 0.42f)),
                    ),
                ),
        ) {
            if (widthDp > 58.dp) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(
                            start = if (selected) 16.dp else 5.dp,
                            end = 5.dp,
                            top = 4.dp,
                            bottom = 4.dp,
                        )
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.Black.copy(alpha = 0.42f))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (clip.kind == MediaKind.IMAGE) {
                        Icon(CutIcons.Image, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(10.dp))
                    }
                    Text(
                        clipLabel(asset?.displayName, placement.index),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (widthDp > 36.dp) {
                Text(
                    text = formatTimecode(clip.durationMs),
                    style = TimecodeTypography.copy(fontSize = 9.sp, lineHeight = 11.sp),
                    color = TextPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = if (selected) 16.dp else 4.dp, bottom = 3.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 3.dp, vertical = 1.dp),
                )
            }
            if (showBadges && widthDp > 74.dp) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(start = 4.dp, end = if (selected) 16.dp else 4.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (clip.speed != 1f) Badge("${trimSpeed(clip.speed)}×", Signal)
                    if (clip.isMuted || clip.volume == 0f) Badge("MUTE", TextSecondary)
                    if (clip.transition.isActive) Badge(clip.transition.type.label.take(4), Signal)
                }
            }
        }

        if (selected && canTrim && widthDp > 32.dp) {
            // Photos have no source in-point; their left handle is intentionally absent.
            if (clip.kind != MediaKind.IMAGE) {
                TrimHandle(
                    modifier = Modifier.align(Alignment.CenterStart),
                    pxPerMs = pxPerMs,
                    speed = clip.speed,
                    onDelta = { deltaMs ->
                        val current = latestClip
                        onTrim(
                            current.id,
                            (current.trimStartMs + deltaMs).coerceAtLeast(0L),
                            current.trimEndMs,
                        )
                    },
                )
            }
            TrimHandle(
                modifier = Modifier.align(Alignment.CenterEnd),
                pxPerMs = pxPerMs,
                speed = clip.speed,
                onDelta = { deltaMs ->
                    val current = latestClip
                    onTrim(
                        current.id,
                        current.trimStartMs,
                        (current.trimEndMs + deltaMs).coerceAtLeast(current.trimStartMs + 33L),
                    )
                },
            )
        }
    }
}

@Composable
private fun TrimHandle(
    modifier: Modifier = Modifier,
    pxPerMs: Float,
    speed: Float,
    onDelta: (Long) -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(12.dp)
            .pointerInput(pxPerMs, speed) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val timelineDelta = dragAmount.x / pxPerMs
                    onDelta((timelineDelta * speed).roundToLong())
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(Signal),
        )
    }
}

@Composable
private fun AudioLane(
    project: Project,
    state: EditorUiState,
    pxPerMs: Float,
    onSelectAudio: (String) -> Unit,
    onMoveAudio: (String, Long) -> Unit,
    onOpenAudio: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(AudioLaneHeight)
            .background(TimelineBackground),
    ) {
        if (project.audioClips.isEmpty()) {
            LaneHint("Add music or a voice-over", onClick = onOpenAudio)
            return@Box
        }
        project.audioClips.forEach { audio ->
            AudioBlock(
                audio = audio,
                title = project.asset(audio.assetId)?.displayName ?: "Music",
                selected = state.selectedAudioId == audio.id,
                pxPerMs = pxPerMs,
                onSelect = { onSelectAudio(audio.id) },
                onMove = { newStart -> onMoveAudio(audio.id, newStart) },
            )
        }
    }
}

@Composable
private fun AudioBlock(
    audio: AudioClip,
    title: String,
    selected: Boolean,
    pxPerMs: Float,
    onSelect: () -> Unit,
    onMove: (Long) -> Unit,
) {
    val latest by rememberUpdatedState(audio)
    val width = with(LocalDensity.current) {
        ((audio.durationMs * pxPerMs).coerceAtLeast(4f)).toDp()
    }
    var dragOffset by remember(audio.id) { mutableFloatStateOf(0f) }
    Box(
        modifier = Modifier
            .offset(
                x = StartPadding + with(LocalDensity.current) { (audio.timelineStartMs * pxPerMs).toDp() },
                y = 2.dp,
            )
            .width(width)
            .fillMaxHeight()
            .graphicsLayer { translationX = dragOffset }
            .clip(RoundedCornerShape(6.dp))
            .background(AudioClipColor)
            .border(if (selected) 2.dp else 1.dp, if (selected) AudioLaneAccent else Hairline, RoundedCornerShape(6.dp))
            .draggable(
                state = rememberDraggableState { delta -> dragOffset += delta },
                orientation = androidx.compose.foundation.gestures.Orientation.Horizontal,
                onDragStopped = {
                    val newStart = latest.timelineStartMs + (dragOffset / pxPerMs).roundToLong()
                    dragOffset = 0f
                    onMove(newStart.coerceAtLeast(0L))
                },
            )
            .clickable(onClick = onSelect)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(CutIcons.GraphicEq, contentDescription = null, tint = AudioLaneAccent, modifier = Modifier.size(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TextLane(
    project: Project,
    state: EditorUiState,
    pxPerMs: Float,
    onSelectText: (String) -> Unit,
    onMoveText: (String, Long, Long) -> Unit,
    onOpenText: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TextLaneHeight)
            .background(TimelineBackground),
    ) {
        if (project.textOverlays.isEmpty()) {
            LaneHint("Add a caption or title", onClick = onOpenText)
            return@Box
        }
        project.textOverlays.forEach { overlay ->
            TextBlock(
                overlay = overlay,
                selected = state.selectedTextId == overlay.id,
                pxPerMs = pxPerMs,
                onSelect = { onSelectText(overlay.id) },
                onMove = { newStart -> onMoveText(overlay.id, newStart, newStart + overlay.durationMs) },
            )
        }
    }
}

@Composable
private fun TextBlock(
    overlay: TextOverlay,
    selected: Boolean,
    pxPerMs: Float,
    onSelect: () -> Unit,
    onMove: (Long) -> Unit,
) {
    val latest by rememberUpdatedState(overlay)
    var dragOffset by remember(overlay.id) { mutableFloatStateOf(0f) }
    val width = with(LocalDensity.current) {
        ((overlay.durationMs * pxPerMs).coerceAtLeast(4f)).toDp()
    }
    Box(
        modifier = Modifier
            .offset(
                x = StartPadding + with(LocalDensity.current) { (overlay.startMs * pxPerMs).toDp() },
                y = 2.dp,
            )
            .width(width)
            .fillMaxHeight()
            .graphicsLayer { translationX = dragOffset }
            .clip(RoundedCornerShape(5.dp))
            .background(TextClipColor)
            .border(if (selected) 2.dp else 1.dp, if (selected) TextLaneAccent else Hairline, RoundedCornerShape(6.dp))
            .draggable(
                state = rememberDraggableState { delta -> dragOffset += delta },
                orientation = androidx.compose.foundation.gestures.Orientation.Horizontal,
                onDragStopped = {
                    val newStart = latest.startMs + (dragOffset / pxPerMs).roundToLong()
                    dragOffset = 0f
                    onMove(newStart.coerceAtLeast(0L))
                },
            )
            .clickable(onClick = onSelect)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(CutIcons.Text, contentDescription = null, tint = TextLaneAccent, modifier = Modifier.size(10.dp))
            Text(
                text = overlay.text.ifBlank { "Text" },
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LaneHint(text: String, onClick: (() -> Unit)? = null) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
        )
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(Color.Black.copy(alpha = 0.48f))
            .padding(horizontal = 3.dp, vertical = 1.dp),
    )
}

@Composable
private fun PlayheadOverlay(
    playheadMs: Long,
    pxPerMs: Float,
    startPadPx: Float,
    contentHeight: androidx.compose.ui.unit.Dp,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(contentHeight),
        ) {
            val x = startPadPx + playheadMs * pxPerMs
            drawLine(
                color = Signal,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1.6.dp.toPx(),
            )
            // CapCut-style playhead: a pointed cap riding on the ruler.
            val capWidth = 9.dp.toPx()
            val capHeight = 11.dp.toPx()
            val cap = androidx.compose.ui.graphics.Path().apply {
                moveTo(x - capWidth / 2f, 0f)
                lineTo(x + capWidth / 2f, 0f)
                lineTo(x, capHeight)
                close()
            }
            drawPath(cap, color = Signal)
            drawCircle(
                color = Signal.copy(alpha = 0.18f),
                radius = 7.dp.toPx(),
                center = Offset(x, capHeight * 0.4f),
            )
        }
    }
}

private fun trimSpeed(speed: Float): String =
    if (speed == speed.toInt().toFloat()) speed.toInt().toString() else String.format(Locale.US, "%.2f", speed)

private fun clipLabel(name: String?, index: Int): String {
    val base = name?.substringBeforeLast('.')?.take(16)
    return if (base.isNullOrBlank() || base.all(Char::isDigit)) "Clip ${index + 1}" else base
}
