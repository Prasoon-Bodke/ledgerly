package com.prasoon.ledgerly.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.prasoon.ledgerly.data.repository.AccountRepository
import com.prasoon.ledgerly.data.repository.CategoryRepository
import com.prasoon.ledgerly.data.repository.MerchantRuleRepositoryImpl
import com.prasoon.ledgerly.data.repository.TransactionRepository
import com.prasoon.ledgerly.domain.model.Transaction
import com.prasoon.ledgerly.parser.ParsedTransaction
import com.prasoon.ledgerly.categorizer.CategorizerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class TransactionProcessWorker @Inject constructor(
    context: Context,
    params: WorkerParameters,
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val merchantRuleRepository: MerchantRuleRepositoryImpl,
    private val categorizer: CategorizerEngine
) : CoroutineWorker(context, params) {

    companion object {
        const val KEY_UPI_REF = "upi_ref"
        const val KEY_AMOUNT_PAISE = "amount_paise"
        const val KEY_TIMESTAMP = "timestamp"
        const val KEY_SENDER_NAME = "sender_name"
        const val KEY_SENDER_VPA = "sender_vpa"
        const val KEY_RECEIVER_NAME = "receiver_name"
        const val KEY_RECEIVER_VPA = "receiver_vpa"
        const val KEY_BANK_NAME = "bank_name"
        const val KEY_IS_EXPENSE = "is_expense"
        const val KEY_RAW_TEXT_HASH = "raw_text_hash"

        fun createInputData(parsed: ParsedTransaction): androidx.work.Data {
            return androidx.work.Data.Builder()
                .putString(KEY_UPI_REF, parsed.upiRef)
                .putLong(KEY_AMOUNT_PAISE, parsed.amountPaise)
                .putLong(KEY_TIMESTAMP, parsed.timestamp)
                .putString(KEY_SENDER_NAME, parsed.senderName ?: "")
                .putString(KEY_SENDER_VPA, parsed.senderVpa ?: "")
                .putString(KEY_RECEIVER_NAME, parsed.receiverName ?: "")
                .putString(KEY_RECEIVER_VPA, parsed.receiverVpa ?: "")
                .putString(KEY_BANK_NAME, parsed.bankName ?: "")
                .putBoolean(KEY_IS_EXPENSE, parsed.isExpense)
                .putString(KEY_RAW_TEXT_HASH, parsed.rawTextHash)
                .build()
        }

        fun fromInputData(data: androidx.work.Data): ParsedTransaction {
            return ParsedTransaction(
                upiRef = data.getString(KEY_UPI_REF) ?: "",
                amountPaise = data.getLong(KEY_AMOUNT_PAISE, 0),
                timestamp = data.getLong(KEY_TIMESTAMP, System.currentTimeMillis()),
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

    override suspend fun doWork(): Result {
        return try {
            val parsed = fromInputData(inputData)

            // Check for duplicate
            val existing = transactionRepository.getByUpiRef(parsed.upiRef).first()
            if (existing != null) {
                Result.success()
            } else {
                // Find or create account
                val accountId = findOrCreateAccount(parsed)

                // Categorize
                val categories = categoryRepository.getAllCategories().first()
                val merchantRules = merchantRuleRepository.getAllActive().first()
                val categoryId = categorizer.categorize(
                    Transaction(
                        upiRef = parsed.upiRef,
                        amountPaise = parsed.amountPaise,
                        timestamp = parsed.timestamp,
                        senderName = parsed.senderName,
                        senderVpa = parsed.senderVpa,
                        receiverName = parsed.receiverName,
                        receiverVpa = parsed.receiverVpa,
                        bankName = parsed.bankName,
                        accountId = accountId,
                        categoryId = null,
                        source = "SMS",
                        rawTextHash = parsed.rawTextHash,
                        isExpense = parsed.isExpense
                    ),
                    categories,
                    merchantRules
                )

                // Create transaction
                val transaction = Transaction(
                    upiRef = parsed.upiRef,
                    amountPaise = parsed.amountPaise,
                    timestamp = parsed.timestamp,
                    senderName = parsed.senderName,
                    senderVpa = parsed.senderVpa,
                    receiverName = parsed.receiverName,
                    receiverVpa = parsed.receiverVpa,
                    bankName = parsed.bankName,
                    accountId = accountId,
                    categoryId = categoryId,
                    source = "SMS",
                    rawTextHash = parsed.rawTextHash,
                    isExpense = parsed.isExpense
                )

                transactionRepository.insert(transaction)
                Result.success()
            }
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private suspend fun findOrCreateAccount(parsed: ParsedTransaction): Long? {
        val myVpa = parsed.senderVpa ?: parsed.receiverVpa
        myVpa?.let { vpa ->
            val account = accountRepository.getAccountByVpa(vpa).first()
            if (account != null) {
                return account.id
            }

            // Create new account
            val bankName = parsed.bankName ?: "Unknown Bank"
            val accountName = parsed.senderName ?: parsed.receiverName ?: "Unknown Account"
            val newAccount = com.prasoon.ledgerly.domain.model.Account(
                name = accountName,
                vpa = vpa,
                bankName = bankName,
                accountType = "SAVINGS"
            )
            return accountRepository.insert(newAccount)
        }
        return null
    }
}