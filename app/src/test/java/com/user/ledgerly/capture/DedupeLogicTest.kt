package com.user.ledgerly.capture

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.data.entity.TransactionEntity
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DedupeLogicTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var database: AppDatabase

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun teardown() {
        database.close()
    }

    // ==================== UPI Ref Deduplication Tests ====================

    @Test
    fun testDedupe_byUpiRefExactMatch() = runBlocking {
        val upiRef = "TXN1234567890"
        val transaction = createTransaction(upiRefNo = upiRef)
        database.transactionDao().insert(transaction)

        // Check if duplicate detection works by UPI ref
        val existing = database.transactionDao().getByUpiRefNo(upiRef).firstOrNull()

        assertNotNull(existing)
        assertEquals(upiRef, existing?.upiRefNo)
    }

    @Test
    fun testDedupe_differentUpiRefsAreDifferent() = runBlocking {
        val tx1 = createTransaction(upiRefNo = "TXN1234567890")
        val tx2 = createTransaction(upiRefNo = "TXN1234567891")

        database.transactionDao().insert(tx1)
        val id2 = database.transactionDao().insert(tx2)

        assertTrue(id2 > 0)
    }

    // ==================== Time Window Deduplication Tests ====================

    @Test
    fun testDedupe_amountMatchWithinTimeWindow() = runBlocking {
        val now = System.currentTimeMillis()
        val amount = 25000L  // ₹250

        // Insert existing transaction
        val tx1 = createTransaction(
            upiRefNo = "TXN1234567890",
            amountPaise = amount,
            timestamp = now - 30000  // 30 seconds ago
        )
        database.transactionDao().insert(tx1)

        // Query for similar transactions within 2 minute window
        val timeWindow = now - 120000
        val timeWindowEnd = now + 120000

        val similarInRange = database.transactionDao()
            .getByDateRange(timeWindow, timeWindowEnd)
            .first()

        val foundMatch = similarInRange.any { it.amountPaise == amount }

        assertTrue(foundMatch, "Should find amount match within 2 minute window")
    }

    @Test
    fun testDedupe_amountMatchOutsideTimeWindow() = runBlocking {
        val now = System.currentTimeMillis()
        val amount = 25000L  // ₹250

        // Insert existing transaction 5 minutes ago (outside 2 minute window)
        val tx1 = createTransaction(
            upiRefNo = "TXN1234567890",
            amountPaise = amount,
            timestamp = now - 300000 // 5 minutes ago
        )
        database.transactionDao().insert(tx1)

        // Query for similar transactions within 2 minute window
        val timeWindow = now - 120000
        val timeWindowEnd = now + 120000

        val similarInRange = database.transactionDao()
            .getByDateRange(timeWindow, timeWindowEnd)
            .first()

        val foundMatch = similarInRange.any { it.amountPaise == amount }

        // The existing transaction is at 5 minutes ago, outside our 2 minute window
        // So we shouldn't find it when searching within the window
        assertFalse(foundMatch, "Should NOT find amount match outside 2 minute window")
    }

    @Test
    fun testDedupe_differentAmountsAreDifferent() = runBlocking {
        val now = System.currentTimeMillis()

        // Insert transaction with ₹100
        val tx1 = createTransaction(
            upiRefNo = "TXN1234567890",
            amountPaise = 10000L,
            timestamp = now - 50000
        )
        database.transactionDao().insert(tx1)

        // Query for ₹250 within 2 minute window
        val timeWindow = now - 120000
        val timeWindowEnd = now + 120000

        val similarInRange = database.transactionDao()
            .getByDateRange(timeWindow, timeWindowEnd)
            .first()

        val foundMatch = similarInRange.any { it.amountPaise == 25000L }

        assertFalse(foundMatch, "Different amounts should not match")
    }

    // ==================== SameAmountDifferentTime Tests ====================

    @Test
    fun testDedupe_sameAmountDifferentMinutes() = runBlocking {
        val now = System.currentTimeMillis()
        val amount = 25000L

        // Insert transaction 3 minutes ago
        val tx1 = createTransaction(
            upiRefNo = "TXN1234567890",
            amountPaise = amount,
            timestamp = now - 180000 // 3 minutes ago
        )
        database.transactionDao().insert(tx1)

        // Query for same amount within 2 minute window of "now"
        val timeWindow = now - 120000
        val timeWindowEnd = now + 120000

        val similarInRange = database.transactionDao()
            .getByDateRange(timeWindow, timeWindowEnd)
            .first()

        val foundMatch = similarInRange.any { it.amountPaise == amount }

        // Transaction is 3 minutes old, which is outside our 2 minute dedupe window
        assertFalse(foundMatch, "3 minutes apart should not deduplicate")
    }

    // ==================== Edge Cases ====================

    @Test
    fun testDedupe_zeroAmount() = runBlocking {
        val now = System.currentTimeMillis()

        val tx1 = createTransaction(
            upiRefNo = "TXN1234567890",
            amountPaise = 0L,
            timestamp = now - 10000
        )
        database.transactionDao().insert(tx1)

        val timeWindow = now - 120000
        val timeWindowEnd = now + 120000

        val similarInRange = database.transactionDao()
            .getByDateRange(timeWindow, timeWindowEnd)
            .first()

        val foundMatch = similarInRange.any { it.amountPaise == 0L }

        assertTrue(foundMatch, "Zero amounts should match if within window")
    }

    @Test
    fun testDedupe_largeAmount() = runBlocking {
        val now = System.currentTimeMillis()
        val largeAmount = 50000000L  // ₹500,000

        val tx1 = createTransaction(
            upiRefNo = "TXN1234567890",
            amountPaise = largeAmount,
            timestamp = now - 10000
        )
        database.transactionDao().insert(tx1)

        val timeWindow = now - 120000
        val timeWindowEnd = now + 120000

        val similarInRange = database.transactionDao()
            .getByDateRange(timeWindow, timeWindowEnd)
            .first()

        val foundMatch = similarInRange.any { it.amountPaise == largeAmount }

        assertTrue(foundMatch, "Large amounts should match if within window")
    }

    private fun createTransaction(
        upiRefNo: String,
        amountPaise: Long = 10000L,
        timestamp: Long = System.currentTimeMillis()
    ): TransactionEntity {
        return TransactionEntity(
            id = 0,
            upiRefNo = upiRefNo,
            amountPaise = amountPaise,
            currency = "INR",
            type = TransactionType.DEBIT,
            timestamp = timestamp,
            merchantRaw = "Test Merchant",
            merchantClean = "Test Merchant",
            categoryId = 1L,
            accountLast4 = "1234",
            paymentApp = "Google Pay",
            source = "NOTIFICATION",
            note = "Test note",
            isRecurring = false,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
    }
}