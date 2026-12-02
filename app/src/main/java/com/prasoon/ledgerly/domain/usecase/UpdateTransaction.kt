package com.prasoon.ledgerly.domain.usecase

import com.prasoon.ledgerly.domain.enums.TransactionRepository
import com.prasoon.ledgerly.domain.model.Transaction
import javax.inject.Inject

class UpdateTransaction @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(transaction: Transaction): Int {
        return transactionRepository.update(transaction.copy(updatedAt = System.currentTimeMillis()))
    }
}