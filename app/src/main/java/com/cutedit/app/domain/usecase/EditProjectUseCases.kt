package com.cutedit.app.domain.usecase

import com.cutedit.app.core.common.newId
import com.cutedit.app.domain.model.AudioClip
import com.cutedit.app.domain.model.MediaAsset
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.TextOverlay
import com.cutedit.app.domain.model.Transition
import com.cutedit.app.domain.model.TransitionType
import com.cutedit.app.domain.model.VideoClip
import com.cutedit.app.domain.timeline.TimelineCalculator
import kotlin.math.roundToLong

/**
 * Every editing operation is a pure transformation of [Project]. The editor holds the result in
 * its undo stack and saves it; nothing here touches disk.
 */
class EditProjectUseCases {

    fun trimClip(project: Project, clipId: String, trimStartMs: Long, trimEndMs: Long): Project {
        val clip = project.clip(clipId) ?: return project
        if (clip.kind == MediaKind.IMAGE) {
            // A photo has no source footage to trim; its trim range is its timeline duration.
            val duration = trimEndMs.coerceIn(500L, 30_000L)
            if (clip.trimStartMs == 0L && clip.trimEndMs == duration) return project
            return updateClip(project, clipId) { it.copy(trimStartMs = 0L, trimEndMs = duration) }
        }
        val assetDuration = project.asset(clip.assetId)?.takeIf { it.kind != MediaKind.IMAGE }?.durationMs
            ?: clip.trimEndMs
        val minLength = TimelineCalculator.MIN_SOURCE_FRAME_MS
        val safeAssetDuration = assetDuration.coerceAtLeast(minLength)
        var start = trimStartMs.coerceIn(0L, (safeAssetDuration - minLength).coerceAtLeast(0L))
        var end = trimEndMs.coerceIn(start + minLength, maxOf(safeAssetDuration, start + minLength))
        if (end - start < minLength) {
            start = (end - minLength).coerceAtLeast(0L)
            end = (start + minLength).coerceAtMost(maxOf(safeAssetDuration, minLength))
        }
        if (start == clip.trimStartMs && end == clip.trimEndMs) return project
        return updateClip(project, clipId) { it.copy(trimStartMs = start, trimEndMs = end) }
    }

    fun splitClip(project: Project, clipId: String, atTimelineMs: Long): Project {
        val placement = TimelineCalculator.placementForClip(project, clipId) ?: return project
        val offset = atTimelineMs - placement.startMs
        val minTimeline = (TimelineCalculator.MIN_SOURCE_FRAME_MS / placement.clip.speed).roundToLong()
            .coerceAtLeast(TimelineCalculator.MIN_CLIP_DURATION_MS)
        if (offset < minTimeline || offset > placement.durationMs - minTimeline) return project

        val splitSource = TimelineCalculator.sourcePositionAt(placement, atTimelineMs)
        if (splitSource - placement.clip.trimStartMs < TimelineCalculator.MIN_SOURCE_FRAME_MS ||
            placement.clip.trimEndMs - splitSource < TimelineCalculator.MIN_SOURCE_FRAME_MS
        ) {
            return project
        }
        val left = placement.clip.copy(
            trimEndMs = splitSource,
            transition = placement.clip.transition,
        )
        val right = placement.clip.copy(
            id = newId(),
            trimStartMs = splitSource,
            transition = Transition(),
        )
        val updated = project.clips.toMutableList()
        updated[placement.index] = left
        updated.add(placement.index + 1, right)
        return project.copy(clips = updated)
    }

    fun deleteClip(project: Project, clipId: String): Project {
        val updated = project.clips.filterNot { it.id == clipId }
        if (updated.size == project.clips.size) return project
        val normalized = updated.mapIndexed { index, clip ->
            if (index == 0 && clip.transition.isActive) clip.copy(transition = Transition()) else clip
        }
        return project.copy(clips = normalized)
    }

    fun duplicateClip(project: Project, clipId: String): Project {
        val index = project.clips.indexOfFirst { it.id == clipId }
        if (index < 0) return project
        val original = project.clips[index]
        val copy = original.copy(id = newId(), transition = Transition())
        val updated = project.clips.toMutableList()
        updated.add(index + 1, copy)
        return project.copy(clips = updated)
    }

    fun moveClip(project: Project, fromIndex: Int, toIndex: Int): Project {
        if (fromIndex !in project.clips.indices || toIndex !in project.clips.indices) return project
        if (fromIndex == toIndex) return project
        val updated = project.clips.toMutableList()
        val clip = updated.removeAt(fromIndex)
        updated.add(toIndex, clip)
        // Whatever ends up first cannot have an incoming transition.
        val normalized = updated.mapIndexed { index, item ->
            if (index == 0 && item.transition.isActive) item.copy(transition = Transition()) else item
        }
        return project.copy(clips = normalized)
    }

    fun updateClip(project: Project, clipId: String, transform: (VideoClip) -> VideoClip): Project {
        if (project.clips.none { it.id == clipId }) return project
        return project.copy(
            clips = project.clips.map { clip ->
                if (clip.id == clipId) transform(clip) else clip
            },
        )
    }

    fun setTransition(project: Project, clipId: String, transition: Transition): Project {
        val index = project.clips.indexOfFirst { it.id == clipId }
        if (index <= 0) return project // first clip has nothing to transition from
        val safe = transition.copy(
            durationMs = transition.durationMs.coerceIn(100L, 2_000L),
        )
        return updateClip(project, clipId) { it.copy(transition = safe) }
    }

    fun addTextOverlay(
        project: Project,
        playheadMs: Long,
        text: String = "Your text",
    ): Project {
        val duration = TimelineCalculator.videoDurationMs(project)
        if (duration <= 0L) return project
        val overlayDuration = 3_000L.coerceAtMost(duration)
        val start = playheadMs.coerceIn(0L, (duration - overlayDuration).coerceAtLeast(0L))
        val overlay = TextOverlay(
            id = newId(),
            text = text,
            startMs = start,
            endMs = start + overlayDuration,
        )
        return project.copy(textOverlays = project.textOverlays + overlay)
    }

    fun updateTextOverlay(project: Project, overlayId: String, transform: (TextOverlay) -> TextOverlay): Project {
        if (project.textOverlays.none { it.id == overlayId }) return project
        return project.copy(
            textOverlays = project.textOverlays.map { overlay ->
                if (overlay.id != overlayId) overlay
                else transform(overlay).let { updated ->
                    val projectDuration = TimelineCalculator.videoDurationMs(project)
                    val start = updated.startMs.coerceIn(0L, (projectDuration - 1).coerceAtLeast(0L))
                    val end = updated.endMs.coerceIn(start + 100L, maxOf(projectDuration, start + 100L))
                    updated.copy(startMs = start, endMs = end)
                }
            },
        )
    }

    fun deleteTextOverlay(project: Project, overlayId: String): Project =
        project.copy(textOverlays = project.textOverlays.filterNot { it.id == overlayId })

    /** Copies a text layer with the same style, at the same timing, as a new layer on top. */
    fun duplicateTextOverlay(project: Project, overlayId: String): Project {
        val overlay = project.textOverlay(overlayId) ?: return project
        val duration = TimelineCalculator.videoDurationMs(project)
        if (duration <= 0L) return project
        val start = overlay.startMs.coerceIn(0L, (duration - 1L).coerceAtLeast(0L))
        val end = overlay.endMs.coerceIn(start + 100L, maxOf(duration, start + 100L))
        return project.copy(
            textOverlays = project.textOverlays + overlay.copy(
                id = newId(),
                startMs = start,
                endMs = end,
            ),
        )
    }

    fun addAudioClip(project: Project, asset: MediaAsset, startMs: Long = 0L): Project {
        val duration = asset.durationMs.coerceAtLeast(500L)
        val clip = AudioClip(
            id = newId(),
            assetId = asset.id,
            timelineStartMs = startMs.coerceAtLeast(0L),
            trimStartMs = 0L,
            trimEndMs = duration,
        )
        return project.copy(audioClips = project.audioClips + clip)
    }

    fun addAudioClip(project: Project, asset: MediaAsset, startMs: Long, durationMs: Long): Project {
        val duration = durationMs.coerceIn(100L, asset.durationMs.coerceAtLeast(100L))
        val clip = AudioClip(
            id = newId(),
            assetId = asset.id,
            timelineStartMs = startMs.coerceAtLeast(0L),
            trimStartMs = 0L,
            trimEndMs = duration,
        )
        return project.copy(audioClips = project.audioClips + clip)
    }

    fun updateAudioClip(project: Project, audioId: String, transform: (AudioClip) -> AudioClip): Project {
        if (project.audioClips.none { it.id == audioId }) return project
        return project.copy(
            audioClips = project.audioClips.map { clip ->
                if (clip.id != audioId) clip
                else transform(clip).let { updated ->
                    val assetDuration = project.asset(updated.assetId)?.durationMs
                        ?: updated.trimEndMs
                    val start = updated.trimStartMs.coerceIn(0L, (assetDuration - 100L).coerceAtLeast(0L))
                    val end = updated.trimEndMs.coerceIn(start + 100L, assetDuration.coerceAtLeast(start + 100L))
                    val duration = end - start
                    updated.copy(
                        trimStartMs = start,
                        trimEndMs = end,
                        timelineStartMs = updated.timelineStartMs.coerceAtLeast(0L),
                        fadeInMs = updated.fadeInMs.coerceIn(0L, duration),
                        fadeOutMs = updated.fadeOutMs.coerceIn(0L, duration),
                    )
                }
            },
        )
    }

    fun deleteAudioClip(project: Project, audioId: String): Project =
        project.copy(audioClips = project.audioClips.filterNot { it.id == audioId })

    /** Adds imported assets as clips (video/image) to the end of the video track. */
    fun addAssets(project: Project, assets: List<MediaAsset>): Project {
        val visual = assets.filter { it.kind == MediaKind.VIDEO || it.kind == MediaKind.IMAGE }
        if (visual.isEmpty()) return project
        val existingIds = project.assets.map { it.id }.toSet()
        val newVisual = visual.filterNot { it.id in existingIds }
        if (newVisual.isEmpty()) return project
        val newClips = newVisual.map { asset ->
            TimelineCalculator.clipForAsset(
                assetId = asset.id,
                kind = asset.kind,
                durationMs = asset.durationMs,
                id = newId(),
            )
        }
        return project.copy(
            clips = project.clips + newClips,
            assets = project.assets + newVisual,
        )
    }

    fun rename(project: Project, name: String): Project =
        project.copy(name = name.trim().take(60).ifBlank { project.name })

    fun withTransition(project: Project, clipId: String, type: TransitionType, durationMs: Long): Project =
        setTransition(project, clipId, Transition(type, durationMs))
}
