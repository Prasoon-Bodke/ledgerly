package com.prasoon.ledgerly.domain.model

data class MerchantRule(
    val id: Long = 0,
    val merchantName: String, // Pattern to match (case-insensitive contains)
    val merchantVpa: String? = null, // Optional VPA pattern
    val categoryId: Long,
    val isActive: Boolean = true,
    val priority: Int = 0, // Higher = more specific, checked first
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun matches(transaction: Transaction): Boolean {
        val nameMatch = merchantName.isNotBlank() &&
            (transaction.receiverName?.contains(merchantName, true) == true ||
             transaction.senderName?.contains(merchantName, true) == true)
        val vpaMatch = merchantVpa?.isNotBlank() == true &&
            (transaction.receiverVpa?.contains(merchantVpa!!, true) == true ||
             transaction.senderVpa?.contains(merchantVpa!!, true) == true)
        return isActive && (nameMatch || vpaMatch)
    }
}