package com.cutedit.app.feature.media

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cutedit.app.core.designsystem.CutEditTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaPickerScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun importIsDisabledUntilMediaIsSelected() {
        compose.setContent {
            CutEditTheme {
                MediaPickerScreen(
                    state = MediaPickerUiState(
                        isLoadingLibrary = false,
                        hasPermission = true,
                    ),
                    hasAccess = true,
                    onBack = {},
                    onRequestPermission = {},
                    onOpenSystemPicker = {},
                    onTabSelected = {},
                    onToggleSelection = {},
                    onRemoveSelection = {},
                    onImport = {},
                    onAspectSelected = {},
                    onDismissError = {},
                    onDismissNotice = {},
                    onContinueAfterPartialFailure = {},
                )
            }
        }

        compose.onNodeWithTag("import_media_button").assertIsNotEnabled()
        compose.onNodeWithText("Select clips to begin").assertExists()
    }

    @Test
    fun permissionStateExplainsAccess() {
        var requested = false
        compose.setContent {
            CutEditTheme {
                MediaPickerScreen(
                    state = MediaPickerUiState(isLoadingLibrary = false),
                    hasAccess = false,
                    onBack = {},
                    onRequestPermission = { requested = true },
                    onOpenSystemPicker = {},
                    onTabSelected = {},
                    onToggleSelection = {},
                    onRemoveSelection = {},
                    onImport = {},
                    onAspectSelected = {},
                    onDismissError = {},
                    onDismissNotice = {},
                    onContinueAfterPartialFailure = {},
                )
            }
        }

        compose.onNodeWithText("Allow access").assertExists()
        compose.onNodeWithText("Allow access").performClick()
        compose.runOnIdle { assert(requested) }
    }
}
