package com.prasoon.ledgerly.domain.enums

import com.prasoon.ledgerly.domain.model.Budget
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
}