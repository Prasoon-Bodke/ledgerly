package com.user.ledgerly.domain.enums

import com.user.ledgerly.domain.model.Budget
import com.user.ledgerly.domain.model.BudgetProgress
import kotlinx.coroutines.flow.Flow

interface BudgetRepository {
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

    /**
     * Manual monthly spending limit in paise for the current IST month.
     * Emits null when no limit is set.
     */
    fun observeMonthlyLimit(): Flow<Long?> = kotlinx.coroutines.flow.flowOf(null)

    /**
     * Manual monthly spending limit in paise for a specific month ("yyyy-MM").
     * Emits null when no limit is configured for that month.
     */
    fun observeMonthlyLimit(month: String): Flow<Long?> = observeMonthlyLimit()

    suspend fun setMonthlyLimit(limitPaise: Long) {}

    suspend fun setMonthlyLimit(month: String, limitPaise: Long) = setMonthlyLimit(limitPaise)

    suspend fun clearMonthlyLimit() {}

    suspend fun clearMonthlyLimit(month: String) = clearMonthlyLimit()

    // Additive overall & per-category budget API (independent, persisted, no seeded defaults)
    fun observeOverallLimit(): Flow<Long?> = observeMonthlyLimit()
    suspend fun setOverallLimit(limitPaise: Long) = setMonthlyLimit(limitPaise)
    suspend fun clearOverallLimit() = clearMonthlyLimit()

    fun observeCategoryBudgets(): Flow<List<com.user.ledgerly.domain.model.CategoryBudget>> =
        kotlinx.coroutines.flow.flowOf(emptyList())
    suspend fun setCategoryLimit(categoryId: Long, limitPaise: Long) {}
    suspend fun clearCategoryLimit(categoryId: Long) {}
}