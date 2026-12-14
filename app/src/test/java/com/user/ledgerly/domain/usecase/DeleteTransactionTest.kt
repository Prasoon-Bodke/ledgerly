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
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DeleteTransactionTest {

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
    fun testDeleteExistingTransaction() = runBlocking {
        val useCase = DeleteTransaction(fakeRepository)
        val tx = createTransaction()
        val id = fakeRepository.insert(tx)

        val result = useCase.invoke(id)

        assertTrue(result is DeleteTransaction.Result.Success)
    }

    @Test
    fun testDeleteNonExistentTransaction() = runBlocking {
        val useCase = DeleteTransaction(fakeRepository)

        val result = useCase.invoke(999999L)

        assertTrue(result is DeleteTransaction.Result.Failure)
        assertTrue((result as DeleteTransaction.Result.Failure).error.contains("not found"))
    }

    @Test
    fun testDeleteBatch() = runBlocking {
        val useCase = DeleteTransaction(fakeRepository)
        val tx1 = createTransaction()
        val tx2 = createTransaction()
        val tx3 = createTransaction()
        val id1 = fakeRepository.insert(tx1)
        val id2 = fakeRepository.insert(tx2)
        val id3 = fakeRepository.insert(tx3)

        val result = useCase.invoke(listOf(id1, id2, id3))

        assertTrue(result is DeleteTransaction.Result.Success)
        assertEquals(3, (result as DeleteTransaction.Result.Success).value.size)
    }

    @Test
    fun testDeleteBatchWithNonExistent() = runBlocking {
        val useCase = DeleteTransaction(fakeRepository)
        val tx = createTransaction()
        val id = fakeRepository.insert(tx)

        val result = useCase.invoke(listOf(id, 999999L))

        assertTrue(result is DeleteTransaction.Result.Failure)
    }

    @Test
    fun testUndoRestoresExactRow() = runBlocking {
        val useCase = DeleteTransaction(fakeRepository)
        val originalTimestamp = System.currentTimeMillis() - 86400000 // Yesterday
        val tx = createTransaction(timestamp = originalTimestamp, categoryId = 5)
        val id = fakeRepository.insert(tx)

        // Delete
        val deleteResult = useCase(id)
        assertTrue(deleteResult is DeleteTransaction.Result.Success)

        // Undo
        val undoResult = useCase.undo()

        assertTrue(undoResult is DeleteTransaction.Result.Success)
        val restored = (undoResult as DeleteTransaction.Result.Success).value

        // Verify exact same ID
        assertEquals(id, restored.id)
        // Verify exact same timestamp
        assertEquals(originalTimestamp, restored.timestamp)
        // Verify exact same category
        assertEquals(5L, restored.categoryId)
        // Verify exact same amount
        assertEquals(tx.amountPaise, restored.amountPaise)
        // Verify exact same merchant
        assertEquals(tx.merchantClean, restored.merchantClean)
        // Verify exact same type
        assertEquals(tx.type, restored.type)
    }

    @Test
    fun testUndoWhenNothingDeleted() = runBlocking {
        val useCase = DeleteTransaction(fakeRepository)
        useCase.clearUndo()

        val result = useCase.undo()

        assertTrue(result is DeleteTransaction.Result.Failure)
        assertTrue((result as DeleteTransaction.Result.Failure).error.contains("Nothing to undo"))
    }

    @Test
    fun testUndoAfterClearUndo() = runBlocking {
        val useCase = DeleteTransaction(fakeRepository)
        val tx = createTransaction()
        val id = fakeRepository.insert(tx)

        useCase(id)
        useCase.clearUndo()

        val result = useCase.undo()

        assertTrue(result is DeleteTransaction.Result.Failure)
    }

    @Test
    fun testRealRepositoryUndo() = runBlocking {
        val useCase = DeleteTransaction(realRepository)
        val originalTimestamp = System.currentTimeMillis() - 86400000 * 10
        val tx = createTransaction(timestamp = originalTimestamp, categoryId = 3, upiRefNo = "UNDO_TEST_001")
        val id = realRepository.insert(tx)

        // Delete
        val deleteResult = useCase(id)
        assertTrue(deleteResult is DeleteTransaction.Result.Success)

        // Undo
        val undoResult = useCase.undo()

        assertTrue(undoResult is DeleteTransaction.Result.Success)
        val restored = (undoResult as DeleteTransaction.Result.Success).value

        // Verify exact same ID restored
        assertEquals(id, restored.id)
        assertEquals(originalTimestamp, restored.timestamp)
        assertEquals(3L, restored.categoryId)
    }

    private fun createTransaction(
        amountPaise: Long = 10000,
        timestamp: Long = System.currentTimeMillis(),
        categoryId: Long? = 1,
        upiRefNo: String? = "TX_${idGenerator.incrementAndGet()}",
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
            categoryId = categoryId,
            accountLast4 = "1234",
            paymentApp = "PhonePe",
            source = "MANUAL",
            note = "Test note",
            isRecurring = false,
            type = type
        )
    }
}