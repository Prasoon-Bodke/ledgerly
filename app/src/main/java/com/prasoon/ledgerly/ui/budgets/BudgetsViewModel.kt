package com.prasoon.ledgerly.ui.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prasoon.ledgerly.domain.enums.CategoryRepository
import com.prasoon.ledgerly.domain.enums.SettingsRepository
import com.prasoon.ledgerly.domain.model.Budget
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.TransactionFilter
import com.prasoon.ledgerly.domain.usecase.ObserveBudgets
import com.prasoon.ledgerly.domain.usecase.ObserveTransactions
import com.prasoon.ledgerly.domain.usecase.SetBudget
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

data class CategoryBudgetItem(
    val budgetId: Long,
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val spentPaise: Long,
    val limitPaise: Long
) {
    val percentUsed: Float
        get() = if (limitPaise > 0L) (spentPaise.toFloat() / limitPaise.toFloat()) * 100f else 0f

    val percentInt: Int
        get() = percentUsed.roundToInt()
}

data class BudgetSheetState(
    val isEditing: Boolean,
    val budgetId: Long,
    val categoryId: Long,
    val categoryName: String,
    val spentPaise: Long,
    val limitPaise: Long,
    val availableCategories: List<Category>
)

sealed interface BudgetsUiState {
    data object Loading : BudgetsUiState
    data class Empty(
        val monthLabel: String,
        val availableCategories: List<Category>,
        val sheetState: BudgetSheetState? = null
    ) : BudgetsUiState

    data class Error(val message: String) : BudgetsUiState

    data class Content(
        val monthCode: String,
        val monthLabel: String,
        val monthFullName: String,
        val totalSpentPaise: Long,
        val totalLimitPaise: Long,
        val remainingPaise: Long,
        val overallPercent: Int,
        val budgets: List<CategoryBudgetItem>,
        val availableCategories: List<Category>,
        val sheetState: BudgetSheetState? = null,
        val errorMessage: String? = null
    ) : BudgetsUiState
}

@HiltViewModel
class BudgetsViewModel @Inject constructor(
    observeBudgets: ObserveBudgets,
    observeTransactions: ObserveTransactions,
    private val categoryRepository: CategoryRepository,
    settingsRepository: SettingsRepository,
    private val setBudget: SetBudget
) : ViewModel() {

    private val currentMonth: YearMonth = YearMonth.now()
    private val monthCode: String = currentMonth.toString() // yyyy-MM
    private val monthLabel: String = "${
        currentMonth.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    } ${currentMonth.year}"
    private val monthFullName: String =
        currentMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

    private val activeSheet = MutableStateFlow<BudgetSheetState?>(null)
    private val actionError = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BudgetsUiState> = combine(
        observeBudgets(monthCode),
        observeTransactions(monthCode, TransactionFilter(isExpense = true, limit = 1000)),
        categoryRepository.observeAll(),
        settingsRepository.defaultMonthlyBudgetPaise,
        activeSheet,
        actionError
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val budgets = values[0] as List<Budget>
        @Suppress("UNCHECKED_CAST")
        val transactions = values[1] as List<com.prasoon.ledgerly.domain.model.Transaction>
        @Suppress("UNCHECKED_CAST")
        val categories = values[2] as List<Category>
        val defaultMonthlyBudgetPaise = values[3] as Long
        val sheetState = values[4] as BudgetSheetState?
        val errorMsg = values[5] as String?

        val categoryById = categories.associateBy { it.id }
        val spentByCategory = transactions
            .filter { it.derivedIsExpense && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, txs) -> txs.sumOf { it.amountPaise } }

        val items = budgets.map { budget ->
            val category = categoryById[budget.categoryId]
            val computedSpent = spentByCategory[budget.categoryId] ?: 0L
            val effectiveSpent = maxOf(budget.spentPaise, computedSpent)
            CategoryBudgetItem(
                budgetId = budget.id,
                categoryId = budget.categoryId,
                categoryName = category?.name ?: "Category ${budget.categoryId}",
                categoryIcon = category?.icon ?: "category",
                spentPaise = effectiveSpent,
                limitPaise = budget.limitPaise
            )
        }.sortedByDescending { it.percentUsed }

        val usedCategoryIds = budgets.map { it.categoryId }.toSet()
        val unbudgetedCategories = categories.filter { it.id !in usedCategoryIds }

        if (items.isEmpty()) {
            BudgetsUiState.Empty(
                monthLabel = monthLabel,
                availableCategories = categories,
                sheetState = sheetState
            )
        } else {
            val totalSpent = items.sumOf { it.spentPaise }
            val sumCategoryLimits = items.sumOf { it.limitPaise }
            val totalLimit = if (sumCategoryLimits > 0L) sumCategoryLimits else defaultMonthlyBudgetPaise
            val remaining = totalLimit - totalSpent
            val overallPct = if (totalLimit > 0L) {
                ((totalSpent.toFloat() / totalLimit.toFloat()) * 100f).roundToInt()
            } else {
                0
            }

            BudgetsUiState.Content(
                monthCode = monthCode,
                monthLabel = monthLabel,
                monthFullName = monthFullName,
                totalSpentPaise = totalSpent,
                totalLimitPaise = totalLimit,
                remainingPaise = remaining,
                overallPercent = overallPct,
                budgets = items,
                availableCategories = unbudgetedCategories.ifEmpty { categories },
                sheetState = sheetState,
                errorMessage = errorMsg
            )
        }
    }
        .catch { throwable ->
            emit(BudgetsUiState.Error(throwable.message ?: "Unable to load budgets"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = BudgetsUiState.Loading
        )

    fun openEditSheet(item: CategoryBudgetItem) {
        activeSheet.value = BudgetSheetState(
            isEditing = true,
            budgetId = item.budgetId,
            categoryId = item.categoryId,
            categoryName = item.categoryName,
            spentPaise = item.spentPaise,
            limitPaise = item.limitPaise,
            availableCategories = emptyList()
        )
    }

    fun openAddSheet(availableCategories: List<Category>) {
        val defaultCategory = availableCategories.firstOrNull() ?: return
        activeSheet.value = BudgetSheetState(
            isEditing = false,
            budgetId = 0L,
            categoryId = defaultCategory.id,
            categoryName = defaultCategory.name,
            spentPaise = 0L,
            limitPaise = 300_000L, // ₹3,000 default
            availableCategories = availableCategories
        )
    }

    fun onSheetCategorySelected(category: Category) {
        val current = activeSheet.value ?: return
        activeSheet.value = current.copy(
            categoryId = category.id,
            categoryName = category.name
        )
    }

    fun onSheetLimitChanged(limitPaise: Long) {
        val current = activeSheet.value ?: return
        activeSheet.value = current.copy(limitPaise = limitPaise.coerceAtLeast(0L))
    }

    fun dismissSheet() {
        activeSheet.value = null
    }

    fun saveBudget() {
        val current = activeSheet.value ?: return
        if (current.limitPaise <= 0L) {
            actionError.value = "Budget limit must be greater than ₹0"
            return
        }
        viewModelScope.launch {
            runCatching {
                val budget = Budget(
                    id = current.budgetId,
                    categoryId = current.categoryId,
                    month = monthCode,
                    limitPaise = current.limitPaise,
                    spentPaise = current.spentPaise
                )
                if (current.isEditing && current.budgetId != 0L) {
                    setBudget.update(budget)
                } else {
                    setBudget(budget)
                }
            }.onSuccess {
                activeSheet.value = null
                actionError.value = null
            }.onFailure { throwable ->
                actionError.value = throwable.message ?: "Failed to save budget"
            }
        }
    }

    fun initializeDefaultBudgets() {
        viewModelScope.launch {
            runCatching {
                setBudget.getOrCreateDefaults(monthCode)
            }.onFailure { throwable ->
                actionError.value = throwable.message ?: "Failed to create default budgets"
            }
        }
    }

    fun clearError() {
        actionError.value = null
    }
}
