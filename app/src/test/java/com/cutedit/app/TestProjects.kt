package com.cutedit.app

import com.cutedit.app.domain.model.AudioClip
import com.cutedit.app.domain.model.ExportSettings
import com.cutedit.app.domain.model.MediaAsset
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.ProjectAspect
import com.cutedit.app.domain.model.TextOverlay
import com.cutedit.app.domain.model.Transition
import com.cutedit.app.domain.model.VideoClip

/** Small, explicit fixtures shared by the JVM tests. */
object TestProjects {

    fun asset(
        id: String = "asset-1",
        kind: MediaKind = MediaKind.VIDEO,
        durationMs: Long = 10_000L,
        mimeType: String = if (kind == MediaKind.VIDEO) "video/mp4" else "image/jpeg",
    ) = MediaAsset(
        id = id,
        uri = "content://test/$id",
        displayName = "$id.${if (kind == MediaKind.VIDEO) "mp4" else "jpg"}",
        mimeType = mimeType,
        durationMs = durationMs,
        width = 1920,
        height = 1080,
        kind = kind,
        localPath = null,
    )

    fun clip(
        id: String = "clip-1",
        assetId: String = "asset-1",
        kind: MediaKind = MediaKind.VIDEO,
        trimStartMs: Long = 0L,
        trimEndMs: Long = 4_000L,
        speed: Float = 1f,
        transition: Transition = Transition(),
    ) = VideoClip(
        id = id,
        assetId = assetId,
        kind = kind,
        trimStartMs = trimStartMs,
        trimEndMs = trimEndMs,
        speed = speed,
        transition = transition,
    )

    fun audio(
        id: String = "audio-1",
        assetId: String = "audio-asset",
        startMs: Long = 0L,
        trimStartMs: Long = 0L,
        trimEndMs: Long = 5_000L,
    ) = AudioClip(
        id = id,
        assetId = assetId,
        timelineStartMs = startMs,
        trimStartMs = trimStartMs,
        trimEndMs = trimEndMs,
    )

    fun text(
        id: String = "text-1",
        startMs: Long = 1_000L,
        endMs: Long = 2_000L,
        text: String = "Hello",
    ) = TextOverlay(id = id, text = text, startMs = startMs, endMs = endMs)

    fun project(
        clips: List<VideoClip> = listOf(clip()),
        assets: List<MediaAsset> = listOf(asset()),
        audioClips: List<AudioClip> = emptyList(),
        textOverlays: List<TextOverlay> = emptyList(),
        aspect: ProjectAspect = ProjectAspect.LANDSCAPE_16_9,
        exportSettings: ExportSettings = ExportSettings(),
    ) = Project(
        id = "project-1",
        name = "Test project",
        createdAt = 1_000L,
        updatedAt = 2_000L,
        aspect = aspect,
        clips = clips,
        assets = assets,
        audioClips = audioClips,
        textOverlays = textOverlays,
        exportSettings = exportSettings,
    )
}
