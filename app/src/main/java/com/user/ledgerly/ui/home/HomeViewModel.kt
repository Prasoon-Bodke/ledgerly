package com.user.ledgerly.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.user.ledgerly.domain.enums.CategoryRepository
import com.user.ledgerly.domain.enums.TransactionFilter
import com.user.ledgerly.domain.model.Category
import com.user.ledgerly.domain.model.CategoryTotal
import com.user.ledgerly.domain.model.MonthSummary
import com.user.ledgerly.domain.model.PercentChange
import com.user.ledgerly.domain.model.SavingTip
import com.user.ledgerly.domain.model.SpendLimit
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.usecase.BudgetSummary
import com.user.ledgerly.domain.usecase.GetAnalyticsSummary
import com.user.ledgerly.domain.usecase.GetSavingsTips
import com.user.ledgerly.domain.usecase.GetSpendLimit
import com.user.ledgerly.domain.usecase.ObserveTransactions
import com.user.ledgerly.domain.usecase.TodaySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

data class MonthOption(
    val monthKey: String,
    val label: String
)

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object Empty : HomeUiState
    data class Error(val message: String) : HomeUiState
    data class Content(
        val selectedMonth: MonthOption,
        val availableMonths: List<MonthOption>,
        val totalSpentPaise: Long,
        val comparisonText: String,
        val isComparisonPositive: Boolean?,
        val todaySpentPaise: Long,
        val budgetLeftPaise: Long,
        val isOverBudget: Boolean,
        val spendLimit: SpendLimit = SpendLimit.NotReady,
        val topTip: SavingTip? = null,
        val topCategories: List<CategoryTotal>,
        val recentTransactions: List<Transaction>,
        val categoriesById: Map<Long, Category>
    ) : HomeUiState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    getAnalyticsSummary: GetAnalyticsSummary,
    observeTransactions: ObserveTransactions,
    categoryRepository: CategoryRepository,
    getSpendLimit: GetSpendLimit,
    getSavingsTips: GetSavingsTips
) : ViewModel() {

    private val availableMonths: List<MonthOption> = buildRecentMonths(6)
    private val selectedMonthKey = MutableStateFlow(availableMonths.first().monthKey)

    private val analyticsFlow = combine(
        getAnalyticsSummary.invoke(),
        getAnalyticsSummary.invokeMonthToDate(),
        getAnalyticsSummary.invokeBudgetRemaining(),
        getAnalyticsSummary.invokeChangeVsPreviousMonth(),
        getAnalyticsSummary.invokeCategoryTotals(),
        getAnalyticsSummary.invokeSixMonthTotals()
    ) { values ->
        HomeAnalyticsBundle(
            todaySummary = values[0] as TodaySummary,
            monthToDateExpensePaise = (values[1] as com.user.ledgerly.domain.usecase.MonthToDateSummary).expensePaise,
            budgetSummary = values[2] as BudgetSummary,
            percentChange = values[3] as PercentChange,
            categoryTotals = (values[4] as List<*>).filterIsInstance<CategoryTotal>(),
            sixMonthSummaries = (values[5] as com.user.ledgerly.domain.usecase.SixMonthTotals).months
        )
    }

    private val savingsFlow = combine(
        getSpendLimit(),
        getSavingsTips()
    ) { limit, tips ->
        SavingsBundle(limit = limit, topTip = tips.firstOrNull())
    }

    val uiState: StateFlow<HomeUiState> = combine(
        selectedMonthKey,
        analyticsFlow,
        observeTransactions(TransactionFilter(limit = 5)),
        categoryRepository.observeAll(),
        savingsFlow
    ) { monthKey, analytics, transactions, categories, savings ->
        val currentMonthKey = availableMonths.first().monthKey
        val selectedOption = availableMonths.firstOrNull { it.monthKey == monthKey }
            ?: availableMonths.first()

        val totalSpentPaise = if (monthKey == currentMonthKey) {
            analytics.monthToDateExpensePaise
        } else {
            analytics.sixMonthSummaries.firstOrNull { it.month == monthKey }?.totalExpensePaise ?: 0L
        }

        if (totalSpentPaise == 0L && transactions.isEmpty() && analytics.categoryTotals.isEmpty()) {
            HomeUiState.Empty
        } else {
            val (comparisonText, isPositive) = formatComparison(
                monthKey = monthKey,
                currentMonthKey = currentMonthKey,
                percentChange = analytics.percentChange
            )

            HomeUiState.Content(
                selectedMonth = selectedOption,
                availableMonths = availableMonths,
                totalSpentPaise = totalSpentPaise,
                comparisonText = comparisonText,
                isComparisonPositive = isPositive,
                todaySpentPaise = analytics.todaySummary.expensePaise,
                budgetLeftPaise = analytics.budgetSummary.remainingPaise,
                isOverBudget = analytics.budgetSummary.isOverBudget,
                spendLimit = savings.limit,
                topTip = savings.topTip,
                topCategories = analytics.categoryTotals.take(5),
                recentTransactions = transactions,
                categoriesById = categories.associateBy { it.id }
            )
        }
    }
        .catch { throwable ->
            emit(HomeUiState.Error(throwable.message ?: "Unable to load home summary"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState.Loading
        )

    fun onMonthSelected(monthKey: String) {
        selectedMonthKey.value = monthKey
    }

    private fun formatComparison(
        monthKey: String,
        currentMonthKey: String,
        percentChange: PercentChange
    ): Pair<String, Boolean?> {
        if (monthKey != currentMonthKey) {
            return "Historical month summary" to null
        }
        if (percentChange.previousValue == 0L && percentChange.currentValue == 0L) {
            return "No spending recorded yet" to null
        }
        if (percentChange.previousValue == 0L) {
            return "First active month of spending" to null
        }
        val rounded = kotlin.math.abs(percentChange.percentage).toInt()
        return when {
            percentChange.percentage < -0.5f -> "$rounded% less than last month" to true
            percentChange.percentage > 0.5f -> "$rounded% more than last month" to false
            else -> "Same as last month" to null
        }
    }

    private fun buildRecentMonths(count: Int): List<MonthOption> {
        val keyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val labelFmt = SimpleDateFormat("MMM yyyy", Locale.getDefault())
        return (0 until count).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.MONTH, -offset) }
            MonthOption(
                monthKey = keyFmt.format(cal.time),
                label = labelFmt.format(cal.time)
            )
        }
    }
}

private data class SavingsBundle(
    val limit: SpendLimit,
    val topTip: SavingTip?
)

private data class HomeAnalyticsBundle(
    val todaySummary: TodaySummary,
    val monthToDateExpensePaise: Long,
    val budgetSummary: BudgetSummary,
    val percentChange: PercentChange,
    val categoryTotals: List<CategoryTotal>,
    val sixMonthSummaries: List<MonthSummary>
)
