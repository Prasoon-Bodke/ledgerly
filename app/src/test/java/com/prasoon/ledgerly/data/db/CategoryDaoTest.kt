package com.prasoon.ledgerly.data.db

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.prasoon.ledgerly.data.dao.CategoryDao
import com.prasoon.ledgerly.data.entity.CategoryEntity
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.runBlocking

class CategoryDaoTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var database: AppDatabase
    private lateinit var categoryDao: CategoryDao

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        categoryDao = database.categoryDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun testInsertAndGetById() = runBlocking {
        val entity = CategoryEntity(
            id = 0,
            name = "Food & Dining",
            icon = "restaurant",
            color = 0xFFE91E63,
            parentId = null,
            isSystem = true,
            sortOrder = 1
        )
        val id = categoryDao.insert(entity)
        assert(id > 0)

        val fetched = categoryDao.getById(id).first()
        assertNotNull(fetched)
        assertEquals("Food & Dining", fetched!!.name)
        assertEquals("restaurant", fetched.icon)
        assertEquals(0xFFE91E63, fetched.color)
        assertTrue(fetched.isSystem)
    }

    @Test
    fun testInsertAll() = runBlocking {
        val entities = listOf(
            CategoryEntity(id = 0, name = "Food", icon = "restaurant", color = 0xFFE91E63, parentId = null, isSystem = true, sortOrder = 1),
            CategoryEntity(id = 0, name = "Transport", icon = "car", color = 0xFF2196F3, parentId = null, isSystem = true, sortOrder = 2),
        )
        val ids = categoryDao.insertAll(entities)
        assertEquals(2, ids.size)
        assertTrue(ids.all { it > 0 })
    }

    @Test
    fun testObserveAll() = runBlocking {
        val entities = listOf(
            CategoryEntity(id = 0, name = "Food", icon = "restaurant", color = 0xFFE91E63, parentId = null, isSystem = true, sortOrder = 1),
            CategoryEntity(id = 0, name = "Transport", icon = "car", color = 0xFF2196F3, parentId = null, isSystem = true, sortOrder = 2),
            CategoryEntity(id = 0, name = "Groceries", icon = "cart", color = 0xFF4CAF50, parentId = null, isSystem = true, sortOrder = 3),
        )
        categoryDao.insertAll(entities)

        val all = categoryDao.getAll().first()
        assertEquals(3, all.size)
        // Should be sorted by sortOrder
        assertEquals("Food", all[0].name)
        assertEquals("Transport", all[1].name)
        assertEquals("Groceries", all[2].name)
    }

    @Test
    fun testObserveTopLevel() = runBlocking {
        val food = CategoryEntity(id = 0, name = "Food", icon = "restaurant", color = 0xFFE91E63, parentId = null, isSystem = true, sortOrder = 1)
        val dining = CategoryEntity(id = 0, name = "Dining", icon = "restaurant", color = 0xFFE91E63, parentId = 1, isSystem = true, sortOrder = 1)
        val transport = CategoryEntity(id = 0, name = "Transport", icon = "car", color = 0xFF2196F3, parentId = null, isSystem = true, sortOrder = 2)

        categoryDao.insertAll(listOf(food, transport))
        // Insert dining after food so it gets ID 3
        val diningId = categoryDao.insert(dining)

        val topLevel = categoryDao.getTopLevel().first()
        assertEquals(2, topLevel.size)
        assertTrue(topLevel.all { it.parentId == null })
    }

    @Test
    fun testObserveChildren() = runBlocking {
        val food = CategoryEntity(id = 1, name = "Food", icon = "restaurant", color = 0xFFE91E63, parentId = null, isSystem = true, sortOrder = 1)
        val dining = CategoryEntity(id = 2, name = "Dining", icon = "restaurant", color = 0xFFE91E63, parentId = 1, isSystem = true, sortOrder = 1)
        val delivery = CategoryEntity(id = 3, name = "Delivery", icon = "delivery", color = 0xFFE91E63, parentId = 1, isSystem = true, sortOrder = 2)

        categoryDao.insertAll(listOf(food, dining, delivery))

        val children = categoryDao.getChildren(1).first()
        assertEquals(2, children.size)
        assertTrue(children.all { it.parentId == 1 })
    }

    @Test
    fun testGetAllWithChildren() = runBlocking {
        val food = CategoryEntity(id = 1, name = "Food", icon = "restaurant", color = 0xFFE91E63, parentId = null, isSystem = true, sortOrder = 1)
        val dining = CategoryEntity(id = 2, name = "Dining", icon = "restaurant", color = 0xFFE91E63, parentId = 1, isSystem = true, sortOrder = 1)
        val transport = CategoryEntity(id = 3, name = "Transport", icon = "car", color = 0xFF2196F3, parentId = null, isSystem = true, sortOrder = 2)

        categoryDao.insertAll(listOf(food, dining, transport))

        val withChildren = categoryDao.getAllWithChildren()
        assertEquals(2, withChildren.size) // Food and Transport

        val foodWithChildren = withChildren.find { it.category.id == 1 }
        assertNotNull(foodWithChildren)
        assertEquals(1, foodWithChildren!!.children.size)
        assertEquals("Dining", foodWithChildren.children[0].name)

        val transportWithChildren = withChildren.find { it.category.id == 3 }
        assertNotNull(transportWithChildren)
        assertTrue(transportWithChildren!!.children.isEmpty())
    }

    @Test
    fun testUpdate() = runBlocking {
        val entity = CategoryEntity(
            id = 0,
            name = "Food",
            icon = "restaurant",
            color = 0xFFE91E63,
            parentId = null,
            isSystem = true,
            sortOrder = 1
        )
        val id = categoryDao.insert(entity)

        val updated = entity.copy(id = id, name = "Food & Dining", color = 0xFFD81B60)
        val result = categoryDao.update(updated)
        assertEquals(1, result)

        val fetched = categoryDao.getById(id).first()
        assertEquals("Food & Dining", fetched!!.name)
        assertEquals(0xFFD81B60, fetched.color)
    }

    @Test
    fun testDelete() = runBlocking {
        val entity = CategoryEntity(
            id = 0,
            name = "Food",
            icon = "restaurant",
            color = 0xFFE91E63,
            parentId = null,
            isSystem = true,
            sortOrder = 1
        )
        val id = categoryDao.insert(entity)
        assertNotNull(categoryDao.getById(id).first())

        val result = categoryDao.delete(id)
        assertEquals(1, result)
        assertNull(categoryDao.getById(id).first())
    }
}