package com.cutedit.app.domain.repository

import android.net.Uri
import com.cutedit.app.domain.model.AppSettings
import com.cutedit.app.domain.model.DeviceMedia
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.model.MediaAsset
import com.cutedit.app.domain.model.MediaProbe
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.ProjectSummary
import kotlinx.coroutines.flow.Flow

interface ProjectRepository {
    fun observeProjects(): Flow<List<ProjectSummary>>
    suspend fun getProject(projectId: String): Project?
    suspend fun createProject(project: Project)
    suspend fun saveProject(project: Project)
    suspend fun deleteProject(projectId: String)
    suspend fun renameProject(projectId: String, name: String)
    suspend fun updateThumbnail(projectId: String, thumbnailPath: String?)
    suspend fun duplicateProject(projectId: String): String?
    suspend fun projectCount(): Int
}

interface MediaRepository {
    suspend fun queryVideos(limit: Int = 400): List<DeviceMedia>
    suspend fun queryImages(limit: Int = 400): List<DeviceMedia>
    suspend fun queryAudio(limit: Int = 200): List<DeviceMedia>
    suspend fun probe(uri: Uri): MediaProbe?
    suspend fun importVisualMedia(uri: Uri, projectId: String): Result<MediaAsset>
    suspend fun importAudio(uri: Uri, projectId: String): Result<MediaAsset>

    /** Copies one of the audio files that ship in `assets/` into the project's own storage. */
    suspend fun importPackagedAudio(
        assetPath: String,
        displayName: String,
        projectId: String,
    ): Result<MediaAsset>

    fun fileExists(asset: MediaAsset): Boolean
    fun assetUri(asset: MediaAsset): Uri
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun update(transform: (AppSettings) -> AppSettings)
}

/** Best-effort thumbnail extraction from the first clip of a project. */
interface ThumbnailGenerator {
    suspend fun generate(project: Project): String?
}

/** Implemented over Media3 Transformer; see data/export. */
interface VideoExporter {
    suspend fun export(
        project: Project,
        outputPath: String,
        onProgress: (percent: Float) -> Unit,
    ): ExportOutcome

    fun cancel()
}

sealed interface ExportOutcome {
    data class Success(
        val filePath: String,
        val durationMs: Long,
        val sizeBytes: Long,
        val warnings: List<String> = emptyList(),
    ) : ExportOutcome

    data class Failure(val message: String, val cause: Throwable? = null) : ExportOutcome
    data object Cancelled : ExportOutcome
}

/** Resolves the human-readable ISO label for an export resolution. */
fun ExportResolution.describe(): String = label
