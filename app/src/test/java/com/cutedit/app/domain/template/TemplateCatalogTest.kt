package com.cutedit.app.domain.template

import com.cutedit.app.domain.model.MediaAsset
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.ProjectAspect
import com.cutedit.app.domain.model.VideoClip
import com.cutedit.app.domain.music.MusicCatalog
import com.cutedit.app.domain.timeline.TimelineCalculator
import com.cutedit.app.domain.usecase.ProjectFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateCatalogTest {

    @Test
    fun `ids and names are unique`() {
        val ids = TemplateCatalog.templates.map { it.id }
        val names = TemplateCatalog.templates.map { it.name.lowercase() }
        assertEquals(ids.size, ids.distinct().size)
        assertEquals(names.size, names.distinct().size)
        assertTrue(ids.all { it.matches(Regex("[a-z0-9-]+")) })
    }

    @Test
    fun `every template soundtrack exists in the packaged catalogue`() {
        TemplateCatalog.templates.forEach { template ->
            val id = template.musicTrackId
            assertNotNull("${template.id} has no soundtrack", id)
            val track = MusicCatalog.track(id!!)
            assertNotNull("Missing packaged track $id for ${template.id}", track)
            assertTrue(template.musicTitle!!.isNotBlank())
        }
    }

    @Test
    fun `recipes stay inside supported ranges`() {
        TemplateCatalog.templates.forEach { template ->
            assertTrue("${template.id} slot", template.slotMs in 1_000L..10_000L)
            assertTrue("${template.id} slots", template.maxSlots in 1..12)
            assertTrue("${template.id} texts", template.texts.isNotEmpty())
            assertTrue("${template.id} headline", template.headline.isNotBlank())
            assertTrue("${template.id} accent", template.accent != 0L)
            template.texts.forEach { text ->
                assertTrue("${template.id} start", text.startMs >= 0L)
                assertTrue("${template.id} end", text.endMs > text.startMs)
                assertTrue("${template.id} size", text.sizeFraction in 0.02f..0.2f)
                assertTrue(
                    "${template.id} text fits the longest cut",
                    text.endMs <= template.slotMs * template.maxSlots,
                )
                assertTrue(text.text.isNotBlank())
            }
        }
    }

    @Test
    fun `every category has at least one template`() {
        TemplateCategory.entries.forEach { category ->
            assertTrue("No template for ${category.label}", TemplateCatalog.inCategory(category).isNotEmpty())
        }
        assertEquals(TemplateCatalog.templates.size, TemplateCatalog.inCategory(null).size)
    }

    @Test
    fun `composer trims clips and adds editable text and audio`() {
        val template = requireNotNull(TemplateCatalog.find("neon-pulse"))
        val video = MediaAsset(
            id = "v1",
            uri = "file:///v1.mp4",
            displayName = "clip.mp4",
            mimeType = "video/mp4",
            durationMs = 12_000L,
            width = 1920,
            height = 1080,
            kind = MediaKind.VIDEO,
        )
        val image = MediaAsset(
            id = "i1",
            uri = "file:///i1.jpg",
            displayName = "still.jpg",
            mimeType = "image/jpeg",
            durationMs = 0L,
            width = 1080,
            height = 1920,
            kind = MediaKind.IMAGE,
        )
        val music = MediaAsset(
            id = "m1",
            uri = "file:///m1.m4a",
            displayName = "Neon Morning",
            mimeType = "audio/mp4",
            durationMs = 28_475L,
            width = 0,
            height = 0,
            kind = MediaKind.AUDIO,
        )
        val project = ProjectFactory.empty("Template test", aspect = ProjectAspect.LANDSCAPE_16_9).copy(
            assets = listOf(video, image),
            clips = listOf(
                VideoClip("c1", "v1", MediaKind.VIDEO, 0L, 12_000L),
                VideoClip("c2", "i1", MediaKind.IMAGE, 0L, 3_000L),
            ),
        )

        val composed = TemplateComposer.compose(project, template, music)

        assertEquals(template.aspect, composed.aspect)
        assertEquals(2, composed.clips.size)
        composed.clips.forEach { clip ->
            assertEquals(template.slotMs, clip.durationMs)
            assertEquals(template.filter, clip.filter)
        }
        assertFalse(composed.clips.first().transition.isActive)
        assertTrue(composed.clips.last().transition.isActive)
        assertEquals(template.texts.size, composed.textOverlays.size)
        assertTrue(composed.textOverlays.all { it.endMs <= TimelineCalculator.totalDurationMs(composed) })
        assertEquals(1, composed.audioClips.size)
        assertEquals(music.id, composed.audioClips.first().assetId)
        assertTrue(composed.assets.any { it.id == music.id })
    }

    @Test
    fun `composer without music keeps the project silent`() {
        val template = requireNotNull(TemplateCatalog.find("study-log"))
        val video = MediaAsset(
            id = "v1",
            uri = "file:///v1.mp4",
            displayName = "clip.mp4",
            mimeType = "video/mp4",
            durationMs = 8_000L,
            width = 1920,
            height = 1080,
            kind = MediaKind.VIDEO,
        )
        val project = ProjectFactory.empty("Silent").copy(
            assets = listOf(video),
            clips = listOf(VideoClip("c1", "v1", MediaKind.VIDEO, 0L, 8_000L)),
        )

        val composed = TemplateComposer.compose(project, template, musicAsset = null)

        assertTrue(composed.audioClips.isEmpty())
        assertEquals(1, composed.assets.size)
        assertEquals(template.slotMs, composed.clips.single().durationMs)
        assertEquals(TemplateCatalog.find("missing"), null)
    }
}
