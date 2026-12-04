package com.prasoon.ledgerly.data.fake

import com.prasoon.ledgerly.domain.enums.BudgetRepository
import com.prasoon.ledgerly.domain.model.Budget
import com.prasoon.ledgerly.domain.model.BudgetProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.SharingStarted
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeBudgetRepository @Inject constructor(
    private val transactionRepository: FakeTransactionRepository
) : BudgetRepository {

    private val idGenerator = java.util.concurrent.atomic.AtomicLong(1000)
    private val _budgets = MutableStateFlow<MutableMap<Long, Budget>>(mutableMapOf())

    val budgetsFlow = _budgets
        .map { it.values.toList() }
        .distinctUntilChanged()
        .shareIn(
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate),
            SharingStarted.WhileSubscribed(),
            emptyList()
        )

    override suspend fun getById(id: Long): Budget? {
        delay(10)
        return _budgets.value[id]
    }

    override fun observeByMonth(month: String): Flow<List<Budget>> {
        return budgetsFlow.map { it.filter { it.month == month } }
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
        val existing = _budgets.value.values.filter { it.month == month }
        if (existing.isNotEmpty()) return existing.toList()

        val defaults = listOf(
            Budget(categoryId = 1, month = month, limitPaise = 1500000), // Food: ₹15,000
            Budget(categoryId = 2, month = month, limitPaise = 500000),  // Transport: ₹5,000
            Budget(categoryId = 3, month = month, limitPaise = 300000),  // Shopping: ₹3,000
            Budget(categoryId = 4, month = month, limitPaise = 400000),  // Bills: ₹4,000
            Budget(categoryId = 5, month = month, limitPaise = 100000),  // Entertainment: ₹1,000
            Budget(categoryId = 6, month = month, limitPaise = 200000),  // Health: ₹2,000
            Budget(categoryId = 8, month = month, limitPaise = 800000),  // Groceries: ₹8,000
            Budget(categoryId = 10, month = month, limitPaise = 200000), // Transfers: ₹2,000
        )

        return insertAll(defaults)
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
}