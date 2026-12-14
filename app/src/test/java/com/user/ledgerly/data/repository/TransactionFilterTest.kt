package com.user.ledgerly.data.repository

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.data.entity.TransactionEntity
import com.user.ledgerly.domain.enums.TransactionFilter
import com.user.ledgerly.domain.model.MonthSummary
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.user.ledgerly.domain.enums.SortBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicLong
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransactionFilterTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var database: AppDatabase
    private lateinit var repository: TransactionRepositoryImpl
    private val idGenerator = AtomicLong(1)

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = TransactionRepositoryImpl(database.transactionDao())
    }

    @After
    fun teardown() {
        database.close()
    }

    private fun insertTestData() = runBlocking {
        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = now

        // Create transactions across different months, categories, payment apps, and types
        val transactions = listOf(
            // DEBIT transactions
            createTransaction(
                upiRefNo = "TX_001",
                amountPaise = 100000,
                timestamp = now,
                merchantClean = "Swiggy",
                categoryId = 1,
                paymentApp = "PhonePe",
                type = TransactionType.DEBIT
            ),
            createTransaction(
                upiRefNo = "TX_002",
                amountPaise = 50000,
                timestamp = now - 86400000,
                merchantClean = "Uber",
                categoryId = 2,
                paymentApp = "Google Pay",
                type = TransactionType.DEBIT
            ),
            createTransaction(
                upiRefNo = "TX_003",
                amountPaise = 250000,
                timestamp = now - 86400000 * 2,
                merchantClean = "Amazon",
                categoryId = 3,
                paymentApp = "PhonePe",
                type = TransactionType.DEBIT
            ),
            createTransaction(
                upiRefNo = "TX_004",
                amountPaise = 150000,
                timestamp = now - 86400000 * 5,
                merchantClean = "Swiggy",
                categoryId = 1,
                paymentApp = "Paytm",
                type = TransactionType.DEBIT
            ),
            createTransaction(
                upiRefNo = "TX_005",
                amountPaise = 3000000,
                timestamp = now - 86400000L * 30,
                merchantClean = "Landlord",
                categoryId = 9,
                paymentApp = "SBI",
                type = TransactionType.DEBIT
            ),
            // CREDIT transactions
            createTransaction(
                upiRefNo = "TX_006",
                amountPaise = 1200000,
                timestamp = now - 86400000 * 3,
                merchantClean = "Salary",
                categoryId = null,
                paymentApp = "HDFC",
                type = TransactionType.CREDIT
            ),
            createTransaction(
                upiRefNo = "TX_007",
                amountPaise = 50000,
                timestamp = now - 86400000 * 10,
                merchantClean = "Freelance",
                categoryId = null,
                paymentApp = "ICICI",
                type = TransactionType.CREDIT
            ),
        )

        repository.insertAll(transactions)
    }

    @Test
    fun testFilterByDebitCredit() = runBlocking {
        insertTestData()

        val debitFilter = TransactionFilter(isExpense = true, limit = 50)
        val debitResults = repository.observeAll(debitFilter).first()

        val creditFilter = TransactionFilter(isExpense = false, limit = 50)
        val creditResults = repository.observeAll(creditFilter).first()

        assertEquals(5, debitResults.size)
        assertEquals(2, creditResults.size)
        assertTrue(debitResults.all { it.derivedIsExpense })
        assertTrue(creditResults.all { !it.derivedIsExpense })
    }

    @Test
    fun testFilterByCategory() = runBlocking {
        insertTestData()

        val foodFilter = TransactionFilter(categoryIds = listOf(1L), limit = 50)
        val foodResults = repository.observeAll(foodFilter).first()

        assertEquals(2, foodResults.size) // Two Swiggy transactions
        assertTrue(foodResults.all { it.categoryId == 1L })
    }

    @Test
    fun testFilterByMultipleCategories() = runBlocking {
        insertTestData()

        val multiFilter = TransactionFilter(categoryIds = listOf(1L, 2L), limit = 50)
        val results = repository.observeAll(multiFilter).first()

        assertEquals(3, results.size) // Swiggy (2) + Uber (1)
        assertTrue(results.all { it.categoryId in listOf(1L, 2L) })
    }

    @Test
    fun testFilterByPaymentApp() = runBlocking {
        insertTestData()

        val phonePeFilter = TransactionFilter(paymentAppIds = listOf("PhonePe"), limit = 50)
        val results = repository.observeAll(phonePeFilter).first()

        assertEquals(2, results.size) // TX_001 and TX_003
        assertTrue(results.all { it.paymentApp == "PhonePe" })
    }

    @Test
    fun testFilterByMultiplePaymentApps() = runBlocking {
        insertTestData()

        val multiFilter = TransactionFilter(paymentAppIds = listOf("PhonePe", "Google Pay"), limit = 50)
        val results = repository.observeAll(multiFilter).first()

        assertEquals(3, results.size) // PhonePe (2) + Google Pay (1)
    }

    @Test
    fun testFilterByDateRange() = runBlocking {
        insertTestData()

        val now = System.currentTimeMillis()
        val weekAgo = now - 86400000 * 7

        val filter = TransactionFilter(startDate = weekAgo, endDate = now, limit = 50)
        val results = repository.observeAll(filter).first()

        // TX_001..TX_004 plus TX_006 (credit, 3 days ago)
        assertEquals(5, results.size)
        assertTrue(results.all { it.timestamp >= weekAgo && it.timestamp <= now })
    }

    @Test
    fun testFilterByAmountRange() = runBlocking {
        insertTestData()

        // Between 100000 and 200000 paise
        val filter = TransactionFilter(minAmountPaise = 100000, maxAmountPaise = 200000, limit = 50)
        val results = repository.observeAll(filter).first()

        // In range 100000-200000: TX_001 (100000), TX_004 (150000)
        assertEquals(2, results.size)
        assertTrue(results.all { it.amountPaise >= 100000 && it.amountPaise <= 200000 })
    }

    @Test
    fun testFilterBySearchQuery() = runBlocking {
        insertTestData()

        val filter = TransactionFilter(searchQuery = "swiggy", limit = 50)
        val results = repository.observeAll(filter).first()

        assertEquals(2, results.size)
        assertTrue(results.all { it.merchantClean?.lowercase()?.contains("swiggy") == true })
    }

    @Test
    fun testFilterBySearchQueryCaseInsensitive() = runBlocking {
        insertTestData()

        val filter = TransactionFilter(searchQuery = "SWIGGY", limit = 50)
        val results = repository.observeAll(filter).first()

        assertEquals(2, results.size)
    }

    @Test
    fun testFilterBySearchInNote() = runBlocking {
        insertTestData()

        val filter = TransactionFilter(searchQuery = "salary", limit = 50)
        val results = repository.observeAll(filter).first()

        assertEquals(1, results.size)
        assertEquals("Salary", results[0].merchantClean)
    }

    @Test
    fun testFilterBySearchInPaymentApp() = runBlocking {
        insertTestData()

        val filter = TransactionFilter(searchQuery = "phonepe", limit = 50)
        val results = repository.observeAll(filter).first()

        // The DAO search covers merchant and note text only, not the payment app.
        assertTrue(results.isEmpty())
    }

    @Test
    fun testCombinedFilters() = runBlocking {
        insertTestData()

        // Debit + category Food + payment app PhonePe + last 7 days
        val now = System.currentTimeMillis()
        val weekAgo = now - 86400000 * 7
        val filter = TransactionFilter(
            isExpense = true,
            categoryIds = listOf(1L),
            paymentAppIds = listOf("PhonePe"),
            startDate = weekAgo,
            endDate = now,
            limit = 50
        )
        val results = repository.observeAll(filter).first()

        // TX_001: DEBIT, category 1, PhonePe, now - matches
        // TX_004: DEBIT, category 1, Paytm, 5 days ago - doesn't match payment app
        assertEquals(1, results.size)
        assertEquals("Swiggy", results[0].merchantClean)
    }

    @Test
    fun testCombinedFiltersCredit() = runBlocking {
        insertTestData()

        // Credit + HDFC payment app
        val filter = TransactionFilter(
            isExpense = false,
            paymentAppIds = listOf("HDFC"),
            limit = 50
        )
        val results = repository.observeAll(filter).first()

        assertEquals(1, results.size)
        assertEquals("Salary", results[0].merchantClean)
        assertEquals(TransactionType.CREDIT, results[0].type)
    }

    @Test
    fun testPagination() = runBlocking {
        insertTestData()

        val page1 = repository.observeAll(TransactionFilter(limit = 3, offset = 0)).first()
        val page2 = repository.observeAll(TransactionFilter(limit = 3, offset = 3)).first()
        val page3 = repository.observeAll(TransactionFilter(limit = 3, offset = 6)).first()

        assertEquals(3, page1.size)
        assertEquals(3, page2.size)
        assertEquals(1, page3.size) // 7 total transactions
        // Verify no overlap
        val allIds = (page1 + page2 + page3).map { it.id }.toSet()
        assertEquals(7, allIds.size)
    }

    @Test
    fun testSortByAmountAsc() = runBlocking {
        insertTestData()

        val filter = TransactionFilter(sortBy = SortBy.AMOUNT_ASC, limit = 50)
        val results = repository.observeAll(filter).first()

        val amounts = results.map { it.amountPaise }
        assertEquals(amounts.sorted(), amounts)
    }

    @Test
    fun testSortByAmountDesc() = runBlocking {
        insertTestData()

        val filter = TransactionFilter(sortBy = SortBy.AMOUNT_DESC, limit = 50)
        val results = repository.observeAll(filter).first()

        val amounts = results.map { it.amountPaise }
        assertEquals(amounts.sortedDescending(), amounts)
    }

    @Test
    fun testSortByName() = runBlocking {
        insertTestData()

        val filter = TransactionFilter(sortBy = SortBy.NAME_ASC, limit = 50)
        val results = repository.observeAll(filter).first()

        val names = results.map { it.displayName }
        assertEquals(names.sorted(), names)
    }

    @Test
    fun testObserveByMonth() = runBlocking {
        insertTestData()

        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = now
        val thisMonth = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault()).format(cal.time)

        val results = repository.observeByMonth(thisMonth, TransactionFilter(limit = 50)).first()

        // Should have transactions from this month
        assertTrue(results.size >= 4) // TX_001, TX_002, TX_003, TX_004
        assertTrue(results.all {
            val txMonth = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault()).format(java.util.Date(it.timestamp))
            txMonth == thisMonth
        })
    }

    @Test
    fun testGetTotalExpenseIncomeInRange() = runBlocking {
        insertTestData()

        val now = System.currentTimeMillis()
        val monthAgo = now - 86400000L * 31

        val expense = repository.getTotalExpenseInRange(monthAgo, now)
        val income = repository.getTotalIncomeInRange(monthAgo, now)

        // DEBIT: 100000 + 50000 + 250000 + 150000 + 3000000 = 3550000
        assertEquals(3550000L, expense)
        // CREDIT: 1200000 + 50000 = 1250000
        assertEquals(1250000L, income)
    }

    @Test
    fun testGetCategoryTotals() = runBlocking {
        insertTestData()

        val now = System.currentTimeMillis()
        val monthAgo = now - 86400000L * 31

        val totals = repository.getCategoryTotals(monthAgo, now, true)

        assertEquals(4, totals.size) // Categories 1, 2, 3, 9
        // Category 1 (Food): 100000 + 150000 = 250000
        val food = totals.find { it.categoryId == 1L }
        assertNotNull(food)
        assertEquals(250000L, food!!.totalPaise)
    }

    @Test
    fun testGetMerchantTotals() = runBlocking {
        insertTestData()

        val now = System.currentTimeMillis()
        val monthAgo = now - 86400000L * 31

        val totals = repository.getMerchantTotals(monthAgo, now, true, 10)

        assertEquals(4, totals.size) // Swiggy, Uber, Amazon, Landlord
        val swiggy = totals.find { it.merchantName == "Swiggy" }
        assertNotNull(swiggy)
        assertEquals(250000L, swiggy!!.totalPaise) // 100000 + 150000
        assertEquals(2, swiggy.transactionCount)
    }

    @Test
    fun testSearchMerchants() = runBlocking {
        insertTestData()

        val results = repository.searchMerchants("land", 5)
        assertEquals(1, results.size)
        assertEquals("Landlord", results[0])

        val results2 = repository.searchMerchants("swi", 5)
        assertEquals(1, results2.size)
        assertEquals("Swiggy", results2[0])
    }

    @Test
    fun testGetMonthlySummaries() = runBlocking {
        insertTestData()

        val summaries = repository.getMonthlySummaries(12)

        assertTrue(summaries.size >= 2)
        val thisMonth = summaries.find { it.month == java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault()).format(java.util.Date(System.currentTimeMillis())) }
        assertNotNull(thisMonth)
        assertTrue(thisMonth!!.totalExpensePaise > 0)
    }

    @Test
    fun testPaiseMathCorrectness() = runBlocking {
        // Test that paise arithmetic is correct
        val tx1 = createTransaction(amountPaise = 12345, upiRefNo = "MATH_001")
        val tx2 = createTransaction(amountPaise = 67890, upiRefNo = "MATH_002")
        val tx3 = createTransaction(amountPaise = 999999, upiRefNo = "MATH_003")

        repository.insertAll(listOf(tx1, tx2, tx3))

        val filter = TransactionFilter(limit = 10)
        val results = repository.observeAll(filter).first()

        val mathResults = results.filter { it.upiRefNo?.startsWith("MATH_") == true }
        assertEquals(3, mathResults.size)

        val total = mathResults.sumOf { it.amountPaise }
        assertEquals(12345 + 67890 + 999999, total)
    }

    @Test
    fun testEmptyFiltersReturnAll() = runBlocking {
        insertTestData()

        val results = repository.observeAll(TransactionFilter(limit = 100)).first()
        assertEquals(7, results.size)
    }

    @Test
    fun testFilterWithNoMatches() = runBlocking {
        insertTestData()

        val filter = TransactionFilter(categoryIds = listOf(999L), limit = 50)
        val results = repository.observeAll(filter).first()
        assertTrue(results.isEmpty())
    }

    private fun createTransaction(
        upiRefNo: String = "TX_${idGenerator.incrementAndGet()}",
        amountPaise: Long = 10000,
        timestamp: Long = System.currentTimeMillis(),
        merchantClean: String? = "Test",
        categoryId: Long? = 1,
        paymentApp: String? = "PhonePe",
        type: TransactionType = TransactionType.DEBIT
    ): Transaction {
        return Transaction(
            id = 0,
            upiRef = upiRefNo,
            upiRefNo = upiRefNo,
            amountPaise = amountPaise,
            currency = "INR",
            timestamp = timestamp,
            merchantRaw = merchantClean,
            merchantClean = merchantClean,
            categoryId = categoryId,
            accountLast4 = "1234",
            paymentApp = paymentApp,
            source = "MANUAL",
            note = "Test",
            isRecurring = false,
            type = type
        )
    }
}