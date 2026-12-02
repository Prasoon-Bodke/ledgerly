package com.prasoon.ledgerly.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prasoon.ledgerly.domain.enums.CategoryRepository
import com.prasoon.ledgerly.domain.enums.TransactionFilter
import com.prasoon.ledgerly.domain.model.Budget
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.MonthSummary
import com.prasoon.ledgerly.domain.model.Transaction
import com.prasoon.ledgerly.domain.usecase.ObserveBudgets
import com.prasoon.ledgerly.domain.usecase.ObserveMonthSummary
import com.prasoon.ledgerly.domain.usecase.ObserveTransactions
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

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object Empty : HomeUiState
    data class Error(val message: String) : HomeUiState
    data class Content(
        val monthLabel: String,
        val summary: MonthSummary?,
        val primaryBudget: Budget?,
        val recentTransactions: List<Transaction>,
        val categoriesById: Map<Long, Category>
    ) : HomeUiState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeMonthSummary: ObserveMonthSummary,
    observeTransactions: ObserveTransactions,
    observeBudgets: ObserveBudgets,
    categoryRepository: CategoryRepository
) : ViewModel() {

    private val currentMonthKey: String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    private val currentMonthLabel: String =
        SimpleDateFormat("MMMM", Locale.getDefault()).format(Date())

    val uiState: StateFlow<HomeUiState> = combine(
        observeMonthSummary(1),
        observeTransactions(TransactionFilter(limit = 5)),
        observeBudgets(currentMonthKey),
        categoryRepository.observeAll()
    ) { summaries, transactions, budgets, categories ->
        val summary = summaries.firstOrNull()
        if (summary == null && transactions.isEmpty() && budgets.isEmpty()) {
            HomeUiState.Empty
        } else {
            HomeUiState.Content(
                monthLabel = currentMonthLabel,
                summary = summary,
                primaryBudget = budgets.firstOrNull(),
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
}
