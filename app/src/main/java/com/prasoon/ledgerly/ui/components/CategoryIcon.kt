package com.prasoon.ledgerly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme

/**
 * Circular 40dp category avatar matching Stitch `list-two-line` leading icon style.
 */
@Composable
fun CategoryIcon(
    iconName: String?,
    modifier: Modifier = Modifier,
    categoryColor: Color? = null,
    size: Dp = 40.dp,
    contentDescription: String? = null
) {
    val containerColor = categoryColor?.copy(alpha = 0.14f)
        ?: LedgerlyTheme.colorScheme.secondaryContainer
    val iconTint = categoryColor ?: LedgerlyTheme.colorScheme.onSecondaryContainer

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = mapCategoryIcon(iconName),
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

private fun mapCategoryIcon(iconName: String?): ImageVector {
    return when (iconName?.lowercase()) {
        "restaurant", "food", "dining" -> Icons.Outlined.Star
        "shopping_bag", "shopping_cart", "shopping", "groceries" -> Icons.Outlined.ShoppingCart
        "directions_car", "transport", "commute" -> Icons.Outlined.LocationOn
        "receipt", "bills", "utilities" -> Icons.Outlined.Notifications
        "health", "fitness", "favorite" -> Icons.Outlined.FavoriteBorder
        "home", "rent" -> Icons.Outlined.Home
        "account", "transfers", "investments" -> Icons.Outlined.AccountCircle
        "education", "work", "build" -> Icons.Outlined.Build
        else -> Icons.Outlined.Info
    }
}

@Preview(name = "CategoryIcon Light", showBackground = true)
@Composable
private fun CategoryIconLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.surface) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryIcon(iconName = "shopping_bag")
                CategoryIcon(iconName = "restaurant", categoryColor = Color(0xFFE91E63))
                CategoryIcon(iconName = "directions_car", categoryColor = Color(0xFF2196F3))
            }
        }
    }
}

@Preview(name = "CategoryIcon Dark", showBackground = true)
@Composable
private fun CategoryIconDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.surface) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryIcon(iconName = "shopping_bag")
                CategoryIcon(iconName = "restaurant", categoryColor = Color(0xFFF48FB1))
                CategoryIcon(iconName = "directions_car", categoryColor = Color(0xFF90CAF9))
            }
        }
    }
}
