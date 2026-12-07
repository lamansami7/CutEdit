package com.cutedit.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import android.app.Application
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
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
import com.cutedit.app.feature.home.HomeRoute
import com.cutedit.app.feature.home.HomeViewModel
import com.cutedit.app.feature.media.MediaPickerRoute
import com.cutedit.app.feature.media.MediaPickerViewModel
import com.cutedit.app.feature.settings.SettingsRoute
import com.cutedit.app.feature.settings.SettingsViewModel

object Routes {
    const val HOME = "home"
    const val MEDIA = "media/new"
    const val ADD_MEDIA = "media/add/{projectId}"
    const val SETTINGS = "settings"
    const val EDITOR = "editor/{projectId}"
    const val EXPORT = "export/{projectId}"

    fun editor(projectId: String) = "editor/$projectId"
    fun export(projectId: String) = "export/$projectId"
    fun addMedia(projectId: String) = "media/add/$projectId"
}

@Composable
fun CutEditNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val context = LocalContext.current

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            val factory = remember(container) {
                viewModelFactory { HomeViewModel(container.projectRepository) }
            }
            val viewModel: HomeViewModel = viewModel(factory = factory)
            HomeRoute(
                viewModel = viewModel,
                onNewProject = { navController.navigate(Routes.MEDIA) },
                onOpenProject = { projectId -> navController.navigate(Routes.editor(projectId)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }

        composable(Routes.MEDIA) {
            val factory = remember(container) {
                viewModelFactory {
                    MediaPickerViewModel(
                        existingProjectId = null,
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
                onComplete = { projectId ->
                    navController.navigate(Routes.editor(projectId)) {
                        popUpTo(Routes.HOME) { inclusive = false }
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
            EditorRoute(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onExport = { navController.navigate(Routes.export(projectId)) },
                onAddMedia = { navController.navigate(Routes.addMedia(projectId)) },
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

        composable(Routes.SETTINGS) {
            val factory = remember(container) {
                viewModelFactory { SettingsViewModel(container.settingsRepository) }
            }
            val viewModel: SettingsViewModel = viewModel(factory = factory)
            SettingsRoute(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

private fun viewModelFactory(create: () -> ViewModel): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
    }
