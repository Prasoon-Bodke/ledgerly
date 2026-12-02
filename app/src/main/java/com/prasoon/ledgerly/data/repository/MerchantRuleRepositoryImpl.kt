package com.prasoon.ledgerly.data.repository

import com.prasoon.ledgerly.data.dao.MerchantRuleDao
import com.prasoon.ledgerly.data.entity.MerchantRuleEntity
import com.prasoon.ledgerly.domain.model.MerchantRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MerchantRuleRepositoryImpl @Inject constructor(
    private val merchantRuleDao: MerchantRuleDao
) {
    suspend fun getById(id: Long): MerchantRule? {
        val entity = merchantRuleDao.getById(id).firstOrNull()
        return entity?.toDomain()
    }

    fun getAllActive(): Flow<List<MerchantRule>> {
        return merchantRuleDao.getAllActive().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getAll(): Flow<List<MerchantRule>> {
        return merchantRuleDao.getAll().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun insert(rule: MerchantRule): Long {
        return merchantRuleDao.insert(rule.toEntity())
    }

    suspend fun insertAll(rules: List<MerchantRule>): List<Long> {
        return merchantRuleDao.insertAll(rules.map { it.toEntity() })
    }

    suspend fun update(rule: MerchantRule): Int {
        return merchantRuleDao.update(rule.toEntity())
    }

    suspend fun delete(id: Long): Int {
        return merchantRuleDao.delete(id)
    }

    suspend fun findMatchingRule(merchantName: String, merchantVpa: String?): MerchantRule? {
        return merchantRuleDao.findMatchingRule(merchantName, merchantVpa)?.toDomain()
    }
}

private fun MerchantRule.toEntity(): MerchantRuleEntity {
    return MerchantRuleEntity(
        id = id,
        merchantName = merchantName,
        merchantVpa = merchantVpa,
        categoryId = categoryId,
        isActive = isActive,
        priority = priority,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

private fun MerchantRuleEntity.toDomain(): MerchantRule {
    return MerchantRule(
        id = id,
        merchantName = merchantName,
        merchantVpa = merchantVpa,
        categoryId = categoryId,
        isActive = isActive,
        priority = priority,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}