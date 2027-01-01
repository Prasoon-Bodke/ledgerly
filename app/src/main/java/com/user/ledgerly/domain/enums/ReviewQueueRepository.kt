package com.user.ledgerly.domain.enums

import com.user.ledgerly.domain.model.ReviewItem
import kotlinx.coroutines.flow.Flow

interface ReviewQueueRepository {
    fun observePending(): Flow<List<ReviewItem>>
    fun observePendingCount(): Flow<Int>
    suspend fun getById(id: Long): ReviewItem?
    suspend fun enqueue(item: ReviewItem): Long
    suspend fun update(item: ReviewItem): Boolean
    suspend fun remove(id: Long): ReviewItem?
    suspend fun restore(item: ReviewItem): Boolean
    suspend fun markApproved(id: Long): Boolean = remove(id) != null
    suspend fun markIgnored(id: Long): ReviewItem? = remove(id)
}
