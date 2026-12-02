package com.prasoon.ledgerly.domain.usecase

import com.prasoon.ledgerly.domain.enums.TransactionRepository
import com.prasoon.ledgerly.domain.model.MonthSummary
import kotlinx.coroutines.flow.Flow
import com.prasoon.ledgerly.domain.util.suspendCall
import javax.inject.Inject

class ObserveMonthSummary @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(months: Int = 12): Flow<List<MonthSummary>> {
        return suspendCall { transactionRepository.getMonthlySummaries(months) }
    }
}