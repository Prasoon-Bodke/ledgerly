package com.user.ledgerly.data.repository

import com.user.ledgerly.data.dao.CategoryDao
import com.user.ledgerly.data.entity.CategoryEntity
import com.user.ledgerly.domain.model.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepository @Inject constructor(
    private val categoryDao: CategoryDao
) {
    fun getAllCategories(): Flow<List<Category>> =
        categoryDao.getAll().map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getTopLevelCategories(): Flow<List<Category>> =
        categoryDao.getTopLevel().map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getChildCategories(parentId: Long): Flow<List<Category>> =
        categoryDao.getChildren(parentId).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getCategoryById(id: Long): Flow<Category?> =
        categoryDao.getById(id).map { it?.let { entityToDomain(it) } }

    suspend fun insertAll(categories: List<Category>): List<Long> =
        categoryDao.insertAll(categories.map { domainToEntity(it) })

    suspend fun insert(category: Category): Long =
        categoryDao.insert(domainToEntity(category))

    suspend fun update(category: Category): Int =
        categoryDao.update(domainToEntity(category))

    suspend fun delete(category: Category): Int =
        categoryDao.delete(domainToEntity(category))

    suspend fun getCategoriesByIds(ids: List<Long>): List<Category> =
        categoryDao.getByIds(ids).map { entityToDomain(it) }

    suspend fun getAllWithChildren(): List<Category.CategoryWithChildren> {
        val all = categoryDao.getAllOnce().map { entityToDomain(it) }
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

    private fun entityToDomain(entity: CategoryEntity): Category =
        Category(
            id = entity.id,
            name = entity.name,
            icon = entity.icon,
            color = entity.color,
            parentId = entity.parentId,
            isSystem = entity.isSystem,
            sortOrder = entity.sortOrder,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt
        )

    private fun domainToEntity(domain: Category): CategoryEntity =
        CategoryEntity(
            id = domain.id,
            name = domain.name,
            icon = domain.icon,
            color = domain.color,
            parentId = domain.parentId,
            isSystem = domain.isSystem,
            sortOrder = domain.sortOrder,
            createdAt = domain.createdAt,
            updatedAt = domain.updatedAt
        )
}