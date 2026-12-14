package com.user.ledgerly.data.db

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.dao.BudgetDao
import com.user.ledgerly.data.entity.BudgetEntity
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BudgetDaoTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var database: AppDatabase
    private lateinit var budgetDao: BudgetDao

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        budgetDao = database.budgetDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun testInsertAndGetById() = runBlocking {
        val entity = BudgetEntity(
            id = 0,
            categoryId = 1,
            month = "2024-12",
            limitPaise = 1500000,
            spentPaise = 0
        )
        val id = budgetDao.insert(entity)
        assert(id > 0)

        val fetched = budgetDao.getById(id).first()
        assertNotNull(fetched)
        assertEquals(1L, fetched!!.categoryId)
        assertEquals("2024-12", fetched.month)
        assertEquals(1500000L, fetched.limitPaise)
    }

    @Test
    fun testInsertAllWithReplace() = runBlocking {
        val entity1 = BudgetEntity(id = 0, categoryId = 1, month = "2024-12", limitPaise = 1500000)
        val entity2 = BudgetEntity(id = 0, categoryId = 2, month = "2024-12", limitPaise = 500000)

        val ids1 = budgetDao.insertAll(listOf(entity1, entity2))
        assertEquals(2, ids1.size)

        // Update with REPLACE strategy
        val entity1Updated = BudgetEntity(id = ids1[0], categoryId = 1, month = "2024-12", limitPaise = 2000000)
        val ids2 = budgetDao.insertAll(listOf(entity1Updated))
        assertEquals(1, ids2.size)
        assertEquals(ids1[0], ids2[0]) // Same ID

        val fetched = budgetDao.getById(ids1[0]).first()
        assertEquals(2000000L, fetched!!.limitPaise)
    }

    @Test
    fun testGetByMonth() = runBlocking {
        val entities = listOf(
            BudgetEntity(id = 0, categoryId = 1, month = "2024-12", limitPaise = 1500000),
            BudgetEntity(id = 0, categoryId = 2, month = "2024-12", limitPaise = 500000),
            BudgetEntity(id = 0, categoryId = 1, month = "2024-11", limitPaise = 1000000),
        )
        budgetDao.insertAll(entities)

        val decBudgets = budgetDao.getByMonth("2024-12").first()
        assertEquals(2, decBudgets.size)
        assertTrue(decBudgets.all { it.month == "2024-12" })

        val novBudgets = budgetDao.getByMonth("2024-11").first()
        assertEquals(1, novBudgets.size)
    }

    @Test
    fun testGetByCategoryAndMonth() = runBlocking {
        val entity = BudgetEntity(id = 0, categoryId = 1, month = "2024-12", limitPaise = 1500000)
        val id = budgetDao.insert(entity)

        val fetched = budgetDao.getByCategoryAndMonth(1, "2024-12")
        assertNotNull(fetched)
        assertEquals(id, fetched!!.id)
        assertEquals(1500000L, fetched.limitPaise)

        val notFound = budgetDao.getByCategoryAndMonth(2, "2024-12")
        assertNull(notFound)
    }

    @Test
    fun testDeleteByMonth() = runBlocking {
        val entities = listOf(
            BudgetEntity(id = 0, categoryId = 1, month = "2024-12", limitPaise = 1500000),
            BudgetEntity(id = 0, categoryId = 2, month = "2024-12", limitPaise = 500000),
            BudgetEntity(id = 0, categoryId = 1, month = "2024-11", limitPaise = 1000000),
        )
        budgetDao.insertAll(entities)

        val deleted = budgetDao.deleteByMonth("2024-12")
        assertEquals(2, deleted)

        val remaining = budgetDao.getAll().first()
        assertEquals(1, remaining.size)
        assertEquals("2024-11", remaining[0].month)
    }

    @Test
    fun testObserveAll() = runBlocking {
        val entities = listOf(
            BudgetEntity(id = 0, categoryId = 1, month = "2024-12", limitPaise = 1500000),
            BudgetEntity(id = 0, categoryId = 2, month = "2024-12", limitPaise = 500000),
        )
        budgetDao.insertAll(entities)

        val all = budgetDao.getAll().first()
        assertEquals(2, all.size)
    }

    @Test
    fun testUpdate() = runBlocking {
        val entity = BudgetEntity(id = 0, categoryId = 1, month = "2024-12", limitPaise = 1500000)
        val id = budgetDao.insert(entity)

        val updated = entity.copy(id = id, limitPaise = 2000000, spentPaise = 500000)
        val result = budgetDao.update(updated)
        assertEquals(1, result)

        val fetched = budgetDao.getById(id).first()
        assertEquals(2000000L, fetched!!.limitPaise)
        assertEquals(500000L, fetched.spentPaise)
    }
}