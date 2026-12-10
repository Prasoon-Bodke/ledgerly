package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.BudgetRepository
import com.user.ledgerly.domain.model.Budget
import javax.inject.Inject

class SetBudget @Inject constructor(
    private val budgetRepository: BudgetRepository
) {
    suspend operator fun invoke(budget: Budget): Long {
        return budgetRepository.insert(budget)
    }

    suspend operator fun invoke(budgets: List<Budget>): List<Long> {
        return budgetRepository.insertAll(budgets)
    }

    suspend fun update(budget: Budget): Int {
        return budgetRepository.update(budget)
    }

    suspend fun delete(id: Long): Int {
        return budgetRepository.delete(id)
    }

    suspend fun deleteByMonth(month: String): Int {
        return budgetRepository.deleteByMonth(month)
    }

    suspend fun getOrCreateDefaults(month: String): List<Budget> {
        return budgetRepository.getOrCreateDefaults(month)
    }
}