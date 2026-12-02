package com.prasoon.ledgerly.ui.add

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AddTransactionScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleCategories = listOf(
        Category(id = 1L, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63.toInt()),
        Category(id = 2L, name = "Transport", icon = "directions_car", color = 0xFF2196F3.toInt()),
        Category(id = 3L, name = "Shopping", icon = "shopping_bag", color = 0xFF9C27B0.toInt()),
        Category(id = 4L, name = "Bills & Utilities", icon = "receipt", color = 0xFFFF9800.toInt())
    )

    @Test
    fun addFlow_enterDetailsAndSave_invokesCallbacksWithExpectedValues() {
        var state by mutableStateOf(
            AddTransactionUiState.Content(
                categories = sampleCategories,
                selectedCategoryId = 1L
            )
        )
        var saved = false

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                AddTransactionScreen(
                    uiState = state,
                    onToggleType = { isExpense -> state = state.copy(isExpense = isExpense) },
                    onAmountChanged = { amount -> state = state.copy(amountInput = amount, amountError = null) },
                    onMerchantChanged = { merchant -> state = state.copy(merchantInput = merchant) },
                    onCategorySelected = { id -> state = state.copy(selectedCategoryId = id) },
                    onPaymentAppSelected = { app -> state = state.copy(paymentApp = app) },
                    onNoteChanged = { note -> state = state.copy(noteInput = note) },
                    onSave = { saved = true }
                )
            }
        }

        // Enter amount
        composeTestRule.onNodeWithTag("amount_input").performTextInput("450")
        assertEquals("450", state.amountInput)

        // Enter merchant
        composeTestRule.onNodeWithTag("merchant_input").performTextInput("Swiggy")
        assertEquals("Swiggy", state.merchantInput)

        // Select Transport category chip
        composeTestRule.onNodeWithTag("category_chip_2").performScrollTo().performClick()
        assertEquals(2L, state.selectedCategoryId)

        // Select PhonePe from payment app dropdown
        composeTestRule.onNodeWithTag("payment_app_dropdown").performScrollTo().performClick()
        composeTestRule.onNodeWithText("PhonePe").performClick()
        assertEquals("PhonePe", state.paymentApp)

        // Enter note
        composeTestRule.onNodeWithTag("note_input").performScrollTo().performTextInput("Lunch with team")
        assertEquals("Lunch with team", state.noteInput)

        // Tap Save
        composeTestRule.onNodeWithTag("save_transaction_button").performClick()
        assertTrue(saved)
    }

    @Test
    fun addFlow_toggleIncomeAndExpense_updatesTransactionType() {
        var state by mutableStateOf(
            AddTransactionUiState.Content(
                isExpense = true,
                categories = sampleCategories,
                selectedCategoryId = 1L
            )
        )

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                AddTransactionScreen(
                    uiState = state,
                    onToggleType = { isExpense -> state = state.copy(isExpense = isExpense) }
                )
            }
        }

        composeTestRule.onNodeWithTag("toggle_income").performClick()
        assertFalse(state.isExpense)

        composeTestRule.onNodeWithTag("toggle_expense").performClick()
        assertTrue(state.isExpense)
    }

    @Test
    fun addFlow_whenAmountInvalid_displaysValidationError() {
        var state by mutableStateOf(
            AddTransactionUiState.Content(
                categories = sampleCategories,
                selectedCategoryId = 1L
            )
        )

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                AddTransactionScreen(
                    uiState = state,
                    onSave = {
                        state = state.copy(amountError = "Enter an amount greater than ₹0")
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("save_transaction_button").performClick()
        composeTestRule.onNodeWithText("Enter an amount greater than ₹0").assertIsDisplayed()
    }
}
