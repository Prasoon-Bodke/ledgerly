package com.user.ledgerly.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.user.ledgerly.ui.theme.LedgerlySpacing
import com.user.ledgerly.ui.theme.LedgerlyTheme

@Composable
fun MonthlyLimitCard(
    limitPaise: Long?,
    spentPaise: Long,
    warnThresholdPercent: Int = 80,
    onSetOrEditClick: () -> Unit,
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
            .testTag("monthly_limit_card"),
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
                    text = if (limitPaise == null) "Set a monthly limit" else "Monthly limit",
                    style = LedgerlyTheme.typography.titleMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = onSetOrEditClick,
                    modifier = Modifier.testTag(if (limitPaise == null) "btn_set_limit" else "btn_edit_limit")
                ) {
                    Text(
                        text = if (limitPaise == null) "Set limit" else "Edit",
                        style = LedgerlyTheme.typography.labelLarge,
                        color = LedgerlyTheme.colorScheme.primary
                    )
                }
            }

            if (limitPaise == null || limitPaise <= 0L) {
                Text(
                    text = "Track your monthly spending manually and get alerted at $warnThresholdPercent% and 100%.",
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val remainingPaise = limitPaise - spentPaise
                val percentUsed = (spentPaise.toFloat() / limitPaise.toFloat()) * 100f
                val progressColor = when {
                    percentUsed > 100f -> LedgerlyTheme.colorScheme.error
                    percentUsed >= warnThresholdPercent.toFloat() -> LedgerlyTheme.colors.warning
                    else -> LedgerlyTheme.colors.credit
                }

                AmountText(
                    amountPaise = limitPaise,
                    style = LedgerlyTheme.typography.displayMedium
                )

                LinearProgressIndicator(
                    progress = { (percentUsed / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .testTag("monthly_limit_progress"),
                    color = progressColor,
                    trackColor = LedgerlyTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Spent ${formatIndianRupees(spentPaise)}",
                        style = LedgerlyTheme.typography.labelMedium,
                        color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("monthly_limit_spent")
                    )
                    Text(
                        text = if (remainingPaise >= 0L) {
                            "Remaining ${formatIndianRupees(remainingPaise)} • ${percentUsed.toInt()}%"
                        } else {
                            "Over by ${formatIndianRupees(-remainingPaise)} (${percentUsed.toInt()}%)"
                        },
                        style = LedgerlyTheme.typography.labelMedium,
                        color = progressColor,
                        modifier = Modifier.testTag("monthly_limit_remaining")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyLimitBottomSheet(
    currentLimitPaise: Long?,
    monthLabel: String? = null,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit,
    onClear: () -> Unit
) {
    val initialText = currentLimitPaise
        ?.takeIf { it > 0L }
        ?.let { paise ->
            val rupees = paise / 100L
            val remPaise = paise % 100L
            if (remPaise == 0L) {
                rupees.toString()
            } else {
                "$rupees.${remPaise.toString().padStart(2, '0')}"
            }
        }
        .orEmpty()
    var inputText by remember(currentLimitPaise, monthLabel) { mutableStateOf(initialText) }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LedgerlySpacing.pageMargin, vertical = LedgerlySpacing.gutterMd),
            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
        ) {
            val titleText = when {
                monthLabel != null && currentLimitPaise == null -> "Set monthly budget • $monthLabel"
                monthLabel != null -> "Edit monthly budget • $monthLabel"
                currentLimitPaise == null -> "Set monthly limit"
                else -> "Edit monthly limit"
            }
            Text(
                text = titleText,
                style = LedgerlyTheme.typography.titleLarge,
                color = LedgerlyTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = inputText,
                onValueChange = { raw ->
                    val cleaned = raw.replace(",", "").filter { it.isDigit() || it == '.' }
                    val parts = cleaned.split('.')
                    val normalized = when {
                        parts.size == 1 -> parts[0].take(10)
                        parts.size >= 2 -> "${parts[0].take(10)}.${parts[1].take(2)}"
                        else -> cleaned
                    }
                    inputText = normalized
                    validationError = null
                },
                label = { Text("Monthly budget (₹)") },
                placeholder = { Text("10000") },
                isError = validationError != null,
                supportingText = validationError?.let { msg -> { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_monthly_limit")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentLimitPaise != null && currentLimitPaise > 0L) {
                    TextButton(
                        onClick = {
                            onClear()
                            onDismiss()
                        },
                        modifier = Modifier.testTag("btn_clear_limit")
                    ) {
                        Text(
                            text = "Clear limit",
                            color = LedgerlyTheme.colorScheme.error
                        )
                    }
                }
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val parsedPaise = parseInrInputToPaise(inputText)
                        if (parsedPaise == null || parsedPaise <= 0L) {
                            validationError = "Enter a valid budget greater than ₹0"
                        } else {
                            onSave(parsedPaise)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.testTag("btn_save_limit")
                ) {
                    Text("Save")
                }
            }
        }
    }
}

internal fun parseInrInputToPaise(input: String): Long? {
    val trimmed = input.trim().replace(",", "")
    if (trimmed.isEmpty()) return null
    val regex = Regex("^\\d{1,10}(\\.\\d{1,2})?$")
    if (!regex.matches(trimmed)) return null
    val parts = trimmed.split('.')
    val rupees = parts[0].toLongOrNull() ?: return null
    val paise = if (parts.size == 2) {
        parts[1].padEnd(2, '0').toLongOrNull() ?: return null
    } else {
        0L
    }
    return rupees * 100L + paise
}

@Composable
fun NotificationsOffBanner(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("banner_notifications_off"),
        shape = LedgerlyTheme.shapes.medium,
        color = LedgerlyTheme.colors.warningContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LedgerlySpacing.cardPadding, vertical = LedgerlySpacing.gutterSm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Notifications are off, you will not get budget alerts",
                style = LedgerlyTheme.typography.bodySmall,
                color = LedgerlyTheme.colors.onWarningContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("btn_open_notification_settings")
            ) {
                Text(
                    text = "Open settings",
                    style = LedgerlyTheme.typography.labelLarge,
                    color = LedgerlyTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun NotificationExplainerDialog(
    onAllow: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enable budget alerts") },
        text = { Text("Ledgerly will notify you when you reach your limit.") },
        confirmButton = {
            Button(onClick = onAllow) { Text("Allow") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Not now") }
        }
    )
}

fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }
}

fun formatIndianRupeesNumber(number: Long): String {
    val digits = number.toString()
    if (digits.length <= 3) return digits
    val lastThree = digits.takeLast(3)
    val remaining = digits.dropLast(3)
    val grouped = remaining.reversed().chunked(2).joinToString(",").reversed()
    return "$grouped,$lastThree"
}

@Preview(name = "MonthlyLimitCard Unset", showBackground = true)
@Composable
private fun MonthlyLimitCardUnsetPreview() {
    LedgerlyTheme(darkTheme = false) {
        MonthlyLimitCard(
            limitPaise = null,
            spentPaise = 400_000L,
            onSetOrEditClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(name = "MonthlyLimitCard Set", showBackground = true)
@Composable
private fun MonthlyLimitCardSetPreview() {
    LedgerlyTheme(darkTheme = false) {
        MonthlyLimitCard(
            limitPaise = 1_000_000L,
            spentPaise = 850_000L,
            warnThresholdPercent = 80,
            onSetOrEditClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
