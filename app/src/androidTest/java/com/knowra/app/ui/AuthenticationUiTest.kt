package com.knowra.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.knowra.core.designsystem.theme.KnowraTheme
import com.knowra.feature.auth.presentation.AuthUiState
import com.knowra.feature.auth.presentation.LoginScreenContent
import com.knowra.feature.auth.presentation.RegistrationScreenContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AuthenticationUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun loginScreen_displaysBrandingAndActionButtons() {
        composeTestRule.setContent {
            KnowraTheme {
                LoginScreenContent(
                    uiState = AuthUiState(),
                    onEmailChanged = {},
                    onPasswordChanged = {},
                    onSignInClick = {},
                    onGoogleSignInClick = {},
                    onGuestSignInClick = {},
                    onForgotPasswordClick = {},
                    onNavigateToRegister = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Welcome to Knowra").assertIsDisplayed()
        composeTestRule.onNodeWithText("Native AI Research Companion").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sign In").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sign in with Google").assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue as Guest Researcher").assertIsDisplayed()
        composeTestRule.onNodeWithText("Create an account").assertIsDisplayed()
    }

    @Test
    fun loginScreen_displaysEmailValidationError() {
        composeTestRule.setContent {
            KnowraTheme {
                LoginScreenContent(
                    uiState = AuthUiState(emailError = "Please enter a valid email address."),
                    onEmailChanged = {},
                    onPasswordChanged = {},
                    onSignInClick = {},
                    onGoogleSignInClick = {},
                    onGuestSignInClick = {},
                    onForgotPasswordClick = {},
                    onNavigateToRegister = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Please enter a valid email address.").assertIsDisplayed()
    }

    @Test
    fun loginScreen_displaysPasswordValidationError() {
        composeTestRule.setContent {
            KnowraTheme {
                LoginScreenContent(
                    uiState = AuthUiState(passwordError = "Password must be at least 6 characters."),
                    onEmailChanged = {},
                    onPasswordChanged = {},
                    onSignInClick = {},
                    onGoogleSignInClick = {},
                    onGuestSignInClick = {},
                    onForgotPasswordClick = {},
                    onNavigateToRegister = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Password must be at least 6 characters.").assertIsDisplayed()
    }

    @Test
    fun loginScreen_displaysGeneralErrorBanner() {
        composeTestRule.setContent {
            KnowraTheme {
                LoginScreenContent(
                    uiState = AuthUiState(generalError = "Firebase service unavailable."),
                    onEmailChanged = {},
                    onPasswordChanged = {},
                    onSignInClick = {},
                    onGoogleSignInClick = {},
                    onGuestSignInClick = {},
                    onForgotPasswordClick = {},
                    onNavigateToRegister = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Firebase service unavailable.").assertIsDisplayed()
    }

    @Test
    fun registrationScreen_displaysJoinKnowraAndFormFields() {
        composeTestRule.setContent {
            KnowraTheme {
                RegistrationScreenContent(
                    uiState = AuthUiState(),
                    onNameChanged = {},
                    onEmailChanged = {},
                    onPasswordChanged = {},
                    onConfirmPasswordChanged = {},
                    onRegisterClick = {},
                    onNavigateToLogin = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Join Knowra").assertIsDisplayed()
        composeTestRule.onNodeWithText("Create your personal research vault").assertIsDisplayed()
        composeTestRule.onNodeWithText("Create Research Account").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sign In").assertIsDisplayed()
    }

    @Test
    fun passwordVisibilityToggle_isClickable() {
        composeTestRule.setContent {
            KnowraTheme {
                LoginScreenContent(
                    uiState = AuthUiState(password = "SecretPassword123"),
                    onEmailChanged = {},
                    onPasswordChanged = {},
                    onSignInClick = {},
                    onGoogleSignInClick = {},
                    onGuestSignInClick = {},
                    onForgotPasswordClick = {},
                    onNavigateToRegister = {}
                )
            }
        }

        val toggle = composeTestRule.onNodeWithContentDescription("Show password")
        toggle.assertIsDisplayed()
        toggle.performClick()
    }
}
