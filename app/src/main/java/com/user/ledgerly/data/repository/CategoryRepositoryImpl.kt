package com.user.ledgerly.data.repository

import com.user.ledgerly.data.dao.CategoryDao
import com.user.ledgerly.data.entity.CategoryEntity
import com.user.ledgerly.domain.enums.CategoryRepository
import com.user.ledgerly.domain.model.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val categoryDao: CategoryDao
) : CategoryRepository {

    override suspend fun getById(id: Long): Category? {
        val entity = categoryDao.getById(id).firstOrNull()
        return entity?.toDomain()
    }

    override fun observeAll(): Flow<List<Category>> {
        return categoryDao.getAll().map { entities ->
            entities.map { it.toDomain() }.sortedBy { it.sortOrder }
        }
    }

    override fun observeTopLevel(): Flow<List<Category>> {
        return categoryDao.getTopLevel().map { entities ->
            entities.map { it.toDomain() }.sortedBy { it.sortOrder }
        }
    }

    override fun observeChildren(parentId: Long): Flow<List<Category>> {
        return categoryDao.getChildren(parentId).map { entities ->
            entities.map { it.toDomain() }.sortedBy { it.sortOrder }
        }
    }

    override suspend fun insert(category: Category): Long {
        return categoryDao.insert(category.toEntity())
    }

    override suspend fun insertAll(categories: List<Category>): List<Long> {
        return categoryDao.insertAll(categories.map { it.toEntity() })
    }

    override suspend fun update(category: Category): Int {
        return categoryDao.update(category.toEntity())
    }

    override suspend fun delete(id: Long): Int {
        return categoryDao.deleteById(id)
    }

    override suspend fun getAllWithChildren(): List<Category.CategoryWithChildren> {
        val all = categoryDao.getAllOnce().map { it.toDomain() }
        val childrenByParent = all
            .filter { it.parentId != null }
            .groupBy { it.parentId!! }
        return all
            .filter { it.parentId == null }
            .sortedBy { it.sortOrder }
            .map { parent ->
                Category.CategoryWithChildren(
                    category = parent,
                    children = childrenByParent[parent.id].orEmpty().sortedBy { it.sortOrder }
                )
            }
    }

    override suspend fun initializeDefaults(): Unit {
        val defaults = getDefaultCategories()
        insertAll(defaults)
    }

    override suspend fun getDefaultCategories(): List<Category> {
        return listOf(
            Category(id = 1, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63.toInt(), isSystem = true, sortOrder = 1),
            Category(id = 2, name = "Transport", icon = "directions_car", color = 0xFF2196F3.toInt(), isSystem = true, sortOrder = 2),
            Category(id = 3, name = "Shopping", icon = "shopping_bag", color = 0xFF9C27B0.toInt(), isSystem = true, sortOrder = 3),
            Category(id = 4, name = "Bills & Utilities", icon = "receipt", color = 0xFFFF9800.toInt(), isSystem = true, sortOrder = 4),
            Category(id = 5, name = "Entertainment", icon = "movie", color = 0xFF673AB7.toInt(), isSystem = true, sortOrder = 5),
            Category(id = 6, name = "Health & Fitness", icon = "local_hospital", color = 0xFFF44336.toInt(), isSystem = true, sortOrder = 6),
            Category(id = 7, name = "Education", icon = "school", color = 0xFF3F51B5.toInt(), isSystem = true, sortOrder = 7),
            Category(id = 8, name = "Groceries", icon = "shopping_cart", color = 0xFF4CAF50.toInt(), isSystem = true, sortOrder = 8),
            Category(id = 9, name = "Rent", icon = "home", color = 0xFF795548.toInt(), isSystem = true, sortOrder = 9),
            Category(id = 10, name = "Other", icon = "more_horiz", color = 0xFF9E9E9E.toInt(), isSystem = true, sortOrder = 10),
        )
    }
}

private fun Category.toEntity(): CategoryEntity {
    return CategoryEntity(
        id = id,
        name = name,
        icon = icon,
        color = color,
        parentId = parentId,
        isSystem = isSystem,
        sortOrder = sortOrder,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

private fun CategoryEntity.toDomain(): Category {
    return Category(
        id = id,
        name = name,
        icon = icon,
        color = color,
        parentId = parentId,
        isSystem = isSystem,
        sortOrder = sortOrder,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}