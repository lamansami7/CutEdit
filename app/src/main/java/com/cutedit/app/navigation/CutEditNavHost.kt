package com.cutedit.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.app.Application
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cutedit.app.AppContainer
import com.cutedit.app.feature.editor.EditorRoute
import com.cutedit.app.feature.editor.EditorViewModel
import com.cutedit.app.feature.export.ExportRoute
import com.cutedit.app.feature.export.ExportViewModel
import com.cutedit.app.feature.help.HelpRoute
import com.cutedit.app.feature.media.MediaPickerRoute
import com.cutedit.app.feature.media.MediaPickerViewModel
import com.cutedit.app.feature.music.MusicLibraryRoute
import com.cutedit.app.feature.shell.MainShell
import com.cutedit.app.feature.templates.TemplatePreviewRoute

object Routes {
    const val MAIN = "main"
    const val MEDIA = "media/new?template={template}&tab={tab}"
    const val ADD_MEDIA = "media/add/{projectId}"
    const val TEMPLATE_PREVIEW = "template/{templateId}"
    const val MUSIC = "music"
    const val HELP = "help"

    /** Saved-state key used to hand a chosen sound-library track back to the editor. */
    const val PICKED_MUSIC = "picked_music"
    const val EDITOR = "editor/{projectId}"
    const val EXPORT = "export/{projectId}"

    fun media(templateId: String? = null, tab: Int = 0) =
        "media/new?template=${templateId.orEmpty()}&tab=$tab"

    fun editor(projectId: String) = "editor/$projectId"
    fun export(projectId: String) = "export/$projectId"
    fun addMedia(projectId: String) = "media/add/$projectId"
    fun templatePreview(templateId: String) = "template/$templateId"
}

@Composable
fun CutEditNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val context = LocalContext.current

    NavHost(navController = navController, startDestination = Routes.MAIN) {
        composable(Routes.MAIN) {
            MainShell(
                container = container,
                onCreateProject = { initialTab -> navController.navigate(Routes.media(tab = initialTab)) },
                onPreviewTemplate = { templateId ->
                    navController.navigate(Routes.templatePreview(templateId))
                },
                onOpenProject = { projectId -> navController.navigate(Routes.editor(projectId)) },
                onOpenHelp = { navController.navigate(Routes.HELP) },
            )
        }

        composable(
            route = Routes.TEMPLATE_PREVIEW,
            arguments = listOf(navArgument("templateId") { type = NavType.StringType }),
        ) { entry ->
            TemplatePreviewRoute(
                templateId = entry.arguments?.getString("templateId").orEmpty(),
                onBack = { navController.popBackStack() },
                onUseTemplate = { templateId ->
                    navController.navigate(Routes.media(templateId = templateId))
                },
            )
        }

        composable(
            route = Routes.MEDIA,
            arguments = listOf(
                navArgument("template") { type = NavType.StringType; defaultValue = "" },
                navArgument("tab") { type = NavType.IntType; defaultValue = 0 },
            ),
        ) { entry ->
            val templateId = entry.arguments?.getString("template").orEmpty().ifBlank { null }
            val initialTab = entry.arguments?.getInt("tab") ?: 0
            val factory = remember(container, templateId, initialTab) {
                viewModelFactory {
                    MediaPickerViewModel(
                        existingProjectId = null,
                        projectRepository = container.projectRepository,
                        mediaRepository = container.mediaRepository,
                        settingsRepository = container.settingsRepository,
                        editUseCases = container.editUseCases,
                        templateId = templateId,
                        initialTab = initialTab,
                    )
                }
            }
            val viewModel: MediaPickerViewModel = viewModel(factory = factory)
            MediaPickerRoute(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onComplete = { projectId ->
                    navController.navigate(Routes.editor(projectId)) {
                        popUpTo(Routes.MAIN) { inclusive = false }
                    }
                },
            )
        }

        composable(
            route = Routes.ADD_MEDIA,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { entry ->
            val projectId = entry.arguments?.getString("projectId").orEmpty()
            val factory = remember(container, projectId) {
                viewModelFactory {
                    MediaPickerViewModel(
                        existingProjectId = projectId,
                        projectRepository = container.projectRepository,
                        mediaRepository = container.mediaRepository,
                        settingsRepository = container.settingsRepository,
                        editUseCases = container.editUseCases,
                    )
                }
            }
            val viewModel: MediaPickerViewModel = viewModel(factory = factory)
            MediaPickerRoute(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onComplete = {
                    navController.navigate(Routes.editor(projectId)) {
                        popUpTo(Routes.EDITOR) { inclusive = true }
                    }
                },
            )
        }

        composable(
            route = Routes.EDITOR,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { entry ->
            val projectId = entry.arguments?.getString("projectId").orEmpty()
            val factory = remember(container, projectId) {
                viewModelFactory {
                    EditorViewModel(
                        projectId = projectId,
                        application = context.applicationContext as Application,
                        projectRepository = container.projectRepository,
                        mediaRepository = container.mediaRepository,
                        settingsRepository = container.settingsRepository,
                        thumbnailGenerator = container.thumbnailGenerator,
                        editUseCases = container.editUseCases,
                    )
                }
            }
            val viewModel: EditorViewModel = viewModel(factory = factory)
            val pickedMusic by entry.savedStateHandle
                .getStateFlow<String?>(Routes.PICKED_MUSIC, null)
                .collectAsStateWithLifecycle()
            LaunchedEffect(pickedMusic) {
                val trackId = pickedMusic ?: return@LaunchedEffect
                entry.savedStateHandle[Routes.PICKED_MUSIC] = null
                viewModel.addLibraryTrack(trackId)
            }
            EditorRoute(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onExport = { navController.navigate(Routes.export(projectId)) },
                onAddMedia = { navController.navigate(Routes.addMedia(projectId)) },
                onOpenMusicLibrary = { navController.navigate(Routes.MUSIC) },
            )
        }

        composable(Routes.MUSIC) {
            // A fast double-tap on Add would otherwise pop the library and then the editor.
            var closing by remember { mutableStateOf(false) }
            MusicLibraryRoute(
                onBack = { navController.popBackStack() },
                onAddTrack = { track ->
                    if (!closing) {
                        closing = true
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set(Routes.PICKED_MUSIC, track.id)
                        navController.popBackStack()
                    }
                },
            )
        }

        composable(
            route = Routes.EXPORT,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { entry ->
            val projectId = entry.arguments?.getString("projectId").orEmpty()
            val factory = remember(container, projectId) {
                viewModelFactory {
                    ExportViewModel(
                        projectId = projectId,
                        application = context.applicationContext as Application,
                        projectRepository = container.projectRepository,
                        videoExporter = container.videoExporter,
                    )
                }
            }
            val viewModel: ExportViewModel = viewModel(factory = factory)
            ExportRoute(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.HELP) {
            HelpRoute(onBack = { navController.popBackStack() })
        }
    }
}

private fun viewModelFactory(create: () -> ViewModel): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
    }
