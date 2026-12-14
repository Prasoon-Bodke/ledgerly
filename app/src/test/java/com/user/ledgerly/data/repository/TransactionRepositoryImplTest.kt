package com.user.ledgerly.data.repository

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.data.entity.TransactionEntity
import com.user.ledgerly.domain.enums.TransactionFilter
import com.user.ledgerly.domain.model.CategoryTotal
import com.user.ledgerly.domain.model.MerchantTotal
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicLong
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransactionRepositoryImplTest {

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

    @Test
    fun testInsertAndGetById() = runBlocking {
        val transaction = createTransaction()
        val id = repository.insert(transaction)
        assertTrue(id > 0)

        val fetched = repository.getById(id)
        assertNotNull(fetched)
        assertEquals(transaction.amountPaise, fetched!!.amountPaise)
        assertEquals(transaction.type, fetched.type)
        assertEquals(transaction.merchantClean, fetched.merchantClean)
    }

    @Test
    fun testInsertAllWithDedupe() = runBlocking {
        val tx1 = createTransaction(upiRefNo = "UPI_DEDUPE_001")
        val tx2 = createTransaction(upiRefNo = "UPI_DEDUPE_001") // Same UPI ref
        val tx3 = createTransaction(upiRefNo = "UPI_DEDUPE_002")

        val ids = repository.insertAll(listOf(tx1, tx2, tx3))

        // Should only insert 2 (tx2 is duplicate by upiRefNo)
        assertEquals(2, ids.count { it > 0 })

        val all = repository.observeAll(TransactionFilter(limit = 10)).first()
        assertEquals(2, all.size)
    }

    @Test
    fun testGetByUpiRef() = runBlocking {
        val transaction = createTransaction(upiRefNo = "UPI_UNIQUE_123")
        repository.insert(transaction)

        val fetched = repository.getByUpiRef("UPI_UNIQUE_123")
        assertNotNull(fetched)
        assertEquals("UPI_UNIQUE_123", fetched!!.upiRefNo)

        val notFound = repository.getByUpiRef("NONEXISTENT")
        assertNull(notFound)
    }

    @Test
    fun testObserveAllWithFilter() = runBlocking {
        val now = System.currentTimeMillis()
        val yesterday = now - 86400000

        val tx1 = createTransaction(merchantClean = "Swiggy", categoryId = 1L, amountPaise = 100000, timestamp = yesterday, type = TransactionType.DEBIT)
        val tx2 = createTransaction(merchantClean = "Uber", categoryId = 2, amountPaise = 50000, timestamp = now, type = TransactionType.DEBIT)
        val tx3 = createTransaction(merchantClean = "Salary", amountPaise = 1000000, timestamp = now, type = TransactionType.CREDIT, categoryId = null)

        repository.insertAll(listOf(tx1, tx2, tx3))

        // Test category filter
        val foodFilter = TransactionFilter(categoryIds = listOf(1L), limit = 10)
        val foodResults = repository.observeAll(foodFilter).first()
        assertEquals(1, foodResults.size)
        assertEquals("Swiggy", foodResults[0].merchantClean)

        // Test expense filter
        val expenseFilter = TransactionFilter(isExpense = true, limit = 10)
        val expenseResults = repository.observeAll(expenseFilter).first()
        assertEquals(2, expenseResults.size)
        assertTrue(expenseResults.all { it.derivedIsExpense })

        // Test income filter
        val incomeFilter = TransactionFilter(isExpense = false, limit = 10)
        val incomeResults = repository.observeAll(incomeFilter).first()
        assertEquals(1, incomeResults.size)
        assertEquals(TransactionType.CREDIT, incomeResults[0].type)

        // Test amount range filter
        val amountFilter = TransactionFilter(minAmountPaise = 60000, maxAmountPaise = 200000, limit = 10)
        val amountResults = repository.observeAll(amountFilter).first()
        assertEquals(1, amountResults.size)
        assertEquals("Swiggy", amountResults[0].merchantClean)
    }

    @Test
    fun testObserveByMonth() = runBlocking {
        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(java.util.Calendar.DAY_OF_MONTH, 15)

        val thisMonth = createTransaction(
            timestamp = cal.timeInMillis,
            type = TransactionType.DEBIT,
            amountPaise = 100000
        )
        cal.add(java.util.Calendar.MONTH, -1)
        val lastMonth = createTransaction(
            timestamp = cal.timeInMillis,
            type = TransactionType.DEBIT,
            amountPaise = 50000
        )

        repository.insertAll(listOf(thisMonth, lastMonth))

        val thisMonthStr = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault()).format(java.util.Date(cal.timeInMillis))
        cal.add(java.util.Calendar.MONTH, 1)
        val currentMonthStr = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault()).format(java.util.Date(cal.timeInMillis))

        val currentMonthResults = repository.observeByMonth(currentMonthStr, TransactionFilter(limit = 10)).first()
        assertEquals(1, currentMonthResults.size)

        val lastMonthResults = repository.observeByMonth(thisMonthStr, TransactionFilter(limit = 10)).first()
        assertEquals(1, lastMonthResults.size)
    }

    @Test
    fun testUpdate() = runBlocking {
        val transaction = createTransaction(merchantClean = "Original", amountPaise = 100000)
        val id = repository.insert(transaction)

        val updated = transaction.copy(id = id, merchantClean = "Updated", amountPaise = 200000)
        val result = repository.update(updated)
        assertEquals(1, result)

        val fetched = repository.getById(id)
        assertEquals("Updated", fetched!!.merchantClean)
        assertEquals(200000L, fetched.amountPaise)
    }

    @Test
    fun testDelete() = runBlocking {
        val transaction = createTransaction()
        val id = repository.insert(transaction)

        assertNotNull(repository.getById(id))

        val result = repository.delete(id)
        assertEquals(1, result)

        assertNull(repository.getById(id))
    }

    @Test
    fun testGetTotalExpenseIncomeInRange() = runBlocking {
        val now = System.currentTimeMillis()
        val monthAgo = now - 86400000L * 30

        val tx1 = createTransaction(amountPaise = 100000, type = TransactionType.DEBIT, timestamp = now - 86400000)
        val tx2 = createTransaction(amountPaise = 50000, type = TransactionType.DEBIT, timestamp = now - 86400000 * 2)
        val tx3 = createTransaction(amountPaise = 1000000, type = TransactionType.CREDIT, timestamp = now - 86400000 * 3)

        repository.insertAll(listOf(tx1, tx2, tx3))

        val expense = repository.getTotalExpenseInRange(monthAgo, now)
        val income = repository.getTotalIncomeInRange(monthAgo, now)

        assertEquals(150000L, expense)
        assertEquals(1000000L, income)
    }

    @Test
    fun testGetMonthlySummaries() = runBlocking {
        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(java.util.Calendar.DAY_OF_MONTH, 15)

        val thisMonthExpense = createTransaction(
            timestamp = cal.timeInMillis,
            type = TransactionType.DEBIT,
            amountPaise = 100000
        )
        val thisMonthIncome = createTransaction(
            timestamp = cal.timeInMillis,
            type = TransactionType.CREDIT,
            amountPaise = 200000
        )
        cal.add(java.util.Calendar.MONTH, -1)
        val lastMonthExpense = createTransaction(
            timestamp = cal.timeInMillis,
            type = TransactionType.DEBIT,
            amountPaise = 50000
        )

        repository.insertAll(listOf(thisMonthExpense, thisMonthIncome, lastMonthExpense))

        val summaries = repository.getMonthlySummaries(3)

        assertTrue(summaries.size >= 2)
        val thisMonthSummary = summaries.find { it.month == java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault()).format(java.util.Date(now)) }
        assertNotNull(thisMonthSummary)
        assertEquals(200000L, thisMonthSummary!!.totalIncomePaise)
        assertEquals(100000L, thisMonthSummary.totalExpensePaise)
        assertEquals(100000L, thisMonthSummary.netPaise)
    }

    @Test
    fun testGetCategoryTotals() = runBlocking {
        val now = System.currentTimeMillis()
        val monthAgo = now - 86400000L * 30

        val tx1 = createTransaction(categoryId = 1L, amountPaise = 100000, type = TransactionType.DEBIT)
        val tx2 = createTransaction(categoryId = 1L, amountPaise = 50000, type = TransactionType.DEBIT)
        val tx3 = createTransaction(categoryId = 2, amountPaise = 30000, type = TransactionType.DEBIT)
        val tx4 = createTransaction(categoryId = 1L, amountPaise = 200000, type = TransactionType.CREDIT) // Income

        repository.insertAll(listOf(tx1, tx2, tx3, tx4))

        val totals = repository.getCategoryTotals(monthAgo, now, true)

        assertEquals(2, totals.size)
        assertEquals(1L, totals[0].categoryId)
        assertEquals(150000L, totals[0].totalPaise)
        assertEquals(2L, totals[1].categoryId)
        assertEquals(30000L, totals[1].totalPaise)
    }

    @Test
    fun testGetMerchantTotals() = runBlocking {
        val now = System.currentTimeMillis()
        val monthAgo = now - 86400000L * 30

        val tx1 = createTransaction(merchantClean = "Swiggy", amountPaise = 100000, categoryId = 1)
        val tx2 = createTransaction(merchantClean = "Swiggy", amountPaise = 50000, categoryId = 1)
        val tx3 = createTransaction(merchantClean = "Uber", amountPaise = 30000, categoryId = 2L)

        repository.insertAll(listOf(tx1, tx2, tx3))

        val totals = repository.getMerchantTotals(monthAgo, now, true, 10)

        assertEquals(2, totals.size)
        assertEquals("Swiggy", totals[0].merchantName)
        assertEquals(150000L, totals[0].totalPaise)
        assertEquals(2, totals[0].transactionCount)
    }

    @Test
    fun testSearchMerchants() = runBlocking {
        val tx1 = createTransaction(merchantClean = "Swiggy")
        val tx2 = createTransaction(merchantClean = "Swiggy Instamart")
        val tx3 = createTransaction(merchantClean = "Uber")

        repository.insertAll(listOf(tx1, tx2, tx3))

        val results = repository.searchMerchants("swiggy", 5)
        assertEquals(2, results.size)
        assertTrue(results.contains("Swiggy"))
        assertTrue(results.contains("Swiggy Instamart"))
    }

    private fun createTransaction(
        upiRefNo: String? = "UPI_${idGenerator.incrementAndGet()}",
        amountPaise: Long = 10000,
        type: TransactionType = TransactionType.DEBIT,
        timestamp: Long = System.currentTimeMillis(),
        merchantRaw: String? = "Test Merchant",
        merchantClean: String? = "Test Merchant",
        categoryId: Long? = 1,
        accountLast4: String? = "1234",
        paymentApp: String? = "PhonePe",
        source: String = "SMS",
        note: String? = "Test note",
        isRecurring: Boolean = false
    ): Transaction {
        return Transaction(
            id = 0,
            upiRef = upiRefNo ?: "",
            upiRefNo = upiRefNo,
            amountPaise = amountPaise,
            currency = "INR",
            timestamp = timestamp,
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            categoryId = categoryId,
            accountLast4 = accountLast4,
            paymentApp = paymentApp,
            source = source,
            note = note,
            isRecurring = isRecurring,
            type = type
        )
    }
}