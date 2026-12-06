package com.cutedit.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.cutedit.app.data.media.MediaStorage
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.repository.ThumbnailGenerator
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ThumbnailGeneratorImpl(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ThumbnailGenerator {

    override suspend fun generate(project: Project): String? = withContext(ioDispatcher) {
        val clip = project.clips.firstOrNull() ?: return@withContext null
        val asset = project.asset(clip.assetId) ?: return@withContext null
        val bitmap = runCatching {
            if (asset.kind == MediaKind.IMAGE) decodeScaledImage(asset.localPath ?: asset.uri)
            else decodeVideoFrame(asset.localPath ?: asset.uri, clip.trimStartMs)
        }.onFailure { Log.w(TAG, "Thumbnail extraction failed", it) }.getOrNull()
            ?: return@withContext null

        val target = File(MediaStorage.thumbnailsDir(context), "${project.id}.jpg")
        val scaled = scaleToTarget(bitmap)
        runCatching {
            FileOutputStream(target).use { output ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, output)
            }
        }.onFailure { Log.w(TAG, "Thumbnail write failed", it) }.getOrNull()
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
        target.absolutePath
    }

    private fun decodeVideoFrame(path: String, positionMs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            if (path.startsWith("content://")) retriever.setDataSource(context, Uri.parse(path))
            else retriever.setDataSource(path)
            retriever.getFrameAtTime(
                positionMs * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeScaledImage(path: String): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (path.startsWith("content://")) {
            context.contentResolver.openInputStream(Uri.parse(path))?.use {
                BitmapFactory.decodeStream(it, null, options)
            }
        } else {
            BitmapFactory.decodeFile(path, options)
        }
        val sample = calculateSampleSize(options.outWidth, options.outHeight, 960)
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sample }
        return if (path.startsWith("content://")) {
            context.contentResolver.openInputStream(Uri.parse(path))?.use {
                BitmapFactory.decodeStream(it, null, decodeOptions)
            }
        } else {
            BitmapFactory.decodeFile(path, decodeOptions)
        }
    }

    private fun calculateSampleSize(width: Int, height: Int, target: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= target && h / 2 >= target) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }

    private fun scaleToTarget(bitmap: Bitmap): Bitmap {
        val targetWidth = 720
        if (bitmap.width <= targetWidth) return bitmap
        val ratio = targetWidth.toFloat() / bitmap.width
        return Bitmap.createScaledBitmap(
            bitmap,
            targetWidth,
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    private companion object {
        const val TAG = "ThumbnailGenerator"
    }
}
