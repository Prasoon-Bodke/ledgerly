package com.prasoon.ledgerly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme

/**
 * Calm empty state placeholder with optional primary action button.
 */
@Composable
fun EmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.Info,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(LedgerlySpacing.gutterLg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(LedgerlyTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LedgerlyTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(28.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
        ) {
            Text(
                text = title,
                style = LedgerlyTheme.typography.titleMedium,
                color = LedgerlyTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = description,
                style = LedgerlyTheme.typography.bodyMedium,
                color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Button(
                onClick = onActionClick,
                modifier = Modifier.defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LedgerlyTheme.colorScheme.primary,
                    contentColor = LedgerlyTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = actionLabel,
                    style = LedgerlyTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = LedgerlySpacing.gutterSm)
                )
            }
        }
    }
}

@Preview(name = "EmptyState Light", showBackground = true)
@Composable
private fun EmptyStateLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.surface) {
            EmptyState(
                title = "No transactions yet",
                description = "Your UPI expenses and credits will appear here automatically.",
                actionLabel = "Add expense",
                onActionClick = {}
            )
        }
    }
}

@Preview(name = "EmptyState Dark", showBackground = true)
@Composable
private fun EmptyStateDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.surface) {
            EmptyState(
                title = "No transactions yet",
                description = "Your UPI expenses and credits will appear here automatically.",
                actionLabel = "Add expense",
                onActionClick = {}
            )
        }
    }
}
