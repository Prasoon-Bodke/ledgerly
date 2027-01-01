package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.ReviewQueueRepository
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.Transaction
import javax.inject.Inject

class ApproveReviewItem @Inject constructor(
    private val reviewQueueRepository: ReviewQueueRepository,
    private val transactionRepository: TransactionRepository
) {
    suspend operator fun invoke(id: Long): Result<Long> {
        val item = reviewQueueRepository.getById(id)
            ?: return Result.Failure("Review item not found: $id")
        if (item.amountPaise <= 0L) {
            return Result.Failure("Amount must be positive (got ${item.amountPaise} paise)")
        }
        val txId = transactionRepository.insert(item.toTransaction())
        reviewQueueRepository.markApproved(id)
        return Result.Success(txId)
    }

    suspend fun invokeWithEdits(id: Long, editedTransaction: Transaction): Result<Long> {
        val item = reviewQueueRepository.getById(id)
            ?: return Result.Failure("Review item not found: $id")
        if (editedTransaction.amountPaise <= 0L) {
            return Result.Failure("Amount must be positive (got ${editedTransaction.amountPaise} paise)")
        }
        val merged = editedTransaction.copy(
            source = item.source,
            upiRef = item.upiRefNo ?: editedTransaction.upiRef,
            upiRefNo = item.upiRefNo ?: editedTransaction.upiRefNo,
            accountLast4 = item.accountLast4 ?: editedTransaction.accountLast4,
            merchantRaw = item.merchantRaw
        )
        val txId = transactionRepository.insert(merged)
        reviewQueueRepository.markApproved(id)
        return Result.Success(txId)
    }

    sealed class Result<out T> {
        data class Success<out T>(val value: T) : Result<T>()
        data class Failure(val error: String) : Result<Nothing>()
    }
}
