package com.user.ledgerly.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "review_items",
    indices = [
        Index(value = ["message_id"], unique = true),
        Index(value = ["timestamp"]),
        Index(value = ["status"])
    ]
)
data class ReviewItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "message_id")
    val messageId: String?,

    @ColumnInfo(name = "merchant_raw")
    val merchantRaw: String,

    @ColumnInfo(name = "merchant_clean")
    val merchantClean: String?,

    @ColumnInfo(name = "amount_paise")
    val amountPaise: Long,

    @ColumnInfo(name = "is_expense")
    val isExpense: Boolean,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long,

    @ColumnInfo(name = "source")
    val source: String = "EMAIL",

    @ColumnInfo(name = "payment_app")
    val paymentApp: String?,

    @ColumnInfo(name = "account_last4")
    val accountLast4: String?,

    @ColumnInfo(name = "upi_ref_no")
    val upiRefNo: String?,

    @ColumnInfo(name = "confidence")
    val confidence: Float,

    @ColumnInfo(name = "raw_subject")
    val rawSubject: String? = null,

    @ColumnInfo(name = "status", defaultValue = "'PENDING_REVIEW'")
    val status: String = STATUS_PENDING_REVIEW
) {
    companion object {
        const val STATUS_PENDING_REVIEW = "PENDING_REVIEW"
        const val STATUS_APPROVED = "APPROVED"
        const val STATUS_IGNORED = "IGNORED"
    }
}
