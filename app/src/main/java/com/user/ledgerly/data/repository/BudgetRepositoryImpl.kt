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
        // No seeded default budgets: users set limits manually.
        return budgetDao.getByMonth(month).firstOrNull().orEmpty().map { it.toDomain() }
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

    override fun observeMonthlyLimit(): Flow<Long?> {
        return observeMonthlyLimit(currentIstMonthKey())
    }

    override fun observeMonthlyLimit(month: String): Flow<Long?> {
        val normalizedMonth = month.trim().ifEmpty { currentIstMonthKey() }
        return budgetDao.getByMonth(normalizedMonth).map { entities ->
            entities.firstOrNull { it.categoryId == GLOBAL_LIMIT_CATEGORY_ID }
                ?.limitPaise
                ?.takeIf { it > 0L }
        }
    }

    override suspend fun setMonthlyLimit(limitPaise: Long) {
        setMonthlyLimit(currentIstMonthKey(), limitPaise)
    }

    override suspend fun setMonthlyLimit(month: String, limitPaise: Long) {
        val normalizedMonth = month.trim().ifEmpty { currentIstMonthKey() }
        val sanitized = limitPaise.coerceAtLeast(0L)
        if (sanitized == 0L) {
            clearMonthlyLimit(normalizedMonth)
            return
        }
        val existing = budgetDao.getByCategoryAndMonth(GLOBAL_LIMIT_CATEGORY_ID, normalizedMonth)
        if (existing != null) {
            budgetDao.update(
                existing.copy(
                    limitPaise = sanitized,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            budgetDao.insert(
                BudgetEntity(
                    categoryId = GLOBAL_LIMIT_CATEGORY_ID,
                    month = normalizedMonth,
                    limitPaise = sanitized,
                    spentPaise = 0L
                )
            )
        }
    }

    override suspend fun clearMonthlyLimit() {
        clearMonthlyLimit(currentIstMonthKey())
    }

    override suspend fun clearMonthlyLimit(month: String) {
        val normalizedMonth = month.trim().ifEmpty { currentIstMonthKey() }
        val existing = budgetDao.getByCategoryAndMonth(GLOBAL_LIMIT_CATEGORY_ID, normalizedMonth)
        if (existing != null) {
            budgetDao.delete(existing)
        }
    }

    private fun currentIstMonthKey(): String {
        return java.time.YearMonth.now(IST_ZONE).toString()
    }

    override fun observeCategoryBudgets(): Flow<List<com.user.ledgerly.domain.model.CategoryBudget>> {
        return budgetDao.getByMonth(GLOBAL_LIMIT_MONTH).map { entities ->
            entities
                .filter { it.categoryId > 0L && it.limitPaise > 0L }
                .map {
                    com.user.ledgerly.domain.model.CategoryBudget(
                        categoryId = it.categoryId,
                        limitPaise = it.limitPaise
                    )
                }
        }
    }

    override suspend fun setCategoryLimit(categoryId: Long, limitPaise: Long) {
        if (categoryId <= 0L) return
        val sanitized = limitPaise.coerceAtLeast(0L)
        if (sanitized == 0L) {
            clearCategoryLimit(categoryId)
            return
        }
        val existing = budgetDao.getByCategoryAndMonth(categoryId, GLOBAL_LIMIT_MONTH)
        if (existing != null) {
            budgetDao.update(
                existing.copy(
                    limitPaise = sanitized,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            budgetDao.insert(
                BudgetEntity(
                    categoryId = categoryId,
                    month = GLOBAL_LIMIT_MONTH,
                    limitPaise = sanitized,
                    spentPaise = 0L
                )
            )
        }
    }

    override suspend fun clearCategoryLimit(categoryId: Long) {
        val existing = budgetDao.getByCategoryAndMonth(categoryId, GLOBAL_LIMIT_MONTH)
        if (existing != null) {
            budgetDao.delete(existing)
        }
    }

    companion object {
        const val GLOBAL_LIMIT_CATEGORY_ID = 0L
        const val GLOBAL_LIMIT_MONTH = "GLOBAL"
        private val IST_ZONE: java.time.ZoneId = java.time.ZoneId.of("Asia/Kolkata")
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