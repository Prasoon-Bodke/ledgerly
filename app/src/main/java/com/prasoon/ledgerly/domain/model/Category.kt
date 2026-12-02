package com.prasoon.ledgerly.domain.model

data class Category(
    val id: Long = 0,
    val name: String,
    val icon: String, // Material icon name
    val color: Int, // ARGB color
    val parentId: Long? = null,
    val isSystem: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isTopLevel: Boolean
        get() = parentId == null

    data class CategoryWithChildren(
        val category: Category,
        val children: List<Category>
    )
}