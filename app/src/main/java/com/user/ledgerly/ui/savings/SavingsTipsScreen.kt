package com.user.ledgerly.ui.savings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.user.ledgerly.domain.model.SavingTip
import com.user.ledgerly.domain.model.SavingTipSeverity
import com.user.ledgerly.domain.model.SavingTipType
import com.user.ledgerly.domain.model.SpendLimit
import com.user.ledgerly.ui.components.EmptyState
import com.user.ledgerly.ui.components.SavingTipCard
import com.user.ledgerly.ui.components.SpendLimitCard
import com.user.ledgerly.ui.theme.LedgerlySpacing
import com.user.ledgerly.ui.theme.LedgerlyTheme

private val CUT_OPTIONS = listOf(0, 5, 10, 15)

@Composable
fun SavingsTipsRoute(
    onNavigateBack: () -> Unit,
    onOpenTransactions: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SavingsTipsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SavingsTipsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onCutSelected = viewModel::onCutSelected,
        onOpenTransactions = onOpenTransactions,
        modifier = modifier
    )
}

@Composable
fun SavingsTipsScreen(
    uiState: SavingsTipsUiState,
    onNavigateBack: () -> Unit = {},
    onCutSelected: (Int) -> Unit = {},
    onOpenTransactions: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val containerColor = if (isDark) {
        LedgerlyTheme.colorScheme.surfaceContainer
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLowest
    }
    val iconButtonBg = if (isDark) {
        LedgerlyTheme.colorScheme.surfaceContainerHigh
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLow
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LedgerlyTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = LedgerlySpacing.pageMargin,
                        vertical = LedgerlySpacing.gutterMd
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(iconButtonBg)
                        .clickable(onClick = onNavigateBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = LedgerlyTheme.colorScheme.onSurface
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Saving tips",
                        style = LedgerlyTheme.typography.titleLarge,
                        color = LedgerlyTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Built from your own spending",
                        style = LedgerlyTheme.typography.labelMedium,
                        color = LedgerlyTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    ) { innerPadding ->
        when (uiState) {
            SavingsTipsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
                }
            }

            SavingsTipsUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Could not load tips",
                        description = "Ledgerly could not read your spending. Try again in a moment."
                    )
                }
            }

            is SavingsTipsUiState.Content -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = LedgerlySpacing.pageMargin,
                        end = LedgerlySpacing.pageMargin,
                        top = LedgerlySpacing.gutterXs,
                        bottom = LedgerlySpacing.gutterXl
                    ),
                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                ) {
                    item {
                        SpendLimitCard(
                            limit = uiState.limit,
                            onSeeTips = {}
                        )
                    }

                    item {
                        CutSelector(
                            cutPercent = uiState.cutPercent,
                            containerColor = containerColor,
                            onCutSelected = onCutSelected
                        )
                    }

                    item {
                        Text(
                            text = "Tips for this month",
                            style = LedgerlyTheme.typography.titleLarge,
                            color = LedgerlyTheme.colorScheme.onSurface
                        )
                    }

                    if (uiState.tips.isEmpty()) {
                        item {
                            EmptyState(
                                title = "No tips yet",
                                description = if (uiState.limit.isReady) {
                                    "Your spending looks close to your normal month. Add more transactions and check again."
                                } else {
                                    "Keep tracking for about 30 days. Ledgerly will then compare this month with your normal month."
                                }
                            )
                        }
                    } else {
                        items(uiState.tips, key = { it.id }) { tip ->
                            SavingTipCard(tip = tip, onClick = onOpenTransactions)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CutSelector(
    cutPercent: Int,
    containerColor: androidx.compose.ui.graphics.Color,
    onCutSelected: (Int) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LedgerlyTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LedgerlySpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
        ) {
            Text(
                text = "Target cut",
                style = LedgerlyTheme.typography.titleMedium,
                color = LedgerlyTheme.colorScheme.onSurface
            )
            Text(
                text = "Your limit is your normal month minus this cut.",
                style = LedgerlyTheme.typography.bodyMedium,
                color = LedgerlyTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                CUT_OPTIONS.forEach { option ->
                    val selected = option == cutPercent
                    FilterChip(
                        selected = selected,
                        onClick = { onCutSelected(option) },
                        label = {
                            Text(
                                text = if (option == 0) "Match" else "$option%",
                                style = LedgerlyTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LedgerlyTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = LedgerlyTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier.testTag("savings_cut_$option")
                    )
                }
            }
        }
    }
}

private val previewLimit = SpendLimit(
    baselineMonthlyPaise = 1_500_000L,
    baselineDailyPaise = 48_387L,
    limitPaise = 1_350_000L,
    spentPaise = 620_000L,
    todaySpentPaise = 42_000L,
    dailyAllowancePaise = 43_548L,
    currentDailyAveragePaise = 41_333L,
    projectedMonthSpendPaise = 1_281_323L,
    daysInMonth = 31,
    daysRemaining = 16,
    cutPercent = 10,
    baselineMonthsUsed = 3,
    transactionCount = 64,
    isReady = true
)

private val previewState = SavingsTipsUiState.Content(
    limit = previewLimit,
    cutPercent = 10,
    tips = listOf(
        SavingTip(
            id = "pace",
            type = SavingTipType.PACE,
            severity = SavingTipSeverity.WARNING,
            title = "You are on pace to cross your limit",
            description = "At ₹413 a day you will spend ₹12,813 by month end. That is ₹1,813 over your ₹11,000 limit.",
            actionLabel = "View spending",
            potentialSavingPaise = 181_300L
        ),
        SavingTip(
            id = "category_1",
            type = SavingTipType.CATEGORY_JUMP,
            severity = SavingTipSeverity.WARNING,
            title = "Food & Dining is up 42%",
            description = "You spent ₹4,200 on Food & Dining this month. A normal month is ₹2,950.",
            actionLabel = "View Food & Dining",
            potentialSavingPaise = 125_000L
        ),
        SavingTip(
            id = "small_spends",
            type = SavingTipType.SMALL_SPENDS,
            title = "Small payments add up",
            description = "14 payments under ₹100 made ₹960 this month.",
            actionLabel = "Review small spends",
            potentialSavingPaise = 24_000L
        )
    )
)

@Preview(name = "SavingsTipsScreen Light", showBackground = true)
@Composable
private fun SavingsTipsScreenLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            SavingsTipsScreen(uiState = previewState)
        }
    }
}

@Preview(name = "SavingsTipsScreen Dark", showBackground = true)
@Composable
private fun SavingsTipsScreenDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            SavingsTipsScreen(uiState = previewState)
        }
    }
}

@Preview(name = "SavingsTipsScreen Empty", showBackground = true)
@Composable
private fun SavingsTipsScreenEmptyPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            SavingsTipsScreen(
                uiState = SavingsTipsUiState.Content(
                    limit = SpendLimit.NotReady,
                    tips = emptyList(),
                    cutPercent = 10
                )
            )
        }
    }
}
