package com.cutedit.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

    @Query(
        "SELECT id, name, updatedAt, thumbnailPath, durationMs, clipCount " +
            "FROM projects ORDER BY updatedAt DESC",
    )
    fun observeSummaries(): Flow<List<ProjectSummaryRow>>

    @Transaction
    @Query("SELECT * FROM projects WHERE id = :projectId")
    suspend fun getProject(projectId: String): ProjectWithContent?

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun projectCount(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProject(project: ProjectEntity)

    @Upsert
    suspend fun upsertProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProject(projectId: String)

    @Query("UPDATE projects SET name = :name, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun renameProject(projectId: String, name: String, updatedAt: Long)

    @Query("UPDATE projects SET thumbnailPath = :path WHERE id = :projectId")
    suspend fun updateThumbnail(projectId: String, path: String?)

    @Query("DELETE FROM assets WHERE projectId = :projectId")
    suspend fun deleteAssets(projectId: String)

    @Query("DELETE FROM clips WHERE projectId = :projectId")
    suspend fun deleteClips(projectId: String)

    @Query("DELETE FROM audio_clips WHERE projectId = :projectId")
    suspend fun deleteAudioClips(projectId: String)

    @Query("DELETE FROM text_overlays WHERE projectId = :projectId")
    suspend fun deleteTextOverlays(projectId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssets(assets: List<AssetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClips(clips: List<ClipEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudioClips(clips: List<AudioClipEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTextOverlays(overlays: List<TextOverlayEntity>)

    @Query("SELECT * FROM assets WHERE projectId = :projectId")
    suspend fun getAssets(projectId: String): List<AssetEntity>

    @Query("SELECT * FROM clips WHERE projectId = :projectId ORDER BY orderIndex ASC")
    suspend fun getClips(projectId: String): List<ClipEntity>

    @Query("SELECT * FROM audio_clips WHERE projectId = :projectId ORDER BY orderIndex ASC")
    suspend fun getAudioClips(projectId: String): List<AudioClipEntity>

    @Query("SELECT * FROM text_overlays WHERE projectId = :projectId ORDER BY startMs ASC")
    suspend fun getTextOverlays(projectId: String): List<TextOverlayEntity>

    /**
     * Persists a complete project snapshot atomically. Old rows are removed in the same
     * transaction so deleting a clip cannot leave orphaned rows.
     */
    @Transaction
    suspend fun saveSnapshot(
        project: ProjectEntity,
        assets: List<AssetEntity>,
        clips: List<ClipEntity>,
        audioClips: List<AudioClipEntity>,
        textOverlays: List<TextOverlayEntity>,
    ) {
        upsertProject(project)
        deleteClips(project.id)
        deleteAudioClips(project.id)
        deleteTextOverlays(project.id)
        deleteAssets(project.id)
        if (assets.isNotEmpty()) insertAssets(assets)
        if (clips.isNotEmpty()) insertClips(clips)
        if (audioClips.isNotEmpty()) insertAudioClips(audioClips)
        if (textOverlays.isNotEmpty()) insertTextOverlays(textOverlays)
    }
}

data class ProjectSummaryRow(
    val id: String,
    val name: String,
    val updatedAt: Long,
    val thumbnailPath: String?,
    val durationMs: Long,
    val clipCount: Int,
)
