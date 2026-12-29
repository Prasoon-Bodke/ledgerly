package com.user.ledgerly.domain.usecase

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.categorizer.DefaultCategorizerEngine
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.data.repository.BudgetRepositoryImpl
import com.user.ledgerly.data.repository.MerchantRuleRepositoryImpl
import com.user.ledgerly.data.repository.TransactionRepositoryImpl
import com.user.ledgerly.domain.model.Category
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UpdateTransactionCategoryTest {

    private lateinit var database: AppDatabase
    private lateinit var transactionRepo: TransactionRepositoryImpl
    private lateinit var ruleRepo: MerchantRuleRepositoryImpl
    private lateinit var budgetRepo: BudgetRepositoryImpl
    private lateinit var useCase: UpdateTransactionCategory

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        transactionRepo = TransactionRepositoryImpl(database.transactionDao())
        ruleRepo = MerchantRuleRepositoryImpl(database.merchantRuleDao())
        budgetRepo = BudgetRepositoryImpl(database.budgetDao())
        useCase = UpdateTransactionCategory(transactionRepo, ruleRepo)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun singleCategoryEditUpdatesOnlyThatRowAndLocksIt() = runTest {
        val id1 = transactionRepo.insert(
            tx(ref = "REF1", merchant = "Swiggy", categoryId = 10L)
        )
        val id2 = transactionRepo.insert(
            tx(ref = "REF2", merchant = "Swiggy", categoryId = 10L)
        )

        val result = useCase(transactionId = id1, categoryId = 1L, applyToSameMerchant = false)

        assertEquals(1, result.updatedCount)
        assertFalse(result.ruleSaved)
        val updated1 = transactionRepo.getById(id1)!!
        val untouched2 = transactionRepo.getById(id2)!!
        assertEquals(1L, updated1.categoryId)
        assertTrue(updated1.categoryLockedByUser)
        assertEquals(10L, untouched2.categoryId)
        assertFalse(untouched2.categoryLockedByUser)
    }

    @Test
    fun applyToSameMerchantSavesRuleSkipsLockedRowsAndAppliesToFutureSms() = runTest {
        val id1 = transactionRepo.insert(
            tx(ref = "REF1", merchant = "Zomato", categoryId = 10L)
        )
        val idUnlocked = transactionRepo.insert(
            tx(ref = "REF2", merchant = "zomato", categoryId = 10L)
        )
        val idLocked = transactionRepo.insert(
            tx(ref = "REF3", merchant = "Zomato", categoryId = 5L, locked = true)
        )

        val result = useCase(transactionId = id1, categoryId = 1L, applyToSameMerchant = true)

        assertEquals(2, result.updatedCount) // id1 + idUnlocked (idLocked skipped)
        assertTrue(result.ruleSaved)
        assertEquals(1L, transactionRepo.getById(id1)!!.categoryId)
        assertTrue(transactionRepo.getById(id1)!!.categoryLockedByUser)
        assertEquals(1L, transactionRepo.getById(idUnlocked)!!.categoryId)
        assertEquals(5L, transactionRepo.getById(idLocked)!!.categoryId) // untouched!

        // Saved MerchantRule applies to later SMS transactions
        val rules = ruleRepo.getAllActive().first()
        assertNotNull(rules.firstOrNull { it.merchantName.equals("Zomato", ignoreCase = true) })
        val categorizer = DefaultCategorizerEngine()
        val categories = listOf(
            Category(id = 1L, name = "Food & Dining", icon = "restaurant", color = 0),
            Category(id = 10L, name = "Other", icon = "more_horiz", color = 0)
        )
        val futureSms = tx(ref = "REF_FUTURE", merchant = "Zomato", categoryId = null)
        assertEquals(1L, categorizer.categorize(futureSms, categories, rules))
    }

    @Test
    fun manualMonthlyLimitPersistsAndClearsInRoom() = runTest {
        assertNull(budgetRepo.observeMonthlyLimit().first())

        budgetRepo.setMonthlyLimit(2_500_000L) // ₹25,000
        assertEquals(2_500_000L, budgetRepo.observeMonthlyLimit().first())

        budgetRepo.setMonthlyLimit(1_800_000L) // ₹18,000
        assertEquals(1_800_000L, budgetRepo.observeMonthlyLimit().first())

        budgetRepo.clearMonthlyLimit()
        assertNull(budgetRepo.observeMonthlyLimit().first())
    }

    private fun tx(
        ref: String,
        merchant: String,
        categoryId: Long?,
        locked: Boolean = false
    ): Transaction = Transaction(
        upiRef = ref,
        upiRefNo = ref,
        amountPaise = 25000L,
        timestamp = 1734253800000L,
        merchantRaw = merchant,
        merchantClean = merchant,
        categoryId = categoryId,
        source = "SMS",
        type = TransactionType.DEBIT,
        isExpense = true,
        categoryLockedByUser = locked
    )
}
