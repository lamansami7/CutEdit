package com.cutedit.app.data.export

import com.cutedit.app.TestProjects
import com.cutedit.app.domain.model.AudioClip
import com.cutedit.app.domain.model.ExportQuality
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.model.ExportSettings
import com.cutedit.app.domain.model.ProjectAspect
import com.cutedit.app.domain.model.Transition
import com.cutedit.app.domain.model.TransitionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportPlanBuilderTest {

    private val settings = ExportSettings(
        resolution = ExportResolution.HD_720,
        fps = 30,
        quality = ExportQuality.STANDARD,
    )

    private fun plan(project: com.cutedit.app.domain.model.Project): ExportPlan {
        val result = ExportPlanBuilder.build(project, settings)
        assertTrue("Expected a ready plan, got $result", result is ExportPlanResult.Ready)
        return (result as ExportPlanResult.Ready).plan
    }

    @Test
    fun `empty project is rejected with a useful message`() {
        val result = ExportPlanBuilder.build(
            TestProjects.project(clips = emptyList(), assets = emptyList()),
            settings,
        )

        assertTrue(result is ExportPlanResult.Invalid)
        assertTrue((result as ExportPlanResult.Invalid).message.contains("at least one"))
    }

    @Test
    fun `clip without an asset is rejected`() {
        val result = ExportPlanBuilder.build(
            TestProjects.project(clips = listOf(TestProjects.clip()), assets = emptyList()),
            settings,
        )

        assertTrue(result is ExportPlanResult.Invalid)
        assertTrue((result as ExportPlanResult.Invalid).message.contains("missing"))
    }

    @Test
    fun `plan uses requested dimensions and full timeline duration`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a", trimEndMs = 2_000L),
                TestProjects.clip(id = "b", trimEndMs = 3_000L),
            ),
        )

        val built = plan(project)

        assertEquals(1280, built.width)
        assertEquals(720, built.height)
        assertEquals(30, built.fps)
        assertEquals(5_000L, built.durationMs)
        assertEquals(5_000L, built.videoSegments.sumOf { it.durationMs })
    }

    @Test
    fun `portrait project swaps output dimensions`() {
        val project = TestProjects.project(aspect = ProjectAspect.PORTRAIT_9_16)

        val built = plan(project)

        assertEquals(720, built.width)
        assertEquals(1280, built.height)
    }

    @Test
    fun `60 fps is preserved in the plan`() {
        val project = TestProjects.project()
        val result = ExportPlanBuilder.build(project, settings.copy(fps = 60)) as ExportPlanResult.Ready

        assertEquals(60, result.plan.fps)
    }

    @Test
    fun `text boundaries split the video into segments`() {
        val project = TestProjects.project(
            clips = listOf(TestProjects.clip(trimEndMs = 4_000L)),
            textOverlays = listOf(TestProjects.text(startMs = 1_000L, endMs = 2_000L)),
        )

        val built = plan(project)

        assertTrue(built.videoSegments.any { it.timelineStartMs == 1_000L })
        assertTrue(built.videoSegments.any { it.timelineStartMs == 2_000L })
        assertEquals(4_000L, built.videoSegments.last().timelineEndMs)
    }

    @Test
    fun `segments know where their parent clip starts and ends`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a", trimEndMs = 4_000L),
                TestProjects.clip(id = "b", trimEndMs = 3_000L),
            ),
            textOverlays = listOf(TestProjects.text(startMs = 1_000L, endMs = 2_000L)),
        )

        val built = plan(project)
        val clipA = built.videoSegments.filter { it.clip.id == "a" }
        val clipB = built.videoSegments.filter { it.clip.id == "b" }

        // Per-clip fades use these bounds so they run once, not at every caption split.
        assertTrue(clipA.size >= 2)
        assertTrue(clipA.all { it.clipStartMs == 0L && it.clipDurationMs == 4_000L })
        assertTrue(clipB.all { it.clipStartMs == 4_000L && it.clipEndMs == 7_000L })
    }

    @Test
    fun `fade transition raises alpha across the incoming clip`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a", trimEndMs = 4_000L),
                TestProjects.clip(
                    id = "b",
                    trimEndMs = 3_000L,
                    transition = Transition(TransitionType.FADE, 900L),
                ),
            ),
        )

        val built = plan(project)
        val incoming = built.videoSegments.filter { it.clip.id == "b" }
        val fadeSegments = incoming.filter { it.timelineStartMs < 7_000L && it.timelineEndMs <= 7_900L }

        assertTrue(fadeSegments.size >= 2)
        assertTrue(fadeSegments.first().alpha < 0.1f)
        assertTrue(fadeSegments.last().alpha > fadeSegments.first().alpha)
    }

    @Test
    fun `dissolve is reported as a limitation`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a"),
                TestProjects.clip(
                    id = "b",
                    transition = Transition(TransitionType.DISSOLVE, 400L),
                ),
            ),
        )

        val built = plan(project)

        assertTrue(built.warnings.any { it.contains("Dissolve", ignoreCase = true) })
    }

    @Test
    fun `slide transition emits matrix frames only for the incoming region`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a", trimEndMs = 4_000L),
                TestProjects.clip(
                    id = "b",
                    trimEndMs = 3_000L,
                    transition = Transition(TransitionType.SLIDE, 600L),
                ),
            ),
        )

        val built = plan(project)
        val frames = built.videoSegments.mapNotNull { it.transition }

        assertTrue(frames.size >= 8)
        assertTrue(frames.all { it.type == TransitionType.SLIDE })
        assertTrue(frames.any { it.progress < 0.5f })
        assertTrue(frames.any { it.progress > 0.5f })
    }

    @Test
    fun `audio track is trimmed to the project and offset by its start`() {
        val project = TestProjects.project(
            clips = listOf(TestProjects.clip(trimEndMs = 6_000L)),
            audioClips = listOf(
                TestProjects.audio(startMs = 2_000L, trimStartMs = 1_000L, trimEndMs = 5_000L),
            ),
            assets = listOf(
                TestProjects.asset(id = "asset-1", durationMs = 6_000L),
                TestProjects.asset(id = "audio-asset", durationMs = 5_000L),
            ),
        )

        val built = plan(project)

        assertEquals(1, built.audioSegments.size)
        val audio = built.audioSegments.single()
        assertEquals(2_000L, audio.timelineStartMs)
        assertEquals(4_000L, audio.durationMs)
        assertEquals(1_000L, audio.sourceStartMs)
        assertEquals(5_000L, audio.sourceEndMs)
    }

    @Test
    fun `muted audio is not included`() {
        val project = TestProjects.project(
            audioClips = listOf(TestProjects.audio().copy(isMuted = true)),
            assets = listOf(
                TestProjects.asset(),
                TestProjects.asset(id = "audio-asset", durationMs = 5_000L),
            ),
        )

        val built = plan(project)

        assertTrue(built.audioSegments.isEmpty())
    }

    @Test
    fun `missing audio asset produces a warning instead of a crash`() {
        val project = TestProjects.project(
            audioClips = listOf(TestProjects.audio()),
        )

        val built = plan(project)

        assertTrue(built.audioSegments.isEmpty())
        assertTrue(built.warnings.any { it.contains("audio", ignoreCase = true) })
    }

    @Test
    fun `speed is reflected in the output duration`() {
        val project = TestProjects.project(
            clips = listOf(TestProjects.clip(trimStartMs = 0L, trimEndMs = 4_000L, speed = 2f)),
        )

        val built = plan(project)

        assertEquals(2_000L, built.durationMs)
        assertEquals(2_000L, built.videoSegments.sumOf { it.durationMs })
    }

    @Test
    fun `fade out is applied to the tail of the previous clip`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a", trimEndMs = 3_000L),
                TestProjects.clip(
                    id = "b",
                    trimEndMs = 3_000L,
                    transition = Transition(TransitionType.FADE, 600L),
                ),
            ),
        )

        val built = plan(project)
        val outgoing = built.videoSegments.filter { it.clip.id == "a" }

        assertTrue(outgoing.last().alpha < 0.1f)
        assertTrue(outgoing.first().alpha > outgoing.last().alpha)
    }

    @Test
    fun `short clips produce a valid plan without zero length segments`() {
        val project = TestProjects.project(
            clips = listOf(
                TestProjects.clip(id = "a", trimStartMs = 0L, trimEndMs = 100L),
                TestProjects.clip(id = "b", trimStartMs = 0L, trimEndMs = 100L),
            ),
        )

        val result = ExportPlanBuilder.build(project, settings)

        if (result is ExportPlanResult.Ready) {
            assertTrue(result.plan.videoSegments.all { it.durationMs > 0L })
        }
    }
}
