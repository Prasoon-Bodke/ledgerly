package com.prasoon.ledgerly.domain.model

enum class InsightType {
    SPENDING_SPIKE,
    UNUSUAL_MERCHANT,
    BUDGET_WARNING,
    RECURRING_PAYMENT,
    SAVINGS_OPPORTUNITY,
    CATEGORY_TREND,
    INCOME_DROP
}

enum class InsightSeverity {
    INFO,
    WARNING,
    CRITICAL
}

data class Insight(
    val id: String,
    val type: InsightType,
    val severity: InsightSeverity,
    val title: String,
    val description: String,
    val actionText: String? = null,
    val actionIntent: String? = null, // Deep link or action identifier
    val relatedCategoryId: Long? = null,
    val relatedMerchant: String? = null,
    val amountPaise: Long? = null,
    val generatedAt: Long = System.currentTimeMillis(),
    val isDismissed: Boolean = false
) {
    val formattedAmount: String?
        get() = amountPaise?.let { Transaction.formatAmount(it) }
}