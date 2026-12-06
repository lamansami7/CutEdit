package com.cutedit.app.feature.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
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
                    onOpenProject = {},
                    onOpenSettings = {},
                    onQueryChange = {},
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
                    onOpenProject = { opened = it },
                    onOpenSettings = {},
                    onQueryChange = {},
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

        compose.onNodeWithText("Holiday cut").assertIsDisplayed()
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
                    onOpenProject = {},
                    onOpenSettings = { settingsClicks++ },
                    onQueryChange = {},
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
}
