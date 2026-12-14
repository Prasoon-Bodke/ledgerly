package com.user.ledgerly.data.repository

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.domain.model.Category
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
class CategoryRepositoryImplTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var database: AppDatabase
    private lateinit var repository: CategoryRepositoryImpl

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = CategoryRepositoryImpl(database.categoryDao())
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun testInitializeDefaults() = runBlocking {
        repository.initializeDefaults()

        val categories = repository.observeAll().first()
        assertEquals(10, categories.size)
        assertTrue(categories.all { it.isSystem })

        // Verify all default categories present
        val names = categories.map { it.name }.toSet()
        assertTrue(names.contains("Food & Dining"))
        assertTrue(names.contains("Transport"))
        assertTrue(names.contains("Shopping"))
        assertTrue(names.contains("Bills & Utilities"))
        assertTrue(names.contains("Entertainment"))
        assertTrue(names.contains("Health & Fitness"))
        assertTrue(names.contains("Education"))
        assertTrue(names.contains("Groceries"))
        assertTrue(names.contains("Rent"))
        assertTrue(names.contains("Other"))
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
        assertEquals("Custom Category", fetched!!.name)
        assertFalse(fetched.isSystem)
    }

    @Test
    fun testGetAllWithChildren() = runBlocking {
        repository.initializeDefaults()
        val withChildren = repository.getAllWithChildren()
        assertEquals(10, withChildren.size) // All top level

        // Add a child category
        val parent = withChildren.find { it.category.name == "Food & Dining" }
        assertNotNull(parent)
        val child = Category(name = "Restaurants", icon = "restaurant", color = 0xFFE91E63.toInt(), parentId = parent!!.category.id)
        repository.insert(child)

        val withChildrenAfter = repository.getAllWithChildren()
        val foodWithChildren = withChildrenAfter.find { it.category.name == "Food & Dining" }
        assertEquals(1, foodWithChildren!!.children.size)
        assertEquals("Restaurants", foodWithChildren.children[0].name)
    }

    @Test
    fun testObserveTopLevel() = runBlocking {
        repository.initializeDefaults()
        val topLevel = repository.observeTopLevel().first()
        assertEquals(10, topLevel.size)
    }

    @Test
    fun testObserveChildren() = runBlocking {
        repository.initializeDefaults()
        val food = repository.observeTopLevel().first().find { it.name == "Food & Dining" }!!
        val child = Category(name = "Delivery", icon = "delivery", color = 0xFFE91E63.toInt(), parentId = food.id)
        repository.insert(child)

        val children = repository.observeChildren(food.id).first()
        assertEquals(1, children.size)
        assertEquals("Delivery", children[0].name)
    }

    @Test
    fun testUpdate() = runBlocking {
        repository.initializeDefaults()
        val food = repository.observeTopLevel().first().find { it.name == "Food & Dining" }!!

        val updated = food.copy(name = "Food & Drinks", color = 0xFFD81B60.toInt())
        val result = repository.update(updated)
        assertEquals(1, result)

        val fetched = repository.getById(food.id)
        assertEquals("Food & Drinks", fetched!!.name)
        assertEquals(0xFFD81B60.toInt(), fetched.color)
    }

    @Test
    fun testDelete() = runBlocking {
        repository.initializeDefaults()
        val custom = Category(name = "To Delete", icon = "delete", color = 0xFF000000.toInt())
        val id = repository.insert(custom)

        assertNotNull(repository.getById(id))

        val result = repository.delete(id)
        assertEquals(1, result)
        assertNull(repository.getById(id))
    }
}