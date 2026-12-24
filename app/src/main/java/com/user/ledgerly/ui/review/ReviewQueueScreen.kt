package com.user.ledgerly.ui.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.user.ledgerly.domain.model.ReviewItem
import com.user.ledgerly.ui.components.AmountText
import com.user.ledgerly.ui.components.EmptyState
import com.user.ledgerly.ui.theme.LedgerlySpacing
import com.user.ledgerly.ui.theme.LedgerlyTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val IST_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
private val TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH).withZone(IST_ZONE)
private val DATE_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH).withZone(IST_ZONE)

@Composable
fun ReviewQueueRoute(
    onNavigateBack: () -> Unit,
    onEditReviewItem: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReviewQueueViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val event by viewModel.event.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(event) {
        when (val current = event) {
            is ReviewQueueEvent.Approved -> {
                snackbarHostState.showSnackbar("Approved ${current.merchant}")
                viewModel.onEventConsumed()
            }
            is ReviewQueueEvent.Ignored -> {
                val result = snackbarHostState.showSnackbar(
                    message = "Ignored ${current.merchant}",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.onUndoIgnore()
                }
                viewModel.onEventConsumed()
            }
            is ReviewQueueEvent.Restored -> {
                snackbarHostState.showSnackbar("Restored ${current.merchant}")
                viewModel.onEventConsumed()
            }
            is ReviewQueueEvent.ActionError -> {
                snackbarHostState.showSnackbar(current.message)
                viewModel.onEventConsumed()
            }
            null -> Unit
        }
    }

    ReviewQueueScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onApprove = viewModel::onApprove,
        onEdit = { item -> onEditReviewItem(item.id) },
        onIgnore = viewModel::onIgnore,
        modifier = modifier
    )
}

@Composable
fun ReviewQueueScreen(
    uiState: ReviewQueueUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onNavigateBack: () -> Unit = {},
    onApprove: (ReviewItem) -> Unit = {},
    onEdit: (ReviewItem) -> Unit = {},
    onIgnore: (ReviewItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val cardColor = if (isDark) {
        LedgerlyTheme.colorScheme.surfaceContainer
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLowest
    }
    val iconButtonBg = if (isDark) {
        LedgerlyTheme.colorScheme.surfaceContainerHigh
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLow
    }

    val pendingCount = (uiState as? ReviewQueueUiState.Content)?.items?.size ?: 0

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LedgerlyTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LedgerlySpacing.pageMargin, vertical = LedgerlySpacing.gutterMd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(LedgerlySpacing.minTouchTarget)
                        .clip(CircleShape)
                        .background(iconButtonBg)
                        .testTag("review_queue_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = LedgerlyTheme.colorScheme.onSurface
                    )
                }

                Column {
                    Text(
                        text = "Review queue",
                        style = LedgerlyTheme.typography.titleLarge,
                        color = LedgerlyTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState is ReviewQueueUiState.Content || uiState is ReviewQueueUiState.Empty) {
                        Text(
                            text = "$pendingCount pending",
                            style = LedgerlyTheme.typography.labelMedium,
                            color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("review_queue_pending_count")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        when (uiState) {
            ReviewQueueUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
                }
            }

            is ReviewQueueUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Could not load review queue",
                        description = uiState.message
                    )
                }
            }

            ReviewQueueUiState.Empty -> {
                ReviewQueueEmptyState(
                    onBack = onNavigateBack,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }

            is ReviewQueueUiState.Content -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        horizontal = LedgerlySpacing.pageMargin,
                        vertical = LedgerlySpacing.gutterXs
                    ),
                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                ) {
                    item {
                        Surface(
                            color = LedgerlyTheme.colors.warningContainer,
                            shape = LedgerlyTheme.shapes.large,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = LedgerlySpacing.gutterXs)
                        ) {
                            Row(
                                modifier = Modifier.padding(LedgerlySpacing.cardPadding),
                                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MarkEmailUnread,
                                    contentDescription = null,
                                    tint = LedgerlyTheme.colors.onWarningContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "These email receipts had unclear merchant names. Confirm or edit before adding them to your ledger.",
                                    style = LedgerlyTheme.typography.bodyMedium,
                                    color = LedgerlyTheme.colors.onWarningContainer
                                )
                            }
                        }
                    }

                    items(items = uiState.items, key = { it.id }) { item ->
                        ReviewQueueCard(
                            item = item,
                            cardColor = cardColor,
                            outlinedButtonBg = iconButtonBg,
                            onApprove = { onApprove(item) },
                            onEdit = { onEdit(item) },
                            onIgnore = { onIgnore(item) }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(LedgerlySpacing.gutterMd))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewQueueCard(
    item: ReviewItem,
    cardColor: Color,
    outlinedButtonBg: Color,
    onApprove: () -> Unit,
    onEdit: () -> Unit,
    onIgnore: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_card_${item.id}"),
        shape = LedgerlyTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(LedgerlySpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                    ) {
                        Text(
                            text = item.displayMerchant,
                            style = LedgerlyTheme.typography.titleMedium,
                            color = LedgerlyTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        SourceTag(source = item.source)
                    }
                    Text(
                        text = formatReviewTimestampIst(item.timestamp),
                        style = LedgerlyTheme.typography.bodyMedium,
                        color = LedgerlyTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.size(LedgerlySpacing.gutterSm))

                AmountText(
                    amountPaise = item.amountPaise,
                    isExpense = item.isExpense,
                    style = LedgerlyTheme.typography.titleMedium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                Button(
                    onClick = onApprove,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LedgerlyTheme.colorScheme.primary,
                        contentColor = LedgerlyTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("review_approve_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "Approve",
                        style = LedgerlyTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onEdit,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, LedgerlyTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = outlinedButtonBg,
                        contentColor = LedgerlyTheme.colorScheme.onSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("review_edit_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = "Edit",
                        style = LedgerlyTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onIgnore,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LedgerlyTheme.colorScheme.errorContainer,
                        contentColor = LedgerlyTheme.colorScheme.onErrorContainer
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("review_ignore_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = "Ignore",
                        style = LedgerlyTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceTag(source: String) {
    val label = when {
        source.equals("EMAIL", ignoreCase = true) -> "Email"
        source.equals("SMS", ignoreCase = true) -> "SMS"
        else -> source.lowercase().replaceFirstChar { it.uppercase() }
    }
    Surface(
        color = LedgerlyTheme.colorScheme.secondaryContainer,
        shape = LedgerlyTheme.shapes.small
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Email,
                contentDescription = null,
                tint = LedgerlyTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = LedgerlyTheme.typography.labelSmall,
                color = LedgerlyTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun ReviewQueueEmptyState(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = LedgerlySpacing.gutterLg),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(112.dp)
                .clip(CircleShape)
                .background(LedgerlyTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.MarkEmailRead,
                contentDescription = null,
                tint = LedgerlyTheme.colorScheme.primary,
                modifier = Modifier.size(52.dp)
            )
        }
        Spacer(modifier = Modifier.height(LedgerlySpacing.gutterMd))
        Text(
            text = "Nothing to review",
            style = LedgerlyTheme.typography.titleLarge,
            color = LedgerlyTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(LedgerlySpacing.gutterXs))
        Text(
            text = "All email transactions have been checked and added to your ledger.",
            style = LedgerlyTheme.typography.bodyMedium,
            color = LedgerlyTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(LedgerlySpacing.gutterMd))
        Button(
            onClick = onBack,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = LedgerlyTheme.colorScheme.primary,
                contentColor = LedgerlyTheme.colorScheme.onPrimary
            ),
            contentPadding = PaddingValues(horizontal = LedgerlySpacing.gutterLg, vertical = 10.dp),
            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
        ) {
            Text(
                text = "Back to transactions",
                style = LedgerlyTheme.typography.labelLarge
            )
        }
    }
}

private fun formatReviewTimestampIst(timestampMillis: Long): String {
    val instant = Instant.ofEpochMilli(timestampMillis)
    val itemDate = instant.atZone(IST_ZONE).toLocalDate()
    val today = LocalDate.now(IST_ZONE)
    return when (itemDate) {
        today -> "Today, ${TIME_FORMATTER.format(instant)}"
        today.minusDays(1) -> "Yesterday, ${TIME_FORMATTER.format(instant)}"
        else -> DATE_TIME_FORMATTER.format(instant)
    }
}

private val previewItems = listOf(
    ReviewItem(
        id = 1L,
        merchantRaw = "RAZORPAY*BLINKIT",
        amountPaise = 64800L,
        isExpense = true,
        timestamp = System.currentTimeMillis() - 7_200_000L,
        source = "EMAIL"
    ),
    ReviewItem(
        id = 2L,
        merchantRaw = "UPI-PAYTMQR2810",
        amountPaise = 19000L,
        isExpense = true,
        timestamp = System.currentTimeMillis() - 86_400_000L,
        source = "EMAIL"
    ),
    ReviewItem(
        id = 3L,
        merchantRaw = "ZOMATO*ORDER",
        amountPaise = 41500L,
        isExpense = true,
        timestamp = System.currentTimeMillis() - 259_200_000L,
        source = "EMAIL"
    )
)

@Preview(name = "Review Queue Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ReviewQueueLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        ReviewQueueScreen(uiState = ReviewQueueUiState.Content(previewItems))
    }
}

@Preview(name = "Review Queue Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ReviewQueueDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        ReviewQueueScreen(uiState = ReviewQueueUiState.Content(previewItems))
    }
}

@Preview(name = "Review Queue Empty", showBackground = true, widthDp = 390, heightDp = 640)
@Composable
private fun ReviewQueueEmptyPreview() {
    LedgerlyTheme(darkTheme = false) {
        ReviewQueueScreen(uiState = ReviewQueueUiState.Empty)
    }
}
