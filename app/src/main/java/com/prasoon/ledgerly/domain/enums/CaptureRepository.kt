package com.prasoon.ledgerly.domain.enums

import kotlinx.coroutines.flow.Flow

sealed interface CaptureRepository {
    // Permission status
    val smsPermissionStatus: Flow<PermissionStatus>
    val notificationPermissionStatus: Flow<PermissionStatus>
    val contactsPermissionStatus: Flow<PermissionStatus>

    // Capture status
    val isSmsCaptureActive: Flow<Boolean>
    val isNotificationCaptureActive: Flow<Boolean>
    val lastCaptureTime: Flow<Long>
    val lastInboxScanTime: Flow<Long>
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