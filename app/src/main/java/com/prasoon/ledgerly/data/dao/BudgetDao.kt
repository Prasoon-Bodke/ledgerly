package com.prasoon.ledgerly.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.prasoon.ledgerly.data.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(budgets: List<BudgetEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: BudgetEntity): Long

    @Update
    suspend fun update(budget: BudgetEntity): Int

    @Delete
    suspend fun delete(budget: BudgetEntity): Int

    @Query("SELECT * FROM budgets WHERE id = :id")
    fun getById(id: Long): Flow<BudgetEntity?>

    @Query("SELECT * FROM budgets WHERE month = :month ORDER BY category_id")
    fun getByMonth(month: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets ORDER BY month DESC, category_id")
    fun getAll(): Flow<List<BudgetEntity>>

    @Query("DELETE FROM budgets WHERE month = :month")
    suspend fun deleteByMonth(month: String): Int

    @Query("SELECT * FROM budgets WHERE category_id = :categoryId AND month = :month")
    suspend fun getByCategoryAndMonth(categoryId: Long, month: String): BudgetEntity?
}