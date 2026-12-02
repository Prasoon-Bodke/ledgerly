package com.prasoon.ledgerly.parser

import com.prasoon.ledgerly.domain.model.Transaction
import java.security.MessageDigest
import java.util.regex.Pattern

interface UpiParser {
    fun canParse(sender: String, body: String): Boolean
    fun parse(sender: String, body: String): ParsedTransaction?
}

data class ParsedTransaction(
    val upiRef: String,
    val amountPaise: Long,
    val timestamp: Long,
    val senderName: String?,
    val senderVpa: String?,
    val receiverName: String?,
    val receiverVpa: String?,
    val bankName: String?,
    val isExpense: Boolean,
    val rawTextHash: String
)

abstract class BaseUpiParser : UpiParser {
    protected val amountPattern = Pattern.compile(
        "(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE
    )
    protected val upiRefPattern = Pattern.compile(
        "(?:upi ref|ref|txn id|transaction id|utr)[\\s:]*([A-Za-z0-9]{10,})",
        Pattern.CASE_INSENSITIVE
    )
    protected val vpaPattern = Pattern.compile(
        "[a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+",
        Pattern.CASE_INSENSITIVE
    )
    protected val datePattern = Pattern.compile(
        "(\\d{1,2})[/-](\\d{1,2})[/-](\\d{2,4})[\\sT]*(\\d{1,2}):(\\d{2})(?::(\\d{2}))?",
        Pattern.CASE_INSENSITIVE
    )

    protected fun extractAmount(body: String): Long? {
        val matcher = amountPattern.matcher(body)
        if (matcher.find()) {
            val amountStr = matcher.group(1).replace(",", "")
            return Transaction.parseAmount(amountStr)
        }
        return null
    }

    protected fun extractUpiRef(body: String): String? {
        val matcher = upiRefPattern.matcher(body)
        if (matcher.find()) {
            return matcher.group(1).uppercase()
        }
        return null
    }

    protected fun extractVpas(body: String): List<String> {
        val matcher = vpaPattern.matcher(body)
        val vpas = mutableListOf<String>()
        while (matcher.find()) {
            vpas.add(matcher.group().lowercase())
        }
        return vpas
    }

    protected fun extractTimestamp(body: String): Long? {
        val matcher = datePattern.matcher(body)
        if (matcher.find()) {
            val day = matcher.group(1).toInt()
            val month = matcher.group(2).toInt() - 1 // 0-indexed
            val year = matcher.group(3).toInt()
            val hour = matcher.group(4).toInt()
            val minute = matcher.group(5).toInt()
            val second = matcher.group(6)?.toInt() ?: 0

            val fullYear = if (year < 100) year + 2000 else year
            return java.util.GregorianCalendar(fullYear, month, day, hour, minute, second).timeInMillis
        }
        return System.currentTimeMillis()
    }

    protected fun computeHash(text: String): String {
        return try {
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
                .joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            text.hashCode().toString()
        }
    }

    protected fun determineDirection(
        senderVpa: String?,
        receiverVpa: String?,
        myVpas: Set<String>
    ): Boolean {
        // Returns true if expense (money going out)
        val senderIsMe = senderVpa?.let { it in myVpas } ?: false
        val receiverIsMe = receiverVpa?.let { it in myVpas } ?: false

        if (senderIsMe && !receiverIsMe) return true  // I sent money
        if (!senderIsMe && receiverIsMe) return false // I received money
        return true // Default to expense
    }
}