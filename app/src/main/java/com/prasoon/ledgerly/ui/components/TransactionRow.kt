package com.prasoon.ledgerly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.prasoon.ledgerly.domain.model.Transaction
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Two-line transaction row matching Stitch `list-two-line` component.
 */
@Composable
fun TransactionRow(
    transaction: Transaction,
    modifier: Modifier = Modifier,
    categoryName: String? = null,
    categoryIcon: String? = null,
    categoryColor: Color? = null,
    showSourceTag: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val merchantName = if (transaction.isExpense) {
        transaction.receiverName
            ?: transaction.receiverVpa
            ?: transaction.merchantClean
            ?: transaction.merchantRaw
            ?: "Unknown merchant"
    } else {
        transaction.senderName
            ?: transaction.senderVpa
            ?: transaction.merchantClean
            ?: transaction.merchantRaw
            ?: "Unknown sender"
    }

    val appOrBank = transaction.paymentApp?.takeIf { it.isNotBlank() }
        ?: transaction.bankName?.takeIf { it.isNotBlank() }

    val metadataParts = buildList {
        if (!showSourceTag && !categoryName.isNullOrBlank()) add(categoryName)
        if (appOrBank != null) add(appOrBank)
        add(formatShortTime(transaction.timestamp))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = LedgerlySpacing.cardPadding, vertical = LedgerlySpacing.gutterMd),
        horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIcon(
            iconName = categoryIcon,
            categoryColor = categoryColor
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = merchantName,
                style = LedgerlyTheme.typography.titleMedium,
                color = LedgerlyTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (showSourceTag) {
                    SourceTagBadge(source = transaction.source)
                }
                Text(
                    text = metadataParts.joinToString(" • "),
                    style = LedgerlyTheme.typography.labelMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        AmountText(
            amountPaise = transaction.amountPaise,
            isExpense = transaction.isExpense,
            style = LedgerlyTheme.typography.titleMedium
        )
    }
}

@Composable
fun SourceTagBadge(
    source: String,
    modifier: Modifier = Modifier
) {
    val label = formatSourceLabel(source)
    val isSms = source.equals("SMS", ignoreCase = true)
    val bgColor = when {
        isSms -> LedgerlyTheme.colorScheme.secondaryContainer
        isSystemInDarkTheme() -> LedgerlyTheme.colorScheme.surfaceContainerHigh
        else -> LedgerlyTheme.colorScheme.surfaceContainer
    }
    val textColor = if (isSms) {
        LedgerlyTheme.colorScheme.onSecondaryContainer
    } else {
        LedgerlyTheme.colorScheme.onSurfaceVariant
    }

    Text(
        text = label,
        style = LedgerlyTheme.typography.labelSmall,
        color = textColor,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

fun formatSourceLabel(source: String): String {
    return when (source.uppercase(Locale.getDefault())) {
        "SMS" -> "SMS"
        "NOTIFICATION" -> "Notification"
        "MANUAL" -> "Manual"
        "CSV" -> "CSV"
        else -> source.lowercase(Locale.getDefault())
            .replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
}

private fun formatShortTime(timestamp: Long): String {
    val formatter = SimpleDateFormat("hh:mm a", Locale.getDefault())
    return formatter.format(Date(timestamp))
}

@Preview(name = "TransactionRow Light", showBackground = true)
@Composable
private fun TransactionRowLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.surfaceContainerLowest) {
            Column {
                TransactionRow(
                    transaction = Transaction(
                        id = 1,
                        upiRef = "UPI123456",
                        amountPaise = 124000L,
                        receiverName = "BigBasket",
                        bankName = "GPay",
                        isExpense = true
                    ),
                    categoryName = "Groceries",
                    categoryIcon = "shopping_bag",
                    onClick = {}
                )
                TransactionRow(
                    transaction = Transaction(
                        id = 2,
                        upiRef = "UPI654321",
                        amountPaise = 4285000L,
                        senderName = "Acme Technologies",
                        bankName = "HDFC",
                        isExpense = false
                    ),
                    categoryName = "Income",
                    categoryIcon = "account",
                    onClick = {}
                )
            }
        }
    }
}

@Preview(name = "TransactionRow Dark", showBackground = true)
@Composable
private fun TransactionRowDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.surfaceContainer) {
            Column {
                TransactionRow(
                    transaction = Transaction(
                        id = 1,
                        upiRef = "UPI123456",
                        amountPaise = 124000L,
                        receiverName = "BigBasket",
                        bankName = "GPay",
                        isExpense = true
                    ),
                    categoryName = "Groceries",
                    categoryIcon = "shopping_bag",
                    onClick = {}
                )
                TransactionRow(
                    transaction = Transaction(
                        id = 2,
                        upiRef = "UPI654321",
                        amountPaise = 4285000L,
                        senderName = "Acme Technologies",
                        bankName = "HDFC",
                        isExpense = false
                    ),
                    categoryName = "Income",
                    categoryIcon = "account",
                    onClick = {}
                )
            }
        }
    }
}
