package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.CategoryRepository
import com.user.ledgerly.domain.model.Category
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Observes all available categories (default system categories plus user-created ones)
 * for category pickers and management screens.
 */
class ObserveCategories @Inject constructor(
    private val categoryRepository: CategoryRepository
) {
    operator fun invoke(): Flow<List<Category>> = categoryRepository.observeAll()
}
