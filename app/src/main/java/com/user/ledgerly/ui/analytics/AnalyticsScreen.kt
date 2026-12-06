package com.user.ledgerly.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.user.ledgerly.domain.model.Insight
import com.user.ledgerly.domain.model.InsightSeverity
import com.user.ledgerly.domain.model.InsightType
import com.user.ledgerly.ui.components.AmountText
import com.user.ledgerly.ui.components.EmptyState
import com.user.ledgerly.ui.components.formatIndianRupees
import com.user.ledgerly.ui.theme.LedgerlySpacing
import com.user.ledgerly.ui.theme.LedgerlyTheme

@Composable
fun AnalyticsRoute(
    modifier: Modifier = Modifier,
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AnalyticsScreen(
        uiState = uiState,
        onTabSelected = viewModel::onTabSelected,
        modifier = modifier
    )
}

@Composable
fun AnalyticsScreen(
    uiState: AnalyticsUiState,
    onTabSelected: (AnalyticsTab) -> Unit = {},
    modifier: Modifier = Modifier
) {
    when (uiState) {
        AnalyticsUiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
            }
        }

        AnalyticsUiState.Empty -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    title = "No analytics yet",
                    description = "Spending trends, charts, and insights will appear once you have transactions."
                )
            }
        }

        is AnalyticsUiState.Error -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    title = "Could not load analytics",
                    description = uiState.message
                )
            }
        }

        is AnalyticsUiState.Content -> {
            val isDark = isSystemInDarkTheme()
            val cardColor = if (isDark) {
                LedgerlyTheme.colorScheme.surfaceContainer
            } else {
                LedgerlyTheme.colorScheme.surfaceContainerLowest
            }
            val tabContainerColor = if (isDark) {
                LedgerlyTheme.colorScheme.surfaceContainerHigh
            } else {
                LedgerlyTheme.colorScheme.surfaceContainerLow
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = LedgerlySpacing.pageMargin,
                    end = LedgerlySpacing.pageMargin,
                    top = LedgerlySpacing.gutterMd,
                    bottom = 88.dp
                ),
                verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
            ) {
                // Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Analytics",
                                style = LedgerlyTheme.typography.headlineMedium,
                                color = LedgerlyTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Spending breakdown",
                                style = LedgerlyTheme.typography.labelMedium,
                                color = LedgerlyTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = LedgerlyTheme.shapes.small,
                            color = tabContainerColor
                        ) {
                            Text(
                                text = uiState.periodLabel,
                                style = LedgerlyTheme.typography.labelMedium,
                                color = LedgerlyTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Category / Merchant / Payment app tabs
                item {
                    AnalyticsTabBar(
                        selectedTab = uiState.selectedTab,
                        containerColor = tabContainerColor,
                        onTabSelected = onTabSelected
                    )
                }

                // Donut chart + legend
                item {
                    DonutBreakdownCard(
                        title = uiState.breakdownTitle,
                        periodLabel = uiState.periodLabel,
                        totalPaise = uiState.totalPaise,
                        slices = uiState.slices,
                        cardColor = cardColor
                    )
                }

                // 6-month bar chart
                if (uiState.sixMonthBars.isNotEmpty()) {
                    item {
                        SixMonthBarChartCard(
                            bars = uiState.sixMonthBars,
                            averagePaise = uiState.sixMonthAveragePaise,
                            cardColor = cardColor
                        )
                    }
                }

                // Insights
                if (uiState.insights.isNotEmpty()) {
                    item {
                        Text(
                            text = "Insights",
                            style = LedgerlyTheme.typography.titleLarge,
                            color = LedgerlyTheme.colorScheme.onSurface
                        )
                    }
                    items(uiState.insights, key = { it.id }) { insight ->
                        InsightCard(
                            insight = insight,
                            cardColor = cardColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsTabBar(
    selectedTab: AnalyticsTab,
    containerColor: Color,
    onTabSelected: (AnalyticsTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LedgerlyTheme.shapes.large)
            .background(containerColor)
            .padding(LedgerlySpacing.gutterXs),
        horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
    ) {
        AnalyticsTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val bg = if (selected) LedgerlyTheme.colorScheme.secondaryContainer else Color.Transparent
            val fg = if (selected) {
                LedgerlyTheme.colorScheme.onSecondaryContainer
            } else {
                LedgerlyTheme.colorScheme.onSurfaceVariant
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg)
                    .clickable { onTabSelected(tab) }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab.label,
                    style = LedgerlyTheme.typography.labelMedium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DonutBreakdownCard(
    title: String,
    periodLabel: String,
    totalPaise: Long,
    slices: List<AnalyticsSlice>,
    cardColor: Color
) {
    val chartDescription = remember(title, totalPaise, slices) {
        if (slices.isEmpty()) {
            "$title: no spending data"
        } else {
            val details = slices.joinToString(", ") {
                "${it.label} ${it.percentage}% (${formatIndianRupees(it.amountPaise)})"
            }
            "$title total ${formatIndianRupees(totalPaise)}. Breakdown: $details"
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LedgerlyTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LedgerlySpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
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
                Text(
                    text = periodLabel,
                    style = LedgerlyTheme.typography.labelMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            }

            if (slices.isEmpty()) {
                Text(
                    text = "No spending recorded for this breakdown.",
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val trackColor = LedgerlyTheme.colorScheme.surfaceContainerHighest
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = LedgerlySpacing.gutterXs),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(168.dp)
                            .semantics { contentDescription = chartDescription }
                    ) {
                        val strokeWidth = 24.dp.toPx()
                        val total = slices.sumOf { it.amountPaise }.coerceAtLeast(1L)
                        var startAngle = -90f
                        val gapAngle = if (slices.size > 1) 2.5f else 0f

                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth)
                        )

                        slices.forEach { slice ->
                            val rawSweep = (slice.amountPaise.toFloat() / total.toFloat()) * 360f
                            val sweep = (rawSweep - gapAngle).coerceAtLeast(1f)
                            drawArc(
                                color = Color(slice.colorArgb),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            startAngle += rawSweep
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Total",
                            style = LedgerlyTheme.typography.labelMedium,
                            color = LedgerlyTheme.colorScheme.onSurfaceVariant
                        )
                        AmountText(
                            amountPaise = totalPaise,
                            style = LedgerlyTheme.typography.titleLarge
                        )
                    }
                }

                HorizontalDivider(
                    color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )

                Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)) {
                    slices.forEach { slice ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(slice.colorArgb))
                                )
                                Text(
                                    text = slice.label,
                                    style = LedgerlyTheme.typography.bodyMedium,
                                    color = LedgerlyTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                            ) {
                                Text(
                                    text = "${slice.percentage}%",
                                    style = LedgerlyTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                                )
                                AmountText(
                                    amountPaise = slice.amountPaise,
                                    style = LedgerlyTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SixMonthBarChartCard(
    bars: List<MonthlyBarItem>,
    averagePaise: Long,
    cardColor: Color
) {
    val maxAmount = bars.maxOfOrNull { it.amountPaise }?.coerceAtLeast(1L) ?: 1L
    val chartDescription = remember(bars, averagePaise) {
        val barList = bars.joinToString(", ") {
            "${it.monthLabel} ${formatIndianRupees(it.amountPaise)}"
        }
        "Last 6 months spending bar chart. Average ${formatIndianRupees(averagePaise)}. Monthly totals: $barList"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LedgerlyTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LedgerlySpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Last 6 months",
                    style = LedgerlyTheme.typography.titleMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
                Text(
                    text = "Avg ${formatIndianRupees(averagePaise)}",
                    style = LedgerlyTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .semantics { contentDescription = chartDescription },
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm),
                verticalAlignment = Alignment.Bottom
            ) {
                bars.forEach { item ->
                    val fraction = (item.amountPaise.toFloat() / maxAmount.toFloat())
                        .coerceIn(0.06f, 1f)
                    val barColor = if (item.isCurrentMonth) {
                        LedgerlyTheme.colorScheme.primary
                    } else {
                        LedgerlyTheme.colorScheme.secondaryContainer
                    }
                    val labelColor = if (item.isCurrentMonth) {
                        LedgerlyTheme.colorScheme.primary
                    } else {
                        LedgerlyTheme.colorScheme.onSurfaceVariant
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = formatCompactRupees(item.amountPaise),
                            style = LedgerlyTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .fillMaxHeight(fraction)
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .background(barColor)
                            )
                        }
                        Text(
                            text = item.monthLabel,
                            style = LedgerlyTheme.typography.labelMedium,
                            color = labelColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightCard(
    insight: Insight,
    cardColor: Color
) {
    val isAlert = insight.severity == InsightSeverity.WARNING ||
        insight.severity == InsightSeverity.CRITICAL
    val badgeBg = if (isAlert) {
        LedgerlyTheme.colors.warningContainer
    } else {
        LedgerlyTheme.colorScheme.secondaryContainer
    }
    val badgeFg = if (isAlert) {
        LedgerlyTheme.colors.onWarningContainer
    } else {
        LedgerlyTheme.colorScheme.onSecondaryContainer
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LedgerlyTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LedgerlySpacing.cardPadding),
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isAlert) Icons.Outlined.Notifications else Icons.Outlined.Info,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = insight.title,
                    style = LedgerlyTheme.typography.titleMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
                Text(
                    text = insight.description,
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatCompactRupees(paise: Long): String {
    val rupees = paise / 100L
    return when {
        rupees >= 100_000L -> "${rupees / 100_000L}L"
        rupees >= 1_000L -> "${rupees / 1_000L}k"
        else -> "₹$rupees"
    }
}

private val previewAnalyticsState = AnalyticsUiState.Content(
    periodLabel = "Dec 2026",
    selectedTab = AnalyticsTab.CATEGORY,
    breakdownTitle = "Spending by category",
    totalPaise = 1845000L,
    slices = listOf(
        AnalyticsSlice("Food", 627000L, 34, 0xFF005C55L),
        AnalyticsSlice("Shopping", 443000L, 24, 0xFF7F4025L),
        AnalyticsSlice("Bills", 369000L, 20, 0xFF904D00L),
        AnalyticsSlice("Transport", 240000L, 13, 0xFF466460L),
        AnalyticsSlice("Other", 166000L, 9, 0xFF6E7977L)
    ),
    sixMonthBars = listOf(
        MonthlyBarItem("Jul", 1700000L, false),
        MonthlyBarItem("Aug", 1950000L, false),
        MonthlyBarItem("Sep", 2100000L, false),
        MonthlyBarItem("Oct", 1820000L, false),
        MonthlyBarItem("Nov", 2480000L, false),
        MonthlyBarItem("Dec", 1845000L, true)
    ),
    sixMonthAveragePaise = 1982500L,
    insights = listOf(
        Insight(
            id = "ins-1",
            type = InsightType.SPENDING_SPIKE,
            severity = InsightSeverity.WARNING,
            title = "You spend 30% more on weekends",
            description = "Avg ₹940/day vs ₹720 on weekdays."
        ),
        Insight(
            id = "ins-2",
            type = InsightType.CATEGORY_TREND,
            severity = InsightSeverity.INFO,
            title = "Top merchant: Swiggy",
            description = "₹3,100 across 11 payments."
        )
    )
)

@Preview(name = "AnalyticsScreen Light", showBackground = true)
@Composable
private fun AnalyticsScreenLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            AnalyticsScreen(uiState = previewAnalyticsState)
        }
    }
}

@Preview(name = "AnalyticsScreen Dark", showBackground = true)
@Composable
private fun AnalyticsScreenDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            AnalyticsScreen(uiState = previewAnalyticsState)
        }
    }
}
