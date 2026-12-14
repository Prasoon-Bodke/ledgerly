package com.user.ledgerly.parser

import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GenericUpiParser @Inject constructor() : BaseUpiParser() {

    override fun canParse(sender: String, body: String): Boolean {
        return body.contains("UPI", true) || body.contains("upi", true)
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

        // Try to determine direction from keywords
        val lowerBody = body.lowercase()
        if (lowerBody.contains("sent") || lowerBody.contains("paid") ||
            lowerBody.contains("debited") || lowerBody.contains("transfer to")) {
            isExpense = true
            senderName = "You"
        } else if (lowerBody.contains("received") || lowerBody.contains("credited") ||
                   lowerBody.contains("transfer from")) {
            isExpense = false
            receiverName = "You"
        }

        // Try to extract names and VPAs
        val nameVpaPattern = Pattern.compile(
            "(?:to|from)\\s+([^@\\s]+)\\s+([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)",
            Pattern.CASE_INSENSITIVE
        )
        val matcher = nameVpaPattern.matcher(body)
        val found = mutableListOf<Pair<String, String>>()
        while (matcher.find()) {
            found.add(matcher.group(1).trim() to matcher.group(2).lowercase())
        }

        if (found.size >= 1) {
            if (isExpense) {
                receiverName = found[0].first
                receiverVpa = found[0].second
            } else {
                senderName = found[0].first
                senderVpa = found[0].second
            }
        }
        if (found.size >= 2) {
            if (isExpense) {
                senderName = found[1].first
                senderVpa = found[1].second
            } else {
                receiverName = found[1].first
                receiverVpa = found[1].second
            }
        }

        // Fallback to extracted VPAs
        if (isExpense) {
            if (receiverVpa == null && vpas.isNotEmpty()) {
                receiverVpa = vpas.firstNotNullOfOrNull { it.takeIf { vpa -> vpa != senderVpa } }
            }
            if (senderVpa == null && vpas.size >= 2) {
                senderVpa = vpas.firstOrNull { it != receiverVpa }
            }
        } else {
            if (senderVpa == null && vpas.isNotEmpty()) {
                senderVpa = vpas.firstNotNullOfOrNull { it.takeIf { vpa -> vpa != receiverVpa } }
            }
            if (receiverVpa == null && vpas.size >= 2) {
                receiverVpa = vpas.firstOrNull { it != senderVpa }
            }
        }

        // Extract bank name from sender
        val bankName = when {
            sender.contains("HDFC", true) -> "HDFC Bank"
            sender.contains("ICICI", true) -> "ICICI Bank"
            sender.contains("SBI", true) || sender.contains("STATE BANK", true) -> "State Bank of India"
            sender.contains("AXIS", true) -> "Axis Bank"
            sender.contains("KOTAK", true) -> "Kotak Mahindra Bank"
            sender.contains("PNB", true) || sender.contains("PUNJAB NATIONAL", true) -> "Punjab National Bank"
            sender.contains("BOB", true) || sender.contains("BANK OF BARODA", true) -> "Bank of Baroda"
            sender.contains("CANARA", true) -> "Canara Bank"
            sender.contains("UNION", true) -> "Union Bank of India"
            sender.contains("INDUSIND", true) -> "IndusInd Bank"
            sender.contains("YES BANK", true) -> "Yes Bank"
            sender.contains("IDFC", true) -> "IDFC First Bank"
            sender.contains("FEDERAL", true) -> "Federal Bank"
            sender.contains("RBL", true) -> "RBL Bank"
            sender.contains("PAYTM", true) -> "Paytm Payments Bank"
            sender.contains("PHONEPE", true) -> "PhonePe"
            sender.contains("GPAY", true) || sender.contains("GOOGLE PAY", true) -> "Google Pay"
            sender.contains("AMAZON", true) -> "Amazon Pay"
            else -> "Unknown Bank"
        }

        return ParsedTransaction(
            upiRef = upiRef,
            amountPaise = amountPaise,
            timestamp = timestamp,
            senderName = senderName,
            senderVpa = senderVpa,
            receiverName = receiverName,
            receiverVpa = receiverVpa,
            bankName = bankName,
            isExpense = isExpense,
            rawTextHash = computeHash(body)
        )
    }
}