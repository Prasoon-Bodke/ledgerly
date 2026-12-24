package com.user.ledgerly.imap

import com.user.ledgerly.parser.ParserManager.ParsedTransaction
import com.user.ledgerly.domain.model.Transaction
import java.security.MessageDigest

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
class ImapParser : UpiParser {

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
        val upiRef = extractUpiRef(body)
        if (upiRef.isNullOrEmpty()) {
            return null
        }

        // Extract amount
        val amountPaise = extractAmount(body)
        if (amountPaise == null) {
            return null
        }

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
     * Extract UPI reference number from email body.
     * Looks for patterns like "UPI Ref: ABC1234567", "Ref ID: XYZ789", etc.
     */
    private fun extractUpiRef(body: String): String {
        val lowerBody = body.lowercase()

        // Pattern 1: "UPI Ref: XXXXXXX" or "upi ref: XXXXXXX"
        val refPattern1 = Pattern.compile(
            "(?:upi\\s*ref|ref|transaction\\s*id)[\\s:]*([A-Za-z0-9]{10,})",
            Pattern.CASE_INSENSITIVE
        )
        val matcher1 = refPattern1.matcher(lowerBody)
        if (matcher1.find()) {
            return matcher1.group(1).uppercase()
        }

        // Pattern 2: "Ref ID: XXXXXXX"
        val refPattern2 = Pattern.compile(
            "(?:ref\\s*id|txn\\s*id)[\\s:]*([A-Za-z0-9]{10,})",
            Pattern.CASE_INSENSITIVE
        )
        val matcher2 = refPattern2.matcher(lowerBody)
        if (matcher2.find()) {
            return matcher2.group(1).uppercase()
        }

        // Pattern 3: Look for 10+ character alphanumeric string after "reference"
        val refPattern3 = Pattern.compile(
            "(?:reference|ref)[\\s:]*([A-Za-z0-9]{10,})",
            Pattern.CASE_INSENSITIVE
        )
        val matcher3 = refPattern3.matcher(lowerBody)
        if (matcher3.find()) {
            return matcher3.group(1).uppercase()
        }

        // If no specific UPI ref found, use sender + timestamp hash as fallback
        return "${sender.hashCode()}${System.currentTimeMillis()}".substring(0, 16).uppercase()
    }

    /**
     * Extract amount in paise from email body.
     * Looks for ₹, INR, Rs patterns with amounts.
     */
    private fun extractAmount(body: String): Long? {
        val lowerBody = body.lowercase()
        val amountPattern = Pattern.compile(
            "(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
            Pattern.CASE_INSENSITIVE
        )
        val matcher = amountPattern.matcher(lowerBody)
        if (matcher.find()) {
            val amountStr = matcher.group(1).replace(",", "")
            return Transaction.parseAmount(amountStr)
        }
        return null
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
            val name = matcher.group(1).trim()
            if (name.isNotEmpty() && name !in vpas) {
                return name.capitalize()
            }
        }

        // Fallback: use first VPA display name
        return vpas.firstOrNull()?.let { vpa ->
            vpa.split("@").first().capitalize()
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
            val name = matcher.group(1).trim()
            if (name.isNotEmpty()) {
                return name.capitalize()
            }
        }

        // Fallback: last VPA's display name
        return vpas.lastOrNull()?.let { vpa ->
            vpa.split("@").first().capitalize()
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

    /**
     * Determine if transaction is expense (DEBIT) or income (CREDIT).
     * Same logic as BaseUpiParser.determineDirection().
     */
    private fun determineDirection(
        senderVpa: String?,
        receiverVpa: String?,
        myVpas: Set<String>
    ): Boolean {
        val senderIsMe = senderVpa?.let { it in myVpas } ?: false
        val receiverIsMe = receiverVpa?.let { it in myVpas } ?: false

        if (senderIsMe && !receiverIsMe) return true  // I sent money
        if (!senderIsMe && receiverIsMe) return false // I received money
        return true // Default to expense
    }

    /**
     * Compute SHA-256 hash of text for dedupe tracking.
     * Same logic as BaseUpiParser.computeHash().
     */
    private fun computeHash(text: String): String {
        return try {
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
                .joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            text.hashCode().toString()
        }
    }

    /**
     * Extract VPA list from body.
     */
    private fun extractVpas(body: String): List<String> {
        val matcher = Pattern.compile(
            "[a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+",
            Pattern.CASE_INSENSITIVE
        ).matcher(body)
        val vpas = mutableListOf<String>()
        while (matcher.find()) {
            vpas.add(matcher.group().lowercase())
        }
        return vpas
    }
}