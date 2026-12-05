package com.prasoon.ledgerly.ui.importexport

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prasoon.ledgerly.domain.enums.CategoryRepository
import com.prasoon.ledgerly.domain.usecase.CsvExportUseCase
import com.prasoon.ledgerly.domain.usecase.CsvImportUseCase
import com.prasoon.ledgerly.domain.usecase.PdfExportUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

enum class ImportStep {
    PICK_FILE,
    MAP_COLUMNS,
    PREVIEW,
    RESULT
}

enum class ExportFormat {
    CSV,
    PDF
}

data class CsvColumnOption(
    val index: Int,
    val label: String
)

sealed interface ImportExportUiState {
    data object Loading : ImportExportUiState
    data object Empty : ImportExportUiState
    data class Error(val message: String) : ImportExportUiState

    data class Content(
        val step: ImportStep = ImportStep.PICK_FILE,
        val selectedFileName: String? = null,
        val selectedUri: Uri? = null,
        val csvColumns: List<CsvColumnOption> = emptyList(),
        val mapping: CsvImportUseCase.CsvColumnMapping = CsvImportUseCase.CsvColumnMapping(),
        val preview: CsvImportUseCase.ImportPreview? = null,
        val importResult: CsvImportUseCase.ImportResult? = null,
        val isImportBusy: Boolean = false,
        val importError: String? = null,
        val selectedMonth: YearMonth = YearMonth.now(),
        val isExportBusy: Boolean = false,
        val exportMessage: String? = null,
        val exportError: String? = null
    ) : ImportExportUiState {
        val selectedMonthCode: String
            get() = selectedMonth.toString()

        val selectedMonthLabel: String
            get() {
                val monthName = selectedMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                return "$monthName ${selectedMonth.year}"
            }
    }
}

@HiltViewModel
class ImportExportViewModel @Inject constructor(
    private val csvImportUseCase: CsvImportUseCase,
    private val csvExportUseCase: CsvExportUseCase,
    private val pdfExportUseCase: PdfExportUseCase,
    private val categoryRepository: CategoryRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow<ImportExportUiState>(ImportExportUiState.Content())
    val uiState: StateFlow<ImportExportUiState> = _uiState.asStateFlow()

    fun onFileSelected(uri: Uri) {
        viewModelScope.launch {
            updateContent {
                it.copy(
                    isImportBusy = true,
                    importError = null,
                    preview = null,
                    importResult = null
                )
            }

            try {
                val fileName = withContext(Dispatchers.IO) { resolveFileName(uri) }
                val headers = withContext(Dispatchers.IO) { readCsvHeaders(uri) }
                val columnOptions = buildColumnOptions(headers)
                val autoMapping = detectDefaultMapping(headers)

                updateContent {
                    it.copy(
                        step = ImportStep.MAP_COLUMNS,
                        selectedFileName = fileName,
                        selectedUri = uri,
                        csvColumns = columnOptions,
                        mapping = autoMapping,
                        isImportBusy = false,
                        importError = null
                    )
                }
            } catch (e: Exception) {
                updateContent {
                    it.copy(
                        isImportBusy = false,
                        importError = e.message ?: "Unable to read the selected CSV file."
                    )
                }
            }
        }
    }

    fun onMappingChanged(mapping: CsvImportUseCase.CsvColumnMapping) {
        updateContent {
            it.copy(
                mapping = mapping,
                importError = null
            )
        }
    }

    fun onPreviewImport() {
        val current = _uiState.value as? ImportExportUiState.Content ?: return
        val uri = current.selectedUri ?: return

        viewModelScope.launch {
            updateContent { it.copy(isImportBusy = true, importError = null) }
            try {
                val preview = withContext(Dispatchers.IO) {
                    csvImportUseCase.preview(uri, current.mapping)
                }
                updateContent {
                    it.copy(
                        step = ImportStep.PREVIEW,
                        preview = preview,
                        isImportBusy = false,
                        importError = null
                    )
                }
            } catch (e: Exception) {
                updateContent {
                    it.copy(
                        isImportBusy = false,
                        importError = e.message ?: "Unable to preview CSV rows."
                    )
                }
            }
        }
    }

    fun onBackToMapping() {
        updateContent {
            it.copy(
                step = ImportStep.MAP_COLUMNS,
                importError = null
            )
        }
    }

    fun onConfirmImport() {
        val current = _uiState.value as? ImportExportUiState.Content ?: return
        val uri = current.selectedUri ?: return

        viewModelScope.launch {
            updateContent { it.copy(isImportBusy = true, importError = null) }
            try {
                val categories = categoryRepository.observeAll().first()
                val result = withContext(Dispatchers.IO) {
                    csvImportUseCase.import(
                        uri = uri,
                        mapping = current.mapping,
                        categories = categories
                    )
                }
                updateContent {
                    it.copy(
                        step = ImportStep.RESULT,
                        importResult = result,
                        isImportBusy = false,
                        importError = null
                    )
                }
            } catch (e: Exception) {
                updateContent {
                    it.copy(
                        isImportBusy = false,
                        importError = e.message ?: "Failed to import transactions."
                    )
                }
            }
        }
    }

    fun onResetImport() {
        updateContent {
            it.copy(
                step = ImportStep.PICK_FILE,
                selectedFileName = null,
                selectedUri = null,
                csvColumns = emptyList(),
                mapping = CsvImportUseCase.CsvColumnMapping(),
                preview = null,
                importResult = null,
                isImportBusy = false,
                importError = null
            )
        }
    }

    fun onPreviousMonth() {
        updateContent {
            it.copy(
                selectedMonth = it.selectedMonth.minusMonths(1),
                exportMessage = null,
                exportError = null
            )
        }
    }

    fun onNextMonth() {
        updateContent {
            it.copy(
                selectedMonth = it.selectedMonth.plusMonths(1),
                exportMessage = null,
                exportError = null
            )
        }
    }

    fun onExportToUri(format: ExportFormat, destinationUri: Uri) {
        val current = _uiState.value as? ImportExportUiState.Content ?: return
        val yearMonth = current.selectedMonthCode
        val monthLabel = current.selectedMonthLabel

        viewModelScope.launch {
            updateContent {
                it.copy(
                    isExportBusy = true,
                    exportMessage = null,
                    exportError = null
                )
            }

            try {
                val extension = if (format == ExportFormat.CSV) "csv" else "pdf"
                val tempFile = File(context.cacheDir, "ledgerly_export_${yearMonth}.$extension")

                withContext(Dispatchers.IO) {
                    try {
                        when (format) {
                            ExportFormat.CSV -> csvExportUseCase.exportMonthToCsv(tempFile, yearMonth)
                            ExportFormat.PDF -> pdfExportUseCase.exportMonthToPdf(tempFile, yearMonth)
                        }

                        context.contentResolver.openOutputStream(destinationUri)?.use { output ->
                            tempFile.inputStream().use { input ->
                                input.copyTo(output)
                            }
                        } ?: error("Could not open destination file for writing.")
                    } finally {
                        tempFile.delete()
                    }
                }

                val formatLabel = if (format == ExportFormat.CSV) "CSV" else "PDF"
                updateContent {
                    it.copy(
                        isExportBusy = false,
                        exportMessage = "Exported $formatLabel for $monthLabel",
                        exportError = null
                    )
                }
            } catch (e: Exception) {
                updateContent {
                    it.copy(
                        isExportBusy = false,
                        exportError = e.message ?: "Export failed."
                    )
                }
            }
        }
    }

    fun onClearMessages() {
        updateContent {
            it.copy(
                importError = null,
                exportMessage = null,
                exportError = null
            )
        }
    }

    private inline fun updateContent(transform: (ImportExportUiState.Content) -> ImportExportUiState.Content) {
        _uiState.update { state ->
            val current = state as? ImportExportUiState.Content ?: ImportExportUiState.Content()
            transform(current)
        }
    }

    private fun resolveFileName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "statement.csv"
    }

    private fun readCsvHeaders(uri: Uri): List<String> {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream)).use { reader ->
                val headerLine = reader.readLine()?.trim()
                if (!headerLine.isNullOrBlank()) {
                    return headerLine.split(",").map { it.trim().removeSurrounding("\"") }
                }
            }
        }
        return emptyList()
    }

    private fun buildColumnOptions(headers: List<String>): List<CsvColumnOption> {
        if (headers.isEmpty()) {
            return (0..7).map { index -> CsvColumnOption(index, "Column ${index + 1}") }
        }
        return headers.mapIndexed { index, title ->
            val clean = title.ifBlank { "Column ${index + 1}" }
            CsvColumnOption(index = index, label = "${index + 1}. $clean")
        }
    }

    private fun detectDefaultMapping(headers: List<String>): CsvImportUseCase.CsvColumnMapping {
        if (headers.isEmpty()) return CsvImportUseCase.CsvColumnMapping()

        fun findIndex(vararg keywords: String): Int {
            return headers.indexOfFirst { header ->
                val lower = header.lowercase(Locale.ENGLISH)
                keywords.any { kw -> lower.contains(kw) }
            }
        }

        val dateIdx = findIndex("date", "txn date", "value dt").takeIf { it >= 0 } ?: 0
        val descIdx = findIndex("desc", "narration", "particular", "remark", "merchant").takeIf { it >= 0 } ?: 1
        val debitIdx = findIndex("debit", "withdrawal", "dr").takeIf { it >= 0 } ?: 2
        val creditIdx = findIndex("credit", "deposit", "cr").takeIf { it >= 0 } ?: 3
        val balanceIdx = findIndex("balance", "bal")

        return CsvImportUseCase.CsvColumnMapping(
            dateIndex = dateIdx,
            descriptionIndex = descIdx,
            debitIndex = debitIdx,
            creditIndex = creditIdx,
            balanceIndex = balanceIdx
        )
    }
}
