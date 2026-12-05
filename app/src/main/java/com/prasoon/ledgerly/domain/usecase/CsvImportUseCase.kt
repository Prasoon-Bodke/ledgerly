package com.prasoon.ledgerly.domain.usecase

import android.net.Uri
import com.prasoon.ledgerly.data.repository.CsvImportExportRepository
import com.prasoon.ledgerly.data.repository.TransactionRepository
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.Transaction
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Use case for previewing and importing transactions from CSV files.
 * Handles deduplication by UPI reference number or by amount + date + description.
 */
class CsvImportUseCase @Inject constructor(
    private val repository: CsvImportExportRepository,
    private val transactionRepository: TransactionRepository,
    private val categorizer: com.prasoon.ledgerly.categorizer.TransactionCategorizer
) {

    data class CsvColumnMapping(
        val dateIndex: Int = 0,
        val descriptionIndex: Int = 1,
        val debitIndex: Int = 2,
        val creditIndex: Int = 3,
        val typeIndex: Int = -1,
        val balanceIndex: Int = -1
    )

    data class ImportPreview(
        val rowCount: Int,
        val duplicateCount: Int,
        val header: String?,
        val firstRowSample: String?
    )

    data class ImportResult(
        val insertedCount: Int,
        val skippedCount: Int,
        val duplicateCount: Int
    )

    suspend fun preview(uri: Uri, mapping: CsvColumnMapping): ImportPreview {
        val result = repository.previewImport(uri, toRepositoryMapping(mapping))
        return ImportPreview(
            rowCount = result.rowCount,
            duplicateCount = result.duplicateCount,
            header = result.headers.takeOrNull(0),
            firstRowSample = result.firstRow
        )
    }

    suspend fun import(
        uri: Uri,
        mapping: CsvColumnMapping,
        categories: List<Category> = emptyList(),
        source: String = "CSV"
    ): ImportResult {
        var inserted = 0
        var skipped = 0
        var duplicates = 0

        val entities = repository.commitImport(uri, toRepositoryMapping(mapping), source)

        for (entity in entities) {
            val tx = Transaction(
                id = entity.id,
                upiRef = entity.upiRefNo ?: "",
                upiRefNo = entity.upiRefNo,
                amountPaise = entity.amountPaise,
                type = entity.type,
                timestamp = entity.timestamp,
                merchantClean = entity.merchantClean,
                merchantRaw = entity.merchantRaw,
                source = entity.source,
                categoryId = categorizer.categorize(
                    Transaction(
                        id = entity.id,
                        upiRef = entity.upiRefNo ?: "",
                        amountPaise = entity.amountPaise,
                        type = entity.type,
                        timestamp = entity.timestamp,
                        merchantClean = entity.merchantClean,
                        source = entity.source,
                        isExpense = entity.type.name == "DEBIT"
                    ),
                    categories
                ),
                createdAt = entity.createdAt,
                updatedAt = entity.updatedAt
            )

            val existingByUpiRef = entity.upiRefNo?.let { ref ->
                transactionRepository.getByUpiRef(ref).first()
            }

            if (existingByUpiRef != null) {
                duplicates++
                skipped++
            } else {
                try {
                    transactionRepository.insert(tx)
                    inserted++
                } catch (e: Exception) {
                    skipped++
                }
            }
        }

        return ImportResult(inserted, skipped, duplicates)
    }

    private fun toRepositoryMapping(mapping: CsvColumnMapping) = CsvImportExportRepository.CsvColumnMapping(
        dateIndex = mapping.dateIndex,
        descriptionIndex = mapping.descriptionIndex,
        debitIndex = mapping.debitIndex,
        creditIndex = mapping.creditIndex,
        balanceIndex = mapping.balanceIndex
    )
}