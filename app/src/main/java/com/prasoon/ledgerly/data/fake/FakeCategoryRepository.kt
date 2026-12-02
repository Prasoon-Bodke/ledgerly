package com.prasoon.ledgerly.data.fake

import com.prasoon.ledgerly.domain.enums.CategoryRepository
import com.prasoon.ledgerly.domain.model.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.SharingStarted
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeCategoryRepository @Inject constructor() : CategoryRepository {

    private val idGenerator = java.util.concurrent.atomic.AtomicLong(100)
    private val _categories = MutableStateFlow<MutableMap<Long, Category>>(mutableMapOf())
    private val _initialized = MutableStateFlow(false)

    val categoriesFlow = _categories
        .map { it.values.toList().sortedBy { it.sortOrder } }
        .distinctUntilChanged()
        .shareIn(
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate),
            SharingStarted.WhileSubscribed(),
            emptyList()
        )

    override suspend fun getById(id: Long): Category? {
        delay(10)
        return _categories.value[id]
    }

    override fun observeAll(): Flow<List<Category>> = categoriesFlow

    override fun observeTopLevel(): Flow<List<Category>> {
        return categoriesFlow.map { it.filter { it.parentId == null } }
    }

    override fun observeChildren(parentId: Long): Flow<List<Category>> {
        return categoriesFlow.map { it.filter { it.parentId == parentId } }
    }

    override suspend fun insert(category: Category): Long {
        delay(10)
        val id = if (category.id == 0L) idGenerator.incrementAndGet() else category.id
        val newCat = category.copy(id = id)
        _categories.value = _categories.value.toMutableMap().apply { put(id, newCat) }
        return id
    }

    override suspend fun insertAll(categories: List<Category>): List<Long> {
        delay(10)
        return categories.map { cat ->
            val id = if (cat.id == 0L) idGenerator.incrementAndGet() else cat.id
            val newCat = cat.copy(id = id)
            _categories.value = _categories.value.toMutableMap().apply { put(id, newCat) }
            id
        }
    }

    override suspend fun update(category: Category): Int {
        delay(10)
        return if (_categories.value.containsKey(category.id)) {
            _categories.value = _categories.value.toMutableMap().apply {
                put(category.id, category.copy(updatedAt = System.currentTimeMillis()))
            }
            1
        } else 0
    }

    override suspend fun delete(id: Long): Int {
        delay(10)
        return if (_categories.value.remove(id) != null) 1 else 0
    }

    override suspend fun getAllWithChildren(): List<Category.CategoryWithChildren> {
        delay(10)
        val topLevel = _categories.value.values.filter { it.parentId == null }.sortedBy { it.sortOrder }
        return topLevel.map { parent ->
            Category.CategoryWithChildren(
                category = parent,
                children = _categories.value.values
                    .filter { it.parentId == parent.id }
                    .sortedBy { it.sortOrder }
            )
        }
    }

    override suspend fun initializeDefaults(): Unit {
        delay(10)
        if (_initialized.value) return
        _initialized.value = true

        val defaults = listOf(
            Category(id = 1, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63, isSystem = true, sortOrder = 1),
            Category(id = 2, name = "Transport", icon = "directions_car", color = 0xFF2196F3, isSystem = true, sortOrder = 2),
            Category(id = 3, name = "Shopping", icon = "shopping_bag", color = 0xFF9C27B0, isSystem = true, sortOrder = 3),
            Category(id = 4, name = "Bills & Utilities", icon = "receipt", color = 0xFFFF9800, isSystem = true, sortOrder = 4),
            Category(id = 5, name = "Entertainment", icon = "movie", color = 0xFF673AB7, isSystem = true, sortOrder = 5),
            Category(id = 6, name = "Health & Fitness", icon = "local_hospital", color = 0xFFF44336, isSystem = true, sortOrder = 6),
            Category(id = 7, name = "Education", icon = "school", color = 0xFF3F51B5, isSystem = true, sortOrder = 7),
            Category(id = 8, name = "Groceries", icon = "shopping_cart", color = 0xFF4CAF50, isSystem = true, sortOrder = 8),
            Category(id = 9, name = "Investments", icon = "trending_up", color = 0xFF795548, isSystem = true, sortOrder = 9),
            Category(id = 10, name = "Transfers", icon = "swap_horiz", color = 0xFF607D8B, isSystem = true, sortOrder = 10),
            Category(id = 11, name = "Others", icon = "more_horiz", color = 0xFF9E9E9E, isSystem = true, sortOrder = 11),
        )

        _categories.value = defaults.associateBy({ it.id }, { it }).toMutableMap()
    }

    override suspend fun getDefaultCategories(): List<Category> {
        await initializeDefaults()
        return _categories.value.values.sortedBy { it.sortOrder }.toList()
    }
}