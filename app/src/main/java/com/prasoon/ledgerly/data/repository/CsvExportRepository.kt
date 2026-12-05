package com.prasoon.ledgerly.data.repository

import com.prasoon.ledgerly.data.dao.TransactionDao
import com.prasoon.ledgerly.domain.model.Transaction
import com.prasoon.ledgerly.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import java.io.OutputStream
import java.io.PrintWriter
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CsvExportRepository @Inject constructor(
    private val transactionDao: TransactionDao
) {
    suspend fun exportToCsv(outputStream: OutputStream, startTime: Long, endTime: Long) {
        val transactions = transactionDao.getByDateRange(startTime, endTime).first()

        PrintWriter(outputStream).use { writer ->
            writer.println("Date,Description,Debit,Credit,Amount")
            val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
                .withZone(ZoneId.systemDefault())

            transactions.forEach { tx ->
                val date = formatter.format(Instant.ofEpochMilli(tx.timestamp))
                val desc = tx.merchantClean ?: tx.merchantRaw ?: "N/A"
                val amount = Transaction.formatAmount(kotlin.math.abs(tx.amountPaise))

                if (tx.type == TransactionType.DEBIT || tx.derivedIsExpense) {
                    writer.println("$date,$desc,-$amount,,$amount")
                } else {
                    writer.println("$date,$desc,,$amount,$amount")
                }
            }
        }
    }
}
