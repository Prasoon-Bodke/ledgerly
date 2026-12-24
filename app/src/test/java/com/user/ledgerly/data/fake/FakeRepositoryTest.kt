package com.user.ledgerly.data.fake

import com.user.ledgerly.domain.enums.TransactionFilter
import com.user.ledgerly.domain.model.Category
import com.user.ledgerly.domain.model.MonthSummary
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FakeTransactionRepositoryTest {

    private lateinit var repository: FakeTransactionRepository

    @Before
    fun setup() {
        repository = FakeTransactionRepository()
    }

    @Test
    fun testInsertAndGetById() = runBlocking {
        val transaction = Transaction(
            upiRef = "TEST001",
            upiRefNo = "TEST001",
            amountPaise = 10000,
            timestamp = System.currentTimeMillis(),
            type = TransactionType.DEBIT,
            source = "MANUAL"
        )
        val id = repository.insert(transaction)
        assertTrue(id > 0)

        val fetched = repository.getById(id)
        assertNotNull(fetched)
        assertEquals("TEST001", fetched?.upiRef)
        assertEquals(10000L, fetched?.amountPaise)
    }

    @Test
    fun testInsertAll() = runBlocking {
        val transactions = listOf(
            Transaction(upiRef = "TEST002", upiRefNo = "TEST002", amountPaise = 10000, timestamp = System.currentTimeMillis(), type = TransactionType.DEBIT, source = "MANUAL"),
            Transaction(upiRef = "TEST003", upiRefNo = "TEST003", amountPaise = 20000, timestamp = System.currentTimeMillis(), type = TransactionType.DEBIT, source = "MANUAL"),
        )
        val ids = repository.insertAll(transactions)
        assertEquals(2, ids.size)
        assertTrue(ids.all { it > 0 })

        ids.forEach { id ->
            val fetched = repository.getById(id)
            assertNotNull(fetched)
        }
    }

    @Test
    fun testUpdate() = runBlocking {
        val transaction = Transaction(
            upiRef = "TEST004",
            upiRefNo = "TEST004",
            amountPaise = 10000,
            timestamp = System.currentTimeMillis(),
            type = TransactionType.DEBIT,
            source = "MANUAL"
        )
        val id = repository.insert(transaction)
        val updated = transaction.copy(id = id, amountPaise = 15000, note = "Updated")
        val result = repository.update(updated)
        assertEquals(1, result)

        val fetched = repository.getById(id)
        assertEquals(15000L, fetched?.amountPaise)
        assertEquals("Updated", fetched?.note)
    }

    @Test
    fun testDelete() = runBlocking {
        val transaction = Transaction(
            upiRef = "TEST005",
            upiRefNo = "TEST005",
            amountPaise = 10000,
            timestamp = System.currentTimeMillis(),
            type = TransactionType.DEBIT,
            source = "MANUAL"
        )
        val id = repository.insert(transaction)
        assertNotNull(repository.getById(id))

        val result = repository.delete(id)
        assertEquals(1, result)
        assertNull(repository.getById(id))
    }

    @Test
    fun testDeleteAll() = runBlocking {
        val transactions = listOf(
            Transaction(upiRef = "TEST006", upiRefNo = "TEST006", amountPaise = 10000, timestamp = System.currentTimeMillis(), type = TransactionType.DEBIT, source = "MANUAL"),
            Transaction(upiRef = "TEST007", upiRefNo = "TEST007", amountPaise = 20000, timestamp = System.currentTimeMillis(), type = TransactionType.DEBIT, source = "MANUAL"),
        )
        val ids = repository.insertAll(transactions)
        val result = repository.deleteAll(ids)
        assertEquals(2, result)
        ids.forEach { assertNull(repository.getById(it)) }
    }

    @Test
    fun testGetByUpiRef() = runBlocking {
        val transaction = Transaction(
            upiRef = "UNIQUE_REF_123",
            upiRefNo = "UNIQUE_REF_123",
            amountPaise = 10000,
            timestamp = System.currentTimeMillis(),
            type = TransactionType.DEBIT,
            source = "MANUAL"
        )
        repository.insert(transaction)
        val fetched = repository.getByUpiRef("UNIQUE_REF_123")
        assertNotNull(fetched)
        assertEquals("UNIQUE_REF_123", fetched?.upiRef)

        val notFound = repository.getByUpiRef("NONEXISTENT")
        assertNull(notFound)
    }

    @Test
    fun testObserveAll() = runBlocking {
        val filter = TransactionFilter(limit = 100)
        val transactions = repository.observeAll(filter).first()
        assertTrue(transactions.size >= 10)
    }

    @Test
    fun testObserveByMonth() = runBlocking {
        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = now
        val month = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault()).format(cal.time)

        val filter = TransactionFilter(limit = 50)
        val transactions = repository.observeByMonth(month, filter).first()
        assertTrue(transactions.size > 0)
    }

    @Test
    fun testGetTotalExpenseInRange() = runBlocking {
        val now = System.currentTimeMillis()
        val monthAgo = now - 86400000L * 30
        val total = repository.getTotalExpenseInRange(monthAgo, now)
        assertTrue(total > 0)
    }

    @Test
    fun testGetTotalIncomeInRange() = runBlocking {
        val now = System.currentTimeMillis()
        val monthAgo = now - 86400000L * 30
        val total = repository.getTotalIncomeInRange(monthAgo, now)
        assertTrue(total > 0)
    }

    @Test
    fun testGetMonthlySummaries() = runBlocking {
        val summaries = repository.getMonthlySummaries(12)
        assertEquals(12, summaries.size)
        summaries.forEach { summary ->
            assertTrue(summary.month.matches(Regex("\\d{4}-\\d{2}")))
        }
    }

    @Test
    fun testGetCategoryTotals() = runBlocking {
        val now = System.currentTimeMillis()
        val monthAgo = now - 86400000L * 30
        val totals = repository.getCategoryTotals(monthAgo, now, true)
        assertTrue(totals.size > 0)
        totals.forEach { total ->
            assertTrue(total.totalPaise > 0)
            assertTrue(total.percentage >= 0f)
        }
    }

    @Test
    fun testGetMerchantTotals() = runBlocking {
        val now = System.currentTimeMillis()
        val monthAgo = now - 86400000L * 30
        val totals = repository.getMerchantTotals(monthAgo, now, true, 10)
        assertTrue(totals.size > 0)
        assertTrue(totals.size <= 10)
        totals.forEach { total ->
            assertTrue(total.totalPaise > 0)
            assertTrue(total.transactionCount > 0)
        }
    }

    @Test
    fun testSearchMerchants() = runBlocking {
        val results = repository.searchMerchants("swiggy", 5)
        assertTrue(results.any { it.contains("Swiggy") })
    }

    @Test
    fun testSampleDataContainsIndianMerchants() = runBlocking {
        val filter = TransactionFilter(limit = 100)
        val transactions = repository.observeAll(filter).first()

        val merchantNames = transactions.map { it.displayName }.toSet()
        assertTrue("Should contain Swiggy", merchantNames.any { it.contains("Swiggy") })
        assertTrue("Should contain Uber", merchantNames.any { it.contains("Uber") })
        assertTrue("Should contain Zepto", merchantNames.any { it.contains("Zepto") })
        assertTrue("Should contain Jio", merchantNames.any { it.contains("Jio") })
        assertTrue("Should contain rent/landlord", merchantNames.any { it.contains("Landlord") })
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FakeCategoryRepositoryTest {

    private lateinit var repository: FakeCategoryRepository

    @Before
    fun setup() {
        repository = FakeCategoryRepository()
    }

    @Test
    fun testInitializeDefaults() = runBlocking {
        repository.initializeDefaults()
        val categories = repository.observeAll().first()
        assertEquals(10, categories.size) // 10 default categories (Investments and Transfers removed, Rent added)
        assertTrue(categories.all { it.isSystem })
    }

    @Test
    fun testGetDefaultCategories() = runBlocking {
        val categories = repository.getDefaultCategories()
        assertEquals(10, categories.size)
    }

    @Test
    fun testInsertCustomCategory() = runBlocking {
        repository.initializeDefaults()
        val custom = Category(name = "Custom Category", icon = "star", color = 0xFFFF0000.toInt())
        val id = repository.insert(custom)
        assertTrue(id > 0)

        val fetched = repository.getById(id)
        assertNotNull(fetched)
        assertEquals("Custom Category", fetched?.name)
        assertFalse(fetched?.isSystem == true)
    }

    @Test
    fun testGetAllWithChildren() = runBlocking {
        repository.initializeDefaults()
        val withChildren = repository.getAllWithChildren()
        assertEquals(10, withChildren.size) // All top level
        withChildren.forEach { cwc ->
            assertNull(cwc.category.parentId)
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FakeBudgetRepositoryTest {

    private lateinit var transactionRepo: FakeTransactionRepository
    private lateinit var budgetRepo: FakeBudgetRepository

    @Before
    fun setup() {
        transactionRepo = FakeTransactionRepository()
        budgetRepo = FakeBudgetRepository(transactionRepo)
    }

    @Test
    fun testGetOrCreateDefaults() = runBlocking {
        val month = "2024-12"
        val budgets = budgetRepo.getOrCreateDefaults(month)
        assertEquals(8, budgets.size) // 8 default budget categories
        budgets.forEach { budget ->
            assertEquals(month, budget.month)
            assertTrue(budget.limitPaise > 0)
        }
    }

    @Test
    fun testInsertBudget() = runBlocking {
        val budget = com.user.ledgerly.domain.model.Budget(categoryId = 1, month = "2024-12", limitPaise = 2000000)
        val id = budgetRepo.insert(budget)
        assertTrue(id > 0)

        val fetched = budgetRepo.getById(id)
        assertNotNull(fetched)
        assertEquals(2000000L, fetched?.limitPaise)
    }

    @Test
    fun testObserveByMonth() = runBlocking {
        val month = "2024-12"
        budgetRepo.getOrCreateDefaults(month)
        val budgets = budgetRepo.observeByMonth(month).first()
        assertEquals(8, budgets.size)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FakeSettingsRepositoryTest {

    private lateinit var repository: FakeSettingsRepository

    @Before
    fun setup() {
        repository = FakeSettingsRepository()
    }

    @Test
    fun testDefaultValues() = runBlocking {
        assertFalse(repository.isBiometricEnabled.first())
        assertTrue(repository.isAutoCategorizeEnabled.first())
        assertFalse(repository.isSmsPermissionGranted.first())
        assertFalse(repository.isNotificationPermissionGranted.first())
        assertEquals(0, repository.selectedTheme.first())
        assertEquals("INR", repository.selectedCurrency.first())
    }

    @Test
    fun testSetBiometricEnabled() = runBlocking {
        repository.setBiometricEnabled(true)
        assertTrue(repository.isBiometricEnabled.first())

        repository.setBiometricEnabled(false)
        assertFalse(repository.isBiometricEnabled.first())
    }

    @Test
    fun testSetTheme() = runBlocking {
        repository.setTheme(1) // Light
        assertEquals(1, repository.selectedTheme.first())

        repository.setTheme(2) // Dark
        assertEquals(2, repository.selectedTheme.first())
    }

    @Test
    fun testSetDefaultMonthlyBudget() = runBlocking {
        repository.setDefaultMonthlyBudget(5000000L) // ₹50,000
        assertEquals(5000000L, repository.defaultMonthlyBudgetPaise.first())
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FakeCaptureRepositoryTest {

    private lateinit var repository: FakeCaptureRepository

    @Before
    fun setup() {
        repository = FakeCaptureRepository()
    }

    @Test
    fun testRequestSmsPermission() = runBlocking {
        val granted = repository.requestSmsPermission()
        assertTrue(granted)
        assertEquals(com.user.ledgerly.domain.enums.PermissionStatus.GRANTED, repository.smsPermissionStatus.first())
    }

    @Test
    fun testRequestNotificationPermission() = runBlocking {
        val granted = repository.requestNotificationPermission()
        assertTrue(granted)
        assertEquals(com.user.ledgerly.domain.enums.PermissionStatus.GRANTED, repository.notificationPermissionStatus.first())
    }

    @Test
    fun testStartStopSmsCapture() = runBlocking {
        assertFalse(repository.isSmsCaptureActive.first())

        repository.startSmsCapture()
        assertTrue(repository.isSmsCaptureActive.first())
        assertTrue(repository.lastCaptureTime.first() > 0)

        repository.stopSmsCapture()
        assertFalse(repository.isSmsCaptureActive.first())
    }

    @Test
    fun testStartStopNotificationCapture() = runBlocking {
        assertFalse(repository.isNotificationCaptureActive.first())

        repository.startNotificationCapture()
        assertTrue(repository.isNotificationCaptureActive.first())

        repository.stopNotificationCapture()
        assertFalse(repository.isNotificationCaptureActive.first())
    }

    @Test
    fun testStartStopImapCapture() = runBlocking {
        assertFalse(repository.isImapCaptureActive.first())

        repository.startImapCapture()
        assertTrue(repository.isImapCaptureActive.first())
        assertTrue(repository.lastEmailSyncTime.first() > 0)

        repository.stopImapCapture()
        assertFalse(repository.isImapCaptureActive.first())
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FakeAppLockManagerTest {

    private lateinit var manager: FakeAppLockManager

    @Before
    fun setup() {
        manager = FakeAppLockManager()
    }

    @Test
    fun testDefaultState() = runBlocking {
        assertFalse(manager.isLockEnabled.first())
        assertFalse(manager.isLocked.first())
        assertTrue(manager.biometricAvailable.first())
    }

    @Test
    fun testEnableDisableLock() = runBlocking {
        manager.enableLock()
        assertTrue(manager.isLockEnabled.first())
        assertTrue(manager.isLocked.first())

        manager.disableLock()
        assertFalse(manager.isLockEnabled.first())
        assertFalse(manager.isLocked.first())
    }

    @Test
    fun testLockUnlock() = runBlocking {
        manager.enableLock()
        assertTrue(manager.isLocked.first())

        manager.unlock()
        assertFalse(manager.isLocked.first())

        manager.lockNow()
        assertTrue(manager.isLocked.first())
    }

    @Test
    fun testAuthenticate() = runBlocking {
        // Without lock enabled
        val result1 = manager.authenticate("Test")
        assertTrue(result1 is com.user.ledgerly.domain.enums.AuthenticationResult.Success)

        // With lock enabled
        manager.enableLock()
        val result2 = manager.authenticate("Test")
        assertTrue(result2 is com.user.ledgerly.domain.enums.AuthenticationResult.Success)
        assertFalse(manager.isLocked.first()) // Should unlock after auth
    }

    @Test
    fun testOnAppBackgroundForeground() = runBlocking {
        manager.enableLock()
        assertTrue(manager.isLocked.first())

        manager.onAppBackground()
        assertTrue(manager.isLocked.first())

        manager.onAppForeground()
        // Should remain locked until authenticated
        assertTrue(manager.isLocked.first())
    }
}