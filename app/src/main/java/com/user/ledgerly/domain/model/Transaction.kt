package com.user.ledgerly.domain.model

import java.time.Instant

enum class TransactionType {
    DEBIT,
    CREDIT
}

data class Transaction(
    val id: Long = 0,
    val upiRef: String,                    // Legacy field for backward compatibility
    val amountPaise: Long,
    val currency: String = "INR",
    val timestamp: Long = System.currentTimeMillis(),
    val senderName: String? = null,
    val senderVpa: String? = null,
    val receiverName: String? = null,
    val receiverVpa: String? = null,
    val bankName: String? = null,
    val accountId: Long? = null,
    val categoryId: Long? = null,
    val notes: String? = null,
    val source: String = "MANUAL",         // SMS, NOTIFICATION, MANUAL, CSV, EMAIL
    val rawTextHash: String? = null,
    val isExpense: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),

    // New fields (Phase 2 - Room alignment)
    val type: TransactionType = TransactionType.DEBIT,
    val merchantRaw: String? = null,
    val merchantClean: String? = null,
    val upiRefNo: String? = null,          // Nullable unique UPI reference number
    val accountLast4: String? = null,
    val paymentApp: String? = null,
    val note: String? = null,
    val isRecurring: Boolean = false,
    val sourceId: String? = null,          // Stable dedupe ID: SHA-256(sender|smsTimestamp|body)
    val categoryLockedByUser: Boolean = false
) {
    val date: String
        get() = Instant.ofEpochMilli(timestamp).toString()

    val formattedAmount: String
        get() = formatAmount(amountPaise)

    val displayName: String
        get() = if (isExpense) {
            receiverName ?: receiverVpa ?: senderName ?: senderVpa ?: merchantClean ?: merchantRaw ?: "Unknown"
        } else {
            senderName ?: senderVpa ?: receiverName ?: receiverVpa ?: merchantClean ?: merchantRaw ?: "Unknown"
        }

    // Derived from type if isExpense not explicitly set
    val derivedIsExpense: Boolean
        get() = type == TransactionType.DEBIT

    companion object {
        fun formatAmount(paise: Long): String {
            val sign = if (paise < 0) "-" else ""
            val absPaise = kotlin.math.abs(paise)
            val digits = (absPaise / 100).toString()
            val grouped = if (digits.length <= 3) digits else {
                val last3 = digits.takeLast(3)
                val rest = digits.dropLast(3)
                val parts = mutableListOf<String>()
                var index = rest.length
                while (index > 0) {
                    val start = (index - 2).coerceAtLeast(0)
                    parts.add(0, rest.substring(start, index))
                    index = start
                }
                parts.joinToString(",") + "," + last3
            }
            val paisa = absPaise % 100
            return "${sign}₹${grouped}.${paisa.toString().padStart(2, '0')}"
        }

        fun parseAmount(amountStr: String): Long {
            val cleaned = amountStr.replace("[^0-9.]".toRegex(), "")
            val parts = cleaned.split(".")
            val rupees = parts[0].toLongOrNull() ?: 0
            val paise = if (parts.size > 1) {
                (parts[1] + "00").take(2).toLongOrNull() ?: 0
            } else 0
            return rupees * 100 + paise
        }
    }
}