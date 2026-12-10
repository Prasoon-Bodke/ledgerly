package com.user.ledgerly.capture

import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import java.util.regex.Pattern

interface BankSmsParser {
    fun canParse(sender: String, body: String): Boolean
    fun parse(sender: String, body: String): ParsedSms?
}

data class ParsedSms(
    val amountPaise: Long,
    val type: TransactionType,
    val accountLast4: String?,
    val timestamp: Long,
    val merchantRaw: String,
    val merchantClean: String,
    val upiRef: String,
    val rawSender: String,
    val rawBody: String
) {
    fun toTransaction(): Transaction {
        return Transaction(
            id = 0,
            upiRef = upiRef,
            upiRefNo = upiRef,
            amountPaise = amountPaise,
            currency = "INR",
            timestamp = timestamp,
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            categoryId = null, // Will be set by categorizer
            accountLast4 = accountLast4,
            paymentApp = normalizePaymentApp(rawSender),
            source = "SMS",
            note = null,
            isRecurring = false,
            type = type
        )
    }
}

private fun normalizePaymentApp(sender: String): String = when {
    sender.contains("hdfc", ignoreCase = true) -> "HDFC Bank"
    sender.contains("icici", ignoreCase = true) -> "ICICI Bank"
    sender.contains("sbi", ignoreCase = true) -> "SBI"
    sender.contains("axis", ignoreCase = true) -> "Axis Bank"
    sender.contains("kotak", ignoreCase = true) -> "Kotak Bank"
    sender.contains("paytm", ignoreCase = true) -> "Paytm"
    sender.contains("phonepe", ignoreCase = true) -> "PhonePe"
    sender.contains("gpay", ignoreCase = true) -> "Google Pay"
    sender.contains("google", ignoreCase = true) -> "Google Pay"
    else -> sender
}

abstract class BaseBankSmsParser : BankSmsParser {
    protected val amountPattern = Pattern.compile(
        "(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE
    )
    protected val upiRefPattern = Pattern.compile(
        "(?:upi\\s*ref|ref|utr|transaction\\s*id|txn\\s*id)[\\s:]*([A-Za-z0-9]{10,})",
        Pattern.CASE_INSENSITIVE
    )
    protected val vpaPattern = Pattern.compile(
        "[a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+",
        Pattern.CASE_INSENSITIVE
    )
    protected val datePatterns = listOf(
        Pattern.compile("(\\d{1,2})[/-](\\d{1,2})[/-](\\d{2,4})[\\sT]*(\\d{1,2}):(\\d{2})(?::(\\d{2}))?"),
        Pattern.compile("(\\d{1,2})[/-](\\d{1,2})[/-](\\d{2,4})"),
        Pattern.compile("(\\d{1,2})\\s+(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\\s+(\\d{2,4})[\\s,]*(\\d{1,2}):(\\d{2})?", Pattern.CASE_INSENSITIVE)
    )
    protected val accountLast4Pattern = Pattern.compile(
        "(?:a/c|account|card|ending)\\s*(?:xx|xxxx|\\*\\*)?(\\d{4})",
        Pattern.CASE_INSENSITIVE
    )

    protected fun extractAmount(body: String): Long? {
        val matcher = amountPattern.matcher(body)
        if (matcher.find()) {
            val amountStr = matcher.group(1).replace(",", "")
            return parseAmount(amountStr)
        }
        return null
    }

    protected fun parseAmount(amountStr: String): Long {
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
            return matcher.group(1).uppercase()
        }
        return null
    }

    protected fun extractVpas(body: String): List<String> {
        val matcher = vpaPattern.matcher(body)
        val vpas = mutableListOf<String>()
        while (matcher.find()) {
            vpas.add(matcher.group().lowercase())
        }
        return vpas
    }

    protected fun extractAccountLast4(body: String): String? {
        val matcher = accountLast4Pattern.matcher(body)
        if (matcher.find()) {
            return matcher.group(1)
        }
        return null
    }

    protected fun extractTimestamp(body: String): Long? {
        for (pattern in datePatterns) {
            val matcher = pattern.matcher(body)
            if (matcher.find()) {
                val timestamp = try {
                    if (pattern.pattern().contains("[/-]")) {
                        // DD/MM/YYYY or DD-MM-YYYY
                        val day = matcher.group(1).toInt()
                        val month = matcher.group(2).toInt() - 1
                        val year = matcher.group(3).toInt()
                        val hour = if (matcher.groupCount() >= 4) matcher.group(4).toIntOrNull() ?: 0 else 0
                        val minute = if (matcher.groupCount() >= 5) matcher.group(5).toIntOrNull() ?: 0 else 0
                        val second = if (matcher.groupCount() >= 6) matcher.group(6).toIntOrNull() ?: 0 else 0
                        val fullYear = if (year < 100) year + 2000 else year
                        java.util.GregorianCalendar(fullYear, month, day, hour, minute, second).timeInMillis
                    } else {
                        // DD MMM YYYY
                        val day = matcher.group(1).toInt()
                        val monthStr = matcher.group(2)
                        val year = matcher.group(3).toInt()
                        val hour = if (matcher.groupCount() >= 4) matcher.group(4).toIntOrNull() ?: 0 else 0
                        val minute = if (matcher.groupCount() >= 5) matcher.group(5).toIntOrNull() ?: 0 else 0
                        val month = monthStrToInt(monthStr)
                        val fullYear = if (year < 100) year + 2000 else year
                        java.util.GregorianCalendar(fullYear, month, day, hour, minute).timeInMillis
                    }
                } catch (e: Exception) {
                    continue
                }
                return timestamp
            }
        }
        return System.currentTimeMillis()
    }

    protected fun monthStrToInt(month: String): Int {
        return when (month.lowercase()) {
            "jan" -> 0
            "feb" -> 1
            "mar" -> 2
            "apr" -> 3
            "may" -> 4
            "jun" -> 5
            "jul" -> 6
            "aug" -> 7
            "sep" -> 8
            "oct" -> 9
            "nov" -> 10
            "dec" -> 11
            else -> 0
        }
    }

    protected fun normalizeMerchant(raw: String): String {
        return raw
            .replace("@okaxis", "")
            .replace("@ybl", "")
            .replace("@ibl", "")
            .replace("@upi", "")
            .replace("@paytm", "")
            .replace("@icici", "")
            .replace("@hdfc", "")
            .replace("@sbi", "")
            .replace("@kotak", "")
            .replace("@axis", "")
            .replace("@bank", "")
            .trim()
            .let { it.split(" ").map { it.capitalize() }.joinToString(" ") }
    }

    protected fun normalizePaymentApp(sender: String): String {
        val upper = sender.uppercase()
        return when {
            upper.contains("HDFC") -> "HDFC"
            upper.contains("ICICI") -> "ICICI"
            upper.contains("SBI") || upper.contains("STATE BANK") -> "SBI"
            upper.contains("AXIS") -> "AXIS"
            upper.contains("KOTAK") -> "KOTAK"
            upper.contains("PNB") || upper.contains("PUNJAB") -> "PNB"
            upper.contains("BOB") || upper.contains("BARODA") -> "BOB"
            upper.contains("CANARA") -> "CANARA"
            upper.contains("UNION") -> "UNION"
            upper.contains("INDUSIND") -> "INDUSIND"
            upper.contains("YES") -> "YES BANK"
            upper.contains("IDFC") -> "IDFC"
            upper.contains("FEDERAL") -> "FEDERAL"
            upper.contains("RBL") -> "RBL"
            upper.contains("PAYTM") -> "Paytm"
            upper.contains("PHONEPE") -> "PhonePe"
            upper.contains("GPAY") || upper.contains("GOOGLE PAY") -> "Google Pay"
            upper.contains("AMAZON") -> "Amazon Pay"
            else -> sender
        }
    }

    protected fun isOtpOrPromo(body: String): Boolean {
        val lower = body.lowercase()
        return lower.contains("otp") ||
               lower.contains("one time password") ||
               lower.contains("verification code") ||
               lower.contains("promo") ||
               lower.contains("offer") ||
               lower.contains("discount") ||
               lower.contains("cashback") ||
               lower.contains("reward") ||
               lower.contains("congratulations") ||
               lower.contains("winner") ||
               lower.contains("click here") ||
               lower.contains("link") ||
               (lower.contains("balance") && !lower.contains("upi") && !lower.contains("debited") && !lower.contains("credited"))
    }
}

class HdfcParser : BaseBankSmsParser() {
    override fun canParse(sender: String, body: String): Boolean {
        val upper = sender.uppercase()
        return (upper.contains("HDFC") || upper.contains("HDFCBANK")) &&
               (body.contains("UPI", true) || body.contains("upi", true))
    }

    override fun parse(sender: String, body: String): ParsedSms? {
        if (isOtpOrPromo(body)) return null

        val amountPaise = extractAmount(body) ?: return null
        val upiRef = extractUpiRef(body) ?: return null
        val timestamp = extractTimestamp(body) ?: System.currentTimeMillis()
        val accountLast4 = extractAccountLast4(body)
        val vpas = extractVpas(body)

        // HDFC patterns: "debited ... to MERCHANT@PAYTM" or "credited ... from FRIEND@ICICI"
        var type = TransactionType.DEBIT
        var merchantRaw = "Unknown"
        var merchantClean = "Unknown"

        val lowerBody = body.lowercase()
        if (lowerBody.contains("debited") || lowerBody.contains("sent") || lowerBody.contains("paid")) {
            type = TransactionType.DEBIT
            // "to MERCHANT@PAYTM"
            val toPattern = Pattern.compile("to\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = toPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(0).replace("to ", "").trim()
                merchantClean = normalizeMerchant(matcher.group(2))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.last()
                merchantClean = normalizeMerchant(vpas.last())
            }
        } else if (lowerBody.contains("credited") || lowerBody.contains("received")) {
            type = TransactionType.CREDIT
            // "from FRIEND@ICICI"
            val fromPattern = Pattern.compile("from\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = fromPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(0).replace("from ", "").trim()
                merchantClean = normalizeMerchant(matcher.group(2))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.first()
                merchantClean = normalizeMerchant(vpas.first())
            }
        }

        return ParsedSms(
            amountPaise = amountPaise,
            type = type,
            accountLast4 = accountLast4,
            timestamp = timestamp,
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            upiRef = upiRef,
            rawSender = sender,
            rawBody = body
        )
    }
}

class IciciParser : BaseBankSmsParser() {
    override fun canParse(sender: String, body: String): Boolean {
        val upper = sender.uppercase()
        return (upper.contains("ICICI") || upper.contains("ICICIBANK")) &&
               (body.contains("UPI", true) || body.contains("upi", true))
    }

    override fun parse(sender: String, body: String): ParsedSms? {
        if (isOtpOrPromo(body)) return null

        val amountPaise = extractAmount(body) ?: return null
        val upiRef = extractUpiRef(body) ?: return null
        val timestamp = extractTimestamp(body) ?: System.currentTimeMillis()
        val accountLast4 = extractAccountLast4(body)
        val vpas = extractVpas(body)

        var type = TransactionType.DEBIT
        var merchantRaw = "Unknown"
        var merchantClean = "Unknown"

        val lowerBody = body.lowercase()
        if (lowerBody.contains("sent") || lowerBody.contains("paid")) {
            type = TransactionType.DEBIT
            // "sent to John Doe john@upi"
            val toPattern = Pattern.compile("to\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = toPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(0).replace("to ", "").trim()
                merchantClean = normalizeMerchant(matcher.group(2))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.last()
                merchantClean = normalizeMerchant(vpas.last())
            }
        } else if (lowerBody.contains("received")) {
            type = TransactionType.CREDIT
            // "received from Jane Smith jane@paytm"
            val fromPattern = Pattern.compile("from\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = fromPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(0).replace("from ", "").trim()
                merchantClean = normalizeMerchant(matcher.group(2))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.first()
                merchantClean = normalizeMerchant(vpas.first())
            }
        }

        return ParsedSms(
            amountPaise = amountPaise,
            type = type,
            accountLast4 = accountLast4,
            timestamp = timestamp,
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            upiRef = upiRef,
            rawSender = sender,
            rawBody = body
        )
    }
}

class SbiParser : BaseBankSmsParser() {
    override fun canParse(sender: String, body: String): Boolean {
        val upper = sender.uppercase()
        return (upper.contains("SBI") || upper.contains("STATE BANK")) &&
               (body.contains("UPI", true) || body.contains("upi", true))
    }

    override fun parse(sender: String, body: String): ParsedSms? {
        if (isOtpOrPromo(body)) return null

        val amountPaise = extractAmount(body) ?: return null
        val upiRef = extractUpiRef(body) ?: return null
        val timestamp = extractTimestamp(body) ?: System.currentTimeMillis()
        val accountLast4 = extractAccountLast4(body)
        val vpas = extractVpas(body)

        var type = TransactionType.DEBIT
        var merchantRaw = "Unknown"
        var merchantClean = "Unknown"

        val lowerBody = body.lowercase()
        if (lowerBody.contains("debited")) {
            type = TransactionType.DEBIT
            // "debited to Shop Name shop@upi"
            val toPattern = Pattern.compile("to\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = toPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(0).replace("to ", "").trim()
                merchantClean = normalizeMerchant(matcher.group(2))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.last()
                merchantClean = normalizeMerchant(vpas.last())
            }
        } else if (lowerBody.contains("credited")) {
            type = TransactionType.CREDIT
            val fromPattern = Pattern.compile("from\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = fromPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(0).replace("from ", "").trim()
                merchantClean = normalizeMerchant(matcher.group(2))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.first()
                merchantClean = normalizeMerchant(vpas.first())
            }
        }

        return ParsedSms(
            amountPaise = amountPaise,
            type = type,
            accountLast4 = accountLast4,
            timestamp = timestamp,
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            upiRef = upiRef,
            rawSender = sender,
            rawBody = body
        )
    }
}

class AxisParser : BaseBankSmsParser() {
    override fun canParse(sender: String, body: String): Boolean {
        val upper = sender.uppercase()
        return upper.contains("AXIS") &&
               (body.contains("UPI", true) || body.contains("upi", true))
    }

    override fun parse(sender: String, body: String): ParsedSms? {
        if (isOtpOrPromo(body)) return null

        val amountPaise = extractAmount(body) ?: return null
        val upiRef = extractUpiRef(body) ?: return null
        val timestamp = extractTimestamp(body) ?: System.currentTimeMillis()
        val accountLast4 = extractAccountLast4(body)
        val vpas = extractVpas(body)

        var type = TransactionType.DEBIT
        var merchantRaw = "Unknown"
        var merchantClean = "Unknown"

        val lowerBody = body.lowercase()
        if (lowerBody.contains("sent") || lowerBody.contains("paid")) {
            type = TransactionType.DEBIT
            val toPattern = Pattern.compile("to\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = toPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(0).replace("to ", "").trim()
                merchantClean = normalizeMerchant(matcher.group(2))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.last()
                merchantClean = normalizeMerchant(vpas.last())
            }
        } else if (lowerBody.contains("received")) {
            type = TransactionType.CREDIT
            val fromPattern = Pattern.compile("from\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = fromPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(0).replace("from ", "").trim()
                merchantClean = normalizeMerchant(matcher.group(2))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.first()
                merchantClean = normalizeMerchant(vpas.first())
            }
        }

        return ParsedSms(
            amountPaise = amountPaise,
            type = type,
            accountLast4 = accountLast4,
            timestamp = timestamp,
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            upiRef = upiRef,
            rawSender = sender,
            rawBody = body
        )
    }
}

class KotakParser : BaseBankSmsParser() {
    override fun canParse(sender: String, body: String): Boolean {
        val upper = sender.uppercase()
        return upper.contains("KOTAK") &&
               (body.contains("UPI", true) || body.contains("upi", true))
    }

    override fun parse(sender: String, body: String): ParsedSms? {
        if (isOtpOrPromo(body)) return null

        val amountPaise = extractAmount(body) ?: return null
        val upiRef = extractUpiRef(body) ?: return null
        val timestamp = extractTimestamp(body) ?: System.currentTimeMillis()
        val accountLast4 = extractAccountLast4(body)
        val vpas = extractVpas(body)

        var type = TransactionType.DEBIT
        var merchantRaw = "Unknown"
        var merchantClean = "Unknown"

        val lowerBody = body.lowercase()
        if (lowerBody.contains("sent") || lowerBody.contains("paid")) {
            type = TransactionType.DEBIT
            val toPattern = Pattern.compile("to\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = toPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(0).replace("to ", "").trim()
                merchantClean = normalizeMerchant(matcher.group(2))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.last()
                merchantClean = normalizeMerchant(vpas.last())
            }
        } else if (lowerBody.contains("received")) {
            type = TransactionType.CREDIT
            val fromPattern = Pattern.compile("from\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = fromPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(0).replace("from ", "").trim()
                merchantClean = normalizeMerchant(matcher.group(2))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.first()
                merchantClean = normalizeMerchant(vpas.first())
            }
        }

        return ParsedSms(
            amountPaise = amountPaise,
            type = type,
            accountLast4 = accountLast4,
            timestamp = timestamp,
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            upiRef = upiRef,
            rawSender = sender,
            rawBody = body
        )
    }
}

class GenericUpiParser : BaseBankSmsParser() {
    override fun canParse(sender: String, body: String): Boolean {
        return body.contains("UPI", true) || body.contains("upi", true)
    }

    override fun parse(sender: String, body: String): ParsedSms? {
        if (isOtpOrPromo(body)) return null

        val amountPaise = extractAmount(body) ?: return null
        val upiRef = extractUpiRef(body) ?: return null
        val timestamp = extractTimestamp(body) ?: System.currentTimeMillis()
        val accountLast4 = extractAccountLast4(body)
        val vpas = extractVpas(body)

        var type = TransactionType.DEBIT
        var merchantRaw = "Unknown"
        var merchantClean = "Unknown"

        val lowerBody = body.lowercase()
        if (lowerBody.contains("sent") || lowerBody.contains("paid") || lowerBody.contains("debited") || lowerBody.contains("to ")) {
            type = TransactionType.DEBIT
            val toPattern = Pattern.compile("to\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = toPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(0).replace("to ", "").trim()
                merchantClean = normalizeMerchant(matcher.group(2))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.last()
                merchantClean = normalizeMerchant(vpas.last())
            }
        } else if (lowerBody.contains("received") || lowerBody.contains("credited") || lowerBody.contains("from ")) {
            type = TransactionType.CREDIT
            val fromPattern = Pattern.compile("from\\s+([^@\\s]+\\s+)?([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = fromPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(0).replace("from ", "").trim()
                merchantClean = normalizeMerchant(matcher.group(2))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.first()
                merchantClean = normalizeMerchant(vpas.first())
            }
        } else if (lowerBody.contains("completed")) {
            // "UPI payment of Rs. 750.00 to grocery@upi completed"
            type = TransactionType.DEBIT
            val toPattern = Pattern.compile("to\\s+([a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+)", Pattern.CASE_INSENSITIVE)
            val matcher = toPattern.matcher(body)
            if (matcher.find()) {
                merchantRaw = matcher.group(1)
                merchantClean = normalizeMerchant(matcher.group(1))
            } else if (vpas.isNotEmpty()) {
                merchantRaw = vpas.last()
                merchantClean = normalizeMerchant(vpas.last())
            }
        }

        return ParsedSms(
            amountPaise = amountPaise,
            type = type,
            accountLast4 = accountLast4,
            timestamp = timestamp,
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            upiRef = upiRef,
            rawSender = sender,
            rawBody = body
        )
    }
}

class SmsParserManager(
    private val parsers: List<BankSmsParser>
) {
    fun parse(sender: String, body: String): ParsedSms? {
        for (parser in parsers) {
            if (parser.canParse(sender, body)) {
                val result = parser.parse(sender, body)
                if (result != null) {
                    return result
                }
            }
        }
        return null
    }
}