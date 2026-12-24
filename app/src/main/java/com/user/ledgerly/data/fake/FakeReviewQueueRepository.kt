package com.user.ledgerly.data.fake

import com.user.ledgerly.domain.enums.ReviewQueueRepository
import com.user.ledgerly.domain.model.ReviewItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Duration
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory fake implementation of [ReviewQueueRepository] seeded with sample
 * low-confidence email receipts matching the Ledgerly Stitch design.
 */
@Singleton
class FakeReviewQueueRepository @Inject constructor() : ReviewQueueRepository {

    private val idGenerator = AtomicLong(4L)

    private val itemsFlow = MutableStateFlow(defaultItems())

    override fun observePending(): Flow<List<ReviewItem>> =
        itemsFlow.map { list -> list.sortedByDescending { it.timestamp } }

    override fun observePendingCount(): Flow<Int> =
        itemsFlow.map { it.size }

    override suspend fun getById(id: Long): ReviewItem? =
        itemsFlow.value.firstOrNull { it.id == id }

    override suspend fun enqueue(item: ReviewItem): Long {
        val assignedId = if (item.id > 0L) item.id else idGenerator.getAndIncrement()
        val stored = item.copy(id = assignedId)
        itemsFlow.update { current ->
            current.filterNot { it.id == assignedId } + stored
        }
        return assignedId
    }

    override suspend fun update(item: ReviewItem): Boolean {
        var found = false
        itemsFlow.update { current ->
            current.map {
                if (it.id == item.id) {
                    found = true
                    item
                } else {
                    it
                }
            }
        }
        return found
    }

    override suspend fun remove(id: Long): ReviewItem? {
        var removed: ReviewItem? = null
        itemsFlow.update { current ->
            val target = current.firstOrNull { it.id == id }
            removed = target
            if (target != null) current - target else current
        }
        return removed
    }

    override suspend fun restore(item: ReviewItem): Boolean {
        itemsFlow.update { current ->
            if (current.any { it.id == item.id }) {
                current
            } else {
                current + item
            }
        }
        return true
    }

    companion object {
        fun defaultItems(now: Long = System.currentTimeMillis()): List<ReviewItem> = listOf(
            ReviewItem(
                id = 1L,
                merchantRaw = "RAZORPAY*BLINKIT",
                merchantClean = null,
                amountPaise = 64800L,
                isExpense = true,
                timestamp = now - Duration.ofHours(2).toMillis(),
                source = "EMAIL",
                paymentApp = "GPay",
                accountLast4 = "4821",
                upiRefNo = "432910482910",
                confidence = 0.55f,
                rawSubject = "Debit alert: INR 648.00 spent via UPI"
            ),
            ReviewItem(
                id = 2L,
                merchantRaw = "UPI-PAYTMQR2810",
                merchantClean = null,
                amountPaise = 19000L,
                isExpense = true,
                timestamp = now - Duration.ofDays(1).toMillis(),
                source = "EMAIL",
                paymentApp = "Paytm",
                accountLast4 = "4821",
                upiRefNo = "432910482911",
                confidence = 0.42f,
                rawSubject = "Transaction alert: INR 190.00 debited"
            ),
            ReviewItem(
                id = 3L,
                merchantRaw = "ZOMATO*ORDER",
                merchantClean = null,
                amountPaise = 41500L,
                isExpense = true,
                timestamp = now - Duration.ofDays(3).toMillis(),
                source = "EMAIL",
                paymentApp = "PhonePe",
                accountLast4 = "9012",
                upiRefNo = "432910482912",
                confidence = 0.61f,
                rawSubject = "HDFC Bank UPI payment alert"
            )
        )
    }
}
