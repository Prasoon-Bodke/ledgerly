package com.user.ledgerly.parser

import com.user.ledgerly.domain.model.TransactionType
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import java.util.regex.Pattern

enum class SmsRejectReason {
    SENDER_NOT_ALLOWED,
    MISSING_TIMESTAMP,
    INVALID_TRANSACTION_DATE,
    PREVIOUS_DAY_TRANSACTION,
    OTP,
    PROMO,
    REQUEST,
    MANDATE,
    BILL_DUE,
    BALANCE_ONLY,
    FAILED,
    NO_AMOUNT,
    UNCLEAR_DIRECTION,
    MISSING_UPI_IDENTIFIER,
    MISSING_COUNTERPARTY_AND_REF
}

sealed class StrictSmsResult {
    data class Accepted(
        val amountPaise: Long,
        val type: TransactionType,
        val timestamp: Long,
        val counterpartyRaw: String?,
        val counterpartyClean: String,
        val upiRef: String?,
        val accountLast4: String?,
        val vpa: String?,
        val bankName: String?,
        val sourceId: String,
        val rawTextHash: String
    ) : StrictSmsResult()

    data class Rejected(val reason: SmsRejectReason) : StrictSmsResult()
}

/**
 * Single source of truth for strict SMS allowlist, direction, rejection keywords,
 * and counterparty extraction. Never logs message content.
 */
object SmsFilterRules {

    /** Bank sender ID tokens built from the REAL bank samples in sample-sms/masked.txt. */
    val ALLOWED_BANK_SENDER_TOKENS: Set<String> = setOf(
        "HDFC",
        "HDFCBANK",
        "ICICI",
        "ICICIBANK",
        "SBI",
        "AXIS",
        "AXISBANK",
        "KOTAK",
        "KOTAKBANK"
    )

    val REJECTION_KEYWORDS: Map<SmsRejectReason, List<Regex>> = linkedMapOf(
        SmsRejectReason.OTP to listOf(
            Regex("\\botp\\b", RegexOption.IGNORE_CASE),
            Regex("one[\\s-]?time\\s+password", RegexOption.IGNORE_CASE),
            Regex("verification\\s+code", RegexOption.IGNORE_CASE),
            Regex("do\\s+not\\s+share", RegexOption.IGNORE_CASE),
            Regex("\\bpin\\b.*changed", RegexOption.IGNORE_CASE)
        ),
        SmsRejectReason.FAILED to listOf(
            Regex("\\bfailed\\b", RegexOption.IGNORE_CASE),
            Regex("\\bdeclined\\b", RegexOption.IGNORE_CASE),
            Regex("\\breversed\\b", RegexOption.IGNORE_CASE),
            Regex("\\breversal\\b", RegexOption.IGNORE_CASE),
            Regex("\\bunsuccessful\\b", RegexOption.IGNORE_CASE),
            Regex("\\bcancelled\\b", RegexOption.IGNORE_CASE),
            Regex("\\bcanceled\\b", RegexOption.IGNORE_CASE),
            Regex("\\brejected\\b", RegexOption.IGNORE_CASE)
        ),
        SmsRejectReason.REQUEST to listOf(
            Regex("collect\\s+request", RegexOption.IGNORE_CASE),
            Regex("request\\s+money", RegexOption.IGNORE_CASE),
            Regex("has\\s+requested", RegexOption.IGNORE_CASE),
            Regex("payment\\s+request", RegexOption.IGNORE_CASE),
            Regex("approve\\s+to\\s+pay", RegexOption.IGNORE_CASE)
        ),
        SmsRejectReason.MANDATE to listOf(
            Regex("\\bmandate\\b", RegexOption.IGNORE_CASE),
            Regex("\\bautopay\\b", RegexOption.IGNORE_CASE),
            Regex("auto[\\s-]?debit\\s+scheduled", RegexOption.IGNORE_CASE),
            Regex("will\\s+be\\s+debited", RegexOption.IGNORE_CASE),
            Regex("standing\\s+instruction", RegexOption.IGNORE_CASE)
        ),
        SmsRejectReason.BILL_DUE to listOf(
            Regex("bill\\s+(?:is\\s+)?due", RegexOption.IGNORE_CASE),
            Regex("due\\s+date", RegexOption.IGNORE_CASE),
            Regex("payment\\s+reminder", RegexOption.IGNORE_CASE),
            Regex("minimum\\s+amount\\s+due", RegexOption.IGNORE_CASE),
            Regex("total\\s+amount\\s+due", RegexOption.IGNORE_CASE),
            Regex("\\boverdue\\b", RegexOption.IGNORE_CASE),
            Regex("pay\\s+before", RegexOption.IGNORE_CASE),
            Regex("emi\\s+due", RegexOption.IGNORE_CASE)
        ),
        SmsRejectReason.PROMO to listOf(
            Regex("\\boffer\\b", RegexOption.IGNORE_CASE),
            Regex("\\bpromo\\b", RegexOption.IGNORE_CASE),
            Regex("\\bdiscount\\b", RegexOption.IGNORE_CASE),
            Regex("\\bcashback\\b", RegexOption.IGNORE_CASE),
            Regex("\\breward", RegexOption.IGNORE_CASE),
            Regex("congratulations", RegexOption.IGNORE_CASE),
            Regex("\\bwinner\\b", RegexOption.IGNORE_CASE),
            Regex("pre[\\s-]?approved", RegexOption.IGNORE_CASE),
            Regex("instant\\s+loan", RegexOption.IGNORE_CASE),
            Regex("personal\\s+loan", RegexOption.IGNORE_CASE),
            Regex("credit\\s+card\\s+offer", RegexOption.IGNORE_CASE),
            Regex("apply\\s+now", RegexOption.IGNORE_CASE),
            Regex("click\\s+here", RegexOption.IGNORE_CASE),
            Regex("refer\\s+a\\s+friend", RegexOption.IGNORE_CASE),
            Regex("flat\\s+\\d+%?\\s*off", RegexOption.IGNORE_CASE)
        )
    )

    val DEBIT_PATTERNS: List<Regex> = listOf(
        Regex("\\bdebited\\b", RegexOption.IGNORE_CASE),
        Regex("\\bsent\\b", RegexOption.IGNORE_CASE),
        Regex("\\bpaid\\b", RegexOption.IGNORE_CASE),
        Regex("transferred\\s+to", RegexOption.IGNORE_CASE),
        Regex("transfer\\s+to", RegexOption.IGNORE_CASE),
        Regex("\\bspent\\b", RegexOption.IGNORE_CASE),
        Regex("\\bwithdrawn\\b", RegexOption.IGNORE_CASE),
        Regex("\\bdr\\.?\\b", RegexOption.IGNORE_CASE)
    )

    val CREDIT_PATTERNS: List<Regex> = listOf(
        Regex("\\bcredited\\b", RegexOption.IGNORE_CASE),
        Regex("\\breceived\\b", RegexOption.IGNORE_CASE),
        Regex("\\bdeposited\\b", RegexOption.IGNORE_CASE),
        Regex("\\brefund(?:ed)?\\b", RegexOption.IGNORE_CASE),
        Regex("\\bcr\\.?\\b", RegexOption.IGNORE_CASE)
    )

    private val BALANCE_ONLY_PATTERN = Regex(
        "\\b(?:avl|available|current|closing|a/c)\\s+(?:bal|balance)\\b|\\bbalance\\s+is\\b",
        RegexOption.IGNORE_CASE
    )

    private val AMOUNT_PATTERN: Pattern = Pattern.compile(
        "(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE
    )

    private val UPI_REF_12_PATTERN: Pattern = Pattern.compile(
        "(?:upi\\s*ref(?:\\s*no\\.?)?|ref(?:\\s*no\\.?)?|utr|txn\\s*id|transaction\\s*id)[\\s.:#-]*([0-9]{12})\\b",
        Pattern.CASE_INSENSITIVE
    )

    private val STANDALONE_12_DIGIT_WITH_UPI: Pattern = Pattern.compile(
        "\\b([0-9]{12})\\b"
    )

    private val VPA_PATTERN: Pattern = Pattern.compile(
        "\\b([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)\\b"
    )

    private val ACCOUNT_LAST4_PATTERN: Pattern = Pattern.compile(
        "(?:a/c|acct|account|card)\\s*(?:no\\.?\\s*)?(?:xx|x|\\*)+\\s*(\\d{4})\\b",
        Pattern.CASE_INSENSITIVE
    )

    private val INFO_UPI_CR_DR_PATTERN: Pattern = Pattern.compile(
        "info\\s*:\\s*upi/(?:cr|dr)/([0-9]{12})/([^/.,;\\n]+)",
        Pattern.CASE_INSENSITIVE
    )

    private val TO_COUNTERPARTY_PATTERN: Pattern = Pattern.compile(
        "\\b(?:paid|sent|debited|transferred|transfer)?\\s*to\\s+([^.,;\\n]{2,48})",
        Pattern.CASE_INSENSITIVE
    )

    private val FROM_COUNTERPARTY_PATTERN: Pattern = Pattern.compile(
        "\\b(?:received|credited|transferred|transfer)?\\s*from\\s+([^.,;\\n]{2,48})",
        Pattern.CASE_INSENSITIVE
    )

    private val IST: ZoneId = ZoneId.of("Asia/Kolkata")

    private val TX_DATE_NUMERIC_DMY: Pattern = Pattern.compile(
        "\\b(\\d{1,2})[/-](\\d{1,2})[/-](\\d{2,4})(?:[\\sT,]+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?)?\\b"
    )

    private val TX_DATE_ISO_YMD: Pattern = Pattern.compile(
        "\\b(\\d{4})-(\\d{1,2})-(\\d{1,2})(?:[\\sT,]+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?)?\\b"
    )

    private val TX_DATE_ALPHA_DMY: Pattern = Pattern.compile(
        "\\b(\\d{1,2})[\\s/-]+(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*[\\s/-]+(\\d{2,4})(?:[\\sT,]+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?)?\\b",
        Pattern.CASE_INSENSITIVE
    )

    private val STOP_WORDS = setOf(
        "your", "my", "our", "the", "a", "an", "account", "a/c", "upi", "bank", "on", "at", "via"
    )

    fun isBankSenderAllowed(
        sender: String,
        allowAllSenders: Boolean = false,
        debugAllowedNumbers: Set<String> = emptySet()
    ): Boolean {
        if (allowAllSenders) return true
        val trimmed = sender.trim()
        if (trimmed.isEmpty()) return false
        if (debugAllowedNumbers.any { it.isNotBlank() && trimmed.endsWith(it.trim()) }) {
            return true
        }
        // Reject pure phone numbers (e.g. +919876543210 or 9876543210)
        val digitsOnly = trimmed.filter { it.isDigit() }
        if (digitsOnly.length >= 7 && trimmed.none { it.isLetter() }) return false

        val normalized = trimmed.uppercase(Locale.US)
        return ALLOWED_BANK_SENDER_TOKENS.any { token -> normalized.contains(token) }
    }

    fun evaluate(
        sender: String,
        body: String,
        smsTimestamp: Long?,
        allowAllSenders: Boolean = false,
        debugAllowedNumbers: Set<String> = emptySet(),
        requireTodayTransactionDate: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): StrictSmsResult {
        if (smsTimestamp == null || smsTimestamp <= 0L) {
            return StrictSmsResult.Rejected(SmsRejectReason.MISSING_TIMESTAMP)
        }
        if (!isBankSenderAllowed(sender, allowAllSenders, debugAllowedNumbers)) {
            return StrictSmsResult.Rejected(SmsRejectReason.SENDER_NOT_ALLOWED)
        }
        val cleanBody = body.trim()
        if (cleanBody.isEmpty()) {
            return StrictSmsResult.Rejected(SmsRejectReason.NO_AMOUNT)
        }

        val effectiveTimestamp = if (requireTodayTransactionDate) {
            val extracted = extractTransactionDateTime(cleanBody, smsTimestamp)
                ?: return StrictSmsResult.Rejected(SmsRejectReason.INVALID_TRANSACTION_DATE)
            val txDate = extracted.toLocalDate()
            val todayIst = Instant.ofEpochMilli(nowMs).atZone(IST).toLocalDate()
            if (txDate != todayIst) {
                return StrictSmsResult.Rejected(SmsRejectReason.PREVIOUS_DAY_TRANSACTION)
            }
            extracted.toInstant().toEpochMilli()
        } else {
            smsTimestamp
        }

        // Reject known non-transaction categories first
        for ((reason, patterns) in REJECTION_KEYWORDS) {
            if (patterns.any { it.containsMatchIn(cleanBody) }) {
                return StrictSmsResult.Rejected(reason)
            }
        }

        // Clear direction required (debit XOR credit)
        val hasDebit = DEBIT_PATTERNS.any { it.containsMatchIn(cleanBody) }
        val hasCredit = CREDIT_PATTERNS.any { it.containsMatchIn(cleanBody) }

        if (!hasDebit && !hasCredit) {
            return if (BALANCE_ONLY_PATTERN.containsMatchIn(cleanBody)) {
                StrictSmsResult.Rejected(SmsRejectReason.BALANCE_ONLY)
            } else {
                StrictSmsResult.Rejected(SmsRejectReason.UNCLEAR_DIRECTION)
            }
        }
        if (hasDebit && hasCredit) {
            return StrictSmsResult.Rejected(SmsRejectReason.UNCLEAR_DIRECTION)
        }

        // Amount in Rs, INR, or ₹
        val amountPaise = extractAmountPaise(cleanBody)
            ?: return StrictSmsResult.Rejected(SmsRejectReason.NO_AMOUNT)
        if (amountPaise <= 0L) {
            return StrictSmsResult.Rejected(SmsRejectReason.NO_AMOUNT)
        }

        val hasUpiWord = cleanBody.contains("UPI", ignoreCase = true)
        val infoMatch = INFO_UPI_CR_DR_PATTERN.matcher(cleanBody).takeIf { it.find() }
        val upiRef = infoMatch?.group(1)
            ?: extractUpiRef(cleanBody, hasUpiWord)
        val vpa = extractVpa(cleanBody)
        val accountLast4 = extractAccountLast4(cleanBody)

        // Require 12-digit UPI ref OR (VPA or account last-4 together with UPI)
        val hasValidIdentifier = upiRef != null || (hasUpiWord && (vpa != null || accountLast4 != null))
        if (!hasValidIdentifier) {
            return StrictSmsResult.Rejected(SmsRejectReason.MISSING_UPI_IDENTIFIER)
        }

        val type = if (hasCredit) TransactionType.CREDIT else TransactionType.DEBIT
        val rawCounterparty = infoMatch?.group(2)?.trim()?.takeIf { it.isNotBlank() }
            ?: extractCounterparty(cleanBody, type)
            ?: vpa
            ?: accountLast4?.let { "A/c XX$it" }

        if (rawCounterparty.isNullOrBlank() && upiRef.isNullOrBlank()) {
            return StrictSmsResult.Rejected(SmsRejectReason.MISSING_COUNTERPARTY_AND_REF)
        }

        val cleanCounterparty = rawCounterparty
            ?.replace(Regex("\\s+on\\s+\\d.*$", RegexOption.IGNORE_CASE), "")
            ?.replace(Regex("\\s+via\\s+upi.*$", RegexOption.IGNORE_CASE), "")
            ?.replace(Regex("\\s+completed.*$", RegexOption.IGNORE_CASE), "")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: vpa
            ?: accountLast4?.let { "A/c XX$it" }
            ?: "Unknown"

        val bankName = detectBankName(sender)
        val sourceId = computeSourceId(sender, effectiveTimestamp, cleanBody)
        val rawTextHash = sha256(cleanBody)

        return StrictSmsResult.Accepted(
            amountPaise = amountPaise,
            type = type,
            timestamp = effectiveTimestamp,
            counterpartyRaw = rawCounterparty,
            counterpartyClean = cleanCounterparty,
            upiRef = upiRef,
            accountLast4 = accountLast4,
            vpa = vpa,
            bankName = bankName,
            sourceId = sourceId,
            rawTextHash = rawTextHash
        )
    }

    /**
     * Checks whether [timestampMs] falls on the same calendar day as [referenceMs] in IST.
     */
    fun isSameIstCalendarDay(timestampMs: Long, referenceMs: Long = System.currentTimeMillis()): Boolean {
        if (timestampMs <= 0L) return false
        val txDate = Instant.ofEpochMilli(timestampMs).atZone(IST).toLocalDate()
        val refDate = Instant.ofEpochMilli(referenceMs).atZone(IST).toLocalDate()
        return txDate == refDate
    }

    /**
     * Extracts the transaction date (and optional time) from the SMS body in IST.
     * Never falls back to the current time or SMS reception date when no valid date is found.
     * If the SMS body contains a date without a time component, the time-of-day from
     * [timeOfDayFallbackMs] (in IST) is used, or 00:00:00 when absent.
     */
    fun extractTransactionDateTime(body: String, timeOfDayFallbackMs: Long? = null): ZonedDateTime? {
        val fallbackTime: LocalTime = timeOfDayFallbackMs
            ?.takeIf { it > 0L }
            ?.let { Instant.ofEpochMilli(it).atZone(IST).toLocalTime() }
            ?: LocalTime.MIDNIGHT

        // 1. ISO YYYY-MM-DD
        TX_DATE_ISO_YMD.matcher(body).let { m ->
            while (m.find()) {
                val year = m.group(1)?.toIntOrNull() ?: continue
                val month = m.group(2)?.toIntOrNull() ?: continue
                val day = m.group(3)?.toIntOrNull() ?: continue
                val time = parseOptionalTime(m.group(4), m.group(5), m.group(6)) ?: fallbackTime
                runCatching { LocalDate.of(year, month, day) }
                    .getOrNull()
                    ?.let { return ZonedDateTime.of(it, time, IST) }
            }
        }

        // 2. DD MMM YYYY / DD-MMM-YY
        TX_DATE_ALPHA_DMY.matcher(body).let { m ->
            while (m.find()) {
                val day = m.group(1)?.toIntOrNull() ?: continue
                val month = parseMonthToken(m.group(2)) ?: continue
                val rawYear = m.group(3)?.toIntOrNull() ?: continue
                val year = if (rawYear < 100) 2000 + rawYear else rawYear
                val time = parseOptionalTime(m.group(4), m.group(5), m.group(6)) ?: fallbackTime
                runCatching { LocalDate.of(year, month, day) }
                    .getOrNull()
                    ?.let { return ZonedDateTime.of(it, time, IST) }
            }
        }

        // 3. DD/MM/YYYY or DD-MM-YY
        TX_DATE_NUMERIC_DMY.matcher(body).let { m ->
            while (m.find()) {
                val day = m.group(1)?.toIntOrNull() ?: continue
                val month = m.group(2)?.toIntOrNull() ?: continue
                val rawYear = m.group(3)?.toIntOrNull() ?: continue
                val year = if (rawYear < 100) 2000 + rawYear else rawYear
                if (year !in 2000..2100) continue
                val time = parseOptionalTime(m.group(4), m.group(5), m.group(6)) ?: fallbackTime
                runCatching { LocalDate.of(year, month, day) }
                    .getOrNull()
                    ?.let { return ZonedDateTime.of(it, time, IST) }
            }
        }

        return null
    }

    private fun parseOptionalTime(hourStr: String?, minStr: String?, secStr: String?): LocalTime? {
        val h = hourStr?.toIntOrNull() ?: return null
        val min = minStr?.toIntOrNull() ?: return null
        val s = secStr?.toIntOrNull() ?: 0
        return runCatching { LocalTime.of(h, min, s) }.getOrNull()
    }

    private fun parseMonthToken(token: String?): Int? {
        return when (token?.lowercase(Locale.US)?.take(3)) {
            "jan" -> 1
            "feb" -> 2
            "mar" -> 3
            "apr" -> 4
            "may" -> 5
            "jun" -> 6
            "jul" -> 7
            "aug" -> 8
            "sep" -> 9
            "oct" -> 10
            "nov" -> 11
            "dec" -> 12
            else -> null
        }
    }

    fun computeSourceId(sender: String, smsTimestamp: Long, body: String): String {
        return sha256("${sender.trim()}|$smsTimestamp|${body.trim()}")
    }

    private fun extractAmountPaise(body: String): Long? {
        val matcher = AMOUNT_PATTERN.matcher(body)
        if (!matcher.find()) return null
        val raw = matcher.group(1)?.replace(",", "") ?: return null
        val parts = raw.split(".")
        val rupees = parts[0].toLongOrNull() ?: return null
        val paise = if (parts.size > 1) {
            (parts[1] + "00").take(2).toLongOrNull() ?: 0L
        } else {
            0L
        }
        return rupees * 100L + paise
    }

    private fun extractUpiRef(body: String, hasUpiWord: Boolean): String? {
        val labeled = UPI_REF_12_PATTERN.matcher(body)
        if (labeled.find()) return labeled.group(1)
        if (hasUpiWord) {
            val standalone = STANDALONE_12_DIGIT_WITH_UPI.matcher(body)
            if (standalone.find()) return standalone.group(1)
        }
        return null
    }

    private fun extractVpa(body: String): String? {
        val matcher = VPA_PATTERN.matcher(body)
        return if (matcher.find()) matcher.group(1)?.lowercase(Locale.US) else null
    }

    private fun extractAccountLast4(body: String): String? {
        val matcher = ACCOUNT_LAST4_PATTERN.matcher(body)
        return if (matcher.find()) matcher.group(1) else null
    }

    private fun extractCounterparty(body: String, type: TransactionType): String? {
        val pattern = if (type == TransactionType.CREDIT) {
            FROM_COUNTERPARTY_PATTERN
        } else {
            TO_COUNTERPARTY_PATTERN
        }
        val matcher = pattern.matcher(body)
        while (matcher.find()) {
            val candidate = matcher.group(1)
                ?.replace(Regex("\\s+on\\s+\\d.*$", RegexOption.IGNORE_CASE), "")
                ?.replace(Regex("\\s+via\\s+upi.*$", RegexOption.IGNORE_CASE), "")
                ?.replace(Regex("\\s+completed.*$", RegexOption.IGNORE_CASE), "")
                ?.replace(Regex("\\s+ref.*$", RegexOption.IGNORE_CASE), "")
                ?.trim()
                ?: continue
            val firstWord = candidate.substringBefore(' ').lowercase(Locale.US)
            if (candidate.length >= 2 && firstWord !in STOP_WORDS) {
                return candidate
            }
        }
        return null
    }

    private fun detectBankName(sender: String): String {
        val upper = sender.uppercase(Locale.US)
        return when {
            upper.contains("HDFC") -> "HDFC Bank"
            upper.contains("ICICI") -> "ICICI Bank"
            upper.contains("SBI") -> "State Bank of India"
            upper.contains("AXIS") -> "Axis Bank"
            upper.contains("KOTAK") -> "Kotak Mahindra Bank"
            else -> "Bank"
        }
    }

    private fun sha256(value: String): String {
        return try {
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            value.hashCode().toString(16)
        }
    }
}
