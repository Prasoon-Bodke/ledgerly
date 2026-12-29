package com.user.ledgerly.data.dao

import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.Delete
import androidx.room.Ignore
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.user.ledgerly.data.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(transactions: List<TransactionEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity): Int

    @Delete
    suspend fun delete(transaction: TransactionEntity): Int

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun getById(id: Long): Flow<TransactionEntity?>

    @Query("SELECT * FROM transactions WHERE upi_ref_no = :upiRefNo")
    fun getByUpiRefNo(upiRefNo: String): Flow<TransactionEntity?>

    @Query("SELECT * FROM transactions WHERE source = :source AND source_id = :sourceId LIMIT 1")
    suspend fun getBySourceAndSourceId(source: String, sourceId: String): TransactionEntity?

    @Query("DELETE FROM transactions WHERE source = :source")
    suspend fun deleteBySource(source: String): Int

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT :limit OFFSET :offset")
    fun getAllPaged(limit: Int, offset: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime ORDER BY timestamp DESC")
    fun getByDateRange(startTime: Long, endTime: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime AND category_id = :categoryId ORDER BY timestamp DESC")
    fun getByDateRangeAndCategory(startTime: Long, endTime: Long, categoryId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime AND account_last4 = :accountLast4 ORDER BY timestamp DESC")
    fun getByDateRangeAndAccount(startTime: Long, endTime: Long, accountLast4: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE type = :type ORDER BY timestamp DESC")
    fun getByType(type: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE merchant_clean LIKE :query OR merchant_raw LIKE :query OR note LIKE :query ORDER BY timestamp DESC LIMIT :limit")
    fun searchTransactions(query: String, limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT strftime('%Y-%m', timestamp/1000, 'unixepoch') as month, SUM(amount_paise) as total FROM transactions WHERE type = 'DEBIT' GROUP BY month ORDER BY month DESC LIMIT :months")
    suspend fun getMonthlyExpenseSummaries(months: Int): List<MonthlySummary>

    @Query("SELECT strftime('%Y-%m', timestamp/1000, 'unixepoch') as month, SUM(amount_paise) as total FROM transactions WHERE type = 'CREDIT' GROUP BY month ORDER BY month DESC LIMIT :months")
    suspend fun getMonthlyIncomeSummaries(months: Int): List<MonthlySummary>

    @Query("SELECT category_id, SUM(amount_paise) as total FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime AND type = 'DEBIT' GROUP BY category_id ORDER BY total DESC")
    fun getCategoryExpenseSummary(startTime: Long, endTime: Long): Flow<List<CategorySummary>>

    @Query("SELECT merchant_clean as merchant, SUM(amount_paise) as total, COUNT(*) as count, MAX(timestamp) as lastTx, category_id FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime AND type = 'DEBIT' AND merchant_clean IS NOT NULL GROUP BY merchant_clean ORDER BY total DESC LIMIT :limit")
    suspend fun getMerchantTotals(startTime: Long, endTime: Long, limit: Int): List<MerchantTotal>

    @Query("SELECT DISTINCT merchant_clean FROM transactions WHERE merchant_clean IS NOT NULL AND merchant_clean LIKE :query LIMIT :limit")
    suspend fun searchMerchants(query: String, limit: Int): List<String>

    @Query("SELECT SUM(amount_paise) FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime AND type = 'DEBIT'")
    suspend fun getTotalExpenseInRange(startTime: Long, endTime: Long): Long?

    @Query("SELECT SUM(amount_paise) FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime AND type = 'CREDIT'")
    suspend fun getTotalIncomeInRange(startTime: Long, endTime: Long): Long?

    @Query("SELECT COUNT(*) FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime")
    suspend fun getCount(startTime: Long, endTime: Long): Int

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Transaction
    @Query("SELECT * FROM transactions WHERE upi_ref_no IN (:upiRefNos)")
    suspend fun getByUpiRefNos(upiRefNos: List<String>): List<TransactionEntity>

    data class MonthlySummary(
        val month: String,
        val total: Long
    )

    data class CategorySummary(
        @ColumnInfo(name = "category_id")
        val categoryId: Long,
        val total: Long
    )

    data class MerchantTotal(
        val merchant: String,
        val total: Long,
        val count: Int,
        val lastTx: Long,
        val categoryId: Long?
    )
}