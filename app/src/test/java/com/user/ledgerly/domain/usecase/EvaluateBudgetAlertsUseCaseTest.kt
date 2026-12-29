package com.user.ledgerly.domain.usecase

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.data.fake.FakeSettingsRepository
import com.user.ledgerly.data.repository.BudgetRepositoryImpl
import com.user.ledgerly.data.repository.TransactionRepositoryImpl
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import com.user.ledgerly.worker.BudgetAlertLevel
import com.user.ledgerly.worker.BudgetAlertNotifier
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class EvaluateBudgetAlertsUseCaseTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val dec15 = LocalDate.of(2026, 12, 15).atTime(12, 0).atZone(ist).toInstant().toEpochMilli()
    private val jan01 = LocalDate.of(2027, 1, 1).atTime(12, 0).atZone(ist).toInstant().toEpochMilli()
    private val nov10 = LocalDate.of(2026, 11, 10).atTime(12, 0).atZone(ist).toInstant().toEpochMilli()

    private lateinit var database: AppDatabase
    private lateinit var transactionRepo: TransactionRepositoryImpl
    private lateinit var budgetRepo: BudgetRepositoryImpl
    private lateinit var settingsRepo: FakeSettingsRepository
    private lateinit var fakeNotifier: RecordingNotifier
    private lateinit var useCase: EvaluateBudgetAlertsUseCase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        transactionRepo = TransactionRepositoryImpl(database.transactionDao())
        budgetRepo = BudgetRepositoryImpl(database.budgetDao())
        settingsRepo = FakeSettingsRepository()
        fakeNotifier = RecordingNotifier()
        useCase = EvaluateBudgetAlertsUseCase(
            transactionRepository = transactionRepo,
            budgetRepository = budgetRepo,
            settingsRepository = settingsRepo,
            alertStateDao = database.budgetAlertStateDao(),
            notifier = fakeNotifier
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun noLimitMeansNoAlert() = runTest {
        insertDebit(ref = "R1", amountPaise = 1_000_000L, timestamp = dec15)
        val result = useCase(triggerTimestampMs = dec15, nowMs = dec15)
        assertTrue(result is EvaluateBudgetAlertsUseCase.Result.Skipped)
        assertTrue(fakeNotifier.posted.isEmpty())
    }

    @Test
    fun seventyNinePercentFiresNoAlert() = runTest {
        budgetRepo.setMonthlyLimit(1_000_000L) // Rs 10,000
        insertDebit(ref = "R1", amountPaise = 790_000L, timestamp = dec15)
        val result = useCase(triggerTimestampMs = dec15, nowMs = dec15)
        assertEquals(EvaluateBudgetAlertsUseCase.Result.None, result)
        assertTrue(fakeNotifier.posted.isEmpty())
    }

    @Test
    fun eightyPercentFiresOneWarnAlertAndSameLevelTwiceFiresOnce() = runTest {
        budgetRepo.setMonthlyLimit(1_000_000L) // Rs 10,000
        insertDebit(ref = "R1", amountPaise = 800_000L, timestamp = dec15)

        val first = useCase(triggerTimestampMs = dec15, nowMs = dec15)
        assertTrue(first is EvaluateBudgetAlertsUseCase.Result.Fired)
        assertEquals(BudgetAlertLevel.WARN, (first as EvaluateBudgetAlertsUseCase.Result.Fired).level)
        assertEquals(1, fakeNotifier.posted.size)

        // Second check at same level does not re-fire
        val second = useCase(triggerTimestampMs = dec15, nowMs = dec15)
        assertEquals(EvaluateBudgetAlertsUseCase.Result.None, second)
        assertEquals(1, fakeNotifier.posted.size)
    }

    @Test
    fun jumpingPastBothLevelsFiresOnlyLimitAndMarksWarnFired() = runTest {
        budgetRepo.setMonthlyLimit(1_000_000L)
        insertDebit(ref = "R1", amountPaise = 1_050_000L, timestamp = dec15)

        val result = useCase(triggerTimestampMs = dec15, nowMs = dec15)
        assertTrue(result is EvaluateBudgetAlertsUseCase.Result.Fired)
        assertEquals(BudgetAlertLevel.LIMIT, (result as EvaluateBudgetAlertsUseCase.Result.Fired).level)
        assertEquals(listOf(BudgetAlertLevel.LIMIT), fakeNotifier.posted)

        // Both WARN and LIMIT are stored as fired for (2026-12, 1_000_000)
        val states = database.budgetAlertStateDao().getAllForMonth("2026-12")
        assertEquals(setOf("WARN", "LIMIT"), states.map { it.level }.toSet())
    }

    @Test
    fun raisingLimitReArmsAlerts() = runTest {
        budgetRepo.setMonthlyLimit(1_000_000L)
        insertDebit(ref = "R1", amountPaise = 1_050_000L, timestamp = dec15)
        assertEquals(1, (useCase(nowMs = dec15) as? EvaluateBudgetAlertsUseCase.Result.Fired)?.let { 1 } ?: 0)

        // Raise limit to Rs 12,000 -> Rs 10,500 is 87.5% -> WARN fires for the new limit key
        budgetRepo.setMonthlyLimit(1_200_000L)
        val rearmed = useCase(nowMs = dec15)
        assertTrue(rearmed is EvaluateBudgetAlertsUseCase.Result.Fired)
        assertEquals(BudgetAlertLevel.WARN, (rearmed as EvaluateBudgetAlertsUseCase.Result.Fired).level)
        assertEquals(listOf(BudgetAlertLevel.LIMIT, BudgetAlertLevel.WARN), fakeNotifier.posted)
    }

    @Test
    fun creditDoesNotTriggerOrReduceSpent() = runTest {
        budgetRepo.setMonthlyLimit(1_000_000L)
        transactionRepo.insert(
            Transaction(
                upiRef = "CR1",
                upiRefNo = "CR1",
                amountPaise = 900_000L,
                timestamp = dec15,
                source = "SMS",
                type = TransactionType.CREDIT,
                isExpense = false
            )
        )
        val result = useCase(nowMs = dec15)
        assertEquals(EvaluateBudgetAlertsUseCase.Result.None, result)
        assertTrue(fakeNotifier.posted.isEmpty())
    }

    @Test
    fun oldDatedTransactionDoesNotTrigger() = runTest {
        budgetRepo.setMonthlyLimit(1_000_000L)
        insertDebit(ref = "OLD1", amountPaise = 1_500_000L, timestamp = nov10)
        val result = useCase(triggerTimestampMs = nov10, nowMs = dec15)
        assertTrue(result is EvaluateBudgetAlertsUseCase.Result.Skipped)
        assertTrue(fakeNotifier.posted.isEmpty())
    }

    @Test
    fun bulkImportEvaluatingOnceAtEndFiresAtMostOneAlert() = runTest {
        budgetRepo.setMonthlyLimit(1_000_000L)
        insertDebit(ref = "B1", amountPaise = 400_000L, timestamp = dec15)
        insertDebit(ref = "B2", amountPaise = 450_000L, timestamp = dec15)
        insertDebit(ref = "B3", amountPaise = 300_000L, timestamp = dec15)

        val result = useCase(nowMs = dec15)
        assertTrue(result is EvaluateBudgetAlertsUseCase.Result.Fired)
        assertEquals(BudgetAlertLevel.LIMIT, (result as EvaluateBudgetAlertsUseCase.Result.Fired).level)
        assertEquals(1, fakeNotifier.posted.size)
    }

    @Test
    fun newMonthResetsAlertState() = runTest {
        budgetRepo.setMonthlyLimit(1_000_000L)
        insertDebit(ref = "DEC1", amountPaise = 1_000_000L, timestamp = dec15)
        useCase(nowMs = dec15)
        assertEquals(1, fakeNotifier.posted.size)

        // New month (Jan 2027) starts fresh
        insertDebit(ref = "JAN1", amountPaise = 850_000L, timestamp = jan01)
        val janResult = useCase(nowMs = jan01)
        assertTrue(janResult is EvaluateBudgetAlertsUseCase.Result.Fired)
        assertEquals(BudgetAlertLevel.WARN, (janResult as EvaluateBudgetAlertsUseCase.Result.Fired).level)
        assertEquals(listOf(BudgetAlertLevel.LIMIT, BudgetAlertLevel.WARN), fakeNotifier.posted)
    }

    private suspend fun insertDebit(ref: String, amountPaise: Long, timestamp: Long) {
        transactionRepo.insert(
            Transaction(
                upiRef = ref,
                upiRefNo = ref,
                amountPaise = amountPaise,
                timestamp = timestamp,
                merchantClean = "Shop",
                source = "SMS",
                type = TransactionType.DEBIT,
                isExpense = true
            )
        )
    }

    private class RecordingNotifier : BudgetAlertNotifier {
        val posted = mutableListOf<BudgetAlertLevel>()
        override fun ensureChannel() {}
        override fun areNotificationsAllowed(): Boolean = true
        override fun postAlert(
            level: BudgetAlertLevel,
            spentPaise: Long,
            limitPaise: Long,
            warnThresholdPercent: Int,
            scopeLabel: String
        ): Boolean {
            posted.add(level)
            return true
        }
    }
}
