package com.user.ledgerly.data.db

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.dao.MerchantRuleDao
import com.user.ledgerly.data.entity.MerchantRuleEntity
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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MerchantRuleDaoTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var database: AppDatabase
    private lateinit var merchantRuleDao: MerchantRuleDao

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        merchantRuleDao = database.merchantRuleDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun testInsertAndGetById() = runBlocking {
        val entity = MerchantRuleEntity(
            id = 0,
            merchantName = "Swiggy",
            merchantVpa = "swiggy@upi",
            categoryId = 1,
            isActive = true,
            priority = 10
        )
        val id = merchantRuleDao.insert(entity)
        assertTrue(id > 0)

        val fetched = merchantRuleDao.getById(id).first()
        assertNotNull(fetched)
        assertEquals("Swiggy", fetched!!.merchantName)
        assertEquals("swiggy@upi", fetched.merchantVpa)
        assertEquals(1L, fetched.categoryId)
        assertTrue(fetched.isActive)
        assertEquals(10, fetched.priority)
    }

    @Test
    fun testFindMatchingRule() = runBlocking {
        val rule1 = MerchantRuleEntity(id = 0, merchantName = "Swiggy", merchantVpa = null, categoryId = 1, priority = 5)
        val rule2 = MerchantRuleEntity(id = 0, merchantName = "Swiggy", merchantVpa = "swiggy@upi", categoryId = 2, priority = 10)
        val rule3 = MerchantRuleEntity(id = 0, merchantName = "Uber", merchantVpa = null, categoryId = 2, priority = 5)

        merchantRuleDao.insertAll(listOf(rule1, rule2, rule3))

        // Match by name only - should return higher priority (rule2)
        val match1 = merchantRuleDao.findMatchingRule("Swiggy", null)
        assertNotNull(match1)
        assertEquals(2L, match1!!.categoryId)
        assertEquals(10, match1.priority)

        // Match by VPA - should return rule2
        val match2 = merchantRuleDao.findMatchingRule("Unknown", "swiggy@upi")
        assertNotNull(match2)
        assertEquals(2L, match2!!.categoryId)

        // No match
        val noMatch = merchantRuleDao.findMatchingRule("Unknown", "unknown@upi")
        assertNull(noMatch)
    }

    @Test
    fun testGetAllActive() = runBlocking {
        val active1 = MerchantRuleEntity(id = 0, merchantName = "Swiggy", merchantVpa = null, categoryId = 1, isActive = true, priority = 5)
        val active2 = MerchantRuleEntity(id = 0, merchantName = "Uber", merchantVpa = null, categoryId = 2, isActive = true, priority = 10)
        val inactive = MerchantRuleEntity(id = 0, merchantName = "Old Merchant", merchantVpa = null, categoryId = 3, isActive = false, priority = 5)

        merchantRuleDao.insertAll(listOf(active1, active2, inactive))

        val activeRules = merchantRuleDao.getAllActive().first()
        assertEquals(2, activeRules.size)
        assertTrue(activeRules.all { it.isActive })
        // Should be sorted by priority DESC
        assertEquals("Uber", activeRules[0].merchantName) // priority 10
        assertEquals("Swiggy", activeRules[1].merchantName) // priority 5
    }

    @Test
    fun testGetAll() = runBlocking {
        val entities = listOf(
            MerchantRuleEntity(id = 0, merchantName = "Swiggy", merchantVpa = null, categoryId = 1, isActive = true, priority = 5),
            MerchantRuleEntity(id = 0, merchantName = "Uber", merchantVpa = null, categoryId = 2, isActive = true, priority = 10),
        )
        merchantRuleDao.insertAll(entities)

        val all = merchantRuleDao.getAll().first()
        assertEquals(2, all.size)
    }

    @Test
    fun testUniqueConstraint() = runBlocking {
        val rule1 = MerchantRuleEntity(id = 0, merchantName = "Swiggy", merchantVpa = "swiggy@upi", categoryId = 1)
        val rule2 = MerchantRuleEntity(id = 0, merchantName = "Swiggy", merchantVpa = "swiggy@upi", categoryId = 2) // Same name + VPA

        merchantRuleDao.insert(rule1)

        // Second insert with same unique constraint should replace (REPLACE strategy)
        val id2 = merchantRuleDao.insert(rule2)

        val all = merchantRuleDao.getAll().first()
        assertEquals(1, all.size)
        assertEquals(2L, all[0].categoryId)
    }

    @Test
    fun testUpdate() = runBlocking {
        val entity = MerchantRuleEntity(id = 0, merchantName = "Swiggy", merchantVpa = null, categoryId = 1, priority = 5)
        val id = merchantRuleDao.insert(entity)

        val updated = entity.copy(id = id, categoryId = 2, priority = 15, isActive = false)
        val result = merchantRuleDao.update(updated)
        assertEquals(1, result)

        val fetched = merchantRuleDao.getById(id).first()
        assertEquals(2L, fetched!!.categoryId)
        assertEquals(15, fetched.priority)
        assertFalse(fetched.isActive)
    }

    @Test
    fun testDelete() = runBlocking {
        val entity = MerchantRuleEntity(id = 0, merchantName = "Swiggy", merchantVpa = null, categoryId = 1)
        val id = merchantRuleDao.insert(entity)
        assertNotNull(merchantRuleDao.getById(id).first())

        val stored = merchantRuleDao.getById(id).first()!!
        val result = merchantRuleDao.delete(stored)
        assertEquals(1, result)
        assertNull(merchantRuleDao.getById(id).first())
    }
}