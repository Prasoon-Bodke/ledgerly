package com.user.ledgerly.data.db

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.dao.CategoryDao
import com.user.ledgerly.data.entity.CategoryEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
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

    private fun category(
        name: String,
        icon: String = "restaurant",
        color: Int = 0xFFE91E63.toInt(),
        parentId: Long? = null,
        sortOrder: Int = 1
    ) = CategoryEntity(
        id = 0,
        name = name,
        icon = icon,
        color = color,
        parentId = parentId,
        isSystem = true,
        sortOrder = sortOrder
    )

    @Test
    fun testInsertAndGetById() = runBlocking {
        val id = categoryDao.insert(category("Food & Dining"))
        assertTrue(id > 0)

        val fetched = categoryDao.getById(id).first()
        assertNotNull(fetched)
        assertEquals("Food & Dining", fetched.name)
        assertEquals("restaurant", fetched.icon)
        assertEquals(0xFFE91E63.toInt(), fetched.color)
        assertTrue(fetched.isSystem)
    }

    @Test
    fun testInsertAll() = runBlocking {
        val ids = categoryDao.insertAll(
            listOf(category("Food", sortOrder = 1), category("Transport", "car", sortOrder = 2))
        )
        assertEquals(2, ids.size)
        assertTrue(ids.all { it > 0 })
    }

    @Test
    fun testObserveAll() = runBlocking {
        categoryDao.insertAll(
            listOf(
                category("Food", sortOrder = 1),
                category("Transport", "car", sortOrder = 2),
                category("Groceries", "cart", sortOrder = 3)
            )
        )

        val all = categoryDao.getAll().first()
        assertEquals(3, all.size)
        assertEquals("Food", all[0].name)
        assertEquals("Transport", all[1].name)
        assertEquals("Groceries", all[2].name)
    }

    @Test
    fun testObserveTopLevel() = runBlocking {
        categoryDao.insertAll(
            listOf(category("Food", sortOrder = 1), category("Transport", "car", sortOrder = 2))
        )
        categoryDao.insert(category("Dining", parentId = 1))

        val topLevel = categoryDao.getTopLevel().first()
        assertEquals(2, topLevel.size)
        assertTrue(topLevel.all { it.parentId == null })
    }

    @Test
    fun testObserveChildren() = runBlocking {
        categoryDao.insertAll(
            listOf(
                category("Food", sortOrder = 1),
                category("Dining", parentId = 1, sortOrder = 1),
                category("Delivery", "delivery", parentId = 1, sortOrder = 2)
            )
        )

        val children = categoryDao.getChildren(1).first()
        assertEquals(2, children.size)
        assertTrue(children.all { it.parentId == 1L })
    }

    @Test
    fun testGetAllOnce() = runBlocking {
        categoryDao.insertAll(listOf(category("Food"), category("Transport", "car", sortOrder = 2)))

        val all = categoryDao.getAllOnce()
        assertEquals(2, all.size)
        assertEquals(listOf("Food", "Transport"), all.map { it.name })
    }

    @Test
    fun testUpdate() = runBlocking {
        val id = categoryDao.insert(category("Food"))

        val updated = category("Food & Dining", color = 0xFFD81B60.toInt()).copy(id = id)
        assertEquals(1, categoryDao.update(updated))

        val fetched = categoryDao.getById(id).first()
        assertNotNull(fetched)
        assertEquals("Food & Dining", fetched.name)
        assertEquals(0xFFD81B60.toInt(), fetched.color)
    }

    @Test
    fun testDelete() = runBlocking {
        val id = categoryDao.insert(category("Food"))
        assertNotNull(categoryDao.getById(id).first())

        assertEquals(1, categoryDao.deleteById(id))
        assertNull(categoryDao.getById(id).first())
    }
}
