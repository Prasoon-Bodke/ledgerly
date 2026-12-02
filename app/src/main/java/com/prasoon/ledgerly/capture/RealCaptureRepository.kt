package com.prasoon.ledgerly.capture

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.prasoon.ledgerly.data.repository.TransactionRepositoryImpl
import com.prasoon.ledgerly.domain.enums.CaptureRepository
import com.prasoon.ledgerly.domain.enums.InboxScanResult
import com.prasoon.ledgerly.domain.enums.PermissionStatus
import com.prasoon.ledgerly.domain.model.Transaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RealCaptureRepository @Inject constructor(
    private val context: Context,
    private val parserManager: SmsParserManager,
    private val transactionRepository: TransactionRepositoryImpl
) : CaptureRepository, LifecycleEventObserver {

    private val _smsPermissionStatus = MutableStateFlow<PermissionStatus>(PermissionStatus.NOT_REQUESTED)
    private val _isSmsCaptureActive = MutableStateFlow(false)
    private val _lastCaptureTime = MutableStateFlow(0L)
    private val _lastInboxScanTime = MutableStateFlow(0L)
    private val _inboxScanProgress = MutableStateFlow(0)
    private val _scanChannel = Channel<InboxScanResult>()

    override val smsPermissionStatus = _smsPermissionStatus
        .distinctUntilChanged()
        .shareIn(CoroutineScope(Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), PermissionStatus.NOT_REQUESTED)

    override val notificationPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
        .distinctUntilChanged()
        .shareIn(CoroutineScope(Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), PermissionStatus.NOT_REQUESTED)

    override val contactsPermissionStatus = MutableStateFlow(PermissionStatus.NOT_REQUESTED)
        .distinctUntilChanged()
        .shareIn(CoroutineScope(Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), PermissionStatus.NOT_REQUESTED)

    override val isSmsCaptureActive = _isSmsCaptureActive
        .distinctUntilChanged()
        .shareIn(CoroutineScope(Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), false)

    override val isNotificationCaptureActive = MutableStateFlow(false)
        .distinctUntilChanged()
        .shareIn(CoroutineScope(Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), false)

    override val lastCaptureTime = _lastCaptureTime
        .distinctUntilChanged()
        .shareIn(CoroutineScope(Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), 0L)

    override val lastInboxScanTime = _lastInboxScanTime
        .distinctUntilChanged()
        .shareIn(CoroutineScope(Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), 0L)

    override val inboxScanProgress = _inboxScanProgress
        .distinctUntilChanged()
        .shareIn(CoroutineScope(Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), 0)

    init {
        refreshPermissionStatus()
    }

    override suspend fun requestSmsPermission(): Boolean {
        // In real app, this would show permission rationale and request
        // For now, return current status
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
        // Register broadcast receiver would happen here in real implementation
    }

    override suspend fun stopSmsCapture() {
        _isSmsCaptureActive.value = false
    }

    override suspend fun startNotificationCapture() {
        // Implementation for notification listener
    }

    override suspend fun stopNotificationCapture() {
    }

    override suspend fun refreshPermissionStatus() {
        withContext(Dispatchers.IO) {
            _smsPermissionStatus.value = checkSmsPermission()
        }
    }

    override suspend fun scanInbox(daysBack: Int = 90): InboxScanResult {
        return withContext(Dispatchers.IO) {
            if (checkSmsPermission() != PermissionStatus.GRANTED) {
                return@withContext InboxScanResult(0, 0, 0, 0, listOf("SMS permission not granted"))
            }

            _inboxScanProgress.value = 0
            val cutoffTime = System.currentTimeMillis() - (daysBack.toLong() * 24 * 60 * 60 * 1000)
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

                        // Check for duplicate by UPI ref
                        val existing = transactionRepository.getByUpiRef(transaction.upiRefNo!!)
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

            InboxScanResult(scanned, transactionsFound, transactionsInserted, duplicatesSkipped, errors)
        }
    }

    private fun checkSmsPermission(): PermissionStatus {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ uses READ_SMS permission
            val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
            return if (hasPermission) PermissionStatus.GRANTED else PermissionStatus.DENIED
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
            return if (hasPermission) PermissionStatus.GRANTED else PermissionStatus.DENIED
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

        val cursor = contentResolver.query(uri, projection, selection, selectionArgs, "${Telephony.Sms.DATE} DESC")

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
        // Handle lifecycle events if needed
    }

    // BroadcastReceiver for new SMS
    class SmsBroadcastReceiver : androidx.content.BroadcastReceiver() {
        private lateinit var captureRepository: RealCaptureRepository

        fun setRepository(repo: RealCaptureRepository) {
            captureRepository = repo
        }

        override fun onReceive(context: Context, intent: android.content.Intent) {
            if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

            val bundle = intent.extras
            bundle?.let { b ->
                val pdus = b.get("pdus") as Array<Any>?
                val format = b.getString("format")

                pdus?.forEach { pdu ->
                    val message = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        Telephony.Sms.Intents.createFromPdu(pdu as ByteArray, format)
                    } else {
                        android.telephony.SmsMessage.createFromPdu(pdu as ByteArray)
                    }

                    val sender = message.originatingAddress ?: return@forEach
                    val body = message.messageBody ?: return@forEach

                    // Process in background
                    CoroutineScope(Dispatchers.IO).launch {
                        if (captureRepository._isSmsCaptureActive.value) {
                            val parsed = captureRepository.parserManager.parse(sender, body)
                            parsed?.let { p ->
                                val transaction = p.toTransaction()
                                val existing = captureRepository.transactionRepository.getByUpiRef(transaction.upiRefNo!!)
                                if (existing == null) {
                                    captureRepository.transactionRepository.insert(transaction)
                                    captureRepository._lastCaptureTime.value = System.currentTimeMillis()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}