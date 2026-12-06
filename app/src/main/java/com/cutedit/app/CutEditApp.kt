package com.cutedit.app

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.cutedit.app.data.export.Media3VideoExporter
import com.cutedit.app.data.local.CutEditDatabase
import com.cutedit.app.data.repository.MediaRepositoryImpl
import com.cutedit.app.data.repository.ProjectRepositoryImpl
import com.cutedit.app.data.repository.SettingsRepositoryImpl
import com.cutedit.app.data.repository.ThumbnailGeneratorImpl
import com.cutedit.app.domain.repository.MediaRepository
import com.cutedit.app.domain.repository.ProjectRepository
import com.cutedit.app.domain.repository.SettingsRepository
import com.cutedit.app.domain.repository.ThumbnailGenerator
import com.cutedit.app.domain.repository.VideoExporter
import com.cutedit.app.domain.usecase.EditProjectUseCases

class CutEditApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
}

/** Small hand-rolled DI container: explicit, testable, and free of code generation. */
interface AppContainer {
    val projectRepository: ProjectRepository
    val mediaRepository: MediaRepository
    val settingsRepository: SettingsRepository
    val thumbnailGenerator: ThumbnailGenerator
    val videoExporter: VideoExporter
    val editUseCases: EditProjectUseCases
}

class DefaultAppContainer(private val context: Context) : AppContainer {

    private val database by lazy { CutEditDatabase.build(context) }

    override val projectRepository: ProjectRepository by lazy {
        ProjectRepositoryImpl(context, database.projectDao())
    }
    override val mediaRepository: MediaRepository by lazy { MediaRepositoryImpl(context) }
    override val settingsRepository: SettingsRepository by lazy { SettingsRepositoryImpl(context) }
    override val thumbnailGenerator: ThumbnailGenerator by lazy { ThumbnailGeneratorImpl(context) }
    override val videoExporter: VideoExporter by lazy { Media3VideoExporter(context) }
    override val editUseCases: EditProjectUseCases by lazy { EditProjectUseCases() }
}
