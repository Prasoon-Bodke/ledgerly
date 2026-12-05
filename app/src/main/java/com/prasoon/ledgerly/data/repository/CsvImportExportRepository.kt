package com.prasoon.ledgerly.data.repository

import android.content.Context
import android.net.Uri
import com.prasoon.ledgerly.data.dao.TransactionDao
import com.prasoon.ledgerly.data.entity.TransactionEntity
import com.prasoon.ledgerly.data.util.DateParser
import com.prasoon.ledgerly.domain.enums.TransactionType
import com.prasoon.ledgerly.domain.model.Transaction
import kotlinx.coroutines.flow.first
import java.io.BufferedReader
import java.io.InputStreamReader
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CsvImportExportRepository @Inject constructor(
    private val transactionDao: TransactionDao,
    private val context: Context
) {

    data class CsvColumnMapping(
        val dateIndex: Int = 0,
        val descriptionIndex: Int = 1,
        val debitIndex: Int = 2,
        val creditIndex: Int = 3,
        val typeIndex: Int = -1, // Optional column for Expense/Income type
        val balanceIndex: Int = -1 // Optional column
    )

    data class CsvPreviewResult(
        val rowCount: Int,
        val duplicateCount: Int,
        val firstRow: String?,
        val headers: List<String>
    )

    data class CsvImportStats(
        val insertedCount: Int,
        val skippedCount: Int,
        val duplicateCount: Int
    )

    suspend fun previewImport(uri: Uri, mapping: CsvColumnMapping): CsvPreviewResult {
        var rowCount = 0
        var duplicateCount = 0
        var firstRow: String? = null
        val headers = mutableListOf<String>()

        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            BufferedReader(InputStreamReader(inputStream)).use { reader ->
                reader.readLine()?.let { headers.addAll(it.split(",")) }
                reader.forEachLine { line ->
                    if (line.isNotBlank()) {
                        rowCount++
                        if (firstRow == null) firstRow = line
                    }
                }
            }
        }

        return CsvPreviewResult(rowCount, duplicateCount, firstRow, headers)
    }

    suspend fun commitImport(uri: Uri, mapping: CsvColumnMapping, source: String = "CSV"): CsvImportStats {
        val transactions = parseCsv(uri, mapping)

        var inserted = 0
        var skipped = 0
        var duplicates = 0

        for (tx in transactions) {
            val existingByUpiRef = tx.upiRefNo?.let { transactionDao.getByUpiRefNo(it).first() }
            val existingByType = if (existingByUpiRef == null && tx.upiRefNo == null) {
                // Fallback: check by amount + date + description
                val txList = transactionDao.getByDateRange(tx.timestamp, tx.timestamp)
                txList.find {
                    it.amountPaise == kotlin.math.abs(tx.amountPaise) &&
                    it.merchantClean?.let { merchant ->
                        tx.merchantClean?.let { newMerchant ->
                            merchant.contains(newMerchant.take(20), ignoreCase = true)
                        } == true
                    } == true
                }
            } else {
                null
            }

            if (existingByUpiRef != null || existingByType != null) {
                duplicates++
                skipped++
            } else {
                try {
                    transactionDao.insert(tx)
                    inserted++
                } catch (e: Exception) {
                    skipped++
                }
            }
        }

        return CsvImportStats(inserted, skipped, duplicates)
    }

    private suspend fun parseCsv(uri: Uri, mapping: CsvColumnMapping): List<TransactionEntity> {
        val transactions = mutableListOf<TransactionEntity>()

        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            BufferedReader(InputStreamReader(inputStream)).use { reader ->
                reader.readLine() // Skip header
                reader.forEachLine { line ->
                    val columns = line.split(",", limit = 8) // Limit to 8 parts max
                    if (columns.size > maxOf(mapping.descriptionIndex, mapping.debitIndex, mapping.creditIndex, mapping.dateIndex)) {
                        val date = DateParser.parseDate(columns[mapping.dateIndex])
                        val description = columns[mapping.descriptionIndex].trim().takeIf { it.isNotBlank() } ?: "N/A"
                        val debit = columns.getOrNull(mapping.debitIndex)?.trim()?.replace("[^0-9.]".toRegex(), "")?.toLongOrNull() ?: 0L
                        val credit = columns.getOrNull(mapping.creditIndex)?.trim()?.replace("[^0-9.]".toRegex(), "")?.toLongOrNull() ?: 0L

                        // Determine transaction type
                        val type = when {
                            mapping.typeIndex >= 0 && columns.size > mapping.typeIndex -> {
                                // Type column specified
                                val typeCol = columns[mapping.typeIndex].trim().lowercase()
                                when {
                                    typeCol.contains("income") -> TransactionType.CREDIT
                                    typeCol.contains("expense") -> TransactionType.DEBIT
                                    else -> TransactionType.DEBIT
                                }
                            }
                            debit > 0 -> TransactionType.DEBIT
                            credit > 0 -> TransactionType.CREDIT
                            else -> TransactionType.DEBIT
                        }

                        // Amount is always positive in the database
                        val amountPaise = if (debit > 0) debit else if (credit > 0) credit else 0L

                        transactions.add(TransactionEntity(
                            id = 0,
                            upiRefNo = null, // CSV entries may not have UPI ref - deduplication by amount+date+desc
                            amountPaise = amountPaise,
                            currency = "INR",
                            type = type,
                            timestamp = date,
                            merchantRaw = description,
                            merchantClean = description,
                            categoryId = null,
                            accountLast4 = null,
                            paymentApp = "CSV",
                            source = "CSV",
                            note = null,
                            isRecurring = false,
                            createdAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        ))
                    }
                }
            }
        }
        return transactions
    }
}