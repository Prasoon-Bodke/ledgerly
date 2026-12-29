package com.user.ledgerly.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.user.ledgerly.domain.model.TransactionType

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["upi_ref_no"], unique = true),
        Index(value = ["source", "source_id"], unique = true),
        Index(value = ["timestamp"]),
        Index(value = ["category_id"]),
        Index(value = ["account_last4"]),
        Index(value = ["merchant_clean"]),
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

    @ColumnInfo(name = "source_id")
    val sourceId: String? = null,

    @ColumnInfo(name = "note")
    val note: String?,

    @ColumnInfo(name = "is_recurring")
    val isRecurring: Boolean = false,

    @ColumnInfo(name = "category_locked_by_user", defaultValue = "0")
    val categoryLockedByUser: Boolean = false,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)