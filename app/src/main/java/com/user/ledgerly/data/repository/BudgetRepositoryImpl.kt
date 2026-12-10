package com.user.ledgerly.data.repository

import com.user.ledgerly.data.dao.BudgetDao
import com.user.ledgerly.data.entity.BudgetEntity
import com.user.ledgerly.domain.enums.BudgetRepository
import com.user.ledgerly.domain.model.Budget
import com.user.ledgerly.domain.model.BudgetProgress
import com.user.ledgerly.domain.model.BudgetStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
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
        val entity = budgetDao.getById(id).firstOrNull() ?: return 0
        return budgetDao.delete(entity)
    }

    override suspend fun deleteByMonth(month: String): Int {
        return budgetDao.deleteByMonth(month)
    }

    override suspend fun getOrCreateDefaults(month: String): List<Budget> {
        val existing = budgetDao.getByMonth(month).firstOrNull().orEmpty()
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

        val ids = insertAll(defaults)
        return defaults.mapIndexed { index, budget -> budget.copy(id = ids[index]) }
    }

    override suspend fun updateSpent(categoryId: Long, month: String, amountPaise: Long): Int {
        val entity = budgetDao.getByCategoryAndMonth(categoryId, month)
        if (entity != null) {
            val updated = entity.copy(
                spentPaise = entity.spentPaise + amountPaise,
                updatedAt = System.currentTimeMillis()
            )
            return budgetDao.update(updated)
        }
        return 0
    }

    override suspend fun getBudgetProgress(month: String, categoryId: Long): BudgetProgress? {
        val entity = budgetDao.getByCategoryAndMonth(categoryId, month) ?: return null
        val budget = entity.toDomain()
        return BudgetProgress.fromBudget(budget)
    }

    override suspend fun getMonthlyBudgetProgress(month: String): List<BudgetProgress> {
        val budgets = budgetDao.getByMonth(month).firstOrNull().orEmpty()
        return budgets.map { BudgetProgress.fromBudget(it.toDomain()) }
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