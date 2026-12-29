package com.user.ledgerly.domain.model

data class MonthSummary(
    val month: String, // Format: "yyyy-MM"
    val totalIncomePaise: Long,
    val totalExpensePaise: Long,
    val netPaise: Long,
    val transactionCount: Int,
    // Additive fields for manual limit & explicit debit/credit breakdown
    val spentPaise: Long = totalExpensePaise,
    val receivedPaise: Long = totalIncomePaise,
    val limitPaise: Long? = null,
    val remainingPaise: Long? = limitPaise?.let { it - spentPaise },
    val usedPercent: Float? = limitPaise?.takeIf { it > 0L }?.let { (spentPaise.toFloat() / it.toFloat()) * 100f }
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