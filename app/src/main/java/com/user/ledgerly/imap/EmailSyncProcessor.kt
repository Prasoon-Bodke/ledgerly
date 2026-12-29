package com.user.ledgerly.imap

import com.user.ledgerly.domain.model.ReviewItem
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import com.user.ledgerly.imap.parser.EmailParserManager
import java.security.MessageDigest
import java.util.Locale
import java.util.regex.Pattern

sealed class EmailProcessDecision {
    data class SaveTransaction(val transaction: Transaction) : EmailProcessDecision()
    data class SendToReview(val item: ReviewItem, val messageId: String) : EmailProcessDecision()
    data class Reject(val reason: SyncRejectReason) : EmailProcessDecision()
}

/**
 * Pure email evaluation helper shared by IMAP sync and unit tests.
 * Never logs or stores raw email body content.
 */
object EmailSyncProcessor {

    private val OTP_OR_PROMO_PATTERN = Regex(
        "\\b(otp|one[\\s-]?time\\s+password|verification\\s+code|promo|offer|discount|cashback|newsletter|unsubscribe|winner|congratulations)\\b",
        RegexOption.IGNORE_CASE
    )
    private val AMOUNT_PATTERN = Pattern.compile(
        "(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE
    )
    private val DEBIT_PATTERN = Regex(
        "\\b(debited|debit|paid|sent|spent|withdrawn|dr\\.?)\\b",
        RegexOption.IGNORE_CASE
    )
    private val CREDIT_PATTERN = Regex(
        "\\b(credited|credit|received|deposited|refund|cr\\.?)\\b",
        RegexOption.IGNORE_CASE
    )

    fun evaluate(
        messageId: String?,
        sender: String,
        subject: String,
        body: String,
        emailDateMs: Long,
        allowlist: Set<String>,
        alreadySeen: Boolean,
        treatAllAllowlistedAsCandidates: Boolean = false,
        emailParserManager: EmailParserManager = EmailParserManager()
    ): EmailProcessDecision {
        if (!EmailAllowlistRepository.matchesAllowlist(sender, allowlist)) {
            return EmailProcessDecision.Reject(SyncRejectReason.NOT_ALLOWLISTED)
        }
        if (alreadySeen) {
            return EmailProcessDecision.Reject(SyncRejectReason.ALREADY_SEEN)
        }
        if (emailDateMs <= 0L) {
            return EmailProcessDecision.Reject(SyncRejectReason.PARSE_ERROR)
        }

        val effectiveId = messageId?.trim()?.takeIf { it.isNotEmpty() }
            ?: computeMessageHash(sender, emailDateMs, subject, body)

        val combined = "$subject $body"
        if (OTP_OR_PROMO_PATTERN.containsMatchIn(combined)) {
            return EmailProcessDecision.Reject(SyncRejectReason.NOT_A_TRANSACTION)
        }

        val hasAmount = AMOUNT_PATTERN.matcher(combined).find()
        val hasDebit = DEBIT_PATTERN.containsMatchIn(combined)
        val hasCredit = CREDIT_PATTERN.containsMatchIn(combined)

        if (!hasAmount) {
            return if (treatAllAllowlistedAsCandidates) {
                EmailProcessDecision.SendToReview(
                    item = ReviewItem(
                        merchantRaw = sender.substringBefore("<").trim().ifBlank { "Email alert" },
                        merchantClean = null,
                        amountPaise = 0L,
                        isExpense = true,
                        timestamp = emailDateMs,
                        source = "EMAIL",
                        paymentApp = detectBankName(sender, subject),
                        confidence = 0.2f,
                        rawSubject = subject.take(120)
                    ),
                    messageId = effectiveId
                )
            } else {
                EmailProcessDecision.Reject(SyncRejectReason.NO_AMOUNT)
            }
        }

        if (!hasDebit && !hasCredit || (hasDebit && hasCredit)) {
            return if (treatAllAllowlistedAsCandidates) {
                val amountPaise = extractAmountFallback(combined) ?: 0L
                EmailProcessDecision.SendToReview(
                    item = ReviewItem(
                        merchantRaw = sender.substringBefore("<").trim().ifBlank { "Email alert" },
                        merchantClean = null,
                        amountPaise = amountPaise,
                        isExpense = !hasCredit,
                        timestamp = emailDateMs,
                        source = "EMAIL",
                        paymentApp = detectBankName(sender, subject),
                        confidence = 0.35f,
                        rawSubject = subject.take(120)
                    ),
                    messageId = effectiveId
                )
            } else {
                EmailProcessDecision.Reject(SyncRejectReason.UNCLEAR_DIRECTION)
            }
        }

        val parsed = emailParserManager.parse(sender, subject, body)
        if (parsed == null || parsed.isOtpOrPromo || parsed.isFailedOrReversal) {
            return if (treatAllAllowlistedAsCandidates) {
                val amountPaise = extractAmountFallback(combined) ?: 0L
                EmailProcessDecision.SendToReview(
                    item = ReviewItem(
                        merchantRaw = sender.substringBefore("<").trim().ifBlank { "Email alert" },
                        merchantClean = null,
                        amountPaise = amountPaise,
                        isExpense = !hasCredit,
                        timestamp = emailDateMs,
                        source = "EMAIL",
                        paymentApp = detectBankName(sender, subject),
                        confidence = 0.4f,
                        rawSubject = subject.take(120)
                    ),
                    messageId = effectiveId
                )
            } else {
                EmailProcessDecision.Reject(SyncRejectReason.NOT_A_TRANSACTION)
            }
        }

        val isExpense = if (hasCredit && !hasDebit) false else parsed.type == TransactionType.DEBIT
        val type = if (isExpense) TransactionType.DEBIT else TransactionType.CREDIT
        val counterparty = parsed.merchantClean.takeIf { !it.equals("Unknown", ignoreCase = true) }
            ?: parsed.merchantRaw.takeIf { !it.equals("Unknown", ignoreCase = true) }
            ?: parsed.upiRef
            ?: parsed.cardLast4?.let { "Card XX$it" }
            ?: parsed.bankName
            ?: "Bank Alert"

        if (parsed.isValid) {
            return EmailProcessDecision.SaveTransaction(
                Transaction(
                    upiRef = parsed.upiRef.orEmpty(),
                    upiRefNo = parsed.upiRef,
                    amountPaise = kotlin.math.abs(parsed.amountPaise),
                    timestamp = emailDateMs,
                    senderName = if (isExpense) "You" else counterparty,
                    receiverName = if (isExpense) counterparty else "You",
                    merchantRaw = parsed.merchantRaw,
                    merchantClean = counterparty,
                    accountLast4 = parsed.accountLast4 ?: parsed.cardLast4,
                    bankName = parsed.bankName,
                    paymentApp = parsed.bankName,
                    source = "EMAIL",
                    sourceId = effectiveId,
                    rawTextHash = parsed.rawTextHash,
                    isExpense = isExpense,
                    type = type
                )
            )
        }

        return EmailProcessDecision.SendToReview(
            item = ReviewItem(
                merchantRaw = counterparty,
                merchantClean = parsed.merchantClean.takeIf { !it.equals("Unknown", ignoreCase = true) },
                amountPaise = kotlin.math.abs(parsed.amountPaise),
                isExpense = isExpense,
                timestamp = emailDateMs,
                source = "EMAIL",
                paymentApp = parsed.bankName,
                accountLast4 = parsed.accountLast4 ?: parsed.cardLast4,
                upiRefNo = parsed.upiRef,
                confidence = parsed.confidenceScore,
                rawSubject = subject.take(120)
            ),
            messageId = effectiveId
        )
    }

    private fun extractAmountFallback(text: String): Long? {
        val m = AMOUNT_PATTERN.matcher(text)
        if (!m.find()) return null
        val raw = m.group(1)?.replace(",", "") ?: return null
        val parts = raw.split(".")
        val rupees = parts[0].toLongOrNull() ?: return null
        val paise = if (parts.size > 1) (parts[1] + "00").take(2).toLongOrNull() ?: 0L else 0L
        return rupees * 100L + paise
    }

    private fun detectBankName(sender: String, subject: String): String {
        val text = "$sender $subject".uppercase(Locale.US)
        return when {
            text.contains("HDFC") -> "HDFC Bank"
            text.contains("ICICI") -> "ICICI Bank"
            text.contains("SBI") -> "State Bank of India"
            text.contains("AXIS") -> "Axis Bank"
            text.contains("KOTAK") -> "Kotak Mahindra Bank"
            else -> "Email"
        }
    }

    private fun computeMessageHash(sender: String, timestamp: Long, subject: String, body: String): String {
        return try {
            MessageDigest.getInstance("SHA-256")
                .digest("$sender|$timestamp|$subject|$body".toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            "$sender|$timestamp".hashCode().toString(16)
        }
    }
}
