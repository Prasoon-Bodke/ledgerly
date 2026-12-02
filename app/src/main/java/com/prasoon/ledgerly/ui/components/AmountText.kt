package com.prasoon.ledgerly.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme
import kotlin.math.abs

/**
 * Formats [amountPaise] using the Indian numbering system (e.g. 1,23,456)
 * with `₹` prefix and tabular numerals (`tnum`).
 *
 * @param amountPaise Monetary value in paise (1 INR = 100 paise).
 * @param isExpense `true` for debit (`−₹`, error color), `false` for credit (`+₹`, credit color),
 *   or `null` for neutral amounts (`₹`, `onSurface` color).
 * @param showPaiseWhenZero If `false`, omits `.00` when paise is zero.
 */
@Composable
fun AmountText(
    amountPaise: Long,
    modifier: Modifier = Modifier,
    isExpense: Boolean? = null,
    style: TextStyle = LedgerlyTheme.typography.titleMedium,
    color: Color? = null,
    showPaiseWhenZero: Boolean = false
) {
    val resolvedColor = color ?: when (isExpense) {
        true -> LedgerlyTheme.colorScheme.error
        false -> LedgerlyTheme.colors.credit
        null -> if (amountPaise < 0) LedgerlyTheme.colorScheme.error else LedgerlyTheme.colorScheme.onSurface
    }

    val formatted = formatIndianRupees(
        amountPaise = amountPaise,
        isExpense = isExpense,
        showPaiseWhenZero = showPaiseWhenZero
    )

    Text(
        text = formatted,
        modifier = modifier,
        color = resolvedColor,
        style = style.copy(fontFeatureSettings = "tnum"),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

fun formatIndianRupees(
    amountPaise: Long,
    isExpense: Boolean? = null,
    showPaiseWhenZero: Boolean = false
): String {
    val absPaise = abs(amountPaise)
    val rupees = absPaise / 100
    val paise = (absPaise % 100).toInt()

    val groupedRupees = formatIndianGrouping(rupees)
    val decimalPart = if (paise != 0 || showPaiseWhenZero) {
        ".${paise.toString().padStart(2, '0')}"
    } else {
        ""
    }

    val prefix = when (isExpense) {
        true -> "−₹"
        false -> "+₹"
        null -> if (amountPaise < 0) "−₹" else "₹"
    }

    return "$prefix$groupedRupees$decimalPart"
}

private fun formatIndianGrouping(number: Long): String {
    val digits = number.toString()
    if (digits.length <= 3) return digits

    val lastThree = digits.takeLast(3)
    val remaining = digits.dropLast(3)
    val groupedRemaining = remaining.reversed()
        .chunked(2)
        .joinToString(",")
        .reversed()

    return "$groupedRemaining,$lastThree"
}

@Preview(name = "AmountText Light", showBackground = true)
@Composable
private fun AmountTextLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AmountText(amountPaise = 12345600L, style = LedgerlyTheme.typography.displayMedium)
                AmountText(amountPaise = 124000L, isExpense = true)
                AmountText(amountPaise = 4285050L, isExpense = false)
            }
        }
    }
}

@Preview(name = "AmountText Dark", showBackground = true)
@Composable
private fun AmountTextDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AmountText(amountPaise = 12345600L, style = LedgerlyTheme.typography.displayMedium)
                AmountText(amountPaise = 124000L, isExpense = true)
                AmountText(amountPaise = 4285050L, isExpense = false)
            }
        }
    }
}
