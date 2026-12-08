package com.cutedit.app.feature.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cutedit.app.core.designsystem.CutEditTheme
import com.cutedit.app.domain.model.ProjectSummary
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun emptyStateOffersAWorkingNewProjectButton() {
        var newProjectClicks = 0
        compose.setContent {
            CutEditTheme {
                HomeScreen(
                    state = HomeUiState(isLoading = false),
                    onNewProject = { newProjectClicks++ },
                    onPreviewTemplate = {},
                    onOpenProject = {},
                    onOpenProjects = {},
                    onSearchProjects = {},
                    onOpenTemplates = {},
                    onOpenSettings = {},
                    onRequestRename = {},
                    onRequestDelete = {},
                    onConfirmRename = {},
                    onConfirmDelete = {},
                    onDuplicate = {},
                    onDismissDialogs = {},
                    onDismissError = {},
                )
            }
        }

        compose.onNodeWithTag("new_project_button").assertIsDisplayed().performClick()

        compose.runOnIdle { assertTrue(newProjectClicks == 1) }
    }

    @Test
    fun projectCardOpensTheSelectedProject() {
        var opened: String? = null
        val summary = ProjectSummary(
            id = "project-42",
            name = "Holiday cut",
            updatedAt = System.currentTimeMillis(),
            thumbnailPath = null,
            durationMs = 12_000L,
            clipCount = 3,
        )
        compose.setContent {
            CutEditTheme {
                HomeScreen(
                    state = HomeUiState(
                        isLoading = false,
                        projects = listOf(summary),
                        filteredProjects = listOf(summary),
                    ),
                    onNewProject = {},
                    onPreviewTemplate = {},
                    onOpenProject = { opened = it },
                    onOpenProjects = {},
                    onSearchProjects = {},
                    onOpenTemplates = {},
                    onOpenSettings = {},
                    onRequestRename = {},
                    onRequestDelete = {},
                    onConfirmRename = {},
                    onConfirmDelete = {},
                    onDuplicate = {},
                    onDismissDialogs = {},
                    onDismissError = {},
                )
            }
        }

        // The latest project appears twice on Home: in the continue-editing hero and in
        // the recent carousel. Both are the same project, so assert on the first match.
        compose.onAllNodesWithText("Holiday cut").onFirst().assertIsDisplayed()
        compose.onNodeWithTag("project_card_project-42").performClick()

        compose.runOnIdle { assertTrue(opened == "project-42") }
    }

    @Test
    fun settingsButtonCallsBack() {
        var settingsClicks = 0
        compose.setContent {
            CutEditTheme {
                HomeScreen(
                    state = HomeUiState(isLoading = false),
                    onNewProject = {},
                    onPreviewTemplate = {},
                    onOpenProject = {},
                    onOpenProjects = {},
                    onSearchProjects = {},
                    onOpenTemplates = {},
                    onOpenSettings = { settingsClicks++ },
                    onRequestRename = {},
                    onRequestDelete = {},
                    onConfirmRename = {},
                    onConfirmDelete = {},
                    onDuplicate = {},
                    onDismissDialogs = {},
                    onDismissError = {},
                )
            }
        }

        compose.onNodeWithTag("settings_button").performClick()
        compose.runOnIdle { assertTrue(settingsClicks == 1) }
    }

    @Test
    fun searchButtonOpensProjectsSearch() {
        var searchClicks = 0
        compose.setContent {
            CutEditTheme {
                HomeScreen(
                    state = HomeUiState(isLoading = false),
                    onNewProject = {},
                    onPreviewTemplate = {},
                    onOpenProject = {},
                    onOpenProjects = {},
                    onSearchProjects = { searchClicks++ },
                    onOpenTemplates = {},
                    onOpenSettings = {},
                    onRequestRename = {},
                    onRequestDelete = {},
                    onConfirmRename = {},
                    onConfirmDelete = {},
                    onDuplicate = {},
                    onDismissDialogs = {},
                    onDismissError = {},
                )
            }
        }

        compose.onNodeWithContentDescription("Search projects").performClick()
        compose.runOnIdle { assertTrue(searchClicks == 1) }
    }
}
