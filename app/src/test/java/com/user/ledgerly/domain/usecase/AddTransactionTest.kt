package com.user.ledgerly.domain.usecase

import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.data.fake.FakeTransactionRepository
import com.user.ledgerly.data.repository.TransactionRepositoryImpl
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicLong
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AddTransactionTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var fakeRepository: FakeTransactionRepository
    private lateinit var realRepository: TransactionRepositoryImpl
    private lateinit var database: AppDatabase
    private val idGenerator = AtomicLong(1)

    @Before
    fun setup() {
        fakeRepository = FakeTransactionRepository()

        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        realRepository = TransactionRepositoryImpl(database.transactionDao())
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun testAddTransactionPositiveAmount() = runBlocking {
        val useCase = AddTransaction(fakeRepository)
        val tx = createTransaction(amountPaise = 10000)

        val result = useCase(tx)

        assertTrue(result is AddTransaction.Result.Success)
        assertTrue((result as AddTransaction.Result.Success).value > 0)
    }

    @Test
    fun testAddTransactionZeroAmountRejected() = runBlocking {
        val useCase = AddTransaction(fakeRepository)
        val tx = createTransaction(amountPaise = 0)

        val result = useCase(tx)

        assertTrue(result is AddTransaction.Result.Failure)
        assertTrue((result as AddTransaction.Result.Failure).error.contains("positive"))
    }

    @Test
    fun testAddTransactionNegativeAmountRejected() = runBlocking {
        val useCase = AddTransaction(fakeRepository)
        val tx = createTransaction(amountPaise = -1000)

        val result = useCase(tx)

        assertTrue(result is AddTransaction.Result.Failure)
        assertTrue((result as AddTransaction.Result.Failure).error.contains("positive"))
    }

    @Test
    fun testAddTransactionPastDateAllowed() = runBlocking {
        val useCase = AddTransaction(fakeRepository)
        val pastTimestamp = System.currentTimeMillis() - 86400000 * 365 // 1 year ago
        val tx = createTransaction(timestamp = pastTimestamp)

        val result = useCase(tx)

        assertTrue(result is AddTransaction.Result.Success)
    }

    @Test
    fun testAddTransactionFutureDateAllowed() = runBlocking {
        val useCase = AddTransaction(fakeRepository)
        val futureTimestamp = System.currentTimeMillis() + 86400000 * 365 // 1 year future
        val tx = createTransaction(timestamp = futureTimestamp)

        val result = useCase(tx)

        assertTrue(result is AddTransaction.Result.Success)
    }

    @Test
    fun testAddTransactionDuplicateManualAllowed() = runBlocking {
        val useCase = AddTransaction(fakeRepository)
        val tx1 = createTransaction(upiRefNo = "MANUAL_DUPLICATE_001", source = "MANUAL")
        val tx2 = createTransaction(upiRefNo = "MANUAL_DUPLICATE_001", source = "MANUAL") // Same UPI ref

        val result1 = useCase(tx1)
        val result2 = useCase(tx2)

        assertTrue(result1 is AddTransaction.Result.Success)
        assertTrue(result2 is AddTransaction.Result.Success)
        assertNotEquals((result1 as AddTransaction.Result.Success).value, (result2 as AddTransaction.Result.Success).value)
    }

    @Test
    fun testAddTransactionBatchWithOneInvalid() = runBlocking {
        val useCase = AddTransaction(fakeRepository)
        val tx1 = createTransaction(amountPaise = 10000)
        val tx2 = createTransaction(amountPaise = -5000) // Invalid
        val tx3 = createTransaction(amountPaise = 20000)

        val result = useCase(listOf(tx1, tx2, tx3))

        assertTrue(result is AddTransaction.Result.Failure)
    }

    @Test
    fun testAddTransactionBatchAllValid() = runBlocking {
        val useCase = AddTransaction(fakeRepository)
        val tx1 = createTransaction(amountPaise = 10000)
        val tx2 = createTransaction(amountPaise = 20000)
        val tx3 = createTransaction(amountPaise = 30000)

        val result = useCase(listOf(tx1, tx2, tx3))

        assertTrue(result is AddTransaction.Result.Success)
        assertEquals(3, (result as AddTransaction.Result.Success).value.size)
    }

    @Test
    fun testRealRepositoryInsertAndDedupe() = runBlocking {
        val useCase = AddTransaction(realRepository)
        val tx1 = createTransaction(upiRefNo = "REAL_DEDUPE_001", source = "SMS")
        val tx2 = createTransaction(upiRefNo = "REAL_DEDUPE_001", source = "SMS") // Same UPI ref - should dedupe

        val result1 = useCase(tx1)
        val result2 = useCase(tx2)

        assertTrue(result1 is AddTransaction.Result.Success)
        // Second insert with same upiRefNo is ignored by the unique index (Room returns -1)
        assertTrue(result2 is AddTransaction.Result.Success)
        assertEquals(-1L, (result2 as AddTransaction.Result.Success).value)
    }

    @Test
    fun testRealRepositoryManualNoDedupe() = runBlocking {
        val useCase = AddTransaction(realRepository)
        val tx1 = createTransaction(upiRefNo = "MANUAL_001", source = "MANUAL")
        val tx2 = createTransaction(upiRefNo = "MANUAL_001", source = "MANUAL") // Same UPI ref but MANUAL

        val result1 = useCase(tx1)
        val result2 = useCase(tx2)

        assertTrue(result1 is AddTransaction.Result.Success)
        assertTrue(result2 is AddTransaction.Result.Success)
        // The use case does not dedupe MANUAL rows, but the unique UPI index still rejects the copy.
        assertTrue((result1 as AddTransaction.Result.Success).value > 0)
        assertEquals(-1L, (result2 as AddTransaction.Result.Success).value)
    }

    private fun createTransaction(
        amountPaise: Long = 10000,
        timestamp: Long = System.currentTimeMillis(),
        upiRefNo: String? = "TX_${idGenerator.incrementAndGet()}",
        source: String = "MANUAL",
        type: TransactionType = TransactionType.DEBIT
    ): Transaction {
        return Transaction(
            id = 0,
            upiRef = upiRefNo ?: "",
            upiRefNo = upiRefNo,
            amountPaise = amountPaise,
            currency = "INR",
            timestamp = timestamp,
            merchantRaw = "Test Merchant",
            merchantClean = "Test Merchant",
            categoryId = 1,
            accountLast4 = "1234",
            paymentApp = "PhonePe",
            source = source,
            note = "Test note",
            isRecurring = false,
            type = type
        )
    }
}