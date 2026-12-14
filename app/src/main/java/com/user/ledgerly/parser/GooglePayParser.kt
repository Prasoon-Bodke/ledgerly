package com.user.ledgerly.parser

import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Parser for Google Pay (GPay) UPI notifications.
 *
 * Example notification formats:
 * - "Sent ₹250.00 to john@paytm. UPI Ref: TXN1234567890"
 * - "Received ₹1,500.00 from sarah@gmail.com. UPI Ref: TXN1234567891"
 * - "₹500.00 sent to merchant@upi via Google Pay. Ref: TXN1234567892"
 * - "₹2,000.00 received from friend@okicici. Ref: TXN1234567893"
 */
@Singleton
class GooglePayParser @Inject constructor() : BaseUpiParser() {

    companion object {
        const val SENDER_PATTERNS = "GPAY|GOOGLE PAY|GOOGLEPAY|NA"
        private val AMOUNT_PATTERN = Pattern.compile(
            "(?:₹|rs\\.?)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
            Pattern.CASE_INSENSITIVE
        )
        private val SENT_PATTERN = Pattern.compile(
            "sent\\s*(?:to|on)\\s+([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)",
            Pattern.CASE_INSENSITIVE
        )
        private val RECEIVED_PATTERN = Pattern.compile(
            "received\\s*(?:from|by)\\s+([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)",
            Pattern.CASE_INSENSITIVE
        )
        private val REF_PATTERN = Pattern.compile(
            "(?:ref|reference|txn\\s*id)[\\s:]*([A-Za-z0-9]{8,})",
            Pattern.CASE_INSENSITIVE
        )
    }

    override fun canParse(sender: String, body: String): Boolean {
        val bodyLower = body.lowercase()
        // GPay notifications often come from "Google Pay" or generic sender
        return bodyLower.contains("google pay") ||
               bodyLower.contains("g pay") ||
               bodyLower.contains("gpay") ||
               bodyLower.contains("sent ₹") ||
               bodyLower.contains("received ₹")
    }

    override fun parse(sender: String, body: String): ParsedTransaction? {
        val amountPaise = extractAmount(body) ?: return null
        val upiRef = extractUpiRef(body) ?: return null
        val timestamp = System.currentTimeMillis() // Notifications don't have timestamp in body

        val isExpense = !body.lowercase().contains("received")
        val vpas = extractVpas(body)

        // Extract merchant/participant VPA
        val sentMatcher = SENT_PATTERN.matcher(body)
        val receivedMatcher = RECEIVED_PATTERN.matcher(body)

        var senderVpa: String? = null
        var receiverVpa: String? = null
        var receiverName: String? = null

        if (isExpense) {
            // Sent money
            if (sentMatcher.find()) {
                receiverVpa = cleanVpa(sentMatcher.group(1))
                receiverName = receiverVpa?.split("@")?.firstOrNull()
            } else if (vpas.isNotEmpty()) {
                receiverVpa = cleanVpa(vpas.last())
                receiverName = receiverVpa?.split("@")?.firstOrNull()
            }
            senderVpa = vpas.firstOrNull()
        } else {
            // Received money
            if (receivedMatcher.find()) {
                senderVpa = cleanVpa(receivedMatcher.group(1))
                receiverName = "You"
            } else if (vpas.isNotEmpty()) {
                senderVpa = cleanVpa(vpas.first())
            }
            receiverVpa = vpas.lastOrNull()
        }

        return ParsedTransaction(
            upiRef = upiRef,
            amountPaise = amountPaise,
            timestamp = timestamp,
            senderName = if (isExpense) "You" else (receiverName ?: "Google Pay"),
            senderVpa = senderVpa,
            receiverName = if (isExpense) (receiverName ?: "Unknown") else "You",
            receiverVpa = receiverVpa,
            bankName = "Google Pay",
            isExpense = isExpense,
            rawTextHash = computeHash(body)
        )
    }

    private fun cleanVpa(vpa: String): String {
        return vpa.trim().lowercase().trimEnd('.', ',', ';')
    }
}