package com.prasoon.ledgerly.ui.rules

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.prasoon.ledgerly.domain.model.MerchantRule
import com.prasoon.ledgerly.ui.components.CategoryIcon
import com.prasoon.ledgerly.ui.components.CategoryPickerBottomSheet
import com.prasoon.ledgerly.ui.components.EmptyState
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme

@Composable
fun CategoriesAndRulesRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CategoriesAndRulesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    CategoriesAndRulesScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onOpenAddRule = viewModel::onOpenAddRule,
        onOpenEditRule = viewModel::onOpenEditRule,
        onDismissEditor = viewModel::onDismissEditor,
        onMerchantNameChanged = viewModel::onEditorMerchantNameChanged,
        onMerchantVpaChanged = viewModel::onEditorMerchantVpaChanged,
        onOpenCategoryPicker = viewModel::onOpenCategoryPicker,
        onDismissCategoryPicker = viewModel::onDismissCategoryPicker,
        onCategorySelected = viewModel::onEditorCategorySelected,
        onSaveRule = viewModel::onSaveRule,
        onDeleteRule = viewModel::onDeleteRule,
        onToggleRuleActive = viewModel::onToggleRuleActive,
        onSnackbarShown = viewModel::onSnackbarShown,
        modifier = modifier
    )
}

@Composable
fun CategoriesAndRulesScreen(
    uiState: CategoriesAndRulesUiState,
    onNavigateBack: () -> Unit = {},
    onOpenAddRule: () -> Unit = {},
    onOpenEditRule: (MerchantRule) -> Unit = {},
    onDismissEditor: () -> Unit = {},
    onMerchantNameChanged: (String) -> Unit = {},
    onMerchantVpaChanged: (String) -> Unit = {},
    onOpenCategoryPicker: () -> Unit = {},
    onDismissCategoryPicker: () -> Unit = {},
    onCategorySelected: (Category) -> Unit = {},
    onSaveRule: () -> Unit = {},
    onDeleteRule: (MerchantRule) -> Unit = {},
    onToggleRuleActive: (MerchantRule) -> Unit = {},
    onSnackbarShown: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage = (uiState as? CategoriesAndRulesUiState.Content)?.snackbarMessage

    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage)
            onSnackbarShown()
        }
    }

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

                Text(
                    text = "Categories and rules",
                    style = LedgerlyTheme.typography.titleLarge,
                    color = LedgerlyTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        floatingActionButton = {
            if (uiState is CategoriesAndRulesUiState.Content || uiState is CategoriesAndRulesUiState.Empty) {
                FloatingActionButton(
                    onClick = onOpenAddRule,
                    shape = LedgerlyTheme.shapes.large,
                    containerColor = LedgerlyTheme.colorScheme.primaryContainer,
                    contentColor = LedgerlyTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.testTag("add_rule_fab")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Add merchant rule"
                    )
                }
            }
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = LedgerlyTheme.colorScheme.inverseSurface,
                    contentColor = LedgerlyTheme.colorScheme.inverseOnSurface
                )
            }
        }
    ) { innerPadding ->
        when (uiState) {
            CategoriesAndRulesUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
                }
            }

            CategoriesAndRulesUiState.Empty -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "No merchant rules yet",
                        description = "Create rules so future UPI payments from the same merchant are categorized automatically.",
                        actionLabel = "Add rule",
                        onActionClick = onOpenAddRule
                    )
                }
            }

            is CategoriesAndRulesUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Could not load rules",
                        description = uiState.message
                    )
                }
            }

            is CategoriesAndRulesUiState.Content -> {
                val containerColor = if (isSystemInDarkTheme()) {
                    LedgerlyTheme.colorScheme.surfaceContainer
                } else {
                    LedgerlyTheme.colorScheme.surfaceContainerLowest
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = LedgerlySpacing.pageMargin,
                        end = LedgerlySpacing.pageMargin,
                        top = LedgerlySpacing.gutterXs,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                ) {
                    item {
                        Text(
                            text = "Merchant rules (${uiState.rules.size})",
                            style = LedgerlyTheme.typography.labelLarge,
                            color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = LedgerlySpacing.gutterXs)
                        )
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = LedgerlyTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = containerColor),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column {
                                uiState.rules.forEachIndexed { index, rule ->
                                    val category = uiState.categoriesById[rule.categoryId]
                                    MerchantRuleRow(
                                        rule = rule,
                                        category = category,
                                        onEdit = { onOpenEditRule(rule) },
                                        onDelete = { onDeleteRule(rule) },
                                        onToggleActive = { onToggleRuleActive(rule) }
                                    )
                                    if (index < uiState.rules.lastIndex) {
                                        HorizontalDivider(
                                            color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                uiState.editorState?.let { editor ->
                    val selectedCategory = editor.categoryId?.let { uiState.categoriesById[it] }
                    RuleEditorDialog(
                        editor = editor,
                        selectedCategory = selectedCategory,
                        onDismiss = onDismissEditor,
                        onMerchantNameChanged = onMerchantNameChanged,
                        onMerchantVpaChanged = onMerchantVpaChanged,
                        onChooseCategory = onOpenCategoryPicker,
                        onSave = onSaveRule
                    )
                }

                if (uiState.showCategoryPicker) {
                    CategoryPickerBottomSheet(
                        categories = uiState.categories,
                        selectedCategoryId = uiState.editorState?.categoryId,
                        title = "Choose category",
                        subtitle = uiState.editorState?.merchantName?.takeIf { it.isNotBlank() },
                        onCategorySelected = onCategorySelected,
                        onDismiss = onDismissCategoryPicker
                    )
                }
            }
        }
    }
}

@Composable
private fun MerchantRuleRow(
    rule: MerchantRule,
    category: Category?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleActive: () -> Unit
) {
    val subtitle = buildList {
        add(category?.name ?: "Uncategorized")
        if (!rule.merchantVpa.isNullOrBlank()) add(rule.merchantVpa)
    }.joinToString(" • ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(onClick = onEdit)
            .padding(
                start = LedgerlySpacing.cardPadding,
                end = LedgerlySpacing.gutterSm,
                top = LedgerlySpacing.gutterSm,
                bottom = LedgerlySpacing.gutterSm
            ),
        horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIcon(
            iconName = category?.icon,
            categoryColor = category?.color?.let { Color(it) }
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = rule.merchantName,
                style = LedgerlyTheme.typography.titleMedium,
                color = LedgerlyTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = LedgerlyTheme.typography.labelMedium,
                color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Switch(
            checked = rule.isActive,
            onCheckedChange = { onToggleActive() }
        )

        IconButton(onClick = onEdit) {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = "Edit rule",
                tint = LedgerlyTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = "Delete rule",
                tint = LedgerlyTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun RuleEditorDialog(
    editor: RuleEditorState,
    selectedCategory: Category?,
    onDismiss: () -> Unit,
    onMerchantNameChanged: (String) -> Unit,
    onMerchantVpaChanged: (String) -> Unit,
    onChooseCategory: () -> Unit,
    onSave: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (editor.isEditing) "Edit merchant rule" else "Add merchant rule",
                style = LedgerlyTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)) {
                OutlinedTextField(
                    value = editor.merchantName,
                    onValueChange = onMerchantNameChanged,
                    label = { Text("Merchant name") },
                    placeholder = { Text("e.g. Swiggy, Uber") },
                    singleLine = true,
                    isError = editor.validationError != null,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = editor.merchantVpa,
                    onValueChange = onMerchantVpaChanged,
                    label = { Text("UPI ID / VPA (optional)") },
                    placeholder = { Text("e.g. swiggy@axisbank") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
                    Text(
                        text = "Category",
                        style = LedgerlyTheme.typography.labelLarge,
                        color = LedgerlyTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = LedgerlyTheme.shapes.medium,
                        border = BorderStroke(1.dp, LedgerlyTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                            .clip(LedgerlyTheme.shapes.medium)
                            .clickable(onClick = onChooseCategory)
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = LedgerlySpacing.gutterMd,
                                vertical = 12.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                            ) {
                                CategoryIcon(
                                    iconName = selectedCategory?.icon,
                                    categoryColor = selectedCategory?.color?.let { Color(it) },
                                    size = 28.dp
                                )
                                Text(
                                    text = selectedCategory?.name ?: "Choose category",
                                    style = LedgerlyTheme.typography.bodyMedium,
                                    color = LedgerlyTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = "Choose category",
                                tint = LedgerlyTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                editor.validationError?.let { error ->
                    Text(
                        text = error,
                        style = LedgerlyTheme.typography.labelMedium,
                        color = LedgerlyTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private val previewRulesState = CategoriesAndRulesUiState.Content(
    rules = listOf(
        MerchantRule(
            id = 1L,
            merchantName = "Swiggy",
            merchantVpa = "swiggy@icici",
            categoryId = 1L,
            isActive = true
        ),
        MerchantRule(
            id = 2L,
            merchantName = "Uber India",
            categoryId = 2L,
            isActive = true
        )
    ),
    categories = listOf(
        Category(id = 1L, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63.toInt()),
        Category(id = 2L, name = "Transport", icon = "directions_car", color = 0xFF2196F3.toInt())
    ),
    categoriesById = mapOf(
        1L to Category(id = 1L, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63.toInt()),
        2L to Category(id = 2L, name = "Transport", icon = "directions_car", color = 0xFF2196F3.toInt())
    )
)

@Preview(name = "CategoriesAndRules Light", showBackground = true)
@Composable
private fun CategoriesAndRulesLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        CategoriesAndRulesScreen(uiState = previewRulesState)
    }
}

@Preview(name = "CategoriesAndRules Dark", showBackground = true)
@Composable
private fun CategoriesAndRulesDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        CategoriesAndRulesScreen(uiState = previewRulesState)
    }
}
