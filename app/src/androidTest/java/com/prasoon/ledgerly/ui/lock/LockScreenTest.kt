package com.prasoon.ledgerly.ui.lock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LockScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun biometricMode_displaysFingerprintAndUsePinFallback() {
        var fingerprintClicked = false
        var state by mutableStateOf(
            LockUiState.Content(
                biometricAvailable = true,
                hasPin = true,
                showPinEntry = false,
                pinInput = ""
            )
        )

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                LockScreen(
                    uiState = state,
                    onFingerprintClick = { fingerprintClicked = true },
                    onUsePinClick = { state = state.copy(showPinEntry = true) }
                )
            }
        }

        composeTestRule.onNodeWithText("Unlock to continue").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fingerprint_button").performClick()
        assertTrue(fingerprintClicked)

        composeTestRule.onNodeWithTag("use_pin_button").performClick()
        composeTestRule.onNodeWithTag("pin_entry_section").assertIsDisplayed()
        composeTestRule.onNodeWithText("Enter PIN").assertIsDisplayed()
    }

    @Test
    fun pinFallback_enteringDigitsUpdatesPinAndSupportsBackspace() {
        var state by mutableStateOf(
            LockUiState.Content(
                biometricAvailable = true,
                hasPin = true,
                showPinEntry = true,
                pinInput = ""
            )
        )

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = true) {
                LockScreen(
                    uiState = state,
                    onPinDigit = { d -> state = state.copy(pinInput = state.pinInput + d) },
                    onPinBackspace = { state = state.copy(pinInput = state.pinInput.dropLast(1)) }
                )
            }
        }

        composeTestRule.onNodeWithTag("pin_key_1").performClick()
        composeTestRule.onNodeWithTag("pin_key_2").performClick()
        composeTestRule.onNodeWithTag("pin_key_3").performClick()
        assertEquals("123", state.pinInput)

        composeTestRule.onNodeWithTag("pin_backspace_button").performClick()
        assertEquals("12", state.pinInput)
    }
}
