package com.user.ledgerly.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.user.ledgerly.domain.enums.PermissionStatus
import com.user.ledgerly.ui.theme.LedgerlyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun baseState() = SettingsUiState.Content(
        selectedTheme = 0,
        isAppLockEnabled = false,
        isBiometricEnabled = false,
        isSmsCaptureEnabled = true,
        isNotificationAccessGranted = false,
        smsPermissionStatus = PermissionStatus.GRANTED,
        defaultMonthlyBudgetPaise = 3_000_000L,
        ruleCount = 8
    )

    @Test
    fun allSectionsAndControls_renderAndRespondToClicks() {
        var state by mutableStateOf(baseState())
        var notificationSettingsOpened = false
        var categoriesOpened = false

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                SettingsScreen(
                    uiState = state,
                    onToggleAppLock = { state = state.copy(isAppLockEnabled = it) },
                    onToggleSmsCapture = { state = state.copy(isSmsCaptureEnabled = it) },
                    onOpenNotificationAccess = { notificationSettingsOpened = true },
                    onNavigateToCategoriesAndRules = { categoriesOpened = true },
                    onThemeSelected = { state = state.copy(selectedTheme = it) }
                )
            }
        }

        // Security section
        composeTestRule.onNodeWithText("Security").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_app_lock").performClick()
        assertTrue(state.isAppLockEnabled)

        // Auto-capture section & Notification access / Email rows
        composeTestRule.onNodeWithText("Auto-capture").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Not granted • Tap to enable").assertIsDisplayed()
        composeTestRule.onNodeWithTag("row_notification_access").performScrollTo().performClick()
        assertTrue(notificationSettingsOpened)
        composeTestRule.onNodeWithTag("row_email_connect").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("row_review_queue").performScrollTo().assertIsDisplayed()

        // Battery optimization help dialog
        composeTestRule.onNodeWithTag("row_battery_optimization_help").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Open battery settings").assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()

        // Categories and Rules
        composeTestRule.onNodeWithTag("row_categories_and_rules").performScrollTo().performClick()
        assertTrue(categoriesOpened)

        // Appearance (system/light/dark)
        composeTestRule.onNodeWithTag("theme_option_Dark").performScrollTo().performClick()
        assertEquals(2, state.selectedTheme)

        // About
        composeTestRule.onNodeWithText("About").performScrollTo().assertIsDisplayed()
    }
}
