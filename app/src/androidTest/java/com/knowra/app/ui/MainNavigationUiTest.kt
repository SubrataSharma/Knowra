package com.knowra.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.knowra.app.KnowraMainApp
import com.knowra.core.designsystem.theme.KnowraTheme
import com.knowra.core.firebase.auth.AuthUser
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainNavigationUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testUser = AuthUser(
        id = "test-uid-123",
        email = "researcher@knowra.ai",
        displayName = "Dr. Subra",
        isAnonymous = false
    )

    @Test
    fun bottomNavigationBar_rendersAllFiveDestinations() {
        composeTestRule.setContent {
            KnowraTheme {
                KnowraMainApp(
                    currentUser = testUser,
                    onSignOut = {},
                    onDeleteAccount = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Home").assertIsDisplayed()
        composeTestRule.onNodeWithText("Explore").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ask Knowra").assertIsDisplayed()
        composeTestRule.onNodeWithText("Library").assertIsDisplayed()
        composeTestRule.onNodeWithText("Profile").assertIsDisplayed()
    }

    @Test
    fun navigatingToProfile_displaysUserInformationAndSettings() {
        composeTestRule.setContent {
            KnowraTheme {
                KnowraMainApp(
                    currentUser = testUser,
                    onSignOut = {},
                    onDeleteAccount = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Profile").performClick()

        composeTestRule.onNodeWithText("Profile & Settings").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dr. Subra").assertIsDisplayed()
        composeTestRule.onNodeWithText("researcher@knowra.ai").assertIsDisplayed()
        composeTestRule.onNodeWithText("AI Usage & Quota Telemetry").assertIsDisplayed()
        composeTestRule.onNodeWithText("Native Voice Engine (STT & TTS)").assertIsDisplayed()
    }

    @Test
    fun navigatingToExplore_displaysFrontierResearchHeader() {
        composeTestRule.setContent {
            KnowraTheme {
                KnowraMainApp(
                    currentUser = testUser,
                    onSignOut = {},
                    onDeleteAccount = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Explore").performClick()

        composeTestRule.onNodeWithText("Explore Research").assertIsDisplayed()
    }
}
