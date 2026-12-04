package com.prasoon.ledgerly.domain.model

/**
 * Represents the progress status of a budget.
 * - GREEN: Under 80% of limit - safe to spend
 * - AMBER: 80-100% of limit - approaching limit
 * - RED: Over 100% of limit - over budget
 */
enum class BudgetStatus {
    GREEN,  // Under 80%
    AMBER,  // 80-100%
    RED     // Over 100%
}

/**
 * Represents the progress of spending against a budget.
 */
data class BudgetProgress(
    val budget: Budget,
    val status: BudgetStatus,
    val percentUsed: Float = budget.percentUsed
) {
    /**
     * Returns true if should alert (at or above 80%, but not above 100% for amber,
     * or over 100% for red - we want to alert at both thresholds)
     */
    val shouldAlert: Boolean
        get() = status == BudgetStatus.AMBER || status == BudgetStatus.RED

    /**
     * Returns true if already over the limit
     */
    val isOverBudget: Boolean
        get() = status == BudgetStatus.RED

    /**
     * Calculate status from spent and limit
     */
    companion object {
        fun fromBudget(budget: Budget): BudgetProgress {
            val status = when {
                budget.limitPaise <= 0 -> BudgetStatus.GREEN
                budget.percentUsed >= 100f -> BudgetStatus.RED
                budget.percentUsed >= 80f -> BudgetStatus.AMBER
                else -> BudgetStatus.GREEN
            }
            return BudgetProgress(budget, status)
        }
    }
}