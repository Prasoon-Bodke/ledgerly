package com.user.ledgerly.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.user.ledgerly.ui.components.MonthlyLimitBottomSheet
import com.user.ledgerly.ui.components.MonthlyLimitCard
import com.user.ledgerly.ui.theme.LedgerlyTheme
import org.junit.Rule
import org.junit.Test

class MonthlyLimitUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun setEditAndClearMonthlyLimit() {
        var limitPaise by mutableStateOf<Long?>(null)
        var showSheet by mutableStateOf(false)

        composeRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                MonthlyLimitCard(
                    limitPaise = limitPaise,
                    spentPaise = 400_000L, // ₹4,000
                    warnThresholdPercent = 80,
                    onSetOrEditClick = { showSheet = true }
                )
                if (showSheet) {
                    MonthlyLimitBottomSheet(
                        currentLimitPaise = limitPaise,
                        onDismiss = { showSheet = false },
                        onSave = { limitPaise = it },
                        onClear = { limitPaise = null }
                    )
                }
            }
        }

        // 1. Unset state
        composeRule.onNodeWithText("Set a monthly limit").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_set_limit").performClick()

        // 2. Set limit to ₹10,000 -> progress bar and remaining show
        composeRule.onNodeWithTag("input_monthly_limit").performTextInput("10000")
        composeRule.onNodeWithTag("btn_save_limit").performClick()

        composeRule.onNodeWithTag("monthly_limit_progress").assertIsDisplayed()
        composeRule.onNodeWithTag("monthly_limit_remaining").assertIsDisplayed()
        composeRule.onNodeWithText("Remaining ₹6,000").assertIsDisplayed()

        // 3. Edit limit to ₹20,000
        composeRule.onNodeWithTag("btn_edit_limit").performClick()
        composeRule.onNodeWithTag("input_monthly_limit").performTextClearance()
        composeRule.onNodeWithTag("input_monthly_limit").performTextInput("20000")
        composeRule.onNodeWithTag("btn_save_limit").performClick()
        composeRule.onNodeWithText("Remaining ₹16,000").assertIsDisplayed()

        // 4. Clear limit -> back to unset state
        composeRule.onNodeWithTag("btn_edit_limit").performClick()
        composeRule.onNodeWithTag("btn_clear_limit").performClick()
        composeRule.onNodeWithText("Set a monthly limit").assertIsDisplayed()
    }
}
