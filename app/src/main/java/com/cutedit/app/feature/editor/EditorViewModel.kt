package com.cutedit.app.feature.editor

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cutedit.app.domain.model.AudioClip
import com.cutedit.app.domain.model.FilterPreset
import com.cutedit.app.domain.model.MediaAsset
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.OverlayAlign
import com.cutedit.app.domain.model.OverlayFont
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.ProjectAspect
import com.cutedit.app.domain.model.TextOverlay
import com.cutedit.app.domain.model.TextStylePreset
import com.cutedit.app.domain.model.Transition
import com.cutedit.app.domain.model.TransitionType
import com.cutedit.app.domain.model.VideoClip
import com.cutedit.app.domain.repository.MediaRepository
import com.cutedit.app.domain.repository.ProjectRepository
import com.cutedit.app.domain.repository.SettingsRepository
import com.cutedit.app.domain.repository.ThumbnailGenerator
import com.cutedit.app.domain.music.MusicCatalog
import com.cutedit.app.domain.timeline.ClipPlacement
import com.cutedit.app.domain.timeline.TimelineCalculator
import com.cutedit.app.domain.usecase.EditProjectUseCases
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class EditorTool(val label: String) {
    NONE(""),
    TRIM("Trim"),
    SPEED("Speed"),
    VOLUME("Volume"),
    FILTER("Filter"),
    ADJUST("Adjust"),
    CROP("Crop"),
    CANVAS("Canvas"),
    TRANSITION("Transition"),
    TEXT("Text"),
    AUDIO("Music"),
}

data class PreviewTransition(val type: TransitionType, val progress: Float)

data class EditorUiState(
    val isLoading: Boolean = true,
    val project: Project? = null,
    val selectedClipId: String? = null,
    val selectedTextId: String? = null,
    val selectedAudioId: String? = null,
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val tool: EditorTool = EditorTool.NONE,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isSaving: Boolean = false,
    val isDirty: Boolean = false,
    val savedAt: Long? = null,
    val message: String? = null,
    val isError: Boolean = false,
    val missingAssetCount: Int = 0,
    val unavailableAssetIds: Set<String> = emptySet(),
    val activeOverlays: List<TextOverlay> = emptyList(),
    val transitionPreview: PreviewTransition? = null,
    val keepScreenOn: Boolean = true,
    val showClipBadges: Boolean = true,
    val isImportingAudio: Boolean = false,
    val audioPreviewPlaying: Boolean = false,
    val previewUnavailable: Boolean = false,
) {
    val durationMs: Long get() = project?.let { TimelineCalculator.totalDurationMs(it) } ?: 0L
    val selectedClip: VideoClip? get() = project?.clip(selectedClipId ?: "")
    val selectedText: TextOverlay? get() = project?.textOverlay(selectedTextId ?: "")
    val selectedAudio: AudioClip? get() = project?.audioClip(selectedAudioId ?: "")
    val playheadPlacement get() = project?.let { TimelineCalculator.placementAt(it, playheadMs) }
    val playheadAsset get() = playheadPlacement?.clip?.let { project?.asset(it.assetId) }
    val isPlayheadImage: Boolean get() = playheadPlacement?.clip?.kind == MediaKind.IMAGE
    val playheadClipStart: Long get() = playheadPlacement?.startMs ?: 0L
}

class EditorViewModel(
    private val projectId: String,
    private val application: Application,
    private val projectRepository: ProjectRepository,
    private val mediaRepository: MediaRepository,
    private val settingsRepository: SettingsRepository,
    private val thumbnailGenerator: ThumbnailGenerator,
    private val editUseCases: EditProjectUseCases,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    val previewPlayer = PreviewPlayer(application)

    /** Single source of truth: the project always comes from the UI state. */
    private val project: Project? get() = _uiState.value.project
    private val unavailableAssets = mutableSetOf<String>()
    private val undoStack = ArrayDeque<Project>()
    private val redoStack = ArrayDeque<Project>()
    private var saveJob: Job? = null
    private var tickerJob: Job? = null
    private var previewSyncJob: Job? = null
    private var audioPreviewJob: Job? = null
    private var playbackClipId: String? = null
    private var lastUndoKey: String? = null
    private var lastUndoAt = 0L
    private var mutationVersion = 0L
    private var autoSaveEnabled = true

    init {
        previewPlayer.onClipEnded = { onPreviewClipEnded() }
        previewPlayer.onPlayerError = {
            _uiState.update {
                it.copy(
                    message = "The preview player couldn't start this clip. Try again or reopen the editor.",
                    isError = true,
                    isPlaying = false,
                    previewUnavailable = true,
                )
            }
            tickerJob?.cancel()
            tickerJob = null
            previewPlayer.pauseAllAudio()
        }
        loadProject()
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                autoSaveEnabled = settings.autoSave
                _uiState.update {
                    it.copy(
                        keepScreenOn = settings.keepScreenOn,
                        showClipBadges = settings.showClipBadges,
                    )
                }
            }
        }
    }

    private fun loadProject() {
        viewModelScope.launch {
            val loaded = runCatching { projectRepository.getProject(projectId) }.getOrNull()
            if (loaded == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isError = true,
                        message = "This project could not be opened. It may have been deleted.",
                    )
                }
                return@launch
            }
            unavailableAssets.clear()
            loaded.assets.filterNot { mediaRepository.fileExists(it) }.forEach { unavailableAssets += it.id }
            val firstClip = loaded.clips.firstOrNull()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    project = loaded,
                    selectedClipId = firstClip?.id,
                    selectedTextId = null,
                    selectedAudioId = null,
                    playheadMs = 0L,
                    missingAssetCount = loaded.clips.count { clip -> clip.assetId in unavailableAssets } +
                        loaded.audioClips.count { clip -> clip.assetId in unavailableAssets },
                    unavailableAssetIds = unavailableAssets.toSet(),
                    canUndo = false,
                    canRedo = false,
                )
            }
            refreshDerived(loaded, 0L)
            syncPreviewToPlayhead(forceLoad = true)
            if (loaded.thumbnailPath == null && loaded.clips.isNotEmpty()) {
                viewModelScope.launch { generateThumbnail(loaded) }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Playback
    // ---------------------------------------------------------------------------------------------

    fun togglePlayback() {
        if (_uiState.value.isLoading) return
        if (_uiState.value.isPlaying) pausePlayback() else startPlayback()
    }

    /** Rebuilds the paused preview media item after a codec/driver failure. */
    fun retryPreview() {
        val p = project ?: return
        _uiState.update { it.copy(previewUnavailable = false, isPlaying = false) }
        tickerJob?.cancel()
        tickerJob = null
        playbackClipId = null
        previewPlayer.stopVideo()
        previewPlayer.pauseAllAudio()
        val placement = TimelineCalculator.placementAt(p, _uiState.value.playheadMs) ?: return
        if (placement.clip.kind != MediaKind.IMAGE) {
            loadPlaybackClip(p, _uiState.value.playheadMs, play = false)
        }
    }

    private fun startPlayback() {
        val p = project ?: return
        val duration = TimelineCalculator.totalDurationMs(p)
        if (duration <= 0L) {
            showMessage("Add a clip before playing.", isError = true)
            return
        }
        var position = _uiState.value.playheadMs
        if (TimelineCalculator.shouldRestartFromStart(position, duration)) {
            position = 0L
            _uiState.update { it.copy(playheadMs = 0L) }
            refreshDerived(p, 0L)
            // The player may still be STATE_ENDED on the last clip. Clearing it forces the branch
            // below to load and seek a fresh media item instead of calling play() on a dead player.
            previewPlayer.stopVideo()
            playbackClipId = null
        }
        stopAudioPreview()
        val placement = TimelineCalculator.placementAt(p, position) ?: return
        _uiState.update { it.copy(isPlaying = true) }
        if (placement.clip.kind == MediaKind.IMAGE) {
            previewPlayer.stopVideo()
            playbackClipId = null
        } else if (playbackClipId == placement.clip.id &&
            previewPlayer.videoPlayer.currentMediaItem != null
        ) {
            previewPlayer.play()
        } else {
            loadPlaybackClip(p, position, play = true)
        }
        previewPlayer.syncAudio(
            tracks = activeAudioTracks(p, position),
            playheadMs = position,
            isPlaying = true,
            restart = true,
        )
        startTicker()
    }

    /** Timeline length/clip identity is about to change; a live ticker would use stale placements. */
    private fun pauseForStructuralEdit() {
        if (_uiState.value.isPlaying) pausePlayback()
    }

    private fun pausePlayback() {
        _uiState.update { it.copy(isPlaying = false) }
        tickerJob?.cancel()
        tickerJob = null
        previewPlayer.pause()
        previewPlayer.pauseAllAudio()
        syncPreviewToPlayhead(forceLoad = false)
        refreshDerived(project, _uiState.value.playheadMs)
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch {
            var lastTick = SystemClock.elapsedRealtime()
            while (isActive && _uiState.value.isPlaying) {
                delay(33)
                val now = SystemClock.elapsedRealtime()
                val delta = now - lastTick
                lastTick = now
                val p = project ?: break
                val state = _uiState.value
                if (!state.isPlaying) break
                val placement = TimelineCalculator.placementAt(p, state.playheadMs)
                if (placement == null) {
                    finishPlayback()
                    break
                }
                if (placement.clip.kind == MediaKind.IMAGE) {
                    val nextPosition = state.playheadMs + delta
                    if (nextPosition >= placement.endMs - 1L) {
                        val next = TimelineCalculator.layOut(p).getOrNull(placement.index + 1)
                        if (next == null) {
                            finishPlayback()
                            break
                        }
                        switchToClip(p, next.startMs, play = true)
                    } else {
                        updatePlayhead(nextPosition)
                    }
                } else {
                    if (playbackClipId != placement.clip.id) {
                        switchToClip(p, state.playheadMs, play = true)
                    } else {
                        val player = previewPlayer.videoPlayer
                        if (player.playbackState == androidx.media3.common.Player.STATE_READY) {
                            val candidate = placement.startMs +
                                (player.currentPosition / placement.clip.speed).toLong()
                            if (candidate > state.playheadMs || candidate < state.playheadMs - 120L) {
                                updatePlayhead(candidate.coerceIn(placement.startMs, placement.endMs - 1L))
                            }
                        }
                    }
                }
                val current = _uiState.value
                previewPlayer.syncAudio(
                    tracks = activeAudioTracks(p, current.playheadMs),
                    playheadMs = current.playheadMs,
                    isPlaying = true,
                    restart = false,
                )
            }
        }
    }

    private fun switchToClip(p: Project, position: Long, play: Boolean) {
        updatePlayhead(position)
        val placement = TimelineCalculator.placementAt(p, position) ?: return
        if (placement.clip.kind == MediaKind.IMAGE) {
            previewPlayer.stopVideo()
            playbackClipId = null
        } else {
            loadPlaybackClip(p, position, play)
        }
        if (play) {
            previewPlayer.syncAudio(
                tracks = activeAudioTracks(p, position),
                playheadMs = position,
                isPlaying = true,
                restart = true,
            )
        }
    }

    private fun loadPlaybackClip(p: Project, position: Long, play: Boolean) {
        val placement = TimelineCalculator.placementAt(p, position) ?: return
        if (placement.clip.kind == MediaKind.IMAGE) return
        _uiState.update { it.copy(previewUnavailable = false) }
        val asset = p.asset(placement.clip.assetId)
        if (asset == null || asset.id in unavailableAssets) {
            showMessage("This clip's media is missing and can't be previewed.", isError = true)
            playbackClipId = null
            return
        }
        val sourcePosition = TimelineCalculator.sourcePositionAt(placement, position)
        previewPlayer.loadVideo(
            clip = placement.clip,
            uri = mediaRepository.assetUri(asset),
            sourcePositionMs = sourcePosition,
            playWhenReady = play,
        )
        // loadVideo resets the player volume to the clip level; apply the fade envelope at once.
        previewPlayer.videoPlayer.volume = videoGain(placement.clip, position, placement)
        playbackClipId = placement.clip.id
    }

    private fun onPreviewClipEnded() {
        val state = _uiState.value
        if (!state.isPlaying) return
        val p = project ?: return
        val placement = TimelineCalculator.placementAt(p, state.playheadMs) ?: return
        if (placement.clip.kind == MediaKind.IMAGE) return
        val next = TimelineCalculator.layOut(p).getOrNull(placement.index + 1)
        if (next == null) {
            finishPlayback()
        } else {
            switchToClip(p, next.startMs, play = true)
        }
    }

    private fun finishPlayback() {
        tickerJob?.cancel()
        tickerJob = null
        _uiState.update { it.copy(isPlaying = false) }
        previewPlayer.pause()
        previewPlayer.pauseAllAudio()
        val duration = project?.let { TimelineCalculator.totalDurationMs(it) } ?: 0L
        // Keep the last frame visible instead of seeking exactly to duration, where placementAt()
        // returns null and the preview would claim the media is unavailable.
        updatePlayhead(TimelineCalculator.endOfPlaybackPositionMs(duration))
    }

    fun seekTo(positionMs: Long) {
        if (_uiState.value.isPlaying) {
            _uiState.update { it.copy(isPlaying = false) }
            tickerJob?.cancel()
            tickerJob = null
            previewPlayer.pause()
            previewPlayer.pauseAllAudio()
        }
        val duration = project?.let { TimelineCalculator.totalDurationMs(it) } ?: 0L
        val clamped = positionMs.coerceIn(0L, duration)
        val nextPlacement = project?.let { TimelineCalculator.placementAt(it, clamped) }
        if (nextPlacement?.clip?.kind == MediaKind.IMAGE || nextPlacement?.clip?.id != playbackClipId) {
            _uiState.update { it.copy(previewUnavailable = false) }
        }
        updatePlayhead(clamped)
        schedulePreviewSync(forceLoad = false)
    }

    private fun updatePlayhead(positionMs: Long) {
        val p = project ?: return
        val duration = TimelineCalculator.totalDurationMs(p)
        val clamped = positionMs.coerceIn(0L, duration)
        val placement = TimelineCalculator.placementAt(p, clamped)
        _uiState.update {
            it.copy(
                playheadMs = clamped,
                activeOverlays = p.textOverlays.filter { overlay ->
                    overlay.isValid && clamped >= overlay.startMs && clamped < overlay.endMs
                },
                transitionPreview = previewTransition(p, clamped),
            )
        }
        placement?.let {
            previewPlayer.videoPlayer.playbackParameters =
                androidx.media3.common.PlaybackParameters(it.clip.speed)
            previewPlayer.videoPlayer.volume = videoGain(it.clip, clamped, it)
        }
    }

    /** Volume envelope for a clip's own audio, including its fades. */
    private fun videoGain(clip: VideoClip, positionMs: Long, placement: ClipPlacement): Float {
        if (clip.isMuted) return 0f
        var gain = clip.volume.coerceIn(0f, 1f)
        val intoClip = (positionMs - placement.startMs).coerceAtLeast(0L)
        val fromEnd = (placement.endMs - positionMs).coerceAtLeast(0L)
        if (clip.audioFadeInMs > 0L && intoClip < clip.audioFadeInMs) {
            gain *= intoClip.toFloat() / clip.audioFadeInMs
        }
        if (clip.audioFadeOutMs > 0L && fromEnd < clip.audioFadeOutMs) {
            gain *= fromEnd.toFloat() / clip.audioFadeOutMs
        }
        return gain.coerceIn(0f, 1f)
    }

    /** Re-applies the fade envelope while paused, so the next play starts at the right level. */
    private fun refreshPreviewVolume() {
        val p = project ?: return
        val placement = TimelineCalculator.placementAt(p, _uiState.value.playheadMs) ?: return
        previewPlayer.videoPlayer.volume = videoGain(
            placement.clip,
            _uiState.value.playheadMs,
            placement,
        )
    }

    private fun previewTransition(p: Project, positionMs: Long): PreviewTransition? {
        val placement = TimelineCalculator.placementAt(p, positionMs) ?: return null
        val duration = TimelineCalculator.effectiveTransitionMs(p, placement)
        val elapsed = positionMs - placement.startMs
        if (duration > 0L && elapsed < duration) {
            return PreviewTransition(
                type = placement.clip.transition.type,
                progress = (elapsed.toFloat() / duration).coerceIn(0f, 1f),
            )
        }

        // Export also fades the outgoing tail when the next clip has a Fade/Dissolve transition.
        // Mirror that here so a fade is a dip through black in both preview and the MP4.
        val next = TimelineCalculator.layOut(p).getOrNull(placement.index + 1) ?: return null
        val nextType = next.clip.transition.type
        if (nextType != TransitionType.FADE && nextType != TransitionType.DISSOLVE) return null
        val outgoing = TimelineCalculator.effectiveTransitionMs(p, next)
        if (outgoing <= 0L) return null
        val remaining = placement.endMs - positionMs
        if (remaining <= 0L || remaining >= outgoing) return null
        return PreviewTransition(
            type = nextType,
            progress = (remaining.toFloat() / outgoing).coerceIn(0f, 1f),
        )
    }

    private fun schedulePreviewSync(forceLoad: Boolean) {
        previewSyncJob?.cancel()
        previewSyncJob = viewModelScope.launch {
            delay(40)
            syncPreviewToPlayhead(forceLoad)
        }
    }

    private fun syncPreviewToPlayhead(forceLoad: Boolean) {
        val p = project ?: return
        val state = _uiState.value
        val placement = TimelineCalculator.placementAt(p, state.playheadMs) ?: run {
            previewPlayer.stopVideo()
            playbackClipId = null
            return
        }
        val clip = placement.clip
        val asset = p.asset(clip.assetId)
        if (asset == null || asset.id in unavailableAssets) {
            previewPlayer.stopVideo()
            playbackClipId = null
            return
        }
        if (clip.kind == MediaKind.IMAGE) {
            previewPlayer.stopVideo()
            playbackClipId = null
            return
        }
        val sourcePosition = TimelineCalculator.sourcePositionAt(placement, state.playheadMs)
        if (!forceLoad && playbackClipId == clip.id && previewPlayer.videoPlayer.currentMediaItem != null) {
            previewPlayer.seekWithinClip(sourcePosition - clip.trimStartMs)
            previewPlayer.applyEffects(clip)
            previewPlayer.pause()
        } else {
            previewPlayer.loadVideo(
                clip = clip,
                uri = mediaRepository.assetUri(asset),
                sourcePositionMs = sourcePosition,
                playWhenReady = false,
            )
            playbackClipId = clip.id
        }
    }

    private fun activeAudioTracks(p: Project, positionMs: Long): List<PreviewAudioTrack> =
        p.audioClips
            .filter {
                positionMs >= it.timelineStartMs && positionMs < it.timelineEndMs &&
                    !it.isMuted && it.volume > 0f
            }
            .mapNotNull { clip ->
                val asset = p.asset(clip.assetId) ?: return@mapNotNull null
                if (asset.id in unavailableAssets) null
                else PreviewAudioTrack(clip, mediaRepository.assetUri(asset))
            }

    // ---------------------------------------------------------------------------------------------
    // Selection and tools
    // ---------------------------------------------------------------------------------------------

    fun selectClip(clipId: String) {
        val p = project ?: return
        val placement = TimelineCalculator.placementForClip(p, clipId) ?: return
        var position = _uiState.value.playheadMs
        if (position < placement.startMs || position >= placement.endMs) {
            position = placement.startMs
        }
        _uiState.update {
            it.copy(
                selectedClipId = clipId,
                selectedTextId = null,
                selectedAudioId = null,
                playheadMs = position,
            )
        }
        refreshDerived(p, position)
        if (!_uiState.value.isPlaying) {
            schedulePreviewSync(forceLoad = true)
        }
        if (_uiState.value.tool == EditorTool.NONE) {
            openTool(EditorTool.TRIM)
        }
    }

    fun selectText(overlayId: String) {
        val p = project ?: return
        val overlay = p.textOverlay(overlayId) ?: return
        if (_uiState.value.isPlaying) pausePlayback()
        var position = _uiState.value.playheadMs
        if (position < overlay.startMs || position >= overlay.endMs) position = overlay.startMs
        _uiState.update {
            it.copy(
                selectedTextId = overlayId,
                selectedClipId = null,
                selectedAudioId = null,
                tool = EditorTool.TEXT,
                playheadMs = position,
            )
        }
        refreshDerived(p, position)
        schedulePreviewSync(forceLoad = true)
    }

    fun selectAudio(audioId: String) {
        val p = project ?: return
        val audio = p.audioClip(audioId) ?: return
        if (_uiState.value.isPlaying) pausePlayback()
        _uiState.update {
            it.copy(
                selectedAudioId = audioId,
                selectedClipId = null,
                selectedTextId = null,
                tool = EditorTool.AUDIO,
                playheadMs = audio.timelineStartMs.coerceAtMost(TimelineCalculator.totalDurationMs(p)),
            )
        }
        refreshDerived(p, _uiState.value.playheadMs)
        schedulePreviewSync(forceLoad = true)
    }

    fun clearSelection() {
        _uiState.update {
            it.copy(
                selectedClipId = null,
                selectedTextId = null,
                selectedAudioId = null,
                tool = EditorTool.NONE,
            )
        }
        stopAudioPreview()
    }

    fun openTool(tool: EditorTool) {
        if (tool == EditorTool.NONE) {
            closeTool()
            return
        }
        if (_uiState.value.isPlaying && tool != EditorTool.NONE) pausePlayback()
        val state = _uiState.value
        val needsClip = tool in setOf(
            EditorTool.TRIM,
            EditorTool.SPEED,
            EditorTool.VOLUME,
            EditorTool.FILTER,
            EditorTool.ADJUST,
            EditorTool.CROP,
            EditorTool.TRANSITION,
        )
        var selectedClipId = state.selectedClipId
        if (needsClip && selectedClipId == null) {
            selectedClipId = state.playheadPlacement?.clip?.id ?: project?.clips?.firstOrNull()?.id
        }
        if (tool == EditorTool.TEXT && state.selectedTextId == null) {
            val atPlayhead = state.activeOverlays.firstOrNull()
            _uiState.update {
                it.copy(
                    tool = tool,
                    selectedClipId = if (needsClip) selectedClipId else it.selectedClipId,
                    selectedTextId = atPlayhead?.id ?: it.selectedTextId,
                    selectedAudioId = null,
                )
            }
            return
        }
        if (tool == EditorTool.AUDIO && state.selectedAudioId == null) {
            _uiState.update {
                it.copy(
                    tool = tool,
                    selectedClipId = null,
                    selectedTextId = null,
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                tool = tool,
                selectedClipId = if (needsClip) selectedClipId else it.selectedClipId,
            )
        }
    }

    fun closeTool() {
        stopAudioPreview()
        _uiState.update { it.copy(tool = EditorTool.NONE) }
    }

    // ---------------------------------------------------------------------------------------------
    // Editing operations
    // ---------------------------------------------------------------------------------------------

    fun splitAtPlayhead() {
        pauseForStructuralEdit()
        val p = project ?: return
        val placement = TimelineCalculator.placementAt(p, _uiState.value.playheadMs) ?: return
        val updated = editUseCases.splitClip(p, placement.clip.id, _uiState.value.playheadMs)
        if (updated == p) {
            showMessage("Move the playhead inside the clip to split it.", isError = true)
            return
        }
        mutate(updated, message = "Clip split")
    }

    fun deleteClip(clipId: String) {
        pauseForStructuralEdit()
        val p = project ?: return
        val updated = editUseCases.deleteClip(p, clipId)
        if (updated == p) return
        mutate(updated, message = "Clip deleted")
        _uiState.update { state ->
            state.copy(
                selectedClipId = updated.clips.firstOrNull()?.id,
                playheadMs = state.playheadMs.coerceAtMost(
                    TimelineCalculator.totalDurationMs(updated),
                ),
                tool = EditorTool.NONE,
            )
        }
        refreshDerived(updated, _uiState.value.playheadMs)
        schedulePreviewSync(forceLoad = true)
    }

    fun duplicateClip(clipId: String) {
        pauseForStructuralEdit()
        val p = project ?: return
        val index = p.clips.indexOfFirst { it.id == clipId }
        val updated = editUseCases.duplicateClip(p, clipId)
        if (updated == p) return
        mutate(updated, message = "Clip duplicated")
        _uiState.update {
            it.copy(selectedClipId = updated.clips.getOrNull(index + 1)?.id, tool = EditorTool.TRIM)
        }
    }

    fun moveClip(clipId: String, direction: Int) {
        pauseForStructuralEdit()
        val p = project ?: return
        val from = p.clips.indexOfFirst { it.id == clipId }
        if (from < 0) return
        val to = (from + direction).coerceIn(0, p.clips.lastIndex)
        val updated = editUseCases.moveClip(p, from, to)
        if (updated == p) return
        mutate(updated, message = "Clip moved")
        val placement = TimelineCalculator.placementForClip(updated, clipId)
        if (placement != null) {
            updatePlayhead(placement.startMs)
            schedulePreviewSync(forceLoad = true)
        }
    }

    fun trimClip(startMs: Long, endMs: Long, clipId: String? = null) {
        pauseForStructuralEdit()
        val p = project ?: return
        val resolvedId = clipId ?: _uiState.value.selectedClipId ?: return
        val updated = editUseCases.trimClip(p, resolvedId, startMs, endMs)
        if (updated == p) return
        mutate(updated, coalesceKey = "trim-$resolvedId")
        // The clipping window changed; force a new MediaItem so the next frame uses the new in/out.
        playbackClipId = null
        schedulePreviewSync(forceLoad = true)
        val placement = TimelineCalculator.placementForClip(updated, resolvedId)
        if (placement != null && _uiState.value.playheadMs > placement.endMs) {
            _uiState.update { it.copy(playheadMs = placement.startMs) }
            refreshDerived(updated, placement.startMs)
        }
    }

    /** Images have no source footage, so their on-timeline duration is edited directly. */
    fun setImageDuration(durationMs: Long) {
        pauseForStructuralEdit()
        val p = project ?: return
        val clipId = _uiState.value.selectedClipId ?: return
        val clip = p.clip(clipId) ?: return
        if (clip.kind != MediaKind.IMAGE) return
        val updated = editUseCases.updateClip(p, clipId) {
            it.copy(trimStartMs = 0L, trimEndMs = durationMs.coerceIn(500L, 30_000L))
        }
        if (updated == p) return
        mutate(updated, coalesceKey = "image-duration-$clipId")
        val placement = TimelineCalculator.placementForClip(updated, clipId)
        if (placement != null && _uiState.value.playheadMs > placement.endMs) {
            _uiState.update { it.copy(playheadMs = placement.startMs) }
            refreshDerived(updated, placement.startMs)
        }
    }

    fun setSpeed(speed: Float) {
        pauseForStructuralEdit()
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        val updated = editUseCases.updateClip(p, clipId) {
            it.copy(speed = speed.coerceIn(0.25f, 4f))
        }
        if (updated == p) return
        mutate(updated, coalesceKey = "speed-$clipId")
        val placement = TimelineCalculator.placementForClip(updated, clipId)
        if (placement != null) {
            _uiState.update { it.copy(playheadMs = placement.startMs) }
            refreshDerived(updated, placement.startMs)
            schedulePreviewSync(forceLoad = true)
        }
    }

    fun setVolume(volume: Float) {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        mutate(
            editUseCases.updateClip(p, clipId) { it.copy(volume = volume.coerceIn(0f, 1f)) },
            coalesceKey = "volume-$clipId",
        )
        previewPlayer.videoPlayer.volume = if (_uiState.value.selectedClip?.isMuted == true) 0f else volume
    }

    fun toggleMute() {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        val updated = editUseCases.updateClip(p, clipId) { it.copy(isMuted = !it.isMuted) }
        mutate(updated)
        previewPlayer.videoPlayer.volume = updated.clip(clipId)?.let {
            if (it.isMuted) 0f else it.volume
        } ?: 1f
    }

    fun setFilter(filter: FilterPreset) {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        mutate(editUseCases.updateClip(p, clipId) { it.copy(filter = filter) })
        refreshPlayerEffects()
    }

    fun setBrightness(value: Float) = updateLook { it.copy(brightness = value.coerceIn(-1f, 1f)) }

    fun setContrast(value: Float) = updateLook { it.copy(contrast = value.coerceIn(-1f, 1f)) }

    fun setSaturation(value: Float) = updateLook { it.copy(saturation = value.coerceIn(-1f, 1f)) }

    private fun updateLook(transform: (VideoClip) -> VideoClip) {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        mutate(
            editUseCases.updateClip(p, clipId, transform),
            coalesceKey = "look-$clipId",
        )
        refreshPlayerEffects()
    }

    fun rotateClockwise() {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        mutate(
            editUseCases.updateClip(p, clipId) {
                it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360)
            },
            message = "Clip rotated",
        )
        refreshPlayerEffects()
    }

    fun setCrop(left: Float, top: Float, right: Float, bottom: Float) {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        val safeLeft = left.coerceIn(0f, 0.4f)
        val safeRight = right.coerceIn(0f, 0.4f - safeLeft)
        val safeTop = top.coerceIn(0f, 0.4f)
        val safeBottom = bottom.coerceIn(0f, 0.4f - safeTop)
        mutate(
            editUseCases.updateClip(p, clipId) {
                it.copy(
                    cropLeft = safeLeft,
                    cropRight = safeRight,
                    cropTop = safeTop,
                    cropBottom = safeBottom,
                )
            },
            coalesceKey = "crop-$clipId",
        )
        refreshPlayerEffects()
    }

    fun resetAdjustments() = updateLook {
        it.copy(brightness = 0f, contrast = 0f, saturation = 0f)
    }

    fun resetCrop() {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        mutate(
            editUseCases.updateClip(p, clipId) {
                it.copy(
                    rotationDegrees = 0,
                    cropLeft = 0f,
                    cropRight = 0f,
                    cropTop = 0f,
                    cropBottom = 0f,
                )
            },
            message = "Crop reset",
        )
        refreshPlayerEffects()
    }

    fun resetLook() {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        mutate(
            editUseCases.updateClip(p, clipId) {
                it.copy(
                    filter = FilterPreset.ORIGINAL,
                    brightness = 0f,
                    contrast = 0f,
                    saturation = 0f,
                    rotationDegrees = 0,
                    cropLeft = 0f,
                    cropRight = 0f,
                    cropTop = 0f,
                    cropBottom = 0f,
                )
            },
            message = "Look reset",
        )
        refreshPlayerEffects()
    }

    fun setTransition(type: TransitionType) {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        val current = p.clip(clipId)?.transition ?: Transition()
        val updated = editUseCases.setTransition(
            p,
            clipId,
            current.copy(type = type),
        )
        if (updated == p && type != TransitionType.NONE) {
            showMessage("The first clip can't have an incoming transition.", isError = true)
            return
        }
        mutate(updated, message = if (type == TransitionType.NONE) "Transition removed" else "${type.label} transition")
        refreshDerived(updated, _uiState.value.playheadMs)
    }

    fun setTransitionDuration(durationMs: Long) {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        val current = p.clip(clipId)?.transition ?: return
        mutate(
            editUseCases.setTransition(
                p,
                clipId,
                current.copy(durationMs = durationMs.coerceIn(100L, 2000L)),
            ),
            coalesceKey = "transition-duration-$clipId",
        )
        refreshDerived(project ?: p, _uiState.value.playheadMs)
    }

    fun setFilterIntensity(intensity: Float) {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        mutate(
            editUseCases.updateClip(p, clipId) {
                it.copy(filterIntensity = intensity.coerceIn(0f, 1f))
            },
            coalesceKey = "filter-intensity-$clipId",
        )
        refreshPlayerEffects()
    }

    // ---------------------------------------------------------------------------------------------
    // Canvas
    // ---------------------------------------------------------------------------------------------

    /** Changes the frame shape for the whole project. Export uses the same aspect. */
    fun setAspect(aspect: ProjectAspect) {
        val p = project ?: return
        if (p.aspect == aspect) return
        if (_uiState.value.isPlaying) pausePlayback()
        mutate(p.copy(aspect = aspect), message = "Canvas ${aspect.label}")
        // A resized preview surface keeps its old buffer until a new frame is produced, so the
        // paused picture would sit in a stale rectangle. Load the clip again at once.
        playbackClipId = null
        previewPlayer.stopVideo()
        schedulePreviewSync(forceLoad = true)
    }

    /** Crops (fill) or reveals (fit) one clip inside the project frame. */
    fun setFillFrame(enabled: Boolean, clipId: String? = null) {
        val p = project ?: return
        val resolvedId = clipId ?: _uiState.value.selectedClipId
            ?: _uiState.value.playheadPlacement?.clip?.id
            ?: return
        mutate(
            editUseCases.updateClip(p, resolvedId) { it.copy(fillFrame = enabled) },
            message = if (enabled) "Clip fills the frame" else "Whole frame visible",
        )
    }

    fun setClipFadeIn(ms: Long) {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        mutate(
            editUseCases.updateClip(p, clipId) {
                it.copy(audioFadeInMs = ms.coerceIn(0L, it.durationMs))
            },
            coalesceKey = "clip-fade-in-$clipId",
        )
        refreshPreviewVolume()
    }

    fun setClipFadeOut(ms: Long) {
        val clipId = _uiState.value.selectedClipId ?: return
        val p = project ?: return
        mutate(
            editUseCases.updateClip(p, clipId) {
                it.copy(audioFadeOutMs = ms.coerceIn(0L, it.durationMs))
            },
            coalesceKey = "clip-fade-out-$clipId",
        )
        refreshPreviewVolume()
    }

    // ---------------------------------------------------------------------------------------------
    // Text overlays
    // ---------------------------------------------------------------------------------------------

    fun addText() {
        val p = project ?: return
        if (TimelineCalculator.totalDurationMs(p) <= 0) {
            showMessage("Add a clip before adding text.", isError = true)
            return
        }
        if (_uiState.value.isPlaying) pausePlayback()
        val updated = editUseCases.addTextOverlay(p, _uiState.value.playheadMs)
        if (updated == p) return
        val overlay = updated.textOverlays.lastOrNull() ?: return
        mutate(updated, message = "Text added")
        _uiState.update {
            it.copy(
                selectedTextId = overlay.id,
                selectedClipId = null,
                selectedAudioId = null,
                tool = EditorTool.TEXT,
                playheadMs = overlay.startMs,
            )
        }
        refreshDerived(updated, overlay.startMs)
        schedulePreviewSync(forceLoad = true)
    }

    fun updateText(text: String) = updateTextOverlay(coalesce = "text-content") {
        it.copy(text = text.take(240))
    }

    fun setTextFont(font: OverlayFont) = updateTextOverlay { it.copy(font = font) }

    fun setTextSize(fraction: Float) = updateTextOverlay(coalesce = "text-size") {
        it.copy(fontSizeFraction = fraction.coerceIn(0.03f, 0.2f))
    }

    fun setTextColor(colorArgb: Int) = updateTextOverlay { it.copy(colorArgb = colorArgb) }

    fun setTextBackground(enabled: Boolean) = updateTextOverlay { it.copy(backgroundEnabled = enabled) }

    fun setTextBackgroundColor(colorArgb: Int) =
        updateTextOverlay { it.copy(backgroundColorArgb = colorArgb) }

    fun setTextAlignment(align: OverlayAlign) = updateTextOverlay { it.copy(align = align) }

    fun setTextOutline(enabled: Boolean) = updateTextOverlay { it.copy(outlineEnabled = enabled) }

    fun setTextOutlineColor(colorArgb: Int) = updateTextOverlay { it.copy(outlineColorArgb = colorArgb) }

    /** Applies a whole look in one undo step. */
    fun applyTextStyle(preset: TextStylePreset) = updateTextOverlay(coalesce = "text-style") {
        it.copy(
            font = preset.font,
            fontSizeFraction = preset.sizeFraction,
            colorArgb = preset.colorArgb,
            backgroundEnabled = preset.backgroundEnabled,
            outlineEnabled = preset.outlineEnabled,
        )
    }

    fun duplicateText() {
        val p = project ?: return
        val overlayId = _uiState.value.selectedTextId ?: return
        val updated = editUseCases.duplicateTextOverlay(p, overlayId)
        if (updated == p) return
        val copy = updated.textOverlays.lastOrNull()
        mutate(updated, message = "Text duplicated")
        if (copy != null) {
            _uiState.update { it.copy(selectedTextId = copy.id, tool = EditorTool.TEXT) }
            refreshDerived(updated, _uiState.value.playheadMs)
        }
    }

    /** Adds an emoji as a large centred layer; it renders and exports like any text layer. */
    fun addSticker(emoji: String) {
        val p = project ?: return
        if (TimelineCalculator.totalDurationMs(p) <= 0L) {
            showMessage("Add a clip before adding a sticker.", isError = true)
            return
        }
        if (_uiState.value.isPlaying) pausePlayback()
        val withSticker = editUseCases.addTextOverlay(p, _uiState.value.playheadMs, text = emoji)
        if (withSticker == p) return
        val sticker = withSticker.textOverlays.lastOrNull() ?: return
        val styled = editUseCases.updateTextOverlay(withSticker, sticker.id) {
            it.copy(
                font = OverlayFont.DISPLAY,
                fontSizeFraction = 0.16f,
                backgroundEnabled = false,
                outlineEnabled = false,
                xFraction = 0.5f,
                yFraction = 0.5f,
            )
        }
        mutate(styled, message = "Sticker added")
        _uiState.update {
            it.copy(
                selectedTextId = sticker.id,
                selectedClipId = null,
                selectedAudioId = null,
                tool = EditorTool.TEXT,
                playheadMs = sticker.startMs,
            )
        }
        refreshDerived(styled, sticker.startMs)
        schedulePreviewSync(forceLoad = true)
    }

    fun moveText(xFraction: Float, yFraction: Float) = updateTextOverlay(coalesce = "text-position") {
        it.copy(
            xFraction = xFraction.coerceIn(0.05f, 0.95f),
            yFraction = yFraction.coerceIn(0.05f, 0.95f),
        )
    }

    fun setTextTiming(startMs: Long, endMs: Long, overlayId: String? = null) =
        updateTextOverlay(coalesce = "text-timing", overlayId = overlayId) {
            it.copy(startMs = startMs, endMs = endMs)
        }

    private fun updateTextOverlay(
        coalesce: String? = null,
        overlayId: String? = null,
        transform: (TextOverlay) -> TextOverlay,
    ) {
        val p = project ?: return
        val id = overlayId ?: _uiState.value.selectedTextId ?: return
        val updated = editUseCases.updateTextOverlay(p, id, transform)
        if (updated == p) return
        mutate(updated, coalesceKey = coalesce?.let { "$it-$id" })
    }

    fun deleteText(overlayId: String? = _uiState.value.selectedTextId) {
        val p = project ?: return
        val id = overlayId ?: return
        val updated = editUseCases.deleteTextOverlay(p, id)
        if (updated == p) return
        mutate(updated, message = "Text removed")
        _uiState.update {
            it.copy(
                selectedTextId = updated.textOverlays.firstOrNull()?.id,
                tool = if (updated.textOverlays.isEmpty()) EditorTool.NONE else EditorTool.TEXT,
            )
        }
        refreshDerived(updated, _uiState.value.playheadMs)
    }

    // ---------------------------------------------------------------------------------------------
    // Audio
    // ---------------------------------------------------------------------------------------------

    fun importAudio(uri: Uri) {
        addAudioAsset(failureMessage = "That audio file couldn't be imported.") {
            mediaRepository.importAudio(uri, projectId)
        }
    }

    /**
     * Adds an instrumental from CutEdit's own sound library. The packaged asset is copied into the
     * project first, exactly like a phone import, so the track survives for the whole project.
     */
    fun addLibraryTrack(trackId: String) {
        val track = MusicCatalog.track(trackId) ?: return
        addAudioAsset(failureMessage = "That track couldn't be added. Try another one.") {
            mediaRepository.importPackagedAudio(track.assetPath, track.title, projectId)
        }
    }

    private fun addAudioAsset(
        failureMessage: String,
        import: suspend () -> Result<MediaAsset>,
    ) {
        if (_uiState.value.isImportingAudio) return
        // Never copy a file before there is a project to attach it to: the copy would be orphaned.
        if (project == null) {
            _uiState.update {
                it.copy(
                    isError = true,
                    message = "The project is still opening. Try again in a moment.",
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingAudio = true) }
            val result = try {
                import()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Result.failure(error)
            }
            val asset = result.getOrNull()
            if (asset == null) {
                val failure = result?.exceptionOrNull()
                _uiState.update {
                    it.copy(
                        isImportingAudio = false,
                        isError = true,
                        message = failure?.message ?: failureMessage,
                    )
                }
                return@launch
            }
            val p = project
            if (p == null) {
                _uiState.update { it.copy(isImportingAudio = false) }
                asset.localPath?.let { path -> runCatching { java.io.File(path).delete() } }
                return@launch
            }
            val withAsset = p.copy(assets = p.assets + asset)
            val projectDuration = TimelineCalculator.totalDurationMs(p)
            val start = _uiState.value.playheadMs
                .coerceIn(0L, (projectDuration - 500L).coerceAtLeast(0L))
            val updated = editUseCases.addAudioClip(
                withAsset,
                asset,
                startMs = start,
                durationMs = asset.durationMs,
            )
            val newClip = updated.audioClips.lastOrNull()
            _uiState.update { it.copy(isImportingAudio = false) }
            mutate(updated, message = "Music added")
            if (newClip != null) {
                _uiState.update {
                    it.copy(
                        selectedAudioId = newClip.id,
                        selectedClipId = null,
                        selectedTextId = null,
                        tool = EditorTool.AUDIO,
                        playheadMs = newClip.timelineStartMs,
                    )
                }
                refreshDerived(updated, newClip.timelineStartMs)
                schedulePreviewSync(forceLoad = true)
            }
        }
    }

    fun updateAudioVolume(volume: Float) {
        val p = project ?: return
        val id = _uiState.value.selectedAudioId ?: return
        mutate(
            editUseCases.updateAudioClip(p, id) { it.copy(volume = volume.coerceIn(0f, 1f)) },
            coalesceKey = "audio-volume-$id",
        )
    }

    fun setAudioFadeIn(ms: Long) {
        val p = project ?: return
        val id = _uiState.value.selectedAudioId ?: return
        mutate(
            editUseCases.updateAudioClip(p, id) { it.copy(fadeInMs = ms.coerceAtLeast(0L)) },
            coalesceKey = "audio-fade-in-$id",
        )
    }

    fun setAudioFadeOut(ms: Long) {
        val p = project ?: return
        val id = _uiState.value.selectedAudioId ?: return
        mutate(
            editUseCases.updateAudioClip(p, id) { it.copy(fadeOutMs = ms.coerceAtLeast(0L)) },
            coalesceKey = "audio-fade-out-$id",
        )
    }

    fun toggleAudioMute() {
        val p = project ?: return
        val id = _uiState.value.selectedAudioId ?: return
        mutate(editUseCases.updateAudioClip(p, id) { it.copy(isMuted = !it.isMuted) })
    }

    fun trimAudio(startMs: Long, endMs: Long, audioId: String? = null) {
        pauseForStructuralEdit()
        val p = project ?: return
        val id = audioId ?: _uiState.value.selectedAudioId ?: return
        mutate(
            editUseCases.updateAudioClip(p, id) {
                it.copy(trimStartMs = startMs, trimEndMs = endMs)
            },
            coalesceKey = "audio-trim-$id",
            message = "Audio trimmed",
        )
    }

    fun moveAudioTo(startMs: Long, audioId: String? = null) {
        pauseForStructuralEdit()
        val p = project ?: return
        val id = audioId ?: _uiState.value.selectedAudioId ?: return
        val maxStart = (TimelineCalculator.totalDurationMs(p) - 100L).coerceAtLeast(0L)
        val updated = editUseCases.updateAudioClip(p, id) {
            it.copy(timelineStartMs = startMs.coerceIn(0L, maxStart))
        }
        mutate(updated, coalesceKey = "audio-move-$id")
        refreshDerived(updated, _uiState.value.playheadMs)
    }

    fun deleteAudio(id: String? = _uiState.value.selectedAudioId) {
        pauseForStructuralEdit()
        val p = project ?: return
        val audioId = id ?: return
        stopAudioPreview()
        val updated = editUseCases.deleteAudioClip(p, audioId)
        if (updated == p) return
        mutate(updated, message = "Audio removed")
        _uiState.update {
            it.copy(
                selectedAudioId = updated.audioClips.firstOrNull()?.id,
                tool = if (updated.audioClips.isEmpty()) EditorTool.NONE else EditorTool.AUDIO,
            )
        }
        refreshDerived(updated, _uiState.value.playheadMs)
    }

    fun pauseForBackground() {
        if (_uiState.value.isPlaying) pausePlayback()
        stopAudioPreview()
    }

    fun toggleAudioPreview() {
        val p = project ?: return
        val audio = p.audioClip(_uiState.value.selectedAudioId ?: "") ?: return
        if (_uiState.value.audioPreviewPlaying) {
            stopAudioPreview()
            return
        }
        val asset = p.asset(audio.assetId) ?: return
        if (asset.id in unavailableAssets) {
            showMessage("This audio file is missing.", isError = true)
            return
        }
        previewPlayer.startAudioPreview(mediaRepository.assetUri(asset), audio)
        _uiState.update { it.copy(audioPreviewPlaying = true) }
        audioPreviewJob?.cancel()
        audioPreviewJob = viewModelScope.launch {
            delay(audio.durationMs.coerceAtLeast(200L))
            _uiState.update { it.copy(audioPreviewPlaying = false) }
        }
    }

    private fun stopAudioPreview() {
        audioPreviewJob?.cancel()
        audioPreviewJob = null
        previewPlayer.stopAudioPreview()
        _uiState.update { it.copy(audioPreviewPlaying = false) }
    }

    // ---------------------------------------------------------------------------------------------
    // Project / history / save
    // ---------------------------------------------------------------------------------------------

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        val current = project ?: return
        redoStack.addLast(current)
        applyProjectSnapshot(previous)
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        val current = project ?: return
        undoStack.addLast(current)
        applyProjectSnapshot(next)
    }

    private fun applyProjectSnapshot(snapshot: Project) {
        val duration = TimelineCalculator.totalDurationMs(snapshot)
        val position = _uiState.value.playheadMs.coerceIn(0L, duration)
        val clipStillExists = snapshot.clip(_uiState.value.selectedClipId ?: "")
        val textStillExists = snapshot.textOverlay(_uiState.value.selectedTextId ?: "")
        val audioStillExists = snapshot.audioClip(_uiState.value.selectedAudioId ?: "")
        lastUndoKey = null
        lastUndoAt = 0L
        mutationVersion++
        _uiState.update {
            it.copy(
                project = snapshot,
                isDirty = true,
                playheadMs = position,
                selectedClipId = if (clipStillExists != null) it.selectedClipId else null,
                selectedTextId = if (textStillExists != null) it.selectedTextId else null,
                selectedAudioId = if (audioStillExists != null) it.selectedAudioId else null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                tool = if (clipStillExists != null || textStillExists != null || audioStillExists != null) {
                    it.tool
                } else {
                    EditorTool.NONE
                },
            )
        }
        refreshDerived(snapshot, position)
        if (_uiState.value.isPlaying) pausePlayback() else schedulePreviewSync(forceLoad = true)
        scheduleSave()
    }

    private fun mutate(
        updated: Project,
        coalesceKey: String? = null,
        message: String? = null,
    ) {
        val current = project ?: return
        if (updated == current) return
        mutationVersion++
        val now = System.currentTimeMillis()
        val shouldCoalesce = coalesceKey != null &&
            coalesceKey == lastUndoKey &&
            now - lastUndoAt < 900L
        if (!shouldCoalesce) {
            undoStack.addLast(current)
            if (undoStack.size > MAX_UNDO) undoStack.removeFirst()
            redoStack.clear()
            lastUndoKey = coalesceKey
            lastUndoAt = now
        } else {
            lastUndoAt = now
        }
        val stamped = updated.copy(updatedAt = now)
        val duration = TimelineCalculator.totalDurationMs(stamped)
        val selectionText = stamped.textOverlay(_uiState.value.selectedTextId ?: "")
        val selectionAudio = stamped.audioClip(_uiState.value.selectedAudioId ?: "")
        val selectionClip = stamped.clip(_uiState.value.selectedClipId ?: "")
        _uiState.update {
            it.copy(
                project = stamped,
                isDirty = true,
                playheadMs = it.playheadMs.coerceIn(0L, duration),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                selectedTextId = selectionText?.id,
                selectedAudioId = selectionAudio?.id,
                selectedClipId = selectionClip?.id,
                message = message ?: it.message,
                isError = if (message != null) false else it.isError,
            )
        }
        refreshDerived(stamped, _uiState.value.playheadMs)
        scheduleSave()
        if (!_uiState.value.isPlaying) schedulePreviewSync(forceLoad = false)
    }

    fun renameProject(name: String) {
        val p = project ?: return
        val newName = name.trim().take(60).ifBlank { p.name }
        val renamed = p.copy(name = newName, updatedAt = System.currentTimeMillis())
        _uiState.update { it.copy(project = renamed) }
        viewModelScope.launch {
            runCatching { projectRepository.renameProject(projectId, newName) }
                .onFailure { showMessage("Could not rename the project.", isError = true) }
        }
    }

    fun removeMissingClips() {
        pauseForStructuralEdit()
        val p = project ?: return
        val validVisualIds = p.assets.filterNot { it.id in unavailableAssets }.map { it.id }.toSet()
        val remaining = p.copy(
            clips = p.clips.filter { it.assetId in validVisualIds },
            audioClips = p.audioClips.filter { it.assetId in validVisualIds },
        )
        val remainingDuration = TimelineCalculator.totalDurationMs(remaining)
        val usedAssetIds = (remaining.clips.map { it.assetId } + remaining.audioClips.map { it.assetId }).toSet()
        val updated = remaining.copy(
            assets = remaining.assets.filter { it.id in usedAssetIds || it.id !in unavailableAssets },
            textOverlays = remaining.textOverlays
                .filter { it.startMs < remainingDuration }
                .map { it.copy(endMs = it.endMs.coerceAtMost(remainingDuration)) },
        )
        if (updated.clips == p.clips && updated.audioClips == p.audioClips) {
            showMessage("No missing media clips to remove.", isError = false)
            return
        }
        mutate(updated, message = "Missing clips removed")
        _uiState.update {
            it.copy(
                missingAssetCount = 0,
                unavailableAssetIds = emptySet(),
                selectedClipId = updated.clips.firstOrNull()?.id,
                selectedAudioId = null,
                playheadMs = 0L,
                tool = EditorTool.NONE,
            )
        }
        refreshDerived(updated, 0L)
        schedulePreviewSync(forceLoad = true)
    }

    private fun refreshDerived(p: Project?, position: Long) {
        val current = p ?: return
        _uiState.update {
            it.copy(
                activeOverlays = current.textOverlays.filter { overlay ->
                    overlay.isValid && position >= overlay.startMs && position < overlay.endMs
                },
                transitionPreview = previewTransition(current, position),
            )
        }
    }

    private fun refreshPlayerEffects() {
        val clip = _uiState.value.selectedClip ?: return
        if (clip.kind == MediaKind.VIDEO) {
            previewPlayer.applyEffects(clip)
        }
    }

    private fun scheduleSave() {
        if (!autoSaveEnabled) return
        val snapshot = project ?: return
        saveJob?.cancel()
        _uiState.update { it.copy(isSaving = true) }
        saveJob = viewModelScope.launch {
            delay(400)
            performSave(snapshot = project ?: snapshot, updateThumbnail = false)
        }
    }

    private suspend fun performSave(snapshot: Project, updateThumbnail: Boolean): Boolean {
        val versionAtStart = mutationVersion
        _uiState.update { it.copy(isSaving = true) }
        // Export preferences can be changed on the export screen while this editor sits in the back
        // stack. Preserve those values instead of overwriting them with this older snapshot.
        val latestSettings = runCatching {
            projectRepository.getProject(snapshot.id)?.exportSettings
        }.getOrNull()
        val toSave = if (latestSettings != null) {
            snapshot.copy(exportSettings = latestSettings)
        } else {
            snapshot
        }
        val result: Result<Unit> = try {
            Result.success(projectRepository.saveProject(toSave))
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
        if (result.isFailure) {
            _uiState.update {
                it.copy(
                    isSaving = false,
                    isError = true,
                    message = "Project could not be saved. Your changes are still on screen.",
                )
            }
            return false
        }
        var thumbnailPath: String? = project?.thumbnailPath
        if (updateThumbnail) {
            thumbnailPath = runCatching { thumbnailGenerator.generate(toSave) }.getOrNull()
            if (thumbnailPath != null) {
                runCatching { projectRepository.updateThumbnail(toSave.id, thumbnailPath) }
            }
        }
        _uiState.update {
            it.copy(
                isSaving = false,
                isDirty = if (mutationVersion == versionAtStart) false else it.isDirty,
                savedAt = System.currentTimeMillis(),
                project = it.project?.copy(
                    thumbnailPath = thumbnailPath,
                    exportSettings = toSave.exportSettings,
                ),
            )
        }
        return true
    }

    /** Fire-and-forget save used when the editor goes to the background. */
    fun flushOnStop() {
        saveJob?.cancel()
        val snapshot = project ?: return
        viewModelScope.launch { performSave(snapshot, updateThumbnail = false) }
    }

    /** Saves now and refreshes the project thumbnail; safe to call before navigation. */
    suspend fun saveBeforeExit(updateThumbnail: Boolean = true): Boolean {
        saveJob?.cancel()
        val snapshot = project ?: return false
        return performSave(snapshot, updateThumbnail)
    }

    suspend fun saveForExport(): Boolean = saveBeforeExit(updateThumbnail = false)

    fun showMessage(message: String, isError: Boolean) {
        _uiState.update { it.copy(message = message, isError = isError) }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(message = null, isError = false) }
    }

    private suspend fun generateThumbnail(project: Project) {
        val path = runCatching { thumbnailGenerator.generate(project) }.getOrNull() ?: return
        runCatching { projectRepository.updateThumbnail(project.id, path) }
        _uiState.update { state ->
            state.copy(project = state.project?.copy(thumbnailPath = path))
        }
        Log.d(TAG, "Thumbnail updated for ${project.id}")
    }

    override fun onCleared() {
        super.onCleared()
        previewPlayer.release()
    }

    private companion object {
        const val MAX_UNDO = 40
        const val TAG = "EditorViewModel"
    }
}
