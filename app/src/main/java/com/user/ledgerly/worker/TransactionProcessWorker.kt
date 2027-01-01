package com.user.ledgerly.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.user.ledgerly.categorizer.CategorizerEngine
import com.user.ledgerly.data.dao.TransactionDao
import com.user.ledgerly.data.repository.AccountRepository
import com.user.ledgerly.domain.enums.CategoryRepository
import com.user.ledgerly.domain.enums.MerchantRuleRepository
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.AccountType
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import com.user.ledgerly.domain.usecase.EvaluateBudgetAlertsUseCase
import com.user.ledgerly.parser.ParsedTransaction
import com.user.ledgerly.parser.StrictSmsResult
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TransactionWorkerEntryPoint {
    fun transactionRepository(): TransactionRepository
    fun transactionDao(): TransactionDao
    fun accountRepository(): AccountRepository
    fun categoryRepository(): CategoryRepository
    fun merchantRuleRepository(): MerchantRuleRepository
    fun categorizer(): CategorizerEngine
    fun evaluateBudgetAlerts(): EvaluateBudgetAlertsUseCase
}

/**
 * Background worker that deduplicates on `(source, sourceId)` and `upiRef`,
 * categorizes, and saves a parsed transaction.
 * Uses the standard `(Context, WorkerParameters)` constructor so WorkManager
 * can instantiate it without requiring `hilt-work`.
 */
class TransactionProcessWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        private const val TAG = "TransactionProcessWkr"

        const val KEY_UPI_REF = "upi_ref"
        const val KEY_AMOUNT_PAISE = "amount_paise"
        const val KEY_TIMESTAMP = "timestamp"
        const val KEY_SENDER_NAME = "sender_name"
        const val KEY_SENDER_VPA = "sender_vpa"
        const val KEY_RECEIVER_NAME = "receiver_name"
        const val KEY_RECEIVER_VPA = "receiver_vpa"
        const val KEY_MERCHANT_RAW = "merchant_raw"
        const val KEY_MERCHANT_CLEAN = "merchant_clean"
        const val KEY_ACCOUNT_LAST4 = "account_last4"
        const val KEY_BANK_NAME = "bank_name"
        const val KEY_IS_EXPENSE = "is_expense"
        const val KEY_SOURCE = "source"
        const val KEY_SOURCE_ID = "source_id"
        const val KEY_RAW_TEXT_HASH = "raw_text_hash"

        fun createInputData(accepted: StrictSmsResult.Accepted): androidx.work.Data {
            val isExpense = accepted.type == TransactionType.DEBIT
            return androidx.work.Data.Builder()
                .putString(KEY_UPI_REF, accepted.upiRef ?: "")
                .putLong(KEY_AMOUNT_PAISE, accepted.amountPaise)
                .putLong(KEY_TIMESTAMP, accepted.timestamp)
                .putString(KEY_SENDER_NAME, if (isExpense) "You" else accepted.counterpartyClean)
                .putString(KEY_SENDER_VPA, if (isExpense) "" else accepted.vpa.orEmpty())
                .putString(KEY_RECEIVER_NAME, if (isExpense) accepted.counterpartyClean else "You")
                .putString(KEY_RECEIVER_VPA, if (isExpense) accepted.vpa.orEmpty() else "")
                .putString(KEY_MERCHANT_RAW, accepted.counterpartyRaw ?: accepted.counterpartyClean)
                .putString(KEY_MERCHANT_CLEAN, accepted.counterpartyClean)
                .putString(KEY_ACCOUNT_LAST4, accepted.accountLast4 ?: "")
                .putString(KEY_BANK_NAME, accepted.bankName ?: "")
                .putBoolean(KEY_IS_EXPENSE, isExpense)
                .putString(KEY_SOURCE, "SMS")
                .putString(KEY_SOURCE_ID, accepted.sourceId)
                .putString(KEY_RAW_TEXT_HASH, accepted.rawTextHash)
                .build()
        }

        fun createInputData(parsed: ParsedTransaction): androidx.work.Data {
            val counterparty = if (parsed.isExpense) {
                parsed.receiverName ?: parsed.receiverVpa
            } else {
                parsed.senderName ?: parsed.senderVpa
            }
            return androidx.work.Data.Builder()
                .putString(KEY_UPI_REF, parsed.upiRef)
                .putLong(KEY_AMOUNT_PAISE, parsed.amountPaise)
                .putLong(KEY_TIMESTAMP, parsed.timestamp)
                .putString(KEY_SENDER_NAME, parsed.senderName ?: "")
                .putString(KEY_SENDER_VPA, parsed.senderVpa ?: "")
                .putString(KEY_RECEIVER_NAME, parsed.receiverName ?: "")
                .putString(KEY_RECEIVER_VPA, parsed.receiverVpa ?: "")
                .putString(KEY_MERCHANT_RAW, counterparty ?: "")
                .putString(KEY_MERCHANT_CLEAN, counterparty ?: "")
                .putString(KEY_BANK_NAME, parsed.bankName ?: "")
                .putBoolean(KEY_IS_EXPENSE, parsed.isExpense)
                .putString(KEY_SOURCE, "NOTIFICATION")
                .putString(KEY_SOURCE_ID, parsed.rawTextHash)
                .putString(KEY_RAW_TEXT_HASH, parsed.rawTextHash)
                .build()
        }

        fun fromInputData(data: androidx.work.Data): ParsedTransaction {
            return ParsedTransaction(
                upiRef = data.getString(KEY_UPI_REF) ?: "",
                amountPaise = data.getLong(KEY_AMOUNT_PAISE, 0),
                timestamp = data.getLong(KEY_TIMESTAMP, 0L),
                senderName = data.getString(KEY_SENDER_NAME)?.takeIf { it.isNotBlank() },
                senderVpa = data.getString(KEY_SENDER_VPA)?.takeIf { it.isNotBlank() },
                receiverName = data.getString(KEY_RECEIVER_NAME)?.takeIf { it.isNotBlank() },
                receiverVpa = data.getString(KEY_RECEIVER_VPA)?.takeIf { it.isNotBlank() },
                bankName = data.getString(KEY_BANK_NAME)?.takeIf { it.isNotBlank() },
                isExpense = data.getBoolean(KEY_IS_EXPENSE, true),
                rawTextHash = data.getString(KEY_RAW_TEXT_HASH) ?: ""
            )
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val parsed = fromInputData(inputData)
            if (parsed.amountPaise <= 0L || parsed.timestamp <= 0L) {
                return@withContext Result.success()
            }

            val source = inputData.getString(KEY_SOURCE)?.takeIf { it.isNotBlank() } ?: "SMS"
            if (source == "SMS" && !com.user.ledgerly.parser.SmsFilterRules.isSameIstCalendarDay(parsed.timestamp)) {
                return@withContext Result.success()
            }
            val sourceId = inputData.getString(KEY_SOURCE_ID)?.takeIf { it.isNotBlank() }
            val merchantRaw = inputData.getString(KEY_MERCHANT_RAW)?.takeIf { it.isNotBlank() }
            val merchantClean = inputData.getString(KEY_MERCHANT_CLEAN)?.takeIf { it.isNotBlank() }
            val accountLast4 = inputData.getString(KEY_ACCOUNT_LAST4)?.takeIf { it.isNotBlank() }

            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                TransactionWorkerEntryPoint::class.java
            )
            val transactionRepository = entryPoint.transactionRepository()
            val transactionDao = entryPoint.transactionDao()
            val accountRepository = entryPoint.accountRepository()
            val categoryRepository = entryPoint.categoryRepository()
            val merchantRuleRepository = entryPoint.merchantRuleRepository()
            val categorizer = entryPoint.categorizer()

            // Dedupe on (source, sourceId)
            if (sourceId != null && transactionDao.getBySourceAndSourceId(source, sourceId) != null) {
                return@withContext Result.success()
            }
            // Dedupe on UPI ref
            if (parsed.upiRef.isNotBlank() && transactionRepository.getByUpiRef(parsed.upiRef) != null) {
                return@withContext Result.success()
            }

            val accountId = findOrCreateAccount(accountRepository, parsed)
            val categories = categoryRepository.observeAll().first()
            val merchantRules = merchantRuleRepository.getAllActive().first()
            val type = if (parsed.isExpense) TransactionType.DEBIT else TransactionType.CREDIT

            val draft = Transaction(
                upiRef = parsed.upiRef,
                upiRefNo = parsed.upiRef.takeIf { it.isNotBlank() },
                amountPaise = kotlin.math.abs(parsed.amountPaise),
                timestamp = parsed.timestamp,
                senderName = parsed.senderName,
                senderVpa = parsed.senderVpa,
                receiverName = parsed.receiverName,
                receiverVpa = parsed.receiverVpa,
                merchantRaw = merchantRaw,
                merchantClean = merchantClean,
                accountLast4 = accountLast4,
                bankName = parsed.bankName,
                paymentApp = parsed.bankName,
                accountId = accountId,
                categoryId = null,
                source = source,
                sourceId = sourceId,
                rawTextHash = parsed.rawTextHash,
                isExpense = parsed.isExpense,
                type = type
            )

            val categoryId = categorizer.categorize(draft, categories, merchantRules)
            val insertedId = transactionRepository.insert(draft.copy(categoryId = categoryId))
            if (insertedId > 0L && type == TransactionType.DEBIT) {
                entryPoint.evaluateBudgetAlerts().invoke(triggerTimestampMs = draft.timestamp)
            }
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "TransactionProcessWorker failed: ${e::class.java.simpleName}")
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    private suspend fun findOrCreateAccount(
        accountRepository: AccountRepository,
        parsed: ParsedTransaction
    ): Long? {
        val myVpa = parsed.senderVpa ?: parsed.receiverVpa ?: return null
        val existing = accountRepository.getAccountByVpa(myVpa).first()
        if (existing != null) {
            return existing.id
        }

        val newAccount = com.user.ledgerly.domain.model.Account(
            name = parsed.senderName ?: parsed.receiverName ?: "Account",
            vpa = myVpa,
            bankName = parsed.bankName ?: "Bank",
            accountType = AccountType.SAVINGS
        )
        return accountRepository.insert(newAccount)
    }
}
