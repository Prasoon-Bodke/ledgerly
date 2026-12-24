package com.user.ledgerly.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.user.ledgerly.domain.model.ReviewItem
import com.user.ledgerly.domain.usecase.ApproveReviewItem
import com.user.ledgerly.domain.usecase.IgnoreReviewItem
import com.user.ledgerly.domain.usecase.ObserveReviewQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ReviewQueueEvent {
    data class Approved(val merchant: String) : ReviewQueueEvent
    data class Ignored(val merchant: String) : ReviewQueueEvent
    data class Restored(val merchant: String) : ReviewQueueEvent
    data class ActionError(val message: String) : ReviewQueueEvent
}

sealed interface ReviewQueueUiState {
    data object Loading : ReviewQueueUiState
    data object Empty : ReviewQueueUiState
    data class Error(val message: String) : ReviewQueueUiState
    data class Content(val items: List<ReviewItem>) : ReviewQueueUiState
}

@HiltViewModel
class ReviewQueueViewModel @Inject constructor(
    private val observeReviewQueue: ObserveReviewQueue,
    private val approveReviewItem: ApproveReviewItem,
    private val ignoreReviewItem: IgnoreReviewItem
) : ViewModel() {

    private val _uiState = MutableStateFlow<ReviewQueueUiState>(ReviewQueueUiState.Loading)
    val uiState: StateFlow<ReviewQueueUiState> = _uiState.asStateFlow()

    private val _event = MutableStateFlow<ReviewQueueEvent?>(null)
    val event: StateFlow<ReviewQueueEvent?> = _event.asStateFlow()

    init {
        viewModelScope.launch {
            observeReviewQueue()
                .catch { throwable ->
                    _uiState.value = ReviewQueueUiState.Error(
                        throwable.message ?: "Unable to load review queue"
                    )
                }
                .collect { items ->
                    _uiState.value = if (items.isEmpty()) {
                        ReviewQueueUiState.Empty
                    } else {
                        ReviewQueueUiState.Content(items)
                    }
                }
        }
    }

    fun onApprove(item: ReviewItem) {
        viewModelScope.launch {
            when (val result = approveReviewItem(item.id)) {
                is ApproveReviewItem.Result.Success -> {
                    _event.value = ReviewQueueEvent.Approved(item.displayMerchant)
                }
                is ApproveReviewItem.Result.Failure -> {
                    _event.value = ReviewQueueEvent.ActionError(result.error)
                }
            }
        }
    }

    fun onIgnore(item: ReviewItem) {
        viewModelScope.launch {
            when (val result = ignoreReviewItem(item.id)) {
                is IgnoreReviewItem.Result.Success -> {
                    _event.value = ReviewQueueEvent.Ignored(item.displayMerchant)
                }
                is IgnoreReviewItem.Result.Failure -> {
                    _event.value = ReviewQueueEvent.ActionError(result.error)
                }
            }
        }
    }

    fun onUndoIgnore() {
        viewModelScope.launch {
            when (val result = ignoreReviewItem.undo()) {
                is IgnoreReviewItem.Result.Success -> {
                    _event.value = ReviewQueueEvent.Restored(result.value.displayMerchant)
                }
                is IgnoreReviewItem.Result.Failure -> {
                    _event.value = ReviewQueueEvent.ActionError(result.error)
                }
            }
        }
    }

    fun onEventConsumed() {
        _event.value = null
    }
}
