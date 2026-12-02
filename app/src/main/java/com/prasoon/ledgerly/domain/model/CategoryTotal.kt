package com.prasoon.ledgerly.domain.model

data class CategoryTotal(
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: Int,
    val totalPaise: Long,
    val transactionCount: Int,
    val percentage: Float // Percentage of total expenses
) {
    val formattedTotal: String
        get() = Transaction.formatAmount(totalPaise)
}