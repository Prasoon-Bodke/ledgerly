package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.Transaction
import javax.inject.Inject

class AddTransaction @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    suspend operator fun invoke(transaction: Transaction): Result<Long> {
        return validateAndInsert(transaction)
    }

    suspend operator fun invoke(transactions: List<Transaction>): Result<List<Long>> {
        val results = mutableListOf<Result<Long>>()
        for (tx in transactions) {
            results.add(validateAndInsert(tx))
        }
        if (results.all { it is Result.Success }) {
            return Result.Success(results.map { (it as Result.Success).value })
        } else {
            val errors = results.filterIsInstance<Result.Failure>().map { it.error }.joinToString("; ")
            return Result.Failure(errors)
        }
    }

    private suspend fun validateAndInsert(transaction: Transaction): Result<Long> {
        // Reject zero or negative amounts
        if (transaction.amountPaise <= 0) {
            return Result.Failure("Amount must be positive (got ${transaction.amountPaise} paise)")
        }

        // Allow past and future dates - no validation needed
        // Allow duplicate manual entries - no dedupe check for MANUAL source
        // Note: SMS/NOTIFICATION/CSV sources should still dedupe by upiRefNo in repository

        val id = transactionRepository.insert(transaction)
        return Result.Success(id)
    }

    sealed class Result<out T> {
        data class Success<out T>(val value: T) : Result<T>()
        data class Failure(val error: String) : Result<Nothing>()
    }
}