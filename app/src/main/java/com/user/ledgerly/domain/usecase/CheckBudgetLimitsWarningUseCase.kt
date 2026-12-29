package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.BudgetRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Non-blocking validation helper: warns when the sum of configured category limits
 * exceeds the overall monthly limit.
 */
class CheckBudgetLimitsWarningUseCase @Inject constructor(
    private val budgetRepository: BudgetRepository
) {
    data class Warning(
        val overallLimitPaise: Long,
        val categorySumPaise: Long,
        val message: String
    )

    suspend operator fun invoke(): Warning? {
        val overall = budgetRepository.observeOverallLimit().first() ?: return null
        val categorySum = budgetRepository.observeCategoryBudgets().first().sumOf { it.limitPaise }
        return if (categorySum > overall) {
            Warning(
                overallLimitPaise = overall,
                categorySumPaise = categorySum,
                message = "Category limits total more than your overall monthly limit."
            )
        } else {
            null
        }
    }
}
