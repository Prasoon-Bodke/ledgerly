package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.Transaction
import javax.inject.Inject

class UpdateTransaction @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    suspend operator fun invoke(transaction: Transaction): Int {
        return transactionRepository.update(transaction.copy(updatedAt = System.currentTimeMillis()))
    }
}