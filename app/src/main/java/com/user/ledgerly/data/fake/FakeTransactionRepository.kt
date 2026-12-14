package com.user.ledgerly.data.fake

import com.user.ledgerly.domain.enums.SortBy
import com.user.ledgerly.domain.enums.TransactionFilter
import com.user.ledgerly.domain.enums.TransactionRepository
import kotlinx.coroutines.delay
import com.user.ledgerly.domain.model.CategoryTotal
import com.user.ledgerly.domain.model.MerchantTotal
import com.user.ledgerly.domain.model.MonthSummary
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.SharingStarted
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeTransactionRepository @Inject constructor() : TransactionRepository {

    private val idGenerator = AtomicLong(1000)
    private val _transactions = MutableStateFlow<MutableMap<Long, Transaction>>(
        mutableMapOf()
    )

    init {
        initializeSampleData()
    }

    private val transactionsFlow: Flow<List<Transaction>> = _transactions
        .map { transactions -> transactions.values.toList() }
        .distinctUntilChanged()

    override suspend fun getById(id: Long): Transaction? {
        delay(10)
        return _transactions.value[id]
    }

    override fun observeAll(filter: TransactionFilter): Flow<List<Transaction>> {
        return transactionsFlow.map { list ->
            applyFilter(list, filter)
        }
    }

    override fun observeByMonth(month: String, filter: TransactionFilter): Flow<List<Transaction>> {
        return transactionsFlow.map { list ->
            list.filter { tx ->
                val txMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault())
                    .format(java.util.Date(tx.timestamp))
                txMonth == month
            }.also { applyFilter(it, filter) }
        }
    }

    override suspend fun insert(transaction: Transaction): Long {
        delay(10)
        val id = idGenerator.incrementAndGet()
        val newTx = transaction.copy(id = id)
        _transactions.value = _transactions.value.toMutableMap().apply { put(id, newTx) }
        return id
    }

    override suspend fun insertAll(transactions: List<Transaction>): List<Long> {
        delay(10)
        return transactions.map { tx ->
            val id = idGenerator.incrementAndGet()
            val newTx = tx.copy(id = id)
            _transactions.value = _transactions.value.toMutableMap().apply { put(id, newTx) }
            id
        }
    }

    override suspend fun update(transaction: Transaction): Int {
        delay(10)
        return if (_transactions.value.containsKey(transaction.id)) {
            _transactions.value = _transactions.value.toMutableMap().apply {
                put(transaction.id, transaction.copy(updatedAt = System.currentTimeMillis()))
            }
            1
        } else 0
    }

    override suspend fun delete(id: Long): Int {
        delay(10)
        return if (_transactions.value.remove(id) != null) 1 else 0
    }

    override suspend fun deleteAll(ids: List<Long>): Int {
        delay(10)
        var count = 0
        _transactions.value = _transactions.value.toMutableMap().apply {
            ids.forEach { id ->
                if (remove(id) != null) count++
            }
        }
        return count
    }

    override suspend fun getByUpiRef(upiRef: String): Transaction? {
        delay(10)
        return _transactions.value.values.find { it.upiRef == upiRef || it.upiRefNo == upiRef }
    }

    override suspend fun getTotalExpenseInRange(start: Long, end: Long): Long {
        delay(10)
        return _transactions.value.values
            .filter { it.derivedIsExpense && it.timestamp >= start && it.timestamp <= end }
            .sumOf { it.amountPaise }
    }

    override suspend fun getTotalIncomeInRange(start: Long, end: Long): Long {
        delay(10)
        return _transactions.value.values
            .filter { !it.derivedIsExpense && it.timestamp >= start && it.timestamp <= end }
            .sumOf { it.amountPaise }
    }

    override suspend fun getMonthlySummaries(months: Int): List<MonthSummary> {
        delay(10)
        val cal = Calendar.getInstance()
        val summaries = mutableListOf<MonthSummary>()

        repeat(months) { i ->
            val monthCal = Calendar.getInstance().apply {
                time = cal.time
                add(Calendar.MONTH, -i)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val monthStart = monthCal.timeInMillis
            monthCal.add(Calendar.MONTH, 1)
            monthCal.add(Calendar.MILLISECOND, -1)
            val monthEnd = monthCal.timeInMillis

            val monthStr = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(java.util.Date(monthStart))
            val expense = _transactions.value.values
                .filter { it.derivedIsExpense && it.timestamp >= monthStart && it.timestamp <= monthEnd }
                .sumOf { it.amountPaise }
            val income = _transactions.value.values
                .filter { !it.derivedIsExpense && it.timestamp >= monthStart && it.timestamp <= monthEnd }
                .sumOf { it.amountPaise }
            val count = _transactions.value.values
                .count { it.timestamp >= monthStart && it.timestamp <= monthEnd }

            summaries.add(MonthSummary(monthStr, income, expense, income - expense, count))
        }
        return summaries
    }

    override suspend fun getCategoryTotals(start: Long, end: Long, isExpense: Boolean): List<CategoryTotal> {
        delay(10)
        val filtered = _transactions.value.values
            .filter { it.derivedIsExpense == isExpense && it.timestamp >= start && it.timestamp <= end && it.categoryId != null }

        val totalAmount = filtered.sumOf { it.amountPaise }
        return filtered.groupBy { it.categoryId!! }
            .map { (catId, txs) ->
                val catTotal = txs.sumOf { it.amountPaise }
                CategoryTotal(
                    categoryId = catId,
                    categoryName = getCategoryName(catId),
                    categoryIcon = getCategoryIcon(catId),
                    categoryColor = getCategoryColor(catId),
                    totalPaise = catTotal,
                    transactionCount = txs.size,
                    percentage = if (totalAmount > 0) (catTotal.toFloat() / totalAmount.toFloat()) * 100f else 0f
                )
            }.sortedByDescending { it.totalPaise }
    }

    override suspend fun getMerchantTotals(start: Long, end: Long, isExpense: Boolean, limit: Int): List<MerchantTotal> {
        delay(10)
        val filtered = _transactions.value.values
            .filter { it.derivedIsExpense == isExpense && it.timestamp >= start && it.timestamp <= end }

        return filtered.groupBy { it.displayName }
            .map { (name, txs) ->
                val firstTx = txs.first()
                MerchantTotal(
                    merchantName = name,
                    merchantVpa = firstTx.receiverVpa ?: firstTx.senderVpa,
                    totalPaise = txs.sumOf { it.amountPaise },
                    transactionCount = txs.size,
                    lastTransactionAt = txs.maxByOrNull { it.timestamp }?.timestamp ?: 0,
                    categoryId = firstTx.categoryId,
                    categoryName = firstTx.categoryId?.let { getCategoryName(it) }
                )
            }.sortedByDescending { it.totalPaise }
            .take(limit)
    }

    override suspend fun searchMerchants(query: String, limit: Int): List<String> {
        delay(10)
        val lowerQuery = query.lowercase()
        return _transactions.value.values
            .map { it.displayName }
            .distinct()
            .filter { it.lowercase().contains(lowerQuery) }
            .take(limit)
    }

    private fun applyFilter(list: List<Transaction>, filter: TransactionFilter): List<Transaction> {
        val start = filter.startDate
        val end = filter.endDate
        val search = filter.searchQuery
        val minAmount = filter.minAmountPaise
        val maxAmount = filter.maxAmountPaise
        val source = filter.source
        val isExpense = filter.isExpense
        return list.filter { tx ->
            (start == null || tx.timestamp >= start) &&
            (end == null || tx.timestamp <= end) &&
            (filter.categoryIds.isEmpty() || tx.categoryId?.let { it in filter.categoryIds } == true) &&
            (filter.accountIds.isEmpty() || filter.accountIds.any { it.toString() == tx.accountLast4 }) &&
            (filter.paymentAppIds.isEmpty() || tx.paymentApp?.let { it in filter.paymentAppIds } == true) &&
            (isExpense == null || tx.derivedIsExpense == isExpense) &&
            (search.isNullOrBlank() || matchesSearch(tx, search)) &&
            (minAmount == null || tx.amountPaise >= minAmount) &&
            (maxAmount == null || tx.amountPaise <= maxAmount) &&
            (source.isNullOrBlank() || tx.source == source)
        }.sortedWith(sortComparator(filter.sortBy))
            .drop(filter.offset)
            .take(filter.limit)
    }

    private fun matchesSearch(tx: Transaction, query: String): Boolean {
        val lowerQuery = query.lowercase()
        return tx.displayName.lowercase().contains(lowerQuery) ||
               tx.merchantRaw?.lowercase()?.contains(lowerQuery) == true ||
               tx.merchantClean?.lowercase()?.contains(lowerQuery) == true ||
               tx.note?.lowercase()?.contains(lowerQuery) == true ||
               tx.upiRefNo?.lowercase()?.contains(lowerQuery) == true ||
               tx.upiRef.lowercase().contains(lowerQuery) ||
               tx.accountLast4?.lowercase()?.contains(lowerQuery) == true ||
               tx.paymentApp?.lowercase()?.contains(lowerQuery) == true ||
               tx.senderName?.lowercase()?.contains(lowerQuery) == true ||
               tx.receiverName?.lowercase()?.contains(lowerQuery) == true ||
               tx.senderVpa?.lowercase()?.contains(lowerQuery) == true ||
               tx.receiverVpa?.lowercase()?.contains(lowerQuery) == true ||
               tx.bankName?.lowercase()?.contains(lowerQuery) == true
    }

    private fun sortComparator(sortBy: SortBy): kotlin.Comparator<Transaction> {
        return when (sortBy) {
            SortBy.DATE_ASC -> kotlin.Comparator { a, b -> a.timestamp.compareTo(b.timestamp) }
            SortBy.DATE_DESC -> kotlin.Comparator { a, b -> b.timestamp.compareTo(a.timestamp) }
            SortBy.AMOUNT_ASC -> kotlin.Comparator { a, b -> a.amountPaise.compareTo(b.amountPaise) }
            SortBy.AMOUNT_DESC -> kotlin.Comparator { a, b -> b.amountPaise.compareTo(a.amountPaise) }
            SortBy.NAME_ASC -> kotlin.Comparator { a, b -> a.displayName.compareTo(b.displayName) }
            SortBy.NAME_DESC -> kotlin.Comparator { a, b -> b.displayName.compareTo(a.displayName) }
        }
    }

    private fun initializeSampleData() {
        val cal = Calendar.getInstance()
        val now = System.currentTimeMillis()
        val sampleTransactions = listOf(
            // Food & Dining
            Transaction(
                upiRef = "UPI001",
                upiRefNo = "UPI001",
                amountPaise = 25000,
                timestamp = now - 86400000 * 1,
                merchantRaw = "Swiggy",
                merchantClean = "Swiggy",
                categoryId = 1,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Lunch order"
            ),
            Transaction(
                upiRef = "UPI002",
                upiRefNo = "UPI002",
                amountPaise = 18000,
                timestamp = now - 86400000 * 2,
                merchantRaw = "Zomato",
                merchantClean = "Zomato",
                categoryId = 1,
                source = "NOTIFICATION",
                type = TransactionType.DEBIT,
                paymentApp = "Google Pay",
                accountLast4 = "5678",
                note = "Dinner delivery"
            ),
            Transaction(
                upiRef = "UPI003",
                upiRefNo = "UPI003",
                amountPaise = 45000,
                timestamp = now - 86400000 * 3,
                merchantRaw = "Dominos",
                merchantClean = "Dominos",
                categoryId = 1,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Pizza party"
            ),
            Transaction(
                upiRef = "UPI004",
                upiRefNo = "UPI004",
                amountPaise = 12000,
                timestamp = now - 86400000 * 5,
                merchantRaw = "Starbucks",
                merchantClean = "Starbucks",
                categoryId = 1,
                source = "MANUAL",
                type = TransactionType.DEBIT,
                paymentApp = "Paytm",
                accountLast4 = "9012",
                note = "Coffee break"
            ),

            // Transport
            Transaction(
                upiRef = "UPI005",
                upiRefNo = "UPI005",
                amountPaise = 15000,
                timestamp = now - 86400000 * 1,
                merchantRaw = "Uber",
                merchantClean = "Uber",
                categoryId = 2,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Airport ride"
            ),
            Transaction(
                upiRef = "UPI006",
                upiRefNo = "UPI006",
                amountPaise = 8000,
                timestamp = now - 86400000 * 2,
                merchantRaw = "Ola",
                merchantClean = "Ola",
                categoryId = 2,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "Google Pay",
                accountLast4 = "5678",
                note = "Daily commute"
            ),
            Transaction(
                upiRef = "UPI007",
                upiRefNo = "UPI007",
                amountPaise = 5000,
                timestamp = now - 86400000 * 4,
                merchantRaw = "Rapido",
                merchantClean = "Rapido",
                categoryId = 2,
                source = "NOTIFICATION",
                type = TransactionType.DEBIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Bike taxi"
            ),
            Transaction(
                upiRef = "UPI008",
                upiRefNo = "UPI008",
                amountPaise = 30000,
                timestamp = now - 86400000 * 7,
                merchantRaw = "Indian Railways",
                merchantClean = "IRCTC",
                categoryId = 2,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "IRCTC",
                accountLast4 = "3456",
                note = "Train booking"
            ),

            // Shopping
            Transaction(
                upiRef = "UPI009",
                upiRefNo = "UPI009",
                amountPaise = 120000,
                timestamp = now - 86400000 * 2,
                merchantRaw = "Amazon",
                merchantClean = "Amazon",
                categoryId = 3,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Electronics"
            ),
            Transaction(
                upiRef = "UPI010",
                upiRefNo = "UPI010",
                amountPaise = 85000,
                timestamp = now - 86400000 * 5,
                merchantRaw = "Flipkart",
                merchantClean = "Flipkart",
                categoryId = 3,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "Google Pay",
                accountLast4 = "5678",
                note = "Fashion sale"
            ),
            Transaction(
                upiRef = "UPI011",
                upiRefNo = "UPI011",
                amountPaise = 45000,
                timestamp = now - 86400000 * 8,
                merchantRaw = "Myntra",
                merchantClean = "Myntra",
                categoryId = 3,
                source = "NOTIFICATION",
                type = TransactionType.DEBIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Clothing"
            ),

            // Bills & Utilities
            Transaction(
                upiRef = "UPI012",
                upiRefNo = "UPI012",
                amountPaise = 250000,
                timestamp = now - 86400000 * 3,
                merchantRaw = "Airtel",
                merchantClean = "Airtel",
                categoryId = 4,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Postpaid bill"
            ),
            Transaction(
                upiRef = "UPI013",
                upiRefNo = "UPI013",
                amountPaise = 180000,
                timestamp = now - 86400000 * 10,
                merchantRaw = "Jio",
                merchantClean = "Jio",
                categoryId = 4,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "Google Pay",
                accountLast4 = "5678",
                note = "Fiber recharge"
            ),
            Transaction(
                upiRef = "UPI014",
                upiRefNo = "UPI014",
                amountPaise = 120000,
                timestamp = now - 86400000 * 15,
                merchantRaw = "BESCOM",
                merchantClean = "BESCOM",
                categoryId = 4,
                source = "MANUAL",
                type = TransactionType.DEBIT,
                paymentApp = "Paytm",
                accountLast4 = "9012",
                note = "Electricity bill"
            ),

            // Groceries
            Transaction(
                upiRef = "UPI015",
                upiRefNo = "UPI015",
                amountPaise = 35000,
                timestamp = now - 86400000 * 1,
                merchantRaw = "Zepto",
                merchantClean = "Zepto",
                categoryId = 8,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Quick grocery"
            ),
            Transaction(
                upiRef = "UPI016",
                upiRefNo = "UPI016",
                amountPaise = 28000,
                timestamp = now - 86400000 * 3,
                merchantRaw = "Blinkit",
                merchantClean = "Blinkit",
                categoryId = 8,
                source = "NOTIFICATION",
                type = TransactionType.DEBIT,
                paymentApp = "Google Pay",
                accountLast4 = "5678",
                note = "Daily essentials"
            ),
            Transaction(
                upiRef = "UPI017",
                upiRefNo = "UPI017",
                amountPaise = 42000,
                timestamp = now - 86400000 * 6,
                merchantRaw = "BigBasket",
                merchantClean = "BigBasket",
                categoryId = 8,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Weekly grocery"
            ),

            // Entertainment
            Transaction(
                upiRef = "UPI018",
                upiRefNo = "UPI018",
                amountPaise = 15000,
                timestamp = now - 86400000 * 4,
                merchantRaw = "Netflix",
                merchantClean = "Netflix",
                categoryId = 5,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Monthly subscription"
            ),
            Transaction(
                upiRef = "UPI019",
                upiRefNo = "UPI019",
                amountPaise = 10000,
                timestamp = now - 86400000 * 12,
                merchantRaw = "Spotify",
                merchantClean = "Spotify",
                categoryId = 5,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "Google Pay",
                accountLast4 = "5678",
                note = "Premium plan"
            ),

            // Health & Fitness
            Transaction(
                upiRef = "UPI020",
                upiRefNo = "UPI020",
                amountPaise = 150000,
                timestamp = now - 86400000 * 8,
                merchantRaw = "Apollo Hospital",
                merchantClean = "Apollo Hospital",
                categoryId = 6,
                source = "SMS",
                type = TransactionType.DEBIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Health checkup"
            ),
            Transaction(
                upiRef = "UPI021",
                upiRefNo = "UPI021",
                amountPaise = 80000,
                timestamp = now - 86400000 * 20,
                merchantRaw = "Cult.fit",
                merchantClean = "Cult.fit",
                categoryId = 6,
                source = "NOTIFICATION",
                type = TransactionType.DEBIT,
                paymentApp = "Google Pay",
                accountLast4 = "5678",
                note = "Gym membership"
            ),

            // Income (CREDIT)
            Transaction(
                upiRef = "UPI022",
                upiRefNo = "UPI022",
                amountPaise = 1200000,
                timestamp = now - 86400000 * 30,
                merchantRaw = "Employer",
                merchantClean = "Employer",
                source = "SMS",
                type = TransactionType.CREDIT,
                paymentApp = "HDFC Bank",
                accountLast4 = "1234",
                note = "Salary credit"
            ),
            Transaction(
                upiRef = "UPI023",
                upiRefNo = "UPI023",
                amountPaise = 50000,
                timestamp = now - 86400000 * 15,
                merchantRaw = "Freelance Client",
                merchantClean = "Freelance Client",
                source = "SMS",
                type = TransactionType.CREDIT,
                paymentApp = "ICICI Bank",
                accountLast4 = "5678",
                note = "Project payment"
            ),
            Transaction(
                upiRef = "UPI024",
                upiRefNo = "UPI024",
                amountPaise = 25000,
                timestamp = now - 86400000 * 5,
                merchantRaw = "Friend",
                merchantClean = "Friend",
                source = "NOTIFICATION",
                type = TransactionType.CREDIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Split bill"
            ),

            // Transfers
            Transaction(
                upiRef = "UPI025",
                upiRefNo = "UPI025",
                amountPaise = 100000,
                timestamp = now - 86400000 * 7,
                merchantRaw = "Mom",
                merchantClean = "Mom",
                categoryId = 10,
                source = "MANUAL",
                type = TransactionType.DEBIT,
                paymentApp = "PhonePe",
                accountLast4 = "1234",
                note = "Monthly allowance"
            ),
            Transaction(
                upiRef = "UPI026",
                upiRefNo = "UPI026",
                amountPaise = 50000,
                timestamp = now - 86400000 * 14,
                merchantRaw = "Dad",
                merchantClean = "Dad",
                categoryId = 10,
                source = "MANUAL",
                type = TransactionType.DEBIT,
                paymentApp = "Google Pay",
                accountLast4 = "5678",
                note = "Emergency fund"
            ),

            // Rent
            Transaction(
                upiRef = "UPI027",
                upiRefNo = "UPI027",
                amountPaise = 2500000,
                timestamp = now - 86400000 * 25,
                merchantRaw = "Landlord",
                merchantClean = "Landlord",
                categoryId = 9,
                source = "MANUAL",
                type = TransactionType.DEBIT,
                paymentApp = "SBI",
                accountLast4 = "7890",
                note = "Monthly rent"
            ),
        )

        sampleTransactions.forEachIndexed { index, tx ->
            val id = (index + 1).toLong()
            _transactions.value[id] = tx.copy(id = id)
        }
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
}