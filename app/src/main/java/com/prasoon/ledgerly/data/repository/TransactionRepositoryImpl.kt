package com.prasoon.ledgerly.data.repository

import com.prasoon.ledgerly.data.dao.TransactionDao
import com.prasoon.ledgerly.data.entity.TransactionEntity
import com.prasoon.ledgerly.domain.enums.TransactionFilter
import com.prasoon.ledgerly.domain.enums.TransactionRepository
import com.prasoon.ledgerly.domain.model.CategoryTotal
import com.prasoon.ledgerly.domain.model.MerchantTotal
import com.prasoon.ledgerly.domain.model.MonthSummary
import com.prasoon.ledgerly.domain.model.Transaction
import com.prasoon.ledgerly.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val transactionDao: TransactionDao
) : TransactionRepository {

    override suspend fun getById(id: Long): Transaction? {
        val entity = transactionDao.getById(id).firstOrNull()
        return entity?.toDomain()
    }

    override fun observeAll(filter: TransactionFilter): Flow<List<Transaction>> {
        val daoFlow: Flow<List<TransactionEntity>>
        return when {
            filter.searchQuery?.isNotBlank() == true -> {
                val query = "%${filter.searchQuery}%"
                transactionDao.searchTransactions(query, filter.limit).map { entities ->
                    entities.map { it.toDomain() }
                        .filter { applyFilter(it, filter) }
                        .take(filter.limit)
                }
            }
            filter.startDate != null && filter.endDate != null -> {
                transactionDao.getByDateRange(filter.startDate!!, filter.endDate!!).map { entities ->
                    entities.map { it.toDomain() }
                        .filter { applyFilter(it, filter) }
                        .sortedByDescending { it.timestamp }
                        .drop(filter.offset)
                        .take(filter.limit)
                }
            }
            else -> {
                transactionDao.getAllPaged(filter.limit + filter.offset, 0).map { entities ->
                    entities.map { it.toDomain() }
                        .filter { applyFilter(it, filter) }
                        .sortedByDescending { it.timestamp }
                        .drop(filter.offset)
                        .take(filter.limit)
                }
            }
        }
    }

    override fun observeByMonth(month: String, filter: TransactionFilter): Flow<List<Transaction>> {
        val startTime = parseMonthStart(month)
        val endTime = parseMonthEnd(month)
        return transactionDao.getByDateRange(startTime, endTime).map { entities ->
            entities.map { it.toDomain() }
                .filter { applyFilter(it, filter) }
                .sortedByDescending { it.timestamp }
                .drop(filter.offset)
                .take(filter.limit)
        }
    }

    override suspend fun insert(transaction: Transaction): Long {
        return transactionDao.insert(transaction.toEntity())
    }

    override suspend fun insertAll(transactions: List<Transaction>): List<Long> {
        return transactionDao.insertAll(transactions.map { it.toEntity() })
    }

    override suspend fun update(transaction: Transaction): Int {
        return transactionDao.update(transaction.toEntity())
    }

    override suspend fun delete(id: Long): Int {
        return transactionDao.deleteById(id)
    }

    override suspend fun deleteAll(ids: List<Long>): Int {
        var count = 0
        for (id in ids) {
            count += transactionDao.deleteById(id)
        }
        return count
    }

    override suspend fun getByUpiRef(upiRef: String): Transaction? {
        return transactionDao.getByUpiRefNo(upiRef).firstOrNull()?.toDomain()
    }

    override suspend fun getTotalExpenseInRange(start: Long, end: Long): Long {
        return transactionDao.getTotalExpenseInRange(start, end) ?: 0L
    }

    override suspend fun getTotalIncomeInRange(start: Long, end: Long): Long {
        return transactionDao.getTotalIncomeInRange(start, end) ?: 0L
    }

    override suspend fun getMonthlySummaries(months: Int): List<MonthSummary> {
        val expenseSummaries = transactionDao.getMonthlyExpenseSummaries(months)
        val incomeSummaries = transactionDao.getMonthlyIncomeSummaries(months).associateBy { it.month }

        return expenseSummaries.map { exp ->
            val inc = incomeSummaries[exp.month]?.total ?: 0L
            MonthSummary(
                month = exp.month,
                totalIncomePaise = inc,
                totalExpensePaise = exp.total,
                netPaise = inc - exp.total,
                transactionCount = 0 // Would need separate query
            )
        }
    }

    override suspend fun getCategoryTotals(start: Long, end: Long, isExpense: Boolean): List<CategoryTotal> {
        val type = if (isExpense) "DEBIT" else "CREDIT"
        val summaries = transactionDao.getCategoryTotals(start, end)
        // Note: Category names would need join with category table
        return summaries.map { summary ->
            CategoryTotal(
                categoryId = summary.categoryId,
                categoryName = getCategoryName(summary.categoryId),
                categoryIcon = getCategoryIcon(summary.categoryId),
                categoryColor = getCategoryColor(summary.categoryId),
                totalPaise = summary.total,
                transactionCount = 0,
                percentage = 0f
            )
        }
    }

    override suspend fun getMerchantTotals(start: Long, end: Long, isExpense: Boolean, limit: Int): List<MerchantTotal> {
        val type = if (isExpense) "DEBIT" else "CREDIT"
        val summaries = transactionDao.getMerchantTotals(start, end, limit)
        return summaries.map { summary ->
            MerchantTotal(
                merchantName = summary.merchant,
                merchantVpa = null,
                totalPaise = summary.total,
                transactionCount = summary.count,
                lastTransactionAt = summary.lastTx,
                categoryId = summary.categoryId,
                categoryName = summary.categoryId?.let { getCategoryName(it) }
            )
        }
    }

    override suspend fun searchMerchants(query: String, limit: Int): List<String> {
        return transactionDao.searchMerchants("%$query%", limit)
    }

    /**
     * Get total expenses for a category in a specific month
     */
    suspend fun getCategoryExpenseByMonth(categoryId: Long, monthStart: Long, monthEnd: Long): Long {
        val expenses = transactionDao.getByDateRangeAndCategory(monthStart, monthEnd, categoryId)
            .first()
            .filter { it.derivedIsExpense }
            .sumOf { it.amountPaise }
        return expenses
    }

    private fun applyFilter(tx: Transaction, filter: TransactionFilter): Boolean {
        return (filter.categoryIds.isEmpty() || tx.categoryId?.let { it in filter.categoryIds } == true) &&
               (filter.accountIds.isEmpty() || tx.accountLast4?.let { it in filter.accountIds } == true) &&
               (filter.paymentAppIds.isEmpty() || tx.paymentApp?.let { it in filter.paymentAppIds } == true) &&
               (filter.isExpense == null || tx.derivedIsExpense == filter.isExpense) &&
               (filter.minAmountPaise == null || tx.amountPaise >= filter.minAmountPaise!!) &&
               (filter.maxAmountPaise == null || tx.amountPaise <= filter.maxAmountPaise!!) &&
               (filter.source?.isBlank() == true || tx.source == filter.source) &&
               (filter.searchQuery?.isBlank() == true || matchesSearch(tx, filter.searchQuery!!))
    }

    private fun matchesSearch(tx: Transaction, query: String): Boolean {
        val lowerQuery = query.lowercase()
        return tx.displayName.lowercase().contains(lowerQuery) ||
               tx.merchantRaw?.lowercase().contains(lowerQuery) == true ||
               tx.merchantClean?.lowercase().contains(lowerQuery) == true ||
               tx.note?.lowercase().contains(lowerQuery) == true ||
               tx.upiRefNo?.lowercase().contains(lowerQuery) == true ||
               tx.upiRef.lowercase().contains(lowerQuery) ||
               tx.accountLast4?.lowercase().contains(lowerQuery) == true ||
               tx.paymentApp?.lowercase().contains(lowerQuery) == true
    }

    private fun parseMonthStart(month: String): Long {
        val parts = month.split("-")
        val year = parts[0].toInt()
        val monthOfYear = parts[1].toInt()
        val cal = java.util.Calendar.getInstance()
        cal.set(year, monthOfYear - 1, 1, 0, 0, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun parseMonthEnd(month: String): Long {
        val parts = month.split("-")
        val year = parts[0].toInt()
        val monthOfYear = parts[1].toInt()
        val cal = java.util.Calendar.getInstance()
        cal.set(year, monthOfYear, 1, 0, 0, 0)
        cal.add(java.util.Calendar.MILLISECOND, -1)
        return cal.timeInMillis
    }

    // Placeholder methods - would need category repository for real names
    private fun getCategoryName(categoryId: Long): String {
        return when (categoryId) {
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

    private fun getCategoryIcon(categoryId: Long): String {
        return when (categoryId) {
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

    private fun getCategoryColor(categoryId: Long): Int {
        return when (categoryId) {
            1L -> 0xFFE91E63
            2L -> 0xFF2196F3
            3L -> 0xFF9C27B0
            4L -> 0xFFFF9800
            5L -> 0xFF673AB7
            6L -> 0xFFF44336
            7L -> 0xFF3F51B5
            8L -> 0xFF4CAF50
            9L -> 0xFF795548
            10L -> 0xFF9E9E9E
            else -> 0xFF607D8B
        }
    }
}

// Mapping extensions
private fun Transaction.toEntity(): TransactionEntity {
    return TransactionEntity(
        id = id,
        upiRefNo = upiRefNo,
        amountPaise = amountPaise,
        currency = currency,
        type = type,
        timestamp = timestamp,
        merchantRaw = merchantRaw,
        merchantClean = merchantClean,
        categoryId = categoryId,
        accountLast4 = accountLast4,
        paymentApp = paymentApp,
        source = source,
        note = note,
        isRecurring = isRecurring,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

private fun TransactionEntity.toDomain(): Transaction {
    return Transaction(
        id = id,
        upiRef = upiRefNo ?: "",
        amountPaise = amountPaise,
        currency = currency,
        timestamp = timestamp,
        senderName = null,
        senderVpa = null,
        receiverName = null,
        receiverVpa = null,
        bankName = paymentApp,
        accountId = null,
        categoryId = categoryId,
        notes = note,
        source = source,
        rawTextHash = null,
        isExpense = type == TransactionType.DEBIT,
        createdAt = createdAt,
        updatedAt = updatedAt,
        type = type,
        merchantRaw = merchantRaw,
        merchantClean = merchantClean,
        upiRefNo = upiRefNo,
        accountLast4 = accountLast4,
        paymentApp = paymentApp,
        note = note,
        isRecurring = isRecurring
    )
}