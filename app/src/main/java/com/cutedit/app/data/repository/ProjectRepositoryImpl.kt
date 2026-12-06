package com.cutedit.app.data.repository

import android.content.Context
import android.util.Log
import com.cutedit.app.core.common.newId
import com.cutedit.app.data.local.CutEditDatabase
import com.cutedit.app.data.local.ProjectDao
import com.cutedit.app.data.local.toAssetEntity
import com.cutedit.app.data.local.toDomain
import com.cutedit.app.data.local.toEntity
import com.cutedit.app.data.local.toSummaryDomain
import com.cutedit.app.data.media.MediaStorage
import com.cutedit.app.domain.model.MediaAsset
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.ProjectSummary
import com.cutedit.app.domain.model.VideoClip
import com.cutedit.app.domain.repository.ProjectRepository
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class ProjectRepositoryImpl(
    private val context: Context,
    private val dao: ProjectDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ProjectRepository {

    private val writeMutex = Mutex()

    override fun observeProjects(): Flow<List<ProjectSummary>> =
        dao.observeSummaries().map { rows -> rows.map { it.toSummaryDomain() } }

    override suspend fun getProject(projectId: String): Project? = withContext(ioDispatcher) {
        dao.getProject(projectId)?.toDomain()
    }

    override suspend fun createProject(project: Project) = withContext(ioDispatcher) {
        writeMutex.withLock {
            dao.saveSnapshot(
                project = project.toEntity(now = System.currentTimeMillis()),
                assets = project.assets.map { it.toAssetEntity(project.id) },
                clips = project.clips.mapIndexed { index, clip -> clip.toEntity(project.id, index) },
                audioClips = project.audioClips.mapIndexed { index, clip -> clip.toEntity(project.id, index) },
                textOverlays = project.textOverlays.map { it.toEntity(project.id) },
            )
        }
    }

    override suspend fun saveProject(project: Project) = withContext(ioDispatcher) {
        writeMutex.withLock {
            val now = System.currentTimeMillis()
            val entity = project.toEntity(now = now)
            dao.saveSnapshot(
                project = entity.copy(thumbnailPath = project.thumbnailPath ?: missingThumbnail(project)),
                assets = project.assets.map { it.toAssetEntity(project.id) },
                clips = project.clips.mapIndexed { index, clip -> clip.toEntity(project.id, index) },
                audioClips = project.audioClips.mapIndexed { index, clip -> clip.toEntity(project.id, index) },
                textOverlays = project.textOverlays.map { it.toEntity(project.id) },
            )
            // Keep imported media files even when a snapshot no longer references them: the undo
            // stack can restore deleted clips, and those clips must still find their media. Files
            // are removed together with the project in deleteProject().
        }
    }

    override suspend fun deleteProject(projectId: String) {
        withContext(ioDispatcher) {
            writeMutex.withLock {
                val thumbnail = dao.getProject(projectId)?.project?.thumbnailPath
                dao.deleteProject(projectId)
                MediaStorage.deleteProjectMedia(context, projectId)
                thumbnail?.let { path -> runCatching { File(path).delete() } }
            }
        }
    }

    override suspend fun renameProject(projectId: String, name: String) = withContext(ioDispatcher) {
        dao.renameProject(
            projectId = projectId,
            name = name.trim().take(60).ifBlank { "Untitled project" },
            updatedAt = System.currentTimeMillis(),
        )
    }

    override suspend fun updateThumbnail(projectId: String, thumbnailPath: String?) =
        withContext(ioDispatcher) {
            dao.updateThumbnail(projectId, thumbnailPath)
        }

    override suspend fun projectCount(): Int = withContext(ioDispatcher) { dao.projectCount() }

    override suspend fun duplicateProject(projectId: String): String? = withContext(ioDispatcher) {
        val original = getProject(projectId) ?: return@withContext null
        val now = System.currentTimeMillis()
        val newProjectId = newId()
        val copied = copyAssets(original, newProjectId)
        val assetIdMap = copied.associate { (sourceId, asset) -> sourceId to asset.id }
        val copiedAssets = copied.map { it.second }
        val copiedProject = original.copy(
            id = newProjectId,
            name = "${original.name} copy".take(60),
            createdAt = now,
            updatedAt = now,
            thumbnailPath = copyThumbnail(original.thumbnailPath, newProjectId),
            clips = original.clips.mapNotNull { clip ->
                assetIdMap[clip.assetId]?.let { copiedAssetId ->
                    clip.copy(id = newId(), assetId = copiedAssetId, transition = clip.transition)
                }
            },
            audioClips = original.audioClips.mapNotNull { clip ->
                assetIdMap[clip.assetId]?.let { copiedAssetId ->
                    clip.copy(id = newId(), assetId = copiedAssetId)
                }
            },
            textOverlays = original.textOverlays.map { it.copy(id = newId()) },
            assets = copiedAssets,
        )
        saveProject(copiedProject)
        newProjectId
    }

    /** Returns source-asset id to copied asset pairs so failed copies can never shift clip refs. */
    private fun copyAssets(project: Project, newProjectId: String): List<Pair<String, MediaAsset>> {
        val targetDir = MediaStorage.projectMediaDir(context, newProjectId)
        return project.assets.mapNotNull { asset ->
            runCatching {
                val source = asset.localPath?.let(::File)
                if (source != null && source.exists()) {
                    val target = File(targetDir, source.name)
                    source.copyTo(target, overwrite = false)
                    asset.copy(
                        id = newId(),
                        localPath = target.absolutePath,
                        uri = android.net.Uri.fromFile(target).toString(),
                    )
                } else {
                    // Keep content URI assets usable if the grant is still valid.
                    asset.copy(id = newId())
                }
            }.onFailure { Log.w("ProjectRepository", "Could not copy asset", it) }
                .getOrNull()
                ?.let { copied -> asset.id to copied }
        }
    }

    private fun copyThumbnail(path: String?, newProjectId: String): String? {
        val source = path?.let(::File) ?: return null
        if (!source.exists()) return null
        return runCatching {
            val target = File(MediaStorage.thumbnailsDir(context), "$newProjectId.jpg")
            source.copyTo(target, overwrite = true)
            target.absolutePath
        }.getOrNull()
    }

    private fun missingThumbnail(project: Project): String? =
        project.thumbnailPath?.takeIf { File(it).exists() }
}
