package com.user.ledgerly.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.user.ledgerly.domain.enums.CategoryRepository
import com.user.ledgerly.domain.enums.ReviewQueueRepository
import com.user.ledgerly.domain.model.Category
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import com.user.ledgerly.domain.usecase.AddTransaction
import com.user.ledgerly.domain.usecase.ApproveReviewItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AddTransactionUiState {
    data object Loading : AddTransactionUiState
    data class Error(val message: String) : AddTransactionUiState
    data class Content(
        val isExpense: Boolean = true,
        val amountInput: String = "",
        val merchantInput: String = "",
        val categories: List<Category> = emptyList(),
        val selectedCategoryId: Long? = null,
        val timestampMillis: Long = System.currentTimeMillis(),
        val paymentApp: String = DEFAULT_PAYMENT_APPS.first(),
        val noteInput: String = "",
        val amountError: String? = null,
        val saveError: String? = null,
        val isSaving: Boolean = false,
        val isSaved: Boolean = false,
        val isEditingReviewItem: Boolean = false
    ) : AddTransactionUiState

    companion object {
        val DEFAULT_PAYMENT_APPS = listOf("GPay", "PhonePe", "Paytm", "Bank app", "Cash")
    }
}

@HiltViewModel
class AddTransactionViewModel @Inject constructor(
    private val addTransaction: AddTransaction,
    private val categoryRepository: CategoryRepository,
    private val reviewQueueRepository: ReviewQueueRepository,
    private val approveReviewItem: ApproveReviewItem,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val reviewItemId: Long? = savedStateHandle.get<Long>("reviewItemId")
        ?.takeIf { it > 0L }

    private val _uiState = MutableStateFlow<AddTransactionUiState>(AddTransactionUiState.Loading)
    val uiState: StateFlow<AddTransactionUiState> = _uiState.asStateFlow()

    init {
        loadCategories()
    }

    private fun loadCategories() {
        viewModelScope.launch {
            categoryRepository.initializeDefaults()
            val reviewItem = reviewItemId?.let { reviewQueueRepository.getById(it) }
            categoryRepository.observeAll()
                .catch { throwable ->
                    _uiState.value = AddTransactionUiState.Error(
                        throwable.message ?: "Unable to load categories"
                    )
                }
                .collect { categories ->
                    val current = _uiState.value
                    if (current is AddTransactionUiState.Content) {
                        _uiState.value = current.copy(
                            categories = categories,
                            selectedCategoryId = current.selectedCategoryId
                                ?: categories.firstOrNull()?.id
                        )
                    } else if (reviewItem != null) {
                        val rupees = reviewItem.amountPaise / 100
                        val paise = (reviewItem.amountPaise % 100).toInt()
                        val amountText = if (paise == 0) {
                            rupees.toString()
                        } else {
                            "$rupees.${paise.toString().padStart(2, '0')}"
                        }
                        val matchedApp = AddTransactionUiState.DEFAULT_PAYMENT_APPS.firstOrNull {
                            it.equals(reviewItem.paymentApp, ignoreCase = true)
                        } ?: AddTransactionUiState.DEFAULT_PAYMENT_APPS.first()
                        _uiState.value = AddTransactionUiState.Content(
                            isExpense = reviewItem.isExpense,
                            amountInput = amountText,
                            merchantInput = reviewItem.displayMerchant,
                            categories = categories,
                            selectedCategoryId = reviewItem.categoryId
                                ?: categories.firstOrNull()?.id,
                            timestampMillis = reviewItem.timestamp,
                            paymentApp = matchedApp,
                            noteInput = reviewItem.note.orEmpty(),
                            isEditingReviewItem = true
                        )
                    } else {
                        _uiState.value = AddTransactionUiState.Content(
                            categories = categories,
                            selectedCategoryId = categories.firstOrNull()?.id
                        )
                    }
                }
        }
    }

    fun onToggleType(isExpense: Boolean) {
        updateContent { it.copy(isExpense = isExpense) }
    }

    fun onAmountChanged(input: String) {
        val sanitized = sanitizeAmountInput(input)
        updateContent {
            it.copy(
                amountInput = sanitized,
                amountError = null,
                saveError = null
            )
        }
    }

    fun onMerchantChanged(merchant: String) {
        updateContent { it.copy(merchantInput = merchant, saveError = null) }
    }

    fun onCategorySelected(categoryId: Long) {
        updateContent { it.copy(selectedCategoryId = categoryId) }
    }

    fun onDateTimeSelected(timestampMillis: Long) {
        updateContent { it.copy(timestampMillis = timestampMillis) }
    }

    fun onPaymentAppSelected(app: String) {
        updateContent { it.copy(paymentApp = app) }
    }

    fun onNoteChanged(note: String) {
        updateContent { it.copy(noteInput = note) }
    }

    fun onSave() {
        val current = _uiState.value as? AddTransactionUiState.Content ?: return
        if (current.isSaving) return

        val amountPaise = Transaction.parseAmount(current.amountInput)
        if (amountPaise <= 0L) {
            updateContent { it.copy(amountError = "Enter an amount greater than ₹0") }
            return
        }

        val merchant = current.merchantInput.trim().ifEmpty {
            if (current.isExpense) "Manual expense" else "Manual income"
        }
        val note = current.noteInput.trim().ifEmpty { null }
        val now = System.currentTimeMillis()
        val transaction = Transaction(
            upiRef = "MANUAL-$now",
            amountPaise = amountPaise,
            timestamp = current.timestampMillis,
            senderName = if (!current.isExpense) merchant else null,
            receiverName = if (current.isExpense) merchant else null,
            bankName = current.paymentApp,
            categoryId = current.selectedCategoryId,
            notes = note,
            note = note,
            source = "MANUAL",
            isExpense = current.isExpense,
            createdAt = now,
            updatedAt = now,
            type = if (current.isExpense) TransactionType.DEBIT else TransactionType.CREDIT,
            merchantRaw = merchant,
            merchantClean = merchant,
            paymentApp = current.paymentApp
        )

        updateContent { it.copy(isSaving = true, saveError = null) }

        viewModelScope.launch {
            val editId = reviewItemId
            if (editId != null) {
                when (val result = approveReviewItem.invokeWithEdits(editId, transaction)) {
                    is ApproveReviewItem.Result.Success -> {
                        updateContent { it.copy(isSaving = false, isSaved = true) }
                    }
                    is ApproveReviewItem.Result.Failure -> {
                        updateContent { it.copy(isSaving = false, saveError = result.error) }
                    }
                }
            } else {
                when (val result = addTransaction(transaction)) {
                    is AddTransaction.Result.Success -> {
                        updateContent { it.copy(isSaving = false, isSaved = true) }
                    }
                    is AddTransaction.Result.Failure -> {
                        updateContent { it.copy(isSaving = false, saveError = result.error) }
                    }
                }
            }
        }
    }

    private inline fun updateContent(transform: (AddTransactionUiState.Content) -> AddTransactionUiState.Content) {
        _uiState.update { state ->
            if (state is AddTransactionUiState.Content) transform(state) else state
        }
    }

    private fun sanitizeAmountInput(input: String): String {
        val builder = StringBuilder()
        var hasDecimal = false
        var decimalDigits = 0
        for (ch in input) {
            if (ch.isDigit()) {
                if (hasDecimal) {
                    if (decimalDigits < 2) {
                        builder.append(ch)
                        decimalDigits++
                    }
                } else {
                    if (builder.length < 9) {
                        builder.append(ch)
                    }
                }
            } else if (ch == '.' && !hasDecimal) {
                hasDecimal = true
                if (builder.isEmpty()) builder.append('0')
                builder.append('.')
            }
        }
        return builder.toString()
    }
}
