package com.cutedit.app.feature.editor

import android.content.Context
import android.util.Log
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.cutedit.app.core.media.VideoEffectFactory
import com.cutedit.app.domain.model.AudioClip
import com.cutedit.app.domain.model.VideoClip
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One audio track that should be audible at the current playhead. */
data class PreviewAudioTrack(
    val clip: AudioClip,
    val uri: Uri,
)

/**
 * Owns the ExoPlayer instances used for the editor. Keeping this out of the ViewModel makes the
 * screen easier to reason about and guarantees every player is released in one place.
 */
@OptIn(UnstableApi::class)
class PreviewPlayer(private val context: Context) {

    val videoPlayer: ExoPlayer = ExoPlayer.Builder(context).build().apply {
        repeatMode = Player.REPEAT_MODE_OFF
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus= */ false,
        )
        volume = 1f
    }

    private val voiceScope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val voices = ConcurrentHashMap<String, ExoPlayer>()
    private var loadedClipId: String? = null
    private var loadedUri: Uri? = null
    private var loadedTrimStartMs = -1L
    private var loadedTrimEndMs = -1L
    private var previewAudioPlayer: ExoPlayer? = null
    private var previewAudioJob: Job? = null

    var onClipEnded: (() -> Unit)? = null
    var onPlayerError: (() -> Unit)? = null

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) onClipEnded?.invoke()
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            Log.w("PreviewPlayer", "Preview playback failed", error)
            onPlayerError?.invoke()
        }
    }

    init {
        videoPlayer.addListener(listener)
    }

    /**
     * Loads a video clip into the preview player. [sourcePositionMs] is an absolute source
     * timestamp; it is converted to the clipped window's relative position.
     */
    fun loadVideo(clip: VideoClip, uri: Uri, sourcePositionMs: Long, playWhenReady: Boolean): Boolean {
        val startInClip = (sourcePositionMs - clip.trimStartMs).coerceAtLeast(0L)
        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs)
                    .setEndPositionMs(clip.trimEndMs)
                    .build(),
            )
            .build()
        val isNew = loadedClipId != clip.id ||
            loadedUri != uri ||
            loadedTrimStartMs != clip.trimStartMs ||
            loadedTrimEndMs != clip.trimEndMs
        if (isNew) {
            videoPlayer.setMediaItem(mediaItem)
            videoPlayer.prepare()
            loadedClipId = clip.id
            loadedUri = uri
            loadedTrimStartMs = clip.trimStartMs
            loadedTrimEndMs = clip.trimEndMs
        }
        videoPlayer.playbackParameters = PlaybackParameters(clip.speed)
        videoPlayer.volume = if (clip.isMuted) 0f else clip.volume.coerceIn(0f, 1f)
        applyEffects(clip)
        videoPlayer.seekTo(startInClip)
        videoPlayer.playWhenReady = playWhenReady
        return isNew
    }

    fun applyEffects(clip: VideoClip) {
        videoPlayer.setVideoEffects(VideoEffectFactory.previewEffects(clip))
    }

    fun play() {
        videoPlayer.play()
    }

    fun pause() {
        videoPlayer.pause()
    }

    fun seekWithinClip(positionMs: Long) {
        videoPlayer.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun currentPositionMs(): Long = videoPlayer.currentPosition.coerceAtLeast(0L)

    fun isPlaying(): Boolean = videoPlayer.isPlaying

    fun stopVideo() {
        videoPlayer.pause()
        videoPlayer.clearMediaItems()
        loadedClipId = null
        loadedUri = null
        loadedTrimStartMs = -1L
        loadedTrimEndMs = -1L
    }

    /**
     * Starts/stops audio track players so music stays aligned with the timeline. Volume follows
     * fade-in and fade-out envelopes. Call every playback tick with [restart] on seeks.
     */
    fun syncAudio(
        tracks: List<PreviewAudioTrack>,
        playheadMs: Long,
        isPlaying: Boolean,
        restart: Boolean,
    ) {
        if (!isPlaying) {
            voices.values.forEach { it.pause() }
            return
        }
        val activeIds = tracks.map { it.clip.id }.toSet()
        voices.forEach { (id, player) ->
            if (id !in activeIds) player.pause()
        }
        tracks.forEach { track ->
            val clip = track.clip
            val player = voices.getOrPut(clip.id) {
                ExoPlayer.Builder(context).build().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(C.USAGE_MEDIA)
                            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                            .build(),
                        false,
                    )
                    repeatMode = Player.REPEAT_MODE_OFF
                }
            }
            val offset = (playheadMs - clip.timelineStartMs).coerceAtLeast(0L)
            val sourceStart = (clip.trimStartMs + offset).coerceAtMost(clip.trimEndMs - 1)
            val needsRestart = restart || player.currentMediaItem == null ||
                player.playbackState == Player.STATE_IDLE ||
                player.currentPosition == 0L
            if (needsRestart) {
                player.setMediaItem(
                    MediaItem.Builder()
                        .setUri(track.uri)
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(sourceStart)
                                .setEndPositionMs(clip.trimEndMs)
                                .build(),
                        )
                        .build(),
                )
                player.prepare()
                player.seekTo(0L)
            }
            player.volume = audioGain(clip, playheadMs)
            if (!player.isPlaying) player.play()
            if (player.currentPosition >= (clip.trimEndMs - sourceStart)) {
                player.pause()
            }
        }
    }

    private fun audioGain(clip: AudioClip, playheadMs: Long): Float {
        if (clip.isMuted) return 0f
        val base = clip.volume.coerceIn(0f, 1f)
        val intoClip = (playheadMs - clip.timelineStartMs).coerceAtLeast(0L)
        val fromEnd = (clip.timelineEndMs - playheadMs).coerceAtLeast(0L)
        var gain = base
        if (clip.fadeInMs > 0 && intoClip < clip.fadeInMs) {
            gain *= intoClip.toFloat() / clip.fadeInMs
        }
        if (clip.fadeOutMs > 0 && fromEnd < clip.fadeOutMs) {
            gain *= fromEnd.toFloat() / clip.fadeOutMs
        }
        return gain.coerceIn(0f, 1f)
    }

    fun pauseAllAudio() {
        voices.values.forEach { it.pause() }
        previewAudioPlayer?.pause()
    }

    fun startAudioPreview(uri: Uri, clip: AudioClip) {
        stopAudioPreview()
        val player = ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false,
            )
            setMediaItem(
                MediaItem.Builder()
                    .setUri(uri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.trimStartMs)
                            .setEndPositionMs(clip.trimEndMs)
                            .build(),
                    )
                    .build(),
            )
            prepare()
            volume = audioGain(clip, clip.timelineStartMs)
            playWhenReady = true
        }
        previewAudioPlayer = player
        previewAudioJob?.cancel()
        previewAudioJob = voiceScope.launch {
            var hasPlayed = false
            while (true) {
                val current = previewAudioPlayer ?: break
                val playhead = clip.trimStartMs + current.currentPosition
                current.volume = audioGain(clip, clip.timelineStartMs + (playhead - clip.trimStartMs))
                if (current.isPlaying) hasPlayed = true
                // Keep following the envelope while the player buffers. Only stop once it has really
                // played and is now paused; stopAudioPreview cancels the job for a deliberate close.
                val state = current.playbackState
                if (state == Player.STATE_ENDED) break
                if (hasPlayed && !current.isPlaying && state == Player.STATE_READY) break
                delay(40)
            }
        }
    }

    fun stopAudioPreview() {
        previewAudioJob?.cancel()
        previewAudioJob = null
        previewAudioPlayer?.release()
        previewAudioPlayer = null
    }

    fun isAudioPreviewPlaying(): Boolean = previewAudioPlayer?.isPlaying == true

    fun release() {
        onClipEnded = null
        onPlayerError = null
        videoPlayer.removeListener(listener)
        videoPlayer.release()
        voices.values.forEach { runCatching { it.release() } }
        voices.clear()
        stopAudioPreview()
        voiceScope.cancel()
    }

}
