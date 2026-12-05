package com.prasoon.ledgerly.ui.importexport

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.List
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prasoon.ledgerly.domain.usecase.CsvImportUseCase
import com.prasoon.ledgerly.ui.components.EmptyState
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme
import java.time.YearMonth

@Composable
fun ImportExportRoute(
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ImportExportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val openCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onFileSelected(uri)
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onExportToUri(ExportFormat.CSV, uri)
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onExportToUri(ExportFormat.PDF, uri)
        }
    }

    ImportExportScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onPickCsvFile = {
            openCsvLauncher.launch(
                arrayOf(
                    "text/csv",
                    "text/comma-separated-values",
                    "application/csv",
                    "*/*"
                )
            )
        },
        onMappingChanged = viewModel::onMappingChanged,
        onPreviewImport = viewModel::onPreviewImport,
        onBackToMapping = viewModel::onBackToMapping,
        onConfirmImport = viewModel::onConfirmImport,
        onResetImport = viewModel::onResetImport,
        onPreviousMonth = viewModel::onPreviousMonth,
        onNextMonth = viewModel::onNextMonth,
        onExportCsv = { monthCode ->
            createCsvLauncher.launch("ledgerly_$monthCode.csv")
        },
        onExportPdf = { monthCode ->
            createPdfLauncher.launch("ledgerly_$monthCode.pdf")
        },
        onMessageShown = viewModel::onClearMessages,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportExportScreen(
    uiState: ImportExportUiState,
    onNavigateBack: () -> Unit = {},
    onPickCsvFile: () -> Unit = {},
    onMappingChanged: (CsvImportUseCase.CsvColumnMapping) -> Unit = {},
    onPreviewImport: () -> Unit = {},
    onBackToMapping: () -> Unit = {},
    onConfirmImport: () -> Unit = {},
    onResetImport: () -> Unit = {},
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onExportCsv: (String) -> Unit = {},
    onExportPdf: (String) -> Unit = {},
    onMessageShown: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val contentState = uiState as? ImportExportUiState.Content

    LaunchedEffect(
        contentState?.importError,
        contentState?.exportMessage,
        contentState?.exportError
    ) {
        val message = contentState?.importError
            ?: contentState?.exportError
            ?: contentState?.exportMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            onMessageShown()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LedgerlyTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = LedgerlyTheme.colorScheme.inverseSurface,
                    contentColor = LedgerlyTheme.colorScheme.inverseOnSurface,
                    actionColor = LedgerlyTheme.colorScheme.inversePrimary
                )
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Import & export",
                        style = LedgerlyTheme.typography.titleLarge,
                        color = LedgerlyTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("btn_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = LedgerlyTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = LedgerlyTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        when (uiState) {
            ImportExportUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
                }
            }

            ImportExportUiState.Empty -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "No import or export active",
                        description = "Choose a bank statement CSV to import or export a monthly report.",
                        actionLabel = "Choose CSV file",
                        onActionClick = onPickCsvFile
                    )
                }
            }

            is ImportExportUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Something went wrong",
                        description = uiState.message,
                        actionLabel = "Try again",
                        onActionClick = onResetImport
                    )
                }
            }

            is ImportExportUiState.Content -> {
                val isDark = isSystemInDarkTheme()
                val containerColor = if (isDark) {
                    LedgerlyTheme.colorScheme.surfaceContainer
                } else {
                    LedgerlyTheme.colorScheme.surfaceContainerLowest
                }
                val subtleContainerColor = if (isDark) {
                    LedgerlyTheme.colorScheme.surfaceContainerHigh
                } else {
                    LedgerlyTheme.colorScheme.surfaceContainerLow
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        horizontal = LedgerlySpacing.pageMargin,
                        vertical = LedgerlySpacing.gutterMd
                    ),
                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.section)
                ) {
                    // Section 1: CSV Import
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)) {
                            Text(
                                text = "IMPORT BANK CSV",
                                style = LedgerlyTheme.typography.labelMedium,
                                color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = LedgerlySpacing.gutterXs)
                            )

                            ImportStepIndicator(currentStep = uiState.step)

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = LedgerlyTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = containerColor),
                                elevation = CardDefaults.cardElevation(
                                    defaultElevation = if (isDark) 0.dp else 1.dp
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(LedgerlySpacing.cardPadding),
                                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                                ) {
                                    when (uiState.step) {
                                        ImportStep.PICK_FILE -> {
                                            PickFileStep(
                                                isBusy = uiState.isImportBusy,
                                                onPickCsvFile = onPickCsvFile
                                            )
                                        }

                                        ImportStep.MAP_COLUMNS -> {
                                            ColumnMappingStep(
                                                fileName = uiState.selectedFileName ?: "statement.csv",
                                                columns = uiState.csvColumns,
                                                mapping = uiState.mapping,
                                                isBusy = uiState.isImportBusy,
                                                subtleBg = subtleContainerColor,
                                                onMappingChanged = onMappingChanged,
                                                onPickAnotherFile = onPickCsvFile,
                                                onPreviewImport = onPreviewImport
                                            )
                                        }

                                        ImportStep.PREVIEW -> {
                                            PreviewStep(
                                                fileName = uiState.selectedFileName ?: "statement.csv",
                                                preview = uiState.preview,
                                                isBusy = uiState.isImportBusy,
                                                subtleBg = subtleContainerColor,
                                                onBackToMapping = onBackToMapping,
                                                onConfirmImport = onConfirmImport
                                            )
                                        }

                                        ImportStep.RESULT -> {
                                            ResultSummaryStep(
                                                result = uiState.importResult,
                                                subtleBg = subtleContainerColor,
                                                onResetImport = onResetImport
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Section 2: Export CSV & PDF
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)) {
                            Text(
                                text = "EXPORT TRANSACTIONS",
                                style = LedgerlyTheme.typography.labelMedium,
                                color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = LedgerlySpacing.gutterXs)
                            )

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = LedgerlyTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = containerColor),
                                elevation = CardDefaults.cardElevation(
                                    defaultElevation = if (isDark) 0.dp else 1.dp
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(LedgerlySpacing.cardPadding),
                                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
                                        Text(
                                            text = "Select month",
                                            style = LedgerlyTheme.typography.titleMedium,
                                            color = LedgerlyTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Export your monthly statement as CSV or formatted PDF.",
                                            style = LedgerlyTheme.typography.bodyMedium,
                                            color = LedgerlyTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    MonthSelectorRow(
                                        monthLabel = uiState.selectedMonthLabel,
                                        subtleBg = subtleContainerColor,
                                        enabled = !uiState.isExportBusy,
                                        onPreviousMonth = onPreviousMonth,
                                        onNextMonth = onNextMonth
                                    )

                                    if (uiState.isExportBusy) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                                color = LedgerlyTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.size(LedgerlySpacing.gutterSm))
                                            Text(
                                                text = "Preparing export...",
                                                style = LedgerlyTheme.typography.bodyMedium,
                                                color = LedgerlyTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                                    ) {
                                        Button(
                                            onClick = { onExportCsv(uiState.selectedMonthCode) },
                                            enabled = !uiState.isExportBusy,
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                                                .testTag("btn_export_csv"),
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = LedgerlyTheme.colorScheme.primary,
                                                contentColor = LedgerlyTheme.colorScheme.onPrimary
                                            )
                                        ) {
                                            Text(
                                                text = "Export CSV",
                                                style = LedgerlyTheme.typography.labelLarge
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = { onExportPdf(uiState.selectedMonthCode) },
                                            enabled = !uiState.isExportBusy,
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                                                .testTag("btn_export_pdf"),
                                            shape = CircleShape,
                                            border = BorderStroke(
                                                1.dp,
                                                LedgerlyTheme.colorScheme.outlineVariant
                                            ),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = LedgerlyTheme.colorScheme.primary
                                            )
                                        ) {
                                            Text(
                                                text = "Export PDF",
                                                style = LedgerlyTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(LedgerlySpacing.gutterMd))
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportStepIndicator(currentStep: ImportStep) {
    val steps = listOf(
        ImportStep.PICK_FILE to "1. File",
        ImportStep.MAP_COLUMNS to "2. Map",
        ImportStep.PREVIEW to "3. Preview",
        ImportStep.RESULT to "4. Done"
    )
    val currentIndex = steps.indexOfFirst { it.first == currentStep }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
    ) {
        steps.forEachIndexed { index, (_, label) ->
            val isActive = index == currentIndex
            val isCompleted = index < currentIndex
            val bgColor = when {
                isActive -> LedgerlyTheme.colorScheme.secondaryContainer
                isCompleted -> LedgerlyTheme.colors.creditContainer
                else -> LedgerlyTheme.colorScheme.surfaceContainerLow
            }
            val textColor = when {
                isActive -> LedgerlyTheme.colorScheme.onSecondaryContainer
                isCompleted -> LedgerlyTheme.colors.onCreditContainer
                else -> LedgerlyTheme.colorScheme.onSurfaceVariant
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(LedgerlyTheme.shapes.small)
                    .background(bgColor)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = LedgerlyTheme.typography.labelSmall,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PickFileStep(
    isBusy: Boolean,
    onPickCsvFile: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(LedgerlyTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.List,
                    contentDescription = null,
                    tint = LedgerlyTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Select bank statement CSV",
                    style = LedgerlyTheme.typography.titleMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
                Text(
                    text = "Uses Android's file picker — no storage permission needed.",
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Button(
            onClick = onPickCsvFile,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                .testTag("btn_pick_csv_file"),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = LedgerlyTheme.colorScheme.primary,
                contentColor = LedgerlyTheme.colorScheme.onPrimary
            )
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = LedgerlyTheme.colorScheme.onPrimary
                )
            } else {
                Text(
                    text = "Choose CSV file",
                    style = LedgerlyTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun ColumnMappingStep(
    fileName: String,
    columns: List<CsvColumnOption>,
    mapping: CsvImportUseCase.CsvColumnMapping,
    isBusy: Boolean,
    subtleBg: Color,
    onMappingChanged: (CsvImportUseCase.CsvColumnMapping) -> Unit,
    onPickAnotherFile: () -> Unit,
    onPreviewImport: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(LedgerlyTheme.shapes.small)
                .background(subtleBg)
                .padding(horizontal = LedgerlySpacing.gutterMd, vertical = LedgerlySpacing.gutterSm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = fileName,
                style = LedgerlyTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = LedgerlyTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Change",
                style = LedgerlyTheme.typography.labelMedium,
                color = LedgerlyTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(enabled = !isBusy) { onPickAnotherFile() }
                    .padding(start = LedgerlySpacing.gutterSm)
                    .testTag("btn_change_csv_file")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
            Text(
                text = "Map CSV columns",
                style = LedgerlyTheme.typography.titleMedium,
                color = LedgerlyTheme.colorScheme.onSurface
            )
            Text(
                text = "Match your statement columns to Ledgerly fields.",
                style = LedgerlyTheme.typography.bodyMedium,
                color = LedgerlyTheme.colorScheme.onSurfaceVariant
            )
        }

        ColumnMappingDropdown(
            label = "Date",
            selectedIndex = mapping.dateIndex,
            options = columns,
            allowNone = false,
            subtleBg = subtleBg,
            testTag = "map_date",
            onSelected = { idx -> onMappingChanged(mapping.copy(dateIndex = idx)) }
        )
        ColumnMappingDropdown(
            label = "Description",
            selectedIndex = mapping.descriptionIndex,
            options = columns,
            allowNone = false,
            subtleBg = subtleBg,
            testTag = "map_description",
            onSelected = { idx -> onMappingChanged(mapping.copy(descriptionIndex = idx)) }
        )
        ColumnMappingDropdown(
            label = "Debit",
            selectedIndex = mapping.debitIndex,
            options = columns,
            allowNone = true,
            subtleBg = subtleBg,
            testTag = "map_debit",
            onSelected = { idx -> onMappingChanged(mapping.copy(debitIndex = idx)) }
        )
        ColumnMappingDropdown(
            label = "Credit",
            selectedIndex = mapping.creditIndex,
            options = columns,
            allowNone = true,
            subtleBg = subtleBg,
            testTag = "map_credit",
            onSelected = { idx -> onMappingChanged(mapping.copy(creditIndex = idx)) }
        )
        ColumnMappingDropdown(
            label = "Balance (optional)",
            selectedIndex = mapping.balanceIndex,
            options = columns,
            allowNone = true,
            subtleBg = subtleBg,
            testTag = "map_balance",
            onSelected = { idx -> onMappingChanged(mapping.copy(balanceIndex = idx)) }
        )

        Button(
            onClick = onPreviewImport,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                .testTag("btn_preview_import"),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = LedgerlyTheme.colorScheme.primary,
                contentColor = LedgerlyTheme.colorScheme.onPrimary
            )
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = LedgerlyTheme.colorScheme.onPrimary
                )
            } else {
                Text(
                    text = "Preview import",
                    style = LedgerlyTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun ColumnMappingDropdown(
    label: String,
    selectedIndex: Int,
    options: List<CsvColumnOption>,
    allowNone: Boolean,
    subtleBg: Color,
    testTag: String,
    onSelected: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = when {
        selectedIndex < 0 -> "Not mapped"
        else -> options.firstOrNull { it.index == selectedIndex }?.label ?: "Column ${selectedIndex + 1}"
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                .clip(LedgerlyTheme.shapes.small)
                .background(subtleBg)
                .clickable { expanded = true }
                .padding(horizontal = LedgerlySpacing.gutterMd, vertical = LedgerlySpacing.gutterSm)
                .testTag(testTag),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = LedgerlyTheme.typography.bodyMedium,
                color = LedgerlyTheme.colorScheme.onSurface
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
            ) {
                Text(
                    text = selectedLabel,
                    style = LedgerlyTheme.typography.labelMedium,
                    color = LedgerlyTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = LedgerlyTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            if (allowNone) {
                DropdownMenuItem(
                    text = { Text("Not mapped") },
                    onClick = {
                        expanded = false
                        onSelected(-1)
                    }
                )
            }
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        expanded = false
                        onSelected(option.index)
                    }
                )
            }
        }
    }
}

@Composable
private fun PreviewStep(
    fileName: String,
    preview: CsvImportUseCase.ImportPreview?,
    isBusy: Boolean,
    subtleBg: Color,
    onBackToMapping: () -> Unit,
    onConfirmImport: () -> Unit
) {
    val rowCount = preview?.rowCount ?: 0
    val duplicateCount = preview?.duplicateCount ?: 0
    val readyCount = (rowCount - duplicateCount).coerceAtLeast(0)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
            Text(
                text = "Import preview",
                style = LedgerlyTheme.typography.titleMedium,
                color = LedgerlyTheme.colorScheme.onSurface
            )
            Text(
                text = fileName,
                style = LedgerlyTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
        ) {
            MetricTile(
                label = "Total rows",
                value = rowCount.toString(),
                valueColor = LedgerlyTheme.colorScheme.onSurface,
                bgColor = subtleBg,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "Duplicates skipped",
                value = duplicateCount.toString(),
                valueColor = LedgerlyTheme.colors.warning,
                bgColor = subtleBg,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "To import",
                value = readyCount.toString(),
                valueColor = LedgerlyTheme.colors.credit,
                bgColor = subtleBg,
                modifier = Modifier.weight(1f)
            )
        }

        if (!preview?.firstRowSample.isNullOrBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(LedgerlyTheme.shapes.small)
                    .background(subtleBg)
                    .padding(LedgerlySpacing.gutterMd),
                verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
            ) {
                Text(
                    text = "Sample row",
                    style = LedgerlyTheme.typography.labelMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = preview?.firstRowSample.orEmpty(),
                    style = LedgerlyTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    color = LedgerlyTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
        ) {
            OutlinedButton(
                onClick = onBackToMapping,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                    .testTag("btn_back_to_mapping"),
                shape = CircleShape,
                border = BorderStroke(1.dp, LedgerlyTheme.colorScheme.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = LedgerlyTheme.colorScheme.onSurface
                )
            ) {
                Text(
                    text = "Edit mapping",
                    style = LedgerlyTheme.typography.labelLarge
                )
            }

            Button(
                onClick = onConfirmImport,
                enabled = !isBusy && rowCount > 0,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                    .testTag("btn_confirm_import"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LedgerlyTheme.colorScheme.primary,
                    contentColor = LedgerlyTheme.colorScheme.onPrimary
                )
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = LedgerlyTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        text = "Confirm import",
                        style = LedgerlyTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultSummaryStep(
    result: CsvImportUseCase.ImportResult?,
    subtleBg: Color,
    onResetImport: () -> Unit
) {
    val inserted = result?.insertedCount ?: 0
    val duplicates = result?.duplicateCount ?: 0
    val skipped = result?.skippedCount ?: 0

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(LedgerlyTheme.colors.creditContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = LedgerlyTheme.colors.onCreditContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Import complete",
                    style = LedgerlyTheme.typography.titleMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
                Text(
                    text = "$inserted transactions added to your ledger.",
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(
            color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
        ) {
            MetricTile(
                label = "Imported",
                value = inserted.toString(),
                valueColor = LedgerlyTheme.colors.credit,
                bgColor = subtleBg,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "Duplicates",
                value = duplicates.toString(),
                valueColor = LedgerlyTheme.colors.warning,
                bgColor = subtleBg,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "Skipped",
                value = skipped.toString(),
                valueColor = LedgerlyTheme.colorScheme.onSurfaceVariant,
                bgColor = subtleBg,
                modifier = Modifier.weight(1f)
            )
        }

        Button(
            onClick = onResetImport,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                .testTag("btn_import_another"),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = LedgerlyTheme.colorScheme.primary,
                contentColor = LedgerlyTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                text = "Import another file",
                style = LedgerlyTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    valueColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(LedgerlyTheme.shapes.small)
            .background(bgColor)
            .padding(LedgerlySpacing.gutterSm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = LedgerlyTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            color = valueColor
        )
        Text(
            text = label,
            style = LedgerlyTheme.typography.labelSmall,
            color = LedgerlyTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MonthSelectorRow(
    monthLabel: String,
    subtleBg: Color,
    enabled: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LedgerlyTheme.shapes.medium)
            .background(subtleBg)
            .padding(horizontal = LedgerlySpacing.gutterXs, vertical = LedgerlySpacing.gutterXs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onPreviousMonth,
            enabled = enabled,
            modifier = Modifier
                .size(LedgerlySpacing.minTouchTarget)
                .testTag("btn_prev_month")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = "Previous month",
                tint = LedgerlyTheme.colorScheme.onSurface
            )
        }

        Text(
            text = monthLabel,
            style = LedgerlyTheme.typography.titleMedium,
            color = LedgerlyTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("text_selected_month")
        )

        IconButton(
            onClick = onNextMonth,
            enabled = enabled,
            modifier = Modifier
                .size(LedgerlySpacing.minTouchTarget)
                .testTag("btn_next_month")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "Next month",
                tint = LedgerlyTheme.colorScheme.onSurface
            )
        }
    }
}

@Preview(name = "ImportExport Pick File Light", showBackground = true)
@Composable
private fun ImportExportPickFileLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            ImportExportScreen(
                uiState = ImportExportUiState.Content(
                    step = ImportStep.PICK_FILE,
                    selectedMonth = YearMonth.of(2026, 12)
                )
            )
        }
    }
}

@Preview(name = "ImportExport Mapping Dark", showBackground = true)
@Composable
private fun ImportExportMappingDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            ImportExportScreen(
                uiState = ImportExportUiState.Content(
                    step = ImportStep.MAP_COLUMNS,
                    selectedFileName = "hdfc_dec_2026.csv",
                    csvColumns = listOf(
                        CsvColumnOption(0, "1. Date"),
                        CsvColumnOption(1, "2. Narration"),
                        CsvColumnOption(2, "3. Debit"),
                        CsvColumnOption(3, "4. Credit"),
                        CsvColumnOption(4, "5. Balance")
                    ),
                    mapping = CsvImportUseCase.CsvColumnMapping(0, 1, 2, 3, -1, 4),
                    selectedMonth = YearMonth.of(2026, 12)
                )
            )
        }
    }
}

@Preview(name = "ImportExport Preview Light", showBackground = true)
@Composable
private fun ImportExportPreviewLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            ImportExportScreen(
                uiState = ImportExportUiState.Content(
                    step = ImportStep.PREVIEW,
                    selectedFileName = "hdfc_dec_2026.csv",
                    preview = CsvImportUseCase.ImportPreview(
                        rowCount = 42,
                        duplicateCount = 4,
                        header = "Date",
                        firstRowSample = "05/12/2026,UPI-SWIGGY-1234,450.00,,18420.50"
                    ),
                    selectedMonth = YearMonth.of(2026, 12)
                )
            )
        }
    }
}

@Preview(name = "ImportExport Result Dark", showBackground = true)
@Composable
private fun ImportExportResultDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            ImportExportScreen(
                uiState = ImportExportUiState.Content(
                    step = ImportStep.RESULT,
                    selectedFileName = "hdfc_dec_2026.csv",
                    importResult = CsvImportUseCase.ImportResult(
                        insertedCount = 38,
                        skippedCount = 4,
                        duplicateCount = 4
                    ),
                    selectedMonth = YearMonth.of(2026, 12)
                )
            )
        }
    }
}

@Preview(name = "ImportExport Loading Light", showBackground = true)
@Composable
private fun ImportExportLoadingPreview() {
    LedgerlyTheme(darkTheme = false) {
        ImportExportScreen(uiState = ImportExportUiState.Loading)
    }
}

@Preview(name = "ImportExport Error Dark", showBackground = true)
@Composable
private fun ImportExportErrorPreview() {
    LedgerlyTheme(darkTheme = true) {
        ImportExportScreen(uiState = ImportExportUiState.Error("Unable to access statement."))
    }
}
