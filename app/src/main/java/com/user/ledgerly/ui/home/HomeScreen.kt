package com.user.ledgerly.ui.home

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.user.ledgerly.domain.model.Category
import com.user.ledgerly.domain.model.CategoryTotal
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.SavingTip
import com.user.ledgerly.domain.model.SpendLimit
import com.user.ledgerly.domain.model.SavingTipSeverity
import com.user.ledgerly.domain.model.SavingTipType
import com.user.ledgerly.ui.components.AmountText
import com.user.ledgerly.ui.components.CategoryIcon
import com.user.ledgerly.ui.components.EmptyState
import com.user.ledgerly.ui.components.MonthlyLimitBottomSheet
import com.user.ledgerly.ui.components.MonthlyLimitCard
import com.user.ledgerly.ui.components.NotificationExplainerDialog
import com.user.ledgerly.ui.components.NotificationsOffBanner
import com.user.ledgerly.ui.components.SavingTipCard
import com.user.ledgerly.ui.components.SpendLimitCard
import com.user.ledgerly.ui.components.TransactionRow
import com.user.ledgerly.ui.components.openAppNotificationSettings
import com.user.ledgerly.ui.theme.LedgerlySpacing
import com.user.ledgerly.ui.theme.LedgerlyTheme

@Composable
fun HomeRoute(
    onNavigateToTransactions: () -> Unit,
    onNavigateToAddTransaction: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    onNavigateToSavingsTips: () -> Unit = {},
    onNavigateToReviewQueue: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var showLimitSheet by remember { mutableStateOf(false) }
    var showNotifExplainer by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshNotificationsAllowed()
    }

    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshNotificationsAllowed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    HomeScreen(
        uiState = uiState,
        onMonthSelected = viewModel::onMonthSelected,
        onNavigateToTransactions = onNavigateToTransactions,
        onNavigateToAddTransaction = onNavigateToAddTransaction,
        onNavigateToBudgets = onNavigateToBudgets,
        onNavigateToSavingsTips = onNavigateToSavingsTips,
        onNavigateToReviewQueue = onNavigateToReviewQueue,
        onOpenLimitSheet = { showLimitSheet = true },
        onOpenNotificationSettings = { openAppNotificationSettings(context) },
        modifier = modifier
    )

    if (showLimitSheet && uiState is HomeUiState.Content) {
        val content = uiState as HomeUiState.Content
        val wasUnset = content.manualMonthlyLimitPaise == null
        MonthlyLimitBottomSheet(
            currentLimitPaise = content.manualMonthlyLimitPaise,
            monthLabel = content.selectedMonth.label,
            onDismiss = { showLimitSheet = false },
            onSave = { limitPaise ->
                viewModel.setMonthlyLimit(limitPaise)
                if (wasUnset &&
                    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                    !content.notificationsAllowed
                ) {
                    showNotifExplainer = true
                }
            },
            onClear = viewModel::clearMonthlyLimit
        )
    }

    if (showNotifExplainer) {
        NotificationExplainerDialog(
            onAllow = {
                showNotifExplainer = false
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = { showNotifExplainer = false }
        )
    }
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onMonthSelected: (String) -> Unit = {},
    onNavigateToTransactions: () -> Unit = {},
    onNavigateToAddTransaction: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    onNavigateToSavingsTips: () -> Unit = {},
    onNavigateToReviewQueue: () -> Unit = {},
    onOpenLimitSheet: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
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
                    description = "Your monthly UPI summary and recent expenses will appear here.",
                    actionLabel = "Add expense",
                    onActionClick = onNavigateToAddTransaction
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
            val isDark = isSystemInDarkTheme()
            val cardContainerColor = if (isDark) {
                LedgerlyTheme.colorScheme.surfaceContainer
            } else {
                LedgerlyTheme.colorScheme.surfaceContainerLowest
            }
            val chipContainerColor = if (isDark) {
                LedgerlyTheme.colorScheme.surfaceContainerHigh
            } else {
                LedgerlyTheme.colorScheme.surfaceContainerLow
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = LedgerlySpacing.pageMargin,
                    end = LedgerlySpacing.pageMargin,
                    top = LedgerlySpacing.gutterMd,
                    bottom = 88.dp
                ),
                verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
            ) {
                // Header + Month selector
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ledgerly",
                                style = LedgerlyTheme.typography.titleLarge,
                                color = LedgerlyTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "UPI Tracker",
                                style = LedgerlyTheme.typography.labelMedium,
                                color = LedgerlyTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MonthSelectorChip(
                            selectedMonth = uiState.selectedMonth,
                            availableMonths = uiState.availableMonths,
                            containerColor = chipContainerColor,
                            onMonthSelected = onMonthSelected
                        )
                    }
                }

                // Total spent card with comparison text
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = LedgerlyTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(LedgerlySpacing.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Total spent this month",
                                    style = LedgerlyTheme.typography.labelLarge,
                                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                                )
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(LedgerlyTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AccountCircle,
                                        contentDescription = null,
                                        tint = LedgerlyTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            AmountText(
                                amountPaise = uiState.totalSpentPaise,
                                style = LedgerlyTheme.typography.displayMedium
                            )

                            val comparisonColor = when (uiState.isComparisonPositive) {
                                true -> LedgerlyTheme.colors.credit
                                false -> LedgerlyTheme.colorScheme.error
                                null -> LedgerlyTheme.colorScheme.onSurfaceVariant
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                            ) {
                                if (uiState.isComparisonPositive != null) {
                                    Icon(
                                        imageVector = if (uiState.isComparisonPositive) {
                                            Icons.Outlined.KeyboardArrowDown
                                        } else {
                                            Icons.Outlined.KeyboardArrowUp
                                        },
                                        contentDescription = null,
                                        tint = comparisonColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = uiState.comparisonText,
                                    style = LedgerlyTheme.typography.labelMedium,
                                    color = comparisonColor
                                )
                            }
                        }
                    }
                }

                // Today and Budget left cards
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                    ) {
                        MetricTileCard(
                            label = "Today spent",
                            amountPaise = uiState.todaySpentPaise,
                            amountColor = LedgerlyTheme.colorScheme.onSurface,
                            containerColor = cardContainerColor,
                            modifier = Modifier.weight(1f)
                        )
                        val hasBudget = uiState.manualMonthlyLimitPaise != null && uiState.manualMonthlyLimitPaise > 0L
                        if (hasBudget) {
                            MetricTileCard(
                                label = if (uiState.isOverBudget) "Over budget" else "Budget left",
                                amountPaise = if (uiState.isOverBudget) {
                                    uiState.budgetLeftPaise
                                } else {
                                    uiState.budgetLeftPaise
                                },
                                amountColor = if (uiState.isOverBudget) {
                                    LedgerlyTheme.colorScheme.error
                                } else {
                                    LedgerlyTheme.colorScheme.primary
                                },
                                containerColor = cardContainerColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(LedgerlyTheme.shapes.large)
                                    .clickable(onClick = onOpenLimitSheet)
                            )
                        } else {
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(LedgerlyTheme.shapes.large)
                                    .clickable(onClick = onOpenLimitSheet),
                                shape = LedgerlyTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(LedgerlySpacing.cardPadding),
                                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                                ) {
                                    Text(
                                        text = "Budget left",
                                        style = LedgerlyTheme.typography.labelLarge,
                                        color = LedgerlyTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Set budget",
                                        style = LedgerlyTheme.typography.titleLarge,
                                        color = LedgerlyTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // Notifications off banner when budget alerts cannot be shown
                if (!uiState.notificationsAllowed) {
                    item {
                        NotificationsOffBanner(onOpenSettings = onOpenNotificationSettings)
                    }
                }

                // Manual monthly limit card (always visible on Home)
                item {
                    MonthlyLimitCard(
                        limitPaise = uiState.manualMonthlyLimitPaise,
                        spentPaise = uiState.totalSpentPaise,
                        warnThresholdPercent = uiState.warnThresholdPercent,
                        onSetOrEditClick = onOpenLimitSheet
                    )
                }

                // Review queue entry — hidden entirely when no email account is connected
                if (uiState.isEmailConnected) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(LedgerlyTheme.shapes.large)
                                .clickable(onClick = onNavigateToReviewQueue),
                            shape = LedgerlyTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(LedgerlySpacing.cardPadding),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Review queue",
                                        style = LedgerlyTheme.typography.titleMedium,
                                        color = LedgerlyTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (uiState.pendingReviewCount > 0) {
                                            "${uiState.pendingReviewCount} pending"
                                        } else {
                                            "Nothing to review"
                                        },
                                        style = LedgerlyTheme.typography.labelMedium,
                                        color = if (uiState.pendingReviewCount > 0) {
                                            LedgerlyTheme.colors.warning
                                        } else {
                                            LedgerlyTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = "Open review queue",
                                    tint = LedgerlyTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Learned spending limit, current month only
                if (uiState.selectedMonth.monthKey == uiState.availableMonths.first().monthKey) {
                    item {
                        SpendLimitCard(
                            limit = uiState.spendLimit,
                            onSeeTips = onNavigateToSavingsTips
                        )
                    }

                    uiState.topTip?.let { tip ->
                        item {
                            SavingTipCard(
                                tip = tip,
                                onClick = onNavigateToSavingsTips
                            )
                        }
                    }
                }

                // Top category chips
                if (uiState.topCategories.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)) {
                            Text(
                                text = "Top categories",
                                style = LedgerlyTheme.typography.titleLarge,
                                color = LedgerlyTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                            ) {
                                uiState.topCategories.forEach { catTotal ->
                                    TopCategoryChip(
                                        categoryTotal = catTotal,
                                        containerColor = chipContainerColor
                                    )
                                }
                            }
                        }
                    }
                }

                // Recent transactions
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent transactions",
                                style = LedgerlyTheme.typography.titleLarge,
                                color = LedgerlyTheme.colorScheme.onSurface
                            )
                            TextButton(onClick = onNavigateToTransactions) {
                                Text(
                                    text = "View all",
                                    style = LedgerlyTheme.typography.labelLarge,
                                    color = LedgerlyTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = LedgerlyTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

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

@Composable
private fun MonthSelectorChip(
    selectedMonth: MonthOption,
    availableMonths: List<MonthOption>,
    containerColor: Color,
    onMonthSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Surface(
            shape = LedgerlyTheme.shapes.small,
            color = containerColor,
            border = BorderStroke(1.dp, LedgerlyTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .defaultMinSize(minHeight = 36.dp)
                .clip(LedgerlyTheme.shapes.small)
                .clickable { expanded = true }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DateRange,
                    contentDescription = null,
                    tint = LedgerlyTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = selectedMonth.label,
                    style = LedgerlyTheme.typography.labelMedium,
                    color = LedgerlyTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Select month",
                    tint = LedgerlyTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            availableMonths.forEach { month ->
                DropdownMenuItem(
                    text = { Text(month.label) },
                    onClick = {
                        onMonthSelected(month.monthKey)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun MetricTileCard(
    label: String,
    amountPaise: Long,
    amountColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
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
                text = label,
                style = LedgerlyTheme.typography.labelMedium,
                color = LedgerlyTheme.colorScheme.onSurfaceVariant
            )
            AmountText(
                amountPaise = amountPaise,
                color = amountColor,
                style = LedgerlyTheme.typography.headlineMedium
            )
        }
    }
}

@Composable
private fun TopCategoryChip(
    categoryTotal: CategoryTotal,
    containerColor: Color
) {
    Surface(
        shape = LedgerlyTheme.shapes.small,
        color = containerColor,
        border = BorderStroke(1.dp, LedgerlyTheme.colorScheme.outlineVariant),
        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
        ) {
            CategoryIcon(
                iconName = categoryTotal.categoryIcon,
                categoryColor = Color(categoryTotal.categoryColor),
                size = 24.dp
            )
            Text(
                text = categoryTotal.categoryName.substringBefore(" &"),
                style = LedgerlyTheme.typography.labelMedium,
                color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            AmountText(
                amountPaise = categoryTotal.totalPaise,
                style = LedgerlyTheme.typography.labelLarge,
                color = LedgerlyTheme.colorScheme.onSurface
            )
        }
    }
}

private val previewHomeState = HomeUiState.Content(
    selectedMonth = MonthOption("2026-12", "Dec 2026"),
    availableMonths = listOf(
        MonthOption("2026-12", "Dec 2026"),
        MonthOption("2026-11", "Nov 2026")
    ),
    totalSpentPaise = 1845000L,
    comparisonText = "12% less than last month",
    isComparisonPositive = true,
    todaySpentPaise = 32000L,
    budgetLeftPaise = 655000L,
    isOverBudget = false,
    spendLimit = SpendLimit(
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
        isReady = true
    ),
    topTip = SavingTip(
        id = "category_1",
        type = SavingTipType.CATEGORY_JUMP,
        severity = SavingTipSeverity.WARNING,
        title = "Food & Dining is up 42%",
        description = "You spent ₹4,200 on Food & Dining this month. A normal month is ₹2,950.",
        actionLabel = "View Food & Dining",
        potentialSavingPaise = 125_000L
    ),
    topCategories = listOf(
        CategoryTotal(1L, "Food & Dining", "restaurant", 0xFFE91E63.toInt(), 627000L, 6, 34f),
        CategoryTotal(2L, "Shopping", "shopping_bag", 0xFF9C27B0.toInt(), 443000L, 3, 24f),
        CategoryTotal(3L, "Transport", "directions_car", 0xFF2196F3.toInt(), 240000L, 5, 13f)
    ),
    recentTransactions = listOf(
        Transaction(
            id = 1,
            upiRef = "UPI1",
            amountPaise = 32000L,
            receiverName = "Swiggy",
            paymentApp = "GPay",
            categoryId = 1,
            isExpense = true
        ),
        Transaction(
            id = 2,
            upiRef = "UPI2",
            amountPaise = 24500L,
            receiverName = "Uber India",
            paymentApp = "PhonePe",
            categoryId = 3,
            isExpense = true
        )
    ),
    categoriesById = mapOf(
        1L to Category(id = 1, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63.toInt()),
        3L to Category(id = 3, name = "Transport", icon = "directions_car", color = 0xFF2196F3.toInt())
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
