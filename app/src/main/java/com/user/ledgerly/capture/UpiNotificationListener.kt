package com.user.ledgerly.capture

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.parser.ParserManager
import com.user.ledgerly.worker.TransactionProcessWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class UpiNotificationListener : NotificationListenerService() {

    @Inject
    lateinit var parserManager: ParserManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            if (!::parserManager.isInitialized) {
                Log.e(TAG, "ParserManager not initialized")
                return
            }
            val notification = sbn.notification ?: return
            val packageName = sbn.packageName ?: return
            val sender = getSenderName(packageName)
            val body = getNotificationText(notification)

            if (!isUpiNotification(sender, body, packageName)) return

            val parsed = parserManager.parse(sender, body) ?: return

            serviceScope.launch {
                try {
                    if (isDuplicate(parsed)) {
                        Log.d(TAG, "Skipping duplicate notification")
                        return@launch
                    }
                    val workRequest = OneTimeWorkRequest.Builder(TransactionProcessWorker::class.java)
                        .setInputData(TransactionProcessWorker.createInputData(parsed))
                        .build()
                    WorkManager.getInstance(applicationContext).enqueue(workRequest)
                } catch (e: Exception) {
                    // Never log notification content
                    Log.e(TAG, "Failed to enqueue notification transaction: ${e::class.java.simpleName}")
                }
            }
        } catch (e: Exception) {
            // Never log notification content
            Log.e(TAG, "Notification listener error: ${e::class.java.simpleName}")
        }
    }

    /**
     * Duplicates are matched by UPI reference number, or by the same amount
     * within a two minute window.
     */
    private suspend fun isDuplicate(
        transaction: com.user.ledgerly.parser.ParsedTransaction
    ): Boolean {
        val transactionDao = AppDatabase.getInstance(applicationContext).transactionDao()

        if (transaction.upiRef.isNotBlank()) {
            val existing = transactionDao.getByUpiRefNo(transaction.upiRef).first()
            if (existing != null) return true
        }

        if (transaction.amountPaise != 0L) {
            val windowStart = transaction.timestamp - 120_000L
            val windowEnd = transaction.timestamp + 120_000L
            val similar = transactionDao.getByDateRange(windowStart, windowEnd).first()
            if (similar.any { it.amountPaise == transaction.amountPaise }) return true
        }

        return false
    }

    private fun getSenderName(packageName: String): String {
        return try {
            packageManager
                .getApplicationLabel(packageManager.getApplicationInfo(packageName, 0))
                .toString()
        } catch (e: Exception) {
            packageName
        }
    }

    private fun getNotificationText(notification: Notification): String {
        val bundle = notification.extras ?: return ""
        val title = bundle.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = bundle.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val bigText = bundle.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""
        val lines = bundle.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.joinToString(" ")
            ?: ""
        return "$title $text $bigText $lines"
    }

    private fun isUpiNotification(sender: String, body: String, packageName: String): Boolean {
        val senderUpper = sender.uppercase()
        val bodyUpper = body.uppercase()

        val paymentAppPackages = listOf(
            "com.google.android.apps.nbu.paisa.user",
            "com.phonepe.app",
            "com.paytm.apps",
            "net.one97.paytm"
        )

        if (packageName in paymentAppPackages ||
            senderUpper.contains("GPAY") ||
            senderUpper.contains("GOOGLE PAY") ||
            senderUpper.contains("PHONEPE") ||
            senderUpper.contains("PAYTM")
        ) {
            return true
        }

        val upiKeywords = listOf(
            "UPI", "DEBIT", "CREDIT", "SENT", "RECEIVED", "PAID", "TRANSFER"
        )
        val bankKeywords = listOf(
            "HDFC", "ICICI", "SBI", "AXIS", "KOTAK", "PNB", "BOB", "CANARA",
            "UNION", "INDUSIND", "YES", "IDFC", "FEDERAL", "RBL", "PAYTM",
            "PHONEPE", "GPAY", "GOOGLE", "AMAZON", "BANK", "BHIM"
        )

        return (bankKeywords.any { senderUpper.contains(it) || bodyUpper.contains(it) } ||
            upiKeywords.any { bodyUpper.contains(it) }) &&
            (bodyUpper.contains("UPI") || bodyUpper.contains("₹") || bodyUpper.contains("RS"))
    }

    companion object {
        const val TAG = "UpiNotificationListener"
    }
}
