package com.cutedit.app.data.media

import android.content.Context
import java.io.File

/** All media owned by CutEdit lives under files/media/<projectId>/. */
object MediaStorage {
    fun projectMediaDir(context: Context, projectId: String): File =
        File(context.filesDir, "media/$projectId").apply { mkdirs() }

    fun thumbnailsDir(context: Context): File =
        File(context.filesDir, "thumbnails").apply { mkdirs() }

    fun exportsDir(context: Context): File =
        File(context.filesDir, "exports").apply { mkdirs() }

    fun deleteProjectMedia(context: Context, projectId: String) {
        runCatching { projectMediaDir(context, projectId).deleteRecursively() }
        runCatching { File(thumbnailsDir(context), "$projectId.jpg").delete() }
    }
}
