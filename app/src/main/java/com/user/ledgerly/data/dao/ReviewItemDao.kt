package com.user.ledgerly.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.user.ledgerly.data.entity.ReviewItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReviewItemDao {
    @Query("SELECT * FROM review_items WHERE status = 'PENDING_REVIEW' ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ReviewItemEntity>>

    @Query("SELECT COUNT(*) FROM review_items WHERE status = 'PENDING_REVIEW'")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM review_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ReviewItemEntity?

    @Query("SELECT * FROM review_items WHERE message_id = :messageId LIMIT 1")
    suspend fun getByMessageId(messageId: String): ReviewItemEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: ReviewItemEntity): Long

    @Update
    suspend fun update(entity: ReviewItemEntity): Int

    @Query("UPDATE review_items SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String): Int

    @Query("DELETE FROM review_items WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM review_items WHERE message_id IS NULL OR trim(message_id) = ''")
    suspend fun deleteWithoutMessageId(): Int
}
