package com.prasoon.ledgerly.parser

import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KotakParser @Inject constructor() : BaseUpiParser() {

    companion object {
        const val SENDER_PATTERNS = "KOTAK|KOTAKBANK"
    }

    override fun canParse(sender: String, body: String): Boolean {
        val senderUpper = sender.uppercase()
        return SENDER_PATTERNS.split("|").any { senderUpper.contains(it) } &&
               (body.contains("UPI", true) || body.contains("upi", true))
    }

    override fun parse(sender: String, body: String): ParsedTransaction? {
        val upiRef = extractUpiRef(body) ?: return null
        val amountPaise = extractAmount(body) ?: return null
        val timestamp = extractTimestamp(body) ?: System.currentTimeMillis()
        val vpas = extractVpas(body)

        var senderName: String? = null
        var senderVpa: String? = null
        var receiverName: String? = null
        var receiverVpa: String? = null
        var isExpense = true

        if (body.contains("sent", true) || body.contains("paid", true) || body.contains("debited", true)) {
            isExpense = true
            senderName = "You"
            val namePattern = Pattern.compile("to\\s+([^@]+)\\s+([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = namePattern.matcher(body)
            if (matcher.find()) {
                receiverName = matcher.group(1).trim()
                receiverVpa = matcher.group(2).lowercase()
            }
        } else if (body.contains("received", true) || body.contains("credited", true)) {
            isExpense = false
            receiverName = "You"
            val namePattern = Pattern.compile("from\\s+([^@]+)\\s+([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = namePattern.matcher(body)
            if (matcher.find()) {
                senderName = matcher.group(1).trim()
                senderVpa = matcher.group(2).lowercase()
            }
        }

        if (senderVpa == null && vpas.isNotEmpty()) {
            senderVpa = vpas.firstOrNull { it != receiverVpa }
        }
        if (receiverVpa == null && vpas.size >= 2) {
            receiverVpa = vpas.find { it != senderVpa }
        }

        return ParsedTransaction(
            upiRef = upiRef,
            amountPaise = amountPaise,
            timestamp = timestamp,
            senderName = senderName,
            senderVpa = senderVpa,
            receiverName = receiverName,
            receiverVpa = receiverVpa,
            bankName = "Kotak Mahindra Bank",
            isExpense = isExpense,
            rawTextHash = computeHash(body)
        )
    }
}