package com.user.ledgerly.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tracks fired budget alert notifications per `(monthKey, limitPaise, level)`.
 * Changing the limit changes the key so alerts automatically re-arm.
 */
@Entity(
    tableName = "budget_alert_state",
    indices = [
        Index(value = ["month_key", "limit_paise", "level"], unique = true)
    ]
)
data class BudgetAlertStateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "month_key")
    val monthKey: String,

    @ColumnInfo(name = "limit_paise")
    val limitPaise: Long,

    @ColumnInfo(name = "level")
    val level: String, // "WARN" or "LIMIT"

    @ColumnInfo(name = "fired_at")
    val firedAt: Long
)
