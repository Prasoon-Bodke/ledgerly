package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.model.SavingTip
import com.user.ledgerly.domain.model.SavingTipType
import com.user.ledgerly.domain.model.SpendLimit
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SavingTipsEngineTest {

    private val today = LocalDate.of(2026, 12, 15)
    private val categoryNames = mapOf(1L to "Food & Dining", 2L to "Transport")

    private val readyLimit = SpendLimit(
        baselineMonthlyPaise = 1_500_000L,
        baselineDailyPaise = 48_387L,
        limitPaise = 500_000L,
        spentPaise = 200_000L,
        todaySpentPaise = 20_000L,
        dailyAllowancePaise = 16_129L,
        currentDailyAveragePaise = 13_333L,
        projectedMonthSpendPaise = 800_000L,
        daysInMonth = 31,
        daysRemaining = 17,
        cutPercent = 10,
        baselineMonthsUsed = 3,
        transactionCount = 60,
        isReady = true
    )

    @Test
    fun `warns when the month is heading over the limit`() {
        val tips = generate(current = listOf(debit(20_000L, today)), baseline = emptyList())

        assertTrue(tips.any { it.type == SavingTipType.PACE })
        val pace = tips.first { it.type == SavingTipType.PACE }
        assertTrue(pace.description.contains("over your"))
    }

    @Test
    fun `flags a category that is above its normal month`() {
        val baseline = (1..3).map { month ->
            debit(100_000L, LocalDate.of(2026, 9, 10).plusMonths(month.toLong() - 1L))
        }
        val current = listOf(debit(200_000L, LocalDate.of(2026, 12, 4)))

        val tips = generate(current = current, baseline = baseline)

        assertTrue(tips.any { it.type == SavingTipType.CATEGORY_JUMP })
    }

    @Test
    fun `flags many small payments`() {
        val current = (1..10).map { day ->
            debit(5_000L, LocalDate.of(2026, 12, day))
        }

        val tips = generate(current = current, baseline = emptyList())

        assertTrue(tips.any { it.type == SavingTipType.SMALL_SPENDS })
    }

    @Test
    fun `finds a repeat payment across months`() {
        val current = listOf(
            debit(19_900L, LocalDate.of(2026, 12, 3), merchant = "Netflix")
        )
        val baseline = listOf(
            debit(19_900L, LocalDate.of(2026, 11, 3), merchant = "Netflix"),
            debit(19_900L, LocalDate.of(2026, 10, 3), merchant = "Netflix")
        )

        val tips = generate(current = current, baseline = baseline)

        assertTrue(tips.any { it.type == SavingTipType.SUBSCRIPTION })
    }

    @Test
    fun `gives no tips without spending`() {
        val tips = generate(current = emptyList(), baseline = emptyList())

        assertTrue(tips.isEmpty())
    }

    private fun generate(
        current: List<Transaction>,
        baseline: List<Transaction>
    ): List<SavingTip> = SavingTipsEngine.generate(
        currentMonthTransactions = current,
        baselineTransactions = baseline,
        baselineMonths = 3,
        categoryNames = categoryNames,
        spendLimit = readyLimit,
        today = today
    )

    private fun debit(
        amountPaise: Long,
        date: LocalDate,
        merchant: String? = null
    ): Transaction = Transaction(
        upiRef = "",
        amountPaise = amountPaise,
        timestamp = date.atTime(12, 0).atZone(IST).toInstant().toEpochMilli(),
        type = TransactionType.DEBIT,
        isExpense = true,
        categoryId = 1L,
        merchantClean = merchant
    )

    private companion object {
        val IST: ZoneId = ZoneId.of("Asia/Kolkata")
    }
}
