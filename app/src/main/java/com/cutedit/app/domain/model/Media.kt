package com.cutedit.app.domain.model

/** What a media asset can be used for. */
enum class MediaKind { VIDEO, IMAGE, AUDIO }

/**
 * A media asset that has been imported into a project.
 *
 * [uri] always points at app-owned storage (or a persisted content URI), so a project keeps
 * working after the original picker permission expires. [originUri] is kept only for display.
 */
data class MediaAsset(
    val id: String,
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val kind: MediaKind,
    val localPath: String? = null,
    val sizeBytes: Long = 0L,
    val originUri: String? = null,
) {
    val isVertical: Boolean get() = height > width
}

/** A device media row shown in the picker. */
data class DeviceMedia(
    val id: Long,
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val isVideo: Boolean,
    val dateAddedSeconds: Long,
    val sizeBytes: Long,
    val bucketName: String? = null,
)

/** Result of probing a media URI with the platform metadata retriever. */
data class MediaProbe(
    val displayName: String,
    val mimeType: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val kind: MediaKind,
)
