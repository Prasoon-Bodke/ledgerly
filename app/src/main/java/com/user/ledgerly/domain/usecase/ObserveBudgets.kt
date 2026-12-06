package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.BudgetRepository
import com.user.ledgerly.domain.model.Budget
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