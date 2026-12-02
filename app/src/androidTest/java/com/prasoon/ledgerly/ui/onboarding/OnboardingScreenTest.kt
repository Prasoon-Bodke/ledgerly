package com.prasoon.ledgerly.ui.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.prasoon.ledgerly.domain.enums.PermissionStatus
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OnboardingScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun onboardingFlow_step1ToStep2ToStep3_andSkipCompletes() {
        var state by mutableStateOf(OnboardingUiState.Content(step = OnboardingStep.WELCOME))
        var smsAllowRequested = false
        var notifAllowRequested = false
        var completed = false

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                OnboardingScreen(
                    uiState = state,
                    onGetStarted = { state = state.copy(step = OnboardingStep.SMS_ACCESS) },
                    onAllowSms = { smsAllowRequested = true },
                    onSkipSms = { state = state.copy(step = OnboardingStep.NOTIFICATION_ACCESS) },
                    onAllowNotifications = { notifAllowRequested = true },
                    onSkipAll = { completed = true }
                )
            }
        }

        // Step 1: Welcome
        composeTestRule.onNodeWithText("Track UPI spending automatically, privately").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_get_started").performClick()
        assertEquals(OnboardingStep.SMS_ACCESS, state.step)

        // Step 2: SMS Access
        composeTestRule.onNodeWithText("Auto-read bank SMS").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_allow_sms").performClick()
        assertTrue(smsAllowRequested)

        // Skip SMS -> Step 3
        composeTestRule.onNodeWithTag("onboarding_skip_sms").performClick()
        assertEquals(OnboardingStep.NOTIFICATION_ACCESS, state.step)

        // Step 3: Notification Access
        composeTestRule.onNodeWithText("Instant UPI app alerts").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_allow_notifications").performClick()
        assertTrue(notifAllowRequested)

        // Skip Notifications -> completes onboarding
        composeTestRule.onNodeWithTag("onboarding_skip_notifications").performClick()
        assertTrue(completed)
    }

    @Test
    fun onboardingStep2_deniedAndPermanentlyDenied_showClearMessages() {
        var state by mutableStateOf(
            OnboardingUiState.Content(
                step = OnboardingStep.SMS_ACCESS,
                smsPermissionStatus = PermissionStatus.DENIED,
                smsDeniedMessage = "SMS permission was denied. Ledgerly needs SMS access to read bank alerts, or you can skip and add transactions manually.",
                smsPermanentlyDenied = false
            )
        )

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                OnboardingScreen(uiState = state)
            }
        }

        composeTestRule.onNodeWithTag("permission_feedback_card").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "SMS permission was denied. Ledgerly needs SMS access to read bank alerts, or you can skip and add transactions manually."
        ).assertIsDisplayed()

        // Switch to permanently denied
        state = state.copy(
            smsPermissionStatus = PermissionStatus.PERMANENTLY_DENIED,
            smsPermanentlyDenied = true,
            smsDeniedMessage = "SMS permission is permanently denied. Open App Settings to enable SMS access, or skip and add transactions manually."
        )

        composeTestRule.onNodeWithText("Open App Settings").assertIsDisplayed()
    }
}
