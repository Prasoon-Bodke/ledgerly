package com.prasoon.ledgerly.data.repository

import com.prasoon.ledgerly.data.dao.BudgetDao
import com.prasoon.ledgerly.data.entity.BudgetEntity
import com.prasoon.ledgerly.domain.enums.BudgetRepository
import com.prasoon.ledgerly.domain.model.Budget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetRepositoryImpl @Inject constructor(
    private val budgetDao: BudgetDao
) : BudgetRepository {

    override suspend fun getById(id: Long): Budget? {
        val entity = budgetDao.getById(id).firstOrNull()
        return entity?.toDomain()
    }

    override fun observeByMonth(month: String): Flow<List<Budget>> {
        return budgetDao.getByMonth(month).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeAll(): Flow<List<Budget>> {
        return budgetDao.getAll().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun insert(budget: Budget): Long {
        return budgetDao.insert(budget.toEntity())
    }

    override suspend fun insertAll(budgets: List<Budget>): List<Long> {
        return budgetDao.insertAll(budgets.map { it.toEntity() })
    }

    override suspend fun update(budget: Budget): Int {
        return budgetDao.update(budget.toEntity())
    }

    override suspend fun delete(id: Long): Int {
        return budgetDao.delete(id)
    }

    override suspend fun deleteByMonth(month: String): Int {
        return budgetDao.deleteByMonth(month)
    }

    override suspend fun getOrCreateDefaults(month: String): List<Budget> {
        val existing = budgetDao.getByMonth(month).firstOrNull() ?: emptyList()
        if (existing.isNotEmpty()) {
            return existing.map { it.toDomain() }
        }

        val defaults = listOf(
            Budget(categoryId = 1, month = month, limitPaise = 1500000), // Food: ₹15,000
            Budget(categoryId = 2, month = month, limitPaise = 500000),  // Transport: ₹5,000
            Budget(categoryId = 3, month = month, limitPaise = 300000),  // Shopping: ₹3,000
            Budget(categoryId = 4, month = month, limitPaise = 400000),  // Bills: ₹4,000
            Budget(categoryId = 5, month = month, limitPaise = 100000),  // Entertainment: ₹1,000
            Budget(categoryId = 6, month = month, limitPaise = 200000),  // Health: ₹2,000
            Budget(categoryId = 8, month = month, limitPaise = 800000),  // Groceries: ₹8,000
            Budget(categoryId = 9, month = month, limitPaise = 2500000), // Rent: ₹25,000
        )

        return insertAll(defaults)
    }
}

private fun Budget.toEntity(): BudgetEntity {
    return BudgetEntity(
        id = id,
        categoryId = categoryId,
        month = month,
        limitPaise = limitPaise,
        spentPaise = spentPaise,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

private fun BudgetEntity.toDomain(): Budget {
    return Budget(
        id = id,
        categoryId = categoryId,
        month = month,
        limitPaise = limitPaise,
        spentPaise = spentPaise,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}