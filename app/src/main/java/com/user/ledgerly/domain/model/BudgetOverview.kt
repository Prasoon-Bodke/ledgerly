package com.user.ledgerly.domain.model

/**
 * Overall monthly spending limit across all debit transactions (nullable = unset).
 */
data class OverallBudget(
    val limitPaise: Long? = null
)

/**
 * Monthly spending limit for a single category (independent from [OverallBudget]).
 */
data class CategoryBudget(
    val categoryId: Long,
    val limitPaise: Long
)

enum class BudgetHealthState {
    OK,   // < warn% (default 80%)
    WARN, // warn%..100%
    OVER  // > 100%
}

data class OverallBudgetStatus(
    val limitPaise: Long?,
    val spentPaise: Long,
    val remainingPaise: Long?,
    val percent: Float?,
    val state: BudgetHealthState?
)

data class CategoryBudgetStatus(
    val categoryId: Long,
    val categoryName: String,
    val limitPaise: Long,
    val spentPaise: Long,
    val remainingPaise: Long,
    val percent: Float,
    val state: BudgetHealthState
)

/**
 * Live snapshot combining the overall budget and all configured category budgets
 * for the current IST month.
 */
data class BudgetOverview(
    val monthKey: String,
    val overall: OverallBudgetStatus,
    val categories: List<CategoryBudgetStatus>
)
