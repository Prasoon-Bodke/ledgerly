package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.TransactionFilter
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.CategoryTotal
import com.user.ledgerly.domain.model.MonthSummary
import com.user.ledgerly.domain.model.PercentChange
import com.user.ledgerly.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Provides comprehensive analytics data computed from transactions.
 * All calculations happen in the domain layer - never in the UI.
 */
@Singleton
class GetAnalyticsSummary @Inject constructor(
    private val transactionRepository: TransactionRepository
) {

    /** Summary for today in IST. */
    operator fun invoke(): Flow<TodaySummary> = flow {
        val (start, end) = getTodayBoundaries()
        val expenses = transactionRepository
            .observeAll(TransactionFilter(startDate = start, endDate = end, isExpense = true, limit = LIMIT))
            .first()
        val income = transactionRepository
            .observeAll(TransactionFilter(startDate = start, endDate = end, isExpense = false, limit = LIMIT))
            .first()

        emit(
            TodaySummary(
                expensePaise = expenses.sumOf { it.amountPaise },
                incomePaise = income.sumOf { it.amountPaise },
                netPaise = income.sumOf { it.amountPaise } - expenses.sumOf { it.amountPaise },
                expenseCount = expenses.size,
                incomeCount = income.size
            )
        )
    }

    /** Month-to-date totals. */
    fun invokeMonthToDate(): Flow<MonthToDateSummary> = flow {
        val (start, end) = getMonthToDateBoundaries()
        val expense = transactionRepository.getTotalExpenseInRange(start, end)
        val income = transactionRepository.getTotalIncomeInRange(start, end)
        emit(
            MonthToDateSummary(
                expensePaise = expense,
                incomePaise = income,
                netPaise = income - expense
            )
        )
    }

    /** Last 6 months of expense totals. */
    fun invokeSixMonthTotals(): Flow<SixMonthTotals> = flow {
        emit(SixMonthTotals(transactionRepository.getMonthlySummaries(6)))
    }

    /** Category totals for the current month. */
    fun invokeCategoryTotals(): Flow<List<CategoryTotal>> = flow {
        val (start, end) = getMonthToDateBoundaries()
        emit(transactionRepository.getCategoryTotals(start, end, true))
    }

    /** Budget remaining for the current month. */
    fun invokeBudgetRemaining(): Flow<BudgetSummary> = flow {
        val (start, end) = getMonthToDateBoundaries()
        val expense = transactionRepository.getTotalExpenseInRange(start, end)
        emit(
            BudgetSummary(
                budgetPaise = DEFAULT_MONTHLY_BUDGET_PAISE,
                spentPaise = expense,
                remainingPaise = DEFAULT_MONTHLY_BUDGET_PAISE - expense,
                isOverBudget = expense > DEFAULT_MONTHLY_BUDGET_PAISE,
                percentageUsed = if (DEFAULT_MONTHLY_BUDGET_PAISE > 0) {
                    (expense.toFloat() / DEFAULT_MONTHLY_BUDGET_PAISE.toFloat()) * 100f
                } else {
                    0f
                }
            )
        )
    }

    /** Change vs the previous month (expense only). */
    fun invokeChangeVsPreviousMonth(): Flow<PercentChange> = flow {
        val current = getCurrentMonthExpense(getCurrentMonthKey())
        val previous = getCurrentMonthExpense(getPreviousMonthKey())
        val percentage = if (previous > 0L) {
            ((current - previous).toFloat() / previous.toFloat()) * 100f
        } else {
            if (current > 0L) 100f else 0f
        }
        emit(PercentChange(currentValue = current, previousValue = previous, percentage = percentage))
    }

    /** Top merchants by spending in the last 30 days. */
    fun invokeTopMerchants(limit: Int = 10): Flow<List<TopMerchant>> = flow {
        val (start, end) = getLast30DaysBoundaries()
        val totals = transactionRepository.getMerchantTotals(start, end, true, limit)
        emit(
            totals.map {
                TopMerchant(
                    merchantName = it.merchantName,
                    totalPaise = it.totalPaise,
                    transactionCount = it.transactionCount,
                    categoryName = it.categoryName
                )
            }
        )
    }

    /** Totals by payment app in the last 30 days. */
    fun invokePaymentAppTotals(): Flow<List<PaymentAppTotal>> = flow {
        val (start, end) = getLast30DaysBoundaries()
        val totals = transactionRepository
            .observeAll(TransactionFilter(startDate = start, endDate = end, isExpense = true, limit = LIMIT))
            .first()
            .groupBy { it.paymentApp ?: "Unknown" }
            .map { (app, transactions) ->
                PaymentAppTotal(
                    paymentApp = app,
                    totalPaise = transactions.sumOf { it.amountPaise },
                    transactionCount = transactions.size
                )
            }
            .sortedByDescending { it.totalPaise }
        emit(totals)
    }

    /** Week-by-week breakdown for the current month. */
    fun invokeWeeklyBreakdown(): Flow<WeeklyBreakdown> = flow {
        val (start, end) = getMonthToDateBoundaries()
        val transactions = transactionRepository
            .observeAll(TransactionFilter(startDate = start, endDate = end, isExpense = true, limit = LIMIT))
            .first()

        val calendar = java.util.Calendar.getInstance()
        calendar.timeInMillis = start

        val week1End = getWeekEnd(calendar, 1)
        val week2End = getWeekEnd(calendar, 2)
        val week3End = getWeekEnd(calendar, 3)

        fun isWeekend(timestamp: Long): Boolean {
            val txCalendar = java.util.Calendar.getInstance()
            txCalendar.timeInMillis = timestamp
            val day = txCalendar.get(java.util.Calendar.DAY_OF_WEEK)
            return day == java.util.Calendar.SATURDAY || day == java.util.Calendar.SUNDAY
        }

        val weekendExpense = transactions.filter { isWeekend(it.timestamp) }.sumOf { it.amountPaise }
        val weekdayExpense = transactions.filter { !isWeekend(it.timestamp) }.sumOf { it.amountPaise }

        emit(
            WeeklyBreakdown(
                week1Expense = transactions.filter { it.timestamp <= week1End }.sumOf { it.amountPaise },
                week2Expense = transactions
                    .filter { it.timestamp > week1End && it.timestamp <= week2End }
                    .sumOf { it.amountPaise },
                week3Expense = transactions
                    .filter { it.timestamp > week2End && it.timestamp <= week3End }
                    .sumOf { it.amountPaise },
                week4Expense = transactions.filter { it.timestamp > week3End }.sumOf { it.amountPaise },
                weekendExpense = weekendExpense,
                weekdayExpense = weekdayExpense
            )
        )
    }

    private fun getCurrentMonthKey(): String =
        ZonedDateTime.now(IST).format(DateTimeFormatter.ofPattern("yyyy-MM", Locale.getDefault()))

    private fun getPreviousMonthKey(): String =
        ZonedDateTime.now(IST)
            .minusMonths(1)
            .format(DateTimeFormatter.ofPattern("yyyy-MM", Locale.getDefault()))

    private suspend fun getCurrentMonthExpense(monthKey: String): Long {
        return transactionRepository
            .observeAll(
                TransactionFilter(
                    startDate = getMonthStart(monthKey),
                    endDate = getMonthEnd(monthKey),
                    isExpense = true,
                    limit = LIMIT
                )
            )
            .first()
            .sumOf { it.amountPaise }
    }

    private fun getMonthStart(monthKey: String): Long =
        java.time.YearMonth.parse(monthKey)
            .atDay(1)
            .atStartOfDay(IST)
            .toInstant()
            .toEpochMilli()

    private fun getMonthEnd(monthKey: String): Long =
        java.time.YearMonth.parse(monthKey)
            .atEndOfMonth()
            .atTime(23, 59, 59)
            .atZone(IST)
            .toInstant()
            .toEpochMilli()

    private fun getTodayBoundaries(): Pair<Long, Long> {
        val today = ZonedDateTime.now(IST).toLocalDate()
        val start = today.atStartOfDay(IST).toInstant().toEpochMilli()
        val end = today.atTime(23, 59, 59).atZone(IST).toInstant().toEpochMilli()
        return Pair(start, end)
    }

    private fun getMonthToDateBoundaries(): Pair<Long, Long> {
        val now = ZonedDateTime.now(IST)
        val start = now.withDayOfMonth(1)
            .withHour(0)
            .withMinute(0)
            .withSecond(0)
            .withNano(0)
            .toInstant()
            .toEpochMilli()
        return Pair(start, now.toInstant().toEpochMilli())
    }

    private fun getLast30DaysBoundaries(): Pair<Long, Long> {
        val end = ZonedDateTime.now(IST).toInstant().toEpochMilli()
        return Pair(end - 30L * 24L * 60L * 60L * 1000L, end)
    }

    private fun getWeekEnd(calendar: java.util.Calendar, weekNumber: Int): Long {
        val weekCalendar = calendar.clone() as java.util.Calendar
        weekCalendar.add(java.util.Calendar.DAY_OF_MONTH, weekNumber * 7)
        weekCalendar.set(java.util.Calendar.HOUR_OF_DAY, 23)
        weekCalendar.set(java.util.Calendar.MINUTE, 59)
        weekCalendar.set(java.util.Calendar.SECOND, 59)
        weekCalendar.set(java.util.Calendar.MILLISECOND, 0)
        return weekCalendar.timeInMillis
    }

    private companion object {
        val IST: ZoneId = ZoneId.of("Asia/Kolkata")
        const val LIMIT = 5_000
        const val DEFAULT_MONTHLY_BUDGET_PAISE = 3_000_000L
    }
}

// Domain models for return types
data class TodaySummary(
    val expensePaise: Long,
    val incomePaise: Long,
    val netPaise: Long,
    val expenseCount: Int,
    val incomeCount: Int
)

data class MonthToDateSummary(
    val expensePaise: Long,
    val incomePaise: Long,
    val netPaise: Long
)

data class BudgetSummary(
    val budgetPaise: Long,
    val spentPaise: Long,
    val remainingPaise: Long,
    val isOverBudget: Boolean,
    val percentageUsed: Float
)

data class TopMerchant(
    val merchantName: String,
    val totalPaise: Long,
    val transactionCount: Int,
    val categoryName: String?
)

data class PaymentAppTotal(
    val paymentApp: String,
    val totalPaise: Long,
    val transactionCount: Int
)

data class WeeklyBreakdown(
    val week1Expense: Long,
    val week2Expense: Long,
    val week3Expense: Long,
    val week4Expense: Long,
    val weekendExpense: Long,
    val weekdayExpense: Long
) {
    val totalWeekdayExpense: Long = weekdayExpense
    val totalWeekendExpense: Long = weekendExpense
}

data class SixMonthTotals(
    val months: List<MonthSummary>
)
