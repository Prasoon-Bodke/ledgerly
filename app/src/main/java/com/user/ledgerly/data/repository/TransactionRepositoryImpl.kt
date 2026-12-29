package com.user.ledgerly.data.repository

import com.user.ledgerly.data.dao.TransactionDao
import com.user.ledgerly.data.entity.TransactionEntity
import com.user.ledgerly.domain.enums.TransactionFilter
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.CategoryTotal
import com.user.ledgerly.domain.model.MerchantTotal
import com.user.ledgerly.domain.model.MonthSummary
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val transactionDao: TransactionDao
) : TransactionRepository {

    override suspend fun getById(id: Long): Transaction? {
        return transactionDao.getById(id).first()?.toDomain()
    }

    override fun observeAll(filter: TransactionFilter): Flow<List<Transaction>> {
        val start = filter.startDate
        val end = filter.endDate
        val source: Flow<List<TransactionEntity>> = when {
            !filter.searchQuery.isNullOrBlank() ->
                transactionDao.searchTransactions("%${filter.searchQuery}%", SOURCE_LIMIT)
            start != null && end != null ->
                transactionDao.getByDateRange(start, end)
            else -> transactionDao.getAllPaged(SOURCE_LIMIT, 0)
        }
        return source.map { entities ->
            entities
                .map { it.toDomain() }
                .filter { applyFilter(it, filter) }
                .sortedWith(comparatorFor(filter))
                .drop(filter.offset)
                .take(filter.limit)
        }
    }

    override fun observeByMonth(month: String, filter: TransactionFilter): Flow<List<Transaction>> {
        return transactionDao
            .getByDateRange(parseMonthStart(month), parseMonthEnd(month))
            .map { entities ->
                entities
                    .map { it.toDomain() }
                    .filter { applyFilter(it, filter) }
                    .sortedWith(comparatorFor(filter))
                    .drop(filter.offset)
                    .take(filter.limit)
            }
    }

    override suspend fun insert(transaction: Transaction): Long =
        transactionDao.insert(transaction.toEntity())

    override suspend fun insertAll(transactions: List<Transaction>): List<Long> =
        transactionDao.insertAll(transactions.map { it.toEntity() })

    override suspend fun update(transaction: Transaction): Int =
        transactionDao.update(transaction.toEntity())

    override suspend fun delete(id: Long): Int = transactionDao.deleteById(id)

    override suspend fun deleteAll(ids: List<Long>): Int {
        var count = 0
        ids.forEach { id -> count += transactionDao.deleteById(id) }
        return count
    }

    override suspend fun getByUpiRef(upiRef: String): Transaction? =
        transactionDao.getByUpiRefNo(upiRef).first()?.toDomain()

    suspend fun getBySourceAndSourceId(source: String, sourceId: String): Transaction? =
        transactionDao.getBySourceAndSourceId(source, sourceId)?.toDomain()

    suspend fun deleteBySource(source: String): Int =
        transactionDao.deleteBySource(source)

    override suspend fun getTotalExpenseInRange(start: Long, end: Long): Long =
        transactionDao.getTotalExpenseInRange(start, end) ?: 0L

    override suspend fun getTotalIncomeInRange(start: Long, end: Long): Long =
        transactionDao.getTotalIncomeInRange(start, end) ?: 0L

    override suspend fun getMonthlySummaries(months: Int): List<MonthSummary> {
        val expenses = transactionDao.getMonthlyExpenseSummaries(months).associateBy { it.month }
        val income = transactionDao.getMonthlyIncomeSummaries(months).associateBy { it.month }
        val allMonths = (expenses.keys + income.keys).sortedDescending().take(months)
        return allMonths.map { month ->
            val spentPaise = expenses[month]?.total ?: 0L
            val receivedPaise = income[month]?.total ?: 0L
            MonthSummary(
                month = month,
                totalIncomePaise = receivedPaise,
                totalExpensePaise = spentPaise,
                netPaise = receivedPaise - spentPaise,
                transactionCount = 0,
                spentPaise = spentPaise,
                receivedPaise = receivedPaise,
                limitPaise = null,
                remainingPaise = null,
                usedPercent = null
            )
        }
    }

    override suspend fun getCategoryTotals(
        start: Long,
        end: Long,
        isExpense: Boolean
    ): List<CategoryTotal> {
        val summaries = transactionDao.getCategoryExpenseSummary(start, end).first()
        val totalAmount = summaries.sumOf { it.total }
        return summaries.map { summary ->
            CategoryTotal(
                categoryId = summary.categoryId,
                categoryName = getCategoryName(summary.categoryId),
                categoryIcon = getCategoryIcon(summary.categoryId),
                categoryColor = getCategoryColor(summary.categoryId),
                totalPaise = summary.total,
                transactionCount = 0,
                percentage = if (totalAmount > 0) {
                    (summary.total.toFloat() / totalAmount.toFloat()) * 100f
                } else {
                    0f
                }
            )
        }.sortedByDescending { it.totalPaise }
    }

    override suspend fun getMerchantTotals(
        start: Long,
        end: Long,
        isExpense: Boolean,
        limit: Int
    ): List<MerchantTotal> {
        return transactionDao.getMerchantTotals(start, end, limit).map { summary ->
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

    override suspend fun searchMerchants(query: String, limit: Int): List<String> =
        transactionDao.searchMerchants("%$query%", limit)

    private fun applyFilter(transaction: Transaction, filter: TransactionFilter): Boolean {
        val minAmount = filter.minAmountPaise
        val maxAmount = filter.maxAmountPaise
        val source = filter.source
        val isExpense = filter.isExpense
        return (filter.categoryIds.isEmpty() ||
            transaction.categoryId?.let { it in filter.categoryIds } == true) &&
            (filter.accountIds.isEmpty() ||
                filter.accountIds.any { it.toString() == transaction.accountLast4 }) &&
            (filter.paymentAppIds.isEmpty() ||
                transaction.paymentApp?.let { it in filter.paymentAppIds } == true) &&
            (isExpense == null || transaction.derivedIsExpense == isExpense) &&
            (minAmount == null || transaction.amountPaise >= minAmount) &&
            (maxAmount == null || transaction.amountPaise <= maxAmount) &&
            (source.isNullOrBlank() || transaction.source == source)
    }

    private fun comparatorFor(filter: TransactionFilter): Comparator<Transaction> {
        return when (filter.sortBy) {
            com.user.ledgerly.domain.enums.SortBy.DATE_ASC ->
                compareBy { transaction: Transaction -> transaction.timestamp }
            com.user.ledgerly.domain.enums.SortBy.DATE_DESC ->
                compareByDescending { transaction: Transaction -> transaction.timestamp }
            com.user.ledgerly.domain.enums.SortBy.AMOUNT_ASC ->
                compareBy { transaction: Transaction -> transaction.amountPaise }
            com.user.ledgerly.domain.enums.SortBy.AMOUNT_DESC ->
                compareByDescending { transaction: Transaction -> transaction.amountPaise }
            com.user.ledgerly.domain.enums.SortBy.NAME_ASC ->
                compareBy { transaction: Transaction -> transaction.displayName }
            com.user.ledgerly.domain.enums.SortBy.NAME_DESC ->
                compareByDescending { transaction: Transaction -> transaction.displayName }
        }
    }

    private fun parseMonthStart(month: String): Long {
        val parts = month.split("-")
        val calendar = java.util.Calendar.getInstance()
        calendar.set(parts[0].toInt(), parts[1].toInt() - 1, 1, 0, 0, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private fun parseMonthEnd(month: String): Long {
        val parts = month.split("-")
        val calendar = java.util.Calendar.getInstance()
        calendar.set(parts[0].toInt(), parts[1].toInt() - 1, 1, 0, 0, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        calendar.add(java.util.Calendar.MONTH, 1)
        calendar.add(java.util.Calendar.MILLISECOND, -1)
        return calendar.timeInMillis
    }

    private fun getCategoryName(id: Long): String = when (id) {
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

    private fun getCategoryIcon(id: Long): String = when (id) {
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

    private fun getCategoryColor(id: Long): Int = when (id) {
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

    private companion object {
        const val SOURCE_LIMIT = 5_000
    }
}

private fun TransactionEntity.toDomain(): Transaction = Transaction(
    id = id,
    upiRef = upiRefNo ?: "",
    amountPaise = amountPaise,
    currency = currency,
    timestamp = timestamp,
    bankName = paymentApp,
    categoryId = categoryId,
    notes = note,
    source = source,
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
    isRecurring = isRecurring,
    sourceId = sourceId,
    categoryLockedByUser = categoryLockedByUser
)

private fun Transaction.toEntity(): TransactionEntity = TransactionEntity(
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
    sourceId = sourceId,
    note = note,
    isRecurring = isRecurring,
    categoryLockedByUser = categoryLockedByUser,
    createdAt = createdAt,
    updatedAt = updatedAt
)
