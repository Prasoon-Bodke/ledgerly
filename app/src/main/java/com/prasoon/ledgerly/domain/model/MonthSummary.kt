package com.prasoon.ledgerly.domain.model

data class MonthSummary(
    val month: String, // Format: "yyyy-MM"
    val totalIncomePaise: Long,
    val totalExpensePaise: Long,
    val netPaise: Long,
    val transactionCount: Int
) {
    val isPositive: Boolean
        get() = netPaise >= 0

    val formattedIncome: String
        get() = Transaction.formatAmount(totalIncomePaise)

    val formattedExpense: String
        get() = Transaction.formatAmount(totalExpensePaise)

    val formattedNet: String
        get() = Transaction.formatAmount(netPaise)
}