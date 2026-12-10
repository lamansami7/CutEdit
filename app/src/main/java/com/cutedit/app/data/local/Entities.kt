package com.cutedit.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val aspect: String,
    val thumbnailPath: String?,
    val exportResolution: String,
    val exportFps: Int,
    val exportQuality: String,
    val durationMs: Long,
    val clipCount: Int,
)

@Entity(
    tableName = "assets",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId")],
)
data class AssetEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val kind: String,
    val localPath: String?,
    val sizeBytes: Long,
    val originUri: String?,
)

@Entity(
    tableName = "clips",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId")],
)
data class ClipEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val assetId: String,
    val kind: String,
    val orderIndex: Int,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val speed: Float,
    val volume: Float,
    val isMuted: Boolean,
    val filter: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val rotationDegrees: Int,
    val cropLeft: Float,
    val cropTop: Float,
    val cropRight: Float,
    val cropBottom: Float,
    val transitionType: String,
    val transitionDurationMs: Long,
    @ColumnInfo(defaultValue = "1.0") val filterIntensity: Float,
    /** Null for projects saved before canvas modes existed: photos stay cropped, videos stay fitted. */
    val fillFrame: Boolean?,
    @ColumnInfo(defaultValue = "0") val audioFadeInMs: Long,
    @ColumnInfo(defaultValue = "0") val audioFadeOutMs: Long,
)

@Entity(
    tableName = "audio_clips",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId")],
)
data class AudioClipEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val assetId: String,
    val orderIndex: Int,
    val timelineStartMs: Long,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val volume: Float,
    val fadeInMs: Long,
    val fadeOutMs: Long,
    val isMuted: Boolean,
)

@Entity(
    tableName = "text_overlays",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId")],
)
data class TextOverlayEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val font: String,
    val fontSizeFraction: Float,
    val colorArgb: Int,
    val backgroundColorArgb: Int,
    val backgroundEnabled: Boolean,
    val align: String,
    val xFraction: Float,
    val yFraction: Float,
    @ColumnInfo(defaultValue = "0") val outlineEnabled: Boolean,
    @ColumnInfo(defaultValue = "-15724524") val outlineColorArgb: Int,
)
