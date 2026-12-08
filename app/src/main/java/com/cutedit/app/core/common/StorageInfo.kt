package com.cutedit.app.core.common

import android.content.Context
import android.os.StatFs
import java.io.File

/** Real device storage numbers, measured on the app's own directories. */
data class StorageSnapshot(
    val cacheBytes: Long = 0L,
    val mediaBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val totalBytes: Long = 0L,
)

fun readStorageSnapshot(context: Context): StorageSnapshot {
    val mediaDir = File(context.filesDir, "media")
    val stat = runCatching { StatFs(context.filesDir.absolutePath) }.getOrNull()
    return StorageSnapshot(
        cacheBytes = directorySize(context.cacheDir),
        mediaBytes = directorySize(mediaDir),
        freeBytes = stat?.availableBytes ?: 0L,
        totalBytes = stat?.totalBytes ?: 0L,
    )
}

/** Deletes only regenerable cache files; project media, thumbnails and exports are untouched. */
fun clearAppCache(context: Context): Long {
    val before = directorySize(context.cacheDir)
    context.cacheDir.listFiles()?.forEach { child ->
        runCatching { child.deleteRecursively() }
    }
    return (before - directorySize(context.cacheDir)).coerceAtLeast(0L)
}

fun directorySize(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    return runCatching {
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }.getOrDefault(0L)
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val megabytes = bytes / (1024.0 * 1024.0)
    return when {
        megabytes >= 1024.0 -> String.format(java.util.Locale.US, "%.1f GB", megabytes / 1024.0)
        megabytes >= 10.0 -> String.format(java.util.Locale.US, "%.0f MB", megabytes)
        else -> String.format(java.util.Locale.US, "%.1f MB", megabytes)
    }
}
