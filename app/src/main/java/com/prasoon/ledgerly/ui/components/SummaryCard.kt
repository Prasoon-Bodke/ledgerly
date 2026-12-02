package com.prasoon.ledgerly.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme

/**
 * Elevated summary card matching Stitch `card-elevated` (16dp radius, tonal surface stepping).
 */
@Composable
fun SummaryCard(
    title: String,
    amountPaise: Long,
    modifier: Modifier = Modifier,
    periodLabel: String? = null,
    subtitle: String? = null,
    isExpense: Boolean? = null,
    footer: (@Composable () -> Unit)? = null
) {
    val containerColor = if (isSystemInDarkTheme()) {
        LedgerlyTheme.colorScheme.surfaceContainer
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLowest
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = LedgerlyTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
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
                    text = title,
                    style = LedgerlyTheme.typography.titleMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
                if (!periodLabel.isNullOrBlank()) {
                    Text(
                        text = periodLabel,
                        style = LedgerlyTheme.typography.labelMedium,
                        color = LedgerlyTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
                AmountText(
                    amountPaise = amountPaise,
                    isExpense = isExpense,
                    style = LedgerlyTheme.typography.displayMedium
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = LedgerlyTheme.typography.bodyMedium,
                        color = LedgerlyTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (footer != null) {
                footer()
            }
        }
    }
}

@Preview(name = "SummaryCard Light", showBackground = true)
@Composable
private fun SummaryCardLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.surface) {
            SummaryCard(
                title = "Monthly spend",
                periodLabel = "December",
                amountPaise = 2485000L,
                subtitle = "of ₹30,000 limit used",
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Preview(name = "SummaryCard Dark", showBackground = true)
@Composable
private fun SummaryCardDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.surface) {
            SummaryCard(
                title = "Monthly spend",
                periodLabel = "December",
                amountPaise = 2485000L,
                subtitle = "of ₹30,000 limit used",
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
