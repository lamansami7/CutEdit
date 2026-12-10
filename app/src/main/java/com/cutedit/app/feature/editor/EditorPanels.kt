package com.cutedit.app.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.AudioLaneAccent
import com.cutedit.app.core.designsystem.ChipPill
import com.cutedit.app.core.designsystem.CutEditTextField
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.Danger
import com.cutedit.app.core.designsystem.Hairline
import com.cutedit.app.core.designsystem.IconAction
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.PrimaryButton
import com.cutedit.app.core.designsystem.SecondaryButton
import com.cutedit.app.core.designsystem.SegmentedRows
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SignalSoft
import com.cutedit.app.core.designsystem.SurfaceThree
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextLaneAccent
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.core.designsystem.ValueSlider
import com.cutedit.app.domain.model.AudioClip
import java.util.Locale
import com.cutedit.app.domain.model.FilterPreset
import com.cutedit.app.domain.model.OverlayAlign
import com.cutedit.app.domain.model.OverlayFont
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.ProjectAspect
import com.cutedit.app.domain.model.TextOverlay
import com.cutedit.app.domain.model.TextStylePreset
import com.cutedit.app.domain.model.TransitionType
import com.cutedit.app.domain.model.VideoClip
import com.cutedit.app.domain.music.MusicCatalog
import com.cutedit.app.domain.timeline.TimelineCalculator
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val TextColors = listOf(
    0xFFFFFFFF.toInt(),
    0xFF000000.toInt(),
    0xFF06DFF6.toInt(),
    0xFFFFC857.toInt(),
    0xFF9C8CFF.toInt(),
    0xFF6EC6FF.toInt(),
    0xFF5CE1C1.toInt(),
    0xFFFF5468.toInt(),
)

private val TextBackgroundColors = listOf(
    0xCC000000.toInt(),
    0xE6FFFFFF.toInt(),
    0xCC06DFF6.toInt(),
    0xCC1B1B21.toInt(),
)

private val TextOutlineColors = listOf(
    0xFF101014.toInt(),
    0xFFFFFFFF.toInt(),
    0xFF06DFF6.toInt(),
    0xFFFF5468.toInt(),
)

private val StickerEmojis = listOf(
    "\uD83D\uDE02", "\uD83D\uDE0D", "\uD83D\uDD25", "\u2728", "\uD83D\uDCAF", "\uD83C\uDF89",
    "\uD83D\uDC40", "\uD83D\uDCA5", "\u2B50", "\u2764\uFE0F", "\uD83D\uDE4C", "\uD83D\uDE0E",
)

@Composable
fun EditorToolPanel(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onClose: () -> Unit,
    onPickAudio: () -> Unit,
    onOpenMusicLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clip = state.selectedClip
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SurfaceTwo)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 22.dp),
    ) {
        PanelHeader(
            tool = state.tool,
            clip = clip,
            project = state.project,
            onClose = onClose,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state.tool) {
                EditorTool.TRIM -> TrimPanel(state, clip, viewModel)
                EditorTool.SPEED -> SpeedPanel(clip, viewModel)
                EditorTool.VOLUME -> VolumePanel(clip, viewModel)
                EditorTool.FILTER -> FilterPanel(clip, viewModel)
                EditorTool.ADJUST -> AdjustPanel(clip, viewModel)
                EditorTool.CROP -> CropPanel(clip, viewModel)
                EditorTool.CANVAS -> CanvasPanel(state, clip, viewModel)
                EditorTool.TRANSITION -> TransitionPanel(state, clip, viewModel)
                EditorTool.TEXT -> TextPanel(state, viewModel)
                EditorTool.AUDIO -> AudioPanel(state, viewModel, onPickAudio, onOpenMusicLibrary)
                EditorTool.NONE -> Unit
            }
        }
    }
}

@Composable
private fun PanelHeader(
    tool: EditorTool,
    clip: VideoClip?,
    project: Project?,
    onClose: () -> Unit,
) {
    val subtitle = when (tool) {
        EditorTool.TEXT -> "Style, position and timing"
        EditorTool.AUDIO -> "Music, voice-over and levels"
        EditorTool.CANVAS -> "Aspect ratio and frame fill"
        else -> clip?.let { project?.asset(it.assetId)?.displayName } ?: "Select a clip on the timeline"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                tool.label.ifBlank { "Edit" },
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconAction(
            icon = Icons.Filled.Close,
            contentDescription = "Close panel",
            onClick = onClose,
            size = 34,
            tint = TextSecondary,
        )
    }
}

@Composable
private fun TrimPanel(state: EditorUiState, clip: VideoClip?, viewModel: EditorViewModel) {
    if (clip == null) {
        NoClip()
        return
    }
    ClipQuickActions(clip, viewModel)
    SectionTitle("Trim", formatTimecode(clip.durationMs))
    if (clip.kind == com.cutedit.app.domain.model.MediaKind.IMAGE) {
        ValueSlider(
            label = "Photo duration",
            valueLabel = String.format(Locale.US, "%.1fs", clip.durationMs / 1000f),
            value = clip.durationMs / 1000f,
            onValueChange = { seconds -> viewModel.setImageDuration((seconds * 1000).roundToLong()) },
            valueRange = 0.5f..30f,
        )
        InfoNote("Photos hold on screen for the duration you set. Audio and text stay in sync automatically.")
    } else {
        val asset = state.project?.asset(clip.assetId)
        val totalMs = (asset?.durationMs ?: clip.trimEndMs).coerceAtLeast(200L)
        val inMaxMs = (clip.trimEndMs - 120L).coerceIn(0L, totalMs)
        val outMinMs = (clip.trimStartMs + 120L).coerceAtMost(totalMs)
        val startSec = clip.trimStartMs / 1000f
        val endSec = clip.trimEndMs / 1000f
        ValueSlider(
            label = "In point",
            valueLabel = formatTimecode(clip.trimStartMs),
            value = startSec.coerceAtMost(inMaxMs / 1000f),
            onValueChange = { value ->
                val newStart = (value * 1000f).roundToLong().coerceIn(0L, inMaxMs)
                viewModel.trimClip(newStart, clip.trimEndMs)
            },
            valueRange = 0f..(inMaxMs / 1000f).coerceAtLeast(0.001f),
        )
        ValueSlider(
            label = "Out point",
            valueLabel = formatTimecode(clip.trimEndMs),
            value = endSec.coerceIn(outMinMs / 1000f, totalMs / 1000f),
            onValueChange = { value ->
                val newEnd = (value * 1000f).roundToLong().coerceIn(outMinMs, totalMs)
                viewModel.trimClip(clip.trimStartMs, newEnd)
            },
            valueRange = (outMinMs / 1000f)..
                (totalMs / 1000f).coerceAtLeast(outMinMs / 1000f + 0.001f),
        )
        InfoNote("Original length ${formatTimecode(asset?.durationMs ?: 0L)}. Drag the orange handles on the timeline to trim quickly.")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryButton(
            text = "Split at playhead",
            icon = CutIcons.Scissors,
            modifier = Modifier.weight(1f),
            onClick = viewModel::splitAtPlayhead,
        )
    }
}

@Composable
private fun SpeedPanel(clip: VideoClip?, viewModel: EditorViewModel) {
    if (clip == null) {
        NoClip()
        return
    }
    ClipQuickActions(clip, viewModel)
    if (clip.kind == com.cutedit.app.domain.model.MediaKind.IMAGE) {
        SectionTitle("Photo duration", formatTimecode(clip.durationMs))
        InfoNote("Speed applies to video clips. Use Trim to change how long a photo stays on screen.")
        return
    }
    SectionTitle("Playback speed", formatTimecode(clip.durationMs))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0.25f, 0.5f, 1f, 2f, 4f).forEach { speed ->
            ChipPill(
                label = if (speed == speed.toInt().toFloat()) "${speed.toInt()}×" else "$speed×",
                selected = clip.speed == speed,
                onClick = { viewModel.setSpeed(speed) },
                modifier = Modifier.weight(1f),
            )
        }
    }
    ValueSlider(
        label = "Fine speed",
        valueLabel = String.format(Locale.US, "%.2f×", clip.speed),
        value = clip.speed,
        onValueChange = viewModel::setSpeed,
        valueRange = 0.25f..4f,
    )
    InfoNote("Slowing a clip makes it longer on the timeline. Speed changes keep the original pitch.")
}

@Composable
private fun VolumePanel(clip: VideoClip?, viewModel: EditorViewModel) {
    if (clip == null) {
        NoClip()
        return
    }
    ClipQuickActions(clip, viewModel)
    if (clip.kind == com.cutedit.app.domain.model.MediaKind.IMAGE) {
        SectionTitle("Clip audio")
        InfoNote("Photos have no audio. Add music or a voiceover from the Audio tool.")
        return
    }
    SectionTitle("Clip audio", if (clip.isMuted) "Muted" else "${(clip.volume * 100).roundToInt()}%")
    ValueSlider(
        label = "Volume",
        valueLabel = "${(clip.volume * 100).roundToInt()}%",
        value = clip.volume,
        onValueChange = viewModel::setVolume,
        valueRange = 0f..1f,
        steps = 19,
    )
    SwitchRow(
        label = "Mute original audio",
        checked = clip.isMuted,
        onChange = { viewModel.toggleMute() },
        note = "The video keeps playing silently in preview and export.",
    )
    SectionTitle("Fades", if (clip.hasAudioFade) "On" else "Off")
    val fadeMax = clip.durationMs.coerceAtLeast(100L) / 1000f
    ValueSlider(
        label = "Fade in",
        valueLabel = formatTimecode(clip.audioFadeInMs),
        value = clip.audioFadeInMs / 1000f,
        onValueChange = { viewModel.setClipFadeIn((it * 1000).roundToLong()) },
        valueRange = 0f..fadeMax,
    )
    ValueSlider(
        label = "Fade out",
        valueLabel = formatTimecode(clip.audioFadeOutMs),
        value = clip.audioFadeOutMs / 1000f,
        onValueChange = { viewModel.setClipFadeOut((it * 1000).roundToLong()) },
        valueRange = 0f..fadeMax,
    )
    InfoNote("Fades smooth the start and end of this clip's own sound. They are written into the exported file.")
}

@Composable
private fun FilterPanel(clip: VideoClip?, viewModel: EditorViewModel) {
    if (clip == null) {
        NoClip()
        return
    }
    ClipQuickActions(clip, viewModel)
    SectionTitle("Filters", clip.filter.label)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FilterPreset.entries.forEach { preset ->
            FilterSwatch(
                preset = preset,
                selected = clip.filter == preset,
                onClick = { viewModel.setFilter(preset) },
            )
        }
    }
    if (clip.filter != FilterPreset.ORIGINAL) {
        ValueSlider(
            label = "Strength",
            valueLabel = "${(clip.filterIntensity * 100).roundToInt()}%",
            value = clip.filterIntensity,
            onValueChange = viewModel::setFilterIntensity,
            valueRange = 0f..1f,
            steps = 19,
        )
    }
    InfoNote("Filters are baked into the exported video. Lower the strength for a softer grade, or use Adjust for brightness, contrast and saturation.")
}

@Composable
private fun AdjustPanel(clip: VideoClip?, viewModel: EditorViewModel) {
    if (clip == null) {
        NoClip()
        return
    }
    ClipQuickActions(clip, viewModel)
    SectionTitle("Adjust", "Live preview")
    ValueSlider(
        label = "Brightness",
        valueLabel = percentLabel(clip.brightness),
        value = clip.brightness,
        onValueChange = viewModel::setBrightness,
        valueRange = -1f..1f,
    )
    ValueSlider(
        label = "Contrast",
        valueLabel = percentLabel(clip.contrast),
        value = clip.contrast,
        onValueChange = viewModel::setContrast,
        valueRange = -1f..1f,
    )
    ValueSlider(
        label = "Saturation",
        valueLabel = percentLabel(clip.saturation),
        value = clip.saturation,
        onValueChange = viewModel::setSaturation,
        valueRange = -1f..1f,
    )
    SecondaryButton(
        text = "Reset adjustments",
        icon = CutIcons.Undo,
        modifier = Modifier.fillMaxWidth(),
        onClick = viewModel::resetAdjustments,
    )
}

@Composable
private fun CropPanel(clip: VideoClip?, viewModel: EditorViewModel) {
    if (clip == null) {
        NoClip()
        return
    }
    ClipQuickActions(clip, viewModel)
    SectionTitle("Crop & rotate", "${clip.rotationDegrees}°")
    ValueSlider(
        label = "Crop left",
        valueLabel = "${(clip.cropLeft * 100).roundToInt()}%",
        value = clip.cropLeft,
        onValueChange = { viewModel.setCrop(it, clip.cropTop, clip.cropRight, clip.cropBottom) },
        valueRange = 0f..0.4f,
    )
    ValueSlider(
        label = "Crop right",
        valueLabel = "${(clip.cropRight * 100).roundToInt()}%",
        value = clip.cropRight,
        onValueChange = { viewModel.setCrop(clip.cropLeft, clip.cropTop, it, clip.cropBottom) },
        valueRange = 0f..0.4f,
    )
    ValueSlider(
        label = "Crop top",
        valueLabel = "${(clip.cropTop * 100).roundToInt()}%",
        value = clip.cropTop,
        onValueChange = { viewModel.setCrop(clip.cropLeft, it, clip.cropRight, clip.cropBottom) },
        valueRange = 0f..0.4f,
    )
    ValueSlider(
        label = "Crop bottom",
        valueLabel = "${(clip.cropBottom * 100).roundToInt()}%",
        value = clip.cropBottom,
        onValueChange = { viewModel.setCrop(clip.cropLeft, clip.cropTop, clip.cropRight, it) },
        valueRange = 0f..0.4f,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryButton(
            text = "Rotate 90°",
            icon = CutIcons.Rotate,
            modifier = Modifier.weight(1f),
            onClick = viewModel::rotateClockwise,
        )
        SecondaryButton(
            text = "Reset",
            icon = CutIcons.Undo,
            modifier = Modifier.weight(1f),
            onClick = viewModel::resetCrop,
        )
    }
    InfoNote("Crop is limited to 40% per edge so the frame always has a visible picture.")
}

@Composable
private fun TransitionPanel(state: EditorUiState, clip: VideoClip?, viewModel: EditorViewModel) {
    if (clip == null) {
        NoClip()
        return
    }
    val project = state.project
    val index = project?.clips?.indexOfFirst { it.id == clip.id } ?: -1
    ClipQuickActions(clip, viewModel)
    SectionTitle("Transition in", clip.transition.type.label)
    if (index <= 0) {
        InfoNote("The first clip has no previous clip to transition from. Add a transition to any later clip.")
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TransitionType.entries.forEach { type ->
                ChipPill(
                    label = type.label,
                    selected = clip.transition.type == type,
                    onClick = { viewModel.setTransition(type) },
                )
            }
        }
        if (clip.transition.isActive) {
            ValueSlider(
                label = "Duration",
                valueLabel = String.format(Locale.US, "%.1fs", clip.transition.durationMs / 1000f),
                value = clip.transition.durationMs / 1000f,
                onValueChange = { value -> viewModel.setTransitionDuration((value * 1000).roundToLong()) },
                valueRange = 0.1f..2f,
            )
            val placement = project?.let { TimelineCalculator.placementForClip(it, clip.id) }
            val effective = if (project != null && placement != null) {
                TimelineCalculator.effectiveTransitionMs(project, placement)
            } else {
                clip.transition.durationMs
            }
            InfoNote(
                "Rendered length ${formatTimecode(effective)}. Very short neighbouring clips can cap a transition at one third of their length.",
            )
        }
    }
}

@Composable
private fun TextPanel(state: EditorUiState, viewModel: EditorViewModel) {
    val overlay = state.selectedText
    val project = state.project ?: return
    if (overlay == null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Text & captions", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(
                    "Add a title at the playhead, then style it.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
            PrimaryButton(
                text = "Add text",
                icon = Icons.Filled.Add,
                onClick = viewModel::addText,
            )
        }
        SectionTitle("Stickers", "Tap to add")
        StickerRow(onPick = viewModel::addSticker)
        if (project.textOverlays.isEmpty()) {
            EmptyPanel("No text yet. Add a title or caption, then drag it on the preview.")
        } else {
            SectionTitle("Layers", "${project.textOverlays.size}")
            project.textOverlays.forEach { item ->
                TextLayerRow(item, selected = false, onClick = { viewModel.selectText(item.id) })
            }
        }
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Text & captions",
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
        )
        SecondaryButton(
            text = "Add another",
            icon = Icons.Filled.Add,
            onClick = viewModel::addText,
        )
    }
    SectionTitle("One-tap styles")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextStylePreset.entries.forEach { preset ->
            ChipPill(
                label = preset.label,
                selected = overlay.font == preset.font &&
                    overlay.fontSizeFraction == preset.sizeFraction,
                onClick = { viewModel.applyTextStyle(preset) },
            )
        }
    }
    SectionTitle("Stickers", "Tap to add")
    StickerRow(onPick = viewModel::addSticker)
    CutEditTextField(
        value = overlay.text,
        onValueChange = viewModel::updateText,
        placeholder = "Type your caption",
        singleLine = false,
        minLines = 2,
    )
    SectionTitle("Typeface")
    SegmentedRows(
        options = OverlayFont.entries.map { it.label },
        selectedIndex = overlay.font.ordinal,
        onSelect = { viewModel.setTextFont(OverlayFont.entries[it]) },
    )
    ValueSlider(
        label = "Size",
        valueLabel = "${(overlay.fontSizeFraction * 100).roundToInt()}% of frame",
        value = overlay.fontSizeFraction,
        onValueChange = viewModel::setTextSize,
        valueRange = 0.03f..0.2f,
    )
    SectionTitle("Color")
    ColorRow(
        colors = TextColors,
        selected = overlay.colorArgb,
        onSelect = viewModel::setTextColor,
    )
    SectionTitle("Alignment")
    SegmentedRows(
        options = OverlayAlign.entries.map { it.label },
        selectedIndex = overlay.align.ordinal,
        onSelect = { viewModel.setTextAlignment(OverlayAlign.entries[it]) },
    )
    SwitchRow(
        label = "Background",
        checked = overlay.backgroundEnabled,
        onChange = viewModel::setTextBackground,
        note = "A solid block behind the text improves readability.",
    )
    if (overlay.backgroundEnabled) {
        ColorRow(
            colors = TextBackgroundColors,
            selected = overlay.backgroundColorArgb,
            onSelect = viewModel::setTextBackgroundColor,
        )
    }
    SwitchRow(
        label = "Outline",
        checked = overlay.outlineEnabled,
        onChange = viewModel::setTextOutline,
        note = "A stroke keeps words readable on bright or busy footage.",
    )
    if (overlay.outlineEnabled) {
        ColorRow(
            colors = TextOutlineColors,
            selected = overlay.outlineColorArgb,
            onSelect = viewModel::setTextOutlineColor,
        )
    }
    SectionTitle("Position", "Drag on preview")
    ValueSlider(
        label = "Horizontal",
        valueLabel = "${(overlay.xFraction * 100).roundToInt()}%",
        value = overlay.xFraction,
        onValueChange = { viewModel.moveText(it, overlay.yFraction) },
        valueRange = 0.05f..0.95f,
    )
    ValueSlider(
        label = "Vertical",
        valueLabel = "${(overlay.yFraction * 100).roundToInt()}%",
        value = overlay.yFraction,
        onValueChange = { viewModel.moveText(overlay.xFraction, it) },
        valueRange = 0.05f..0.95f,
    )
    SectionTitle("Timing", formatTimecode(overlay.startMs))
    val projectDuration = state.durationMs.coerceAtLeast(1000L)
    val maxStart = (projectDuration - 500L).coerceAtLeast(0L)
    ValueSlider(
        label = "Starts at",
        valueLabel = formatTimecode(overlay.startMs),
        value = overlay.startMs / 1000f,
        onValueChange = { value ->
            val start = (value * 1000f).roundToLong().coerceIn(0L, maxStart)
            viewModel.setTextTiming(start, start + overlay.durationMs)
        },
        valueRange = 0f..max(0.01f, maxStart / 1000f),
    )
    val maxDuration = (projectDuration - overlay.startMs).coerceAtLeast(700L)
    ValueSlider(
        label = "Duration",
        valueLabel = String.format(Locale.US, "%.1fs", overlay.durationMs / 1000f),
        value = overlay.durationMs / 1000f,
        onValueChange = { value ->
            val duration = (value * 1000f).roundToLong().coerceIn(500L, maxDuration)
            viewModel.setTextTiming(overlay.startMs, overlay.startMs + duration)
        },
        valueRange = 0.5f..max(0.51f, maxDuration / 1000f),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryButton(
            text = "Duplicate",
            icon = CutIcons.Copy,
            modifier = Modifier.weight(1f),
            onClick = viewModel::duplicateText,
        )
        SecondaryButton(
            text = "Delete text",
            icon = Icons.Filled.Delete,
            contentColor = Danger,
            modifier = Modifier.weight(1f),
            onClick = { viewModel.deleteText(overlay.id) },
        )
    }
}

@Composable
private fun AudioPanel(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onPickAudio: () -> Unit,
    onOpenMusicLibrary: () -> Unit,
) {
    val audio = state.selectedAudio
    val project = state.project ?: return
    SoundLibraryBanner(onOpenMusicLibrary)
    ImportAudioButton(state.isImportingAudio, onPickAudio)
    if (audio == null) {
        SectionTitle("Tracks", "${project.audioClips.size}")
        if (project.audioClips.isEmpty()) {
            EmptyPanel("Browse the sound library for music, or add a voice-over from your phone. Audio gets its own lane and plays with the video.")
        } else {
            project.audioClips.forEach { item ->
                AudioLayerRow(
                    audio = item,
                    title = project.asset(item.assetId)?.displayName ?: "Audio clip",
                    onSelect = { viewModel.selectAudio(item.id) },
                    onDelete = { viewModel.deleteAudio(item.id) },
                )
            }
        }
        return
    }
    val asset = project.asset(audio.assetId)
    SectionTitle(asset?.displayName ?: "Audio", formatTimecode(audio.durationMs))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryButton(
            text = if (state.audioPreviewPlaying) "Stop preview" else "Preview",
            icon = if (state.audioPreviewPlaying) CutIcons.Pause else Icons.Filled.PlayArrow,
            modifier = Modifier.weight(1f),
            onClick = viewModel::toggleAudioPreview,
        )
        SecondaryButton(
            text = "Delete",
            icon = Icons.Filled.Delete,
            contentColor = Danger,
            modifier = Modifier.weight(1f),
            onClick = { viewModel.deleteAudio(audio.id) },
        )
    }
    ValueSlider(
        label = "Volume",
        valueLabel = "${(audio.volume * 100).roundToInt()}%",
        value = audio.volume,
        onValueChange = viewModel::updateAudioVolume,
        valueRange = 0f..1f,
        steps = 19,
    )
    SwitchRow(
        label = "Mute this track",
        checked = audio.isMuted,
        onChange = { viewModel.toggleAudioMute() },
        note = "Muting keeps the clip on the timeline but silent.",
    )
    SectionTitle("Fades")
    val fadeMax = audio.durationMs.coerceAtLeast(100L) / 1000f
    ValueSlider(
        label = "Fade in",
        valueLabel = formatTimecode(audio.fadeInMs),
        value = audio.fadeInMs / 1000f,
        onValueChange = { viewModel.setAudioFadeIn((it * 1000).roundToLong().coerceAtMost(audio.durationMs)) },
        valueRange = 0f..fadeMax,
    )
    ValueSlider(
        label = "Fade out",
        valueLabel = formatTimecode(audio.fadeOutMs),
        value = audio.fadeOutMs / 1000f,
        onValueChange = { viewModel.setAudioFadeOut((it * 1000).roundToLong().coerceAtMost(audio.durationMs)) },
        valueRange = 0f..fadeMax,
    )
    SectionTitle("Trim", formatTimecode(audio.durationMs))
    val assetDuration = (asset?.durationMs ?: audio.trimEndMs).coerceAtLeast(200L)
    val inMaxMs = (audio.trimEndMs - 100L).coerceIn(0L, assetDuration)
    val outMinMs = (audio.trimStartMs + 100L).coerceAtMost(assetDuration)
    val startSec = audio.trimStartMs / 1000f
    val endSec = audio.trimEndMs / 1000f
    ValueSlider(
        label = "In point",
        valueLabel = formatTimecode(audio.trimStartMs),
        value = startSec.coerceAtMost(inMaxMs / 1000f),
        onValueChange = { value ->
            val start = (value * 1000f).roundToLong().coerceIn(0L, inMaxMs)
            viewModel.trimAudio(start, audio.trimEndMs)
        },
        valueRange = 0f..(inMaxMs / 1000f).coerceAtLeast(0.001f),
    )
    ValueSlider(
        label = "Out point",
        valueLabel = formatTimecode(audio.trimEndMs),
        value = endSec.coerceIn(outMinMs / 1000f, assetDuration / 1000f),
        onValueChange = { value ->
            val end = (value * 1000f).roundToLong().coerceIn(outMinMs, assetDuration)
            viewModel.trimAudio(audio.trimStartMs, end)
        },
        valueRange = (outMinMs / 1000f)..
            (assetDuration / 1000f).coerceAtLeast(outMinMs / 1000f + 0.001f),
    )
    SectionTitle("Timeline position")
    val maxStart = max(state.durationMs, audio.timelineEndMs).coerceAtLeast(1000L)
    ValueSlider(
        label = "Starts at",
        valueLabel = formatTimecode(audio.timelineStartMs),
        value = audio.timelineStartMs / 1000f,
        onValueChange = { viewModel.moveAudioTo((it * 1000f).roundToLong()) },
        valueRange = 0f..max(0.01f, maxStart / 1000f),
    )
    InfoNote("Drag the audio block on the timeline to reposition it. Fades are applied in the exported file.")
}

@Composable
private fun SoundLibraryBanner(onOpenMusicLibrary: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(SignalSoft, SurfaceThree)))
            .clickable(onClick = onOpenMusicLibrary)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Signal.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(CutIcons.Music, contentDescription = null, tint = Signal, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "CutEdit sound library",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Text(
                "${MusicCatalog.tracks.size} original tracks · free to use",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
        Icon(
            CutIcons.ChevronRight,
            contentDescription = null,
            tint = Signal,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ImportAudioButton(importing: Boolean, onPickAudio: () -> Unit) {
    SecondaryButton(
        text = if (importing) "Importing…" else "Add audio from phone",
        icon = CutIcons.Music,
        enabled = !importing,
        modifier = Modifier.fillMaxWidth(),
        onClick = onPickAudio,
    )
    if (importing) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = Signal,
                strokeWidth = 2.dp,
            )
            Text("Copying into this project…", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
    }
}

@Composable
private fun AudioLayerRow(
    audio: AudioClip,
    title: String,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceTwo)
            .clickable(onClick = onSelect)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(CutIcons.GraphicEq, contentDescription = null, tint = AudioLaneAccent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${formatTimecode(audio.timelineStartMs)} · ${formatTimecode(audio.durationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
        IconAction(
            icon = Icons.Filled.Delete,
            contentDescription = "Delete audio",
            onClick = onDelete,
            size = 30,
            container = Color.Transparent,
            tint = TextSecondary,
        )
    }
}

@Composable
private fun TextLayerRow(overlay: TextOverlay, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) SurfaceThree else SurfaceTwo)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(CutIcons.Text, contentDescription = null, tint = TextLaneAccent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                overlay.text.ifBlank { "Empty text" },
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${formatTimecode(overlay.startMs)} · ${formatTimecode(overlay.durationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
        Icon(CutIcons.ChevronRight, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun ClipQuickActions(clip: VideoClip, viewModel: EditorViewModel) {
    val project = viewModel.uiState.collectAsStateWithLifecycle().value.project
    val canMoveEarlier = (project?.clips?.indexOfFirst { it.id == clip.id } ?: 0) > 0
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelAction(
            icon = CutIcons.Scissors,
            label = "Split",
            modifier = Modifier.weight(1f),
            onClick = viewModel::splitAtPlayhead,
        )
        PanelAction(
            icon = CutIcons.Copy,
            label = "Duplicate",
            modifier = Modifier.weight(1f),
            onClick = { viewModel.duplicateClip(clip.id) },
        )
        PanelAction(
            icon = Icons.Filled.Delete,
            label = "Delete",
            tint = Danger,
            modifier = Modifier.weight(1f),
            onClick = { viewModel.deleteClip(clip.id) },
        )
        PanelAction(
            icon = CutIcons.ChevronRight,
            label = "Earlier",
            modifier = Modifier.weight(1f),
            rotateIcon = 180f,
            enabled = canMoveEarlier,
            onClick = { viewModel.moveClip(clip.id, -1) },
        )
        PanelAction(
            icon = CutIcons.ChevronRight,
            label = "Later",
            modifier = Modifier.weight(1f),
            onClick = { viewModel.moveClip(clip.id, 1) },
        )
    }
}

@Composable
private fun PanelAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = TextPrimary,
    rotateIcon: Float = 0f,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceThree)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) tint else TextTertiary,
            modifier = Modifier
                .size(17.dp)
                .then(
                    if (rotateIcon != 0f) {
                        Modifier.graphicsLayer { rotationZ = rotateIcon }
                    } else {
                        Modifier
                    },
                ),
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) TextSecondary else TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FilterSwatch(preset: FilterPreset, selected: Boolean, onClick: () -> Unit) {
    val colors = when (preset) {
        FilterPreset.ORIGINAL -> listOf(Color(0xFFB9B7C4), Color(0xFF6B6879))
        FilterPreset.WARM -> listOf(Color(0xFFFFB36B), Color(0xFFB84A32))
        FilterPreset.COOL -> listOf(Color(0xFF7FDCFF), Color(0xFF2B4E8A))
        FilterPreset.VINTAGE -> listOf(Color(0xFFD8BC8A), Color(0xFF6E5334))
        FilterPreset.CINEMATIC -> listOf(Color(0xFF1E6B70), Color(0xFFD68A4C))
        FilterPreset.MONOCHROME -> listOf(Color(0xFFEDEDED), Color(0xFF3A3A3A))
        FilterPreset.FADED -> listOf(Color(0xFFC9C4BE), Color(0xFF7C756D))
        FilterPreset.GOLDEN -> listOf(Color(0xFFFFD79A), Color(0xFF8F5A22))
        FilterPreset.TEAL -> listOf(Color(0xFF79E0D6), Color(0xFF1D4E63))
        FilterPreset.NOIR -> listOf(Color(0xFFF2F2F2), Color(0xFF0A0A0A))
    }
    Column(
        modifier = Modifier
            .width(64.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 64.dp, height = 54.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.linearGradient(colors))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) Signal else Hairline,
                    shape = RoundedCornerShape(11.dp),
                ),
        )
        Text(
            preset.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Signal else TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ColorRow(colors: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        colors.forEach { argb ->
            val isSelected = argb == selected
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) Signal else Hairline,
                        shape = CircleShape,
                    )
                    .clickable { onSelect(argb) },
            )
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, note: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceThree)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            if (note != null) {
                Text(note, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TextPrimary,
                checkedTrackColor = Signal,
                uncheckedThumbColor = TextTertiary,
                uncheckedTrackColor = SurfaceThree,
            ),
        )
    }
}

@Composable
private fun SectionTitle(title: String, trailing: String? = null) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
private fun InfoNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = TextTertiary,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceThree)
            .padding(12.dp),
    )
}

@Composable
private fun EmptyPanel(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceThree)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(CutIcons.AutoAwesome, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(24.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun NoClip() {
    EmptyPanel("Select a clip on the timeline to edit it.")
}

private fun percentLabel(value: Float): String {
    val percent = (value * 100).roundToInt()
    return if (percent > 0) "+$percent%" else "$percent%"
}

@Composable
private fun StickerRow(onPick: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StickerEmojis.forEach { emoji ->
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceThree)
                    .clickable { onPick(emoji) },
                contentAlignment = Alignment.Center,
            ) {
                Text(text = emoji, fontSize = 20.sp)
            }
        }
    }
}

@Composable
private fun CanvasPanel(state: EditorUiState, clip: VideoClip?, viewModel: EditorViewModel) {
    val project = state.project ?: return
    SectionTitle("Aspect ratio", project.aspect.label)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ProjectAspect.entries.forEach { aspect ->
            ChipPill(
                label = aspect.label,
                selected = project.aspect == aspect,
                onClick = { viewModel.setAspect(aspect) },
            )
        }
    }
    val (width, height) = project.exportSettings.outputSize(project.aspect)
    InfoNote(
        "$width × $height with the current export setting. Changing the canvas keeps every clip, " +
            "text layer and music track, and the export uses the same shape.",
    )
    SectionTitle("Frame fill")
    // The panel can open from the rail with nothing selected; fall back to the clip at the playhead.
    val targetClip = clip ?: state.playheadPlacement?.clip
    if (targetClip != null) {
        SwitchRow(
            label = "Fill the frame",
            checked = targetClip.fillFrame,
            onChange = { viewModel.setFillFrame(it, targetClip.id) },
            note = "On zooms in until the picture covers the frame. Off shows the whole picture " +
                "with bars. This clip only.",
        )
    } else {
        InfoNote("Select a clip to choose whether it fills the frame or shows whole.")
    }
}
