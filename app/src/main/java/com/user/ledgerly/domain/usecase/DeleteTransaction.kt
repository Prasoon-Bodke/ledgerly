package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.Transaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeleteTransaction @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    // Store recently deleted transactions for undo functionality
    private val _deletedTransaction = MutableStateFlow<Transaction?>(null)
    val deletedTransaction = _deletedTransaction.asStateFlow()

    suspend operator fun invoke(id: Long): Result<Unit> {
        val transaction = transactionRepository.getById(id)
        return if (transaction != null) {
            _deletedTransaction.value = transaction
            val result = transactionRepository.delete(id)
            if (result > 0) Result.Success(Unit) else Result.Failure("Delete failed")
        } else {
            Result.Failure("Transaction not found: $id")
        }
    }

    suspend fun invoke(ids: List<Long>): Result<List<Long>> {
        val deleted = mutableListOf<Long>()
        val errors = mutableListOf<String>()
        for (id in ids) {
            val transaction = transactionRepository.getById(id)
            if (transaction != null) {
                if (deleted.isEmpty()) {
                    _deletedTransaction.value = transaction // Store first for undo
                }
                val result = transactionRepository.delete(id)
                if (result > 0) {
                    deleted.add(id)
                } else {
                    errors.add("Delete failed for $id")
                }
            } else {
                errors.add("Transaction not found: $id")
            }
        }
        return if (errors.isEmpty()) Result.Success(deleted) else Result.Failure(errors.joinToString("; "))
    }

    suspend fun undo(): Result<Transaction> {
        val transaction = _deletedTransaction.value
        return if (transaction != null) {
            // Restore with exact same ID, timestamp, category, and all fields
            val restored = transaction.copy(
                id = transaction.id,  // Preserve original ID
                createdAt = transaction.createdAt,
                updatedAt = System.currentTimeMillis()
            )
            val result = transactionRepository.insert(restored)
            if (result > 0) {
                _deletedTransaction.value = null
                Result.Success(restored)
            } else {
                Result.Failure("Undo failed - insert returned 0")
            }
        } else {
            Result.Failure("Nothing to undo")
        }
    }

    fun clearUndo() {
        _deletedTransaction.value = null
    }

    sealed class Result<out T> {
        data class Success<out T>(val value: T) : Result<T>()
        data class Failure(val error: String) : Result<Nothing>()
    }
}