package com.user.ledgerly.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.user.ledgerly.data.entity.BudgetAlertStateEntity

@Dao
interface BudgetAlertStateDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(state: BudgetAlertStateEntity): Long

    @Query(
        "SELECT * FROM budget_alert_state " +
            "WHERE month_key = :monthKey AND scope = :scope " +
            "AND limit_paise = :limitPaise AND level = :level LIMIT 1"
    )
    suspend fun getFired(
        monthKey: String,
        scope: String,
        limitPaise: Long,
        level: String
    ): BudgetAlertStateEntity?

    @Query("SELECT * FROM budget_alert_state WHERE month_key = :monthKey")
    suspend fun getAllForMonth(monthKey: String): List<BudgetAlertStateEntity>
}
