package com.user.ledgerly.domain.enums

import com.user.ledgerly.domain.model.CategoryTotal
import com.user.ledgerly.domain.model.MerchantTotal
import com.user.ledgerly.domain.model.MonthSummary
import com.user.ledgerly.domain.model.Transaction
import kotlinx.coroutines.flow.Flow

data class TransactionFilter(
    val startDate: Long? = null,
    val endDate: Long? = null,
    val categoryIds: List<Long> = emptyList(),
    val accountIds: List<Long> = emptyList(),
    val paymentAppIds: List<String> = emptyList(), // payment app names
    val isExpense: Boolean? = null,
    val searchQuery: String? = null,
    val minAmountPaise: Long? = null,
    val maxAmountPaise: Long? = null,
    val source: String? = null, // SMS, NOTIFICATION, MANUAL, CSV
    val sortBy: SortBy = SortBy.DATE_DESC,
    val limit: Int = 100,
    val offset: Int = 0
)

enum class SortBy {
    DATE_ASC,
    DATE_DESC,
    AMOUNT_ASC,
    AMOUNT_DESC,
    NAME_ASC,
    NAME_DESC
}

interface TransactionRepository {
    suspend fun getById(id: Long): Transaction?
    fun observeAll(filter: TransactionFilter): Flow<List<Transaction>>
    fun observeByMonth(month: String, filter: TransactionFilter): Flow<List<Transaction>>
    suspend fun insert(transaction: Transaction): Long
    suspend fun insertAll(transactions: List<Transaction>): List<Long>
    suspend fun update(transaction: Transaction): Int
    suspend fun delete(id: Long): Int
    suspend fun deleteAll(ids: List<Long>): Int
    suspend fun getByUpiRef(upiRef: String): Transaction?
    suspend fun getTotalExpenseInRange(start: Long, end: Long): Long
    suspend fun getTotalIncomeInRange(start: Long, end: Long): Long
    suspend fun getMonthlySummaries(months: Int): List<MonthSummary>
    suspend fun getCategoryTotals(start: Long, end: Long, isExpense: Boolean): List<CategoryTotal>
    suspend fun getMerchantTotals(start: Long, end: Long, isExpense: Boolean, limit: Int): List<MerchantTotal>
    suspend fun searchMerchants(query: String, limit: Int): List<String>
}