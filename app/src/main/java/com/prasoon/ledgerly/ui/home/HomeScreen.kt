package com.prasoon.ledgerly.ui.home

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prasoon.ledgerly.domain.model.Budget
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.MonthSummary
import com.prasoon.ledgerly.domain.model.Transaction
import com.prasoon.ledgerly.ui.components.BudgetProgressBar
import com.prasoon.ledgerly.ui.components.EmptyState
import com.prasoon.ledgerly.ui.components.SummaryCard
import com.prasoon.ledgerly.ui.components.TransactionRow
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme

@Composable
fun HomeRoute(
    onNavigateToTransactions: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        uiState = uiState,
        onNavigateToTransactions = onNavigateToTransactions,
        modifier = modifier
    )
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onNavigateToTransactions: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    when (uiState) {
        HomeUiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
            }
        }

        HomeUiState.Empty -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    title = "No activity yet",
                    description = "Your monthly UPI summary and recent expenses will appear here."
                )
            }
        }

        is HomeUiState.Error -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    title = "Could not load summary",
                    description = uiState.message
                )
            }
        }

        is HomeUiState.Content -> {
            val cardContainerColor = if (isSystemInDarkTheme()) {
                LedgerlyTheme.colorScheme.surfaceContainer
            } else {
                LedgerlyTheme.colorScheme.surfaceContainerLowest
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(LedgerlySpacing.pageMargin),
                verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.section)
            ) {
                item {
                    Text(
                        text = "Ledgerly",
                        style = LedgerlyTheme.typography.headlineMedium,
                        color = LedgerlyTheme.colorScheme.onSurface
                    )
                }

                item {
                    SummaryCard(
                        title = "Monthly spend",
                        periodLabel = uiState.monthLabel,
                        amountPaise = uiState.summary?.totalExpensePaise ?: 0L,
                        subtitle = "${uiState.summary?.transactionCount ?: 0} transactions this month"
                    )
                }

                uiState.primaryBudget?.let { budget ->
                    item {
                        val categoryName = uiState.categoriesById[budget.categoryId]?.name ?: "Monthly budget"
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = LedgerlyTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            BudgetProgressBar(
                                label = categoryName,
                                spentPaise = budget.spentPaise,
                                limitPaise = budget.limitPaise,
                                modifier = Modifier.padding(LedgerlySpacing.cardPadding)
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)) {
                        Text(
                            text = "Recent transactions",
                            style = LedgerlyTheme.typography.titleLarge,
                            color = LedgerlyTheme.colorScheme.onSurface
                        )

                        if (uiState.recentTransactions.isEmpty()) {
                            EmptyState(
                                title = "No recent transactions",
                                description = "Add an expense or enable SMS auto-detection.",
                                actionLabel = "View transactions",
                                onActionClick = onNavigateToTransactions
                            )
                        } else {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = LedgerlyTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Column {
                                    uiState.recentTransactions.forEachIndexed { index, tx ->
                                        val category = tx.categoryId?.let { uiState.categoriesById[it] }
                                        TransactionRow(
                                            transaction = tx,
                                            categoryName = category?.name,
                                            categoryIcon = category?.icon,
                                            categoryColor = category?.color?.let { Color(it) },
                                            onClick = onNavigateToTransactions
                                        )
                                        if (index < uiState.recentTransactions.lastIndex) {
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
}

private val previewHomeState = HomeUiState.Content(
    monthLabel = "December",
    summary = MonthSummary(
        month = "2026-12",
        totalIncomePaise = 8500000L,
        totalExpensePaise = 2485000L,
        netPaise = 6015000L,
        transactionCount = 18
    ),
    primaryBudget = Budget(
        id = 1,
        categoryId = 1,
        month = "2026-12",
        limitPaise = 1500000L,
        spentPaise = 1140000L
    ),
    recentTransactions = listOf(
        Transaction(
            id = 1,
            upiRef = "UPI1",
            amountPaise = 124000L,
            receiverName = "BigBasket",
            bankName = "GPay",
            categoryId = 1,
            isExpense = true
        ),
        Transaction(
            id = 2,
            upiRef = "UPI2",
            amountPaise = 38500L,
            receiverName = "Swiggy",
            bankName = "HDFC",
            categoryId = 1,
            isExpense = true
        )
    ),
    categoriesById = mapOf(
        1L to Category(id = 1, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63.toInt())
    )
)

@Preview(name = "HomeScreen Light", showBackground = true)
@Composable
private fun HomeScreenLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            HomeScreen(uiState = previewHomeState)
        }
    }
}

@Preview(name = "HomeScreen Dark", showBackground = true)
@Composable
private fun HomeScreenDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            HomeScreen(uiState = previewHomeState)
        }
    }
}
