package com.prasoon.ledgerly.domain.enums

import com.prasoon.ledgerly.domain.model.MerchantRule
import kotlinx.coroutines.flow.Flow

sealed interface MerchantRuleRepository {
    suspend fun getById(id: Long): MerchantRule?
    fun getAllActive(): Flow<List<MerchantRule>>
    fun getAll(): Flow<List<MerchantRule>>
    suspend fun insert(rule: MerchantRule): Long
    suspend fun insertAll(rules: List<MerchantRule>): List<Long>
    suspend fun update(rule: MerchantRule): Int
    suspend fun delete(id: Long): Int
    suspend fun findMatchingRule(merchantName: String, merchantVpa: String?): MerchantRule?
}