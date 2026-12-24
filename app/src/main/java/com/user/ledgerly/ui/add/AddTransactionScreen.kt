package com.user.ledgerly.ui.add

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.user.ledgerly.domain.model.Category
import com.user.ledgerly.ui.components.CategoryIcon
import com.user.ledgerly.ui.components.EmptyState
import com.user.ledgerly.ui.theme.LedgerlySpacing
import com.user.ledgerly.ui.theme.LedgerlyTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun AddTransactionRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddTransactionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState) {
        if ((uiState as? AddTransactionUiState.Content)?.isSaved == true) {
            onNavigateBack()
        }
    }

    AddTransactionScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onToggleType = viewModel::onToggleType,
        onAmountChanged = viewModel::onAmountChanged,
        onMerchantChanged = viewModel::onMerchantChanged,
        onCategorySelected = viewModel::onCategorySelected,
        onDateTimeSelected = viewModel::onDateTimeSelected,
        onPaymentAppSelected = viewModel::onPaymentAppSelected,
        onNoteChanged = viewModel::onNoteChanged,
        onSave = viewModel::onSave,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionScreen(
    uiState: AddTransactionUiState,
    onNavigateBack: () -> Unit = {},
    onToggleType: (Boolean) -> Unit = {},
    onAmountChanged: (String) -> Unit = {},
    onMerchantChanged: (String) -> Unit = {},
    onCategorySelected: (Long) -> Unit = {},
    onDateTimeSelected: (Long) -> Unit = {},
    onPaymentAppSelected: (String) -> Unit = {},
    onNoteChanged: (String) -> Unit = {},
    onSave: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pendingDateMillis by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        modifier = modifier,
        containerColor = LedgerlyTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LedgerlySpacing.pageMargin, vertical = LedgerlySpacing.gutterMd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                val iconButtonBg = if (isSystemInDarkTheme()) {
                    LedgerlyTheme.colorScheme.surfaceContainerHigh
                } else {
                    LedgerlyTheme.colorScheme.surfaceContainerLow
                }
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(LedgerlySpacing.minTouchTarget)
                        .clip(CircleShape)
                        .background(iconButtonBg)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = LedgerlyTheme.colorScheme.onSurface
                    )
                }

                val isEditingReview = (uiState as? AddTransactionUiState.Content)?.isEditingReviewItem == true
                Text(
                    text = if (isEditingReview) "Edit transaction" else "Add transaction",
                    style = LedgerlyTheme.typography.titleLarge,
                    color = LedgerlyTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        bottomBar = {
            if (uiState is AddTransactionUiState.Content) {
                Surface(
                    color = LedgerlyTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        HorizontalDivider(
                            color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                        Button(
                            onClick = onSave,
                            enabled = !uiState.isSaving,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LedgerlyTheme.colorScheme.primary,
                                contentColor = LedgerlyTheme.colorScheme.onPrimary,
                                disabledContainerColor = LedgerlyTheme.colorScheme.surfaceContainerHighest,
                                disabledContentColor = LedgerlyTheme.colorScheme.outline
                            ),
                            contentPadding = PaddingValues(
                                horizontal = LedgerlySpacing.gutterLg,
                                vertical = LedgerlySpacing.gutterSm
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(LedgerlySpacing.pageMargin)
                                .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                                .testTag("save_transaction_button")
                        ) {
                            Text(
                                text = when {
                                    uiState.isSaving -> "Saving..."
                                    uiState.isEditingReviewItem -> "Save & approve"
                                    else -> "Save"
                                },
                                style = LedgerlyTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when (uiState) {
            AddTransactionUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
                }
            }

            is AddTransactionUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Could not load form",
                        description = uiState.message
                    )
                }
            }

            is AddTransactionUiState.Content -> {
                val isDark = isSystemInDarkTheme()
                val cardColor = if (isDark) {
                    LedgerlyTheme.colorScheme.surfaceContainer
                } else {
                    LedgerlyTheme.colorScheme.surfaceContainerLowest
                }
                val interactiveSurfaceColor = if (isDark) {
                    LedgerlyTheme.colorScheme.surfaceContainerHigh
                } else {
                    LedgerlyTheme.colorScheme.surfaceContainerLow
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = LedgerlySpacing.pageMargin)
                        .padding(bottom = LedgerlySpacing.gutterLg),
                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                ) {
                    // 1. Expense / Income segmented toggle
                    TransactionTypeToggle(
                        isExpense = uiState.isExpense,
                        containerColor = interactiveSurfaceColor,
                        onToggle = onToggleType
                    )

                    // 2. Big amount input card with ₹ prefix
                    AmountInputCard(
                        amountInput = uiState.amountInput,
                        isExpense = uiState.isExpense,
                        amountError = uiState.amountError,
                        cardColor = cardColor,
                        onAmountChanged = onAmountChanged
                    )

                    // 3. Merchant input
                    Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
                        Text(
                            text = "Merchant",
                            style = LedgerlyTheme.typography.labelLarge,
                            color = LedgerlyTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = uiState.merchantInput,
                            onValueChange = onMerchantChanged,
                            placeholder = {
                                Text(
                                    text = if (uiState.isExpense) "e.g. Swiggy, Uber" else "e.g. Acme Corp, Ananya",
                                    style = LedgerlyTheme.typography.bodyMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.ShoppingCart,
                                    contentDescription = null,
                                    tint = LedgerlyTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            singleLine = true,
                            shape = LedgerlyTheme.shapes.medium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LedgerlyTheme.colorScheme.primary,
                                unfocusedBorderColor = LedgerlyTheme.colorScheme.outlineVariant,
                                focusedContainerColor = cardColor,
                                unfocusedContainerColor = cardColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("merchant_input")
                        )
                    }

                    // 4. Category chip grid (4 columns)
                    Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)) {
                        Text(
                            text = "Category",
                            style = LedgerlyTheme.typography.labelLarge,
                            color = LedgerlyTheme.colorScheme.onSurface
                        )
                        if (uiState.categories.isEmpty()) {
                            Text(
                                text = "No categories available",
                                style = LedgerlyTheme.typography.bodyMedium,
                                color = LedgerlyTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            CategoryChipGrid(
                                categories = uiState.categories,
                                selectedCategoryId = uiState.selectedCategoryId,
                                unselectedContainerColor = interactiveSurfaceColor,
                                onCategorySelected = onCategorySelected
                            )
                        }
                    }

                    // 5. Date & time picker + Payment app dropdown
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                        ) {
                            Text(
                                text = "Date & time",
                                style = LedgerlyTheme.typography.labelLarge,
                                color = LedgerlyTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = LedgerlyTheme.shapes.medium,
                                color = cardColor,
                                border = BorderStroke(
                                    1.dp,
                                    LedgerlyTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                                    .clip(LedgerlyTheme.shapes.medium)
                                    .clickable { showDatePicker = true }
                                    .testTag("date_time_picker_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = LedgerlySpacing.gutterMd,
                                        vertical = 12.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DateRange,
                                        contentDescription = null,
                                        tint = LedgerlyTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = formatDateTimeShort(uiState.timestampMillis),
                                        style = LedgerlyTheme.typography.bodyMedium,
                                        color = LedgerlyTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                        ) {
                            Text(
                                text = "Payment app",
                                style = LedgerlyTheme.typography.labelLarge,
                                color = LedgerlyTheme.colorScheme.onSurface
                            )
                            PaymentAppDropdown(
                                selectedApp = uiState.paymentApp,
                                apps = AddTransactionUiState.DEFAULT_PAYMENT_APPS,
                                containerColor = cardColor,
                                onAppSelected = onPaymentAppSelected
                            )
                        }
                    }

                    // 6. Note
                    Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
                        Text(
                            text = "Note",
                            style = LedgerlyTheme.typography.labelLarge,
                            color = LedgerlyTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = uiState.noteInput,
                            onValueChange = onNoteChanged,
                            placeholder = {
                                Text(
                                    text = "Add a note (optional)",
                                    style = LedgerlyTheme.typography.bodyMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = LedgerlyTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            maxLines = 3,
                            shape = LedgerlyTheme.shapes.medium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LedgerlyTheme.colorScheme.primary,
                                unfocusedBorderColor = LedgerlyTheme.colorScheme.outlineVariant,
                                focusedContainerColor = cardColor,
                                unfocusedContainerColor = cardColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("note_input")
                        )
                    }

                    uiState.saveError?.let { error ->
                        Surface(
                            color = LedgerlyTheme.colorScheme.errorContainer,
                            shape = LedgerlyTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = error,
                                style = LedgerlyTheme.typography.bodyMedium,
                                color = LedgerlyTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(LedgerlySpacing.gutterMd)
                            )
                        }
                    }
                }

                if (showDatePicker) {
                    val datePickerState = rememberDatePickerState(
                        initialSelectedDateMillis = uiState.timestampMillis
                    )
                    DatePickerDialog(
                        onDismissRequest = { showDatePicker = false },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    pendingDateMillis = datePickerState.selectedDateMillis
                                        ?: uiState.timestampMillis
                                    showDatePicker = false
                                    showTimePicker = true
                                }
                            ) {
                                Text("Next")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDatePicker = false }) {
                                Text("Cancel")
                            }
                        }
                    ) {
                        DatePicker(state = datePickerState)
                    }
                }

                if (showTimePicker) {
                    val calendar = remember(uiState.timestampMillis) {
                        Calendar.getInstance().apply { timeInMillis = uiState.timestampMillis }
                    }
                    val timePickerState = rememberTimePickerState(
                        initialHour = calendar.get(Calendar.HOUR_OF_DAY),
                        initialMinute = calendar.get(Calendar.MINUTE),
                        is24Hour = false
                    )
                    AlertDialog(
                        onDismissRequest = { showTimePicker = false },
                        title = {
                            Text(
                                text = "Select time",
                                style = LedgerlyTheme.typography.titleMedium
                            )
                        },
                        text = {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                TimePicker(state = timePickerState)
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    val baseMillis = pendingDateMillis ?: uiState.timestampMillis
                                    val merged = mergeDateAndTime(
                                        dateMillis = baseMillis,
                                        hourOfDay = timePickerState.hour,
                                        minute = timePickerState.minute
                                    )
                                    onDateTimeSelected(merged)
                                    showTimePicker = false
                                }
                            ) {
                                Text("OK")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showTimePicker = false }) {
                                Text("Cancel")
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionTypeToggle(
    isExpense: Boolean,
    containerColor: Color,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LedgerlyTheme.shapes.large)
            .background(containerColor)
            .padding(LedgerlySpacing.gutterXs),
        horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
    ) {
        val expenseBg = if (isExpense) LedgerlyTheme.colorScheme.errorContainer else Color.Transparent
        val expenseFg = if (isExpense) {
            LedgerlyTheme.colorScheme.onErrorContainer
        } else {
            LedgerlyTheme.colorScheme.onSurfaceVariant
        }

        val incomeBg = if (!isExpense) LedgerlyTheme.colors.creditContainer else Color.Transparent
        val incomeFg = if (!isExpense) {
            LedgerlyTheme.colors.onCreditContainer
        } else {
            LedgerlyTheme.colorScheme.onSurfaceVariant
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(expenseBg)
                .clickable { onToggle(true) }
                .testTag("toggle_expense"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowUp,
                contentDescription = null,
                tint = expenseFg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(LedgerlySpacing.gutterXs))
            Text(
                text = "Expense",
                style = LedgerlyTheme.typography.labelLarge,
                color = expenseFg
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(incomeBg)
                .clickable { onToggle(false) }
                .testTag("toggle_income"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = incomeFg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(LedgerlySpacing.gutterXs))
            Text(
                text = "Income",
                style = LedgerlyTheme.typography.labelLarge,
                color = incomeFg
            )
        }
    }
}

@Composable
private fun AmountInputCard(
    amountInput: String,
    isExpense: Boolean,
    amountError: String?,
    cardColor: Color,
    onAmountChanged: (String) -> Unit
) {
    val prefixColor = if (isExpense) {
        LedgerlyTheme.colorScheme.error
    } else {
        LedgerlyTheme.colors.credit
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LedgerlyTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LedgerlySpacing.cardPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
        ) {
            Text(
                text = "Amount",
                style = LedgerlyTheme.typography.labelMedium,
                color = LedgerlyTheme.colorScheme.onSurfaceVariant
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "₹",
                    style = LedgerlyTheme.typography.displayMedium,
                    color = prefixColor
                )
                Spacer(modifier = Modifier.size(LedgerlySpacing.gutterXs))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.widthIn(min = 64.dp, max = 200.dp)
                ) {
                    if (amountInput.isEmpty()) {
                        Text(
                            text = "0",
                            style = LedgerlyTheme.typography.displayMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = LedgerlyTheme.colorScheme.outline,
                            textAlign = TextAlign.Center
                        )
                    }
                    BasicTextField(
                        value = amountInput,
                        onValueChange = onAmountChanged,
                        singleLine = true,
                        textStyle = LedgerlyTheme.typography.displayMedium.copy(
                            color = LedgerlyTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            fontFeatureSettings = "tnum"
                        ),
                        cursorBrush = SolidColor(LedgerlyTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.testTag("amount_input")
                    )
                }
            }

            if (amountError != null) {
                Text(
                    text = amountError,
                    style = LedgerlyTheme.typography.labelMedium,
                    color = LedgerlyTheme.colorScheme.error
                )
            } else {
                Text(
                    text = "Tap to enter with numeric keypad",
                    style = LedgerlyTheme.typography.labelMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CategoryChipGrid(
    categories: List<Category>,
    selectedCategoryId: Long?,
    unselectedContainerColor: Color,
    onCategorySelected: (Long) -> Unit
) {
    val rows = categories.chunked(4)
    Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)) {
        rows.forEach { rowCategories ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                rowCategories.forEach { category ->
                    val selected = category.id == selectedCategoryId
                    val bgColor = if (selected) {
                        LedgerlyTheme.colorScheme.secondaryContainer
                    } else {
                        unselectedContainerColor
                    }
                    val contentColor = if (selected) {
                        LedgerlyTheme.colorScheme.onSecondaryContainer
                    } else {
                        LedgerlyTheme.colorScheme.onSurfaceVariant
                    }
                    val border = if (selected) {
                        null
                    } else {
                        BorderStroke(1.dp, LedgerlyTheme.colorScheme.outlineVariant)
                    }

                    Surface(
                        shape = LedgerlyTheme.shapes.small,
                        color = bgColor,
                        border = border,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 64.dp)
                            .clip(LedgerlyTheme.shapes.small)
                            .clickable { onCategorySelected(category.id) }
                            .testTag("category_chip_${category.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = LedgerlySpacing.gutterXs,
                                    vertical = LedgerlySpacing.gutterSm
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                        ) {
                            CategoryIcon(
                                iconName = category.icon,
                                categoryColor = if (selected) Color(category.color) else null,
                                size = 28.dp
                            )
                            Text(
                                text = category.name.substringBefore(" &"),
                                style = LedgerlyTheme.typography.labelMedium,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(4 - rowCategories.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PaymentAppDropdown(
    selectedApp: String,
    apps: List<String>,
    containerColor: Color,
    onAppSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = LedgerlyTheme.shapes.medium,
            color = containerColor,
            border = BorderStroke(1.dp, LedgerlyTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                .clip(LedgerlyTheme.shapes.medium)
                .clickable { expanded = true }
                .testTag("payment_app_dropdown")
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = LedgerlySpacing.gutterMd,
                    vertical = 12.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedApp,
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Select payment app",
                    tint = LedgerlyTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            apps.forEach { app ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = app,
                            style = LedgerlyTheme.typography.bodyMedium
                        )
                    },
                    onClick = {
                        onAppSelected(app)
                        expanded = false
                    }
                )
            }
        }
    }
}

private fun formatDateTimeShort(timestampMillis: Long): String {
    val formatter = SimpleDateFormat("d MMM, h:mm a", Locale.getDefault())
    return formatter.format(Date(timestampMillis))
}

private fun mergeDateAndTime(dateMillis: Long, hourOfDay: Int, minute: Int): Long {
    val dateCal = Calendar.getInstance().apply { timeInMillis = dateMillis }
    return Calendar.getInstance().apply {
        set(Calendar.YEAR, dateCal.get(Calendar.YEAR))
        set(Calendar.MONTH, dateCal.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, dateCal.get(Calendar.DAY_OF_MONTH))
        set(Calendar.HOUR_OF_DAY, hourOfDay)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private val previewAddTransactionState = AddTransactionUiState.Content(
    isExpense = true,
    amountInput = "450",
    merchantInput = "Swiggy",
    categories = listOf(
        Category(id = 1, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63.toInt()),
        Category(id = 2, name = "Transport", icon = "directions_car", color = 0xFF2196F3.toInt()),
        Category(id = 3, name = "Shopping", icon = "shopping_bag", color = 0xFF9C27B0.toInt()),
        Category(id = 4, name = "Bills & Utilities", icon = "receipt", color = 0xFFFF9800.toInt()),
        Category(id = 5, name = "Groceries", icon = "shopping_bag", color = 0xFF4CAF50.toInt()),
        Category(id = 6, name = "Health & Fitness", icon = "health", color = 0xFFF44336.toInt()),
        Category(id = 7, name = "Education", icon = "education", color = 0xFF3F51B5.toInt()),
        Category(id = 8, name = "Other", icon = "info", color = 0xFF9E9E9E.toInt())
    ),
    selectedCategoryId = 1L,
    paymentApp = "GPay",
    noteInput = "Lunch order"
)

@Preview(name = "AddTransactionScreen Light", showBackground = true)
@Composable
private fun AddTransactionScreenLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        AddTransactionScreen(uiState = previewAddTransactionState)
    }
}

@Preview(name = "AddTransactionScreen Dark", showBackground = true)
@Composable
private fun AddTransactionScreenDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        AddTransactionScreen(uiState = previewAddTransactionState)
    }
}
