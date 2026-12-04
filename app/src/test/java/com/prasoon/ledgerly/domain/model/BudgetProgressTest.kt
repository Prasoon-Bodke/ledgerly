package com.prasoon.ledgerly.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetProgressTest {

    @Test
    fun testFromBudget_GREEN_status_when_under_80_percent() {
        // Arrange: Budget with 50% spent
        val budget = Budget(
            id = 1,
            categoryId = 1,
            month = "2024-12",
            limitPaise = 100000L,  // ₹1,000
            spentPaise = 50000L    // ₹500 (50%)
        )

        // Act
        val progress = BudgetProgress.fromBudget(budget)

        // Assert
        assertEquals(BudgetStatus.GREEN, progress.status)
        assertEquals(50f, progress.percentUsed, 0.1f)
        assertEquals(100000L, budget.limitPaise)
        assertEquals(50000L, budget.spentPaise)
    }

    @Test
    fun testFromBudget_GREEN_status_when_75_percent() {
        // Arrange: Budget with 75% spent
        val budget = Budget(
            id = 1,
            categoryId = 2,
            month = "2024-12",
            limitPaise = 400000L,  // ₹4,000
            spentPaise = 300000L   // ₹3,000 (75%)
        )

        // Act
        val progress = BudgetProgress.fromBudget(budget)

        // Assert
        assertEquals(BudgetStatus.GREEN, progress.status)
        assertEquals(75f, progress.percentUsed, 0.1f)
        assertTrue(!progress.isOverBudget)
        assertTrue(!progress.shouldAlert)  // No alert until 80%
    }

    @Test
    fun testFromBudget_AMBER_status_when_80_percent() {
        // Arrange: Budget with exactly 80% spent
        val budget = Budget(
            id = 1,
            categoryId = 3,
            month = "2024-12",
            limitPaise = 1000000L, // ₹10,000
            spentPaise = 800000L    // ₹8,000 (80%)
        )

        // Act
        val progress = BudgetProgress.fromBudget(budget)

        // Assert
        assertEquals(BudgetStatus.AMBER, progress.status)
        assertEquals(80f, progress.percentUsed, 0.1f)
        assertTrue(!progress.isOverBudget)
        assertTrue(progress.shouldAlert)
    }

    @Test
    fun testFromBudget_AMBER_status_when_95_percent() {
        // Arrange: Budget with 95% spent
        val budget = Budget(
            id = 1,
            categoryId = 4,
            month = "2024-12",
            limitPaise = 1000000L, // ₹10,000
            spentPaise = 950000L    // ₹9,500 (95%)
        )

        // Act
        val progress = BudgetProgress.fromBudget(budget)

        // Assert
        assertEquals(BudgetStatus.AMBER, progress.status)
        assertEquals(95f, progress.percentUsed, 0.1f)
        assertTrue(!progress.isOverBudget)
        assertTrue(progress.shouldAlert)
    }

    @Test
    fun testFromBudget_RED_status_when_100_percent() {
        // Arrange: Budget with exactly 100% spent
        val budget = Budget(
            id = 1,
            categoryId = 5,
            month = "2024-12",
            limitPaise = 500000L,  // ₹5,000
            spentPaise = 500000L    // ₹5,000 (100%)
        )

        // Act
        val progress = BudgetProgress.fromBudget(budget)

        // Assert
        assertEquals(BudgetStatus.RED, progress.status)
        assertEquals(100f, progress.percentUsed, 0.1f)
        assertTrue(progress.isOverBudget)
        assertTrue(progress.shouldAlert)
    }

    @Test
    fun testFromBudget_RED_status_when_over_100_percent() {
        // Arrange: Budget with 120% spent
        val budget = Budget(
            id = 1,
            categoryId = 6,
            month = "2024-12",
            limitPaise = 1000000L, // ₹10,000
            spentPaise = 1200000L   // ₹12,000 (120%)
        )

        // Act
        val progress = BudgetProgress.fromBudget(budget)

        // Assert
        assertEquals(BudgetStatus.RED, progress.status)
        assertEquals(120f, progress.percentUsed, 0.1f)
        assertTrue(progress.isOverBudget)
        assertTrue(progress.shouldAlert)
    }

    @Test
    fun testFromBudget_GREEN_status_when_zero_limit() {
        // Arrange: Budget with zero limit (edge case)
        val budget = Budget(
            id = 1,
            categoryId = 7,
            month = "2024-12",
            limitPaise = 0L,
            spentPaise = 0L
        )

        // Act
        val progress = BudgetProgress.fromBudget(budget)

        // Assert
        assertEquals(BudgetStatus.GREEN, progress.status)
        assertEquals(0f, progress.percentUsed, 0.1f)
    }

    @Test
    fun testFromBudget_GREEN_status_when_no_overspend() {
        // Arrange: Budget with 30% spent
        val budget = Budget(
            id = 1,
            categoryId = 8,
            month = "2024-12",
            limitPaise = 800000L,  // ₹8,000
            spentPaise = 240000L   // ₹2,400 (30%)
        )

        // Act
        val progress = BudgetProgress.fromBudget(budget)

        // Assert
        assertEquals(BudgetStatus.GREEN, progress.status)
        assertEquals(30f, progress.percentUsed, 0.1f)
    }

    @Test
    fun testBudgetStatus_threshold_values() {
        // Test boundary values around 80% and 100%

        // 79.9% should be GREEN
        val budget79 = Budget(
            id = 1, categoryId = 1, month = "2024-12",
            limitPaise = 1000L, spentPaise = 799L  // 79.9%
        )
        assertEquals(BudgetStatus.GREEN, BudgetProgress.fromBudget(budget79).status)

        // 80.0% should be AMBER
        val budget80 = Budget(
            id = 1, categoryId = 1, month = "2024-12",
            limitPaise = 1000L, spentPaise = 800L  // 80%
        )
        assertEquals(BudgetStatus.AMBER, BudgetProgress.fromBudget(budget80).status)

        // 80.1% should be AMBER
        val budget80_1 = Budget(
            id = 1, categoryId = 1, month = "2024-12",
            limitPaise = 10000L, spentPaise = 801L  // 80.1%
        )
        assertEquals(BudgetStatus.AMBER, BudgetProgress.fromBudget(budget80_1).status)

        // 99.9% should be AMBER
        val budget99 = Budget(
            id = 1, categoryId = 1, month = "2024-12",
            limitPaise = 10000L, spentPaise = 9990L  // 99.9%
        )
        assertEquals(BudgetStatus.AMBER, BudgetProgress.fromBudget(budget99).status)

        // 100.0% should be RED
        val budget100 = Budget(
            id = 1, categoryId = 1, month = "2024-12",
            limitPaise = 10000L, spentPaise = 10000L  // 100%
        )
        assertEquals(BudgetStatus.RED, BudgetProgress.fromBudget(budget100).status)

        // 100.1% should be RED
        val budget100_1 = Budget(
            id = 1, categoryId = 1, month = "2024-12",
            limitPaise = 10000L, spentPaise = 10010L  // 100.1%
        )
        assertEquals(BudgetStatus.RED, BudgetProgress.fromBudget(budget100_1).status)
    }

    @Test
    fun testSpendingOverTime_status_transitions() {
        // Test that status transitions correctly as spending increases

        var budget = Budget(
            id = 1, categoryId = 1, month = "2024-12",
            limitPaise = 100000L, spentPaise = 0L
        )
        var progress = BudgetProgress.fromBudget(budget)
        assertEquals(BudgetStatus.GREEN, progress.status)
        assertEquals(0f, progress.percentUsed)

        // At 50% - still GREEN
        budget = budget.copy(spentPaise = 50000L)
        progress = BudgetProgress.fromBudget(budget)
        assertEquals(BudgetStatus.GREEN, progress.status)
        assertEquals(50f, progress.percentUsed)

        // At 79% - still GREEN
        budget = budget.copy(spentPaise = 79000L)
        progress = BudgetProgress.fromBudget(budget)
        assertEquals(BudgetStatus.GREEN, progress.status)

        // At 80% - now AMBER
        budget = budget.copy(spentPaise = 80000L)
        progress = BudgetProgress.fromBudget(budget)
        assertEquals(BudgetStatus.AMBER, progress.status)

        // At 99% - still AMBER
        budget = budget.copy(spentPaise = 99000L)
        progress = BudgetProgress.fromBudget(budget)
        assertEquals(BudgetStatus.AMBER, progress.status)

        // At 100% - now RED
        budget = budget.copy(spentPaise = 100000L)
        progress = BudgetProgress.fromBudget(budget)
        assertEquals(BudgetStatus.RED, progress.status)

        // At 120% - still RED
        budget = budget.copy(spentPaise = 120000L)
        progress = BudgetProgress.fromBudget(budget)
        assertEquals(BudgetStatus.RED, progress.status)
    }

    @Test
    fun testLargeBudgets() {
        // Test with realistic large budget values

        // Food budget: ₹15,000 limit, ₹12,000 spent (80%)
        val foodBudget = Budget(
            id = 1, categoryId = 1, month = "2024-12",
            limitPaise = 1500000L, spentPaise = 1200000L
        )
        val foodProgress = BudgetProgress.fromBudget(foodBudget)
        assertEquals(BudgetStatus.AMBER, foodProgress.status)
        assertEquals(80f, foodProgress.percentUsed, 0.1f)

        // Rent: ₹25,000 limit, ₹25,000 spent (100%)
        val rentBudget = Budget(
            id = 9, categoryId = 9, month = "2024-12",
            limitPaise = 2500000L, spentPaise = 2500000L
        )
        val rentProgress = BudgetProgress.fromBudget(rentBudget)
        assertEquals(BudgetStatus.RED, rentProgress.status)

        // Transport: ₹5,000 limit, ₹2,000 spent (40%)
        val transportBudget = Budget(
            id = 2, categoryId = 2, month = "2024-12",
            limitPaise = 500000L, spentPaise = 200000L
        )
        val transportProgress = BudgetProgress.fromBudget(transportBudget)
        assertEquals(BudgetStatus.GREEN, transportProgress.status)
    }
}