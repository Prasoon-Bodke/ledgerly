package com.prasoon.ledgerly.parser

import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IciciParser @Inject constructor() : BaseUpiParser() {

    companion object {
        const val SENDER_PATTERNS = "ICICI|ICICIBANK"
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

        // ICICI specific patterns
        val sentPattern = Pattern.compile(
            "UPI.*?([0-9,]+(?:\\.[0-9]{1,2})?).*?sent to\\s+([^@]+)\\s+([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)",
            Pattern.CASE_INSENSITIVE.or(Pattern.DOTALL)
        )
        val receivedPattern = Pattern.compile(
            "UPI.*?([0-9,]+(?:\\.[0-9]{1,2})?).*?received from\\s+([^@]+)\\s+([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)",
            Pattern.CASE_INSENSITIVE.or(Pattern.DOTALL)
        )

        var senderName: String? = null
        var senderVpa: String? = null
        var receiverName: String? = null
        var receiverVpa: String? = null
        var isExpense = true

        if (sentPattern.matcher(body).find()) {
            val matcher = sentPattern.matcher(body)
            if (matcher.find()) {
                senderName = "You"
                receiverName = matcher.group(2).trim()
                receiverVpa = matcher.group(3).lowercase()
                isExpense = true
            }
        } else if (receivedPattern.matcher(body).find()) {
            val matcher = receivedPattern.matcher(body)
            if (matcher.find()) {
                senderName = matcher.group(2).trim()
                senderVpa = matcher.group(3).lowercase()
                receiverName = "You"
                isExpense = false
            }
        }

        // Assign remaining VPA if not set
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
            bankName = "ICICI Bank",
            isExpense = isExpense,
            rawTextHash = computeHash(body)
        )
    }
}