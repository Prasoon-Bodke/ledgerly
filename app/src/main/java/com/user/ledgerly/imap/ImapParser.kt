package com.user.ledgerly.imap

import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.parser.BaseUpiParser
import com.user.ledgerly.parser.ParsedTransaction
import com.user.ledgerly.parser.UpiParser
import java.security.MessageDigest
import java.util.Locale
import java.util.regex.Pattern

/**
 * IMAP-specific parser that implements the UpiParser interface.
 * Parses email bodies from IMAP-fetched emails to extract UPI transaction data.
 *
 * Key rules:
 * - Only processes text/plain body parts
 * - Never processes attachments
 * - Strips HTML, keeps only plain text
 * - Hashes raw body for dedupe tracking (never logs raw text)
 * - Uses same parser logic as SMS/notification parsers
 */
class ImapParser : BaseUpiParser() {

    companion object {
        // Keywords that indicate this is a UPI transaction email
        private val upiKeywords = listOf("upi", "upi ref", "transaction", "debited", "credited", "sent", "received")
    }

    override fun canParse(sender: String, body: String): Boolean {
        // IMAP parser can parse any email that contains UPI-related content
        val lowerBody = body.lowercase()
        return upiKeywords.any { lowerBody.contains(it) }
    }

    override fun parse(sender: String, body: String): ParsedTransaction? {
        // Extract UPI reference number
        val upiRef = extractUpiRef(body) ?: "${sender.hashCode()}${System.currentTimeMillis()}".take(16).uppercase()

        // Extract amount
        val amountPaise = extractAmount(body) ?: return null

        // Extract VPA/sender and receiver info from email
        val vpas = extractVpas(body)
        val senderName: String? = extractSenderName(body, vpas)
        val receiverName: String? = extractReceiverName(body, vpas)
        val senderVpa: String? = extractSenderVpa(body, vpas)
        val receiverVpa: String? = extractReceiverVpa(body, vpas)
        val bankName: String? = extractBankName(body)

        // Determine if expense (money going out) or income
        val isExpense = determineDirection(senderVpa, receiverVpa, emptySet())

        // Compute hash of raw body for dedupe tracking (never logs raw text)
        val rawTextHash = computeHash(body)

        return ParsedTransaction(
            upiRef = upiRef,
            amountPaise = amountPaise,
            timestamp = System.currentTimeMillis(),
            senderName = senderName,
            senderVpa = senderVpa,
            receiverName = receiverName,
            receiverVpa = receiverVpa,
            bankName = bankName,
            isExpense = isExpense,
            rawTextHash = rawTextHash
        )
    }

    /**
     * Extract sender name from email body.
     * Looks for "From: ..." or "Sender: ..." patterns.
     */
    private fun extractSenderName(body: String, vpas: List<String>): String? {
        val lowerBody = body.lowercase()

        // Look for "From: ..." pattern
        val fromPattern = Pattern.compile("(?:from|sender)[\\s:]+(.+?)(?:\\n|$)", Pattern.CASE_INSENSITIVE)
        val matcher = fromPattern.matcher(lowerBody)
        if (matcher.find()) {
            val name = matcher.group(1)?.trim()
            if (!name.isNullOrEmpty() && name !in vpas) {
                return name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            }
        }

        // Fallback: use first VPA display name
        return vpas.firstOrNull()?.let { vpa ->
            vpa.split("@").first().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
    }

    /**
     * Extract receiver name from email body.
     * Looks for "To: ...", "Paid to...", "Paid via..." patterns.
     */
    private fun extractReceiverName(body: String, vpas: List<String>): String? {
        val lowerBody = body.lowercase()

        // Look for "To:" or "Paid to" patterns
        val toPattern = Pattern.compile("(?:to|paid\\s+to)[\\s:]+(.+?)(?:\\n|$)", Pattern.CASE_INSENSITIVE)
        val matcher = toPattern.matcher(lowerBody)
        if (matcher.find()) {
            val name = matcher.group(1)?.trim()
            if (!name.isNullOrEmpty()) {
                return name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            }
        }

        // Fallback: last VPA's display name
        return vpas.lastOrNull()?.let { vpa ->
            vpa.split("@").first().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
    }

    /**
     * Extract sender VPA from email body.
     */
    private fun extractSenderVpa(body: String, vpas: List<String>): String? {
        // First check for explicit sender VPA patterns
        val senderVpaPattern = Pattern.compile(
            "[a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+",
            Pattern.CASE_INSENSITIVE
        )
        val matcher = senderVpaPattern.matcher(body)
        val foundVpas = mutableListOf<String>()
        while (matcher.find()) {
            foundVpas.add(matcher.group().lowercase())
        }

        // Return first VPA that's not the receiver
        return foundVpas.firstOrNull()
    }

    /**
     * Extract receiver VPA from email body.
     */
    private fun extractReceiverVpa(body: String, vpas: List<String>): String? {
        val lowerBody = body.lowercase()
        val vpaPattern = Pattern.compile(
            "[a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+",
            Pattern.CASE_INSENSITIVE
        )
        val matcher = vpaPattern.matcher(lowerBody)
        val foundVpas = mutableListOf<String>()
        while (matcher.find()) {
            foundVpas.add(matcher.group().lowercase())
        }

        // Return last VPA (typically the receiver)
        return foundVpas.lastOrNull()
    }

    /**
     * Extract bank name from email headers or body.
     */
    private fun extractBankName(body: String): String? {
        val lowerBody = body.lowercase()
        return when {
            lowerBody.contains("hdfc") || lowerBody.contains("hdfcbank") -> "HDFC Bank"
            lowerBody.contains("icici") || lowerBody.contains("icicibank") -> "ICICI Bank"
            lowerBody.contains("sbi") || lowerBody.contains("state bank") -> "State Bank of India"
            lowerBody.contains("axis") || lowerBody.contains("axisbank") -> "Axis Bank"
            lowerBody.contains("kotak") || lowerBody.contains("kotakbank") -> "Kotak Mahindra Bank"
            lowerBody.contains("paytm") -> "Paytm"
            lowerBody.contains("phonepe") -> "PhonePe"
            lowerBody.contains("gpay") || lowerBody.contains("google pay") -> "Google Pay"
            else -> null
        }
    }
}