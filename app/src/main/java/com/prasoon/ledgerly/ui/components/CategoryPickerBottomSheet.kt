package com.prasoon.ledgerly.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme

/**
 * Reusable Material 3 bottom sheet for picking a [Category], matching DESIGN.md.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryPickerBottomSheet(
    categories: List<Category>,
    selectedCategoryId: Long?,
    onCategorySelected: (Category) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Choose category",
    subtitle: String? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetContainerColor = if (isSystemInDarkTheme()) {
        LedgerlyTheme.colorScheme.surfaceContainer
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLowest
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = LedgerlyTheme.shapes.extraLarge,
        containerColor = sheetContainerColor,
        modifier = modifier
    ) {
        CategoryPickerSheetContent(
            categories = categories,
            selectedCategoryId = selectedCategoryId,
            title = title,
            subtitle = subtitle,
            onCategorySelected = onCategorySelected
        )
    }
}

@Composable
fun CategoryPickerSheetContent(
    categories: List<Category>,
    selectedCategoryId: Long?,
    title: String,
    subtitle: String?,
    onCategorySelected: (Category) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val unselectedColor = if (isDark) {
        LedgerlyTheme.colorScheme.surfaceContainerHigh
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLow
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(
                start = LedgerlySpacing.pageMargin,
                end = LedgerlySpacing.pageMargin,
                bottom = LedgerlySpacing.gutterLg
            ),
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
            Text(
                text = title,
                style = LedgerlyTheme.typography.titleLarge,
                color = LedgerlyTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (categories.isEmpty()) {
            EmptyState(
                title = "No categories available",
                description = "Categories will appear here once loaded."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)) {
                categories.chunked(3).forEach { rowCategories ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                    ) {
                        rowCategories.forEach { category ->
                            val selected = category.id == selectedCategoryId
                            val bgColor = if (selected) {
                                LedgerlyTheme.colorScheme.secondaryContainer
                            } else {
                                unselectedColor
                            }
                            val fgColor = if (selected) {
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
                                    .defaultMinSize(minHeight = 72.dp)
                                    .clip(LedgerlyTheme.shapes.small)
                                    .clickable { onCategorySelected(category) }
                                    .testTag("picker_category_${category.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = LedgerlySpacing.gutterSm,
                                            vertical = LedgerlySpacing.gutterSm
                                        ),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        CategoryIcon(
                                            iconName = category.icon,
                                            categoryColor = Color(category.color),
                                            size = 28.dp
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = "Selected",
                                                tint = fgColor
                                            )
                                        }
                                    }
                                    Text(
                                        text = category.name.substringBefore(" &"),
                                        style = LedgerlyTheme.typography.labelMedium,
                                        color = fgColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        repeat(3 - rowCategories.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private val previewCategories = listOf(
    Category(id = 1L, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63.toInt()),
    Category(id = 2L, name = "Transport", icon = "directions_car", color = 0xFF2196F3.toInt()),
    Category(id = 3L, name = "Shopping", icon = "shopping_bag", color = 0xFF9C27B0.toInt()),
    Category(id = 4L, name = "Bills & Utilities", icon = "receipt", color = 0xFFFF9800.toInt()),
    Category(id = 5L, name = "Groceries", icon = "shopping_bag", color = 0xFF4CAF50.toInt()),
    Category(id = 6L, name = "Other", icon = "info", color = 0xFF9E9E9E.toInt())
)

@Preview(name = "CategoryPickerSheet Light", showBackground = true)
@Composable
private fun CategoryPickerSheetLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.surfaceContainerLowest) {
            CategoryPickerSheetContent(
                categories = previewCategories,
                selectedCategoryId = 1L,
                title = "Choose category",
                subtitle = "Swiggy",
                onCategorySelected = {}
            )
        }
    }
}

@Preview(name = "CategoryPickerSheet Dark", showBackground = true)
@Composable
private fun CategoryPickerSheetDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.surfaceContainer) {
            CategoryPickerSheetContent(
                categories = previewCategories,
                selectedCategoryId = 2L,
                title = "Choose category",
                subtitle = "Uber India",
                onCategorySelected = {}
            )
        }
    }
}
