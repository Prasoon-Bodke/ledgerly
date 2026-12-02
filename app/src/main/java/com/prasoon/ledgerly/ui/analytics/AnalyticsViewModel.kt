package com.prasoon.ledgerly.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prasoon.ledgerly.domain.enums.CategoryRepository
import com.prasoon.ledgerly.domain.model.Budget
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.Insight
import com.prasoon.ledgerly.domain.model.MonthSummary
import com.prasoon.ledgerly.domain.usecase.ObserveBudgets
import com.prasoon.ledgerly.domain.usecase.ObserveInsights
import com.prasoon.ledgerly.domain.usecase.ObserveMonthSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

sealed interface AnalyticsUiState {
    data object Loading : AnalyticsUiState
    data object Empty : AnalyticsUiState
    data class Error(val message: String) : AnalyticsUiState
    data class Content(
        val latestSummary: MonthSummary?,
        val budgets: List<Budget>,
        val insights: List<Insight>,
        val categoriesById: Map<Long, Category>
    ) : AnalyticsUiState
}

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    observeMonthSummary: ObserveMonthSummary,
    observeBudgets: ObserveBudgets,
    observeInsights: ObserveInsights,
    categoryRepository: CategoryRepository
) : ViewModel() {

    private val currentMonthKey: String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    val uiState: StateFlow<AnalyticsUiState> = combine(
        observeMonthSummary(6),
        observeBudgets(currentMonthKey),
        observeInsights(),
        categoryRepository.observeAll()
    ) { summaries, budgets, insights, categories ->
        val latest = summaries.firstOrNull()
        if (latest == null && budgets.isEmpty() && insights.isEmpty()) {
            AnalyticsUiState.Empty
        } else {
            AnalyticsUiState.Content(
                latestSummary = latest,
                budgets = budgets,
                insights = insights,
                categoriesById = categories.associateBy { it.id }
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
}
