package com.user.ledgerly.data.repository

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.domain.model.Budget
import com.user.ledgerly.domain.model.BudgetProgress
import com.user.ledgerly.domain.model.BudgetStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BudgetRepositoryTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var database: AppDatabase
    private lateinit var repository: BudgetRepositoryImpl

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = BudgetRepositoryImpl(database.budgetDao())
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun testGetOrCreateDefaults_creates_budgets_for_month() = runBlocking {
        val budgets = repository.getOrCreateDefaults("2024-12")

        assertEquals(8, budgets.size)
        assertTrue(budgets.all { it.month == "2024-12" })

        // Verify specific category limits
        val foodBudget = budgets.find { it.categoryId == 1L }
        assertNotNull(foodBudget)
        assertEquals(1500000L, foodBudget!!.limitPaise)  // ₹15,000

        val rentBudget = budgets.find { it.categoryId == 9L }
        assertNotNull(rentBudget)
        assertEquals(2500000L, rentBudget!!.limitPaise)  // ₹25,000
    }

    @Test
    fun testGetOrCreateDefaults_returns_existing_budgets() = runBlocking {
        // First call creates them
        val firstCall = repository.getOrCreateDefaults("2024-12")
        assertEquals(8, firstCall.size)

        // Second call should return existing
        val secondCall = repository.getOrCreateDefaults("2024-12")
        assertEquals(8, secondCall.size)
    }

    @Test
    fun testUpdateSpent_increments_spent_amount() = runBlocking {
        // Create a budget first
        val budget = Budget(categoryId = 1, month = "2024-12", limitPaise = 1000000L)
        val id = repository.insert(budget)

        // Update spent
        val result = repository.updateSpent(1L, "2024-12", 100000L)  // ₹1,000

        assertEquals(1, result)

        val updated = repository.getById(id)
        assertNotNull(updated)
        assertEquals(100000L, updated!!.spentPaise)
    }

    @Test
    fun testUpdateSpent_adds_to_existing_spent() = runBlocking {
        val budget = Budget(categoryId = 1, month = "2024-12", limitPaise = 1000000L, spentPaise = 50000L)
        val id = repository.insert(budget)

        repository.updateSpent(1L, "2024-12", 30000L)

        val updated = repository.getById(id)
        assertNotNull(updated)
        assertEquals(80000L, updated!!.spentPaise)  // 50000 + 30000
    }

    @Test
    fun testGetBudgetProgress_returns_correct_progress() = runBlocking {
        val budget = Budget(categoryId = 1, month = "2024-12", limitPaise = 1000000L, spentPaise = 80000L)
        val id = repository.insert(budget)

        val progress = repository.getBudgetProgress("2024-12", 1L)

        assertNotNull(progress)
        assertEquals(8f, progress!!.percentUsed, 0.1f)
        assertEquals(BudgetStatus.GREEN, progress.status)
        assertEquals(80000L, progress.budget.spentPaise)
    }

    @Test
    fun testGetBudgetProgress_returns_null_for_nonexistent() = runBlocking {
        val progress = repository.getBudgetProgress("2024-12", 999L)
        assertNull(progress)
    }

    @Test
    fun testGetMonthlyBudgetProgress_returns_all_progresses() = runBlocking {
        // Insert multiple budgets with different spending levels
        repository.insert(Budget(categoryId = 1, month = "2024-12", limitPaise = 1000000L, spentPaise = 500000L))  // 50% - GREEN
        repository.insert(Budget(categoryId = 2, month = "2024-12", limitPaise = 500000L, spentPaise = 400000L))   // 80% - AMBER
        repository.insert(Budget(categoryId = 3, month = "2024-12", limitPaise = 300000L, spentPaise = 350000L)) // 116% - RED

        val progresses = repository.getMonthlyBudgetProgress("2024-12")

        assertEquals(3, progresses.size)

        // Find each status
        val green = progresses.find { it.budget.categoryId == 1L }
        val amber = progresses.find { it.budget.categoryId == 2L }
        val red = progresses.find { it.budget.categoryId == 3L }

        assertNotNull(green)
        assertEquals(BudgetStatus.GREEN, green!!.status)

        assertNotNull(amber)
        assertEquals(BudgetStatus.AMBER, amber!!.status)

        assertNotNull(red)
        assertEquals(BudgetStatus.RED, red!!.status)
    }

    @Test
    fun testUpdateSpent_returns_0_for_nonexistent_budget() = runBlocking {
        val result = repository.updateSpent(999L, "2024-12", 100000L)
        assertEquals(0, result)
    }

    @Test
    fun testGetById_returns_null_for_nonexistent() = runBlocking {
        val result = repository.getById(999L)
        assertNull(result)
    }

    @Test
    fun testObserveByMonth_emits_budgets() = runBlocking {
        repository.insert(Budget(categoryId = 1, month = "2024-12", limitPaise = 1500000L))
        repository.insert(Budget(categoryId = 2, month = "2024-12", limitPaise = 500000L))

        val budgets = repository.observeByMonth("2024-12").first()

        assertEquals(2, budgets.size)
    }

    @Test
    fun testObserveAll_emits_all_budgets() = runBlocking {
        repository.insert(Budget(categoryId = 1, month = "2024-01", limitPaise = 1500000L))
        repository.insert(Budget(categoryId = 1, month = "2024-02", limitPaise = 1500000L))

        val budgets = repository.observeAll().first()

        assertEquals(2, budgets.size)
    }
}