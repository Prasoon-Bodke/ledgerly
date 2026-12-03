package com.prasoon.ledgerly.domain.usecase

import com.prasoon.ledgerly.data.repository.TransactionRepositoryImpl
import com.prasoon.ledgerly.domain.model.AnalyticsSummary.PaymentAppTotal
import com.prasoon.ledgerly.domain.model.MonthSummary
import com.prasoon.ledgerly.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Provides comprehensive analytics data computed from transactions.
 * All calculations happen in the domain/data layer - never in the UI.
 */
@Singleton
class GetAnalyticsSummary @Inject constructor(
    private val transactionRepository: TransactionRepositoryImpl
) {

    /**
     * Get summary for "today" based on IST timezone.
     * Returns expense, income, net, and counts for today.
     */
    operator fun invoke(): Flow<TodaySummary> = flow {
        val (start, end) = getTodayBoundaries()
        val expense = transactionRepository.getTotalExpenseInRange(start, end)
        val income = transactionRepository.getTotalIncomeInRange(start, end)
        val expenseCount = transactionRepository.getTransactionCountInRange(start, end, true)
        val incomeCount = transactionRepository.getTransactionCountInRange(start, end, false)

        emit(TodaySummary(
            expensePaise = expense,
            incomePaise = income,
            netPaise = income - expense,
            expenseCount = expenseCount,
            incomeCount = incomeCount
        ))
    }

    /**
     * Get month-to-date totals (from 1st of current month to now).
     */
    operator fun invokeMonthToDate(): Flow<MonthToDateSummary> = flow {
        val (start, end) = getMonthToDateBoundaries()
        val expense = transactionRepository.getTotalExpenseInRange(start, end)
        val income = transactionRepository.getTotalIncomeInRange(start, end)

        emit(MonthToDateSummary(
            expensePaise = expense,
            incomePaise = income,
            netPaise = income - expense
        ))
    }

    /**
     * Get last 6 months of expense totals.
     */
    operator fun invokeSixMonthTotals(): Flow<SixMonthTotals> = flow {
        val summaries = transactionRepository.getMonthlySummaries(6)
        emit(SixMonthTotals(summaries))
    }

    /**
     * Get category totals for donut chart - current month.
     */
    operator fun invokeCategoryTotals(): Flow<List<CategoryTotal>> = flow {
        val (start, end) = getMonthToDateBoundaries()
        val totals = transactionRepository.getCategoryExpenseSummary(start, end, isExpense = true)
        emit(totals)
    }

    /**
     * Get budget remaining for current month.
     */
    operator fun invokeBudgetRemaining(): Flow<BudgetSummary> = flow {
        val (start, end) = getMonthToDateBoundaries()
        val expense = transactionRepository.getTotalExpenseInRange(start, end)
        val budget = transactionRepository.getCurrentMonthBudget()

        emit(BudgetSummary(
            budgetPaise = budget.limitPaise,
            spentPaise = expense,
            remainingPaise = budget.limitPaise - expense,
            isOverBudget = expense > budget.limitPaise,
            percentageUsed = if (budget.limitPaise > 0) {
                (expense.toFloat() / budget.limitPaise.toFloat()) * 100f
            } else 0f
        ))
    }

    /**
     * Get change vs previous month (expense only).
     */
    operator fun invokeChangeVsPreviousMonth(): Flow<PercentChange> = flow {
        val currentMonth = getCurrentMonthKey()
        val previousMonth = getPreviousMonthKey()

        val currentExpense = getCurrentMonthExpense(currentMonth)
        val previousExpense = getCurrentMonthExpense(previousMonth)
        val percentage = if (previousExpense > 0) {
            ((currentExpense - previousExpense).toFloat() / previousExpense.toFloat()) * 100f
        } else {
            if (currentExpense > 0) 100f else 0f
        }

        emit(PercentChange(
            currentValue = currentExpense,
            previousValue = previousExpense,
            percentage = percentage
        ))
    }

    /**
     * Get top merchants by spending.
     */
    operator fun invokeTopMerchants(limit: Int = 10): Flow<List<TopMerchant>> = flow {
        val (start, end) = getLast30DaysBoundaries()
        val merchantTotals = transactionRepository.getMerchantTotals(
            startTime = start,
            endTime = end,
            isExpense = true,
            limit = limit
        )

        emit(merchantTotals.map {
            TopMerchant(
                merchantName = it.merchant,
                totalPaise = it.total,
                transactionCount = it.count,
                categoryName = it.categoryName
            )
        })
    }

    /**
     * Get totals by payment app.
     */
    operator fun invokePaymentAppTotals(): Flow<List<PaymentAppTotal>> = flow {
        val (start, end) = getLast30DaysBoundaries()
        val totals = transactionRepository.getByDateRange(start, end).first()
            .filter { it.isExpense }
            .groupBy { it.paymentApp ?: "Unknown" }
            .map { (app, txs) ->
                PaymentAppTotal(
                    paymentApp = app,
                    totalPaise = txs.sumOf { it.amountPaise },
                    transactionCount = txs.size
                )
            }
            .sortedByDescending { it.totalPaise }

        emit(totals)
    }

    /**
     * Get weekly breakdown for current month.
     */
    operator fun invokeWeeklyBreakdown(): Flow<WeeklyBreakdown> = flow {
        val (start, end) = getMonthToDateBoundaries()
        val transactions = transactionRepository.getByDateRange(start, end).first()
            .filter { it.isExpense }

        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = start

        val week1End = getWeekEnd(cal, 1)
        val week2End = getWeekEnd(cal, 2)
        val week3End = getWeekEnd(cal, 3)

        val weekendExpense = transactions.sumOf { tx ->
            val txCal = java.util.Calendar.getInstance()
            txCal.timeInMillis = tx.timestamp
            val dayOfWeek = txCal.get(java.util.Calendar.DAY_OF_WEEK)
            if (dayOfWeek == java.util.Calendar.SATURDAY || dayOfWeek == java.util.Calendar.SUNDAY) {
                tx.amountPaise
            } else 0
        }

        val week1Expense = transactions.filter { it.timestamp <= week1End }.sumOf { it.amountPaise }
        val week2Expense = transactions.filter { it.timestamp > week1End && it.timestamp <= week2End }.sumOf { it.amountPaise }
        val week3Expense = transactions.filter { it.timestamp > week2End && it.timestamp <= week3End }.sumOf { it.amountPaise }
        val week4Expense = transactions.filter { it.timestamp > week3End }.sumOf { it.amountPaise }
        val weekdayExpense = transactions.sumOf { tx ->
            val txCal = java.util.Calendar.getInstance()
            txCal.timeInMillis = tx.timestamp
            val dayOfWeek = txCal.get(java.util.Calendar.DAY_OF_WEEK)
            if (dayOfWeek != java.util.Calendar.SATURDAY && dayOfWeek != java.util.Calendar.SUNDAY) {
                tx.amountPaise
            } else 0
        }

        emit(WeeklyBreakdown(
            week1Expense = week1Expense,
            week2Expense = week2Expense,
            week3Expense = week3Expense,
            week4Expense = week4Expense,
            weekendExpense = weekendExpense,
            weekdayExpense = weekdayExpense
        ))
    }

    private fun getCurrentMonthKey(): String {
        val now = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"))
        return now.format(DateTimeFormatter.ofPattern("yyyy-MM", Locale.getDefault()))
    }

    private fun getPreviousMonthKey(): String {
        val now = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"))
        val prevMonth = now.minusMonths(1)
        return prevMonth.format(DateTimeFormatter.ofPattern("yyyy-MM", Locale.getDefault()))
    }

    private fun getCurrentMonthExpense(monthKey: String): Long {
        val transactions = transactionRepository.getByDateRange(
            getMonthStart(monthKey),
            getMonthEnd(monthKey)
        ).first()
        return transactions.filter { it.isExpense }.sumOf { it.amountPaise }
    }

    private fun getMonthStart(monthKey: String): Long {
        val date = ZonedDateTime.parse("$monthKey-01T00:00:00",
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
                .withZone(ZoneId.of("Asia/Kolkata")))
        return date.toInstant().toEpochMilli()
    }

    private fun getMonthEnd(monthKey: String): Long {
        val date = ZonedDateTime.parse("$monthKey-01T00:00:00",
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
                .withZone(ZoneId.of("Asia/Kolkata")))
            .plusMonths(1).minusSeconds(1)
        return date.toInstant().toEpochMilli()
    }

    private fun getTodayBoundaries(): Pair<Long, Long> {
        val now = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"))
        val start = now.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withMillis(0)
            .toInstant().toEpochMilli()
        // Note: For true "today", we need day boundaries
        val todayStart = now.toLocalDate().atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant().toEpochMilli()
        val todayEnd = now.toLocalDate().atTime(23, 59, 59).plusSeconds(1).toInstant().toEpochMilli()
        return Pair(todayStart, todayEnd)
    }

    private fun getMonthToDateBoundaries(): Pair<Long, Long> {
        val now = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"))
        val start = now.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withMillis(0)
            .toInstant().toEpochMilli()
        val end = now.toInstant().toEpochMilli()
        return Pair(start, end)
    }

    private fun getLast30DaysBoundaries(): Pair<Long, Long> {
        val now = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"))
        val end = now.toInstant().toEpochMilli()
        val start = end - (30 * 24 * 60 * 60 * 1000)
        return Pair(start, end)
    }

    private fun getWeekEnd(calendar: java.util.Calendar, weekNumber: Int): Long {
        val cal = (calendar.clone() as java.util.Calendar)
        cal.add(java.util.Calendar.DAY_OF_MONTH, weekNumber * 7)
        cal.set(java.util.Calendar.HOUR_OF_DAY, 23)
        cal.set(java.util.Calendar.MINUTE, 59)
        cal.set(java.util.Calendar.SECOND, 59)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return cal.timeInMillis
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