package com.cutedit.app.domain.timeline

import com.cutedit.app.domain.model.AudioClip
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.TextOverlay
import com.cutedit.app.domain.model.VideoClip
import kotlin.math.roundToLong

/** A clip together with its computed position on the project timeline. */
data class ClipPlacement(
    val clip: VideoClip,
    val index: Int,
    val startMs: Long,
    val durationMs: Long,
) {
    val endMs: Long get() = startMs + durationMs
}

/**
 * Pure timeline math. Everything that decides where a clip sits, how long it lasts, or which
 * source range a timeline position maps to lives here so it can be tested without Android.
 */
object TimelineCalculator {

    const val MIN_CLIP_DURATION_MS = 100L
    const val MIN_SOURCE_FRAME_MS = 33L
    const val DEFAULT_IMAGE_DURATION_MS = 3_000L

    fun videoDurationMs(project: Project): Long = layOut(project).lastOrNull()?.endMs ?: 0L

    fun totalDurationMs(project: Project): Long = videoDurationMs(project)

    /** True when Play should restart at zero instead of resuming an ended player. */
    fun shouldRestartFromStart(playheadMs: Long, totalDurationMs: Long): Boolean =
        totalDurationMs > 0L && playheadMs >= totalDurationMs - 5L

    /** A position that still belongs to the final frame, without falling off the timeline. */
    fun endOfPlaybackPositionMs(totalDurationMs: Long): Long =
        (totalDurationMs - 1L).coerceAtLeast(0L)

    fun layOut(project: Project): List<ClipPlacement> {
        var cursor = 0L
        return project.clips.mapIndexed { index, clip ->
            val duration = clip.durationMs
            val placement = ClipPlacement(clip, index, cursor, duration)
            cursor += duration
            placement
        }
    }

    fun placementForClip(project: Project, clipId: String): ClipPlacement? =
        layOut(project).firstOrNull { it.clip.id == clipId }

    fun placementAt(project: Project, positionMs: Long): ClipPlacement? {
        val placements = layOut(project)
        if (placements.isEmpty()) return null
        return placements.firstOrNull { positionMs >= it.startMs && positionMs < it.endMs }
            ?: placements.last()
    }

    /** Timeline position -> source position inside the clip, accounting for speed. */
    fun sourcePositionAt(placement: ClipPlacement, timelinePositionMs: Long): Long {
        val offset = (timelinePositionMs - placement.startMs).coerceAtLeast(0L)
        val sourceOffset = (offset * placement.clip.speed).roundToLong()
        return (placement.clip.trimStartMs + sourceOffset)
            .coerceIn(placement.clip.trimStartMs, placement.clip.trimEndMs)
    }

    /** Source offset inside a clip -> timeline position. */
    fun timelinePositionForSource(placement: ClipPlacement, sourceMs: Long): Long {
        val sourceOffset = (sourceMs - placement.clip.trimStartMs).coerceAtLeast(0L)
        return placement.startMs + (sourceOffset / placement.clip.speed).roundToLong()
    }

    /** Start of the selected clip on the timeline. */
    fun clipStartMs(project: Project, clipId: String): Long =
        placementForClip(project, clipId)?.startMs ?: 0L

    fun clipDurationMs(project: Project, clipId: String): Long =
        placementForClip(project, clipId)?.durationMs ?: 0L

    /**
     * The transition duration that can actually be rendered: it may never consume more than a
     * third of either neighbouring clip, which also keeps the preview overlay understandable.
     */
    fun effectiveTransitionMs(project: Project, placement: ClipPlacement): Long {
        if (placement.index <= 0) return 0L
        if (!placement.clip.transition.isActive) return 0L
        val previous = layOut(project).getOrNull(placement.index - 1) ?: return 0L
        val maximum = minOf(
            placement.clip.transition.durationMs,
            placement.durationMs / 3,
            previous.durationMs / 3,
        )
        return if (maximum >= MIN_CLIP_DURATION_MS) maximum else 0L
    }

    fun audioDurationEndMs(project: Project): Long =
        project.audioClips.maxOfOrNull { it.timelineEndMs } ?: 0L

    fun textOverlayEndMs(project: Project): Long =
        project.textOverlays.maxOfOrNull { it.endMs } ?: 0L

    /** Clips that overlap the given timeline range, sorted by track order. */
    fun clipsInRange(project: Project, startMs: Long, endMs: Long): List<ClipPlacement> =
        layOut(project).filter { it.startMs < endMs && it.endMs > startMs }

    fun textOverlaysAt(project: Project, positionMs: Long): List<TextOverlay> =
        project.textOverlays.filter { positionMs >= it.startMs && positionMs < it.endMs }

    fun audioClipsAt(project: Project, positionMs: Long): List<AudioClip> =
        project.audioClips.filter { positionMs >= it.timelineStartMs && positionMs < it.timelineEndMs }

    /**
     * Snaps [positionMs] to interesting edges (clip boundaries, audio edges, text edges, zero)
     * when one is within [thresholdMs]. Ignores the edge closest to the position so scrubbing
     * feels natural.
     */
    fun snapPosition(
        project: Project,
        positionMs: Long,
        thresholdMs: Long = 90L,
        includePlayhead: Long? = null,
    ): Long {
        val candidates = buildList {
            add(0L)
            layOut(project).forEach {
                add(it.startMs)
                add(it.endMs)
            }
            project.audioClips.forEach {
                add(it.timelineStartMs)
                add(it.timelineEndMs)
            }
            project.textOverlays.forEach {
                add(it.startMs)
                add(it.endMs)
            }
            includePlayhead?.let { add(it) }
        }
        val nearest = candidates.minByOrNull { kotlin.math.abs(it - positionMs) } ?: return positionMs
        return if (kotlin.math.abs(nearest - positionMs) <= thresholdMs) nearest else positionMs
    }

    /** Builds a first clip for an imported asset. */
    fun clipForAsset(
        assetId: String,
        kind: MediaKind,
        durationMs: Long,
        id: String,
    ): VideoClip {
        val duration = when {
            kind == MediaKind.IMAGE -> DEFAULT_IMAGE_DURATION_MS
            durationMs > 0L -> durationMs
            else -> DEFAULT_IMAGE_DURATION_MS
        }
        return VideoClip(
            id = id,
            assetId = assetId,
            kind = kind,
            trimStartMs = 0L,
            trimEndMs = duration,
            // Photos always filled the frame before the toggle existed; keep that look.
            fillFrame = kind == MediaKind.IMAGE,
        )
    }
}
