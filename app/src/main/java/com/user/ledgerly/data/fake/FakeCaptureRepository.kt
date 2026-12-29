package com.user.ledgerly.data.fake

import com.user.ledgerly.domain.enums.CaptureRepository
import com.user.ledgerly.domain.enums.ImportReport
import com.user.ledgerly.domain.enums.InboxScanResult
import com.user.ledgerly.domain.enums.PermissionStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeCaptureRepository @Inject constructor() : CaptureRepository {
    // Fake implementations use default/idle states

    private val _smsPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
    private val _notificationPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
    private val _contactsPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
    private val _isSmsCaptureActive = MutableStateFlow(false)
    private val _isNotificationCaptureActive = MutableStateFlow(false)
    private val _isImapCaptureActive = MutableStateFlow(false)
    private val _lastCaptureTime = MutableStateFlow(0L)
    private val _lastInboxScanTime = MutableStateFlow(0L)
    private val _lastInboxScanResult = MutableStateFlow<InboxScanResult?>(null)
    private val _importReport = MutableStateFlow(ImportReport())
    private val _lastEmailSyncTime = MutableStateFlow(0L)
    private val _inboxScanProgress = MutableStateFlow(0)

    override val smsPermissionStatus: Flow<PermissionStatus> = _smsPermissionStatus.asStateFlow()
    override val notificationPermissionStatus: Flow<PermissionStatus> = _notificationPermissionStatus.asStateFlow()
    override val contactsPermissionStatus: Flow<PermissionStatus> = _contactsPermissionStatus.asStateFlow()
    override val isSmsCaptureActive: Flow<Boolean> = _isSmsCaptureActive.asStateFlow()
    override val isNotificationCaptureActive: Flow<Boolean> = _isNotificationCaptureActive.asStateFlow()
    override val isImapCaptureActive: Flow<Boolean> = _isImapCaptureActive.asStateFlow()
    override val lastCaptureTime: Flow<Long> = _lastCaptureTime.asStateFlow()
    override val lastInboxScanTime: Flow<Long> = _lastInboxScanTime.asStateFlow()
    override val lastInboxScanResult: Flow<InboxScanResult?> = _lastInboxScanResult.asStateFlow()
    override val importReport: Flow<ImportReport> = _importReport.asStateFlow()
    override val lastEmailSyncTime: Flow<Long> = _lastEmailSyncTime.asStateFlow()
    override val inboxScanProgress: Flow<Int> = _inboxScanProgress.asStateFlow()

    override suspend fun requestSmsPermission(): Boolean {
        delay(500)
        _smsPermissionStatus.value = PermissionStatus.GRANTED
        return true
    }

    override suspend fun requestNotificationPermission(): Boolean {
        delay(500)
        _notificationPermissionStatus.value = PermissionStatus.GRANTED
        return true
    }

    override suspend fun requestContactsPermission(): Boolean {
        delay(500)
        _contactsPermissionStatus.value = PermissionStatus.GRANTED
        return true
    }

    override suspend fun startSmsCapture() {
        delay(100)
        _isSmsCaptureActive.value = true
        _lastCaptureTime.value = System.currentTimeMillis()
    }

    override suspend fun stopSmsCapture() {
        delay(100)
        _isSmsCaptureActive.value = false
    }

    override suspend fun startNotificationCapture() {
        delay(100)
        _isNotificationCaptureActive.value = true
        _lastCaptureTime.value = System.currentTimeMillis()
    }

    override suspend fun stopNotificationCapture() {
        delay(100)
        _isNotificationCaptureActive.value = false
    }

    override suspend fun refreshPermissionStatus() {
        delay(200)
    }

    override suspend fun scanInbox(daysBack: Int): InboxScanResult {
        delay(1000)
        val result = InboxScanResult(
            totalScanned = 50,
            transactionsFound = 10,
            transactionsInserted = 8,
            duplicatesSkipped = 2,
            errors = emptyList()
        )
        _lastInboxScanTime.value = System.currentTimeMillis()
        _lastInboxScanResult.value = result
        _inboxScanProgress.value = 100
        return result
    }

    override suspend fun resetSmsImport(): Int {
        _lastInboxScanTime.value = 0L
        _lastInboxScanResult.value = null
        _importReport.value = ImportReport()
        return 0
    }

    override suspend fun startImapCapture() {
        delay(100)
        _isImapCaptureActive.value = true
        _lastEmailSyncTime.value = System.currentTimeMillis()
    }

    override suspend fun stopImapCapture() {
        delay(100)
        _isImapCaptureActive.value = false
    }
}
