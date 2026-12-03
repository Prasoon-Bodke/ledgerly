package com.prasoon.ledgerly.domain.model

/**
 * Summary of today's transactions
 */
data class TodaySummary(
    val expensePaise: Long = 0,
    val incomePaise: Long = 0,
    val netPaise: Long = 0,
    val expenseCount: Int = 0,
    val incomeCount: Int = 0
) {
    val isPositive: Boolean
        get() = netPaise >= 0
}

/**
 * Change vs previous period with percentage
 */
data class PercentChange(
    val currentValue: Long,
    val previousValue: Long,
    val percentage: Float
) {
    val isPositive: Boolean
        get() = percentage >= 0
}

/**
 * 6-month rolling totals
 */
data class SixMonthTotals(
    val months: List<MonthSummary>
)

/**
 * Totals by payment app
 */
data class PaymentAppTotal(
    val paymentApp: String,
    val totalPaise: Long,
    val transactionCount: Int
)

/**
 * Week-by-week spending breakdown
 */
data class WeeklyBreakdown(
    val week1Expense: Long,
    val week2Expense: Long,
    val week3Expense: Long,
    val week4Expense: Long,
    val weekendExpense: Long,
    val weekdayExpense: Long
) {
    val totalWeekdayExpense: Long = weekdayExpense
    val totalWeekendExpense: Long = weekendExpense
}

/**
 * Top merchant analytics
 */
data class TopMerchant(
    val merchantName: String,
    val totalPaise: Long,
    val transactionCount: Int,
    val categoryName: String?
)