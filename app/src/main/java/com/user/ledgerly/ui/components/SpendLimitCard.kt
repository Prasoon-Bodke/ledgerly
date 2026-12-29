package com.user.ledgerly.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.user.ledgerly.domain.model.BudgetStatus
import com.user.ledgerly.domain.model.SpendLimit
import com.user.ledgerly.ui.theme.LedgerlySpacing
import com.user.ledgerly.ui.theme.LedgerlyTheme

/**
 * Shows the spending limit that Ledgerly learned from the user's history:
 * the limit, progress, today's allowance and the safe amount per day left.
 */
@Composable
fun SpendLimitCard(
    limit: SpendLimit,
    onSeeTips: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val containerColor = if (isDark) {
        LedgerlyTheme.colorScheme.surfaceContainer
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLowest
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("spend_limit_card"),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Spending limit",
                    style = LedgerlyTheme.typography.titleMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
                Surface(
                    shape = LedgerlyTheme.shapes.small,
                    color = LedgerlyTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = if (limit.isManualLimit) "Manual" else "From your average",
                        style = LedgerlyTheme.typography.labelMedium,
                        color = LedgerlyTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (!limit.isReady) {
                Text(
                    text = "Ledgerly needs about 30 days of spending to learn your average. " +
                        "Keep tracking and your limit will appear here.",
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            } else {
                AmountText(
                    amountPaise = limit.limitPaise,
                    style = LedgerlyTheme.typography.displayMedium
                )

                Text(
                    text = "Normal month ${formatIndianRupees(limit.baselineMonthlyPaise)} • " +
                        "${limit.cutPercent}% cut",
                    style = LedgerlyTheme.typography.labelMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )

                val statusColor = when (limit.status) {
                    BudgetStatus.RED -> LedgerlyTheme.colorScheme.error
                    BudgetStatus.AMBER -> LedgerlyTheme.colors.warning
                    BudgetStatus.GREEN -> LedgerlyTheme.colorScheme.primary
                }

                LinearProgressIndicator(
                    progress = { (limit.percentUsed / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = statusColor,
                    trackColor = LedgerlyTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Spent ${formatIndianRupees(limit.spentPaise)}",
                        style = LedgerlyTheme.typography.labelMedium,
                        color = LedgerlyTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${limit.percentUsed.toInt()}% of limit",
                        style = LedgerlyTheme.typography.labelMedium,
                        color = statusColor
                    )
                }

                HorizontalDivider(
                    color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                ) {
                    LimitStat(
                        label = "Today",
                        valuePaise = limit.todaySpentPaise,
                        caption = "of ${formatIndianRupees(limit.dailyAllowancePaise)}",
                        valueColor = if (limit.isTodayOverAllowance) {
                            LedgerlyTheme.colorScheme.error
                        } else {
                            LedgerlyTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f)
                    )
                    LimitStat(
                        label = "Safe to spend",
                        valuePaise = limit.safeToSpendPerDayPaise,
                        caption = "per day left",
                        valueColor = LedgerlyTheme.colors.credit,
                        modifier = Modifier.weight(1f)
                    )
                }

                TextButton(
                    onClick = onSeeTips,
                    modifier = Modifier.testTag("spend_limit_see_tips")
                ) {
                    Text(
                        text = "Saving tips",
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
        }
    }
}

@Composable
private fun LimitStat(
    label: String,
    valuePaise: Long,
    caption: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
    ) {
        Text(
            text = label,
            style = LedgerlyTheme.typography.labelMedium,
            color = LedgerlyTheme.colorScheme.onSurfaceVariant
        )
        AmountText(
            amountPaise = valuePaise,
            color = valueColor,
            style = LedgerlyTheme.typography.titleMedium
        )
        Text(
            text = caption,
            style = LedgerlyTheme.typography.labelMedium,
            color = LedgerlyTheme.colorScheme.onSurfaceVariant
        )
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

@Preview(name = "SpendLimitCard Light", showBackground = true)
@Composable
private fun SpendLimitCardLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        SpendLimitCard(limit = previewLimit, onSeeTips = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(name = "SpendLimitCard Dark", showBackground = true)
@Composable
private fun SpendLimitCardDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        SpendLimitCard(limit = previewLimit, onSeeTips = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(name = "SpendLimitCard Not ready", showBackground = true)
@Composable
private fun SpendLimitCardNotReadyPreview() {
    LedgerlyTheme(darkTheme = false) {
        SpendLimitCard(
            limit = SpendLimit.NotReady,
            onSeeTips = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
