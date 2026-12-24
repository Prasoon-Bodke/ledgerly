package com.user.ledgerly.ui.review

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.user.ledgerly.domain.model.ReviewItem
import com.user.ledgerly.ui.theme.LedgerlyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ReviewQueueScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleItems = listOf(
        ReviewItem(
            id = 1L,
            merchantRaw = "RAZORPAY*BLINKIT",
            amountPaise = 64800L,
            isExpense = true,
            timestamp = System.currentTimeMillis(),
            source = "EMAIL"
        ),
        ReviewItem(
            id = 2L,
            merchantRaw = "ZOMATO*ORDER",
            amountPaise = 41500L,
            isExpense = true,
            timestamp = System.currentTimeMillis() - 86_400_000L,
            source = "EMAIL"
        )
    )

    @Test
    fun reviewItems_renderAndTriggerApproveEditIgnore() {
        var approvedId: Long? = null
        var editedId: Long? = null
        var ignoredId: Long? = null

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                ReviewQueueScreen(
                    uiState = ReviewQueueUiState.Content(sampleItems),
                    onApprove = { approvedId = it.id },
                    onEdit = { editedId = it.id },
                    onIgnore = { ignoredId = it.id }
                )
            }
        }

        composeTestRule.onNodeWithText("Review queue").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 pending").assertIsDisplayed()
        composeTestRule.onNodeWithText("RAZORPAY*BLINKIT").assertIsDisplayed()

        composeTestRule.onNodeWithTag("review_approve_1").performClick()
        assertEquals(1L, approvedId)

        composeTestRule.onNodeWithTag("review_edit_1").performClick()
        assertEquals(1L, editedId)

        composeTestRule.onNodeWithTag("review_ignore_1").performClick()
        assertEquals(1L, ignoredId)
    }

    @Test
    fun emptyState_displaysMessage() {
        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                ReviewQueueScreen(uiState = ReviewQueueUiState.Empty)
            }
        }

        composeTestRule.onNodeWithText("Nothing to review").assertIsDisplayed()
        composeTestRule.onNodeWithText("0 pending").assertIsDisplayed()
    }
}
