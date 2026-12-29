package com.user.ledgerly.data.fake

import com.user.ledgerly.domain.enums.BudgetRepository
import com.user.ledgerly.domain.model.Budget
import com.user.ledgerly.domain.model.BudgetProgress
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeBudgetRepository @Inject constructor(
    private val transactionRepository: FakeTransactionRepository
) : BudgetRepository {

    private val idGenerator = java.util.concurrent.atomic.AtomicLong(1000)
    private val _budgets = MutableStateFlow<MutableMap<Long, Budget>>(mutableMapOf())
    private val _monthlyLimitPaise = MutableStateFlow<Long?>(null)

    val budgetsFlow: Flow<List<Budget>> = _budgets
        .map { it.values.toList() }
        .distinctUntilChanged()

    override suspend fun getById(id: Long): Budget? {
        delay(10)
        return _budgets.value[id]
    }

    override fun observeByMonth(month: String): Flow<List<Budget>> {
        return budgetsFlow.map { it.filter { budget -> budget.month == month } }
    }

    override fun observeAll(): Flow<List<Budget>> = budgetsFlow

    override suspend fun insert(budget: Budget): Long {
        delay(10)
        val id = if (budget.id == 0L) idGenerator.incrementAndGet() else budget.id
        val newBudget = budget.copy(id = id)
        _budgets.value = _budgets.value.toMutableMap().apply { put(id, newBudget) }
        return id
    }

    override suspend fun insertAll(budgets: List<Budget>): List<Long> {
        delay(10)
        return budgets.map { b ->
            val id = if (b.id == 0L) idGenerator.incrementAndGet() else b.id
            val newBudget = b.copy(id = id)
            _budgets.value = _budgets.value.toMutableMap().apply { put(id, newBudget) }
            id
        }
    }

    override suspend fun update(budget: Budget): Int {
        delay(10)
        return if (_budgets.value.containsKey(budget.id)) {
            _budgets.value = _budgets.value.toMutableMap().apply {
                put(budget.id, budget.copy(updatedAt = System.currentTimeMillis()))
            }
            1
        } else 0
    }

    override suspend fun delete(id: Long): Int {
        delay(10)
        return if (_budgets.value.remove(id) != null) 1 else 0
    }

    override suspend fun deleteByMonth(month: String): Int {
        delay(10)
        val toRemove = _budgets.value.values.filter { it.month == month }.map { it.id }
        toRemove.forEach { _budgets.value.remove(it) }
        return toRemove.size
    }

    override suspend fun getOrCreateDefaults(month: String): List<Budget> {
        delay(10)
        return _budgets.value.values.filter { it.month == month }.toList()
    }

    override suspend fun updateSpent(categoryId: Long, month: String, amountPaise: Long): Int {
        delay(10)
        val current = _budgets.value.values.find { it.categoryId == categoryId && it.month == month }
        if (current != null) {
            val updated = current.copy(spentPaise = current.spentPaise + amountPaise)
            val map = _budgets.value.toMutableMap()
            map[updated.id] = updated
            _budgets.value = map
            return 1
        }
        return 0
    }

    override suspend fun getBudgetProgress(month: String, categoryId: Long): BudgetProgress? {
        delay(10)
        val budget = _budgets.value.values.find { it.categoryId == categoryId && it.month == month }
        return budget?.let { BudgetProgress.fromBudget(it) }
    }

    override suspend fun getMonthlyBudgetProgress(month: String): List<BudgetProgress> {
        delay(10)
        val budgets = _budgets.value.values.filter { it.month == month }
        return budgets.map { BudgetProgress.fromBudget(it) }
    }

    override fun observeMonthlyLimit(): Flow<Long?> = _monthlyLimitPaise

    override suspend fun setMonthlyLimit(limitPaise: Long) {
        _monthlyLimitPaise.value = limitPaise.takeIf { it > 0L }
    }

    override suspend fun clearMonthlyLimit() {
        _monthlyLimitPaise.value = null
    }

    private val _categoryLimits = MutableStateFlow<Map<Long, Long>>(emptyMap())

    override fun observeCategoryBudgets(): Flow<List<com.user.ledgerly.domain.model.CategoryBudget>> =
        _categoryLimits.map { map ->
            map.entries.map { (catId, limit) ->
                com.user.ledgerly.domain.model.CategoryBudget(categoryId = catId, limitPaise = limit)
            }
        }

    override suspend fun setCategoryLimit(categoryId: Long, limitPaise: Long) {
        if (categoryId <= 0L) return
        _categoryLimits.value = if (limitPaise > 0L) {
            _categoryLimits.value + (categoryId to limitPaise)
        } else {
            _categoryLimits.value - categoryId
        }
    }

    override suspend fun clearCategoryLimit(categoryId: Long) {
        _categoryLimits.value = _categoryLimits.value - categoryId
    }
}
