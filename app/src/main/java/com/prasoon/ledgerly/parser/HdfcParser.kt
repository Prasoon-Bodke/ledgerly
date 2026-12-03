package com.prasoon.ledgerly.parser

import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HdfcParser @Inject constructor() : BaseUpiParser() {

    companion object {
        const val SENDER_PATTERNS = "HDFC|HDFCBANK"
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

        // HDFC specific patterns
        val sentPattern = Pattern.compile(
            "debited.*?([0-9,]+(?:\\.[0-9]{1,2})?).*?UPI.*?to\\s+([^\\.]+)",
            Pattern.CASE_INSENSITIVE.or(Pattern.DOTALL)
        )
        val receivedPattern = Pattern.compile(
            "credited.*?([0-9,]+(?:\\.[0-9]{1,2})?).*?UPI.*?from\\s+([^\\.]+)",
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
                isExpense = true
            }
        } else if (receivedPattern.matcher(body).find()) {
            val matcher = receivedPattern.matcher(body)
            if (matcher.find()) {
                senderName = matcher.group(2).trim()
                receiverName = "You"
                isExpense = false
            }
        }

        // Assign VPAs
        if (vpas.size >= 2) {
            senderVpa = vpas[0]
            receiverVpa = vpas[1]
        } else if (vpas.size == 1) {
            if (isExpense) {
                receiverVpa = vpas[0]
            } else {
                senderVpa = vpas[0]
            }
        }

        return ParsedTransaction(
            upiRef = upiRef,
            amountPaise = amountPaise,
            timestamp = timestamp,
            senderName = senderName,
            senderVpa = senderVpa,
            receiverName = receiverName,
            receiverVpa = receiverVpa,
            bankName = "HDFC Bank",
            isExpense = isExpense,
            rawTextHash = computeHash(body)
        )
    }
}