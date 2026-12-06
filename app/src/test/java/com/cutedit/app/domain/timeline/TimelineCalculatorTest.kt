package com.cutedit.app.domain.timeline

import com.cutedit.app.TestProjects
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.Transition
import com.cutedit.app.domain.model.TransitionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineCalculatorTest {

    @Test
    fun `layOut accumulates clip durations in order`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a", trimEndMs = 3_000L),
                TestProjects.clip(id = "b", trimStartMs = 1_000L, trimEndMs = 3_000L),
            ),
        )

        val placements = TimelineCalculator.layOut(project)

        assertEquals(2, placements.size)
        assertEquals(0L, placements[0].startMs)
        assertEquals(3_000L, placements[0].durationMs)
        assertEquals(3_000L, placements[1].startMs)
        assertEquals(2_000L, placements[1].durationMs)
        assertEquals(5_000L, TimelineCalculator.totalDurationMs(project))
    }

    @Test
    fun `playback restart policy detects the end`() {
        assertTrue(TimelineCalculator.shouldRestartFromStart(995L, 1_000L))
        assertTrue(TimelineCalculator.shouldRestartFromStart(1_000L, 1_000L))
        assertFalse(TimelineCalculator.shouldRestartFromStart(990L, 1_000L))
        assertFalse(TimelineCalculator.shouldRestartFromStart(0L, 0L))
        assertEquals(999L, TimelineCalculator.endOfPlaybackPositionMs(1_000L))
        assertEquals(0L, TimelineCalculator.endOfPlaybackPositionMs(0L))
    }

    @Test
    fun `speed changes timeline duration but not source range`() {
        val project = TestProjects.project(
            clips = listOf(TestProjects.clip(trimStartMs = 1_000L, trimEndMs = 5_000L, speed = 2f)),
        )

        val placement = TimelineCalculator.layOut(project).single()

        assertEquals(2_000L, placement.durationMs)
        assertEquals(2_000L, placement.endMs)
        assertEquals(4_000L, placement.clip.sourceDurationMs)
    }

    @Test
    fun `source position accounts for trim and speed`() {
        val placement = TimelineCalculator.layOut(
            TestProjects.project(
                clips = listOf(TestProjects.clip(trimStartMs = 1_000L, trimEndMs = 5_000L, speed = 2f)),
            ),
        ).single()

        assertEquals(1_000L, TimelineCalculator.sourcePositionAt(placement, 0L))
        assertEquals(3_000L, TimelineCalculator.sourcePositionAt(placement, 1_000L))
        assertEquals(5_000L, TimelineCalculator.sourcePositionAt(placement, 99_000L))
    }

    @Test
    fun `placementAt returns the clip covering a position and clamps the tail`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a", trimEndMs = 1_000L),
                TestProjects.clip(id = "b", trimEndMs = 1_000L),
            ),
        )

        assertEquals("a", TimelineCalculator.placementAt(project, 900L)?.clip?.id)
        assertEquals("b", TimelineCalculator.placementAt(project, 1_000L)?.clip?.id)
        assertEquals("b", TimelineCalculator.placementAt(project, 99_000L)?.clip?.id)
    }

    @Test
    fun `snap position pulls to the nearest interesting edge within the threshold`() {
        val project = TestProjects.project(
            clips = listOf(TestProjects.clip(id = "a", trimEndMs = 2_000L), TestProjects.clip(id = "b")),
        )

        assertEquals(2_000L, TimelineCalculator.snapPosition(project, 1_940L))
        assertEquals(1_700L, TimelineCalculator.snapPosition(project, 1_700L))
        assertEquals(0L, TimelineCalculator.snapPosition(project, 40L))
    }

    @Test
    fun `transition duration is capped to a third of both clips`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a", trimEndMs = 3_000L),
                TestProjects.clip(
                    id = "b",
                    trimEndMs = 2_000L,
                    transition = Transition(TransitionType.FADE, 1_200L),
                ),
            ),
        )
        val second = TimelineCalculator.layOut(project)[1]

        assertEquals(666L, TimelineCalculator.effectiveTransitionMs(project, second))
    }

    @Test
    fun `first clip never gets an incoming transition`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(transition = Transition(TransitionType.ZOOM, 500L)),
            ),
        )

        assertEquals(0L, TimelineCalculator.effectiveTransitionMs(project, TimelineCalculator.layOut(project).single()))
    }

    @Test
    fun `image clip gets a default hold duration`() {
        val clip = TimelineCalculator.clipForAsset(
            assetId = "image",
            kind = MediaKind.IMAGE,
            durationMs = 0L,
            id = "clip",
        )

        assertEquals(TimelineCalculator.DEFAULT_IMAGE_DURATION_MS, clip.durationMs)
    }

    @Test
    fun `placing a clip outside the project returns null`() {
        val project = TestProjects.project(clips = emptyList())
        assertNull(TimelineCalculator.placementAt(project, 0L))
    }

    @Test
    fun `clipsInRange finds overlapping clips only`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a", trimEndMs = 2_000L),
                TestProjects.clip(id = "b", trimEndMs = 2_000L),
            ),
        )

        val found = TimelineCalculator.clipsInRange(project, 1_500L, 2_500L)

        assertEquals(listOf("a", "b"), found.map { it.clip.id })
    }

    @Test
    fun `text and audio lookups respect inclusive start and exclusive end`() {
        val project = TestProjects.project(
            textOverlays = listOf(TestProjects.text(startMs = 1_000L, endMs = 2_000L)),
            audioClips = listOf(TestProjects.audio(startMs = 500L, trimEndMs = 1_000L)),
        )

        assertEquals(1, TimelineCalculator.textOverlaysAt(project, 1_000L).size)
        assertEquals(0, TimelineCalculator.textOverlaysAt(project, 2_000L).size)
        assertEquals(1, TimelineCalculator.audioClipsAt(project, 1_499L).size)
        assertEquals(0, TimelineCalculator.audioClipsAt(project, 1_500L).size)
    }

    @Test
    fun `project asset lookup returns the matching asset`() {
        val asset = TestProjects.asset(id = "only")
        val project = TestProjects.project(assets = listOf(asset))

        assertSame(asset, project.asset("only"))
    }
}
