package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.model.SpendLimit
import com.user.ledgerly.domain.model.Transaction
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Pure maths for the learned spending limit. No database, no clock: the caller
 * passes the transactions and the date, so this is easy to test.
 */
object SpendLimitCalculator {

    private val IST: ZoneId = ZoneId.of("Asia/Kolkata")

    /** Share of the largest payments to ignore. One-off spends must not skew the average. */
    private const val TRIM_PERCENT = 5

    fun calculate(
        baselineTransactions: List<Transaction>,
        currentMonthTransactions: List<Transaction>,
        today: LocalDate,
        cutPercent: Int,
        baselineMonths: Int,
        manualLimitPaise: Long = 0L
    ): SpendLimit {
        val months = baselineMonths.coerceIn(1, 12)
        val cut = cutPercent.coerceIn(0, 50)

        val baselineExpenses = baselineTransactions.expenses()
        val currentExpenses = currentMonthTransactions.expenses()

        val baselineStart = today.withDayOfMonth(1).minusMonths(months.toLong())
        val baselineDays = ChronoUnit.DAYS
            .between(baselineStart, today.withDayOfMonth(1))
            .toInt()
            .coerceAtLeast(1)

        val trimCount = baselineExpenses.size * TRIM_PERCENT / 100
        val trimmed = baselineExpenses
            .sortedByDescending { it.amountPaise }
            .drop(trimCount)

        val baselineTotal = trimmed.sumOf { it.amountPaise }
        val baselineDaily = baselineTotal / baselineDays

        val daysInMonth = today.lengthOfMonth()
        val baselineMonthly = baselineDaily * daysInMonth
        val limit = if (manualLimitPaise > 0L) {
            manualLimitPaise
        } else {
            baselineMonthly * (100 - cut) / 100
        }

        val spent = currentExpenses.sumOf { it.amountPaise }
        val todaySpent = currentExpenses
            .filter { it.localDate() == today }
            .sumOf { it.amountPaise }

        val elapsedDays = today.dayOfMonth.coerceAtLeast(1)
        val currentDailyAverage = spent / elapsedDays
        val projected = currentDailyAverage * daysInMonth
        val daysRemaining = daysInMonth - today.dayOfMonth + 1

        val dataDays = baselineExpenses.map { it.localDate() }.distinct().size
        val isReady = baselineExpenses.size >= SpendLimit.MIN_TRANSACTIONS &&
            dataDays >= SpendLimit.MIN_DATA_DAYS &&
            limit > 0L

        return SpendLimit(
            baselineMonthlyPaise = baselineMonthly,
            baselineDailyPaise = baselineDaily,
            limitPaise = limit,
            spentPaise = spent,
            todaySpentPaise = todaySpent,
            dailyAllowancePaise = if (daysInMonth > 0) limit / daysInMonth else 0L,
            currentDailyAveragePaise = currentDailyAverage,
            projectedMonthSpendPaise = projected,
            daysInMonth = daysInMonth,
            daysRemaining = daysRemaining,
            cutPercent = cut,
            baselineMonthsUsed = months,
            transactionCount = baselineExpenses.size,
            isManualLimit = manualLimitPaise > 0L,
            isReady = isReady
        )
    }

    private fun List<Transaction>.expenses(): List<Transaction> =
        filter { it.derivedIsExpense && it.amountPaise > 0L }

    private fun Transaction.localDate(): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(IST).toLocalDate()
}
