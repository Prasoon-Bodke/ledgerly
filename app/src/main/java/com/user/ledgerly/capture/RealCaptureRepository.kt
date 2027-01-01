package com.user.ledgerly.capture

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.user.ledgerly.data.repository.TransactionRepositoryImpl
import com.user.ledgerly.domain.enums.CaptureRepository
import com.user.ledgerly.domain.enums.ImportReport
import com.user.ledgerly.domain.enums.InboxScanResult
import com.user.ledgerly.domain.enums.PermissionStatus
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import com.user.ledgerly.imap.EmailAccountRepository
import com.user.ledgerly.imap.ImapManager
import com.user.ledgerly.parser.ParserManager
import com.user.ledgerly.parser.SmsFilterRules
import com.user.ledgerly.parser.SmsRejectReason
import com.user.ledgerly.parser.StrictSmsResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RealCaptureRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val parserManager: ParserManager,
    private val transactionRepository: TransactionRepositoryImpl,
    private val imapManager: ImapManager
) : CaptureRepository, LifecycleEventObserver {

    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _smsPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
    private val _notificationPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
    private val _contactsPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
    private val _isSmsCaptureActive = MutableStateFlow(false)
    private val _isNotificationCaptureActive = MutableStateFlow(false)
    private val _isImapCaptureActive = MutableStateFlow(false)
    private val _isConnected = MutableStateFlow(false)
    private val _lastCaptureTime = MutableStateFlow(0L)
    private val _lastInboxScanTime = MutableStateFlow(0L)
    private val _lastInboxScanResult = MutableStateFlow<InboxScanResult?>(null)
    private val _importReport = MutableStateFlow(ImportReport())
    private val _lastEmailSyncTime = MutableStateFlow(0L)
    private val _inboxScanProgress = MutableStateFlow(0)

    override val smsPermissionStatus = _smsPermissionStatus.asStateFlow()
    override val notificationPermissionStatus = _notificationPermissionStatus.asStateFlow()
    override val contactsPermissionStatus = _contactsPermissionStatus.asStateFlow()
    private val _notificationsAllowed = MutableStateFlow(true)
    override fun notificationsAllowed() = _notificationsAllowed.asStateFlow()
    override val isSmsCaptureActive = _isSmsCaptureActive.asStateFlow()
    override val isNotificationCaptureActive = _isNotificationCaptureActive.asStateFlow()
    override val isImapCaptureActive = _isImapCaptureActive.asStateFlow()
    val isConnected = _isConnected.asStateFlow()
    override val lastCaptureTime = _lastCaptureTime.asStateFlow()
    override val lastInboxScanTime = _lastInboxScanTime.asStateFlow()
    override val lastInboxScanResult = _lastInboxScanResult.asStateFlow()
    override val importReport = _importReport.asStateFlow()
    override val lastEmailSyncTime = _lastEmailSyncTime.asStateFlow()
    override val inboxScanProgress = _inboxScanProgress.asStateFlow()

    override suspend fun requestSmsPermission(): Boolean {
        return withContext(Dispatchers.IO) {
            val status = checkSmsPermission()
            _smsPermissionStatus.value = status
            status == PermissionStatus.GRANTED
        }
    }

    override suspend fun requestNotificationPermission(): Boolean {
        return withContext(Dispatchers.IO) {
            val status = checkNotificationListenerPermission()
            _notificationPermissionStatus.value = status
            status == PermissionStatus.GRANTED
        }
    }

    override suspend fun requestContactsPermission(): Boolean {
        return withContext(Dispatchers.IO) { false }
    }

    override suspend fun startSmsCapture() {
        val status = checkSmsPermission()
        _smsPermissionStatus.value = status
        if (status != PermissionStatus.GRANTED) {
            _isSmsCaptureActive.value = false
            return
        }
        _isSmsCaptureActive.value = true

        // Automatic inbox scan is OFF by default. Live capture runs via SmsReceiver only.
        if (AUTO_INBOX_SCAN_ENABLED && _lastInboxScanTime.value == 0L) {
            repositoryScope.launch {
                try {
                    scanInbox(daysBack = 90)
                } catch (e: Exception) {
                    Log.e(TAG, "Auto inbox scan failed: ${e::class.java.simpleName}")
                }
            }
        }
    }

    override suspend fun stopSmsCapture() {
        _isSmsCaptureActive.value = false
    }

    override suspend fun startNotificationCapture() {
        val status = checkNotificationListenerPermission()
        _notificationPermissionStatus.value = status
        _isNotificationCaptureActive.value = status == PermissionStatus.GRANTED
    }

    override suspend fun stopNotificationCapture() {
        _isNotificationCaptureActive.value = false
    }

    override suspend fun startImapCapture() {
        if (!_isConnected.value) {
            return
        }
        _isImapCaptureActive.value = true
        _lastEmailSyncTime.value = System.currentTimeMillis()
    }

    override suspend fun stopImapCapture() {
        _isImapCaptureActive.value = false
        imapManager.stopCapture()
    }

    override suspend fun refreshPermissionStatus() {
        withContext(Dispatchers.IO) {
            _smsPermissionStatus.value = checkSmsPermission()
            _notificationPermissionStatus.value = checkNotificationListenerPermission()
            _notificationsAllowed.value = checkPostNotificationsAllowed()
        }
    }

    private fun checkPostNotificationsAllowed(): Boolean {
        return try {
            val enabled = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
            if (!enabled) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun resetSmsImport(): Int {
        return withContext(Dispatchers.IO) {
            val deleted = transactionRepository.deleteBySource("SMS")
            _lastInboxScanTime.value = 0L
            _lastInboxScanResult.value = null
            _importReport.value = ImportReport()
            _inboxScanProgress.value = 0
            deleted
        }
    }

    override suspend fun scanInbox(daysBack: Int): InboxScanResult {
        return withContext(Dispatchers.IO) {
            val status = checkSmsPermission()
            _smsPermissionStatus.value = status
            if (status != PermissionStatus.GRANTED) {
                val deniedResult = InboxScanResult(
                    totalScanned = 0,
                    transactionsFound = 0,
                    transactionsInserted = 0,
                    duplicatesSkipped = 0,
                    errors = listOf("SMS permission not granted")
                )
                _lastInboxScanResult.value = deniedResult
                return@withContext deniedResult
            }

            _inboxScanProgress.value = 0
            val cutoffTime = System.currentTimeMillis() -
                (daysBack.toLong() * 24 * 60 * 60 * 1000)

            val errors = mutableListOf<String>()
            val smsList = try {
                queryInboxSms(cutoffTime)
            } catch (e: Exception) {
                Log.e(TAG, "Inbox query failed: ${e::class.java.simpleName}")
                errors.add("Inbox read error: ${e::class.java.simpleName}")
                emptyList()
            }

            var scanned = 0
            var acceptedDebit = 0
            var acceptedCredit = 0
            var duplicatesSkipped = 0
            var unknownMerchantCount = 0
            val rejectedCounts = mutableMapOf<SmsRejectReason, Int>()

            val total = smsList.size
            val scanNowMs = System.currentTimeMillis()
            for ((index, sms) in smsList.withIndex()) {
                scanned++
                _inboxScanProgress.value = if (total > 0) (index * 100 / total) else 100

                try {
                    when (
                        val eval = SmsFilterRules.evaluate(
                            sender = sms.sender,
                            body = sms.body,
                            smsTimestamp = sms.timestamp,
                            allowAllSenders = SmsSenderFilterConfig.bypassSenderFilter,
                            debugAllowedNumbers = SmsSenderFilterConfig.debugAllowedNumbers,
                            requireTodayTransactionDate = true,
                            nowMs = scanNowMs
                        )
                    ) {
                        is StrictSmsResult.Rejected -> {
                            rejectedCounts[eval.reason] = (rejectedCounts[eval.reason] ?: 0) + 1
                        }
                        is StrictSmsResult.Accepted -> {
                            val existingBySource = transactionRepository
                                .getBySourceAndSourceId("SMS", eval.sourceId)
                            val existingByRef = eval.upiRef?.let {
                                transactionRepository.getByUpiRef(it)
                            }
                            if (existingBySource != null || existingByRef != null) {
                                duplicatesSkipped++
                                continue
                            }

                            val transaction = eval.toTransaction()
                            val insertedId = transactionRepository.insert(transaction)
                            if (insertedId > 0L) {
                                if (eval.type == TransactionType.CREDIT) {
                                    acceptedCredit++
                                } else {
                                    acceptedDebit++
                                }
                                if (eval.counterpartyClean.equals("Unknown", ignoreCase = true)) {
                                    unknownMerchantCount++
                                }
                                _lastCaptureTime.value = eval.timestamp
                            } else {
                                duplicatesSkipped++
                            }
                        }
                    }
                } catch (e: Exception) {
                    // Never include raw SMS content in errors or logs
                    errors.add("Parse error: ${e::class.java.simpleName}")
                }
            }

            val report = ImportReport(
                totalScanned = scanned,
                acceptedDebit = acceptedDebit,
                acceptedCredit = acceptedCredit,
                duplicates = duplicatesSkipped,
                unknownMerchantCount = unknownMerchantCount,
                rejectedByReason = rejectedCounts.toMap()
            )
            val result = InboxScanResult(
                totalScanned = scanned,
                transactionsFound = acceptedDebit + acceptedCredit + duplicatesSkipped,
                transactionsInserted = acceptedDebit + acceptedCredit,
                duplicatesSkipped = duplicatesSkipped,
                errors = errors
            )
            _importReport.value = report
            _lastInboxScanTime.value = System.currentTimeMillis()
            _lastInboxScanResult.value = result
            _inboxScanProgress.value = 100
            result
        }
    }

    suspend fun syncEmails(daysBack: Int = 7): CaptureRepository.EmailSyncResult {
        return withContext(Dispatchers.IO) {
            _lastEmailSyncTime.value = System.currentTimeMillis()
            when (val result = imapManager.syncEmails(daysBack)) {
                is EmailAccountRepository.EmailSyncResult.Success -> {
                    CaptureRepository.EmailSyncResult.Success(
                        messagesFetched = result.messagesFetched,
                        transactionsInserted = result.transactionsInserted,
                        duplicatesSkipped = result.duplicatesSkipped
                    )
                }
                is EmailAccountRepository.EmailSyncResult.Failure -> {
                    CaptureRepository.EmailSyncResult.Failure(result.error)
                }
                else -> CaptureRepository.EmailSyncResult.Idle
            }
        }
    }

    private fun checkSmsPermission(): PermissionStatus {
        val hasReadSms = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        return if (hasReadSms) PermissionStatus.GRANTED else PermissionStatus.DENIED
    }

    private fun checkNotificationListenerPermission(): PermissionStatus {
        return try {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return PermissionStatus.DENIED
            if (enabledListeners.contains(context.packageName)) {
                PermissionStatus.GRANTED
            } else {
                PermissionStatus.DENIED
            }
        } catch (_: Exception) {
            PermissionStatus.DENIED
        }
    }

    private data class SmsItem(
        val sender: String,
        val body: String,
        val timestamp: Long
    )

    private fun queryInboxSms(cutoffTime: Long): List<SmsItem> {
        val smsList = mutableListOf<SmsItem>()
        val contentResolver: ContentResolver = context.contentResolver
        val uri = Telephony.Sms.Inbox.CONTENT_URI

        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val selection = "${Telephony.Sms.DATE} > ?"
        val selectionArgs = arrayOf(cutoffTime.toString())

        val cursor = contentResolver.query(
            uri,
            projection,
            selection,
            selectionArgs,
            "${Telephony.Sms.DATE} DESC"
        )

        cursor?.use { c ->
            val addressIndex = c.getColumnIndex(Telephony.Sms.ADDRESS)
            val bodyIndex = c.getColumnIndex(Telephony.Sms.BODY)
            val dateIndex = c.getColumnIndex(Telephony.Sms.DATE)
            if (addressIndex < 0 || bodyIndex < 0 || dateIndex < 0) return@use

            while (c.moveToNext()) {
                val sender = c.getString(addressIndex) ?: ""
                val body = c.getString(bodyIndex) ?: ""
                val timestamp = c.getLong(dateIndex)
                if (timestamp > 0L) {
                    smsList.add(SmsItem(sender, body, timestamp))
                }
            }
        }

        return smsList
    }

    override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
        // No action needed.
    }

    companion object {
        private const val TAG = "RealCaptureRepository"

        /** Automatic inbox scan is disabled by default; capture comes from the live receiver. */
        const val AUTO_INBOX_SCAN_ENABLED = false
    }
}

private fun StrictSmsResult.Accepted.toTransaction(): Transaction {
    val isExpense = type == TransactionType.DEBIT
    return Transaction(
        upiRef = upiRef.orEmpty(),
        upiRefNo = upiRef,
        amountPaise = kotlin.math.abs(amountPaise),
        timestamp = timestamp,
        senderName = if (isExpense) "You" else counterpartyClean,
        senderVpa = if (isExpense) null else vpa,
        receiverName = if (isExpense) counterpartyClean else "You",
        receiverVpa = if (isExpense) vpa else null,
        merchantRaw = counterpartyRaw ?: counterpartyClean,
        merchantClean = counterpartyClean,
        accountLast4 = accountLast4,
        bankName = bankName,
        paymentApp = bankName,
        rawTextHash = rawTextHash,
        source = "SMS",
        sourceId = sourceId,
        isExpense = isExpense,
        type = type
    )
}
