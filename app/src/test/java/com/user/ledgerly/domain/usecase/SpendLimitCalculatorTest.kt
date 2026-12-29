package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SpendLimitCalculatorTest {

    private val today = LocalDate.of(2026, 12, 15)

    @Test
    fun `ignores the largest payments and cuts the average by the target`() {
        // 21 payments of ₹1,000 on 21 different days. The top 5% (1 payment) is dropped.
        val baseline = (1..21).map { day ->
            transaction(amountPaise = 100_000L, date = LocalDate.of(2026, 11, day))
        }

        val limit = SpendLimitCalculator.calculate(
            baselineTransactions = baseline,
            currentMonthTransactions = emptyList(),
            today = today,
            cutPercent = 10,
            baselineMonths = 3
        )

        assertEquals(21, limit.transactionCount)
        assertEquals(21_978L, limit.baselineDailyPaise)
        assertEquals(681_318L, limit.baselineMonthlyPaise)
        // No average-based limit is created automatically; user must set a manual limit
        assertEquals(0L, limit.limitPaise)
        assertEquals(10, limit.cutPercent)
        assertFalse(limit.isReady)
        assertFalse(limit.isManualLimit)
    }

    @Test
    fun `manual limit wins over the learned average`() {
        val baseline = (1..21).map { day ->
            transaction(amountPaise = 100_000L, date = LocalDate.of(2026, 11, day))
        }

        val limit = SpendLimitCalculator.calculate(
            baselineTransactions = baseline,
            currentMonthTransactions = emptyList(),
            today = today,
            cutPercent = 10,
            baselineMonths = 3,
            manualLimitPaise = 500_000L
        )

        assertEquals(500_000L, limit.limitPaise)
        assertTrue(limit.isManualLimit)
    }

    @Test
    fun `safe to spend spreads the rest of the limit over the days left`() {
        val limit = SpendLimitCalculator.calculate(
            baselineTransactions = emptyList(),
            currentMonthTransactions = listOf(
                transaction(amountPaise = 100_000L, date = LocalDate.of(2026, 12, 5))
            ),
            today = today,
            cutPercent = 10,
            baselineMonths = 3,
            manualLimitPaise = 310_000L
        )

        assertEquals(100_000L, limit.spentPaise)
        assertEquals(31, limit.daysInMonth)
        assertEquals(17, limit.daysRemaining)
        assertEquals(12_352L, limit.safeToSpendPerDayPaise)
        assertEquals(10_000L, limit.dailyAllowancePaise)
    }

    @Test
    fun `today spend and pace use the current month only`() {
        val limit = SpendLimitCalculator.calculate(
            baselineTransactions = emptyList(),
            currentMonthTransactions = listOf(
                transaction(amountPaise = 20_000L, date = today),
                transaction(amountPaise = 40_000L, date = LocalDate.of(2026, 12, 14))
            ),
            today = today,
            cutPercent = 10,
            baselineMonths = 3,
            manualLimitPaise = 310_000L
        )

        assertEquals(20_000L, limit.todaySpentPaise)
        assertEquals(60_000L, limit.spentPaise)
        assertEquals(4_000L, limit.currentDailyAveragePaise)
        assertEquals(124_000L, limit.projectedMonthSpendPaise)
    }

    @Test
    fun `a few transactions are not enough to be ready`() {
        val baseline = (1..5).map { day ->
            transaction(amountPaise = 100_000L, date = LocalDate.of(2026, 11, day))
        }

        val limit = SpendLimitCalculator.calculate(
            baselineTransactions = baseline,
            currentMonthTransactions = emptyList(),
            today = today,
            cutPercent = 10,
            baselineMonths = 3
        )

        assertFalse(limit.isReady)
    }

    @Test
    fun `refunds are never counted as spending`() {
        val limit = SpendLimitCalculator.calculate(
            baselineTransactions = (1..21).map { day ->
                transaction(amountPaise = 100_000L, date = LocalDate.of(2026, 11, day))
            } + transaction(
                amountPaise = 5_000_000L,
                date = LocalDate.of(2026, 11, 10),
                type = TransactionType.CREDIT
            ),
            currentMonthTransactions = listOf(
                transaction(
                    amountPaise = 900_000L,
                    date = LocalDate.of(2026, 12, 3),
                    type = TransactionType.CREDIT
                )
            ),
            today = today,
            cutPercent = 10,
            baselineMonths = 3
        )

        assertEquals(0L, limit.spentPaise)
        assertEquals(21_978L, limit.baselineDailyPaise)
    }

    private fun transaction(
        amountPaise: Long,
        date: LocalDate,
        type: TransactionType = TransactionType.DEBIT
    ): Transaction = Transaction(
        upiRef = "",
        amountPaise = amountPaise,
        timestamp = date.atTime(12, 0).atZone(IST).toInstant().toEpochMilli(),
        type = type,
        isExpense = type == TransactionType.DEBIT
    )

    private companion object {
        val IST: ZoneId = ZoneId.of("Asia/Kolkata")
    }
}
