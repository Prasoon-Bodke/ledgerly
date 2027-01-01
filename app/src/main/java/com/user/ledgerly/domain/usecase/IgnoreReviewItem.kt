package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.ReviewQueueRepository
import com.user.ledgerly.domain.model.ReviewItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IgnoreReviewItem @Inject constructor(
    private val reviewQueueRepository: ReviewQueueRepository
) {
    private val _ignoredItem = MutableStateFlow<ReviewItem?>(null)
    val ignoredItem: StateFlow<ReviewItem?> = _ignoredItem.asStateFlow()

    suspend operator fun invoke(id: Long): Result<ReviewItem> {
        val removed = reviewQueueRepository.markIgnored(id)
            ?: return Result.Failure("Review item not found: $id")
        _ignoredItem.value = removed
        return Result.Success(removed)
    }

    suspend fun undo(): Result<ReviewItem> {
        val item = _ignoredItem.value ?: return Result.Failure("Nothing to undo")
        val restored = reviewQueueRepository.restore(item)
        return if (restored) {
            _ignoredItem.value = null
            Result.Success(item)
        } else {
            Result.Failure("Could not restore ignored item")
        }
    }

    fun clearUndo() {
        _ignoredItem.value = null
    }

    sealed class Result<out T> {
        data class Success<out T>(val value: T) : Result<T>()
        data class Failure(val error: String) : Result<Nothing>()
    }
}
