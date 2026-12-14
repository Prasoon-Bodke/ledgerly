package com.user.ledgerly.parser

import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Parser for PhonePe UPI notifications.
 *
 * Example notification formats:
 * - "₹250.00 paid to john@paytm. Ref: TXN1234567890"
 * - "₹1,500.00 received from sarah upi. Ref: TXN1234567891"
 * - "Payment of ₹500.00 to merchant completed via PhonePe. UPI Ref: TXN1234567892"
 * - "₹2,000.00 credited to your account from friend via PhonePe. Ref: TXN1234567893"
 */
@Singleton
class PhonePeParser @Inject constructor() : BaseUpiParser() {

    companion object {
        const val SENDER_PATTERNS = "PHONEPE|PAYTM|NA"
        private val PAID_TO_PATTERN = Pattern.compile(
            "(?:paid\\s+to|to)\\s+([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)",
            Pattern.CASE_INSENSITIVE
        )
        private val RECEIVED_FROM_PATTERN = Pattern.compile(
            "(?:received\\s+from|from)\\s+([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)",
            Pattern.CASE_INSENSITIVE
        )
        private val PAID_PATTERN = Pattern.compile(
            "paid\\s+(?:to\\s+)?([a-zA-Z0-9._@\\s-]+?)(?:\\.|Ref:|UPI|$)",
            Pattern.CASE_INSENSITIVE
        )
    }

    override fun canParse(sender: String, body: String): Boolean {
        val bodyLower = body.lowercase()
        val senderLower = sender.lowercase()
        // PhonePe notifications come from PhonePe or Paytm senders.
        return senderLower.contains("phonepe") ||
               senderLower.contains("paytm") ||
               bodyLower.contains("phonepe") ||
               bodyLower.contains("paytm") ||
               (bodyLower.contains("₹") && bodyLower.contains("ref:") &&
                   (bodyLower.contains("paid to") || bodyLower.contains("received from")))
    }

    override fun parse(sender: String, body: String): ParsedTransaction? {
        val amountPaise = extractAmount(body) ?: return null
        val upiRef = extractUpiRef(body) ?: return null
        val timestamp = System.currentTimeMillis()

        val isExpense = !body.lowercase().contains("received") &&
                         !body.lowercase().contains("credited")
        val vpas = extractVpas(body)

        // Extract merchant/participant VPA
        val paidToMatcher = PAID_TO_PATTERN.matcher(body)
        val receivedFromMatcher = RECEIVED_FROM_PATTERN.matcher(body)

        var senderVpa: String? = null
        var receiverVpa: String? = null
        var receiverName: String? = null

        if (isExpense) {
            // Sent money
            if (paidToMatcher.find()) {
                receiverVpa = cleanVpa(paidToMatcher.group(1))
                receiverName = receiverVpa?.split("@")?.firstOrNull()
            } else if (vpas.isNotEmpty()) {
                receiverVpa = cleanVpa(vpas.last())
                receiverName = receiverVpa?.split("@")?.firstOrNull()
            }
            senderVpa = vpas.firstOrNull()
        } else {
            // Received money
            if (receivedFromMatcher.find()) {
                senderVpa = cleanVpa(receivedFromMatcher.group(1))
            } else if (vpas.isNotEmpty()) {
                senderVpa = cleanVpa(vpas.first())
            }
            receiverVpa = vpas.lastOrNull()
        }

        return ParsedTransaction(
            upiRef = upiRef,
            amountPaise = amountPaise,
            timestamp = timestamp,
            senderName = if (isExpense) "You" else "PhonePe",
            senderVpa = senderVpa,
            receiverName = if (isExpense) (receiverName ?: "Unknown") else "You",
            receiverVpa = receiverVpa,
            bankName = "PhonePe",
            isExpense = isExpense,
            rawTextHash = computeHash(body)
        )
    }

    private fun cleanVpa(vpa: String): String {
        return vpa.trim().lowercase().trimEnd('.', ',', ';')
    }
}