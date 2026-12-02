package com.prasoon.ledgerly.domain.usecase

import com.prasoon.ledgerly.domain.enums.TransactionRepository
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.Transaction
import com.prasoon.ledgerly.parser.ParserManager
import com.prasoon.ledgerly.categorizer.TransactionCategorizer
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

class ImportTransactions @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val parserManager: ParserManager,
    private val categorizer: TransactionCategorizer
) {
    data class ImportResult(
        val successCount: Int,
        val skippedCount: Int,
        val errorCount: Int,
        val errors: List<String>
    )

    operator fun invoke(
        file: File,
        categories: List<Category>,
        accounts: List<com.prasoon.ledgerly.domain.model.Account>
    ): ImportResult {
        return try {
            val content = file.readText()
            val lines = content.split("\n").drop(1) // Skip header
            val results = lines.mapNotNull { parseCsvLine(it, categories, accounts) }

            var success = 0
            var skipped = 0
            val errors = mutableListOf<String>()

            for (transaction in results) {
                val existing = transactionRepository.getByUpiRef(transaction.upiRef)
                if (existing != null) {
                    skipped++
                } else {
                    try {
                        transactionRepository.insert(transaction)
                        success++
                    } catch (e: Exception) {
                        errorCount++
                        errors.add("Failed to insert ${transaction.upiRef}: ${e.message}")
                    }
                }
            }

            ImportResult(success, skipped, results.size - success - skipped, errors)
        } catch (e: Exception) {
            ImportResult(0, 0, 0, listOf(e.message ?: "Import failed"))
        }
    }

    private fun parseCsvLine(
        line: String,
        categories: List<Category>,
        accounts: List<com.prasoon.ledgerly.domain.model.Account>
    ): Transaction? {
        val parts = line.split(",", limit = 8)
        if (parts.size < 8) return null

        val dateStr = parts[0].trim()
        val amountStr = parts[1].trim()
        val typeStr = parts[2].trim()
        val categoryStr = parts[3].trim()
        val accountStr = parts[4].trim()
        val notes = parts[5].trim()
        val upiRef = parts[6].trim()
        val source = parts[7].trim()

        // Parse date
        val timestamp = try {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).parse(dateStr).time
        } catch (e: Exception) {
            System.currentTimeMillis()
        }

        // Parse amount
        val isExpense = typeStr.equals("Expense", true)
        val amountPaise = Transaction.parseAmount(amountStr.replace("+", "").replace("-", ""))

        // Find category
        val categoryId = if (categoryStr.isNotBlank()) {
            categories.find { it.name.equals(categoryStr, true) }?.id
        } else {
            null
        }

        // Find account
        val accountId = if (accountStr.isNotBlank()) {
            accounts.find { it.name.equals(accountStr, true) }?.id
        } else {
            null
        }

        return Transaction(
            upiRef = upiRef,
            amountPaise = amountPaise,
            timestamp = timestamp,
            categoryId = categoryId,
            accountId = accountId,
            notes = if (notes.isNotBlank()) notes else null,
            source = source,
            isExpense = isExpense,
            rawTextHash = upiRef // Use UPI ref as hash for CSV imports
        )
    }
}