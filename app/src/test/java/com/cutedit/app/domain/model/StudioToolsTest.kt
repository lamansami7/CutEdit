package com.cutedit.app.domain.model

import com.cutedit.app.TestProjects
import com.cutedit.app.domain.timeline.TimelineCalculator
import com.cutedit.app.domain.usecase.EditProjectUseCases
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure JVM checks for the canvas, filter-strength, fade and text-style tools. */
class StudioToolsTest {

    @Test
    fun `filter strength of zero leaves every preset neutral`() {
        FilterPreset.entries.forEach { preset ->
            val recipe = FilterRecipe.of(preset, 0f)
            assertTrue("$preset should be neutral at 0%", recipe.isNeutral)
        }
    }

    @Test
    fun `half strength blends a preset toward neutral`() {
        val full = FilterRecipe.of(FilterPreset.WARM, 1f)
        val half = FilterRecipe.of(FilterPreset.WARM, 0.5f)

        assertEquals(1.10f, full.redScale, 0.0001f)
        assertEquals(1.05f, half.redScale, 0.0001f)
        assertEquals(0.95f, half.blueScale, 0.0001f)
    }

    @Test
    fun `filter strength outside the slider range is clamped`() {
        assertEquals(FilterRecipe.of(FilterPreset.NOIR, 1f), FilterRecipe.of(FilterPreset.NOIR, 4f))
        assertTrue(FilterRecipe.of(FilterPreset.NOIR, -2f).isNeutral)
    }

    @Test
    fun `new photo clips fill the frame and video clips fit`() {
        val photo = TimelineCalculator.clipForAsset("a", MediaKind.IMAGE, 0L, "c1")
        val video = TimelineCalculator.clipForAsset("a", MediaKind.VIDEO, 5_000L, "c2")

        assertTrue(photo.fillFrame)
        assertFalse(video.fillFrame)
    }

    @Test
    fun `a filter at zero strength hides the adjustment badge`() {
        val clip = TestProjects.clip().copy(filter = FilterPreset.NOIR, filterIntensity = 0f)

        assertFalse(clip.hasAdjustments)
        assertTrue(clip.copy(filterIntensity = 1f).hasAdjustments)
    }

    @Test
    fun `duplicating text keeps the style and produces a new layer`() {
        val useCases = EditProjectUseCases()
        val project = TestProjects.project(
            textOverlays = listOf(
                TestProjects.text("t1", startMs = 500L, endMs = 1_500L)
                    .copy(outlineEnabled = true, outlineColorArgb = 0xFF5CF5FF.toInt()),
            ),
        )

        val updated = useCases.duplicateTextOverlay(project, "t1")

        assertEquals(2, updated.textOverlays.size)
        val copy = updated.textOverlays.last()
        assertNotEquals("t1", copy.id)
        assertEquals(500L, copy.startMs)
        assertTrue(copy.outlineEnabled)
        assertEquals(0xFF5CF5FF.toInt(), copy.outlineColorArgb)
    }

    @Test
    fun `clip fades only apply to clips that carry sound`() {
        val video = TestProjects.clip().copy(audioFadeInMs = 300L, audioFadeOutMs = 500L)
        val photo = video.copy(kind = MediaKind.IMAGE)

        assertTrue(video.hasAudioFade)
        assertFalse(photo.hasAudioFade)
    }
}
