package com.cutedit.app.data.local

import com.cutedit.app.domain.model.AudioClip
import com.cutedit.app.domain.model.ExportQuality
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.model.ExportSettings
import com.cutedit.app.domain.model.FilterPreset
import com.cutedit.app.domain.model.MediaAsset
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.OverlayAlign
import com.cutedit.app.domain.model.OverlayFont
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.ProjectAspect
import com.cutedit.app.domain.model.TextOverlay
import com.cutedit.app.domain.model.Transition
import com.cutedit.app.domain.model.TransitionType
import com.cutedit.app.domain.model.VideoClip
import com.cutedit.app.domain.timeline.TimelineCalculator

private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
    runCatching { enumValueOf<T>(name ?: "") }.getOrDefault(default)

fun ProjectWithContent.toDomain(): Project {
    val assetList = assets.map { it.toDomain() }
    return Project(
        id = project.id,
        name = project.name,
        createdAt = project.createdAt,
        updatedAt = project.updatedAt,
        aspect = enumOrDefault(project.aspect, ProjectAspect.LANDSCAPE_16_9),
        thumbnailPath = project.thumbnailPath,
        clips = clips.sortedBy { it.orderIndex }.map { it.toDomain() },
        audioClips = audioClips.sortedBy { it.orderIndex }.map { it.toDomain() },
        textOverlays = textOverlays.sortedBy { it.startMs }.map { it.toDomain() },
        assets = assetList,
        exportSettings = ExportSettings(
            resolution = enumOrDefault(project.exportResolution, ExportResolution.FULL_HD_1080),
            fps = project.exportFps,
            quality = enumOrDefault(project.exportQuality, ExportQuality.HIGH),
        ),
    )
}

fun AssetEntity.toDomain(): MediaAsset = MediaAsset(
    id = id,
    uri = uri,
    displayName = displayName,
    mimeType = mimeType,
    durationMs = durationMs,
    width = width,
    height = height,
    kind = enumOrDefault(kind, MediaKind.VIDEO),
    localPath = localPath,
    sizeBytes = sizeBytes,
    originUri = originUri,
)

fun VideoClip.toEntity(projectId: String, index: Int): ClipEntity = ClipEntity(
    id = id,
    projectId = projectId,
    assetId = assetId,
    kind = kind.name,
    orderIndex = index,
    trimStartMs = trimStartMs,
    trimEndMs = trimEndMs,
    speed = speed,
    volume = volume,
    isMuted = isMuted,
    filter = filter.name,
    brightness = brightness,
    contrast = contrast,
    saturation = saturation,
    rotationDegrees = rotationDegrees,
    cropLeft = cropLeft,
    cropTop = cropTop,
    cropRight = cropRight,
    cropBottom = cropBottom,
    transitionType = transition.type.name,
    transitionDurationMs = transition.durationMs,
    filterIntensity = filterIntensity,
    fillFrame = fillFrame,
    audioFadeInMs = audioFadeInMs,
    audioFadeOutMs = audioFadeOutMs,
)

fun ClipEntity.toDomain(): VideoClip {
    val clipKind = enumOrDefault(kind, MediaKind.VIDEO)
    return VideoClip(
        id = id,
        assetId = assetId,
        kind = clipKind,
        trimStartMs = trimStartMs,
        trimEndMs = trimEndMs,
        speed = speed,
        volume = volume,
        isMuted = isMuted,
        filter = enumOrDefault(filter, FilterPreset.ORIGINAL),
        brightness = brightness,
        contrast = contrast,
        saturation = saturation,
        rotationDegrees = rotationDegrees,
        cropLeft = cropLeft,
        cropTop = cropTop,
        cropRight = cropRight,
        cropBottom = cropBottom,
        transition = Transition(
            type = enumOrDefault(transitionType, TransitionType.NONE),
            durationMs = transitionDurationMs,
        ),
        filterIntensity = filterIntensity,
        // Old rows predate the canvas toggle. Keep the look they were saved with.
        fillFrame = fillFrame ?: (clipKind == MediaKind.IMAGE),
        audioFadeInMs = audioFadeInMs,
        audioFadeOutMs = audioFadeOutMs,
    )
}

fun AudioClip.toEntity(projectId: String, index: Int): AudioClipEntity = AudioClipEntity(
    id = id,
    projectId = projectId,
    assetId = assetId,
    orderIndex = index,
    timelineStartMs = timelineStartMs,
    trimStartMs = trimStartMs,
    trimEndMs = trimEndMs,
    volume = volume,
    fadeInMs = fadeInMs,
    fadeOutMs = fadeOutMs,
    isMuted = isMuted,
)

fun AudioClipEntity.toDomain(): AudioClip = AudioClip(
    id = id,
    assetId = assetId,
    timelineStartMs = timelineStartMs,
    trimStartMs = trimStartMs,
    trimEndMs = trimEndMs,
    volume = volume,
    fadeInMs = fadeInMs,
    fadeOutMs = fadeOutMs,
    isMuted = isMuted,
)

fun TextOverlay.toEntity(projectId: String): TextOverlayEntity = TextOverlayEntity(
    id = id,
    projectId = projectId,
    text = text,
    startMs = startMs,
    endMs = endMs,
    font = font.name,
    fontSizeFraction = fontSizeFraction,
    colorArgb = colorArgb,
    backgroundColorArgb = backgroundColorArgb,
    backgroundEnabled = backgroundEnabled,
    align = align.name,
    xFraction = xFraction,
    yFraction = yFraction,
    outlineEnabled = outlineEnabled,
    outlineColorArgb = outlineColorArgb,
)

fun TextOverlayEntity.toDomain(): TextOverlay = TextOverlay(
    id = id,
    text = text,
    startMs = startMs,
    endMs = endMs,
    font = enumOrDefault(font, OverlayFont.SANS),
    fontSizeFraction = fontSizeFraction,
    colorArgb = colorArgb,
    backgroundColorArgb = backgroundColorArgb,
    backgroundEnabled = backgroundEnabled,
    align = enumOrDefault(align, OverlayAlign.CENTER),
    xFraction = xFraction,
    yFraction = yFraction,
    outlineEnabled = outlineEnabled,
    outlineColorArgb = outlineColorArgb,
)

fun Project.toEntity(now: Long = updatedAt): ProjectEntity = ProjectEntity(
    id = id,
    name = name,
    createdAt = createdAt,
    updatedAt = now,
    aspect = aspect.name,
    thumbnailPath = thumbnailPath,
    exportResolution = exportSettings.resolution.name,
    exportFps = exportSettings.fps,
    exportQuality = exportSettings.quality.name,
    durationMs = TimelineCalculator.totalDurationMs(this),
    clipCount = clips.size,
)

fun MediaAsset.toAssetEntity(projectId: String): AssetEntity = AssetEntity(
    id = id,
    projectId = projectId,
    uri = uri,
    displayName = displayName,
    mimeType = mimeType,
    durationMs = durationMs,
    width = width,
    height = height,
    kind = kind.name,
    localPath = localPath,
    sizeBytes = sizeBytes,
    originUri = originUri,
)

fun ProjectSummaryRow.toDomain(): com.cutedit.app.domain.model.ProjectSummary =
    com.cutedit.app.domain.model.ProjectSummary(
        id = id,
        name = name,
        updatedAt = updatedAt,
        thumbnailPath = thumbnailPath,
        durationMs = durationMs,
        clipCount = clipCount,
    )
