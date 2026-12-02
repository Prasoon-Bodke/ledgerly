package com.prasoon.ledgerly.ui.analytics

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prasoon.ledgerly.domain.model.Budget
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.Insight
import com.prasoon.ledgerly.domain.model.InsightSeverity
import com.prasoon.ledgerly.domain.model.InsightType
import com.prasoon.ledgerly.domain.model.MonthSummary
import com.prasoon.ledgerly.ui.components.BudgetProgressBar
import com.prasoon.ledgerly.ui.components.EmptyState
import com.prasoon.ledgerly.ui.components.SummaryCard
import com.prasoon.ledgerly.ui.components.formatIndianRupees
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme

@Composable
fun AnalyticsRoute(
    modifier: Modifier = Modifier,
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AnalyticsScreen(uiState = uiState, modifier = modifier)
}

@Composable
fun AnalyticsScreen(
    uiState: AnalyticsUiState,
    modifier: Modifier = Modifier
) {
    when (uiState) {
        AnalyticsUiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
            }
        }

        AnalyticsUiState.Empty -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    title = "No analytics yet",
                    description = "Spending trends, budgets, and insights will appear once you have transactions."
                )
            }
        }

        is AnalyticsUiState.Error -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    title = "Could not load analytics",
                    description = uiState.message
                )
            }
        }

        is AnalyticsUiState.Content -> {
            val containerColor = if (isSystemInDarkTheme()) {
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
                        text = "Analytics",
                        style = LedgerlyTheme.typography.headlineMedium,
                        color = LedgerlyTheme.colorScheme.onSurface
                    )
                }

                uiState.latestSummary?.let { summary ->
                    item {
                        SummaryCard(
                            title = "Net balance",
                            periodLabel = summary.month,
                            amountPaise = summary.netPaise,
                            subtitle = "Income ${formatIndianRupees(summary.totalIncomePaise)} • Spend ${formatIndianRupees(summary.totalExpensePaise)}"
                        )
                    }
                }

                if (uiState.budgets.isNotEmpty()) {
                    item {
                        Text(
                            text = "Budgets",
                            style = LedgerlyTheme.typography.titleLarge,
                            color = LedgerlyTheme.colorScheme.onSurface
                        )
                    }
                    items(uiState.budgets) { budget ->
                        val categoryName = uiState.categoriesById[budget.categoryId]?.name ?: "Category"
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = LedgerlyTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = containerColor),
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

                if (uiState.insights.isNotEmpty()) {
                    item {
                        Text(
                            text = "Insights",
                            style = LedgerlyTheme.typography.titleLarge,
                            color = LedgerlyTheme.colorScheme.onSurface
                        )
                    }
                    items(uiState.insights) { insight ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = LedgerlyTheme.shapes.medium,
                            colors = CardDefaults.cardColors(
                                containerColor = LedgerlyTheme.colors.warningContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(LedgerlySpacing.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                            ) {
                                Text(
                                    text = insight.title,
                                    style = LedgerlyTheme.typography.titleMedium,
                                    color = LedgerlyTheme.colors.onWarningContainer
                                )
                                Text(
                                    text = insight.description,
                                    style = LedgerlyTheme.typography.bodyMedium,
                                    color = LedgerlyTheme.colors.onWarningContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val previewAnalyticsState = AnalyticsUiState.Content(
    latestSummary = MonthSummary(
        month = "2026-12",
        totalIncomePaise = 8500000L,
        totalExpensePaise = 2485000L,
        netPaise = 6015000L,
        transactionCount = 18
    ),
    budgets = listOf(
        Budget(id = 1, categoryId = 1, month = "2026-12", limitPaise = 1500000L, spentPaise = 1230000L),
        Budget(id = 2, categoryId = 2, month = "2026-12", limitPaise = 800000L, spentPaise = 420000L)
    ),
    insights = listOf(
        Insight(
            id = "ins-1",
            type = InsightType.BUDGET_WARNING,
            severity = InsightSeverity.WARNING,
            title = "82% of Food & dining limit reached",
            description = "₹2,700 remaining for the rest of the month."
        )
    ),
    categoriesById = mapOf(
        1L to Category(id = 1, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63.toInt()),
        2L to Category(id = 2, name = "Groceries", icon = "shopping_bag", color = 0xFF4CAF50.toInt())
    )
)

@Preview(name = "AnalyticsScreen Light", showBackground = true)
@Composable
private fun AnalyticsScreenLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            AnalyticsScreen(uiState = previewAnalyticsState)
        }
    }
}

@Preview(name = "AnalyticsScreen Dark", showBackground = true)
@Composable
private fun AnalyticsScreenDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            AnalyticsScreen(uiState = previewAnalyticsState)
        }
    }
}
