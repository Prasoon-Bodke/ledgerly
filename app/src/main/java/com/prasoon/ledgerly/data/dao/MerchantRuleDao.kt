package com.prasoon.ledgerly.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.prasoon.ledgerly.data.entity.MerchantRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MerchantRuleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rules: List<MerchantRuleEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: MerchantRuleEntity): Long

    @Update
    suspend fun update(rule: MerchantRuleEntity): Int

    @Delete
    suspend fun delete(rule: MerchantRuleEntity): Int

    @Query("SELECT * FROM merchant_rules WHERE id = :id")
    fun getById(id: Long): Flow<MerchantRuleEntity?>

    @Query("SELECT * FROM merchant_rules WHERE is_active = 1 ORDER BY priority DESC, merchant_name")
    fun getAllActive(): Flow<List<MerchantRuleEntity>>

    @Query("SELECT * FROM merchant_rules ORDER BY priority DESC, merchant_name")
    fun getAll(): Flow<List<MerchantRuleEntity>>

    @Query("SELECT * FROM merchant_rules WHERE (merchant_name = :merchantName OR merchant_vpa = :merchantVpa) AND is_active = 1 ORDER BY priority DESC LIMIT 1")
    suspend fun findMatchingRule(merchantName: String, merchantVpa: String?): MerchantRuleEntity?
}