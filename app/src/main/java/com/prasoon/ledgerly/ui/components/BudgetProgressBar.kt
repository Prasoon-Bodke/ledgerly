package com.prasoon.ledgerly.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme

/**
 * Budget progress bar using semantic colors:
 * - `< 75%`: `primary`
 * - `75%..99%`: `warning`
 * - `>= 100%`: `error`
 */
@Composable
fun BudgetProgressBar(
    label: String,
    spentPaise: Long,
    limitPaise: Long,
    modifier: Modifier = Modifier
) {
    val rawRatio = if (limitPaise > 0L) spentPaise.toFloat() / limitPaise.toFloat() else 0f
    val clampedProgress = rawRatio.coerceIn(0f, 1f)
    val percent = (rawRatio * 100f).toInt()

    val indicatorColor = when {
        rawRatio >= 1f -> LedgerlyTheme.colorScheme.error
        rawRatio >= 0.75f -> LedgerlyTheme.colors.warning
        else -> LedgerlyTheme.colorScheme.primary
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = LedgerlyTheme.typography.titleMedium,
                color = LedgerlyTheme.colorScheme.onSurface
            )
            Text(
                text = "$percent%",
                style = LedgerlyTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = indicatorColor
            )
        }

        LinearProgressIndicator(
            progress = { clampedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
            color = indicatorColor,
            trackColor = LedgerlyTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AmountText(
                amountPaise = spentPaise,
                style = LedgerlyTheme.typography.labelMedium,
                color = LedgerlyTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Limit ${formatIndianRupees(limitPaise)}",
                style = LedgerlyTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = LedgerlyTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(name = "BudgetProgressBar Light", showBackground = true)
@Composable
private fun BudgetProgressBarLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BudgetProgressBar(label = "Groceries", spentPaise = 420000L, limitPaise = 800000L)
                BudgetProgressBar(label = "Food & dining", spentPaise = 1230000L, limitPaise = 1500000L)
                BudgetProgressBar(label = "Shopping", spentPaise = 345000L, limitPaise = 300000L)
            }
        }
    }
}

@Preview(name = "BudgetProgressBar Dark", showBackground = true)
@Composable
private fun BudgetProgressBarDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BudgetProgressBar(label = "Groceries", spentPaise = 420000L, limitPaise = 800000L)
                BudgetProgressBar(label = "Food & dining", spentPaise = 1230000L, limitPaise = 1500000L)
                BudgetProgressBar(label = "Shopping", spentPaise = 345000L, limitPaise = 300000L)
            }
        }
    }
}
