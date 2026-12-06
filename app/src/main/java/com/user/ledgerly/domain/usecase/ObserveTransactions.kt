package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.TransactionFilter
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.Transaction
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