package com.cutedit.app.domain.usecase

import com.cutedit.app.TestProjects
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.Transition
import com.cutedit.app.domain.model.TransitionType
import com.cutedit.app.domain.model.VideoClip
import com.cutedit.app.domain.timeline.TimelineCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EditProjectUseCasesTest {

    private val useCases = EditProjectUseCases()

    @Test
    fun `trim clamps to the source duration`() {
        val project = TestProjects.project(
            clips = listOf(TestProjects.clip(trimStartMs = 0L, trimEndMs = 10_000L)),
        )

        val trimmed = useCases.trimClip(project, "clip-1", -500L, 99_000L)

        val clip = trimmed.clips.single()
        assertEquals(0L, clip.trimStartMs)
        assertEquals(10_000L, clip.trimEndMs)
    }

    @Test
    fun `trim keeps at least one source frame`() {
        val project = TestProjects.project(
            clips = listOf(TestProjects.clip(trimStartMs = 1_000L, trimEndMs = 2_000L)),
        )

        val trimmed = useCases.trimClip(project, "clip-1", 1_999L, 2_000L)

        val clip = trimmed.clips.single()
        assertTrue(clip.sourceDurationMs >= TimelineCalculator.MIN_SOURCE_FRAME_MS)
    }

    @Test
    fun `trim tolerates a source shorter than one frame`() {
        val project = TestProjects.project(
            clips = listOf(TestProjects.clip(trimStartMs = 0L, trimEndMs = 10L)),
            assets = listOf(TestProjects.asset(durationMs = 10L)),
        )

        val trimmed = useCases.trimClip(project, "clip-1", 0L, 10L)

        val clip = trimmed.clips.single()
        assertEquals(0L, clip.trimStartMs)
        assertEquals(TimelineCalculator.MIN_SOURCE_FRAME_MS, clip.trimEndMs)
    }

    @Test
    fun `split produces two clips and preserves total duration`() {
        val project = TestProjects.project(
            clips = listOf(TestProjects.clip(trimStartMs = 0L, trimEndMs = 4_000L)),
        )

        val split = useCases.splitClip(project, "clip-1", 1_500L)

        assertEquals(2, split.clips.size)
        assertEquals(4_000L, TimelineCalculator.totalDurationMs(project))
        assertEquals(4_000L, TimelineCalculator.totalDurationMs(split))
        assertEquals(1_500L, split.clips[0].durationMs)
        assertEquals(2_500L, split.clips[1].durationMs)
        assertEquals(1_500L, split.clips[1].trimStartMs)
        assertNotEquals(split.clips[0].id, split.clips[1].id)
    }

    @Test
    fun `split at the edge is rejected`() {
        val project = TestProjects.project(clips = listOf(TestProjects.clip(trimEndMs = 4_000L)))

        assertSame(project, useCases.splitClip(project, "clip-1", 10L))
        assertSame(project, useCases.splitClip(project, "clip-1", 3_990L))
        assertSame(project, useCases.splitClip(project, "missing", 1_000L))
    }

    @Test
    fun `split keeps the incoming transition on the left clip only`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a", trimEndMs = 2_000L),
                TestProjects.clip(
                    id = "b",
                    trimEndMs = 4_000L,
                    transition = Transition(TransitionType.FADE, 500L),
                ),
            ),
        )

        val split = useCases.splitClip(project, "b", 3_000L)

        assertEquals(TransitionType.FADE, split.clips[1].transition.type)
        assertEquals(TransitionType.NONE, split.clips[2].transition.type)
    }

    @Test
    fun `deleting the first clip removes a transition from the new first clip`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a"),
                TestProjects.clip(
                    id = "b",
                    transition = Transition(TransitionType.SLIDE, 400L),
                ),
            ),
        )

        val deleted = useCases.deleteClip(project, "a")

        assertEquals(1, deleted.clips.size)
        assertEquals("b", deleted.clips.single().id)
        assertEquals(TransitionType.NONE, deleted.clips.single().transition.type)
    }

    @Test
    fun `move to the front strips the incoming transition`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a"),
                TestProjects.clip(
                    id = "b",
                    transition = Transition(TransitionType.ZOOM, 400L),
                ),
            ),
        )

        val moved = useCases.moveClip(project, 1, 0)

        assertEquals(listOf("b", "a"), moved.clips.map { it.id })
        assertEquals(TransitionType.NONE, moved.clips.first().transition.type)
    }

    @Test
    fun `duplicate inserts a copy with a new id and no transition`() {
        val original = TestProjects.clip(
            id = "a",
            trimEndMs = 3_000L,
            transition = Transition(TransitionType.FADE, 500L),
        )
        val project = TestProjects.project(clips = listOf(original))

        val duplicated = useCases.duplicateClip(project, "a")

        assertEquals(2, duplicated.clips.size)
        assertNotEquals(duplicated.clips[0].id, duplicated.clips[1].id)
        assertEquals(duplicated.clips[0].trimStartMs, duplicated.clips[1].trimStartMs)
        assertEquals(TransitionType.NONE, duplicated.clips[1].transition.type)
    }

    @Test
    fun `transition cannot be attached to the first clip`() {
        val project = TestProjects.project()

        val updated = useCases.setTransition(
            project,
            "clip-1",
            Transition(TransitionType.FADE, 500L),
        )

        assertSame(project, updated)
    }

    @Test
    fun `text overlay is clamped inside the timeline`() {
        val project = TestProjects.project(clips = listOf(TestProjects.clip(trimEndMs = 4_000L)))
        val withText = useCases.addTextOverlay(project, playheadMs = 3_500L)

        val overlay = withText.textOverlays.single()
        assertEquals(1_000L, overlay.startMs)
        assertEquals(4_000L, overlay.endMs)

        val moved = useCases.updateTextOverlay(withText, overlay.id) {
            it.copy(startMs = 2_000L, endMs = 99_000L)
        }
        assertEquals(4_000L, moved.textOverlays.single().endMs)
    }

    @Test
    fun `text is not added to an empty timeline`() {
        val project = TestProjects.project(clips = emptyList())

        assertSame(project, useCases.addTextOverlay(project, 0L))
    }

    @Test
    fun `audio fades are clamped to the clip duration`() {
        val project = TestProjects.project(
            assets = listOf(TestProjects.asset(id = "audio-asset", durationMs = 10_000L)),
            audioClips = listOf(TestProjects.audio(trimEndMs = 4_000L)),
        )

        val updated = useCases.updateAudioClip(project, "audio-1") {
            it.copy(fadeInMs = 9_000L, fadeOutMs = 9_000L)
        }

        assertEquals(4_000L, updated.audioClips.single().fadeInMs)
        assertEquals(4_000L, updated.audioClips.single().fadeOutMs)
    }

    @Test
    fun `audio trim cannot exceed the source asset`() {
        val project = TestProjects.project(
            assets = listOf(TestProjects.asset(id = "audio-asset", durationMs = 6_000L)),
            audioClips = listOf(TestProjects.audio(trimStartMs = 0L, trimEndMs = 6_000L)),
        )

        val updated = useCases.updateAudioClip(project, "audio-1") {
            it.copy(trimEndMs = 20_000L)
        }

        assertEquals(6_000L, updated.audioClips.single().trimEndMs)
    }

    @Test
    fun `adding assets appends visual clips and skips duplicates`() {
        val project = TestProjects.project(clips = emptyList(), assets = emptyList())
        val video = TestProjects.asset(id = "v", kind = MediaKind.VIDEO, durationMs = 2_000L)
        val image = TestProjects.asset(id = "i", kind = MediaKind.IMAGE, durationMs = 0L)

        val first = useCases.addAssets(project, listOf(video, image))
        val second = useCases.addAssets(first, listOf(video))

        assertEquals(2, first.clips.size)
        assertEquals(2, first.assets.size)
        assertEquals(3_000L, first.clips[1].durationMs)
        assertSame(first, second)
    }

    @Test
    fun `renaming trims and caps the project name`() {
        val project = TestProjects.project()

        val renamed = useCases.rename(project, "  " + "x".repeat(80) + "  ")

        assertEquals(60, renamed.name.length)
        assertEquals("Test project", useCases.rename(project, "   ").name)
    }

    @Test
    fun `image clips keep the trim they were given`() {
        val imageClip = TestProjects.clip(
            id = "image-clip",
            assetId = "image",
            kind = MediaKind.IMAGE,
            trimStartMs = 0L,
            trimEndMs = 3_000L,
        )
        val project = TestProjects.project(
            clips = listOf(imageClip),
            assets = listOf(TestProjects.asset(id = "image", kind = MediaKind.IMAGE, durationMs = 0L)),
        )

        val trimmed = useCases.trimClip(project, "image-clip", 0L, 2_000L)

        assertEquals(VideoClip::class.java, trimmed.clips.single()::class.java)
        assertEquals(2_000L, trimmed.clips.single().trimEndMs)

        val extended = useCases.trimClip(project, "image-clip", 0L, 8_000L)
        assertEquals(8_000L, extended.clips.single().trimEndMs)
    }
}
