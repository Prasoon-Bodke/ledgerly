package com.user.ledgerly.data.repository

import com.user.ledgerly.data.dao.MerchantRuleDao
import com.user.ledgerly.data.entity.MerchantRuleEntity
import com.user.ledgerly.domain.enums.MerchantRuleRepository
import com.user.ledgerly.domain.model.MerchantRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MerchantRuleRepositoryImpl @Inject constructor(
    private val merchantRuleDao: MerchantRuleDao
) : MerchantRuleRepository {

    override suspend fun getById(id: Long): MerchantRule? {
        return merchantRuleDao.getById(id).firstOrNull()?.toDomain()
    }

    override fun getAllActive(): Flow<List<MerchantRule>> {
        return merchantRuleDao.getAllActive().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getAll(): Flow<List<MerchantRule>> {
        return merchantRuleDao.getAll().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun insert(rule: MerchantRule): Long {
        return merchantRuleDao.insert(rule.toEntity())
    }

    override suspend fun insertAll(rules: List<MerchantRule>): List<Long> {
        return merchantRuleDao.insertAll(rules.map { it.toEntity() })
    }

    override suspend fun update(rule: MerchantRule): Int {
        return merchantRuleDao.update(rule.toEntity())
    }

    override suspend fun delete(id: Long): Int {
        val entity = merchantRuleDao.getById(id).firstOrNull() ?: return 0
        return merchantRuleDao.delete(entity)
    }

    override suspend fun findMatchingRule(
        merchantName: String,
        merchantVpa: String?
    ): MerchantRule? {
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
