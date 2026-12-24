package com.user.ledgerly.domain.model

/**
 * A parsed transaction (typically from email capture) that needs user review
 * before being added to the main ledger.
 */
data class ReviewItem(
    val id: Long = 0,
    val merchantRaw: String,
    val merchantClean: String? = null,
    val amountPaise: Long,
    val isExpense: Boolean = true,
    val timestamp: Long = System.currentTimeMillis(),
    val source: String = "EMAIL",
    val paymentApp: String? = null,
    val accountLast4: String? = null,
    val upiRefNo: String? = null,
    val categoryId: Long? = null,
    val note: String? = null,
    val confidence: Float = 0.5f,
    val rawSubject: String? = null
) {
    val displayMerchant: String
        get() = merchantClean?.takeIf { it.isNotBlank() } ?: merchantRaw

    fun toTransaction(now: Long = System.currentTimeMillis()): Transaction {
        val merchant = displayMerchant
        return Transaction(
            upiRef = upiRefNo ?: "REVIEW-$id-$now",
            amountPaise = amountPaise,
            timestamp = timestamp,
            senderName = if (!isExpense) merchant else null,
            receiverName = if (isExpense) merchant else null,
            bankName = paymentApp,
            categoryId = categoryId,
            notes = note,
            note = note,
            source = source,
            isExpense = isExpense,
            createdAt = now,
            updatedAt = now,
            type = if (isExpense) TransactionType.DEBIT else TransactionType.CREDIT,
            merchantRaw = merchantRaw,
            merchantClean = merchant,
            upiRefNo = upiRefNo,
            accountLast4 = accountLast4,
            paymentApp = paymentApp
        )
    }
}
