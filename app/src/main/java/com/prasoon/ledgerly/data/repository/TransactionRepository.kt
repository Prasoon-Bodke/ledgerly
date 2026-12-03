package com.prasoon.ledgerly.data.repository

import com.prasoon.ledgerly.data.dao.TransactionDao
import com.prasoon.ledgerly.data.entity.TransactionEntity
import com.prasoon.ledgerly.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepository @Inject constructor(
    private val transactionDao: TransactionDao
) {
    fun getAllTransactions(): Flow<List<Transaction>> =
        transactionDao.getAllPaged(100, 0).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getTransactionsPaged(limit: Int, offset: Int): Flow<List<Transaction>> =
        transactionDao.getAllPaged(limit, offset).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getTransactionsByDateRange(startTime: Long, endTime: Long): Flow<List<Transaction>> =
        transactionDao.getByDateRange(startTime, endTime).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getTransactionsByAccount(accountId: Long): Flow<List<Transaction>> =
        transactionDao.getByAccountId(accountId).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getTransactionsByCategory(categoryId: Long): Flow<List<Transaction>> =
        transactionDao.getByCategoryId(categoryId).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getTransactionsByType(isExpense: Boolean): Flow<List<Transaction>> =
        transactionDao.getByType(isExpense).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getByUpiRef(upiRef: String): Flow<Transaction?> =
        transactionDao.getByUpiRef(upiRef).map { it?.let { entityToDomain(it) } }

    suspend fun insertAll(transactions: List<Transaction>): List<Long> =
        transactionDao.insertAll(transactions.map { domainToEntity(it) })

    suspend fun insert(transaction: Transaction): Long =
        transactionDao.insert(domainToEntity(transaction))

    suspend fun update(transaction: Transaction): Int =
        transactionDao.update(domainToEntity(transaction))

    suspend fun delete(transaction: Transaction): Int =
        transactionDao.delete(domainToEntity(transaction))

    suspend fun deleteById(id: Long): Int =
        transactionDao.deleteById(id)

    suspend fun getTotalExpenseInRange(startTime: Long, endTime: Long): Long =
        transactionDao.getTotalExpenseInRange(startTime, endTime) ?: 0L

    suspend fun getTotalIncomeInRange(startTime: Long, endTime: Long): Long =
        transactionDao.getTotalIncomeInRange(startTime, endTime) ?: 0L

    suspend fun getMonthlyExpenseSummary(): List<TransactionDao.MonthlySummary> =
        transactionDao.getMonthlyExpenseSummary()

    suspend fun getMonthlyIncomeSummary(): List<TransactionDao.MonthlySummary> =
        transactionDao.getMonthlyIncomeSummary()

    suspend fun getCategoryExpenseSummary(startTime: Long, endTime: Long): List<TransactionDao.CategorySummary> =
        transactionDao.getCategoryExpenseSummary(startTime, endTime)

    suspend fun getTotalCount(): Int =
        transactionDao.getTotalCount()

    suspend fun getByUpiRefs(upiRefs: List<String>): List<Transaction> =
        transactionDao.getByUpiRefs(upiRefs).map { entityToDomain(it) }

    suspend fun getByDateRangeList(startTime: Long, endTime: Long): List<Transaction> =
        transactionDao.getByDateRange(startTime, endTime).map { entityToDomain(it) }

    suspend fun getTransactionCountInRange(startTime: Long, endTime: Long, isExpense: Boolean): Int {
        val transactions = transactionDao.getByDateRange(startTime, endTime)
        return transactions.count { it.isExpense == isExpense }
    }

    suspend fun getMonthlySummaries(months: Int): List<com.prasoon.ledgerly.domain.model.MonthSummary> {
        val summaries = transactionDao.getMonthlyExpenseSummaries(months)
        return summaries.map { s ->
            com.prasoon.ledgerly.domain.model.MonthSummary(
                month = s.month,
                totalIncomePaise = transactionDao.getMonthlyIncomeSummaries(months)
                    .find { it.month == s.month }?.total ?: 0L,
                totalExpensePaise = s.total,
                netPaise = (transactionDao.getMonthlyIncomeSummaries(months)
                    .find { it.month == s.month }?.total ?: 0L) - s.total,
                transactionCount = 0 // Not tracked in this summary
            )
        }.sortedByDescending { it.month }
    }

    suspend fun getCategoryExpenseSummary(startTime: Long, endTime: Long, isExpense: Boolean): List<com.prasoon.ledgerly.domain.model.CategoryTotal> {
        val summaries = transactionDao.getCategoryExpenseSummary(startTime, endTime)
        val totalAmount = summaries.sumOf { it.total }
        return summaries.map { s ->
            com.prasoon.ledgerly.domain.model.CategoryTotal(
                categoryId = s.categoryId,
                categoryName = getCategoryName(s.categoryId),
                categoryIcon = getCategoryIcon(s.categoryId),
                categoryColor = getCategoryColor(s.categoryId),
                totalPaise = s.total,
                transactionCount = 0,
                percentage = if (totalAmount > 0) (s.total.toFloat() / totalAmount) * 100f else 0f
            )
        }.sortedByDescending { it.totalPaise }
    }

    suspend fun getMerchantTotals(startTime: Long, endTime: Long, isExpense: Boolean, limit: Int): List<com.prasoon.ledgerly.domain.model.MerchantTotal> {
        val summaries = transactionDao.getMerchantTotals(startTime, endTime, limit)
        return summaries.map { s ->
            com.prasoon.ledgerly.domain.model.MerchantTotal(
                merchantName = s.merchant,
                merchantVpa = null,
                totalPaise = s.total,
                transactionCount = s.count,
                lastTransactionAt = s.lastTx,
                categoryId = s.categoryId,
                categoryName = s.categoryId?.let { getCategoryName(it) }
            )
        }
    }

    suspend fun getCurrentMonthBudget(): com.prasoon.ledgerly.domain.model.Budget {
        val monthKey = getCurrentMonthKey()
        // Return default budget for now - in real app would query budgets
        return com.prasoon.ledgerly.domain.model.Budget(
            id = 0,
            categoryId = 0,
            month = monthKey,
            limitPaise = 3000000L, // ₹30,000 default
            spentPaise = 0L
        )
    }

    private fun getCurrentMonthKey(): String {
        val cal = Calendar.getInstance()
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH) + 1}"
    }

    private fun getCategoryName(id: Long): String {
        return when (id) {
            1L -> "Food & Dining"
            2L -> "Transport"
            3L -> "Shopping"
            4L -> "Bills & Utilities"
            5L -> "Entertainment"
            6L -> "Health & Fitness"
            7L -> "Education"
            8L -> "Groceries"
            9L -> "Rent"
            10L -> "Other"
            else -> "Unknown"
        }
    }

    private fun getCategoryIcon(id: Long): String {
        return when (id) {
            1L -> "restaurant"
            2L -> "directions_car"
            3L -> "shopping_bag"
            4L -> "receipt"
            5L -> "movie"
            6L -> "local_hospital"
            7L -> "school"
            8L -> "shopping_cart"
            9L -> "home"
            10L -> "more_horiz"
            else -> "help"
        }
    }

    private fun getCategoryColor(id: Long): Int {
        return when (id) {
            1L -> 0xFFE91E63.toInt()
            2L -> 0xFF2196F3.toInt()
            3L -> 0xFF9C27B0.toInt()
            4L -> 0xFFFF9800.toInt()
            5L -> 0xFF673AB7.toInt()
            6L -> 0xFFF44336.toInt()
            7L -> 0xFF3F51B5.toInt()
            8L -> 0xFF4CAF50.toInt()
            9L -> 0xFF795548.toInt()
            10L -> 0xFF9E9E9E.toInt()
            else -> 0xFF607D8B.toInt()
        }
    }

    private fun entityToDomain(entity: TransactionEntity): Transaction =
        Transaction(
            id = entity.id,
            upiRef = entity.upiRef,
            amountPaise = entity.amountPaise,
            currency = entity.currency,
            timestamp = entity.timestamp,
            senderName = entity.senderName,
            senderVpa = entity.senderVpa,
            receiverName = entity.receiverName,
            receiverVpa = entity.receiverVpa,
            bankName = entity.bankName,
            accountId = entity.accountId,
            categoryId = entity.categoryId,
            notes = entity.notes,
            source = entity.source,
            rawTextHash = entity.rawTextHash,
            isExpense = entity.isExpense,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt
        )

    private fun domainToEntity(domain: Transaction): TransactionEntity =
        TransactionEntity(
            id = domain.id,
            upiRef = domain.upiRef,
            amountPaise = domain.amountPaise,
            currency = domain.currency,
            timestamp = domain.timestamp,
            senderName = domain.senderName,
            senderVpa = domain.senderVpa,
            receiverName = domain.receiverName,
            receiverVpa = domain.receiverVpa,
            bankName = domain.bankName,
            accountId = domain.accountId,
            categoryId = domain.categoryId,
            notes = domain.notes,
            source = domain.source,
            rawTextHash = domain.rawTextHash,
            isExpense = domain.isExpense,
            createdAt = domain.createdAt,
            updatedAt = domain.updatedAt
        )
}