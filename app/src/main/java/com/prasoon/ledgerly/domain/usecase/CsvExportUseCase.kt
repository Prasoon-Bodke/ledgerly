package com.prasoon.ledgerly.domain.usecase

import com.prasoon.ledgerly.data.repository.CsvExportRepository
import com.prasoon.ledgerly.domain.enums.TransactionFilter
import com.prasoon.ledgerly.domain.enums.TransactionRepository
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

/**
 * Use case for exporting transactions to CSV format.
 */
class CsvExportUseCase @Inject constructor(
    private val repository: CsvExportRepository
) {

    data class ExportResult(
        val rowCount: Int,
        val startDate: Long,
        val endDate: Long
    )

    suspend fun exportToCsv(
        file: File,
        filter: TransactionFilter = TransactionFilter(),
        startDate: Long? = null,
        endDate: Long? = null
    ): ExportResult {
        var start = startDate ?: (filter.startDate ?: 0L)
        var end = endDate ?: (filter.endDate ?: System.currentTimeMillis())
        val limit = filter.limit
        val offset = filter.offset

        try {
            FileOutputStream(file).use { output ->
                repository.exportToCsv(output, start, end)
            }

            // Get row count from database
            val count = if (filter.startDate != null || filter.endDate != null) {
                // Count would need a count query - using limit estimate
                limit - offset
            } else {
                0
            }

            return ExportResult(
                rowCount = count,
                startDate = start,
                endDate = end
            )
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun exportMonthToCsv(file: File, yearMonth: String): ExportResult {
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

        return exportToCsv(file, startDate = start, endDate = end)
    }
}