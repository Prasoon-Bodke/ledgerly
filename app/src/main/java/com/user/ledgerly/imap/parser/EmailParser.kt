package com.user.ledgerly.imap.parser

import com.user.ledgerly.domain.model.TransactionType
import java.security.MessageDigest
import java.util.Locale
import java.util.regex.Pattern

/**
 * Parsed email transaction result with confidence score.
 */
data class ParsedEmailTransaction(
    val upiRef: String?,
    val cardLast4: String?,
    val amountPaise: Long,
    val type: TransactionType,
    val merchantRaw: String,
    val merchantClean: String,
    val timestamp: Long,
    val accountLast4: String?,
    val bankName: String?,
    val confidenceScore: Float, // 0.0 to 1.0
    val rawTextHash: String,
    val isOtpOrPromo: Boolean = false,
    val isFailedOrReversal: Boolean = false
) {
    val isValid: Boolean
        get() = !isOtpOrPromo && !isFailedOrReversal && confidenceScore >= 0.7f && (upiRef != null || cardLast4 != null)
}

/**
 * Base interface for email transaction parsers.
 */
interface EmailParser {
    fun canParse(sender: String, subject: String, body: String): Boolean
    fun parse(sender: String, subject: String, body: String): ParsedEmailTransaction?
}

/**
 * Base email parser with shared extraction logic and regex patterns.
 */
abstract class BaseEmailParser : EmailParser {
    protected val amountPattern: Pattern = Pattern.compile(
        "(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE
    )
    protected val upiRefPattern: Pattern = Pattern.compile(
        "(?:upi\\s*ref|ref|utr|transaction\\s*id|txn\\s*id)[\\s:]*([A-Za-z0-9]{10,})",
        Pattern.CASE_INSENSITIVE
    )
    protected val cardLast4Pattern: Pattern = Pattern.compile(
        "(?:card|ending)\\s*(?:xx|xxxx|\\*\\*)?(\\d{4})",
        Pattern.CASE_INSENSITIVE
    )
    protected val accountLast4Pattern: Pattern = Pattern.compile(
        "(?:a/c|account|acct)\\s*(?:xx|xxxx|\\*\\*)?(\\d{4})",
        Pattern.CASE_INSENSITIVE
    )

    protected fun extractAmount(body: String): Long? {
        val matcher = amountPattern.matcher(body)
        if (matcher.find()) {
            val group1 = matcher.group(1) ?: return null
            val amountStr = group1.replace(",", "")
            return parseAmount(amountStr)
        }
        return null
    }

    private fun parseAmount(amountStr: String): Long {
        val cleaned = amountStr.replace("[^0-9.]".toRegex(), "")
        val parts = cleaned.split(".")
        val rupees = parts[0].toLongOrNull() ?: 0
        val paise = if (parts.size > 1) {
            (parts[1] + "00").take(2).toLongOrNull() ?: 0
        } else 0
        return rupees * 100 + paise
    }

    protected fun extractUpiRef(body: String): String? {
        val matcher = upiRefPattern.matcher(body)
        if (matcher.find()) {
            return matcher.group(1)?.uppercase()
        }
        return null
    }

    protected fun extractCardLast4(body: String): String? {
        val matcher = cardLast4Pattern.matcher(body)
        if (matcher.find()) {
            return matcher.group(1)
        }
        return null
    }

    protected fun extractAccountLast4(body: String): String? {
        val matcher = accountLast4Pattern.matcher(body)
        if (matcher.find()) {
            return matcher.group(1)
        }
        return null
    }

    protected fun isOtpOrPromo(body: String, subject: String): Boolean {
        val combined = "$subject $body".lowercase()
        return combined.contains("otp") ||
               combined.contains("one time password") ||
               combined.contains("verification code") ||
               combined.contains("promo") ||
               combined.contains("offer") ||
               combined.contains("discount") ||
               combined.contains("cashback") ||
               combined.contains("reward") ||
               combined.contains("congratulations") ||
               combined.contains("winner") ||
               combined.contains("statement") ||
               combined.contains("newsletter")
    }

    protected fun isFailedOrReversal(body: String, subject: String): Boolean {
        val combined = "$subject $body".lowercase()
        return combined.contains("failed") ||
               combined.contains("declined") ||
               combined.contains("error") ||
               combined.contains("rejected") ||
               combined.contains("reversed") ||
               combined.contains("refund") ||
               combined.contains("cancellation") ||
               combined.contains("cancelled")
    }

    protected fun computeHash(text: String): String {
        return try {
            MessageDigest.getInstance("SHA-256")
                .digest(text.toByteArray())
                .joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            text.hashCode().toString()
        }
    }

    protected fun normalizeMerchant(raw: String): String {
        var value = raw.lowercase()
        listOf("okaxis", "ybl", "ibl", "upi", "paytm", "icici", "hdfc", "sbi", "kotak", "axis", "bank", "board")
            .forEach { handle -> value = value.replace("@$handle", " $handle") }
        return value
            .replace("\\s+".toRegex(), " ")
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word -> word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() } }
    }
}

/**
 * HDFC Bank Email Parser.
 */
class HdfcEmailParser : BaseEmailParser() {
    override fun canParse(sender: String, subject: String, body: String): Boolean {
        val upper = sender.uppercase()
        return upper.contains("HDFC") || upper.contains("HDFCBANK") || subject.contains("HDFC", ignoreCase = true)
    }

    override fun parse(sender: String, subject: String, body: String): ParsedEmailTransaction? {
        val isOtp = isOtpOrPromo(body, subject)
        val isReversal = isFailedOrReversal(body, subject)
        val amountPaise = extractAmount(body) ?: return null
        val upiRef = extractUpiRef(body)
        val cardLast4 = extractCardLast4(body)
        val accountLast4 = extractAccountLast4(body)

        val lowerBody = body.lowercase()
        val type = if (lowerBody.contains("credited") || lowerBody.contains("received")) {
            TransactionType.CREDIT
        } else {
            TransactionType.DEBIT
        }

        var merchantRaw = "Unknown"
        var merchantClean = "Unknown"

        val toPattern = Pattern.compile("to\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
        val matcher = toPattern.matcher(body)
        if (matcher.find()) {
            val group0 = matcher.group(0)
            if (group0 != null) {
                merchantRaw = group0.replace("to ", "").trim()
            }
            val group2 = matcher.group(2)
            if (group2 != null) {
                merchantClean = normalizeMerchant(group2)
            }
        }

        // Confidence score calculation
        var confidence = 0.5f
        if (upiRef != null || cardLast4 != null) confidence += 0.3f
        if (amountPaise > 0) confidence += 0.2f
        if (merchantClean != "Unknown") confidence += 0.1f

        return ParsedEmailTransaction(
            upiRef = upiRef,
            cardLast4 = cardLast4,
            amountPaise = amountPaise,
            type = type,
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            timestamp = System.currentTimeMillis(),
            accountLast4 = accountLast4,
            bankName = "HDFC Bank",
            confidenceScore = confidence.coerceAtMost(1.0f),
            rawTextHash = computeHash(body),
            isOtpOrPromo = isOtp,
            isFailedOrReversal = isReversal
        )
    }
}

/**
 * ICICI Bank Email Parser.
 */
class IciciEmailParser : BaseEmailParser() {
    override fun canParse(sender: String, subject: String, body: String): Boolean {
        val upper = sender.uppercase()
        return upper.contains("ICICI") || upper.contains("ICICIBANK") || subject.contains("ICICI", ignoreCase = true)
    }

    override fun parse(sender: String, subject: String, body: String): ParsedEmailTransaction? {
        val isOtp = isOtpOrPromo(body, subject)
        val isReversal = isFailedOrReversal(body, subject)
        val amountPaise = extractAmount(body) ?: return null
        val upiRef = extractUpiRef(body)
        val cardLast4 = extractCardLast4(body)
        val accountLast4 = extractAccountLast4(body)

        val lowerBody = body.lowercase()
        val type = if (lowerBody.contains("received") || lowerBody.contains("credited")) {
            TransactionType.CREDIT
        } else {
            TransactionType.DEBIT
        }

        var merchantRaw = "Unknown"
        var merchantClean = "Unknown"

        val toPattern = Pattern.compile("to\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
        val matcher = toPattern.matcher(body)
        if (matcher.find()) {
            val group0 = matcher.group(0)
            if (group0 != null) {
                merchantRaw = group0.replace("to ", "").trim()
            }
            val group2 = matcher.group(2)
            if (group2 != null) {
                merchantClean = normalizeMerchant(group2)
            }
        }

        var confidence = 0.5f
        if (upiRef != null || cardLast4 != null) confidence += 0.3f
        if (amountPaise > 0) confidence += 0.2f

        return ParsedEmailTransaction(
            upiRef = upiRef,
            cardLast4 = cardLast4,
            amountPaise = amountPaise,
            type = type,
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            timestamp = System.currentTimeMillis(),
            accountLast4 = accountLast4,
            bankName = "ICICI Bank",
            confidenceScore = confidence.coerceAtMost(1.0f),
            rawTextHash = computeHash(body),
            isOtpOrPromo = isOtp,
            isFailedOrReversal = isReversal
        )
    }
}

/**
 * Generic Receipt Fallback Email Parser.
 */
class GenericEmailParser : BaseEmailParser() {
    override fun canParse(sender: String, subject: String, body: String): Boolean {
        val combined = "$sender $subject $body".lowercase()
        return combined.contains("receipt") || combined.contains("paid") || combined.contains("payment") || combined.contains("invoice")
    }

    override fun parse(sender: String, subject: String, body: String): ParsedEmailTransaction? {
        val isOtp = isOtpOrPromo(body, subject)
        val isReversal = isFailedOrReversal(body, subject)
        val amountPaise = extractAmount(body) ?: return null
        val upiRef = extractUpiRef(body)
        val cardLast4 = extractCardLast4(body)
        val accountLast4 = extractAccountLast4(body)

        var confidence = 0.4f
        if (amountPaise > 0) confidence += 0.3f
        if (upiRef != null || cardLast4 != null) confidence += 0.2f

        val merchantName = sender.split("@").first().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

        return ParsedEmailTransaction(
            upiRef = upiRef,
            cardLast4 = cardLast4,
            amountPaise = amountPaise,
            type = TransactionType.DEBIT,
            merchantRaw = sender,
            merchantClean = merchantName,
            timestamp = System.currentTimeMillis(),
            accountLast4 = accountLast4,
            bankName = "Generic Email",
            confidenceScore = confidence.coerceAtMost(1.0f),
            rawTextHash = computeHash(body),
            isOtpOrPromo = isOtp,
            isFailedOrReversal = isReversal
        )
    }
}

/**
 * Email Parser Manager that routes to bank-specific parsers or generic fallback.
 */
class EmailParserManager(
    private val parsers: List<EmailParser> = listOf(
        HdfcEmailParser(),
        IciciEmailParser(),
        GenericEmailParser()
    )
) {
    fun parse(sender: String, subject: String, body: String): ParsedEmailTransaction? {
        for (parser in parsers) {
            if (parser.canParse(sender, subject, body)) {
                val result = parser.parse(sender, subject, body)
                if (result != null) {
                    return result
                }
            }
        }
        return null
    }
}