package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.ReviewQueueRepository
import com.user.ledgerly.domain.model.ReviewItem
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveReviewQueue @Inject constructor(
    private val reviewQueueRepository: ReviewQueueRepository
) {
    operator fun invoke(): Flow<List<ReviewItem>> = reviewQueueRepository.observePending()

    fun observeCount(): Flow<Int> = reviewQueueRepository.observePendingCount()
}
