package com.cutedit.app.data.repository

import android.content.ContentUris
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.cutedit.app.core.common.newId
import com.cutedit.app.data.media.MediaStorage
import com.cutedit.app.domain.model.DeviceMedia
import com.cutedit.app.domain.model.MediaAsset
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.MediaProbe
import com.cutedit.app.domain.repository.MediaRepository
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaRepositoryImpl(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : MediaRepository {

    override suspend fun queryVideos(limit: Int): List<DeviceMedia> = withContext(ioDispatcher) {
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
        )
        queryLibrary(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, projection, limit) { cursor ->
            DeviceMedia(
                id = cursor.getLong(0),
                uri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    cursor.getLong(0),
                ).toString(),
                displayName = cursor.getStringOrNull(1) ?: "Video",
                mimeType = cursor.getStringOrNull(2) ?: "video/*",
                durationMs = cursor.getLongOrZero(3),
                width = cursor.getIntOrZero(4),
                height = cursor.getIntOrZero(5),
                isVideo = true,
                dateAddedSeconds = cursor.getLongOrZero(7),
                sizeBytes = cursor.getLongOrZero(6),
                bucketName = cursor.getStringOrNull(8),
            )
        }
    }

    override suspend fun queryImages(limit: Int): List<DeviceMedia> = withContext(ioDispatcher) {
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
        )
        queryLibrary(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, limit) { cursor ->
            DeviceMedia(
                id = cursor.getLong(0),
                uri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    cursor.getLong(0),
                ).toString(),
                displayName = cursor.getStringOrNull(1) ?: "Photo",
                mimeType = cursor.getStringOrNull(2) ?: "image/*",
                durationMs = 0L,
                width = cursor.getIntOrZero(3),
                height = cursor.getIntOrZero(4),
                isVideo = false,
                dateAddedSeconds = cursor.getLongOrZero(6),
                sizeBytes = cursor.getLongOrZero(5),
                bucketName = cursor.getStringOrNull(7),
            )
        }
    }

    override suspend fun queryAudio(limit: Int): List<DeviceMedia> = withContext(ioDispatcher) {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        queryLibrary(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, limit) { cursor ->
            DeviceMedia(
                id = cursor.getLong(0),
                uri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    cursor.getLong(0),
                ).toString(),
                displayName = cursor.getStringOrNull(1) ?: "Audio",
                mimeType = cursor.getStringOrNull(2) ?: "audio/*",
                durationMs = cursor.getLongOrZero(3),
                width = 0,
                height = 0,
                isVideo = false,
                dateAddedSeconds = cursor.getLongOrZero(5),
                sizeBytes = cursor.getLongOrZero(4),
            )
        }
    }

    private fun queryLibrary(
        collection: Uri,
        projection: Array<String>,
        limit: Int,
        mapper: (android.database.Cursor) -> DeviceMedia,
    ): List<DeviceMedia> {
        val resolver = context.contentResolver
        val sort = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        return try {
            val cursor = resolver.query(collection, projection, null, null, sort) ?: return emptyList()
            cursor.use {
                val results = ArrayList<DeviceMedia>(minOf(limit, 256))
                while (it.moveToNext() && results.size < limit) {
                    runCatching { mapper(it) }.getOrNull()?.let(results::add)
                }
                results
            }
        } catch (security: SecurityException) {
            emptyList()
        } catch (error: Exception) {
            emptyList()
        }
    }

    override suspend fun probe(uri: Uri): MediaProbe? = withContext(ioDispatcher) {
        runCatching { probeInternal(uri) }.getOrNull()
    }

    private fun probeInternal(uri: Uri): MediaProbe? {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(uri) ?: uri.lastPathSegment ?: "Media"
        val resolverMime = resolver.getType(uri)
        val size = querySize(uri)

        if ((resolverMime ?: displayName).startsWithImage()) {
            val bounds = readImageBounds(uri) ?: return null
            return MediaProbe(
                displayName = displayName,
                mimeType = resolverMime ?: "image/*",
                durationMs = 0L,
                width = bounds.first,
                height = bounds.second,
                sizeBytes = size,
                kind = MediaKind.IMAGE,
            )
        }

        val retriever = MediaMetadataRetriever()
        return try {
            if (uri.scheme == "content") retriever.setDataSource(context, uri)
            else retriever.setDataSource(uri.path ?: return null)
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            if (!hasVideo && !hasAudio) return null
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            var width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            var height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) {
                val swap = width
                width = height
                height = swap
            }
            val mime = resolverMime
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?: if (hasVideo) "video/*" else "audio/*"
            MediaProbe(
                displayName = displayName,
                mimeType = mime,
                durationMs = duration,
                width = width,
                height = height,
                sizeBytes = size,
                kind = when {
                    mime.startsWith("audio/") -> MediaKind.AUDIO
                    mime.startsWith("image/") -> MediaKind.IMAGE
                    else -> MediaKind.VIDEO
                },
            )
        } catch (error: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    override suspend fun importVisualMedia(uri: Uri, projectId: String): Result<MediaAsset> =
        importMedia(uri, projectId, requireVideo = false)

    override suspend fun importAudio(uri: Uri, projectId: String): Result<MediaAsset> =
        importMedia(uri, projectId, requireAudio = true)

    override suspend fun importPackagedAudio(
        assetPath: String,
        displayName: String,
        projectId: String,
    ): Result<MediaAsset> = withContext(ioDispatcher) {
        val extension = assetPath.substringAfterLast('.', "m4a").lowercase()
            .takeIf { it in KNOWN_EXTENSIONS } ?: "m4a"
        val target = File(MediaStorage.projectMediaDir(context, projectId), "${newId()}.$extension")
        try {
            context.assets.open(assetPath).use { input ->
                target.outputStream().use { output -> input.copyTo(output, DEFAULT_BUFFER_SIZE) }
            }
            if (!target.exists() || target.length() == 0L) {
                target.delete()
                return@withContext Result.failure(IOException("This track could not be copied."))
            }
            val fileUri = Uri.fromFile(target)
            val verified = probe(fileUri)
            if (verified == null || verified.durationMs <= 0L) {
                target.delete()
                return@withContext Result.failure(IOException("This track could not be read."))
            }
            Result.success(
                MediaAsset(
                    id = newId(),
                    uri = fileUri.toString(),
                    displayName = displayName,
                    mimeType = verified.mimeType,
                    durationMs = verified.durationMs,
                    width = 0,
                    height = 0,
                    kind = MediaKind.AUDIO,
                    localPath = target.absolutePath,
                    sizeBytes = target.length(),
                    originUri = "asset:///$assetPath",
                ),
            )
        } catch (error: Exception) {
            target.delete()
            Result.failure(IOException("This track could not be added.", error))
        }
    }

    private suspend fun importMedia(
        uri: Uri,
        projectId: String,
        requireVideo: Boolean = false,
        requireAudio: Boolean = false,
    ): Result<MediaAsset> = withContext(ioDispatcher) {
        val probe = probe(uri) ?: return@withContext Result.failure(
            IOException("That file could not be read. It may be unsupported or unavailable."),
        )
        val allowed = when {
            requireAudio -> probe.kind == MediaKind.AUDIO
            requireVideo -> probe.kind == MediaKind.VIDEO
            else -> probe.kind == MediaKind.VIDEO || probe.kind == MediaKind.IMAGE
        }
        if (!allowed) {
            return@withContext Result.failure(
                IOException("This file type can't be used here. Choose a supported media file."),
            )
        }
        if (probe.kind != MediaKind.IMAGE && probe.durationMs <= 0L) {
            return@withContext Result.failure(
                IOException("This file has no readable duration. Try a different file."),
            )
        }

        val targetDir = MediaStorage.projectMediaDir(context, projectId)
        val extension = extensionFor(probe.mimeType, probe.displayName)
        val target = File(targetDir, "${newId()}.$extension")
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IOException("Could not open that file."))
            stream.use { input ->
                target.outputStream().use { output -> input.copyTo(output, DEFAULT_BUFFER_SIZE) }
            }
            if (!target.exists() || target.length() == 0L) {
                target.delete()
                return@withContext Result.failure(IOException("That file is empty or incomplete."))
            }
            val fileUri = Uri.fromFile(target)
            val verified = probe(fileUri)
            if (probe.kind == MediaKind.VIDEO && (verified == null || verified.durationMs <= 0L)) {
                target.delete()
                return@withContext Result.failure(
                    IOException("This video could not be decoded. It may use an unsupported codec."),
                )
            }
            val asset = MediaAsset(
                id = newId(),
                uri = fileUri.toString(),
                displayName = probe.displayName,
                mimeType = verified?.mimeType ?: probe.mimeType,
                durationMs = if (probe.kind == MediaKind.IMAGE) 0L else verified?.durationMs ?: probe.durationMs,
                width = verified?.width?.takeIf { it > 0 } ?: probe.width,
                height = verified?.height?.takeIf { it > 0 } ?: probe.height,
                kind = probe.kind,
                localPath = target.absolutePath,
                sizeBytes = target.length(),
                originUri = uri.toString(),
            )
            Result.success(asset)
        } catch (security: SecurityException) {
            target.delete()
            Result.failure(IOException("CutEdit no longer has access to that file."))
        } catch (error: Exception) {
            target.delete()
            Result.failure(IOException(error.message ?: "Could not import that file.", error))
        }
    }

    override fun fileExists(asset: MediaAsset): Boolean {
        val local = asset.localPath
        if (local != null) return File(local).exists()
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(Uri.parse(asset.uri), "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    override fun assetUri(asset: MediaAsset): Uri {
        val local = asset.localPath
        if (local != null && File(local).exists()) return Uri.fromFile(File(local))
        return Uri.parse(asset.uri)
    }

    private fun queryDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getStringOrNull(0) else null }
        }.getOrNull()
    }

    private fun querySize(uri: Uri): Long {
        if (uri.scheme == "file") return File(uri.path ?: return 0L).length()
        val fromColumns = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getLongOrZero(0) else 0L }
        }.getOrNull() ?: 0L
        if (fromColumns > 0) return fromColumns
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }.getOrDefault(0L)
    }

    private fun readImageBounds(uri: Uri): Pair<Int, Int>? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val stream = if (uri.scheme == "file") {
            File(uri.path ?: return null).inputStream()
        } else {
            context.contentResolver.openInputStream(uri) ?: return null
        }
        stream.use { BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        return options.outWidth to options.outHeight
    }

    private fun extensionFor(mimeType: String, displayName: String): String {
        val fromName = displayName.substringAfterLast('.', "").lowercase()
        if (fromName in KNOWN_EXTENSIONS) return fromName
        return when {
            mimeType.contains("mp4") -> "mp4"
            mimeType.contains("webm") -> "webm"
            mimeType.contains("3gp") -> "3gp"
            mimeType.contains("quicktime") -> "mov"
            mimeType.contains("matroska") -> "mkv"
            mimeType.contains("jpeg") -> "jpg"
            mimeType.contains("png") -> "png"
            mimeType.contains("webp") -> "webp"
            mimeType.contains("heic") -> "heic"
            mimeType.contains("mpeg") -> "mp3"
            mimeType.contains("wav") -> "wav"
            mimeType.contains("aac") -> "aac"
            mimeType.contains("ogg") -> "ogg"
            mimeType.contains("flac") -> "flac"
            mimeType.startsWith("video/") -> "mp4"
            mimeType.startsWith("image/") -> "jpg"
            else -> "mp3"
        }
    }

    private fun String.startsWithImage(): Boolean = startsWith("image/")

    private fun android.database.Cursor.getStringOrNull(index: Int): String? =
        if (isNull(index)) null else getString(index)

    private fun android.database.Cursor.getLongOrZero(index: Int): Long =
        if (isNull(index)) 0L else getLong(index)

    private fun android.database.Cursor.getIntOrZero(index: Int): Int =
        if (isNull(index)) 0 else getInt(index)

    private companion object {
        val KNOWN_EXTENSIONS = setOf(
            "mp4", "webm", "mkv", "mov", "3gp", "avi", "m4v",
            "jpg", "jpeg", "png", "webp", "heic", "heif",
            "mp3", "wav", "aac", "m4a", "ogg", "flac",
        )
    }
}
