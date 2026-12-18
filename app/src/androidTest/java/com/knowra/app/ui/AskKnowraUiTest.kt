package com.knowra.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.knowra.core.common.model.EvidenceStatus
import com.knowra.core.designsystem.components.EvidenceStatusBadge
import com.knowra.core.designsystem.theme.KnowraTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AskKnowraUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun evidenceStatusBadge_rendersCorrectLabels() {
        composeTestRule.setContent {
            KnowraTheme {
                Column {
                    EvidenceStatusBadge(status = EvidenceStatus.UNVERIFIED)
                    EvidenceStatusBadge(status = EvidenceStatus.PARTIALLY_SUPPORTED)
                    EvidenceStatusBadge(status = EvidenceStatus.SUPPORTED)
                    EvidenceStatusBadge(status = EvidenceStatus.CONFLICTING)
                    EvidenceStatusBadge(status = EvidenceStatus.INSUFFICIENT_EVIDENCE)
                }
            }
        }

        // Strict 5-tier evidence labels
        composeTestRule.onNodeWithText("Unverified").assertIsDisplayed()
        composeTestRule.onNodeWithText("Partially Supported").assertIsDisplayed()
        composeTestRule.onNodeWithText("Supported Evidence").assertIsDisplayed()
        composeTestRule.onNodeWithText("Conflicting Evidence").assertIsDisplayed()
        composeTestRule.onNodeWithText("Insufficient Evidence").assertIsDisplayed()
    }
}
