package com.user.ledgerly.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.user.ledgerly.domain.model.CategoryTotal
import com.user.ledgerly.domain.model.Insight
import com.user.ledgerly.domain.model.InsightSeverity
import com.user.ledgerly.domain.model.InsightType
import com.user.ledgerly.domain.model.MonthSummary
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.usecase.BudgetSummary
import com.user.ledgerly.domain.usecase.GetAnalyticsSummary
import com.user.ledgerly.domain.usecase.MonthToDateSummary
import com.user.ledgerly.domain.usecase.PaymentAppTotal
import com.user.ledgerly.domain.usecase.SixMonthTotals
import com.user.ledgerly.domain.usecase.TopMerchant
import com.user.ledgerly.domain.usecase.WeeklyBreakdown
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

enum class AnalyticsTab(val label: String) {
    CATEGORY("Category"),
    MERCHANT("Merchant"),
    PAYMENT_APP("Payment app")
}

data class AnalyticsSlice(
    val label: String,
    val amountPaise: Long,
    val percentage: Int,
    val colorArgb: Long
)

data class MonthlyBarItem(
    val monthLabel: String,
    val amountPaise: Long,
    val isCurrentMonth: Boolean
)

sealed interface AnalyticsUiState {
    data object Loading : AnalyticsUiState
    data object Empty : AnalyticsUiState
    data class Error(val message: String) : AnalyticsUiState
    data class Content(
        val periodLabel: String,
        val selectedTab: AnalyticsTab,
        val breakdownTitle: String,
        val totalPaise: Long,
        val slices: List<AnalyticsSlice>,
        val sixMonthBars: List<MonthlyBarItem>,
        val sixMonthAveragePaise: Long,
        val insights: List<Insight>
    ) : AnalyticsUiState
}

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    getAnalyticsSummary: GetAnalyticsSummary
) : ViewModel() {

    private val selectedTab = MutableStateFlow(AnalyticsTab.CATEGORY)

    private val breakdownDataFlow = combine(
        getAnalyticsSummary.invokeMonthToDate(),
        getAnalyticsSummary.invokeSixMonthTotals(),
        getAnalyticsSummary.invokeCategoryTotals(),
        getAnalyticsSummary.invokeBudgetRemaining(),
        getAnalyticsSummary.invokeTopMerchants(5),
        getAnalyticsSummary.invokePaymentAppTotals(),
        getAnalyticsSummary.invokeWeeklyBreakdown()
    ) { values ->
        AnalyticsDomainBundle(
            monthToDate = values[0] as MonthToDateSummary,
            sixMonthSummaries = (values[1] as SixMonthTotals).months,
            categoryTotals = (values[2] as List<*>).filterIsInstance<CategoryTotal>(),
            budgetSummary = values[3] as BudgetSummary,
            topMerchants = (values[4] as List<*>).filterIsInstance<TopMerchant>(),
            paymentAppTotals = (values[5] as List<*>).filterIsInstance<PaymentAppTotal>(),
            weeklyBreakdown = values[6] as WeeklyBreakdown
        )
    }

    val uiState: StateFlow<AnalyticsUiState> = combine(
        selectedTab,
        breakdownDataFlow
    ) { tab, data ->
        val hasAnyData = data.monthToDate.expensePaise > 0L ||
            data.categoryTotals.isNotEmpty() ||
            data.sixMonthSummaries.any { it.totalExpensePaise > 0L }

        if (!hasAnyData) {
            AnalyticsUiState.Empty
        } else {
            val (title, slices, totalPaise) = when (tab) {
                AnalyticsTab.CATEGORY -> {
                    val total = data.categoryTotals.sumOf { it.totalPaise }
                        .takeIf { it > 0L } ?: data.monthToDate.expensePaise
                    Triple(
                        "Spending by category",
                        buildCategorySlices(data.categoryTotals, total),
                        total
                    )
                }
                AnalyticsTab.MERCHANT -> {
                    val total = data.topMerchants.sumOf { it.totalPaise }
                    Triple(
                        "Spending by merchant",
                        buildMerchantSlices(data.topMerchants, total),
                        total
                    )
                }
                AnalyticsTab.PAYMENT_APP -> {
                    val total = data.paymentAppTotals.sumOf { it.totalPaise }
                    Triple(
                        "Spending by payment app",
                        buildAppSlices(data.paymentAppTotals, total),
                        total
                    )
                }
            }

            val bars = buildSixMonthBars(data.sixMonthSummaries)
            val nonZeroMonths = bars.filter { it.amountPaise > 0L }
            val avgPaise = if (nonZeroMonths.isNotEmpty()) {
                nonZeroMonths.sumOf { it.amountPaise } / nonZeroMonths.size
            } else {
                0L
            }

            AnalyticsUiState.Content(
                periodLabel = SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date()),
                selectedTab = tab,
                breakdownTitle = title,
                totalPaise = totalPaise,
                slices = slices,
                sixMonthBars = bars,
                sixMonthAveragePaise = avgPaise,
                insights = generateInsights(
                    budgetSummary = data.budgetSummary,
                    categoryTotals = data.categoryTotals,
                    topMerchants = data.topMerchants,
                    weeklyBreakdown = data.weeklyBreakdown
                )
            )
        }
    }
        .catch { throwable ->
            emit(AnalyticsUiState.Error(throwable.message ?: "Unable to load analytics"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AnalyticsUiState.Loading
        )

    fun onTabSelected(tab: AnalyticsTab) {
        selectedTab.value = tab
    }

    private fun buildCategorySlices(
        categories: List<CategoryTotal>,
        totalPaise: Long
    ): List<AnalyticsSlice> {
        return categories.mapIndexed { index, item ->
            val pct = if (totalPaise > 0L) ((item.totalPaise * 100) / totalPaise).toInt() else 0
            AnalyticsSlice(
                label = item.categoryName.substringBefore(" &"),
                amountPaise = item.totalPaise,
                percentage = pct,
                colorArgb = SLICE_PALETTE[index % SLICE_PALETTE.size]
            )
        }
    }

    private fun buildMerchantSlices(
        merchants: List<TopMerchant>,
        totalPaise: Long
    ): List<AnalyticsSlice> {
        return merchants.mapIndexed { index, item ->
            val pct = if (totalPaise > 0L) ((item.totalPaise * 100) / totalPaise).toInt() else 0
            AnalyticsSlice(
                label = item.merchantName,
                amountPaise = item.totalPaise,
                percentage = pct,
                colorArgb = SLICE_PALETTE[index % SLICE_PALETTE.size]
            )
        }
    }

    private fun buildAppSlices(
        apps: List<PaymentAppTotal>,
        totalPaise: Long
    ): List<AnalyticsSlice> {
        return apps.mapIndexed { index, item ->
            val pct = if (totalPaise > 0L) ((item.totalPaise * 100) / totalPaise).toInt() else 0
            AnalyticsSlice(
                label = item.paymentApp,
                amountPaise = item.totalPaise,
                percentage = pct,
                colorArgb = SLICE_PALETTE[index % SLICE_PALETTE.size]
            )
        }
    }

    private fun buildSixMonthBars(summaries: List<MonthSummary>): List<MonthlyBarItem> {
        val sorted = summaries.sortedBy { it.month }.takeLast(6)
        val inputFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val outputFmt = SimpleDateFormat("MMM", Locale.getDefault())
        return sorted.mapIndexed { index, summary ->
            val parsedDate = runCatching { inputFmt.parse(summary.month) }.getOrNull()
            val shortMonth = parsedDate?.let { outputFmt.format(it) } ?: summary.month.takeLast(2)
            MonthlyBarItem(
                monthLabel = shortMonth,
                amountPaise = summary.totalExpensePaise,
                isCurrentMonth = index == sorted.lastIndex
            )
        }
    }

    private fun generateInsights(
        budgetSummary: BudgetSummary,
        categoryTotals: List<CategoryTotal>,
        topMerchants: List<TopMerchant>,
        weeklyBreakdown: WeeklyBreakdown
    ): List<Insight> {
        val insights = mutableListOf<Insight>()

        if (budgetSummary.budgetPaise > 0L && budgetSummary.isOverBudget) {
            insights.add(
                Insight(
                    id = "budget_over",
                    type = InsightType.BUDGET_WARNING,
                    severity = InsightSeverity.CRITICAL,
                    title = "Monthly budget exceeded",
                    description = "Spent ${Transaction.formatAmount(budgetSummary.spentPaise)} of ${Transaction.formatAmount(budgetSummary.budgetPaise)} limit."
                )
            )
        } else if (budgetSummary.budgetPaise > 0L && budgetSummary.percentageUsed >= 75f) {
            insights.add(
                Insight(
                    id = "budget_near",
                    type = InsightType.BUDGET_WARNING,
                    severity = InsightSeverity.WARNING,
                    title = "${budgetSummary.percentageUsed.toInt()}% of monthly budget used",
                    description = "${Transaction.formatAmount(budgetSummary.remainingPaise)} remaining for this month."
                )
            )
        }

        if (weeklyBreakdown.weekendExpense > 0L && weeklyBreakdown.weekdayExpense > 0L) {
            val weekendAvg = weeklyBreakdown.weekendExpense / 2L
            val weekdayAvg = weeklyBreakdown.weekdayExpense / 5L
            if (weekendAvg > weekdayAvg && weekdayAvg > 0L) {
                val pctMore = (((weekendAvg - weekdayAvg).toFloat() / weekdayAvg.toFloat()) * 100f).toInt()
                insights.add(
                    Insight(
                        id = "weekend_spike",
                        type = InsightType.SPENDING_SPIKE,
                        severity = InsightSeverity.INFO,
                        title = "You spend $pctMore% more on weekends",
                        description = "Avg ${Transaction.formatAmount(weekendAvg)}/day vs ${Transaction.formatAmount(weekdayAvg)} on weekdays."
                    )
                )
            }
        }

        topMerchants.firstOrNull()?.let { merchant ->
            insights.add(
                Insight(
                    id = "top_merchant",
                    type = InsightType.CATEGORY_TREND,
                    severity = InsightSeverity.INFO,
                    title = "Top merchant: ${merchant.merchantName}",
                    description = "${Transaction.formatAmount(merchant.totalPaise)} across ${merchant.transactionCount} payments."
                )
            )
        }

        categoryTotals.firstOrNull()?.let { topCat ->
            insights.add(
                Insight(
                    id = "top_category",
                    type = InsightType.CATEGORY_TREND,
                    severity = InsightSeverity.INFO,
                    title = "Top category: ${topCat.categoryName}",
                    description = "${Transaction.formatAmount(topCat.totalPaise)} spent this month."
                )
            )
        }

        return insights
    }

    companion object {
        private val SLICE_PALETTE = listOf(
            0xFF005C55L, // primary teal
            0xFF7F4025L, // tertiary earthy
            0xFF904D00L, // warning amber
            0xFF466460L, // secondary slate
            0xFF6E7977L  // outline grey
        )
    }
}

private data class AnalyticsDomainBundle(
    val monthToDate: MonthToDateSummary,
    val sixMonthSummaries: List<MonthSummary>,
    val categoryTotals: List<CategoryTotal>,
    val budgetSummary: BudgetSummary,
    val topMerchants: List<TopMerchant>,
    val paymentAppTotals: List<PaymentAppTotal>,
    val weeklyBreakdown: WeeklyBreakdown
)
