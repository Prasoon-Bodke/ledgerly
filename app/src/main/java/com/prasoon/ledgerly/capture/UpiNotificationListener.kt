package com.prasoon.ledgerly.capture

import android.app.Notification
import android.content.Context
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.prasoon.ledgerly.data.db.AppDatabase
import com.prasoon.ledgerly.parser.ParserManager
import com.prasoon.ledgerly.worker.TransactionProcessWorker
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class UpiNotificationListener : NotificationListenerService() {

    @Inject
    lateinit var parserManager: ParserManager

    // Track recent notifications for dedupe (2 minute window)
    private val recentNotifications = mutableMapOf<String, Long>()

    override fun onCreate() {
        super.onCreate()
        // Hilt injection for NotificationListenerService requires manual setup
        // For now, we'll use a simpler approach
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val notification = sbn.notification
        val packageName = sbn.packageName
        val sender = getSenderName(packageName)
        val body = getNotificationText(notification)

        if (isUpiNotification(sender, body)) {
            val parsed = parserManager.parse(sender, body)
            parsed?.let { transaction ->
                // Check for duplicates before processing
                if (!isDuplicate(transaction)) {
                    val workRequest = OneTimeWorkRequest.Builder(TransactionProcessWorker::class.java)
                        .setInputData(TransactionProcessWorker.createInputData(transaction))
                        .build()
                    WorkManager.getInstance(this).enqueue(workRequest)
                } else {
                    Log.d(TAG, "Skipping duplicate notification: ${transaction.upiRef}")
                }
            }
        }
    }

    /**
     * Check for duplicate transactions.
     * Duplicates are matched by:
     * 1. Same UPI reference number, OR
     * 2. Same amount within 2 minutes (fallback for notifications without ref)
     */
    private fun isDuplicate(transaction: com.prasoon.ledgerly.parser.ParsedTransaction): Boolean {
        val db = AppDatabase.getInstance(applicationContext)
        val transactionDao = db.transactionDao()

        // First check: Exact match by UPI ref
        if (transaction.upiRef.isNotBlank()) {
            val existingByUpiRef = transactionDao.getByUpiRefNo(transaction.upiRef).firstOrNull()
            if (existingByUpiRef != null) {
                return true
            }
        }

        // Second check: Amount match within 2 minutes
        val timeWindow = transaction.timestamp - 120000 // 2 minutes before
        val timeWindowEnd = transaction.timestamp + 120000 // 2 minutes after

        // Query for similar transactions by amount (only check if we have amount)
        if (transaction.amountPaise != 0L) {
            val similarInRange = transactionDao.getByDateRange(timeWindow, timeWindowEnd).first()
            for (existing in similarInRange) {
                if (existing.amountPaise == transaction.amountPaise) {
                    return true
                }
            }
        }

        return false
    }

    private fun getSenderName(packageName: String): String {
        return try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        } catch (e: Exception) {
            packageName
        }
    }

    private fun getNotificationText(notification: Notification): String {
        val bundle = notification.extras
        val title = bundle.getString(Notification.EXTRA_TITLE) ?: ""
        val text = bundle.getString(Notification.EXTRA_TEXT) ?: ""
        val bigText = bundle.getString(Notification.EXTRA_BIG_TEXT) ?: ""
        val lines = bundle.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString(" ") ?: ""
        return "$title $text $bigText $lines"
    }

    private fun isUpiNotification(sender: String, body: String): Boolean {
        val senderUpper = sender.uppercase()
        val bodyUpper = body.uppercase()

        // Payment app package names
        val paymentAppPackages = listOf(
            "com.google.android.apps.nbu.paisa.user",  // GPay
            "com.phonepe.app",  // PhonePe
            "com.paytm.apps",  // Paytm
            "net.one97.paytm"  // Paytm alternative
        )

        // Check if this is a known payment app package
        if (senderUpper.contains("GPAY", ignoreCase = true) ||
            senderUpper.contains("GOOGLE PAY", ignoreCase = true) ||
            senderUpper.contains("PHONEPE", ignoreCase = true) ||
            senderUpper.contains("PAYTM", ignoreCase = true) ||
            packageName in paymentAppPackages) {
            return true
        }

        // Generic UPI notification detection
        val upiKeywords = listOf("UPI", "DEBIT", "CREDIT", "SENT", "RECEIVED", "PAID", "TRANSFER")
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