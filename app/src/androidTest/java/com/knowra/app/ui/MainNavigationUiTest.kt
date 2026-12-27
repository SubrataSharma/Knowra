package com.knowra.app.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.knowra.app.KnowraMainApp
import com.knowra.app.navigation.KnowraDestination
import com.knowra.core.designsystem.theme.KnowraTheme
import com.knowra.core.firebase.auth.AuthUser
import org.junit.Before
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

    @Before
    fun showApp() {
        // Starts on a screen that needs no Hilt ViewModel.
        composeTestRule.setContent {
            KnowraTheme {
                KnowraMainApp(
                    currentUser = testUser,
                    onSignOut = {},
                    onDeleteAccount = {},
                    startDestination = KnowraDestination.BRIEFING
                )
            }
        }
    }

    private fun openMenu() = composeTestRule.onNodeWithContentDescription("Open menu").performClick()

    @Test
    fun menu_listsEveryScreenExceptProfile() {
        composeTestRule.onNodeWithText("Explore").assertIsNotDisplayed()

        openMenu()

        composeTestRule.onNodeWithText("Ask Knowra").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Daily Briefing").assertCountEquals(2) // menu and title
        composeTestRule.onNodeWithText("Explore").assertIsDisplayed()
        composeTestRule.onNodeWithText("Library").assertIsDisplayed()
        composeTestRule.onNodeWithText("Profile").assertDoesNotExist()
    }

    @Test
    fun profileButton_opensProfile() {
        composeTestRule.onNodeWithContentDescription("Profile").performClick()

        composeTestRule.onNodeWithText("Dr. Subra").assertIsDisplayed()
        composeTestRule.onNodeWithText("researcher@knowra.ai").assertIsDisplayed()
    }

    @Test
    fun menu_opensExploreAndCloses() {
        openMenu()
        composeTestRule.onNodeWithText("Explore").performClick()

        composeTestRule.onNodeWithText("Research Topics in this Pack").assertExists()
        composeTestRule.onNodeWithText("Library").assertIsNotDisplayed()
    }
}
