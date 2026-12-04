package com.prasoon.ledgerly.ui.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.ui.components.AmountText
import com.prasoon.ledgerly.ui.components.EmptyState
import com.prasoon.ledgerly.ui.components.formatIndianRupees
import com.prasoon.ledgerly.ui.components.mapCategoryIcon
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme
import kotlin.math.abs
import kotlin.math.roundToInt

private data class BudgetThresholdPalette(
    val indicator: Color,
    val container: Color,
    val onContainer: Color
)

@Composable
private fun rememberThresholdPalette(percentUsed: Float): BudgetThresholdPalette {
    return when {
        percentUsed > 100f -> BudgetThresholdPalette(
            indicator = LedgerlyTheme.colorScheme.error,
            container = LedgerlyTheme.colorScheme.errorContainer,
            onContainer = LedgerlyTheme.colorScheme.onErrorContainer
        )

        percentUsed >= 80f -> BudgetThresholdPalette(
            indicator = LedgerlyTheme.colors.warning,
            container = LedgerlyTheme.colors.warningContainer,
            onContainer = LedgerlyTheme.colors.onWarningContainer
        )

        else -> BudgetThresholdPalette(
            indicator = LedgerlyTheme.colors.credit,
            container = LedgerlyTheme.colors.creditContainer,
            onContainer = LedgerlyTheme.colors.onCreditContainer
        )
    }
}

@Composable
fun BudgetsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BudgetsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    BudgetsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onBudgetClick = viewModel::openEditSheet,
        onAddBudgetClick = viewModel::openAddSheet,
        onSheetCategorySelected = viewModel::onSheetCategorySelected,
        onSheetLimitChanged = viewModel::onSheetLimitChanged,
        onSaveBudget = viewModel::saveBudget,
        onDismissSheet = viewModel::dismissSheet,
        onInitializeDefaults = viewModel::initializeDefaultBudgets,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(
    uiState: BudgetsUiState,
    onNavigateBack: () -> Unit = {},
    onBudgetClick: (CategoryBudgetItem) -> Unit = {},
    onAddBudgetClick: (List<Category>) -> Unit = {},
    onSheetCategorySelected: (Category) -> Unit = {},
    onSheetLimitChanged: (Long) -> Unit = {},
    onSaveBudget: () -> Unit = {},
    onDismissSheet: () -> Unit = {},
    onInitializeDefaults: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val cardColor = if (isDark) {
        LedgerlyTheme.colorScheme.surfaceContainer
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLowest
    }
    val iconButtonBg = if (isDark) {
        LedgerlyTheme.colorScheme.surfaceContainerHigh
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLow
    }

    val monthSubtitle = when (uiState) {
        is BudgetsUiState.Content -> uiState.monthLabel
        is BudgetsUiState.Empty -> uiState.monthLabel
        else -> ""
    }

    val availableCategoriesForAdd = when (uiState) {
        is BudgetsUiState.Content -> uiState.availableCategories
        is BudgetsUiState.Empty -> uiState.availableCategories
        else -> emptyList()
    }

    val activeSheet = when (uiState) {
        is BudgetsUiState.Content -> uiState.sheetState
        is BudgetsUiState.Empty -> uiState.sheetState
        else -> null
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
                        text = "Budgets",
                        style = LedgerlyTheme.typography.titleLarge,
                        color = LedgerlyTheme.colorScheme.onSurface
                    )
                    if (monthSubtitle.isNotEmpty()) {
                        Text(
                            text = monthSubtitle,
                            style = LedgerlyTheme.typography.labelMedium,
                            color = LedgerlyTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (uiState is BudgetsUiState.Content || uiState is BudgetsUiState.Empty) {
                Surface(
                    color = LedgerlyTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider(
                            color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                        Button(
                            onClick = { onAddBudgetClick(availableCategoriesForAdd) },
                            enabled = availableCategoriesForAdd.isNotEmpty(),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LedgerlyTheme.colorScheme.primary,
                                contentColor = LedgerlyTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = LedgerlySpacing.pageMargin,
                                    vertical = LedgerlySpacing.gutterMd
                                )
                                .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                                .testTag("add_budget_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.size(LedgerlySpacing.gutterXs))
                            Text(
                                text = "Add budget",
                                style = LedgerlyTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when (uiState) {
            BudgetsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
                }
            }

            is BudgetsUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Could not load budgets",
                        description = uiState.message
                    )
                }
            }

            is BudgetsUiState.Empty -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = LedgerlySpacing.pageMargin),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                    ) {
                        EmptyState(
                            title = "No budgets set",
                            description = "Set monthly category limits to track spending before it adds up."
                        )
                        OutlinedButton(
                            onClick = onInitializeDefaults,
                            shape = CircleShape,
                            modifier = Modifier.defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                        ) {
                            Text(
                                text = "Use default budgets",
                                style = LedgerlyTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            is BudgetsUiState.Content -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        horizontal = LedgerlySpacing.pageMargin,
                        vertical = LedgerlySpacing.gutterXs
                    ),
                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                ) {
                    item {
                        OverallMonthlyBudgetCard(
                            totalSpentPaise = uiState.totalSpentPaise,
                            totalLimitPaise = uiState.totalLimitPaise,
                            remainingPaise = uiState.remainingPaise,
                            overallPercent = uiState.overallPercent,
                            monthFullName = uiState.monthFullName,
                            cardColor = cardColor
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(LedgerlySpacing.gutterSm))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Category budgets",
                                style = LedgerlyTheme.typography.titleLarge,
                                color = LedgerlyTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap to edit",
                                style = LedgerlyTheme.typography.labelMedium,
                                color = LedgerlyTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    items(
                        items = uiState.budgets,
                        key = { it.categoryId }
                    ) { item ->
                        CategoryBudgetCard(
                            item = item,
                            cardColor = cardColor,
                            onClick = { onBudgetClick(item) }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(LedgerlySpacing.gutterMd))
                    }
                }
            }
        }
    }

    if (activeSheet != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissSheet,
            sheetState = sheetState,
            shape = LedgerlyTheme.shapes.extraLarge,
            containerColor = cardColor
        ) {
            BudgetEditorSheetContent(
                sheetState = activeSheet,
                onCategorySelected = onSheetCategorySelected,
                onLimitChanged = onSheetLimitChanged,
                onSave = onSaveBudget,
                onDismiss = onDismissSheet
            )
        }
    }
}

@Composable
private fun OverallMonthlyBudgetCard(
    totalSpentPaise: Long,
    totalLimitPaise: Long,
    remainingPaise: Long,
    overallPercent: Int,
    monthFullName: String,
    cardColor: Color
) {
    val palette = rememberThresholdPalette(overallPercent.toFloat())
    val progress = if (totalLimitPaise > 0L) {
        (totalSpentPaise.toFloat() / totalLimitPaise.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("overall_budget_card"),
        shape = LedgerlyTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(LedgerlySpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Monthly budget",
                    style = LedgerlyTheme.typography.titleMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.container)
                        .padding(horizontal = LedgerlySpacing.gutterSm, vertical = LedgerlySpacing.gutterXs)
                ) {
                    Text(
                        text = "$overallPercent% used",
                        style = LedgerlyTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.onContainer
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
            ) {
                AmountText(
                    amountPaise = totalSpentPaise,
                    style = LedgerlyTheme.typography.displayLarge.copy(
                        fontSize = androidx.compose.ui.unit.TextUnit(30f, androidx.compose.ui.unit.TextUnitType.Sp),
                        lineHeight = androidx.compose.ui.unit.TextUnit(36f, androidx.compose.ui.unit.TextUnitType.Sp)
                    ),
                    color = LedgerlyTheme.colorScheme.onSurface
                )
                Text(
                    text = "/ ${formatIndianRupees(totalLimitPaise)}",
                    style = LedgerlyTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape),
                color = palette.indicator,
                trackColor = LedgerlyTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )

            val statusText = if (remainingPaise >= 0L) {
                "${formatIndianRupees(remainingPaise)} remaining for $monthFullName"
            } else {
                "${formatIndianRupees(abs(remainingPaise))} over budget for $monthFullName"
            }
            Text(
                text = statusText,
                style = LedgerlyTheme.typography.bodyMedium,
                color = if (remainingPaise < 0L) {
                    LedgerlyTheme.colorScheme.error
                } else {
                    LedgerlyTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun CategoryBudgetCard(
    item: CategoryBudgetItem,
    cardColor: Color,
    onClick: () -> Unit
) {
    val palette = rememberThresholdPalette(item.percentUsed)
    val progress = if (item.limitPaise > 0L) {
        (item.spentPaise.toFloat() / item.limitPaise.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LedgerlyTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("budget_card_${item.categoryName}"),
        shape = LedgerlyTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(LedgerlySpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(palette.container),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = mapCategoryIcon(item.categoryIcon),
                            contentDescription = null,
                            tint = palette.onContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = item.categoryName,
                        style = LedgerlyTheme.typography.titleMedium,
                        color = LedgerlyTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = "${formatIndianRupees(item.spentPaise)} / ${formatIndianRupees(item.limitPaise)}",
                    style = LedgerlyTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (item.percentUsed > 100f) {
                        LedgerlyTheme.colorScheme.error
                    } else {
                        LedgerlyTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .testTag("budget_progress_${item.categoryName}"),
                color = palette.indicator,
                trackColor = LedgerlyTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun BudgetEditorSheetContent(
    sheetState: BudgetSheetState,
    onCategorySelected: (Category) -> Unit,
    onLimitChanged: (Long) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val limitRupees = (sheetState.limitPaise / 100L).coerceAtLeast(0L)
    var textValue by remember(sheetState.categoryId, sheetState.isEditing) {
        mutableStateOf(limitRupees.toString())
    }
    val sliderMin = 500f
    val sliderMax = 50_000f
    val sliderValue = limitRupees.toFloat().coerceIn(sliderMin, sliderMax)

    val previewPercent = if (sheetState.limitPaise > 0L) {
        ((sheetState.spentPaise.toFloat() / sheetState.limitPaise.toFloat()) * 100f).roundToInt()
    } else {
        0
    }
    val previewPalette = rememberThresholdPalette(previewPercent.toFloat())

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = LedgerlySpacing.gutterLg,
                end = LedgerlySpacing.gutterLg,
                bottom = LedgerlySpacing.gutterLg
            ),
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (sheetState.isEditing) {
                    "Edit ${sheetState.categoryName} budget"
                } else {
                    "Add budget"
                },
                style = LedgerlyTheme.typography.titleLarge,
                color = LedgerlyTheme.colorScheme.onSurface
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close",
                    tint = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!sheetState.isEditing && sheetState.availableCategories.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
                Text(
                    text = "Category",
                    style = LedgerlyTheme.typography.labelMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                ) {
                    sheetState.availableCategories.forEach { category ->
                        val selected = category.id == sheetState.categoryId
                        FilterChip(
                            selected = selected,
                            onClick = { onCategorySelected(category) },
                            label = {
                                Text(
                                    text = category.name,
                                    style = LedgerlyTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LedgerlyTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = LedgerlyTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
            Text(
                text = "Monthly limit (₹)",
                style = LedgerlyTheme.typography.labelMedium,
                color = LedgerlyTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = textValue,
                onValueChange = { raw ->
                    val digitsOnly = raw.filter { it.isDigit() }.take(7)
                    textValue = digitsOnly
                    val rupees = digitsOnly.toLongOrNull() ?: 0L
                    onLimitChanged(rupees * 100L)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                prefix = { Text("₹") },
                textStyle = LedgerlyTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                shape = LedgerlyTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_limit_input")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Adjust with slider",
                    style = LedgerlyTheme.typography.labelMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$previewPercent% of limit",
                    style = LedgerlyTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = previewPalette.indicator
                )
            }

            Slider(
                value = sliderValue,
                onValueChange = { newVal ->
                    val stepped = ((newVal / 500f).roundToInt() * 500).coerceIn(500, 50_000)
                    textValue = stepped.toString()
                    onLimitChanged(stepped.toLong() * 100L)
                },
                valueRange = sliderMin..sliderMax,
                colors = SliderDefaults.colors(
                    thumbColor = LedgerlyTheme.colorScheme.primary,
                    activeTrackColor = LedgerlyTheme.colorScheme.primary,
                    inactiveTrackColor = LedgerlyTheme.colorScheme.surfaceContainerHighest
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "₹500",
                    style = LedgerlyTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "₹50,000",
                    style = LedgerlyTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Button(
            onClick = onSave,
            enabled = sheetState.limitPaise > 0L,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = LedgerlyTheme.colorScheme.primary,
                contentColor = LedgerlyTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                .testTag("save_budget_button")
        ) {
            Text(
                text = "Save budget",
                style = LedgerlyTheme.typography.labelLarge
            )
        }
    }
}

private val previewBudgetsContent = BudgetsUiState.Content(
    monthCode = "2026-12",
    monthLabel = "Dec 2026",
    monthFullName = "December",
    totalSpentPaise = 1845000L,
    totalLimitPaise = 2500000L,
    remainingPaise = 655000L,
    overallPercent = 74,
    budgets = listOf(
        CategoryBudgetItem(1L, 1L, "Food", "restaurant", 420000L, 500000L),
        CategoryBudgetItem(2L, 2L, "Transport", "directions_car", 180000L, 300000L),
        CategoryBudgetItem(3L, 3L, "Shopping", "shopping_bag", 350000L, 300000L),
        CategoryBudgetItem(4L, 4L, "Bills", "receipt_long", 290000L, 450000L)
    ),
    availableCategories = listOf(
        Category(id = 8L, name = "Groceries", icon = "shopping_cart", color = 0xFF4CAF50.toInt())
    )
)

@Preview(name = "BudgetsScreen Light", showBackground = true)
@Composable
private fun BudgetsScreenLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        BudgetsScreen(uiState = previewBudgetsContent)
    }
}

@Preview(name = "BudgetsScreen Dark", showBackground = true)
@Composable
private fun BudgetsScreenDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        BudgetsScreen(uiState = previewBudgetsContent)
    }
}

@Preview(name = "BudgetEditorSheet Light", showBackground = true)
@Composable
private fun BudgetEditorSheetPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.surfaceContainerLowest) {
            BudgetEditorSheetContent(
                sheetState = BudgetSheetState(
                    isEditing = true,
                    budgetId = 1L,
                    categoryId = 1L,
                    categoryName = "Food",
                    spentPaise = 420000L,
                    limitPaise = 500000L,
                    availableCategories = emptyList()
                ),
                onCategorySelected = {},
                onLimitChanged = {},
                onSave = {},
                onDismiss = {}
            )
        }
    }
}
