package com.prasoon.ledgerly.domain.usecase

import com.prasoon.ledgerly.domain.enums.BudgetRepository
import com.prasoon.ledgerly.domain.model.Budget
import javax.inject.Inject

class SetBudget @Inject constructor(
    private val budgetRepository: BudgetRepository
) {
    operator fun invoke(budget: Budget): Long {
        return budgetRepository.insert(budget)
    }

    operator fun invoke(budgets: List<Budget>): List<Long> {
        return budgetRepository.insertAll(budgets)
    }

    fun update(budget: Budget): Int {
        return budgetRepository.update(budget)
    }

    fun delete(id: Long): Int {
        return budgetRepository.delete(id)
    }

    fun deleteByMonth(month: String): Int {
        return budgetRepository.deleteByMonth(month)
    }

    fun getOrCreateDefaults(month: String): List<Budget> {
        return budgetRepository.getOrCreateDefaults(month)
    }
}