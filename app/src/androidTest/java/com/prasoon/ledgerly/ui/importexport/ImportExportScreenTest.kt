package com.prasoon.ledgerly.ui.importexport

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.prasoon.ledgerly.domain.usecase.CsvImportUseCase
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.YearMonth

class ImportExportScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun pickFileAndExportControls_renderAndTriggerCallbacks() {
        var pickFileClicked = false
        var exportedCsvMonth: String? = null
        var exportedPdfMonth: String? = null
        var state by mutableStateOf(
            ImportExportUiState.Content(
                step = ImportStep.PICK_FILE,
                selectedMonth = YearMonth.of(2026, 12)
            )
        )

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                ImportExportScreen(
                    uiState = state,
                    onPickCsvFile = { pickFileClicked = true },
                    onPreviousMonth = {
                        state = state.copy(selectedMonth = state.selectedMonth.minusMonths(1))
                    },
                    onNextMonth = {
                        state = state.copy(selectedMonth = state.selectedMonth.plusMonths(1))
                    },
                    onExportCsv = { exportedCsvMonth = it },
                    onExportPdf = { exportedPdfMonth = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("btn_pick_csv_file").performClick()
        assertTrue(pickFileClicked)

        composeTestRule.onNodeWithText("December 2026").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_prev_month").performScrollTo().performClick()
        composeTestRule.onNodeWithText("November 2026").assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_export_csv").performScrollTo().performClick()
        assertEquals("2026-11", exportedCsvMonth)

        composeTestRule.onNodeWithTag("btn_export_pdf").performScrollTo().performClick()
        assertEquals("2026-11", exportedPdfMonth)
    }

    @Test
    fun mappingPreviewAndResultSteps_renderExpectedCountsAndActions() {
        var previewClicked = false
        var confirmClicked = false
        var resetClicked = false
        var state by mutableStateOf(
            ImportExportUiState.Content(
                step = ImportStep.MAP_COLUMNS,
                selectedFileName = "bank_dec.csv",
                csvColumns = listOf(
                    CsvColumnOption(0, "1. Date"),
                    CsvColumnOption(1, "2. Description"),
                    CsvColumnOption(2, "3. Debit"),
                    CsvColumnOption(3, "4. Credit"),
                    CsvColumnOption(4, "5. Balance")
                ),
                mapping = CsvImportUseCase.CsvColumnMapping(0, 1, 2, 3, -1, 4)
            )
        )

        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = true) {
                ImportExportScreen(
                    uiState = state,
                    onPreviewImport = {
                        previewClicked = true
                        state = state.copy(
                            step = ImportStep.PREVIEW,
                            preview = CsvImportUseCase.ImportPreview(
                                rowCount = 25,
                                duplicateCount = 3,
                                header = "Date",
                                firstRowSample = "05/12/2026,UPI-SWIGGY,450.00,,18420.50"
                            )
                        )
                    },
                    onConfirmImport = {
                        confirmClicked = true
                        state = state.copy(
                            step = ImportStep.RESULT,
                            importResult = CsvImportUseCase.ImportResult(
                                insertedCount = 22,
                                skippedCount = 3,
                                duplicateCount = 3
                            )
                        )
                    },
                    onResetImport = { resetClicked = true }
                )
            }
        }

        // Mapping step
        composeTestRule.onNodeWithText("Map CSV columns").assertIsDisplayed()
        composeTestRule.onNodeWithTag("map_date").assertIsDisplayed()
        composeTestRule.onNodeWithTag("map_description").assertIsDisplayed()
        composeTestRule.onNodeWithTag("map_debit").assertIsDisplayed()
        composeTestRule.onNodeWithTag("map_credit").assertIsDisplayed()
        composeTestRule.onNodeWithTag("map_balance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_preview_import").performScrollTo().performClick()
        assertTrue(previewClicked)

        // Preview step
        composeTestRule.onNodeWithText("Import preview").assertIsDisplayed()
        composeTestRule.onNodeWithText("25").assertIsDisplayed()
        composeTestRule.onNodeWithText("3").assertIsDisplayed()
        composeTestRule.onNodeWithText("22").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_confirm_import").performScrollTo().performClick()
        assertTrue(confirmClicked)

        // Result step
        composeTestRule.onNodeWithText("Import complete").assertIsDisplayed()
        composeTestRule.onNodeWithText("22 transactions added to your ledger.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_import_another").performScrollTo().performClick()
        assertTrue(resetClicked)
    }

    @Test
    fun errorState_rendersMessageAndRetryAction() {
        var retried = false
        composeTestRule.setContent {
            LedgerlyTheme(darkTheme = false) {
                ImportExportScreen(
                    uiState = ImportExportUiState.Error("Failed to open CSV"),
                    onResetImport = { retried = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Failed to open CSV").assertIsDisplayed()
        composeTestRule.onNodeWithText("Try again").performClick()
        assertTrue(retried)
    }
}
