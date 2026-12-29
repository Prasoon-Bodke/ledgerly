package com.user.ledgerly.data.repository

import com.user.ledgerly.data.dao.ReviewItemDao
import com.user.ledgerly.data.entity.ReviewItemEntity
import com.user.ledgerly.domain.enums.ReviewQueueRepository
import com.user.ledgerly.domain.model.ReviewItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Real Room-backed [ReviewQueueRepository]. Starts completely empty on fresh install.
 */
@Singleton
class RoomReviewQueueRepository @Inject constructor(
    private val reviewItemDao: ReviewItemDao
) : ReviewQueueRepository {

    override fun observePending(): Flow<List<ReviewItem>> =
        reviewItemDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observePendingCount(): Flow<Int> =
        reviewItemDao.observeCount()

    override suspend fun getById(id: Long): ReviewItem? =
        reviewItemDao.getById(id)?.toDomain()

    override suspend fun enqueue(item: ReviewItem): Long =
        reviewItemDao.insert(item.toEntity(messageId = null))

    suspend fun enqueueWithMessageId(item: ReviewItem, messageId: String): Long =
        reviewItemDao.insert(item.toEntity(messageId = messageId.trim().takeIf { it.isNotEmpty() }))

    suspend fun existsByMessageId(messageId: String): Boolean =
        reviewItemDao.getByMessageId(messageId.trim()) != null

    override suspend fun update(item: ReviewItem): Boolean {
        val existing = reviewItemDao.getById(item.id) ?: return false
        return reviewItemDao.update(item.toEntity(messageId = existing.messageId)) > 0
    }

    override suspend fun remove(id: Long): ReviewItem? {
        val existing = reviewItemDao.getById(id)?.toDomain() ?: return null
        reviewItemDao.deleteById(id)
        return existing
    }

    override suspend fun restore(item: ReviewItem): Boolean =
        reviewItemDao.insert(item.toEntity(messageId = null)) > 0L

    private fun ReviewItemEntity.toDomain(): ReviewItem = ReviewItem(
        id = id,
        merchantRaw = merchantRaw,
        merchantClean = merchantClean,
        amountPaise = amountPaise,
        isExpense = isExpense,
        timestamp = timestamp,
        source = source,
        paymentApp = paymentApp,
        accountLast4 = accountLast4,
        upiRefNo = upiRefNo,
        confidence = confidence,
        rawSubject = rawSubject
    )

    private fun ReviewItem.toEntity(messageId: String?): ReviewItemEntity = ReviewItemEntity(
        id = id,
        messageId = messageId,
        merchantRaw = merchantRaw,
        merchantClean = merchantClean,
        amountPaise = amountPaise,
        isExpense = isExpense,
        timestamp = timestamp,
        source = source,
        paymentApp = paymentApp,
        accountLast4 = accountLast4,
        upiRefNo = upiRefNo,
        confidence = confidence,
        rawSubject = rawSubject
    )
}
