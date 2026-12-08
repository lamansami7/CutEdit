package com.cutedit.app.domain.music

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicCatalogTest {

    @Test
    fun idsAndAssetsAreUnique() {
        val ids = MusicCatalog.tracks.map { it.id }
        val assets = MusicCatalog.tracks.map { it.assetPath }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(assets.size, assets.toSet().size)
    }

    @Test
    fun everyGenreHasTracks() {
        MusicGenre.entries.forEach { genre ->
            assertTrue("No tracks for $genre", MusicCatalog.tracks.any { it.genre == genre })
        }
    }

    @Test
    fun everyTrackAssetExists() {
        val assets = File("src/main/assets")
        assertTrue("Run the tests from the app module", assets.isDirectory)
        MusicCatalog.tracks.forEach { track ->
            assertTrue(
                "Missing packaged asset for ${track.id}: ${track.assetPath}",
                File(assets, track.assetPath).isFile,
            )
        }
    }

    @Test
    fun metadataIsUsable() {
        MusicCatalog.tracks.forEach { track ->
            assertTrue(track.title.isNotBlank())
            assertTrue(track.assetPath.startsWith("music/"))
            assertTrue(track.assetPath.endsWith(".m4a"))
            assertTrue("${track.id} is too short", track.durationMs >= 5_000L)
            assertTrue("${track.id} bpm", track.bpm in 40..220)
            assertNotNull(MusicCatalog.track(track.id))
            assertEquals(track, MusicCatalog.track(track.id))
        }
    }
}
