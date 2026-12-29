package com.user.ledgerly.imap

enum class SyncRejectReason {
    NOT_ALLOWLISTED,
    NOT_A_TRANSACTION,
    NO_AMOUNT,
    UNCLEAR_DIRECTION,
    LOW_CONFIDENCE,
    ALREADY_SEEN,
    PARSE_ERROR
}

/**
 * Per-run summary of an email sync. Contains counts and error type only;
 * never stores or logs email bodies, subjects, or sender content.
 */
data class SyncReport(
    val foldersChecked: Int = 0,
    val messagesFetched: Int = 0,
    val passedAllowlist: Int = 0,
    val parsed: Int = 0,
    val savedAsTransaction: Int = 0,
    val sentToReviewQueue: Int = 0,
    val duplicates: Int = 0,
    val rejectedByReason: Map<SyncRejectReason, Int> = emptyMap(),
    val lastSyncAt: Long = 0L,
    val errorType: ImapErrorReason? = null
)
