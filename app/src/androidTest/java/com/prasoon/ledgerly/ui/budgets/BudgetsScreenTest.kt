package com.prasoon.ledgerly.ui.budgets

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BudgetsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleBudgets = listOf(
        CategoryBudgetItem(1L, 1L, "Food", "restaurant", 420_000L, 500_000L),      // 84% amber
        CategoryBudgetItem(2L, 2L, "Transport", "directions_car", 180_000L, 300_000L), // 60% green
        CategoryBudgetItem(3L, 3L, "Shopping", "shopping_bag", 350_000L, 300_000L) // 117% red
    )

    private val sampleCategories = listOf(
        Category(id = 4L, name = "Bills", icon = "receipt_long", color = 0xFFFF9800.toInt())
    )

    @Test
    fun budgetsList_displaysMonthlySummaryAndCategoryCards() {
        val state = BudgetsUiState.Content(
            monthCode = "2026-12",
            monthLabel = "Dec 2026",
            monthFullName = "December",
            totalSpentPaise = 950_000L,
            totalLimitPaise = 1_100_000L,
            remainingPaise = 150_000L,
            overallPercent = 86,
            budgets = sampleBudgets,
            availableCategories = sampleCategories
        )

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                BudgetsScreen(uiState = state)
            }
        }

        composeTestRule.onNodeWithTag("overall_budget_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("86% used").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_card_Food").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_card_Transport").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_card_Shopping").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_budget_button").assertIsDisplayed()
    }

    @Test
    fun tapCategoryBudget_opensEditBottomSheetAndSaves() {
        var state by mutableStateOf(
            BudgetsUiState.Content(
                monthCode = "2026-12",
                monthLabel = "Dec 2026",
                monthFullName = "December",
                totalSpentPaise = 950_000L,
                totalLimitPaise = 1_100_000L,
                remainingPaise = 150_000L,
                overallPercent = 86,
                budgets = sampleBudgets,
                availableCategories = sampleCategories
            )
        )
        var saved = false

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                BudgetsScreen(
                    uiState = state,
                    onBudgetClick = { item ->
                        state = state.copy(
                            sheetState = BudgetSheetState(
                                isEditing = true,
                                budgetId = item.budgetId,
                                categoryId = item.categoryId,
                                categoryName = item.categoryName,
                                spentPaise = item.spentPaise,
                                limitPaise = item.limitPaise,
                                availableCategories = emptyList()
                            )
                        )
                    },
                    onSheetLimitChanged = { newLimit ->
                        state = state.copy(
                            sheetState = state.sheetState?.copy(limitPaise = newLimit)
                        )
                    },
                    onSaveBudget = { saved = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("budget_card_Food").performClick()
        composeTestRule.onNodeWithText("Edit Food budget").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_limit_input").performTextReplacement("6000")
        assertEquals(600_000L, state.sheetState?.limitPaise)

        composeTestRule.onNodeWithTag("save_budget_button").performClick()
        assertTrue(saved)
    }

    @Test
    fun emptyState_displaysUseDefaultBudgetsAction() {
        var defaultsClicked = false
        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                BudgetsScreen(
                    uiState = BudgetsUiState.Empty(
                        monthLabel = "Dec 2026",
                        availableCategories = sampleCategories
                    ),
                    onInitializeDefaults = { defaultsClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithText("No budgets set").assertIsDisplayed()
        composeTestRule.onNodeWithText("Use default budgets").performClick()
        assertTrue(defaultsClicked)
    }
}
