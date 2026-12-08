package com.cutedit.app.feature.templates

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cutedit.app.core.designsystem.CutEditTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TemplatePreviewScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun recipeShowsFactsAndUsesTheTemplateOnlyOnce() {
        var uses = 0
        var usedId: String? = null
        compose.setContent {
            CutEditTheme {
                TemplatePreviewRoute(
                    templateId = "neon-pulse",
                    onBack = {},
                    onUseTemplate = {
                        uses++
                        usedId = it
                    },
                )
            }
        }

        compose.onNodeWithText("Neon Pulse").assertIsDisplayed()
        compose.onNodeWithText("9:16 · 1080 × 1920").assertIsDisplayed()

        // Double tap: the route must push the picker once, not twice.
        compose.onNodeWithTag("use_template_button").performClick()
        compose.onNodeWithTag("use_template_button").performClick()

        compose.runOnIdle {
            assertEquals(1, uses)
            assertEquals("neon-pulse", usedId)
        }
    }

    @Test
    fun useTemplateWorksAgainAfterReturningFromThePicker() {
        var uses = 0
        lateinit var nav: NavHostController
        compose.setContent {
            CutEditTheme {
                nav = rememberNavController()
                NavHost(navController = nav, startDestination = "recipe") {
                    composable("recipe") {
                        TemplatePreviewRoute(
                            templateId = "neon-pulse",
                            onBack = { nav.popBackStack() },
                            onUseTemplate = {
                                uses++
                                nav.navigate("picker")
                            },
                        )
                    }
                    composable("picker") {
                        Text("Picker destination")
                    }
                }
            }
        }

        compose.onNodeWithTag("use_template_button").performClick()
        compose.onNodeWithText("Picker destination").assertIsDisplayed()

        compose.runOnIdle { nav.popBackStack() }
        compose.waitForIdle()

        compose.onNodeWithTag("use_template_button").performClick()
        compose.onNodeWithText("Picker destination").assertIsDisplayed()
        compose.runOnIdle { assertEquals(2, uses) }
    }
}
