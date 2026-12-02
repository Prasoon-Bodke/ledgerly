package com.prasoon.ledgerly.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.prasoon.ledgerly.data.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(accounts: List<AccountEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(account: AccountEntity): Long

    @Update
    suspend fun update(account: AccountEntity): Int

    @Delete
    suspend fun delete(account: AccountEntity): Int

    @Query("SELECT * FROM accounts WHERE id = :id")
    fun getById(id: Long): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts WHERE vpa = :vpa")
    fun getByVpa(vpa: String): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts WHERE is_default = 1")
    fun getDefault(): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts ORDER BY is_default DESC, name ASC")
    fun getAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<AccountEntity>

    @Query("UPDATE accounts SET is_default = 0")
    suspend fun clearDefault(): Int

    @Query("UPDATE accounts SET is_default = 1 WHERE id = :id")
    suspend fun setDefault(id: Long): Int
}