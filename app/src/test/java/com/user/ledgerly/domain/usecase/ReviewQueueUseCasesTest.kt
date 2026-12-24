package com.user.ledgerly.domain.usecase

import com.user.ledgerly.data.fake.FakeReviewQueueRepository
import com.user.ledgerly.data.fake.FakeTransactionRepository
import com.user.ledgerly.domain.model.ReviewItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewQueueUseCasesTest {

    @Test
    fun `approve inserts transaction and removes from review queue`() = runTest {
        val reviewRepo = FakeReviewQueueRepository()
        val txRepo = FakeTransactionRepository()
        val approve = ApproveReviewItem(reviewRepo, txRepo)

        val initial = reviewRepo.observePending().first()
        val target = initial.first()

        val result = approve(target.id)
        assertTrue(result is ApproveReviewItem.Result.Success)
        val insertedId = (result as ApproveReviewItem.Result.Success).value
        assertNotNull(txRepo.getById(insertedId))
        assertNull(reviewRepo.getById(target.id))
        assertEquals(initial.size - 1, reviewRepo.observePending().first().size)
    }

    @Test
    fun `approve with edits preserves edited merchant and amount`() = runTest {
        val reviewRepo = FakeReviewQueueRepository()
        val txRepo = FakeTransactionRepository()
        val approve = ApproveReviewItem(reviewRepo, txRepo)

        val target = reviewRepo.observePending().first().first()
        val edited = target.toTransaction().copy(
            merchantClean = "Blinkit",
            receiverName = "Blinkit",
            amountPaise = 70000L
        )

        val result = approve.invokeWithEdits(target.id, edited)
        assertTrue(result is ApproveReviewItem.Result.Success)
        val saved = txRepo.getById((result as ApproveReviewItem.Result.Success).value)
        assertEquals("Blinkit", saved?.merchantClean)
        assertEquals(70000L, saved?.amountPaise)
        assertEquals(target.source, saved?.source)
        assertNull(reviewRepo.getById(target.id))
    }

    @Test
    fun `ignore removes item and undo restores it`() = runTest {
        val reviewRepo = FakeReviewQueueRepository()
        val ignore = IgnoreReviewItem(reviewRepo)

        val initial = reviewRepo.observePending().first()
        val target = initial.first()

        val ignoreResult = ignore(target.id)
        assertTrue(ignoreResult is IgnoreReviewItem.Result.Success)
        assertNull(reviewRepo.getById(target.id))
        assertEquals(target.id, ignore.ignoredItem.value?.id)

        val undoResult = ignore.undo()
        assertTrue(undoResult is IgnoreReviewItem.Result.Success)
        assertNotNull(reviewRepo.getById(target.id))
        assertNull(ignore.ignoredItem.value)
        assertEquals(initial.size, reviewRepo.observePending().first().size)
    }

    @Test
    fun `approve rejects zero amount item`() = runTest {
        val reviewRepo = FakeReviewQueueRepository()
        val txRepo = FakeTransactionRepository()
        val approve = ApproveReviewItem(reviewRepo, txRepo)

        val badId = reviewRepo.enqueue(
            ReviewItem(merchantRaw = "UNKNOWN", amountPaise = 0L)
        )
        val result = approve(badId)
        assertTrue(result is ApproveReviewItem.Result.Failure)
    }
}
