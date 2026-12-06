package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.MonthSummary
import kotlinx.coroutines.flow.Flow
import com.user.ledgerly.domain.util.suspendCall
import javax.inject.Inject

class ObserveMonthSummary @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(months: Int = 12): Flow<List<MonthSummary>> {
        return suspendCall { transactionRepository.getMonthlySummaries(months) }
    }
}