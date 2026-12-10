package com.cutedit.app.data.export

import com.cutedit.app.domain.model.AudioClip
import com.cutedit.app.domain.model.ExportSettings
import com.cutedit.app.domain.model.MediaAsset
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.TextOverlay
import com.cutedit.app.domain.model.TransitionType
import com.cutedit.app.domain.model.VideoClip
import com.cutedit.app.domain.timeline.TimelineCalculator

data class ExportVideoSegment(
    val clip: VideoClip,
    val asset: MediaAsset,
    val timelineStartMs: Long,
    val durationMs: Long,
    val sourceStartMs: Long,
    val sourceEndMs: Long,
    val alpha: Float = 1f,
    val transition: ExportTransitionFrame? = null,
    val overlays: List<TextOverlay> = emptyList(),
    /** Where the whole clip starts, so per-clip fades run once instead of once per segment. */
    val clipStartMs: Long = timelineStartMs,
    val clipDurationMs: Long = durationMs,
) {
    val isImage: Boolean get() = clip.kind == MediaKind.IMAGE
    val timelineEndMs: Long get() = timelineStartMs + durationMs
    val clipEndMs: Long get() = clipStartMs + clipDurationMs
}

data class ExportTransitionFrame(
    val type: TransitionType,
    val progress: Float,
)

data class ExportAudioSegment(
    val clip: AudioClip,
    val asset: MediaAsset,
    val timelineStartMs: Long,
    val durationMs: Long,
    val sourceStartMs: Long,
    val sourceEndMs: Long,
)

data class ExportPlan(
    val width: Int,
    val height: Int,
    val fps: Int,
    val bitrate: Int,
    val durationMs: Long,
    val videoSegments: List<ExportVideoSegment>,
    val audioSegments: List<ExportAudioSegment>,
    val warnings: List<String>,
)

sealed interface ExportPlanResult {
    data class Ready(val plan: ExportPlan) : ExportPlanResult
    data class Invalid(val message: String) : ExportPlanResult
}

/**
 * Turns a project into a list of render segments. Splitting at text boundaries and transition
 * ticks lets the renderer apply timed effects using static Media3 effects, which keeps the export
 * deterministic and works on mid-range phones.
 *
 * This class is intentionally free of Android APIs so it can be unit tested.
 */
object ExportPlanBuilder {

    private const val TRANSITION_STEPS = 12
    private const val MIN_SEGMENT_MS = 24L

    fun build(project: Project, settings: ExportSettings): ExportPlanResult {
        if (project.clips.isEmpty()) {
            return ExportPlanResult.Invalid("Add at least one video or photo before exporting.")
        }
        val placements = TimelineCalculator.layOut(project)
        val duration = placements.lastOrNull()?.endMs ?: 0L
        if (duration < TimelineCalculator.MIN_CLIP_DURATION_MS) {
            return ExportPlanResult.Invalid("The timeline is too short to export. Add a longer clip.")
        }
        val assetMap = project.assetMap
        val missingVisual = project.clips.firstOrNull { assetMap[it.assetId] == null }
        if (missingVisual != null) {
            return ExportPlanResult.Invalid(
                "A clip is missing its media file. Remove or replace it before exporting.",
            )
        }

        val warnings = mutableListOf<String>()
        if (project.clips.any { it.transition.type == TransitionType.DISSOLVE }) {
            warnings += "Dissolve is exported as a soft fade in this version."
        }
        val videoSegments = mutableListOf<ExportVideoSegment>()
        placements.forEachIndexed { index, placement ->
            val clip = placement.clip
            val asset = assetMap.getValue(clip.assetId)
            val incomingTransition = TimelineCalculator.effectiveTransitionMs(project, placement)
            val incomingType = clip.transition.type
            val next = placements.getOrNull(index + 1)
            val outgoingDuration = next?.let { nextPlacement ->
                val type = nextPlacement.clip.transition.type
                if (type == TransitionType.FADE || type == TransitionType.DISSOLVE) {
                    TimelineCalculator.effectiveTransitionMs(project, nextPlacement)
                } else {
                    0L
                }
            } ?: 0L

            val boundaries = sortedSetOf(placement.startMs, placement.endMs)
            fun addBoundary(value: Long) {
                if (value > placement.startMs + MIN_SEGMENT_MS &&
                    value < placement.endMs - MIN_SEGMENT_MS
                ) {
                    boundaries.add(value)
                }
            }
            if (incomingTransition > 0) {
                for (step in 1 until TRANSITION_STEPS) {
                    addBoundary(placement.startMs + incomingTransition * step / TRANSITION_STEPS)
                }
            }
            if (outgoingDuration > 0) {
                for (step in 1 until TRANSITION_STEPS) {
                    addBoundary(placement.endMs - outgoingDuration + outgoingDuration * step / TRANSITION_STEPS)
                }
            }
            project.textOverlays.filter { it.isValid }.forEach { overlay ->
                addBoundary(overlay.startMs)
                addBoundary(overlay.endMs)
            }

            val ordered = mutableListOf<Long>()
            boundaries.forEach { value ->
                if (ordered.isEmpty() || value - ordered.last() >= MIN_SEGMENT_MS) {
                    ordered.add(value)
                }
            }
            if (ordered.size < 2) {
                ordered.clear()
                ordered.add(placement.startMs)
                ordered.add(placement.endMs)
            } else if (ordered.last() != placement.endMs) {
                if (placement.endMs - ordered.last() < MIN_SEGMENT_MS) ordered.removeAt(ordered.lastIndex)
                ordered.add(placement.endMs)
            }

            for (i in 0 until ordered.size - 1) {
                val segmentStart = ordered[i]
                val segmentEnd = ordered[i + 1]
                if (segmentEnd - segmentStart < 1) continue
                val midpoint = (segmentStart + segmentEnd) / 2
                val sourceEndMs = clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 1L)
                val sourceStart = TimelineCalculator.sourcePositionAt(placement, segmentStart)
                    .coerceIn(clip.trimStartMs, sourceEndMs - 1L)
                val sourceEnd = TimelineCalculator.sourcePositionAt(placement, segmentEnd)
                    .coerceIn(sourceStart + 1L, sourceEndMs)
                var alpha = 1f
                if (incomingTransition > 0 && segmentEnd <= placement.startMs + incomingTransition) {
                    if (incomingType == TransitionType.FADE || incomingType == TransitionType.DISSOLVE) {
                        val progress = (midpoint - placement.startMs).toFloat() / incomingTransition
                        alpha *= progress.coerceIn(0.02f, 1f)
                    }
                }
                if (outgoingDuration > 0 && segmentStart >= placement.endMs - outgoingDuration) {
                    val progress = (midpoint - (placement.endMs - outgoingDuration)).toFloat() /
                        outgoingDuration
                    alpha *= (1f - progress).coerceIn(0.02f, 1f)
                }
                val transitionFrame = if (
                    incomingTransition > 0 &&
                    segmentStart < placement.startMs + incomingTransition &&
                    (incomingType == TransitionType.SLIDE || incomingType == TransitionType.ZOOM)
                ) {
                    ExportTransitionFrame(
                        type = incomingType,
                        progress = (
                            (midpoint - placement.startMs).toFloat() / incomingTransition
                            ).coerceIn(0f, 1f),
                    )
                } else {
                    null
                }
                val overlays = project.textOverlays.filter { overlay ->
                    overlay.isValid && overlay.startMs < segmentEnd && overlay.endMs > segmentStart
                }
                videoSegments += ExportVideoSegment(
                    clip = clip,
                    asset = asset,
                    timelineStartMs = segmentStart,
                    durationMs = segmentEnd - segmentStart,
                    sourceStartMs = sourceStart,
                    sourceEndMs = sourceEnd,
                    alpha = alpha,
                    transition = transitionFrame,
                    overlays = overlays,
                    clipStartMs = placement.startMs,
                    clipDurationMs = placement.durationMs,
                )
            }
        }

        val audioSegments = mutableListOf<ExportAudioSegment>()
        project.audioClips
            .sortedBy { it.timelineStartMs }
            .forEach { audio ->
                val asset = assetMap[audio.assetId]
                if (asset == null) {
                    warnings += "An audio track is missing its file and was skipped."
                    return@forEach
                }
                if (audio.isMuted || audio.volume <= 0f) return@forEach
                val start = audio.timelineStartMs.coerceAtLeast(0L)
                if (start >= duration) return@forEach
                val remaining = duration - start
                val sourceDuration = audio.durationMs
                if (sourceDuration < TimelineCalculator.MIN_CLIP_DURATION_MS) return@forEach
                val audibleDuration = minOf(sourceDuration, remaining)
                audioSegments += ExportAudioSegment(
                    clip = audio,
                    asset = asset,
                    timelineStartMs = start,
                    durationMs = audibleDuration,
                    sourceStartMs = audio.trimStartMs,
                    sourceEndMs = (audio.trimStartMs + audibleDuration).coerceAtMost(audio.trimEndMs),
                )
            }

        val (width, height) = settings.outputSize(project.aspect)
        return ExportPlanResult.Ready(
            ExportPlan(
                width = width,
                height = height,
                fps = settings.fps.coerceIn(24, 60),
                bitrate = settings.bitrate(project.aspect),
                durationMs = duration,
                videoSegments = videoSegments,
                audioSegments = audioSegments,
                warnings = warnings.distinct(),
            ),
        )
    }
}
