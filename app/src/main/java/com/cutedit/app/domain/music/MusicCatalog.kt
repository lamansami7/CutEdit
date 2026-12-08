package com.cutedit.app.domain.music

/** Moods used to filter the built-in sound library. */
enum class MusicGenre(val label: String) {
    LOFI("Chill"),
    UPBEAT("Upbeat"),
    CINEMATIC("Cinematic"),
    HIPHOP("Hip-Hop"),
    ELECTRONIC("Electronic"),
    ACOUSTIC("Acoustic"),
    AMBIENT("Ambient"),
}

/**
 * One instrumental that ships inside the app. [assetPath] is relative to the
 * assets folder and every track is an original instrumental synthesised for
 * CutEdit, so it can be used in exports without any music licence.
 */
data class MusicTrack(
    val id: String,
    val title: String,
    val genre: MusicGenre,
    val bpm: Int,
    val durationMs: Long,
    val assetPath: String,
    val artist: String = MusicCatalog.ARTIST,
)

object MusicCatalog {
    const val ARTIST = "CutEdit Studio"

    val tracks: List<MusicTrack> = listOf(
        MusicTrack(
            id = "golden-hour",
            title = "Golden Hour",
            genre = MusicGenre.LOFI,
            bpm = 78,
            durationMs = 30769L,
            assetPath = "music/golden-hour.m4a",
        ),
        MusicTrack(
            id = "rain-on-glass",
            title = "Rain on Glass",
            genre = MusicGenre.LOFI,
            bpm = 72,
            durationMs = 26667L,
            assetPath = "music/rain-on-glass.m4a",
        ),
        MusicTrack(
            id = "midnight-study",
            title = "Midnight Study",
            genre = MusicGenre.LOFI,
            bpm = 82,
            durationMs = 29268L,
            assetPath = "music/midnight-study.m4a",
        ),
        MusicTrack(
            id = "sunday-window",
            title = "Sunday Window",
            genre = MusicGenre.LOFI,
            bpm = 76,
            durationMs = 25263L,
            assetPath = "music/sunday-window.m4a",
        ),
        MusicTrack(
            id = "wide-horizon",
            title = "Wide Horizon",
            genre = MusicGenre.CINEMATIC,
            bpm = 74,
            durationMs = 25946L,
            assetPath = "music/wide-horizon.m4a",
        ),
        MusicTrack(
            id = "last-light",
            title = "Last Light",
            genre = MusicGenre.CINEMATIC,
            bpm = 68,
            durationMs = 28235L,
            assetPath = "music/last-light.m4a",
        ),
        MusicTrack(
            id = "atlas",
            title = "Atlas",
            genre = MusicGenre.CINEMATIC,
            bpm = 80,
            durationMs = 30000L,
            assetPath = "music/atlas.m4a",
        ),
        MusicTrack(
            id = "after-the-storm",
            title = "After the Storm",
            genre = MusicGenre.CINEMATIC,
            bpm = 72,
            durationMs = 26667L,
            assetPath = "music/after-the-storm.m4a",
        ),
        MusicTrack(
            id = "fresh-start",
            title = "Fresh Start",
            genre = MusicGenre.UPBEAT,
            bpm = 122,
            durationMs = 27541L,
            assetPath = "music/fresh-start.m4a",
        ),
        MusicTrack(
            id = "neon-morning",
            title = "Neon Morning",
            genre = MusicGenre.UPBEAT,
            bpm = 118,
            durationMs = 28475L,
            assetPath = "music/neon-morning.m4a",
        ),
        MusicTrack(
            id = "day-trip",
            title = "Day Trip",
            genre = MusicGenre.UPBEAT,
            bpm = 126,
            durationMs = 26667L,
            assetPath = "music/day-trip.m4a",
        ),
        MusicTrack(
            id = "hands-up",
            title = "Hands Up",
            genre = MusicGenre.UPBEAT,
            bpm = 124,
            durationMs = 27097L,
            assetPath = "music/hands-up.m4a",
        ),
        MusicTrack(
            id = "concrete",
            title = "Concrete",
            genre = MusicGenre.HIPHOP,
            bpm = 88,
            durationMs = 27273L,
            assetPath = "music/concrete.m4a",
        ),
        MusicTrack(
            id = "late-train",
            title = "Late Train",
            genre = MusicGenre.HIPHOP,
            bpm = 84,
            durationMs = 28571L,
            assetPath = "music/late-train.m4a",
        ),
        MusicTrack(
            id = "bounce",
            title = "Bounce",
            genre = MusicGenre.HIPHOP,
            bpm = 92,
            durationMs = 26087L,
            assetPath = "music/bounce.m4a",
        ),
        MusicTrack(
            id = "sidewalk",
            title = "Sidewalk",
            genre = MusicGenre.HIPHOP,
            bpm = 86,
            durationMs = 27907L,
            assetPath = "music/sidewalk.m4a",
        ),
        MusicTrack(
            id = "pulse",
            title = "Pulse",
            genre = MusicGenre.ELECTRONIC,
            bpm = 124,
            durationMs = 27097L,
            assetPath = "music/pulse.m4a",
        ),
        MusicTrack(
            id = "afterglow",
            title = "Afterglow",
            genre = MusicGenre.ELECTRONIC,
            bpm = 120,
            durationMs = 28000L,
            assetPath = "music/afterglow.m4a",
        ),
        MusicTrack(
            id = "circuit",
            title = "Circuit",
            genre = MusicGenre.ELECTRONIC,
            bpm = 126,
            durationMs = 26667L,
            assetPath = "music/circuit.m4a",
        ),
        MusicTrack(
            id = "skyline",
            title = "Skyline",
            genre = MusicGenre.ELECTRONIC,
            bpm = 122,
            durationMs = 27541L,
            assetPath = "music/skyline.m4a",
        ),
        MusicTrack(
            id = "campfire",
            title = "Campfire",
            genre = MusicGenre.ACOUSTIC,
            bpm = 96,
            durationMs = 30000L,
            assetPath = "music/campfire.m4a",
        ),
        MusicTrack(
            id = "first-light",
            title = "First Light",
            genre = MusicGenre.ACOUSTIC,
            bpm = 90,
            durationMs = 26667L,
            assetPath = "music/first-light.m4a",
        ),
        MusicTrack(
            id = "wooden-heart",
            title = "Wooden Heart",
            genre = MusicGenre.ACOUSTIC,
            bpm = 100,
            durationMs = 28800L,
            assetPath = "music/wooden-heart.m4a",
        ),
        MusicTrack(
            id = "open-road",
            title = "Open Road",
            genre = MusicGenre.ACOUSTIC,
            bpm = 104,
            durationMs = 27692L,
            assetPath = "music/open-road.m4a",
        ),
        MusicTrack(
            id = "weightless",
            title = "Weightless",
            genre = MusicGenre.AMBIENT,
            bpm = 62,
            durationMs = 30968L,
            assetPath = "music/weightless.m4a",
        ),
        MusicTrack(
            id = "drift",
            title = "Drift",
            genre = MusicGenre.AMBIENT,
            bpm = 58,
            durationMs = 33103L,
            assetPath = "music/drift.m4a",
        ),
        MusicTrack(
            id = "snowfall",
            title = "Snowfall",
            genre = MusicGenre.AMBIENT,
            bpm = 66,
            durationMs = 29091L,
            assetPath = "music/snowfall.m4a",
        ),
        MusicTrack(
            id = "quiet-orbit",
            title = "Quiet Orbit",
            genre = MusicGenre.AMBIENT,
            bpm = 60,
            durationMs = 32000L,
            assetPath = "music/quiet-orbit.m4a",
        ),
    )

    val genres: List<MusicGenre> = MusicGenre.entries

    fun track(id: String): MusicTrack? = tracks.firstOrNull { it.id == id }
}
