package com.prasoon.ledgerly.domain.model

data class Budget(
    val id: Long = 0,
    val categoryId: Long,
    val month: String, // Format: "yyyy-MM"
    val limitPaise: Long,
    val spentPaise: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val remainingPaise: Long
        get() = limitPaise - spentPaise

    val isOverBudget: Boolean
        get() = spentPaise > limitPaise

    val percentUsed: Float
        get() = if (limitPaise > 0) (spentPaise.toFloat() / limitPaise.toFloat()) * 100f else 0f
}