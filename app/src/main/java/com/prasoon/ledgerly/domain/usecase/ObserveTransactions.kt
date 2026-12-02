package com.prasoon.ledgerly.domain.usecase

import com.prasoon.ledgerly.domain.enums.TransactionFilter
import com.prasoon.ledgerly.domain.enums.TransactionRepository
import com.prasoon.ledgerly.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveTransactions @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(filter: TransactionFilter): Flow<List<Transaction>> {
        return transactionRepository.observeAll(filter)
    }

    operator fun invoke(month: String, filter: TransactionFilter): Flow<List<Transaction>> {
        return transactionRepository.observeByMonth(month, filter)
    }
}