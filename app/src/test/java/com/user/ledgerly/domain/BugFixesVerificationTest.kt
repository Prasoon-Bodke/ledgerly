package com.user.ledgerly.domain

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.data.entity.ReviewItemEntity
import com.user.ledgerly.data.repository.BudgetRepositoryImpl
import com.user.ledgerly.data.repository.RoomReviewQueueRepository
import com.user.ledgerly.data.repository.TransactionRepositoryImpl
import com.user.ledgerly.domain.model.ReviewItem
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import com.user.ledgerly.domain.usecase.ApproveReviewItem
import com.user.ledgerly.domain.usecase.GetAnalyticsSummary
import com.user.ledgerly.domain.usecase.IgnoreReviewItem
import com.user.ledgerly.parser.SmsFilterRules
import com.user.ledgerly.parser.SmsRejectReason
import com.user.ledgerly.parser.StrictSmsResult
import com.user.ledgerly.ui.components.parseInrInputToPaise
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BugFixesVerificationTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private lateinit var db: AppDatabase
    private lateinit var txRepo: TransactionRepositoryImpl
    private lateinit var budgetRepo: BudgetRepositoryImpl
    private lateinit var reviewRepo: RoomReviewQueueRepository

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        txRepo = TransactionRepositoryImpl(db.transactionDao())
        budgetRepo = BudgetRepositoryImpl(db.budgetDao())
        reviewRepo = RoomReviewQueueRepository(db.reviewItemDao())
    }

    @After
    fun teardown() {
        db.close()
    }

    // ==================== BUG 1: SMS Date Filtering ====================

    @Test
    fun smsTodayTransactionIsAcceptedUsingExtractedDate() {
        val nowMs = ZonedDateTime.of(2027, 1, 1, 21, 0, 0, 0, ist).toInstant().toEpochMilli()
        val body = "Rs. 189.00 debited from A/c XX1234 on 01-01-2027 14:30:00 to shop@upi. UPI Ref 412345678901."
        val result = SmsFilterRules.evaluate(
            sender = "HDFCBK",
            body = body,
            smsTimestamp = nowMs,
            requireTodayTransactionDate = true,
            nowMs = nowMs
        )
        assertTrue(result is StrictSmsResult.Accepted)
        val accepted = result as StrictSmsResult.Accepted
        val expectedTs = ZonedDateTime.of(2027, 1, 1, 14, 30, 0, 0, ist).toInstant().toEpochMilli()
        assertEquals(expectedTs, accepted.timestamp)
        assertEquals(18900L, accepted.amountPaise)
    }

    @Test
    fun smsYesterdayTransactionReceivedTodayIsRejected() {
        val nowMs = ZonedDateTime.of(2027, 1, 1, 21, 0, 0, 0, ist).toInstant().toEpochMilli()
        val body = "Rs. 500.00 debited from A/c XX1234 on 31-12-2026 to shop@upi. UPI Ref 412345678902."
        val result = SmsFilterRules.evaluate(
            sender = "HDFCBK",
            body = body,
            smsTimestamp = nowMs, // Received today!
            requireTodayTransactionDate = true,
            nowMs = nowMs
        )
        assertTrue(result is StrictSmsResult.Rejected)
        assertEquals(SmsRejectReason.PREVIOUS_DAY_TRANSACTION, (result as StrictSmsResult.Rejected).reason)
    }

    @Test
    fun smsOlderTransactionIsRejected() {
        val nowMs = ZonedDateTime.of(2027, 1, 1, 21, 0, 0, 0, ist).toInstant().toEpochMilli()
        val body = "Rs. 999.00 debited from A/c XX1234 on 15 Dec 2026 to amazon@upi. UPI Ref 412345678903."
        val result = SmsFilterRules.evaluate(
            sender = "ICICIB",
            body = body,
            smsTimestamp = nowMs,
            requireTodayTransactionDate = true,
            nowMs = nowMs
        )
        assertTrue(result is StrictSmsResult.Rejected)
        assertEquals(SmsRejectReason.PREVIOUS_DAY_TRANSACTION, (result as StrictSmsResult.Rejected).reason)
    }

    @Test
    fun smsMissingOrInvalidTransactionDateIsRejected() {
        val nowMs = ZonedDateTime.of(2027, 1, 1, 21, 0, 0, 0, ist).toInstant().toEpochMilli()
        val bodyNoDate = "Rs. 250.00 debited from A/c XX1234 to shop@upi. UPI Ref 412345678904."
        val resultNoDate = SmsFilterRules.evaluate(
            sender = "HDFCBK",
            body = bodyNoDate,
            smsTimestamp = nowMs,
            requireTodayTransactionDate = true,
            nowMs = nowMs
        )
        assertEquals(SmsRejectReason.INVALID_TRANSACTION_DATE, (resultNoDate as StrictSmsResult.Rejected).reason)

        val bodyInvalidDate = "Rs. 250.00 debited on 32/13/2027 from A/c XX1234 to shop@upi. UPI Ref 412345678905."
        val resultInvalid = SmsFilterRules.evaluate(
            sender = "HDFCBK",
            body = bodyInvalidDate,
            smsTimestamp = nowMs,
            requireTodayTransactionDate = true,
            nowMs = nowMs
        )
        assertEquals(SmsRejectReason.INVALID_TRANSACTION_DATE, (resultInvalid as StrictSmsResult.Rejected).reason)
    }

    @Test
    fun smsDuplicateProducesSameSourceId() {
        val nowMs = ZonedDateTime.of(2027, 1, 1, 21, 0, 0, 0, ist).toInstant().toEpochMilli()
        val body = "Rs. 100.00 debited on 01/01/2027 to chai@upi. UPI Ref 412345678906."
        val r1 = SmsFilterRules.evaluate("HDFCBK", body, nowMs, requireTodayTransactionDate = true, nowMs = nowMs)
        val r2 = SmsFilterRules.evaluate("HDFCBK", body, nowMs, requireTodayTransactionDate = true, nowMs = nowMs)
        assertEquals((r1 as StrictSmsResult.Accepted).sourceId, (r2 as StrictSmsResult.Accepted).sourceId)
    }

    // ==================== BUG 2: Monthly Budgets ====================

    @Test
    fun budgetRemainingMatchesUserConfiguredLimitNotHardcoded30k() = runTest {
        val analytics = GetAnalyticsSummary(txRepo, budgetRepo)
        val monthKey = "2027-01"
        val txTime = ZonedDateTime.of(2027, 1, 1, 12, 0, 0, 0, ist).toInstant().toEpochMilli()

        txRepo.insert(
            Transaction(
                upiRef = "REF189",
                amountPaise = 18900L, // ₹189
                timestamp = txTime,
                merchantClean = "Test Merchant",
                isExpense = true,
                type = TransactionType.DEBIT
            )
        )

        // No budget configured -> must NOT fall back to ₹30,000
        val unset = analytics.invokeBudgetRemaining(monthKey).first()
        assertEquals(0L, unset.budgetPaise)
        assertEquals(18900L, unset.spentPaise)
        assertEquals(0L, unset.remainingPaise)
        assertFalse(unset.isOverBudget)

        // Configure ₹200 budget for Jan 2027 -> remaining must be ₹11
        budgetRepo.setMonthlyLimit(monthKey, 20000L)
        val configured = analytics.invokeBudgetRemaining(monthKey).first()
        assertEquals(20000L, configured.budgetPaise)
        assertEquals(18900L, configured.spentPaise)
        assertEquals(1100L, configured.remainingPaise)
        assertFalse(configured.isOverBudget)

        // Other month must remain unconfigured (no auto-copy)
        assertNull(budgetRepo.observeMonthlyLimit("2026-12").first())

        // Overspending check: lower budget to ₹100 -> remaining -₹89
        budgetRepo.setMonthlyLimit(monthKey, 10000L)
        val over = analytics.invokeBudgetRemaining(monthKey).first()
        assertEquals(10000L, over.budgetPaise)
        assertEquals(-8900L, over.remainingPaise)
        assertTrue(over.isOverBudget)
    }

    @Test
    fun parseInrInputHandlesDecimalsAndRejectsInvalid() {
        assertEquals(1000000L, parseInrInputToPaise("10,000"))
        assertEquals(100050L, parseInrInputToPaise("1000.50"))
        assertEquals(100050L, parseInrInputToPaise("1000.5"))
        assertEquals(0L, parseInrInputToPaise("0"))
        assertNull(parseInrInputToPaise(""))
        assertNull(parseInrInputToPaise("abc"))
        assertNull(parseInrInputToPaise("-500"))
    }

    // ==================== BUG 3: Persistent Review Queue ====================

    @Test
    fun reviewQueueStartsEmptyAndPersistsApproveAndIgnoreStates() = runTest {
        assertEquals(0, reviewRepo.observePendingCount().first())

        val approve = ApproveReviewItem(reviewRepo, txRepo)
        val ignore = IgnoreReviewItem(reviewRepo)

        val item1Id = reviewRepo.enqueueWithMessageId(
            ReviewItem(merchantRaw = "REAL_EMAIL_MERCHANT_1", amountPaise = 25000L, source = "EMAIL"),
            messageId = "msg-1@bank.in"
        )
        val item2Id = reviewRepo.enqueueWithMessageId(
            ReviewItem(merchantRaw = "REAL_EMAIL_MERCHANT_2", amountPaise = 45000L, source = "EMAIL"),
            messageId = "msg-2@bank.in"
        )
        assertEquals(2, reviewRepo.observePendingCount().first())

        // Approve item 1 -> status becomes APPROVED, transaction inserted, removed from pending queue
        val approveRes = approve(item1Id)
        assertTrue(approveRes is ApproveReviewItem.Result.Success)
        assertEquals(1, reviewRepo.observePendingCount().first())
        assertEquals(ReviewItemEntity.STATUS_APPROVED, db.reviewItemDao().getById(item1Id)?.status)
        assertTrue(reviewRepo.existsByMessageId("msg-1@bank.in"))
        assertNotNull(txRepo.getById((approveRes as ApproveReviewItem.Result.Success).value))

        // Ignore item 2 -> status becomes IGNORED, removed from pending queue, still exists by messageId
        val ignoreRes = ignore(item2Id)
        assertTrue(ignoreRes is IgnoreReviewItem.Result.Success)
        assertEquals(0, reviewRepo.observePendingCount().first())
        assertEquals(ReviewItemEntity.STATUS_IGNORED, db.reviewItemDao().getById(item2Id)?.status)
        assertTrue(reviewRepo.existsByMessageId("msg-2@bank.in"))

        // Undo ignore restores back to PENDING_REVIEW
        val undoRes = ignore.undo()
        assertTrue(undoRes is IgnoreReviewItem.Result.Success)
        assertEquals(1, reviewRepo.observePendingCount().first())
        assertEquals(ReviewItemEntity.STATUS_PENDING_REVIEW, db.reviewItemDao().getById(item2Id)?.status)
    }
}
