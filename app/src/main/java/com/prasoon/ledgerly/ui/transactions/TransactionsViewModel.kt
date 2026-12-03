package com.prasoon.ledgerly.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prasoon.ledgerly.domain.enums.CategoryRepository
import com.prasoon.ledgerly.domain.enums.MerchantRuleRepository
import com.prasoon.ledgerly.domain.enums.TransactionFilter
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.MerchantRule
import com.prasoon.ledgerly.domain.model.Transaction
import com.prasoon.ledgerly.domain.usecase.DeleteTransaction
import com.prasoon.ledgerly.domain.usecase.ObserveTransactions
import com.prasoon.ledgerly.domain.usecase.UpdateTransaction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

enum class TransactionQuickFilter {
    ALL,
    DEBIT,
    CREDIT,
    THIS_WEEK
}

data class TransactionDateGroup(
    val dateLabel: String,
    val transactions: List<Transaction>
)

sealed interface TransactionsUiState {
    data object Loading : TransactionsUiState
    data object Empty : TransactionsUiState
    data class Error(val message: String) : TransactionsUiState
    data class Content(
        val groups: List<TransactionDateGroup>,
        val categories: List<Category>,
        val categoriesById: Map<Long, Category>,
        val availableApps: List<String>,
        val totalCount: Int,
        val monthLabel: String,
        val searchQuery: String,
        val selectedQuickFilter: TransactionQuickFilter,
        val selectedCategoryId: Long?,
        val selectedApp: String?,
        val hasActiveFilters: Boolean,
        val pendingUndoTransaction: Transaction?,
        val ruleSavedMessage: String? = null
    ) : TransactionsUiState
}

private data class TransactionsFilterInput(
    val searchQuery: String = "",
    val quickFilter: TransactionQuickFilter = TransactionQuickFilter.ALL,
    val selectedCategoryId: Long? = null,
    val selectedApp: String? = null
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    observeTransactions: ObserveTransactions,
    private val updateTransaction: UpdateTransaction,
    private val deleteTransaction: DeleteTransaction,
    private val merchantRuleRepository: MerchantRuleRepository,
    categoryRepository: CategoryRepository
) : ViewModel() {

    private val filterInput = MutableStateFlow(TransactionsFilterInput())
    private val ruleSavedMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TransactionsUiState> = combine(
        observeTransactions(TransactionFilter(limit = 200)),
        categoryRepository.observeAll(),
        filterInput,
        deleteTransaction.deletedTransaction,
        ruleSavedMessage
    ) { transactions, categories, filters, deletedTx, savedMsg ->
        if (transactions.isEmpty()) {
            TransactionsUiState.Empty
        } else {
            val categoriesById = categories.associateBy { it.id }
            val availableApps = transactions
                .mapNotNull { it.paymentApp?.takeIf(String::isNotBlank) ?: it.bankName?.takeIf(String::isNotBlank) }
                .distinct()
                .sorted()

            val filtered = applyFilters(transactions, categoriesById, filters)
            val groups = groupByDate(filtered)
            val hasActiveFilters = filters.searchQuery.isNotBlank() ||
                filters.quickFilter != TransactionQuickFilter.ALL ||
                filters.selectedCategoryId != null ||
                filters.selectedApp != null

            TransactionsUiState.Content(
                groups = groups,
                categories = categories,
                categoriesById = categoriesById,
                availableApps = availableApps,
                totalCount = filtered.size,
                monthLabel = currentMonthLabel(),
                searchQuery = filters.searchQuery,
                selectedQuickFilter = filters.quickFilter,
                selectedCategoryId = filters.selectedCategoryId,
                selectedApp = filters.selectedApp,
                hasActiveFilters = hasActiveFilters,
                pendingUndoTransaction = deletedTx,
                ruleSavedMessage = savedMsg
            )
        }
    }
        .catch { throwable ->
            emit(TransactionsUiState.Error(throwable.message ?: "Unable to load transactions"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = TransactionsUiState.Loading
        )

    fun onSearchQueryChanged(query: String) {
        filterInput.update { it.copy(searchQuery = query) }
    }

    fun onQuickFilterSelected(filter: TransactionQuickFilter) {
        filterInput.update { it.copy(quickFilter = filter) }
    }

    fun onCategoryFilterSelected(categoryId: Long?) {
        filterInput.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun onAppFilterSelected(app: String?) {
        filterInput.update { it.copy(selectedApp = app) }
    }

    fun onClearFilters() {
        filterInput.value = TransactionsFilterInput()
    }

    fun onDeleteTransaction(transaction: Transaction) {
        viewModelScope.launch {
            deleteTransaction(transaction.id)
        }
    }

    fun onUndoDelete() {
        viewModelScope.launch {
            deleteTransaction.undo()
        }
    }

    fun onDismissUndo() {
        deleteTransaction.clearUndo()
    }

    fun onChangeTransactionCategory(transaction: Transaction, category: Category) {
        viewModelScope.launch {
            updateTransaction(transaction.copy(categoryId = category.id))

            val merchantName = transaction.displayName.takeIf { it != "Unknown" } ?: ""
            val merchantVpa = if (transaction.isExpense) transaction.receiverVpa else transaction.senderVpa
            val now = System.currentTimeMillis()

            if (merchantName.isNotBlank() || !merchantVpa.isNullOrBlank()) {
                val existingRule = merchantRuleRepository.findMatchingRule(merchantName, merchantVpa)
                if (existingRule != null) {
                    merchantRuleRepository.update(
                        existingRule.copy(
                            categoryId = category.id,
                            isActive = true,
                            updatedAt = now
                        )
                    )
                } else {
                    merchantRuleRepository.insert(
                        MerchantRule(
                            merchantName = merchantName,
                            merchantVpa = merchantVpa,
                            categoryId = category.id,
                            isActive = true,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
                ruleSavedMessage.value = "Rule saved: ${merchantName.ifBlank { merchantVpa.orEmpty() }} → ${category.name}"
            } else {
                ruleSavedMessage.value = "Category updated to ${category.name}"
            }
        }
    }

    fun onRuleSavedMessageShown() {
        ruleSavedMessage.value = null
    }

    private fun applyFilters(
        transactions: List<Transaction>,
        categoriesById: Map<Long, Category>,
        filters: TransactionsFilterInput
    ): List<Transaction> {
        val weekStartMillis = startOfCurrentWeekMillis()
        val query = filters.searchQuery.trim().lowercase(Locale.getDefault())

        return transactions
            .filter { tx ->
                when (filters.quickFilter) {
                    TransactionQuickFilter.ALL -> true
                    TransactionQuickFilter.DEBIT -> tx.isExpense
                    TransactionQuickFilter.CREDIT -> !tx.isExpense
                    TransactionQuickFilter.THIS_WEEK -> tx.timestamp >= weekStartMillis
                }
            }
            .filter { tx ->
                filters.selectedCategoryId == null || tx.categoryId == filters.selectedCategoryId
            }
            .filter { tx ->
                val app = tx.paymentApp?.takeIf { it.isNotBlank() } ?: tx.bankName
                filters.selectedApp == null || app.equals(filters.selectedApp, ignoreCase = true)
            }
            .filter { tx ->
                if (query.isEmpty()) {
                    true
                } else {
                    val categoryName = tx.categoryId?.let { categoriesById[it]?.name }.orEmpty()
                    val searchable = listOfNotNull(
                        tx.receiverName,
                        tx.senderName,
                        tx.merchantClean,
                        tx.merchantRaw,
                        tx.paymentApp,
                        tx.bankName,
                        tx.note,
                        tx.notes,
                        tx.source,
                        categoryName
                    ).joinToString(" ").lowercase(Locale.getDefault())
                    searchable.contains(query)
                }
            }
            .sortedByDescending { it.timestamp }
    }

    private fun groupByDate(transactions: List<Transaction>): List<TransactionDateGroup> {
        val todayCal = Calendar.getInstance()
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val currentYear = todayCal.get(Calendar.YEAR)

        val sameYearFormatter = SimpleDateFormat("d MMM", Locale.getDefault())
        val otherYearFormatter = SimpleDateFormat("d MMM yyyy", Locale.getDefault())

        return transactions
            .groupBy { tx ->
                val txCal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                when {
                    isSameDay(txCal, todayCal) -> "Today"
                    isSameDay(txCal, yesterdayCal) -> "Yesterday"
                    txCal.get(Calendar.YEAR) == currentYear -> sameYearFormatter.format(Date(tx.timestamp))
                    else -> otherYearFormatter.format(Date(tx.timestamp))
                }
            }
            .map { (label, items) ->
                TransactionDateGroup(dateLabel = label, transactions = items)
            }
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    private fun startOfCurrentWeekMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun currentMonthLabel(): String {
        val formatter = SimpleDateFormat("MMM yyyy", Locale.getDefault())
        return formatter.format(Date())
    }
}
