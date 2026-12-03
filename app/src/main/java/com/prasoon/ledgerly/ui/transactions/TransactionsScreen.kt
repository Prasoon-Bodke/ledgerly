package com.prasoon.ledgerly.ui.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.Transaction
import com.prasoon.ledgerly.ui.components.CategoryPickerBottomSheet
import com.prasoon.ledgerly.ui.components.EmptyState
import com.prasoon.ledgerly.ui.components.TransactionRow
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme

@Composable
fun TransactionsRoute(
    onNavigateToAddTransaction: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    TransactionsScreen(
        uiState = uiState,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onQuickFilterSelected = viewModel::onQuickFilterSelected,
        onCategoryFilterSelected = viewModel::onCategoryFilterSelected,
        onAppFilterSelected = viewModel::onAppFilterSelected,
        onClearFilters = viewModel::onClearFilters,
        onDeleteTransaction = viewModel::onDeleteTransaction,
        onUndoDelete = viewModel::onUndoDelete,
        onDismissUndo = viewModel::onDismissUndo,
        onChangeTransactionCategory = viewModel::onChangeTransactionCategory,
        onRuleSavedMessageShown = viewModel::onRuleSavedMessageShown,
        onNavigateToAddTransaction = onNavigateToAddTransaction,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    uiState: TransactionsUiState,
    onSearchQueryChanged: (String) -> Unit = {},
    onQuickFilterSelected: (TransactionQuickFilter) -> Unit = {},
    onCategoryFilterSelected: (Long?) -> Unit = {},
    onAppFilterSelected: (String?) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onDeleteTransaction: (Transaction) -> Unit = {},
    onUndoDelete: () -> Unit = {},
    onDismissUndo: () -> Unit = {},
    onChangeTransactionCategory: (Transaction, Category) -> Unit = { _, _ -> },
    onRuleSavedMessageShown: () -> Unit = {},
    onNavigateToAddTransaction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val pendingUndo = (uiState as? TransactionsUiState.Content)?.pendingUndoTransaction
    val ruleSavedMessage = (uiState as? TransactionsUiState.Content)?.ruleSavedMessage
    var categoryPickerTransaction by remember { mutableStateOf<Transaction?>(null) }

    LaunchedEffect(pendingUndo?.id) {
        if (pendingUndo != null) {
            val merchant = pendingUndo.displayName
            val result = snackbarHostState.showSnackbar(
                message = "Deleted $merchant",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            when (result) {
                SnackbarResult.ActionPerformed -> onUndoDelete()
                SnackbarResult.Dismissed -> onDismissUndo()
            }
        }
    }

    LaunchedEffect(ruleSavedMessage) {
        if (!ruleSavedMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(
                message = ruleSavedMessage,
                duration = SnackbarDuration.Short
            )
            onRuleSavedMessageShown()
        }
    }

    Scaffold(
        modifier = modifier,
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
        }
    ) { innerPadding ->
        when (uiState) {
            TransactionsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
                }
            }

            TransactionsUiState.Empty -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "No transactions yet",
                        description = "UPI payments detected from SMS or added manually will appear here.",
                        actionLabel = "Add expense",
                        onActionClick = onNavigateToAddTransaction
                    )
                }
            }

            is TransactionsUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Could not load transactions",
                        description = uiState.message
                    )
                }
            }

            is TransactionsUiState.Content -> {
                val isDark = isSystemInDarkTheme()
                val cardColor = if (isDark) {
                    LedgerlyTheme.colorScheme.surfaceContainer
                } else {
                    LedgerlyTheme.colorScheme.surfaceContainerLowest
                }
                val chipUnselectedColor = if (isDark) {
                    LedgerlyTheme.colorScheme.surfaceContainerHigh
                } else {
                    LedgerlyTheme.colorScheme.surfaceContainerLow
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    // Sticky-like header: Title, Search bar, Filter chips
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = LedgerlySpacing.pageMargin,
                                end = LedgerlySpacing.pageMargin,
                                top = LedgerlySpacing.gutterMd,
                                bottom = LedgerlySpacing.gutterSm
                            ),
                        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                    ) {
                        Column {
                            Text(
                                text = "Transactions",
                                style = LedgerlyTheme.typography.headlineMedium,
                                color = LedgerlyTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${uiState.monthLabel} • ${uiState.totalCount} ${if (uiState.totalCount == 1) "entry" else "entries"}",
                                style = LedgerlyTheme.typography.labelMedium,
                                color = LedgerlyTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChanged,
                            placeholder = {
                                Text(
                                    text = "Search merchant, app, category...",
                                    style = LedgerlyTheme.typography.bodyMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Search",
                                    tint = LedgerlyTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChanged("") }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Clear search",
                                            tint = LedgerlyTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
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
                                .testTag("transactions_search_bar")
                        )

                        FilterChipsRow(
                            selectedQuickFilter = uiState.selectedQuickFilter,
                            categories = uiState.categories,
                            selectedCategoryId = uiState.selectedCategoryId,
                            availableApps = uiState.availableApps,
                            selectedApp = uiState.selectedApp,
                            unselectedColor = chipUnselectedColor,
                            onQuickFilterSelected = onQuickFilterSelected,
                            onCategoryFilterSelected = onCategoryFilterSelected,
                            onAppFilterSelected = onAppFilterSelected
                        )
                    }

                    if (uiState.groups.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyState(
                                title = "No matching transactions",
                                description = "Try adjusting your search or clearing active filters.",
                                actionLabel = if (uiState.hasActiveFilters) "Clear filters" else null,
                                onActionClick = if (uiState.hasActiveFilters) onClearFilters else null
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = LedgerlySpacing.pageMargin,
                                end = LedgerlySpacing.pageMargin,
                                top = LedgerlySpacing.gutterXs,
                                bottom = 88.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                        ) {
                            uiState.groups.forEach { group ->
                                item(key = "header_${group.dateLabel}") {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                                    ) {
                                        Text(
                                            text = group.dateLabel,
                                            style = LedgerlyTheme.typography.labelLarge,
                                            color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = LedgerlySpacing.gutterXs)
                                        )

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = LedgerlyTheme.shapes.large,
                                            colors = CardDefaults.cardColors(containerColor = cardColor),
                                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                                        ) {
                                            Column {
                                                group.transactions.forEachIndexed { index, tx ->
                                                    val category = tx.categoryId?.let { uiState.categoriesById[it] }
                                                    SwipeToDeleteTransactionRow(
                                                        transaction = tx,
                                                        category = category,
                                                        onClick = { categoryPickerTransaction = tx },
                                                        onDelete = { onDeleteTransaction(tx) }
                                                    )
                                                    if (index < group.transactions.lastIndex) {
                                                        HorizontalDivider(
                                                            color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                categoryPickerTransaction?.let { selectedTx ->
                    CategoryPickerBottomSheet(
                        categories = uiState.categories,
                        selectedCategoryId = selectedTx.categoryId,
                        title = "Choose category",
                        subtitle = selectedTx.displayName,
                        onCategorySelected = { category ->
                            onChangeTransactionCategory(selectedTx, category)
                            categoryPickerTransaction = null
                        },
                        onDismiss = { categoryPickerTransaction = null }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteTransactionRow(
    transaction: Transaction,
    category: Category?,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LedgerlyTheme.colorScheme.errorContainer)
                    .padding(horizontal = LedgerlySpacing.cardPadding),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete transaction",
                    tint = LedgerlyTheme.colorScheme.onErrorContainer
                )
            }
        }
    ) {
        val rowBg = if (isSystemInDarkTheme()) {
            LedgerlyTheme.colorScheme.surfaceContainer
        } else {
            LedgerlyTheme.colorScheme.surfaceContainerLowest
        }
        TransactionRow(
            transaction = transaction,
            categoryName = category?.name,
            categoryIcon = category?.icon,
            categoryColor = category?.color?.let { Color(it) },
            showSourceTag = true,
            onClick = onClick,
            modifier = Modifier.background(rowBg)
        )
    }
}

@Composable
private fun FilterChipsRow(
    selectedQuickFilter: TransactionQuickFilter,
    categories: List<Category>,
    selectedCategoryId: Long?,
    availableApps: List<String>,
    selectedApp: String?,
    unselectedColor: Color,
    onQuickFilterSelected: (TransactionQuickFilter) -> Unit,
    onCategoryFilterSelected: (Long?) -> Unit,
    onAppFilterSelected: (String?) -> Unit
) {
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showAppMenu by remember { mutableStateOf(false) }

    val selectedCategoryName = categories.firstOrNull { it.id == selectedCategoryId }?.name

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LedgerlyFilterChip(
            label = "All",
            selected = selectedQuickFilter == TransactionQuickFilter.ALL,
            unselectedColor = unselectedColor,
            onClick = { onQuickFilterSelected(TransactionQuickFilter.ALL) }
        )
        LedgerlyFilterChip(
            label = "Debit",
            selected = selectedQuickFilter == TransactionQuickFilter.DEBIT,
            unselectedColor = unselectedColor,
            onClick = { onQuickFilterSelected(TransactionQuickFilter.DEBIT) }
        )
        LedgerlyFilterChip(
            label = "Credit",
            selected = selectedQuickFilter == TransactionQuickFilter.CREDIT,
            unselectedColor = unselectedColor,
            onClick = { onQuickFilterSelected(TransactionQuickFilter.CREDIT) }
        )
        LedgerlyFilterChip(
            label = "This week",
            selected = selectedQuickFilter == TransactionQuickFilter.THIS_WEEK,
            unselectedColor = unselectedColor,
            onClick = { onQuickFilterSelected(TransactionQuickFilter.THIS_WEEK) }
        )

        Box {
            LedgerlyFilterChip(
                label = selectedCategoryName?.substringBefore(" &") ?: "Category",
                selected = selectedCategoryId != null,
                unselectedColor = unselectedColor,
                hasDropdown = true,
                onClick = { showCategoryMenu = true }
            )
            DropdownMenu(
                expanded = showCategoryMenu,
                onDismissRequest = { showCategoryMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text("All categories") },
                    onClick = {
                        onCategoryFilterSelected(null)
                        showCategoryMenu = false
                    }
                )
                categories.forEach { cat ->
                    DropdownMenuItem(
                        text = { Text(cat.name) },
                        onClick = {
                            onCategoryFilterSelected(cat.id)
                            showCategoryMenu = false
                        }
                    )
                }
            }
        }

        Box {
            LedgerlyFilterChip(
                label = selectedApp ?: "App",
                selected = selectedApp != null,
                unselectedColor = unselectedColor,
                hasDropdown = true,
                onClick = { showAppMenu = true }
            )
            DropdownMenu(
                expanded = showAppMenu,
                onDismissRequest = { showAppMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text("All apps") },
                    onClick = {
                        onAppFilterSelected(null)
                        showAppMenu = false
                    }
                )
                availableApps.forEach { app ->
                    DropdownMenuItem(
                        text = { Text(app) },
                        onClick = {
                            onAppFilterSelected(app)
                            showAppMenu = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerlyFilterChip(
    label: String,
    selected: Boolean,
    unselectedColor: Color,
    hasDropdown: Boolean = false,
    onClick: () -> Unit
) {
    val bgColor = if (selected) {
        LedgerlyTheme.colorScheme.secondaryContainer
    } else {
        unselectedColor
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
            .defaultMinSize(minHeight = 36.dp)
            .clip(LedgerlyTheme.shapes.small)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = LedgerlySpacing.gutterMd, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = LedgerlyTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (hasDropdown) {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private val previewTransactionsState = TransactionsUiState.Content(
    groups = listOf(
        TransactionDateGroup(
            dateLabel = "Today",
            transactions = listOf(
                Transaction(
                    id = 1,
                    upiRef = "UPI101",
                    amountPaise = 32000L,
                    receiverName = "Swiggy",
                    paymentApp = "GPay",
                    source = "SMS",
                    categoryId = 1,
                    isExpense = true
                ),
                Transaction(
                    id = 2,
                    upiRef = "UPI102",
                    amountPaise = 24500L,
                    receiverName = "Uber India",
                    paymentApp = "PhonePe",
                    source = "NOTIFICATION",
                    categoryId = 2,
                    isExpense = true
                )
            )
        ),
        TransactionDateGroup(
            dateLabel = "Yesterday",
            transactions = listOf(
                Transaction(
                    id = 3,
                    upiRef = "UPI103",
                    amountPaise = 85000L,
                    senderName = "Ananya Sharma",
                    paymentApp = "PhonePe",
                    source = "SMS",
                    categoryId = 3,
                    isExpense = false
                ),
                Transaction(
                    id = 4,
                    upiRef = "UPI104",
                    amountPaise = 124000L,
                    receiverName = "BigBasket",
                    paymentApp = "GPay",
                    source = "MANUAL",
                    categoryId = 4,
                    isExpense = true
                )
            )
        )
    ),
    categories = listOf(
        Category(id = 1, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63.toInt()),
        Category(id = 2, name = "Transport", icon = "directions_car", color = 0xFF2196F3.toInt()),
        Category(id = 3, name = "Transfers", icon = "account", color = 0xFF607D8B.toInt()),
        Category(id = 4, name = "Groceries", icon = "shopping_bag", color = 0xFF4CAF50.toInt())
    ),
    categoriesById = mapOf(
        1L to Category(id = 1, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63.toInt()),
        2L to Category(id = 2, name = "Transport", icon = "directions_car", color = 0xFF2196F3.toInt()),
        3L to Category(id = 3, name = "Transfers", icon = "account", color = 0xFF607D8B.toInt()),
        4L to Category(id = 4, name = "Groceries", icon = "shopping_bag", color = 0xFF4CAF50.toInt())
    ),
    availableApps = listOf("GPay", "PhonePe"),
    totalCount = 4,
    monthLabel = "Dec 2026",
    searchQuery = "",
    selectedQuickFilter = TransactionQuickFilter.ALL,
    selectedCategoryId = null,
    selectedApp = null,
    hasActiveFilters = false,
    pendingUndoTransaction = null
)

@Preview(name = "TransactionsScreen Light", showBackground = true)
@Composable
private fun TransactionsScreenLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            TransactionsScreen(uiState = previewTransactionsState)
        }
    }
}

@Preview(name = "TransactionsScreen Dark", showBackground = true)
@Composable
private fun TransactionsScreenDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            TransactionsScreen(uiState = previewTransactionsState)
        }
    }
}

@Preview(name = "TransactionsScreen Empty", showBackground = true)
@Composable
private fun TransactionsScreenEmptyPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            TransactionsScreen(uiState = TransactionsUiState.Empty)
        }
    }
}
