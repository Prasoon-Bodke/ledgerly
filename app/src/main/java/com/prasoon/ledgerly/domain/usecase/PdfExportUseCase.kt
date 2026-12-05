package com.prasoon.ledgerly.domain.usecase

import com.prasoon.ledgerly.export.PdfExportManager
import com.prasoon.ledgerly.domain.enums.TransactionFilter
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

/**
 * Use case for exporting transactions to PDF format.
 */
class PdfExportUseCase @Inject constructor(
    private val pdfExportManager: PdfExportManager
) {

    data class ExportResult(
        val rowCount: Int,
        val startDate: Long,
        val endDate: Long,
        val yearMonth: String? = null
    )

    suspend fun exportToPdf(
        file: File,
        filter: TransactionFilter = TransactionFilter(),
        startDate: Long? = null,
        endDate: Long? = null,
        yearMonth: String? = null
    ): ExportResult {
        var start = startDate ?: (filter.startDate ?: 0L)
        var end = endDate ?: (filter.endDate ?: System.currentTimeMillis())

        try {
            FileOutputStream(file).use { output ->
                pdfExportManager.exportToPdf(output, start, end, yearMonth ?: formatYearMonth(start))
            }

            return ExportResult(
                rowCount = 0, // Would need count query
                startDate = start,
                endDate = end,
                yearMonth = yearMonth
            )
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun exportMonthToPdf(file: File, yearMonth: String): ExportResult {
        val parts = yearMonth.split("-")
        val year = parts[0].toInt()
        val month = parts[1].toInt()

        val calendar = java.util.Calendar.getInstance()
        calendar.set(year, month - 1, 1, 0, 0, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        val start = calendar.timeInMillis

        calendar.add(java.util.Calendar.MONTH, 1)
        calendar.add(java.util.Calendar.MILLISECOND, -1)
        val end = calendar.timeInMillis

        return exportToPdf(file, startDate = start, endDate = end, yearMonth = yearMonth)
    }

    private fun formatYearMonth(timestamp: Long): String {
        val calendar = java.util.Calendar.getInstance()
        calendar.timeInMillis = timestamp
        return "${calendar.get(java.util.Calendar.YEAR)}-${calendar.get(java.util.Calendar.MONTH) + 1}"
    }
}