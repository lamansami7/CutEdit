package com.cutedit.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cutedit.app.data.local.CutEditDatabase
import com.cutedit.app.domain.model.AudioClip
import com.cutedit.app.domain.model.ExportQuality
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.model.ExportSettings
import com.cutedit.app.domain.model.FilterPreset
import com.cutedit.app.domain.model.MediaAsset
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.OverlayFont
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.ProjectAspect
import com.cutedit.app.domain.model.TextOverlay
import com.cutedit.app.domain.model.Transition
import com.cutedit.app.domain.model.TransitionType
import com.cutedit.app.domain.model.VideoClip
import com.cutedit.app.domain.timeline.TimelineCalculator
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProjectRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: CutEditDatabase
    private lateinit var repository: ProjectRepositoryImpl

    private val projectId = "repo-project"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, CutEditDatabase::class.java)
            .build()
        repository = ProjectRepositoryImpl(context, database.projectDao())
    }

    @After
    fun tearDown() {
        database.close()
    }


    @Test
    fun saveAndLoadRoundTripsTheWholeProject() = runBlocking {
        val videoFile = File(context.filesDir, "repo-video.mp4").apply { writeText("video") }
        val audioFile = File(context.filesDir, "repo-audio.m4a").apply { writeText("audio") }
        val project = project(
            assets = listOf(
                asset("video", MediaKind.VIDEO, 6_000L, videoFile),
                asset("audio", MediaKind.AUDIO, 4_000L, audioFile),
            ),
        )

        repository.createProject(project)
        val loaded = repository.getProject(projectId)

        assertNotNull(loaded)
        loaded!!
        assertEquals(project.name, loaded.name)
        assertEquals(ProjectAspect.PORTRAIT_9_16, loaded.aspect)
        assertEquals(project.clips, loaded.clips)
        assertEquals(project.audioClips, loaded.audioClips)
        assertEquals(project.textOverlays, loaded.textOverlays)
        assertEquals(project.exportSettings, loaded.exportSettings)
        assertEquals(project.assets.size, loaded.assets.size)
        assertEquals(MediaKind.VIDEO, loaded.asset("video")?.kind)
        assertEquals(6_000L, loaded.asset("video")?.durationMs)
        assertEquals(TimelineCalculator.totalDurationMs(project), TimelineCalculator.totalDurationMs(loaded))
    }

    @Test
    fun saveReplacesTheSnapshotAndKeepsUnusedFilesForUndo() = runBlocking {
        val firstFile = File(context.filesDir, "first.mp4").apply { writeText("first") }
        val secondFile = File(context.filesDir, "second.mp4").apply { writeText("second") }
        val firstAsset = asset("first", MediaKind.VIDEO, 4_000L, firstFile)
        val secondAsset = asset("second", MediaKind.VIDEO, 4_000L, secondFile)
        val initial = project(assets = listOf(firstAsset, secondAsset)).let { p ->
            p.copy(clips = p.clips.map { it.copy(assetId = "first") })
        }
        repository.createProject(initial)

        val updated = initial.copy(
            name = "Renamed snapshot",
            clips = initial.clips.map { it.copy(assetId = "second") },
            assets = listOf(secondAsset),
        )
        repository.saveProject(updated)

        val loaded = repository.getProject(projectId)
        assertEquals("Renamed snapshot", loaded?.name)
        assertEquals(listOf("second"), loaded?.assets?.map { it.id })
        // The database drops the unreferenced asset, but its file must survive so Undo can restore
        // a clip that still points at it.
        assertTrue(firstFile.exists())
        assertTrue(secondFile.exists())
    }

    @Test
    fun summariesAndRenameReflectSavedState() = runBlocking {
        repository.createProject(project())
        val summaries = repository.observeProjects().first()

        assertEquals(1, summaries.size)
        assertEquals("Repository project", summaries.single().name)

        repository.renameProject(projectId, "A new name")
        val renamed = repository.getProject(projectId)
        assertEquals("A new name", renamed?.name)
        assertTrue((renamed?.updatedAt ?: 0L) > 2_000L)
        assertEquals(1, repository.projectCount())
    }

    @Test
    fun deleteRemovesTheProject() = runBlocking {
        repository.createProject(project())
        repository.deleteProject(projectId)

        assertNull(repository.getProject(projectId))
        assertEquals(0, repository.projectCount())
        assertTrue(repository.observeProjects().first().isEmpty())
    }

    private fun project(
        assets: List<MediaAsset> = listOf(asset("video", MediaKind.VIDEO, 6_000L, null)),
    ): Project {
        val visualAssetId = assets.firstOrNull { it.kind == MediaKind.VIDEO }?.id ?: "video"
        val hasAudioAsset = assets.any { it.kind == MediaKind.AUDIO }
        val clip = VideoClip(
            id = "clip",
            assetId = visualAssetId,
            kind = MediaKind.VIDEO,
            trimStartMs = 500L,
            trimEndMs = 4_500L,
            speed = 1.5f,
            volume = 0.65f,
            filter = FilterPreset.WARM,
            brightness = 0.1f,
            contrast = -0.05f,
            rotationDegrees = 90,
            cropLeft = 0.05f,
            transition = Transition(TransitionType.FADE, 300L),
        )
        return Project(
            id = projectId,
            name = "Repository project",
            createdAt = 1_000L,
            updatedAt = 2_000L,
            aspect = ProjectAspect.PORTRAIT_9_16,
            clips = listOf(clip),
            assets = assets,
            audioClips = if (hasAudioAsset) {
                listOf(
                    AudioClip(
                        id = "audio-clip",
                        assetId = "audio",
                        timelineStartMs = 1_000L,
                        trimStartMs = 250L,
                        trimEndMs = 3_250L,
                        volume = 0.8f,
                        fadeInMs = 300L,
                        fadeOutMs = 400L,
                    ),
                )
            } else {
                emptyList()
            },
            textOverlays = listOf(
                TextOverlay(
                    id = "overlay",
                    text = "Round trip",
                    startMs = 500L,
                    endMs = 2_500L,
                    font = OverlayFont.SERIF,
                    fontSizeFraction = 0.1f,
                    colorArgb = 0xFFFFC857.toInt(),
                    backgroundEnabled = true,
                    xFraction = 0.4f,
                    yFraction = 0.6f,
                ),
            ),
            exportSettings = ExportSettings(
                resolution = ExportResolution.HD_720,
                fps = 60,
                quality = ExportQuality.MAXIMUM,
            ),
        )
    }

    private fun asset(
        id: String,
        kind: MediaKind,
        durationMs: Long,
        file: File?,
    ) = MediaAsset(
        id = id,
        uri = file?.toURI()?.toString() ?: "content://test/$id",
        displayName = "$id.mp4",
        mimeType = if (kind == MediaKind.AUDIO) "audio/mp4" else "video/mp4",
        durationMs = durationMs,
        width = 1080,
        height = 1920,
        kind = kind,
        localPath = file?.absolutePath,
        sizeBytes = file?.length() ?: 0L,
    )
}
