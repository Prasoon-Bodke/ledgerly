package com.prasoon.ledgerly.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val LedgerlyShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),     // sm: filter chips, input chips
    medium = RoundedCornerShape(16.dp),   // md: cards, primary containers
    large = RoundedCornerShape(16.dp),    // lg: list containers, squircle FAB
    extraLarge = RoundedCornerShape(24.dp) // xl: bottom sheets, modal containers
)

object LedgerlySpacing {
    val gutterXs = 4.dp
    val gutterSm = 8.dp
    val gutterMd = 16.dp
    val gutterLg = 24.dp
    val gutterXl = 32.dp
    val cardPadding = 16.dp
    val section = 24.dp
    val pageMargin = 16.dp
    val minTouchTarget = 48.dp
}
