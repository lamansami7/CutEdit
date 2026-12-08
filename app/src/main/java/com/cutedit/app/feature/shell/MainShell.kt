package com.cutedit.app.feature.shell

import androidx.activity.compose.BackHandler
import android.app.Application
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cutedit.app.AppContainer
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.Hairline
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.InkElevated
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SignalDeep
import com.cutedit.app.core.designsystem.SignalSoft
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.feature.home.HomeRoute
import com.cutedit.app.feature.home.HomeViewModel
import com.cutedit.app.feature.projects.ProjectsRoute
import com.cutedit.app.feature.settings.SettingsRoute
import com.cutedit.app.feature.settings.SettingsViewModel
import com.cutedit.app.feature.templates.TemplatesRoute

enum class MainTab(val label: String, val icon: ImageVector?) {
    HOME("Home", null),
    TEMPLATES("Templates", CutIcons.AutoAwesome),
    PROJECTS("Projects", CutIcons.Folder),
    SETTINGS("Settings", Icons.Filled.Settings),
}

/**
 * The app shell. Four destinations plus a prominent Create action, mirroring the
 * product structure in the build brief without copying another editor's chrome.
 */
@Composable
fun MainShell(
    container: AppContainer,
    onCreateProject: (initialTab: Int) -> Unit,
    onPreviewTemplate: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenHelp: () -> Unit,
) {
    var tabName by rememberSaveable { mutableStateOf(MainTab.HOME.name) }
    var projectsSearchRequest by rememberSaveable { mutableStateOf(0) }
    val tab = MainTab.entries.firstOrNull { it.name == tabName } ?: MainTab.HOME
    val context = LocalContext.current

    // Bottom navigation convention: Back from a secondary tab returns Home; only Home exits.
    BackHandler(enabled = tab != MainTab.HOME) { tabName = MainTab.HOME.name }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 28 }) togetherWith
                        (fadeOut(tween(120)) + slideOutVertically(tween(160)) { -it / 28 })
                },
                label = "mainTab",
            ) { currentTab ->
                when (currentTab) {
                MainTab.HOME -> {
                    val factory = remember(container) {
                        shellFactory { HomeViewModel(container.projectRepository) }
                    }
                    val homeViewModel: HomeViewModel = viewModel(key = "home", factory = factory)
                    HomeRoute(
                        viewModel = homeViewModel,
                        onNewProject = onCreateProject,
                        onPreviewTemplate = onPreviewTemplate,
                        onOpenProject = onOpenProject,
                        onOpenProjects = { tabName = MainTab.PROJECTS.name },
                        onSearchProjects = {
                            tabName = MainTab.PROJECTS.name
                            projectsSearchRequest++
                        },
                        onOpenTemplates = { tabName = MainTab.TEMPLATES.name },
                        onOpenSettings = { tabName = MainTab.SETTINGS.name },
                    )
                }

                MainTab.TEMPLATES -> TemplatesRoute(onPreviewTemplate = onPreviewTemplate)

                MainTab.PROJECTS -> {
                    val factory = remember(container) {
                        shellFactory { HomeViewModel(container.projectRepository) }
                    }
                    val projectsViewModel: HomeViewModel = viewModel(key = "projects", factory = factory)
                    ProjectsRoute(
                        viewModel = projectsViewModel,
                        onOpenProject = onOpenProject,
                        onNewProject = { onCreateProject(0) },
                        searchFocusRequest = projectsSearchRequest,
                        onSearchFocusHandled = { projectsSearchRequest = 0 },
                    )
                }

                MainTab.SETTINGS -> {
                    val factory = remember(container) {
                        shellFactory {
                            SettingsViewModel(
                                settingsRepository = container.settingsRepository,
                                application = context.applicationContext as Application,
                            )
                        }
                    }
                    val settingsViewModel: SettingsViewModel = viewModel(key = "settings", factory = factory)
                    SettingsRoute(
                        viewModel = settingsViewModel,
                        onBack = null,
                        onOpenHelp = onOpenHelp,
                    )
                }
                }
            }
        }
        CutEditBottomBar(
            selected = tab,
            onSelect = { tabName = it.name },
            onCreate = { onCreateProject(0) },
        )
    }
}

@Composable
fun CutEditBottomBar(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    onCreate: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().background(InkElevated)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Hairline, Color.Transparent),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(62.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarItem(MainTab.HOME, selected == MainTab.HOME, { onSelect(MainTab.HOME) }, icon = CutIcons.Movie)
            BarItem(MainTab.TEMPLATES, selected == MainTab.TEMPLATES, { onSelect(MainTab.TEMPLATES) })
            CreateBarAction(onCreate)
            BarItem(MainTab.PROJECTS, selected == MainTab.PROJECTS, { onSelect(MainTab.PROJECTS) })
            BarItem(MainTab.SETTINGS, selected == MainTab.SETTINGS, { onSelect(MainTab.SETTINGS) })
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BarItem(
    tab: MainTab,
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = tab.icon,
) {
    val tint by animateColorAsState(
        targetValue = if (selected) Signal else TextTertiary,
        label = "barTint",
    )
    val pill by animateColorAsState(
        targetValue = if (selected) SignalSoft else Color.Transparent,
        label = "barPill",
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxSize()
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 46.dp, height = 26.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(pill),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Text(
            tab.label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = tint,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.CreateBarAction(onCreate: () -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxSize()
            .selectable(selected = false, onClick = onCreate, role = Role.Button)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 34.dp)
                .shadow(14.dp, RoundedCornerShape(12.dp), ambientColor = Signal, spotColor = Signal)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF5CF5FF), Signal, SignalDeep)))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(21.dp),
            )
        }
        Text(
            "Create",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = Signal,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

private fun shellFactory(create: () -> ViewModel): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
    }
