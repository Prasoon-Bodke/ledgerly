package com.user.ledgerly.data.db

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.dao.TransactionDao
import com.user.ledgerly.data.entity.TransactionEntity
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
class TransactionDaoTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var database: AppDatabase
    private lateinit var transactionDao: TransactionDao
    private val idGenerator = AtomicLong(1)

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        transactionDao = database.transactionDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun testInsertAndGetById() = runBlocking {
        val entity = createTransactionEntity()
        val id = transactionDao.insert(entity)
        assertTrue(id > 0)

        val fetched = transactionDao.getById(id).first()
        assertNotNull(fetched)
        assertEquals(entity.amountPaise, fetched!!.amountPaise)
        assertEquals(entity.type, fetched.type)
        assertEquals(entity.merchantClean, fetched.merchantClean)
    }

    @Test
    fun testInsertAllWithDedupe() = runBlocking {
        val entity1 = createTransactionEntity(upiRefNo = "UPI_DEDUPE_001")
        val entity2 = createTransactionEntity(upiRefNo = "UPI_DEDUPE_001") // Same UPI ref
        val entity3 = createTransactionEntity(upiRefNo = "UPI_DEDUPE_002")

        val ids = transactionDao.insertAll(listOf(entity1, entity2, entity3))

        // Should only insert 2 (entity2 is duplicate)
        assertEquals(2, ids.count { it > 0 })
        assertEquals(0, ids.count { it == 0L }) // OnConflictStrategy.IGNORE returns 0 for duplicates

        val all = transactionDao.getAllPaged(10, 0).first()
        assertEquals(2, all.size)
    }

    @Test
    fun testGetByUpiRefNo() = runBlocking {
        val entity = createTransactionEntity(upiRefNo = "UPI_UNIQUE_123")
        transactionDao.insert(entity)

        val fetched = transactionDao.getByUpiRefNo("UPI_UNIQUE_123").first()
        assertNotNull(fetched)
        assertEquals("UPI_UNIQUE_123", fetched!!.upiRefNo)

        val notFound = transactionDao.getByUpiRefNo("NONEXISTENT").first()
        assertNull(notFound)
    }

    @Test
    fun testGetByDateRange() = runBlocking {
        val now = System.currentTimeMillis()
        val yesterday = now - 86400000
        val tomorrow = now + 86400000

        val entity1 = createTransactionEntity(timestamp = yesterday)
        val entity2 = createTransactionEntity(timestamp = now)
        val entity3 = createTransactionEntity(timestamp = tomorrow)

        transactionDao.insertAll(listOf(entity1, entity2, entity3))

        val results = transactionDao.getByDateRange(yesterday, now).first()
        assertEquals(2, results.size)
    }

    @Test
    fun testGetByType() = runBlocking {
        val debitEntity = createTransactionEntity(type = TransactionType.DEBIT)
        val creditEntity = createTransactionEntity(type = TransactionType.CREDIT)

        transactionDao.insertAll(listOf(debitEntity, creditEntity))

        val debits = transactionDao.getByType("DEBIT").first()
        val credits = transactionDao.getByType("CREDIT").first()

        assertEquals(1, debits.size)
        assertEquals(1, credits.size)
        assertEquals(TransactionType.DEBIT, debits[0].type)
        assertEquals(TransactionType.CREDIT, credits[0].type)
    }

    @Test
    fun testSearchTransactions() = runBlocking {
        val entity1 = createTransactionEntity(merchantClean = "Swiggy", merchantRaw = "Swiggy", note = "Lunch")
        val entity2 = createTransactionEntity(merchantClean = "Uber", merchantRaw = "Uber", note = "Ride")
        val entity3 = createTransactionEntity(merchantClean = "Amazon", merchantRaw = "Amazon", note = "Shopping")

        transactionDao.insertAll(listOf(entity1, entity2, entity3))

        val swiggyResults = transactionDao.searchTransactions("%swiggy%", 10).first()
        assertEquals(1, swiggyResults.size)
        assertEquals("Swiggy", swiggyResults[0].merchantClean)

        val uberResults = transactionDao.searchTransactions("%uber%", 10).first()
        assertEquals(1, uberResults.size)

        val allResults = transactionDao.searchTransactions("%%", 10).first()
        assertEquals(3, allResults.size)
    }

    @Test
    fun testGetMonthlySummaries() = runBlocking {
        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(java.util.Calendar.DAY_OF_MONTH, 15)

        val thisMonth = createTransactionEntity(
            timestamp = cal.timeInMillis,
            type = TransactionType.DEBIT,
            amountPaise = 100000
        )
        cal.add(java.util.Calendar.MONTH, -1)
        val lastMonth = createTransactionEntity(
            timestamp = cal.timeInMillis,
            type = TransactionType.DEBIT,
            amountPaise = 50000
        )
        cal.add(java.util.Calendar.MONTH, -1)
        val twoMonthsAgo = createTransactionEntity(
            timestamp = cal.timeInMillis,
            type = TransactionType.CREDIT,
            amountPaise = 200000
        )

        transactionDao.insertAll(listOf(thisMonth, lastMonth, twoMonthsAgo))

        val expenseSummaries = transactionDao.getMonthlyExpenseSummaries(3)
        val incomeSummaries = transactionDao.getMonthlyIncomeSummaries(3)

        assertTrue(expenseSummaries.size >= 2)
        assertEquals(1, incomeSummaries.size)
        assertEquals(200000L, incomeSummaries[0].total)
    }

    @Test
    fun testGetCategoryTotals() = runBlocking {
        val entity1 = createTransactionEntity(categoryId = 1L, amountPaise = 100000, type = TransactionType.DEBIT)
        val entity2 = createTransactionEntity(categoryId = 1L, amountPaise = 50000, type = TransactionType.DEBIT)
        val entity3 = createTransactionEntity(categoryId = 2L, amountPaise = 30000, type = TransactionType.DEBIT)
        val entity4 = createTransactionEntity(categoryId = 1L, amountPaise = 200000, type = TransactionType.CREDIT) // Income, should not count

        transactionDao.insertAll(listOf(entity1, entity2, entity3, entity4))

        val now = System.currentTimeMillis()
        val monthAgo = now - 86400000L * 30
        val totals = transactionDao.getCategoryExpenseSummary(monthAgo, now).first()

        assertEquals(2, totals.size)
        assertEquals(1L, totals[0].categoryId)
        assertEquals(150000L, totals[0].total)
        assertEquals(2L, totals[1].categoryId)
        assertEquals(30000L, totals[1].total)
    }

    @Test
    fun testGetMerchantTotals() = runBlocking {
        val entity1 = createTransactionEntity(merchantClean = "Swiggy", amountPaise = 100000, categoryId = 1L)
        val entity2 = createTransactionEntity(merchantClean = "Swiggy", amountPaise = 50000, categoryId = 1L)
        val entity3 = createTransactionEntity(merchantClean = "Uber", amountPaise = 30000, categoryId = 2L)

        transactionDao.insertAll(listOf(entity1, entity2, entity3))

        val now = System.currentTimeMillis()
        val monthAgo = now - 86400000L * 30
        val totals = transactionDao.getMerchantTotals(monthAgo, now, 10)

        assertEquals(2, totals.size)
        assertEquals("Swiggy", totals[0].merchant)
        assertEquals(150000L, totals[0].total)
        assertEquals(2, totals[0].count)
    }

    @Test
    fun testSearchMerchants() = runBlocking {
        val entity1 = createTransactionEntity(merchantClean = "Swiggy")
        val entity2 = createTransactionEntity(merchantClean = "Swiggy Instamart")
        val entity3 = createTransactionEntity(merchantClean = "Uber")

        transactionDao.insertAll(listOf(entity1, entity2, entity3))

        val results = transactionDao.searchMerchants("%swiggy%", 5)
        assertEquals(2, results.size)
        assertTrue(results.contains("Swiggy"))
        assertTrue(results.contains("Swiggy Instamart"))
    }

    @Test
    fun testDeleteById() = runBlocking {
        val entity = createTransactionEntity()
        val id = transactionDao.insert(entity)

        assertNotNull(transactionDao.getById(id).first())

        val deleted = transactionDao.deleteById(id)
        assertEquals(1, deleted)

        assertNull(transactionDao.getById(id).first())
    }

    private fun createTransactionEntity(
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
    ): TransactionEntity {
        return TransactionEntity(
            id = 0,
            upiRefNo = upiRefNo,
            amountPaise = amountPaise,
            currency = "INR",
            type = type,
            timestamp = timestamp,
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            categoryId = categoryId,
            accountLast4 = accountLast4,
            paymentApp = paymentApp,
            source = source,
            note = note,
            isRecurring = isRecurring
        )
    }
}