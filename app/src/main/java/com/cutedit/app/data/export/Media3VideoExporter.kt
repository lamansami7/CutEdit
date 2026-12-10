package com.cutedit.app.data.export

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SpeedChangingAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.audio.ToInt16PcmAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.AlphaScale
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.Presentation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.cutedit.app.core.media.RenderedOverlay
import com.cutedit.app.core.media.TextBitmapRenderer
import com.cutedit.app.core.media.VideoEffectFactory
import com.cutedit.app.domain.model.ExportSettings
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.repository.ExportOutcome
import com.cutedit.app.domain.repository.VideoExporter
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Exports a project to H.264/AAC MP4 using Media3 Transformer.
 *
 * The render plan splits clips at text and transition boundaries, which lets us use Media3's
 * static effects for timed overlays and fades. Audio tracks are mixed by adding one composition
 * sequence per track with silence gaps for their timeline offsets.
 */
/** Encoder-side failures that can mean this device cannot encode true portrait H.264. */
@OptIn(UnstableApi::class)
internal fun shouldRetryPortrait(errorCode: Int?): Boolean = errorCode != null && errorCode in setOf(
    ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
    ExportException.ERROR_CODE_ENCODING_FAILED,
    ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED,
)

@OptIn(UnstableApi::class)
class Media3VideoExporter(private val context: Context) : VideoExporter {

    private var activeTransformer: Transformer? = null
    private var pending: CompletableDeferred<ExportOutcome>? = null

    override suspend fun export(
        project: Project,
        outputPath: String,
        onProgress: (percent: Float) -> Unit,
    ): ExportOutcome = withContext(Dispatchers.Main.immediate) {
        if (pending != null) {
            return@withContext ExportOutcome.Failure("An export is already running.")
        }
        val settings = project.exportSettings
        val planResult = ExportPlanBuilder.build(project, settings)
        val plan = when (planResult) {
            is ExportPlanResult.Invalid -> return@withContext ExportOutcome.Failure(planResult.message)
            is ExportPlanResult.Ready -> planResult.plan
        }
        val missingVisual = plan.videoSegments.firstOrNull { segment ->
            segment.asset.localPath?.let { !File(it).exists() } ?: false
        }
        if (missingVisual != null) {
            return@withContext ExportOutcome.Failure(
                "A clip's media file is missing from this device. Re-import it and try again.",
            )
        }
        val outputFile = File(outputPath)
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists() && !outputFile.delete()) {
            return@withContext ExportOutcome.Failure(
                "CutEdit couldn't replace the previous export file. Try a new file name.",
            )
        }

        val bitmapCache = mutableMapOf<String, RenderedOverlay?>()
        val composition = runCatching { buildComposition(plan, project, bitmapCache) }
            .getOrElse { error ->
                return@withContext ExportOutcome.Failure(
                    "The export could not be prepared: ${error.message ?: "unknown problem"}",
                    error,
                )
            }
        val scope = this

        suspend fun runAttempt(encodePortrait: Boolean): ExportOutcome {
            val completion = CompletableDeferred<ExportOutcome>()
            pending = completion
            val transformer = Transformer.Builder(context)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                // Without this Transformer encodes portrait output as landscape frames plus a 90°
                // rotation matrix. That plays correctly in most players but several sharing targets
                // and desktop tools ignore the matrix, so vertical projects are encoded 1080x1920.
                .setPortraitEncodingEnabled(encodePortrait)
                .setEncoderFactory(
                    DefaultEncoderFactory.Builder(context)
                        .setRequestedVideoEncoderSettings(
                            VideoEncoderSettings.Builder()
                                .setBitrate(plan.bitrate)
                                .build(),
                        )
                        .build(),
                )
                .setListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        val file = File(outputPath)
                        if (!file.exists() || file.length() <= 0L) {
                            completion.complete(
                                ExportOutcome.Failure(
                                    "The encoder finished but the video file is empty. " +
                                        "Check free storage and try again.",
                                ),
                            )
                            return
                        }
                        completion.complete(
                            ExportOutcome.Success(
                                filePath = outputPath,
                                durationMs = exportResult.durationMs.takeIf { it > 0 }
                                    ?: plan.durationMs,
                                sizeBytes = file.length(),
                                warnings = plan.warnings,
                            ),
                        )
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        Log.w(TAG, "Export failed with code ${exportException.errorCode}", exportException)
                        completion.complete(
                            ExportOutcome.Failure(
                                ExportErrorMessages.forCode(
                                    exportException.errorCode,
                                    exportException.message,
                                ),
                                exportException,
                            ),
                        )
                    }
                })
                .build()
            activeTransformer = transformer

            try {
                transformer.start(composition, outputPath)
                val progressJob = scope.launch {
                    val holder = ProgressHolder()
                    while (!completion.isCompleted) {
                        if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress((holder.progress / 100f).coerceIn(0f, 1f))
                        }
                        delay(250)
                    }
                }
                val outcome = completion.await()
                progressJob.cancel()
                when (outcome) {
                    is ExportOutcome.Success -> onProgress(1f)
                    else -> runCatching { outputFile.delete() }
                }
                return outcome
            } catch (error: Exception) {
                runCatching { outputFile.delete() }
                return ExportOutcome.Failure(
                    "The export could not be started. ${error.message ?: ""}".trim(),
                    error,
                )
            } finally {
                activeTransformer = null
                pending = null
            }
        }

        try {
            val wantsPortrait = plan.height > plan.width
            val first = runAttempt(encodePortrait = wantsPortrait)
            var usedFallback = false
            val outcome = if (
                wantsPortrait &&
                first is ExportOutcome.Failure &&
                shouldRetryPortrait((first.cause as? ExportException)?.errorCode)
            ) {
                // Some encoders only advertise landscape H.264 sizes. Retry once with Transformer's
                // widely-supported landscape + display-matrix mode rather than failing the export.
                Log.w(TAG, "Portrait encoding failed; retrying with rotation metadata", first.cause)
                usedFallback = true
                onProgress(0f)
                runCatching { outputFile.delete() }
                runAttempt(encodePortrait = false)
            } else {
                first
            }
            if (outcome is ExportOutcome.Success && usedFallback) {
                outcome.copy(
                    warnings = (
                        outcome.warnings + "This device's encoder could not write a true portrait file, " +
                            "so the MP4 uses a 90° rotation flag. Most players still show it upright."
                        ).distinct(),
                )
            } else {
                outcome
            }
        } finally {
            // The composition may still release its overlay textures after completion; let GC reclaim
            // the tight bitmaps instead of recycling a bitmap Media3 could still reference.
            bitmapCache.clear()
        }
    }

    override fun cancel() {
        pending?.complete(ExportOutcome.Cancelled)
        activeTransformer?.cancel()
    }

    private fun buildComposition(
        plan: ExportPlan,
        project: Project,
        bitmapCache: MutableMap<String, RenderedOverlay?>,
    ): Composition {
        val sequences = mutableListOf<EditedMediaItemSequence>()
        val videoSequence = EditedMediaItemSequence.Builder(
            plan.videoSegments.map { segment -> buildVideoItem(segment, plan, bitmapCache) },
        ).build()
        sequences += videoSequence
        plan.audioSegments.forEach { segment ->
            val builder = EditedMediaItemSequence.Builder()
            if (segment.timelineStartMs > 0) builder.addGap(segment.timelineStartMs * 1000L)
            builder.addItem(buildAudioItem(segment))
            sequences += builder.build()
        }
        return Composition.Builder(sequences)
            // A project normally mixes photos (no audio) with videos (audio). Transformer requires
            // sequence-consistent tracks; forcing the audio track fills gaps with silence instead of
            // rejecting the composition. All audio-bearing items are normalized to stereo 16-bit
            // PCM below, which is the other half of Transformer's sequence contract.
            .experimentalSetForceAudioTrack(true)
            .build()
    }

    private fun buildVideoItem(
        segment: ExportVideoSegment,
        plan: ExportPlan,
        bitmapCache: MutableMap<String, RenderedOverlay?>,
    ): EditedMediaItem {
        val asset = segment.asset
        val uri = asset.localPath?.let { Uri.fromFile(File(it)) } ?: Uri.parse(asset.uri)
        val mediaItemBuilder = MediaItem.Builder().setUri(uri)
        if (segment.isImage) {
            mediaItemBuilder.setImageDurationMs(segment.durationMs.coerceAtLeast(1L))
        } else {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(segment.sourceStartMs)
                    .setEndPositionMs(segment.sourceEndMs)
                    .build(),
            )
        }
        val itemBuilder = EditedMediaItem.Builder(mediaItemBuilder.build())
        if (segment.isImage) {
            itemBuilder.setFrameRate(plan.fps)
            itemBuilder.setRemoveAudio(true)
        } else if (segment.clip.isMuted) {
            itemBuilder.setRemoveAudio(true)
        }

        val speed = segment.clip.speed.coerceIn(0.25f, 4f)
        val videoEffects = mutableListOf<Effect>()
        if (!segment.isImage && speed != 1f) {
            videoEffects += SpeedChangeEffect(speed)
        }
        VideoEffectFactory.cropEffect(segment.clip)?.let(videoEffects::add)
        videoEffects += VideoEffectFactory.colourEffects(segment.clip)
        VideoEffectFactory.rotationEffect(segment.clip)?.let(videoEffects::add)
        videoEffects += Presentation.createForWidthAndHeight(
            plan.width,
            plan.height,
            if (segment.clip.fillFrame) {
                Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            } else {
                Presentation.LAYOUT_SCALE_TO_FIT
            },
        )
        segment.transition?.let { frame ->
            videoEffects += TransitionMatrixEffect(frame.type, frame.progress)
        }
        // Text is a UI overlay in preview: it must not slide/scale with the media transform.
        // Applying it after the transition keeps slide/zoom text stationary; the alpha below still
        // dims it during a fade, exactly like the preview scrim.
        if (segment.overlays.isNotEmpty()) {
            val key = overlayCacheKey(segment.overlays, plan.width, plan.height)
            val rendered = bitmapCache[key] ?: TextBitmapRenderer.renderTight(
                segment.overlays,
                plan.width,
                plan.height,
            )?.also { bitmapCache[key] = it }
            if (rendered != null) {
                val centerX = rendered.left + rendered.bitmap.width / 2f
                val centerY = rendered.top + rendered.bitmap.height / 2f
                val anchorX = ((centerX / rendered.frameWidth) * 2f - 1f).coerceIn(-1f, 1f)
                val anchorY = (1f - (centerY / rendered.frameHeight) * 2f).coerceIn(-1f, 1f)
                val settings = OverlaySettings.Builder()
                    .setBackgroundFrameAnchor(anchorX, anchorY)
                    .build()
                videoEffects += OverlayEffect(
                    listOf(BitmapOverlay.createStaticBitmapOverlay(rendered.bitmap, settings)),
                )
            }
        }
        if (segment.alpha < 0.999f) {
            videoEffects += AlphaScale(segment.alpha.coerceIn(0.001f, 1f))
        }
        if (!segment.isImage) {
            videoEffects += FrameDropEffect.createDefaultFrameDropEffect(plan.fps.toFloat())
        }

        val audioProcessors = mutableListOf<AudioProcessor>()
        if (!segment.clip.isMuted && !segment.isImage) {
            audioProcessors += ToInt16PcmAudioProcessor()
            if (speed != 1f) {
                audioProcessors += SpeedChangingAudioProcessor(ConstantSpeedProvider(speed))
            }
            audioProcessors += stereoMixingProcessor()
            // A clip is cut into segments at text and transition boundaries. Run its fades only on
            // the first and last segment, otherwise the volume would dip at every caption.
            val fadeInMs = if (segment.timelineStartMs <= segment.clipStartMs) {
                segment.clip.audioFadeInMs.coerceIn(0L, segment.durationMs)
            } else {
                0L
            }
            val fadeOutMs = if (segment.timelineEndMs >= segment.clipEndMs) {
                segment.clip.audioFadeOutMs.coerceIn(0L, segment.durationMs)
            } else {
                0L
            }
            if (segment.clip.volume < 0.999f || fadeInMs > 0L || fadeOutMs > 0L) {
                audioProcessors += GainAudioProcessor(
                    volume = segment.clip.volume,
                    fadeInMs = fadeInMs,
                    fadeOutMs = fadeOutMs,
                    totalDurationMs = segment.durationMs,
                )
            }
        }
        itemBuilder.setEffects(EffectsFactory.create(audioProcessors, videoEffects))
        return itemBuilder.build()
    }

    private fun buildAudioItem(segment: ExportAudioSegment): EditedMediaItem {
        val asset = segment.asset
        val uri = asset.localPath?.let { Uri.fromFile(File(it)) } ?: Uri.parse(asset.uri)
        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(segment.sourceStartMs)
                    .setEndPositionMs(segment.sourceEndMs)
                    .build(),
            )
            .build()
        val audioProcessors = mutableListOf<AudioProcessor>(
            ToInt16PcmAudioProcessor(),
            stereoMixingProcessor(),
            GainAudioProcessor(
                volume = segment.clip.volume,
                fadeInMs = segment.clip.fadeInMs,
                fadeOutMs = segment.clip.fadeOutMs,
                totalDurationMs = segment.durationMs,
            ),
        )
        return EditedMediaItem.Builder(mediaItem)
            .setRemoveVideo(true)
            .setEffects(EffectsFactory.create(audioProcessors, emptyList()))
            .build()
    }

    private fun overlayCacheKey(
        overlays: List<com.cutedit.app.domain.model.TextOverlay>,
        width: Int,
        height: Int,
    ): String = buildString {
        append(width).append('x').append(height).append('|')
        overlays.forEach { overlay ->
            append(overlay.id).append(':')
            append(overlay.text).append(':')
            append(overlay.font).append(':')
            append(overlay.fontSizeFraction).append(':')
            append(overlay.colorArgb).append(':')
            append(overlay.backgroundColorArgb).append(':')
            append(overlay.backgroundEnabled).append(':')
            append(overlay.align).append(':')
            append(overlay.xFraction).append(':')
            append(overlay.yFraction).append(':')
            append(overlay.outlineEnabled).append(':')
            append(overlay.outlineColorArgb).append(';')
        }
    }

    private fun stereoMixingProcessor(): ChannelMixingAudioProcessor =
        ChannelMixingAudioProcessor().apply {
            for (inputChannels in 1..8) {
                putChannelMixingMatrix(
                    if (inputChannels <= 2) {
                        ChannelMixingMatrix.create(inputChannels, 2)
                    } else {
                        // Even downmix keeps every source channel audible for uncommon layouts.
                        ChannelMixingMatrix(
                            inputChannels,
                            2,
                            FloatArray(inputChannels * 2) { 1f / inputChannels },
                        )
                    },
                )
            }
        }

    private class ConstantSpeedProvider(private val speed: Float) : SpeedProvider {
        override fun getSpeed(timeUs: Long): Float = speed
        override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
    }

    private companion object {
        const val TAG = "Media3VideoExporter"
    }
}

/**
 * Creates a Media3 Effects instance without exposing the constructor's unstable annotation
 * throughout the exporter.
 */
@OptIn(UnstableApi::class)
private object EffectsFactory {
    fun create(
        audioProcessors: List<AudioProcessor>,
        videoEffects: List<Effect>,
    ): Effects = Effects(audioProcessors, videoEffects)
}
