package com.cutedit.app.feature.music

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.cutedit.app.core.common.formatTimecode
import com.cutedit.app.core.designsystem.CapCutDivider
import com.cutedit.app.core.designsystem.ChipPill
import com.cutedit.app.core.designsystem.CutEditTopBar
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.ErrorBanner
import com.cutedit.app.core.designsystem.Hairline
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SignalSoft
import com.cutedit.app.core.designsystem.SlimSlider
import com.cutedit.app.core.designsystem.SurfaceOne
import com.cutedit.app.core.designsystem.SurfaceThree
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.domain.music.MusicCatalog
import com.cutedit.app.domain.music.MusicGenre
import com.cutedit.app.domain.music.MusicTrack
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Audition screen for the instrumentals that ship inside CutEdit.
 *
 * Tracks are played straight out of the APK assets, so browsing costs no data and works offline.
 * [onAddTrack] is fired when the user commits a track to the open project; the editor then copies
 * the packaged file into the project and drops it on the music lane.
 */
@Composable
fun MusicLibraryRoute(
    onBack: () -> Unit,
    onAddTrack: (MusicTrack) -> Unit,
) {
    MusicLibraryScreen(
        tracks = MusicCatalog.tracks,
        onBack = onBack,
        onAddTrack = onAddTrack,
    )
}

@Composable
fun MusicLibraryScreen(
    tracks: List<MusicTrack>,
    onBack: () -> Unit,
    onAddTrack: (MusicTrack) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
        }
    }

    var query by rememberSaveable { mutableStateOf("") }
    var genreIndex by rememberSaveable { mutableIntStateOf(-1) }
    var playingId by rememberSaveable { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by rememberSaveable { mutableStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }

    val genres = MusicCatalog.genres
    val filtered = remember(tracks, query, genreIndex) {
        val selectedGenre = genres.getOrNull(genreIndex)
        val needle = query.trim().lowercase(Locale.US)
        tracks.filter { track ->
            val matchesGenre = selectedGenre == null || track.genre == selectedGenre
            val matchesQuery = needle.isEmpty() ||
                track.title.lowercase(Locale.US).contains(needle) ||
                track.genre.label.lowercase(Locale.US).contains(needle) ||
                track.artist.lowercase(Locale.US).contains(needle)
            matchesGenre && matchesQuery
        }
    }
    val current = tracks.firstOrNull { it.id == playingId }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    isPlaying = false
                    positionMs = player.duration.coerceAtLeast(0L)
                }
            }

            override fun onPlayerError(playerError: PlaybackException) {
                isPlaying = false
                error = "That preview could not be played on this device."
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(playingId, isPlaying) {
        while (isActive && isPlaying) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            delay(100)
        }
    }

    // A configuration change rebuilds the player; restore the selected track paused at the same
    // position so rotation never loses the user's place.
    LaunchedEffect(Unit) {
        val track = tracks.firstOrNull { it.id == playingId } ?: return@LaunchedEffect
        player.setMediaItem(MediaItem.fromUri("asset:///${track.assetPath}"))
        player.prepare()
        if (positionMs > 0L) player.seekTo(positionMs)
    }

    // ExoPlayer stays in STATE_ENDED after the last frame, where play() does nothing. Decide
    // whether to resume or restart first so Play always works, including after a rotation.
    val togglePlayback: () -> Unit = {
        if (player.isPlaying) {
            player.pause()
        } else {
            val duration = player.duration
            val atEnd = player.playbackState == Player.STATE_ENDED ||
                (duration > 0L && player.currentPosition >= duration - 50L)
            if (atEnd) {
                player.seekTo(0L)
                positionMs = 0L
            }
            player.play()
        }
    }

    val toggleTrack: (MusicTrack) -> Unit = { track ->
        if (playingId == track.id) {
            togglePlayback()
        } else {
            error = null
            playingId = track.id
            positionMs = 0L
            player.setMediaItem(MediaItem.fromUri("asset:///${track.assetPath}"))
            player.prepare()
            player.play()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .safeDrawingPadding(),
    ) {
        CutEditTopBar(
            title = "Sound library",
            subtitle = "${tracks.size} original instrumentals · offline",
            onBack = onBack,
        )
        SearchField(
            query = query,
            onQueryChange = { query = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChipPill(
                label = "All",
                selected = genreIndex < 0,
                onClick = { genreIndex = -1 },
                modifier = Modifier.heightIn(min = 48.dp),
            )
            genres.forEachIndexed { index, genre ->
                ChipPill(
                    label = genre.label,
                    selected = genreIndex == index,
                    onClick = { genreIndex = index },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }

        if (error != null) {
            ErrorBanner(
                message = error.orEmpty(),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                onDismiss = { error = null },
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            if (filtered.isEmpty()) {
                LibraryEmptyState(
                    query = query,
                    onClear = {
                        query = ""
                        genreIndex = -1
                    },
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = if (current != null) 150.dp else 24.dp),
                ) {
                    item {
                        TrackListHeader(
                            title = genres.getOrNull(genreIndex)?.label ?: "All tracks",
                            count = filtered.size,
                        )
                    }
                    item { LibraryNote() }
                    items(filtered, key = { it.id }) { track ->
                        TrackRow(
                            track = track,
                            isCurrent = track.id == playingId,
                            isPlaying = track.id == playingId && isPlaying,
                            onPreview = { toggleTrack(track) },
                            onAdd = { onAddTrack(track) },
                        )
                        if (track.id != filtered.last().id) {
                            CapCutDivider(
                                modifier = Modifier.padding(start = 82.dp, end = 16.dp),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = current != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = fadeOut(),
        ) {
            if (current != null) {
                NowPlayingBar(
                    track = current,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    onToggle = togglePlayback,
                    onSeek = { value ->
                        positionMs = value
                        player.seekTo(value)
                    },
                    onAdd = { onAddTrack(current) },
                )
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .background(SurfaceTwo)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Search,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(9.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
            cursorBrush = SolidColor(Signal),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search tracks or moods",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextTertiary,
                            maxLines = 1,
                        )
                    }
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Clear search",
                    tint = TextSecondary,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

@Composable
private fun TrackListHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (count == 1) "1 track" else "$count tracks",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
        )
    }
}

@Composable
private fun LibraryNote() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SignalSoft.copy(alpha = 0.55f))
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            CutIcons.AutoAwesome,
            contentDescription = null,
            tint = Signal,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "Every track is an original instrumental made for CutEdit, so it is free to use " +
                "in your videos with no licence or attribution.",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
        )
    }
}

@Composable
private fun TrackRow(
    track: MusicTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPreview: () -> Unit,
    onAdd: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = if (isPlaying) {
                    "Pause ${track.title}"
                } else {
                    "Preview ${track.title}"
                }
            }
            .clickable(onClick = onPreview)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackCover(
            track = track,
            side = 54.dp,
            isCurrent = isCurrent,
            isPlaying = isPlaying,
            showPlayGlyph = true,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) Signal else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${track.genre.label} · ${track.bpm} BPM · ${formatTimecode(track.durationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isPlaying) {
            PlayingBars()
            Spacer(Modifier.width(12.dp))
        }
                Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .border(
                        width = 1.dp,
                        color = if (isCurrent) Signal else Hairline,
                        shape = CircleShape,
                    )
                    .clickable(onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = "Add ${track.title} to the timeline",
                tint = if (isCurrent) Signal else TextPrimary,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun TrackCover(
    track: MusicTrack,
    side: Dp,
    isCurrent: Boolean,
    isPlaying: Boolean = false,
    showPlayGlyph: Boolean = false,
) {
    Box(
        modifier = Modifier
            .size(side)
            .clip(RoundedCornerShape(side * 0.26f))
            .background(coverBrush(track)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val line = this.size.minDimension * 0.016f
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = this.size.minDimension * 0.55f,
                center = Offset(this.size.width * 0.92f, this.size.height * 0.08f),
                style = Stroke(width = line),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.12f),
                radius = this.size.minDimension * 0.32f,
                center = Offset(this.size.width * 0.62f, this.size.height * 0.45f),
                style = Stroke(width = line),
            )
        }
        Box(
            modifier = Modifier
                .size(side * 0.54f)
                .clip(CircleShape)
                .background(Ink.copy(alpha = 0.26f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = when {
                    !showPlayGlyph -> CutIcons.Music
                    isPlaying -> CutIcons.Pause
                    else -> Icons.Filled.PlayArrow
                },
                contentDescription = null,
                tint = TextPrimary.copy(alpha = 0.92f),
                modifier = Modifier.size(side * 0.3f),
            )
        }
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(Signal)
                    .border(2.dp, Ink, CircleShape),
            )
        }
    }
}

@Composable
private fun PlayingBars() {
    val transition = rememberInfiniteTransition(label = "previewBars")
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        listOf(0, 170, 70).forEach { delayMillis ->
            val heightFraction by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 480, delayMillis = delayMillis),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bar$delayMillis",
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(14.dp * heightFraction)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Signal),
            )
        }
    }
}

@Composable
private fun NowPlayingBar(
    track: MusicTrack,
    isPlaying: Boolean,
    positionMs: Long,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onAdd: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceOne)
            .drawBehind {
                drawRect(color = SurfaceThree, size = Size(size.width, 1.dp.toPx()))
            }
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
    ) {
        SlimSlider(
            value = positionMs.toFloat().coerceIn(0f, track.durationMs.toFloat()),
            onValueChange = { onSeek(it.toLong()) },
            valueRange = 0f..track.durationMs.toFloat().coerceAtLeast(1f),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TrackCover(track = track, side = 42.dp, isCurrent = true)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Row {
                    Text(
                        text = "${track.artist} · ",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                    )
                    Text(
                        text = formatTimecode(positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Signal,
                        maxLines = 1,
                    )
                    Text(
                        text = " / ${formatTimecode(track.durationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        maxLines = 1,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Signal)
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) CutIcons.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                    tint = Ink,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            AddPill(onClick = onAdd)
        }
    }
}

@Composable
private fun AddPill(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .background(Signal)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            Icons.Filled.Add,
            contentDescription = null,
            tint = Ink,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = "Add",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Ink,
        )
    }
}

@Composable
private fun LibraryEmptyState(query: String, onClear: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(SurfaceTwo),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (query.isBlank()) "No tracks in this mood yet" else "No tracks match “$query”",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Try another genre, or search for a title like Golden Hour or Campfire.",
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary,
        )
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(SurfaceThree)
                .clickable(onClick = onClear)
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Text(
                text = "Clear filters",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
            )
        }
    }
}

private val CoverPalettes: Map<MusicGenre, List<List<Color>>> = mapOf(
    MusicGenre.LOFI to listOf(
        listOf(Color(0xFFF4B860), Color(0xFF9C4B2A)),
        listOf(Color(0xFFE8B98A), Color(0xFF6E3524)),
        listOf(Color(0xFFD9A066), Color(0xFF5A3418)),
        listOf(Color(0xFFE8A0A0), Color(0xFF6E2F4A)),
    ),
    MusicGenre.UPBEAT to listOf(
        listOf(Color(0xFF06DFF6), Color(0xFF156A78)),
        listOf(Color(0xFFB8F26D), Color(0xFF20614A)),
        listOf(Color(0xFFFFD166), Color(0xFF7A3E12)),
        listOf(Color(0xFF57E0D0), Color(0xFF155C74)),
    ),
    MusicGenre.CINEMATIC to listOf(
        listOf(Color(0xFF9C8CFF), Color(0xFF3A2D78)),
        listOf(Color(0xFF7C9CFF), Color(0xFF1E2A5A)),
        listOf(Color(0xFFD9B26A), Color(0xFF4A3115)),
        listOf(Color(0xFFE07A7A), Color(0xFF3E1E28)),
    ),
    MusicGenre.HIPHOP to listOf(
        listOf(Color(0xFFFF8A65), Color(0xFF6C2B2B)),
        listOf(Color(0xFFD9A15B), Color(0xFF4A3218)),
        listOf(Color(0xFFB58CFF), Color(0xFF2E1F4A)),
        listOf(Color(0xFFFF6B6B), Color(0xFF3A1616)),
    ),
    MusicGenre.ELECTRONIC to listOf(
        listOf(Color(0xFF6EC6FF), Color(0xFF19396F)),
        listOf(Color(0xFF6FFFE0), Color(0xFF123E4C)),
        listOf(Color(0xFF8F7CFF), Color(0xFF1C1F5C)),
        listOf(Color(0xFF4DD0E1), Color(0xFF3A1E5C)),
    ),
    MusicGenre.ACOUSTIC to listOf(
        listOf(Color(0xFF8BE0B0), Color(0xFF2A5740)),
        listOf(Color(0xFFE3B565), Color(0xFF4C3A1A)),
        listOf(Color(0xFF7FD1B9), Color(0xFF1F4A44)),
        listOf(Color(0xFFD99A8A), Color(0xFF4A2420)),
    ),
    MusicGenre.AMBIENT to listOf(
        listOf(Color(0xFF93A8C8), Color(0xFF2A2D45)),
        listOf(Color(0xFFB3A6E0), Color(0xFF2C2A4A)),
        listOf(Color(0xFF9BD8CF), Color(0xFF24403E)),
        listOf(Color(0xFFE0B0A0), Color(0xFF40303A)),
    ),
)

private fun coverBrush(track: MusicTrack): Brush {
    val palettes = CoverPalettes.getValue(track.genre)
    // The catalogue groups each mood together, so the position gives every track in a genre its
    // own palette instead of hashing two neighbours onto the same cover.
    val index = MusicCatalog.tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
    return Brush.linearGradient(palettes[index % palettes.size])
}
