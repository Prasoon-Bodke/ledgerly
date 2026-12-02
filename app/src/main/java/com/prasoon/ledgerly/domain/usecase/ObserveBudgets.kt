package com.prasoon.ledgerly.domain.usecase

import com.prasoon.ledgerly.domain.enums.BudgetRepository
import com.prasoon.ledgerly.domain.model.Budget
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveBudgets @Inject constructor(
    private val budgetRepository: BudgetRepository
) {
    operator fun invoke(month: String): Flow<List<Budget>> {
        return budgetRepository.observeByMonth(month)
    }

    fun observeAll(): Flow<List<Budget>> {
        return budgetRepository.observeAll()
    }
}