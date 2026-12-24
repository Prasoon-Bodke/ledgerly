package com.user.ledgerly.capture

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Telephony
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.user.ledgerly.data.repository.TransactionRepositoryImpl
import com.user.ledgerly.domain.enums.CaptureRepository
import com.user.ledgerly.domain.enums.InboxScanResult
import com.user.ledgerly.domain.enums.PermissionStatus
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import com.user.ledgerly.imap.ImapManager
import com.user.ledgerly.parser.ParsedTransaction
import com.user.ledgerly.parser.ParserManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
    @Inject private val imapManager: ImapManager
) : CaptureRepository, LifecycleEventObserver {

    private val _smsPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
    private val _notificationPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
    private val _contactsPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
    private val _isSmsCaptureActive = MutableStateFlow(false)
    private val _isNotificationCaptureActive = MutableStateFlow(false)
    private val _isImapCaptureActive = MutableStateFlow(false)
    private val _isConnected = MutableStateFlow(false)
    private val _lastCaptureTime = MutableStateFlow(0L)
    private val _lastInboxScanTime = MutableStateFlow(0L)
    private val _lastEmailSyncTime = MutableStateFlow(0L)
    private val _inboxScanProgress = MutableStateFlow(0)

    override val smsPermissionStatus = _smsPermissionStatus.asStateFlow()
    override val notificationPermissionStatus = _notificationPermissionStatus.asStateFlow()
    override val contactsPermissionStatus = _contactsPermissionStatus.asStateFlow()
    override val isSmsCaptureActive = _isSmsCaptureActive.asStateFlow()
    override val isNotificationCaptureActive = _isNotificationCaptureActive.asStateFlow()
    override val isImapCaptureActive = _isImapCaptureActive.asStateFlow()
    override val isConnected = _isConnected.asStateFlow()  // Added
    override val lastCaptureTime = _lastCaptureTime.asStateFlow()
    override val lastInboxScanTime = _lastInboxScanTime.asStateFlow()
    override val lastEmailSyncTime = _lastEmailSyncTime.asStateFlow()
    override val inboxScanProgress = _inboxScanProgress.asStateFlow()

    init {
        CoroutineScope(Dispatchers.IO).launch {
            // Periodically check IMAP connection status
            refreshImapConnectionStatus()
        }
    }

    override suspend fun requestSmsPermission(): Boolean {
        return withContext(Dispatchers.IO) {
            checkSmsPermission() == PermissionStatus.GRANTED
        }
    }

    override suspend fun requestNotificationPermission(): Boolean {
        return withContext(Dispatchers.IO) { true }
    }

    override suspend fun requestContactsPermission(): Boolean {
        return withContext(Dispatchers.IO) { true }
    }

    override suspend fun startSmsCapture() {
        if (checkSmsPermission() != PermissionStatus.GRANTED) {
            return
        }
        _isSmsCaptureActive.value = true
    }

    override suspend fun stopSmsCapture() {
        _isSmsCaptureActive.value = false
    }

    override suspend fun startNotificationCapture() {
        _isNotificationCaptureActive.value = true
    }

    override suspend fun stopNotificationCapture() {
        _isNotificationCaptureActive.value = false
    }

    override suspend fun startImapCapture() {
        if (!_isConnected) {
            // Need to prompt user for credentials first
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
        }
    }

    override suspend fun refreshImapConnectionStatus() {
        withContext(Dispatchers.IO) {
            // Check if IMAP is configured and connected
            // In production, this would check Keystore for stored credentials
            // For now, mark as not connected by default
            _isConnected.value = false
        }
    }

    override suspend fun scanInbox(daysBack: Int): InboxScanResult {
        return withContext(Dispatchers.IO) {
            if (checkSmsPermission() != PermissionStatus.GRANTED) {
                return@withContext InboxScanResult(
                    totalScanned = 0,
                    transactionsFound = 0,
                    transactionsInserted = 0,
                    duplicatesSkipped = 0,
                    errors = listOf("SMS permission not granted")
                )
            }

            _inboxScanProgress.value = 0
            val cutoffTime = System.currentTimeMillis() -
                (daysBack.toLong() * 24 * 60 * 60 * 1000)
            val smsList = queryInboxSms(cutoffTime)

            var scanned = 0
            var transactionsFound = 0
            var transactionsInserted = 0
            var duplicatesSkipped = 0
            val errors = mutableListOf<String>()

            val total = smsList.size
            for ((index, sms) in smsList.withIndex()) {
                scanned++
                _inboxScanProgress.value = if (total > 0) (index * 100 / total) else 100

                try {
                    val parsed = parserManager.parse(sms.sender, sms.body)
                    if (parsed != null) {
                        transactionsFound++
                        val transaction = parsed.toTransaction()
                        val existing = transactionRepository.getByUpiRef(transaction.upiRef)
                        if (existing != null) {
                            duplicatesSkipped++
                        } else {
                            transactionRepository.insert(transaction)
                            transactionsInserted++
                            _lastCaptureTime.value = System.currentTimeMillis()
                        }
                    }
                } catch (e: Exception) {
                    errors.add("Parse error: ${e.message}")
                }
            }

            _lastInboxScanTime.value = System.currentTimeMillis()
            _inboxScanProgress.value = 100

            InboxScanResult(
                totalScanned = scanned,
                transactionsFound = transactionsFound,
                transactionsInserted = transactionsInserted,
                duplicatesSkipped = duplicatesSkipped,
                errors = errors
            )
        }
    }

    /**
     * Sync emails via IMAP - delegates to ImapManager.
     * Fetches emails since last sync, parses UPI transactions, deduplicates.
     */
    suspend fun syncEmails(daysBack: Int = 7): CaptureRepository.EmailSyncResult {
        return withContext(Dispatchers.IO) {
            imapManager.syncEmails(daysBack).let { result ->
                // Update sync state
                _lastEmailSyncTime.value = System.currentTimeMillis()
                when (result) {
                    is CaptureRepository.EmailSyncResult.Success -> {
                        _syncStatus.value = CaptureRepository.SyncStatus.Success(
                            messagesFetched = result.messagesFetched,
                            transactionsInserted = result.transactionsInserted,
                            duplicatesSkipped = result.duplicatesSkipped
                        )
                        CaptureRepository.EmailSyncResult.Success(
                            messagesFetched = result.messagesFetched,
                            transactionsInserted = result.transactionsInserted,
                            duplicatesSkipped = result.duplicatesSkipped
                        )
                    }
                    is CaptureRepository.EmailSyncResult.Failure -> {
                        _syncStatus.value = CaptureRepository.SyncStatus.Failure(result.error)
                        CaptureRepository.EmailSyncResult.Failure(result.error)
                    }
                    else -> result
                }
            }
        }
    }

    private fun checkSmsPermission(): PermissionStatus {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        return if (hasPermission) PermissionStatus.GRANTED else PermissionStatus.DENIED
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

            while (c.moveToNext()) {
                val sender = c.getString(addressIndex) ?: ""
                val body = c.getString(bodyIndex) ?: ""
                val timestamp = c.getLong(dateIndex)
                smsList.add(SmsItem(sender, body, timestamp))
            }
        }

        return smsList
    }

    override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
        // No action needed.
    }

    class SmsBroadcastReceiver : android.content.BroadcastReceiver() {
        private lateinit var captureRepository: RealCaptureRepository

        fun setRepository(repo: RealCaptureRepository) {
            captureRepository = repo
        }

        override fun onReceive(context: Context, intent: android.content.Intent) {
            if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

            val bundle = intent.extras ?: return
            val pdus = bundle.get("pdus") as Array<Any>?
            val format = bundle.getString("format")

            pdus?.forEach { pdu ->
                val message = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    android.telephony.SmsMessage.createFromPdu(pdu as ByteArray, format)
                } else {
                    android.telephony.SmsMessage.createFromPdu(pdu as ByteArray)
                }

                val sender = message.originatingAddress ?: return@forEach
                val body = message.messageBody ?: return@forEach

                CoroutineScope(Dispatchers.IO).launch {
                    if (captureRepository._isSmsCaptureActive.value) {
                        val parsed = captureRepository.parserManager.parse(sender, body)
                        parsed?.let { p ->
                            val transaction = p.toTransaction()
                            val existing = captureRepository.transactionRepository
                                .getByUpiRef(transaction.upiRef)
                            if (existing == null) {
                                captureRepository.transactionRepository.insert(transaction)
                                captureRepository._lastCaptureTime.value =
                                    System.currentTimeMillis()
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun ParsedTransaction.toTransaction(): Transaction = Transaction(
    upiRef = upiRef,
    upiRefNo = upiRef,
    amountPaise = amountPaise,
    timestamp = timestamp,
    senderName = senderName,
    senderVpa = senderVpa,
    receiverName = receiverName,
    receiverVpa = receiverVpa,
    bankName = bankName,
    rawTextHash = rawTextHash,
    source = "SMS",
    isExpense = isExpense,
    type = if (isExpense) TransactionType.DEBIT else TransactionType.CREDIT
)
