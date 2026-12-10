package com.user.ledgerly.domain.model

enum class AccountType {
    SAVINGS,
    CURRENT,
    WALLET,
    CREDIT_CARD,
    OTHER
}

data class Account(
    val id: Long = 0,
    val name: String,
    val vpa: String,
    val bankName: String,
    val accountType: AccountType = AccountType.SAVINGS,
    val isDefault: Boolean = false,
    val color: Int = 0xFF2196F3.toInt(),
    val icon: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val displayName: String
        get() = "$name ($bankName)"
}