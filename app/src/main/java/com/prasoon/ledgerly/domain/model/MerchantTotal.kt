package com.prasoon.ledgerly.domain.model

data class MerchantTotal(
    val merchantName: String,
    val merchantVpa: String?,
    val totalPaise: Long,
    val transactionCount: Int,
    val lastTransactionAt: Long,
    val categoryId: Long?,
    val categoryName: String?
) {
    val formattedTotal: String
        get() = Transaction.formatAmount(totalPaise)

    val displayName: String
        get() = merchantName.ifBlank { merchantVpa ?: "Unknown Merchant" }
}