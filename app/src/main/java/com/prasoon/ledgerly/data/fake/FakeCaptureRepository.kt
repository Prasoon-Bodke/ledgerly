package com.prasoon.ledgerly.data.fake

import com.prasoon.ledgerly.domain.enums.CaptureRepository
import com.prasoon.ledgerly.domain.enums.InboxScanResult
import com.prasoon.ledgerly.domain.enums.PermissionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.SharingStarted
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeCaptureRepository @Inject constructor() : CaptureRepository {

    private val _smsPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
    private val _notificationPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
    private val _contactsPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
    private val _isSmsCaptureActive = MutableStateFlow(false)
    private val _isNotificationCaptureActive = MutableStateFlow(false)
    private val _lastCaptureTime = MutableStateFlow(0L)
    private val _lastInboxScanTime = MutableStateFlow(0L)
    private val _inboxScanProgress = MutableStateFlow(0)

    override val smsPermissionStatus: Flow<PermissionStatus> = _smsPermissionStatus
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), PermissionStatus.NOT_REQUESTED)

    override val notificationPermissionStatus: Flow<PermissionStatus> = _notificationPermissionStatus
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), PermissionStatus.NOT_REQUESTED)

    override val contactsPermissionStatus: Flow<PermissionStatus> = _contactsPermissionStatus
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), PermissionStatus.NOT_REQUESTED)

    override val isSmsCaptureActive: Flow<Boolean> = _isSmsCaptureActive
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), false)

    override val isNotificationCaptureActive: Flow<Boolean> = _isNotificationCaptureActive
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), false)

    override val lastCaptureTime: Flow<Long> = _lastCaptureTime
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), 0L)

    override val lastInboxScanTime: Flow<Long> = _lastInboxScanTime
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), 0L)

    override val inboxScanProgress: Flow<Int> = _inboxScanProgress
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), 0)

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

    override suspend fun scanInbox(daysBack: Int = 90): InboxScanResult {
        delay(1000)
        _lastInboxScanTime.value = System.currentTimeMillis()
        _inboxScanProgress.value = 100
        return InboxScanResult(
            totalScanned = 50,
            transactionsFound = 10,
            transactionsInserted = 8,
            duplicatesSkipped = 2,
            errors = emptyList()
        )
    }
}