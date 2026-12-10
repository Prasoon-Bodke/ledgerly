package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.SettingsRepository
import com.user.ledgerly.domain.enums.TransactionFilter
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.SpendLimit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds the learned spending limit from the last N full months of spending.
 * The current month is not part of the baseline, because it is not finished.
 */
@Singleton
class GetSpendLimit @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository
) {

    operator fun invoke(): Flow<SpendLimit> =
        combine(
            settingsRepository.savingsCutPercent,
            settingsRepository.spendingLimitMonths,
            settingsRepository.spendingLimitOverridePaise
        ) { cut, months, manualLimit ->
            LimitSettings(cut, months, manualLimit)
        }
            .map { settings -> load(settings) }
            .catch { emit(SpendLimit.NotReady) }

    private suspend fun load(settings: LimitSettings): SpendLimit {
        val today = LocalDate.now(IST)
        val monthStart = today.withDayOfMonth(1).atStartOfDay(IST).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        val months = settings.months.coerceIn(1, 12)
        val baselineStart = today.withDayOfMonth(1)
            .minusMonths(months.toLong())
            .atStartOfDay(IST)
            .toInstant()
            .toEpochMilli()

        val currentMonth = transactionRepository
            .observeAll(
                TransactionFilter(startDate = monthStart, endDate = now, limit = 5_000)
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

        return SpendLimitCalculator.calculate(
            baselineTransactions = baseline,
            currentMonthTransactions = currentMonth,
            today = today,
            cutPercent = settings.cutPercent,
            baselineMonths = months,
            manualLimitPaise = settings.manualLimitPaise
        )
    }

    private data class LimitSettings(
        val cutPercent: Int,
        val months: Int,
        val manualLimitPaise: Long
    )

    private companion object {
        val IST: ZoneId = ZoneId.of("Asia/Kolkata")
    }
}
