package com.prasoon.ledgerly.domain.usecase

import com.prasoon.ledgerly.domain.enums.TransactionFilter
import com.prasoon.ledgerly.domain.enums.TransactionRepository
import com.prasoon.ledgerly.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

class ExportTransactions @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    // CSV Format: Date,Amount,Type,Category,Account,Notes,UPI Ref,Source
    operator fun invoke(
        filter: TransactionFilter = TransactionFilter(),
        file: File
    ): ExportResult {
        return try {
            val transactions = transactionRepository.observeAll(filter).first()
            val csvContent = generateCsv(transactions)
            file.writeText(csvContent)
            ExportResult.Success(file.absolutePath, transactions.size)
        } catch (e: Exception) {
            ExportResult.Failure(e.message ?: "Export failed")
        }
    }

    fun invoke(
        startDate: Long,
        endDate: Long,
        file: File
    ): ExportResult {
        val filter = TransactionFilter(
            startDate = startDate,
            endDate = endDate,
            limit = Int.MAX_VALUE
        )
        return invoke(filter, file)
    }

    private fun generateCsv(transactions: List<Transaction>): String {
        val header = "Date,Amount (₹),Type,Category,Account,Notes,UPI Reference,Source\n"
        val rows = transactions.map { tx ->
            val date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(tx.timestamp))
            val amount = if (tx.isExpense) "-${tx.amountPaise / 100}.${(tx.amountPaise % 100).toString().padStart(2, '0')}" else "+${tx.amountPaise / 100}.${(tx.amountPaise % 100).toString().padStart(2, '0')}"
            val type = if (tx.isExpense) "Expense" else "Income"
            val category = "" // Would need category lookup
            val account = "" // Would need account lookup
            val notes = tx.notes?.replace("\n", " ").replace(",", ";") ?: ""
            val upiRef = tx.upiRef
            val source = tx.source
            "$date,$amount,$type,$category,$account,$notes,$upiRef,$source"
        }.joinToString("\n")
        return header + rows
    }

    sealed class ExportResult {
        data class Success(val filePath: String, val count: Int) : ExportResult()
        data class Failure(val error: String) : ExportResult()
    }
}