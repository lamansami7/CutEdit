package com.cutedit.app.data.local

import com.cutedit.app.TestProjects
import com.cutedit.app.domain.model.ExportQuality
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.model.ExportSettings
import com.cutedit.app.domain.model.FilterPreset
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.OverlayAlign
import com.cutedit.app.domain.model.OverlayFont
import com.cutedit.app.domain.model.ProjectAspect
import com.cutedit.app.domain.model.Transition
import com.cutedit.app.domain.model.TransitionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM round-trip tests for the Room mapping layer. These do not need a device, but they catch
 * dropped clip/audio/text fields whenever the entity schema or mappers change.
 */
class ProjectMappingTest {

    private fun richProject() = TestProjects.project(
        assets = listOf(
            TestProjects.asset("asset-1"),
            TestProjects.asset("asset-2", MediaKind.IMAGE, durationMs = 0L),
        ),
        clips = listOf(
            TestProjects.clip(
                id = "clip-1",
                assetId = "asset-1",
                trimStartMs = 500L,
                trimEndMs = 4_500L,
                speed = 1.5f,
            ).copy(
                volume = 0.65f,
                isMuted = true,
                filter = FilterPreset.CINEMATIC,
                brightness = 0.2f,
                contrast = -0.15f,
                saturation = 0.35f,
                rotationDegrees = 90,
                cropLeft = 0.05f,
                cropTop = 0.1f,
                cropRight = 0.15f,
                cropBottom = 0.2f,
                transition = Transition(TransitionType.SLIDE, 700L),
                filterIntensity = 0.6f,
                fillFrame = true,
                audioFadeInMs = 250L,
                audioFadeOutMs = 400L,
            ),
            TestProjects.clip(
                id = "clip-2",
                assetId = "asset-2",
                kind = MediaKind.IMAGE,
                trimStartMs = 0L,
                trimEndMs = 3_000L,
            ),
        ),
        audioClips = listOf(
            TestProjects.audio(
                id = "audio-1",
                startMs = 750L,
                trimStartMs = 250L,
                trimEndMs = 6_000L,
            ).copy(volume = 0.4f, fadeInMs = 300L, fadeOutMs = 500L, isMuted = false),
        ),
        textOverlays = listOf(
            TestProjects.text("text-1", startMs = 1_000L, endMs = 2_000L).copy(
                font = OverlayFont.SERIF,
                fontSizeFraction = 0.11f,
                colorArgb = 0xFFEEDDCC.toInt(),
                backgroundColorArgb = 0xAA000000.toInt(),
                backgroundEnabled = true,
                align = OverlayAlign.START,
                xFraction = 0.3f,
                yFraction = 0.65f,
                outlineEnabled = true,
                outlineColorArgb = 0xFF5CF5FF.toInt(),
            ),
            TestProjects.text("text-2", startMs = 2_500L, endMs = 3_500L, text = "Second"),
        ),
        aspect = ProjectAspect.PORTRAIT_9_16,
        exportSettings = ExportSettings(
            resolution = ExportResolution.HD_720,
            fps = 60,
            quality = ExportQuality.STANDARD,
        ),
    )

    @Test
    fun projectMappingRoundTripsEveryEditableField() {
        val original = richProject()
        val entity = original.toEntity(now = 9_999L)
        val stored = ProjectWithContent(
            project = entity,
            assets = original.assets.map { it.toAssetEntity(original.id) },
            // Shuffled on purpose: loading must restore timeline order.
            clips = original.clips.mapIndexed { index, clip -> clip.toEntity(original.id, index) }
                .reversed(),
            audioClips = original.audioClips.mapIndexed { index, clip -> clip.toEntity(original.id, index) },
            textOverlays = original.textOverlays.map { it.toEntity(original.id) }.reversed(),
        )

        val loaded = stored.toDomain()

        assertEquals(original.id, loaded.id)
        assertEquals(original.name, loaded.name)
        assertEquals(9_999L, loaded.updatedAt)
        assertEquals(ProjectAspect.PORTRAIT_9_16, loaded.aspect)
        assertEquals(original.exportSettings, loaded.exportSettings)
        assertEquals(original.assets, loaded.assets)
        assertEquals(original.clips, loaded.clips)
        assertEquals(original.audioClips, loaded.audioClips)
        assertEquals(original.textOverlays.sortedBy { it.startMs }, loaded.textOverlays)
        assertEquals(original.clips, loaded.clips.sortedBy { it.id })
        assertEquals(
            com.cutedit.app.domain.timeline.TimelineCalculator.totalDurationMs(original),
            entity.durationMs,
        )
        assertEquals(original.clips.size, entity.clipCount)
    }

    @Test
    fun corruptEnumValuesFallBackToSafeDefaults() {
        val stored = ProjectWithContent(
            project = ProjectEntity(
                id = "p",
                name = "Broken",
                createdAt = 1L,
                updatedAt = 2L,
                aspect = "NOT_AN_ASPECT",
                thumbnailPath = null,
                exportResolution = "NOT_A_RESOLUTION",
                exportFps = 30,
                exportQuality = "NOT_A_QUALITY",
                durationMs = 0L,
                clipCount = 0,
            ),
            assets = emptyList(),
            clips = emptyList(),
            audioClips = emptyList(),
            textOverlays = emptyList(),
        )

        val loaded = stored.toDomain()

        assertEquals(ProjectAspect.LANDSCAPE_16_9, loaded.aspect)
        assertEquals(ExportResolution.FULL_HD_1080, loaded.exportSettings.resolution)
        assertEquals(ExportQuality.HIGH, loaded.exportSettings.quality)
        assertNull(loaded.thumbnailPath)
    }

    @Test
    fun legacyClipsKeepTheVersionOneFraming() {
        val entity = TestProjects.clip().toEntity("p", 0)
        val oldVideo = entity.copy(fillFrame = null)
        val oldPhoto = entity.copy(fillFrame = null, kind = MediaKind.IMAGE.name)

        assertEquals(false, oldVideo.toDomain().fillFrame)
        assertEquals(true, oldPhoto.toDomain().fillFrame)
    }

    @Test
    fun assetMapperKeepsLocalFileAndOrigin() {
        val asset = TestProjects.asset("local-asset").copy(
            localPath = "/data/user/0/com.cutedit.app/files/media/p/local.mp4",
            sizeBytes = 1_234L,
            originUri = "content://media/external/video/media/42",
        )

        val loaded = asset.toAssetEntity("p").toDomain()

        assertEquals(asset, loaded)
        assertEquals(MediaKind.VIDEO, loaded.kind)
        assertTrue(loaded.localPath!!.endsWith("local.mp4"))
    }
}
