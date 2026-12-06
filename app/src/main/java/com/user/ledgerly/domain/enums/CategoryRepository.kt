package com.user.ledgerly.domain.enums

import com.user.ledgerly.domain.model.Category
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    suspend fun getById(id: Long): Category?
    fun observeAll(): Flow<List<Category>>
    fun observeTopLevel(): Flow<List<Category>>
    fun observeChildren(parentId: Long): Flow<List<Category>>
    suspend fun insert(category: Category): Long
    suspend fun insertAll(categories: List<Category>): List<Long>
    suspend fun update(category: Category): Int
    suspend fun delete(id: Long): Int
    suspend fun getAllWithChildren(): List<Category.CategoryWithChildren>
    suspend fun initializeDefaults(): Unit
    suspend fun getDefaultCategories(): List<Category>
}