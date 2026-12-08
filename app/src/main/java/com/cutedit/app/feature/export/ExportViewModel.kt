package com.cutedit.app.feature.export

import android.content.ContentValues
import android.app.Application
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cutedit.app.domain.model.ExportQuality
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.model.ExportSettings
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.repository.ExportOutcome
import com.cutedit.app.domain.repository.ProjectRepository
import com.cutedit.app.domain.repository.VideoExporter
import com.cutedit.app.domain.timeline.TimelineCalculator
import com.cutedit.app.core.export.ExportForegroundService
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ExportResultUi(
    val shareUri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val warnings: List<String>,
    val addedToGallery: Boolean,
)

data class ExportUiState(
    val isLoading: Boolean = true,
    val project: Project? = null,
    val settings: ExportSettings = ExportSettings(),
    val isExporting: Boolean = false,
    val progress: Float = 0f,
    val status: String = "",
    val result: ExportResultUi? = null,
    val error: String? = null,
    val settingsSaveError: String? = null,
    val freeBytes: Long = 0L,
) {
    val canExport: Boolean get() = !isLoading && !isExporting && project?.clips?.isNotEmpty() == true
}

class ExportViewModel(
    private val projectId: String,
    private val application: Application,
    private val projectRepository: ProjectRepository,
    private val videoExporter: VideoExporter,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    private val project: Project? get() = _uiState.value.project

    init {
        loadProject()
    }

    private fun loadProject() {
        viewModelScope.launch {
            val loaded = runCatching { projectRepository.getProject(projectId) }.getOrNull()
            if (loaded == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "This project could not be loaded. Go back and try opening it again.",
                    )
                }
                return@launch
            }
            val freeBytes = withContext(Dispatchers.IO) {
                runCatching { StatFs(application.filesDir.absolutePath).availableBytes }.getOrDefault(0L)
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    project = loaded,
                    settings = loaded.exportSettings,
                    freeBytes = freeBytes,
                )
            }
        }
    }

    fun setResolution(resolution: ExportResolution) = updateSettings(
        _uiState.value.settings.copy(resolution = resolution),
    )

    fun setFps(fps: Int) = updateSettings(_uiState.value.settings.copy(fps = if (fps >= 60) 60 else 30))

    fun setQuality(quality: ExportQuality) = updateSettings(
        _uiState.value.settings.copy(quality = quality),
    )

    private fun updateSettings(settings: ExportSettings) {
        if (_uiState.value.isExporting) return
        val current = project ?: return
        val updated = current.copy(exportSettings = settings)
        _uiState.update { it.copy(settings = settings, project = updated, settingsSaveError = null) }
        viewModelScope.launch {
            val result = runCatching { projectRepository.saveProject(updated) }
            if (result.isFailure) {
                _uiState.update {
                    it.copy(settingsSaveError = "Export settings could not be saved; the export will still use them.")
                }
            }
        }
    }

    fun startExport() {
        if (_uiState.value.isExporting) return
        val current = project ?: return
        if (current.clips.isEmpty()) {
            _uiState.update { it.copy(error = "Add at least one clip before exporting.") }
            return
        }
        val withSettings = current.copy(exportSettings = _uiState.value.settings)
        val estimate = estimateBytes(withSettings, withSettings.exportSettings)
        val free = _uiState.value.freeBytes
        if (free > 0L && estimate > free - STORAGE_HEADROOM_BYTES) {
            _uiState.update {
                it.copy(
                    error = "Not enough free storage. This export needs about " +
                        "${estimate / (1024 * 1024)} MB and the device has ${free / (1024 * 1024)} MB free. " +
                        "Free some space and try again.",
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                project = withSettings,
                isExporting = true,
                progress = 0f,
                status = "Preparing export…",
                result = null,
                error = null,
            )
        }
        viewModelScope.launch {
            ExportForegroundService.start(application, withSettings.name)
            var lastNotifiedPercent = -1
            try {
            runCatching { projectRepository.saveProject(withSettings) }
            val directory = outputDirectory()
            val safeName = withSettings.name
                .replace(Regex("[^A-Za-z0-9 _-]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "CutEdit" }
                .take(40)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(directory, "${safeName}_$stamp.mp4")
            val outcome = try {
                videoExporter.export(withSettings, file.absolutePath) { progress ->
                    val clamped = progress.coerceIn(0f, 1f)
                    _uiState.update {
                        it.copy(
                            progress = clamped,
                            status = statusFor(clamped),
                        )
                    }
                    val percent = (clamped * 100).toInt()
                    if (percent >= lastNotifiedPercent + 5 || clamped >= 1f) {
                        lastNotifiedPercent = percent
                        ExportForegroundService.update(application, withSettings.name, percent)
                    }
                }
            } catch (error: Exception) {
                ExportOutcome.Failure(
                    "The export stopped unexpectedly: ${error.message ?: "unknown error"}",
                    error,
                )
            }

            when (outcome) {
                is ExportOutcome.Success -> {
                    val exported = File(outcome.filePath)
                    if (!exported.exists() || exported.length() <= 0L) {
                        _uiState.update {
                            it.copy(
                                isExporting = false,
                                progress = 0f,
                                status = "Export failed",
                                error = "The export finished but the file is empty. Check available storage and try again.",
                            )
                        }
                        return@launch
                    }
                    val exportedSize = exported.length()
                    val published = publishToGallery(exported)
                    if (published.uri != null) {
                        // Gallery now owns a copy; don't keep a second large file in app storage.
                        runCatching { exported.delete() }
                    }
                    val shareUri = published.uri ?: runCatching {
                        FileProvider.getUriForFile(
                            application,
                            "${application.packageName}.fileprovider",
                            exported,
                        )
                    }.getOrNull()
                    if (shareUri == null) {
                        _uiState.update {
                            it.copy(
                                isExporting = false,
                                status = "Export failed",
                                error = "The video was encoded, but CutEdit could not open it for sharing. " +
                                    "The file is at ${exported.absolutePath}.",
                            )
                        }
                        return@launch
                    }
                    val warnings = buildList {
                        addAll(outcome.warnings)
                        if (published.error != null) add(published.error)
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                            add("On Android 8–9 the file stays in CutEdit's app storage. Use Share to send it to Gallery or another app.")
                        }
                    }
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            progress = 1f,
                            status = "Export complete",
                            result = ExportResultUi(
                                shareUri = shareUri,
                                displayName = exported.name,
                                sizeBytes = exportedSize,
                                durationMs = outcome.durationMs,
                                warnings = warnings,
                                addedToGallery = published.uri != null,
                            ),
                            error = null,
                        )
                    }
                }
                is ExportOutcome.Failure -> {
                    Log.w(TAG, "Export failed", outcome.cause)
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            progress = 0f,
                            status = "Export failed",
                            error = outcome.message,
                        )
                    }
                }
                ExportOutcome.Cancelled -> {
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            progress = 0f,
                            status = "Export cancelled",
                            error = null,
                        )
                    }
                }
            }
            } finally {
                ExportForegroundService.stop(application)
            }
        }
    }

    fun cancelExport() {
        if (!_uiState.value.isExporting) return
        _uiState.update { it.copy(status = "Cancelling…") }
        videoExporter.cancel()
    }

    fun dismissError() = _uiState.update { it.copy(error = null) }

    fun exportAgain() = _uiState.update {
        it.copy(result = null, progress = 0f, status = "", error = null)
    }

    fun dismissSettingsError() = _uiState.update { it.copy(settingsSaveError = null) }

    private fun outputDirectory(): File {
        val root = application.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: application.filesDir
        return File(root, "CutEdit").apply { mkdirs() }
    }

    private data class GalleryResult(val uri: Uri?, val error: String?)

    private suspend fun publishToGallery(file: File): GalleryResult = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext GalleryResult(null, null)
        }
        val resolver = application.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/CutEdit")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = runCatching { resolver.insert(collection, values) }.getOrNull()
        if (uri == null) {
            return@withContext GalleryResult(
                null,
                "Could not add the video to Gallery. It is still available with Share.",
            )
        }
        runCatching {
            resolver.openOutputStream(uri)?.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            } ?: error("No output stream")
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }.fold(
            onSuccess = { GalleryResult(uri, null) },
            onFailure = { error ->
                runCatching { resolver.delete(uri, null, null) }
                Log.w(TAG, "Could not publish export to Gallery", error)
                GalleryResult(
                    null,
                    "The video could not be added to Gallery. Use Share to keep a copy.",
                )
            },
        )
    }

    override fun onCleared() {
        if (_uiState.value.isExporting) videoExporter.cancel()
        ExportForegroundService.stop(application)
        super.onCleared()
    }

    private fun statusFor(progress: Float): String = when {
        progress <= 0.01f -> "Preparing media…"
        // The animated counter and bar own the number; keeping it out of the label
        // stops the two readings from disagreeing while the bar catches up.
        progress < 0.9f -> "Encoding video…"
        progress < 0.999f -> "Writing the final file…"
        else -> "Finishing up…"
    }

    fun estimateBytes(): Long {
        val current = project ?: return 0L
        return estimateBytes(current, _uiState.value.settings)
    }

    private fun estimateBytes(project: Project, settings: ExportSettings): Long {
        val durationMs = TimelineCalculator.totalDurationMs(project)
        if (durationMs <= 0L) return 0L
        val videoBitrate = settings.bitrate(project.aspect)
        val audioBitrate = 128_000L
        return (videoBitrate + audioBitrate) * durationMs / 8_000L
    }

    private companion object {
        const val TAG = "ExportViewModel"

        /** Leave room for the container footer and for Gallery's copy during publish. */
        const val STORAGE_HEADROOM_BYTES = 16L * 1024L * 1024L
    }
}
