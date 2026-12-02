package com.prasoon.ledgerly.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.prasoon.ledgerly.domain.model.TransactionType

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["upiRefNo"], unique = true),
        Index(value = ["timestamp"]),
        Index(value = ["categoryId"]),
        Index(value = ["accountLast4"]),
        Index(value = ["merchantClean"]),
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "upi_ref_no")
    val upiRefNo: String?,

    @ColumnInfo(name = "amount_paise")
    val amountPaise: Long,

    @ColumnInfo(name = "currency")
    val currency: String = "INR",

    @ColumnInfo(name = "type")
    val type: TransactionType,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long,

    @ColumnInfo(name = "merchant_raw")
    val merchantRaw: String?,

    @ColumnInfo(name = "merchant_clean")
    val merchantClean: String?,

    @ColumnInfo(name = "category_id")
    val categoryId: Long?,

    @ColumnInfo(name = "account_last4")
    val accountLast4: String?,

    @ColumnInfo(name = "payment_app")
    val paymentApp: String?,

    @ColumnInfo(name = "source")
    val source: String,

    @ColumnInfo(name = "note")
    val note: String?,

    @ColumnInfo(name = "is_recurring")
    val isRecurring: Boolean = false,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)