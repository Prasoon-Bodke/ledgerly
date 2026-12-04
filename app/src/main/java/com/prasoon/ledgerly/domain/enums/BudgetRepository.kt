package com.prasoon.ledgerly.domain.enums

import com.prasoon.ledgerly.domain.model.Budget
import com.prasoon.ledgerly.domain.model.BudgetProgress
import kotlinx.coroutines.flow.Flow

sealed interface BudgetRepository {
    suspend fun getById(id: Long): Budget?
    fun observeByMonth(month: String): Flow<List<Budget>>
    fun observeAll(): Flow<List<Budget>>
    suspend fun insert(budget: Budget): Long
    suspend fun insertAll(budgets: List<Budget>): List<Long>
    suspend fun update(budget: Budget): Int
    suspend fun delete(id: Long): Int
    suspend fun deleteByMonth(month: String): Int
    suspend fun getOrCreateDefaults(month: String): List<Budget>

    /**
     * Update the spent amount for a budget category in a specific month
     */
    suspend fun updateSpent(categoryId: Long, month: String, amountPaise: Long): Int

    /**
     * Get budget progress with status calculation
     */
    suspend fun getBudgetProgress(month: String, categoryId: Long): BudgetProgress?

    /**
     * Get all budget progress for a month with calculated statuses
     */
    suspend fun getMonthlyBudgetProgress(month: String): List<BudgetProgress>
}