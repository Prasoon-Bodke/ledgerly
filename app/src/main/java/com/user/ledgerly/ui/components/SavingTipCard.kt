package com.user.ledgerly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.user.ledgerly.domain.model.SavingTip
import com.user.ledgerly.domain.model.SavingTipSeverity
import com.user.ledgerly.domain.model.SavingTipType
import com.user.ledgerly.ui.theme.LedgerlySpacing
import com.user.ledgerly.ui.theme.LedgerlyTheme

/**
 * One saving tip. The action is a small text button inside a clickable card.
 */
@Composable
fun SavingTipCard(
    tip: SavingTip,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isWarning = tip.severity == SavingTipSeverity.WARNING
    val iconContainer = if (isWarning) {
        LedgerlyTheme.colors.warningContainer
    } else {
        LedgerlyTheme.colorScheme.secondaryContainer
    }
    val iconTint = if (isWarning) {
        LedgerlyTheme.colors.onWarningContainer
    } else {
        LedgerlyTheme.colorScheme.onSecondaryContainer
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(LedgerlyTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("saving_tip_card_${tip.id}"),
        shape = LedgerlyTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = LedgerlyTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LedgerlySpacing.cardPadding),
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isWarning) Icons.Outlined.Notifications else Icons.Outlined.Info,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
            ) {
                Text(
                    text = tip.title,
                    style = LedgerlyTheme.typography.titleMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
                Text(
                    text = tip.description,
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
                tip.potentialSavingPaise?.takeIf { it > 0L }?.let { saving ->
                    Text(
                        text = "Keep up to ${formatIndianRupees(saving)}",
                        style = LedgerlyTheme.typography.labelLarge.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = LedgerlyTheme.colors.credit
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tip.actionLabel,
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

@Preview(name = "SavingTipCard Light", showBackground = true)
@Composable
private fun SavingTipCardLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        SavingTipCard(
            tip = SavingTip(
                id = "preview",
                type = SavingTipType.CATEGORY_JUMP,
                severity = SavingTipSeverity.WARNING,
                title = "Food & Dining is up 42%",
                description = "You spent ₹4,200 on Food & Dining this month. A normal month is ₹2,950.",
                actionLabel = "View Food & Dining",
                potentialSavingPaise = 125_000L
            ),
            onClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(name = "SavingTipCard Dark", showBackground = true)
@Composable
private fun SavingTipCardDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        SavingTipCard(
            tip = SavingTip(
                id = "preview",
                type = SavingTipType.SMALL_SPENDS,
                title = "Small payments add up",
                description = "14 payments under ₹100 made ₹960 this month.",
                actionLabel = "Review small spends",
                potentialSavingPaise = 24_000L
            ),
            onClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
