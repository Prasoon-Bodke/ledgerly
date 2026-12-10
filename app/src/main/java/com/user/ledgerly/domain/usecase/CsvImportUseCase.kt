package com.user.ledgerly.domain.usecase

import android.net.Uri
import com.user.ledgerly.data.repository.CsvImportExportRepository
import com.user.ledgerly.domain.model.Category
import javax.inject.Inject

/**
 * Use case for previewing and importing transactions from CSV files.
 * Duplicate detection runs in [CsvImportExportRepository].
 */
class CsvImportUseCase @Inject constructor(
    private val repository: CsvImportExportRepository,
    private val categorizer: com.user.ledgerly.categorizer.TransactionCategorizer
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
            header = result.headers.getOrNull(0),
            firstRowSample = result.firstRow
        )
    }

    suspend fun import(
        uri: Uri,
        mapping: CsvColumnMapping,
        categories: List<Category> = emptyList(),
        source: String = "CSV"
    ): ImportResult {
        val stats = repository.commitImport(uri, toRepositoryMapping(mapping), source)
        return ImportResult(
            insertedCount = stats.insertedCount,
            skippedCount = stats.skippedCount,
            duplicateCount = stats.duplicateCount
        )
    }

    private fun toRepositoryMapping(mapping: CsvColumnMapping) =
        CsvImportExportRepository.CsvColumnMapping(
            dateIndex = mapping.dateIndex,
            descriptionIndex = mapping.descriptionIndex,
            debitIndex = mapping.debitIndex,
            creditIndex = mapping.creditIndex,
            typeIndex = mapping.typeIndex,
            balanceIndex = mapping.balanceIndex
        )
}
