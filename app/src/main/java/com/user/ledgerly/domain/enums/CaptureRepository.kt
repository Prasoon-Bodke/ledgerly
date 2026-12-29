package com.user.ledgerly.domain.enums

import kotlinx.coroutines.flow.Flow

interface CaptureRepository {
    // Permission status
    val smsPermissionStatus: Flow<PermissionStatus>
    val notificationPermissionStatus: Flow<PermissionStatus>
    val contactsPermissionStatus: Flow<PermissionStatus>
    fun notificationsAllowed(): Flow<Boolean> = kotlinx.coroutines.flow.flowOf(true)

    // Capture status
    val isSmsCaptureActive: Flow<Boolean>
    val isNotificationCaptureActive: Flow<Boolean>
    val isImapCaptureActive: Flow<Boolean>
    val lastCaptureTime: Flow<Long>
    val lastInboxScanTime: Flow<Long>
    val lastInboxScanResult: Flow<InboxScanResult?>
    val importReport: Flow<ImportReport>
    val lastEmailSyncTime: Flow<Long>
    val inboxScanProgress: Flow<Int> // 0-100

    // Actions
    suspend fun requestSmsPermission(): Boolean
    suspend fun requestNotificationPermission(): Boolean
    suspend fun requestContactsPermission(): Boolean
    suspend fun startSmsCapture()
    suspend fun stopSmsCapture()
    suspend fun startNotificationCapture()
    suspend fun stopNotificationCapture()
    suspend fun refreshPermissionStatus()
    suspend fun scanInbox(daysBack: Int = 90): InboxScanResult
    suspend fun resetSmsImport(): Int

    // Email/IMAP actions
    suspend fun startImapCapture()
    suspend fun stopImapCapture()

    // Nested data classes for email sync
    data class SyncStatus(
        val status: Status = Status.Idle
    )

    sealed class Status {
        object Idle : Status()
        object Syncing : Status()
        data class Success(
            val messagesFetched: Int,
            val transactionsInserted: Int,
            val duplicatesSkipped: Int
        ) : Status()
        data class Failure(val error: String) : Status()
    }

    sealed class EmailSyncResult {
        object Idle : EmailSyncResult()
        data class Success(
            val messagesFetched: Int,
            val transactionsInserted: Int,
            val duplicatesSkipped: Int
        ) : EmailSyncResult()
        data class Failure(val error: String) : EmailSyncResult()
    }
}

enum class PermissionStatus {
    GRANTED,
    DENIED,
    NOT_REQUESTED,
    PERMANENTLY_DENIED
}

data class InboxScanResult(
    val totalScanned: Int,
    val transactionsFound: Int,
    val transactionsInserted: Int,
    val duplicatesSkipped: Int,
    val errors: List<String>
)

data class ImportReport(
    val totalScanned: Int = 0,
    val acceptedDebit: Int = 0,
    val acceptedCredit: Int = 0,
    val duplicates: Int = 0,
    val unknownMerchantCount: Int = 0,
    val rejectedByReason: Map<com.user.ledgerly.parser.SmsRejectReason, Int> = emptyMap()
)