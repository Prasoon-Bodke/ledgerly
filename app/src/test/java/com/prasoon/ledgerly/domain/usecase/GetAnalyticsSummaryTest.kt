package com.prasoon.ledgerly.domain.usecase

import com.prasoon.ledgerly.domain.model.Budget
import com.prasoon.ledgerly.domain.model.CategoryTotal
import com.prasoon.ledgerly.domain.model.Transaction
import com.prasoon.ledgerly.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import com.prasoon.ledgerly.data.repository.TransactionRepositoryImpl
import java.util.Calendar

class GetAnalyticsSummaryTest {

    private lateinit var repository: TransactionRepositoryImpl
    private lateinit var useCase: GetAnalyticsSummary

    @Before
    fun setup() {
        repository = mock()
        useCase = GetAnalyticsSummary(repository)
    }

    private fun createTransaction(
        upiRef: String,
        amountPaise: Long,
        timestamp: Long,
        isExpense: Boolean = true,
        categoryId: Long? = null,
        paymentApp: String? = null,
        merchantClean: String? = null
    ): Transaction {
        return Transaction(
            upiRef = upiRef,
            upiRefNo = upiRef,
            amountPaise = amountPaise,
            timestamp = timestamp,
            type = if (isExpense) TransactionType.DEBIT else TransactionType.CREDIT,
            categoryId = categoryId,
            paymentApp = paymentApp,
            merchantClean = merchantClean,
            isExpense = isExpense
        )
    }

    @Test
    fun `today total expense calculation`() = runBlocking {
        val cal = Calendar.getInstance()
        val todayStart = cal.get(Calendar.YEAR) * 10000L + (cal.get(Calendar.MONTH) + 1) * 100L + cal.get(Calendar.DAY_OF_MONTH)
        val todayMillis = todayStart * 86400000L - cal.get(Calendar.HOUR_OF_DAY) * 3600000L - cal.get(Calendar.MINUTE) * 60000L - cal.get(Calendar.SECOND) * 1000L

        val tx1 = createTransaction(upiRef = "TX001", amountPaise = 50000, timestamp = todayMillis + 3600000L, isExpense = true)
        val tx2 = createTransaction(upiRef = "TX002", amountPaise = 25000, timestamp = todayMillis + 7200000L, isExpense = true)

        whenever(repository.getByDateRangeList(Long.MIN_VALUE, Long.MAX_VALUE)).thenReturn(listOf(tx1, tx2))

        val result = useCase.invoke().first()
        assertEquals(75000L, result.expensePaise)
    }

    @Test
    fun `today total income calculation`() = runBlocking {
        val cal = Calendar.getInstance()
        val todayMillis = System.currentTimeMillis()

        val tx1 = createTransaction(upiRef = "TX001", amountPaise = 100000, timestamp = todayMillis, isExpense = false)
        val tx2 = createTransaction(upiRef = "TX002", amountPaise = 50000, timestamp = todayMillis + 3600000L, isExpense = false)

        whenever(repository.getByDateRangeList(Long.MIN_VALUE, Long.MAX_VALUE)).thenReturn(listOf(tx1, tx2))

        val result = useCase.invoke().first()
        assertEquals(150000L, result.incomePaise)
    }

    @Test
    fun `change vs previous month positive percentage`() = runBlocking {
        val currentMonth = "2024-01"
        val previousMonth = "2023-12"

        whenever(repository.getCurrentMonthExpense(currentMonth)).thenReturn(500000.0)
        whenever(repository.getCurrentMonthExpense(previousMonth)).thenReturn(400000.0)

        // 25% increase
        val result = useCase.invokeChangeVsPreviousMonth().first()
        assertEquals(500000L, result.currentValue)
        assertEquals(400000L, result.previousValue)
        assertTrue(result.percentage > 0)
    }

    @Test
    fun `change vs previous month zero previous`() = runBlocking {
        val result = useCase.invokeChangeVsPreviousMonth().first()
        // When previous is 0 and current > 0, percentage should be 100
        assertEquals(100f, result.percentage, 0.1f)
    }

    @Test
    fun `month to date summary calculation`() = runBlocking {
        val now = System.currentTimeMillis()
        val monthStart = now - (now % (30L * 24 * 60 * 60 * 1000)) // Simplified

        val tx1 = createTransaction(upiRef = "TX001", amountPaise = 100000, timestamp = now - 86400000L, isExpense = true)
        val tx2 = createTransaction(upiRef = "TX002", amountPaise = 500000, timestamp = now - 172800000L, isExpense = false)

        whenever(repository.getTotalExpenseInRange(monthStart, System.currentTimeMillis())).thenReturn(100000L)
        whenever(repository.getTotalIncomeInRange(monthStart, System.currentTimeMillis())).thenReturn(500000L)

        val result = useCase.invokeMonthToDate().first()
        assertEquals(100000L, result.expensePaise)
        assertEquals(500000L, result.incomePaise)
        assertEquals(400000L, result.netPaise)
    }

    @Test
    fun `category totals for donut chart`() = runBlocking {
        val now = System.currentTimeMillis()
        val monthStart = now - 25L * 24 * 60 * 60 * 1000
        val monthEnd = now

        val categories = listOf(
            CategoryTotal(categoryId = 1L, categoryName = "Food & Dining", categoryIcon = "restaurant", categoryColor = 0xFFE91E63.toInt(), totalPaise = 300000L, transactionCount = 3, percentage = 50f),
            CategoryTotal(categoryId = 2L, categoryName = "Transport", categoryIcon = "directions_car", categoryColor = 0xFF2196F3.toInt(), totalPaise = 200000L, transactionCount = 2, percentage = 33.3f)
        )

        whenever(repository.getCategoryExpenseSummary(monthStart, monthEnd)).thenReturn(categories)

        val result = useCase.invokeCategoryTotals().first()
        assertEquals(2, result.size)
        assertEquals(300000L, result[0].totalPaise)
        assertEquals("Food & Dining", result[0].categoryName)
    }

    @Test
    fun `budget remaining calculation`() = runBlocking {
        val now = System.currentTimeMillis()
        val monthStart = now - 10L * 24 * 60 * 60 * 1000
        val monthEnd = now

        whenever(repository.getTotalExpenseInRange(monthStart, monthEnd)).thenReturn(2500000L)
        whenever(repository.getCurrentMonthBudget()).thenReturn(
            Budget(id = 1, categoryId = 1, month = "2024-01", limitPaise = 3000000L, spentPaise = 2500000L)
        )

        val result = useCase.invokeBudgetRemaining().first()
        assertEquals(3000000L, result.budgetPaise)
        assertEquals(2500000L, result.spentPaise)
        assertEquals(500000L, result.remainingPaise)
        assertFalse(result.isOverBudget)
        assertEquals(83.33f, result.percentageUsed, 0.01f)
    }

    @Test
    fun `budget over budget warning`() = runBlocking {
        whenever(repository.getCurrentMonthBudget()).thenReturn(
            Budget(id = 1, categoryId = 1, month = "2024-01", limitPaise = 2000000L, spentPaise = 2500000L)
        )

        val result = useCase.invokeBudgetRemaining().first()
        assertTrue(result.isOverBudget)
        assertEquals(125.0f, result.percentageUsed, 0.01f)
    }

    @Test
    fun `six month totals`() = runBlocking {
        val summaries = listOf(
            com.prasoon.ledgerly.domain.model.MonthSummary(month = "2024-01", totalIncomePaise = 1000000L, totalExpensePaise = 500000L, netPaise = 500000L, transactionCount = 5),
            com.prasoon.ledgerly.domain.model.MonthSummary(month = "2024-02", totalIncomePaise = 800000L, totalExpensePaise = 600000L, netPaise = 200000L, transactionCount = 4)
        )

        whenever(repository.getMonthlySummaries(6)).thenReturn(summaries)

        val result = useCase.invokeSixMonthTotals().first()
        assertEquals(6, result.months.size)
    }

    @Test
    fun `top merchants calculation`() = runBlocking {
        val now = System.currentTimeMillis()
        val thirtyDaysAgo = now - 30L * 24 * 60 * 60 * 1000

        val tx1 = createTransaction(upiRef = "TX001", amountPaise = 300000L, timestamp = now - 86400000L, isExpense = true, merchantClean = "Swiggy")
        val tx2 = createTransaction(upiRef = "TX002", amountPaise = 200000L, timestamp = now - 172800000L, isExpense = true, merchantClean = "Swiggy")
        val tx3 = createTransaction(upiRef = "TX003", amountPaise = 150000L, timestamp = now - 259200000L, isExpense = true, merchantClean = "Amazon")

        whenever(repository.getByDateRangeList(thirtyDaysAgo, now)).thenReturn(listOf(tx1, tx2, tx3))

        val result = useCase.invokeTopMerchants(5).first()
        assertEquals("Swiggy", result[0].merchantName)
        assertEquals(500000L, result[0].totalPaise)
        assertEquals("Amazon", result[1].merchantName)
    }

    @Test
    fun `empty transaction handling`() = runBlocking {
        val now = System.currentTimeMillis()
        val monthStart = now - 10L * 24 * 60 * 60 * 1000
        val monthEnd = now

        whenever(repository.getByDateRangeList(monthStart, monthEnd)).thenReturn(emptyList())
        whenever(repository.getTotalExpenseInRange(monthStart, monthEnd)).thenReturn(0L)
        whenever(repository.getTotalIncomeInRange(monthStart, monthEnd)).thenReturn(0L)
        whenever(repository.getCurrentMonthBudget()).thenReturn(Budget(limitPaise = 1000000L))

        val result = useCase.invokeBudgetRemaining().first()
        assertEquals(0L, result.spentPaise)
        assertEquals(1000000L, result.remainingPaise)
        assertFalse(result.isOverBudget)
        assertEquals(0f, result.percentageUsed, 0.01f)
    }

    @Test
    fun `category totals empty handling`() = runBlocking {
        val now = System.currentTimeMillis()
        val monthStart = now - 10L * 24 * 60 * 60 * 1000
        val monthEnd = now

        whenever(repository.getCategoryExpenseSummary(monthStart, monthEnd)).thenReturn(emptyList())

        val result = useCase.invokeCategoryTotals().first()
        assertTrue(result.isEmpty())
    }
}