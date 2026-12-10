package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.CategoryRepository
import com.user.ledgerly.domain.enums.SettingsRepository
import com.user.ledgerly.domain.enums.TransactionFilter
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.SavingTip
import com.user.ledgerly.domain.model.SpendLimit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds the list of saving tips for the current month.
 */
@Singleton
class GetSavingsTips @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val settingsRepository: SettingsRepository,
    private val getSpendLimit: GetSpendLimit
) {

    operator fun invoke(): Flow<List<SavingTip>> =
        combine(
            getSpendLimit(),
            settingsRepository.spendingLimitMonths
        ) { limit, months -> limit to months }
            .combine(categoryRepository.observeAll()) { (limit, months), categories ->
                val names = categories.associate { it.id to it.name }
                load(limit, months, names)
            }
            .catch { emit(emptyList()) }

    private suspend fun load(
        limit: SpendLimit,
        months: Int,
        categoryNames: Map<Long, String>
    ): List<SavingTip> {
        val today = LocalDate.now(IST)
        val monthStart = today.withDayOfMonth(1).atStartOfDay(IST).toInstant().toEpochMilli()
        val window = months.coerceIn(1, 12)
        val baselineStart = today.withDayOfMonth(1)
            .minusMonths(window.toLong())
            .atStartOfDay(IST)
            .toInstant()
            .toEpochMilli()

        val currentMonth = transactionRepository
            .observeAll(
                TransactionFilter(
                    startDate = monthStart,
                    endDate = System.currentTimeMillis(),
                    limit = 5_000
                )
            )
            .first()
        val baseline = transactionRepository
            .observeAll(
                TransactionFilter(
                    startDate = baselineStart,
                    endDate = monthStart - 1L,
                    limit = 5_000
                )
            )
            .first()

        return SavingTipsEngine.generate(
            currentMonthTransactions = currentMonth,
            baselineTransactions = baseline,
            baselineMonths = window,
            categoryNames = categoryNames,
            spendLimit = limit,
            today = today
        )
    }

    private companion object {
        val IST: ZoneId = ZoneId.of("Asia/Kolkata")
    }
}
