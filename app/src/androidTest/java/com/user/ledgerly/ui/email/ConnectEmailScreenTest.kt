package com.user.ledgerly.ui.email

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.user.ledgerly.ui.theme.LedgerlyTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ConnectEmailScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun formAndErrorBanner_renderAndTriggerConnect() {
        var connectClicked = false

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                ConnectEmailScreen(
                    uiState = ConnectEmailUiState.Content(
                        selectedProvider = EmailProviderOption.GMAIL,
                        emailInput = "arjun.mehta@gmail.com",
                        emailError = null,
                        passwordError = "Enter your app password",
                        submitError = "Authentication failed. Check your app password."
                    ),
                    onConnect = { connectClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Connect email").assertIsDisplayed()
        composeTestRule.onNodeWithTag("connect_email_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Enter your app password").assertIsDisplayed()
        composeTestRule.onNodeWithTag("connect_email_submit_button").performScrollTo().performClick()
        assertTrue(connectClicked)
    }

    @Test
    fun connectedStatusCard_showsEmailWithoutPassword() {
        var disconnectClicked = false

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                ConnectEmailScreen(
                    uiState = ConnectEmailUiState.Content(
                        selectedProvider = EmailProviderOption.GMAIL,
                        emailInput = "arjun.mehta@gmail.com",
                        appPasswordInput = "",
                        isConnected = true,
                        connectedEmail = "arjun.mehta@gmail.com",
                        connectedProvider = EmailProviderOption.GMAIL,
                        lastSyncTimeMillis = System.currentTimeMillis() - 60_000L,
                        emailsReadToday = 4
                    ),
                    onDisconnect = { disconnectClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("connected_email_status_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Connected • Gmail").assertIsDisplayed()
        composeTestRule.onNodeWithTag("disconnect_email_button").performScrollTo().performClick()
        assertTrue(disconnectClicked)
    }
}
